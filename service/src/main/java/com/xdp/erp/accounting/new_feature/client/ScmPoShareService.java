package com.xdp.erp.accounting.new_feature.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.new_feature.dto.ExternalOrderForecastDto;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.lib.dto.BaseResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Component
@RequiredArgsConstructor
@Slf4j
public class ScmPoShareService {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${nspace.service.scm-po.url:${nspace.service.scm-po.URL:${ROUTE_CONTEXT:http://dev-api.xdp.vn/xdp}/scm-po}}")
    private String scmPoUrl;

    @Value("${nspace.service.scm-po.key:${nspace.service.scm-po.KEY:${API_KEY:test}}}")
    private String scmPoKey;

    public List<ExternalOrderForecastDto> fetchApprovedPurchaseOrders(Long companyId, Instant startDate, Instant endDate, Set<String> excludedPoIds) {
        return fetchApprovedPurchaseOrders(companyId, "system", startDate, endDate, excludedPoIds);
    }

    public List<ExternalOrderForecastDto> fetchApprovedPurchaseOrders(Long companyId, String uid, Instant startDate, Instant endDate, Set<String> excludedPoIds) {
        try {
            String url = scmPoUrl + "/po-header/search";

            HttpHeaders headers = new HttpHeaders();
            headers.set("cid", String.valueOf(companyId));
            headers.set("uid", StringUtils.hasText(uid) ? uid : "system");
            headers.set("key", scmPoKey);
            headers.setContentType(MediaType.APPLICATION_JSON);

            // Xây dựng payload PoHeaderSearch
            Map<String, Object> searchPayload = new HashMap<>();
            searchPayload.put("keyword", "#");
            searchPayload.put("statuses", Collections.singleton(1));
            searchPayload.put("status", 1);
            searchPayload.put("statusWork", -1);
            searchPayload.put("types", Collections.singleton("#"));
            searchPayload.put("transCodes", Collections.singleton("#"));
            searchPayload.put("suppliers", Collections.singleton("#"));
            searchPayload.put("code", "#");
            searchPayload.put("name", "#");
            searchPayload.put("orderStatus", "#");
            searchPayload.put("creators", Collections.singleton("#"));
            if (startDate != null) {
                searchPayload.put("fromOrderDate", DateTimeUtils.formatScmDateTime(startDate));
            }
            if (endDate != null) {
                searchPayload.put("toOrderDate", DateTimeUtils.formatScmDateTime(endDate));
            }

            HttpEntity<Map<String, Object>> requestEntity = new HttpEntity<>(searchPayload, headers);

            ParameterizedTypeReference<BaseResponse<Object>> responseType = new ParameterizedTypeReference<>() {};
            ResponseEntity<BaseResponse<Object>> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    requestEntity,
                    responseType
            );

            BaseResponse<Object> body = response.getBody();
            if (body == null || body.getData() == null) {
                log.info("SCM PO response data is empty for cid={}", companyId);
                return Collections.emptyList();
            }

            JsonNode rootNode = objectMapper.valueToTree(body.getData());
            JsonNode itemsNode = rootNode.isArray() ? rootNode : rootNode.get("content");
            if (itemsNode == null || !itemsNode.isArray()) {
                return Collections.emptyList();
            }

            List<ExternalOrderForecastDto> result = new ArrayList<>();
            Set<String> excluded = excludedPoIds != null ? excludedPoIds : Collections.emptySet();

            for (JsonNode node : itemsNode) {
                String id = node.hasNonNull("id") ? node.get("id").asText() : "";
                String code = node.hasNonNull("code") ? node.get("code").asText() : "";

                if (excluded.contains(code) || excluded.contains(id)) {
                    continue;
                }

                // Chỉ lấy đơn mua hàng đã được phê duyệt (status == 1)
                if (node.hasNonNull("status") && node.get("status").asInt() != 1) {
                    continue;
                }

                BigDecimal amount = CommonUtils.parseBigDecimal(node.get("totalAmountAfterTax"));
                if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                    amount = CommonUtils.parseBigDecimal(node.get("baseAmount"));
                }
                if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                    amount = CommonUtils.parseBigDecimal(node.get("totalAmount"));
                }

                Instant forecastDate = DateTimeUtils.parseInstant(node.get("deliveryDate"));
                if (forecastDate == null) {
                    forecastDate = DateTimeUtils.parseInstant(node.get("orderDate"));
                }
                if (forecastDate == null) {
                    forecastDate = DateTimeUtils.parseInstant(node.get("orderRequestDate"));
                }
                if (forecastDate == null) {
                    forecastDate = DateTimeUtils.parseInstant(node.get("createDate"));
                }
                if (forecastDate == null) {
                    log.debug("Skipping PO {} because forecast/order date is missing", code);
                    continue;
                }

                if (startDate != null && forecastDate.isBefore(startDate)) {
                    continue;
                }
                if (endDate != null && forecastDate.isAfter(endDate)) {
                    continue;
                }

                String description = node.hasNonNull("description") && StringUtils.hasText(node.get("description").asText())
                        ? node.get("description").asText()
                        : "Dự chi từ đơn mua hàng " + code;

                String status = node.hasNonNull("orderStatus") ? node.get("orderStatus").asText() : "APPROVED";
                String accountCode = node.hasNonNull("accountCode") ? node.get("accountCode").asText() : null;
                String transCode = node.hasNonNull("transCode") && StringUtils.hasText(node.get("transCode").asText())
                        ? node.get("transCode").asText().trim()
                        : (node.hasNonNull("transTypeCode") && StringUtils.hasText(node.get("transTypeCode").asText())
                                ? node.get("transTypeCode").asText().trim() : null);

                Long currencyId = node.hasNonNull("currencyId") ? node.get("currencyId").asLong() : null;
                String currencyCode = node.hasNonNull("currencyCode") ? node.get("currencyCode").asText() : null;
                BigDecimal exchangeRate = CommonUtils.parseBigDecimal(node.get("exchangeRate"));

                Long cashflowTypeId = node.hasNonNull("cashflowTypeId") ? node.get("cashflowTypeId").asLong()
                        : (node.hasNonNull("cashFlowTypeId") ? node.get("cashFlowTypeId").asLong() : null);
                String cashflowTypeCode = node.hasNonNull("cashflowTypeCode") && StringUtils.hasText(node.get("cashflowTypeCode").asText())
                        ? node.get("cashflowTypeCode").asText().trim()
                        : (node.hasNonNull("cashFlowTypeCode") && StringUtils.hasText(node.get("cashFlowTypeCode").asText())
                                ? node.get("cashFlowTypeCode").asText().trim() : null);

                result.add(ExternalOrderForecastDto.builder()
                        .orderId(id)
                        .orderCode(code)
                        .amount(amount != null ? amount : BigDecimal.ZERO)
                        .forecastDate(forecastDate)
                        .description(description)
                        .status(status)
                        .accountCode(accountCode)
                        .transCode(transCode)
                        .cashflowTypeId(cashflowTypeId)
                        .cashflowTypeCode(cashflowTypeCode)
                        .currencyId(currencyId)
                        .currencyCode(currencyCode)
                        .exchangeRate(exchangeRate)
                        .build());
            }

            log.info("Fetched {} approved POs from scm-po-service for cid={}", result.size(), companyId);
            return result;
        } catch (Exception ex) {
            log.warn("Unable to fetch PO forecast data from scm-po-service: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }
}
