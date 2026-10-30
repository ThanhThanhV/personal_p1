package com.xdp.erp.accounting.new_feature.client;

import com.xdp.erp.accounting.dto.ApTrialBalanceItemDTO;
import com.xdp.lib.dto.BaseResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.util.*;

@Component
@RequiredArgsConstructor
@Slf4j
public class ScmInvoiceShareService {

    private final RestTemplate restTemplate;

    @Value("${nspace.service.scm-invoice.url}")
    private String scmInvoiceUrl;

    @Value("${nspace.service.scm-invoice.key}")
    private String scmInvoiceKey;

    public Map<Long, ApTrialBalanceItemDTO> fetchItemsByTransactionIds(Long companyId, String uid, Collection<Long> transactionIds) {
        if (transactionIds == null || transactionIds.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            String url = scmInvoiceUrl + "/ap-invoice-header/items-by-transaction-ids";

            HttpHeaders headers = new HttpHeaders();
            headers.set("cid", String.valueOf(companyId));
            headers.set("uid", StringUtils.hasText(uid) ? uid : "system");
            headers.set("key", scmInvoiceKey);
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<Collection<Long>> request = new HttpEntity<>(transactionIds, headers);
            ResponseEntity<BaseResponse<Map<String, ApTrialBalanceItemDTO>>> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    request,
                    new ParameterizedTypeReference<BaseResponse<Map<String, ApTrialBalanceItemDTO>>>() {}
            );

            if (response.getBody() != null && response.getBody().getData() != null) {
                Map<String, ApTrialBalanceItemDTO> rawMap = response.getBody().getData();
                Map<Long, ApTrialBalanceItemDTO> res = new HashMap<>();
                rawMap.forEach((k, v) -> {
                    if (k != null) {
                        try {
                            res.put(Long.parseLong(k), v);
                        } catch (Exception ignored) {}
                    }
                });
                return res;
            }
        } catch (Exception e) {
            log.warn("[ScmInvoiceShareService] Could not fetch items by transaction IDs from {}: {}", scmInvoiceUrl, e.getMessage());
        }
        return Collections.emptyMap();
    }

    public Map<Long, com.xdp.erp.accounting.dto.ArTrialBalanceItemDTO> fetchArItemsByTransactionIds(Long companyId, String uid, Collection<Long> transactionIds) {
        if (transactionIds == null || transactionIds.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            String url = scmInvoiceUrl + "/ar-invoice-header/items-by-transaction-ids";

            HttpHeaders headers = new HttpHeaders();
            headers.set("cid", String.valueOf(companyId));
            headers.set("uid", StringUtils.hasText(uid) ? uid : "system");
            headers.set("key", scmInvoiceKey);
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<Collection<Long>> request = new HttpEntity<>(transactionIds, headers);
            ResponseEntity<BaseResponse<Map<String, com.xdp.erp.accounting.dto.ArTrialBalanceItemDTO>>> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    request,
                    new ParameterizedTypeReference<BaseResponse<Map<String, com.xdp.erp.accounting.dto.ArTrialBalanceItemDTO>>>() {}
            );

            if (response.getBody() != null && response.getBody().getData() != null) {
                Map<String, com.xdp.erp.accounting.dto.ArTrialBalanceItemDTO> rawMap = response.getBody().getData();
                Map<Long, com.xdp.erp.accounting.dto.ArTrialBalanceItemDTO> res = new HashMap<>();
                rawMap.forEach((k, v) -> {
                    if (k != null) {
                        try {
                            res.put(Long.parseLong(k), v);
                        } catch (Exception ignored) {}
                    }
                });
                return res;
            }
        } catch (Exception e) {
            log.warn("[ScmInvoiceShareService] Could not fetch AR items by transaction IDs from {}: {}", scmInvoiceUrl, e.getMessage());
        }
        return Collections.emptyMap();
    }

}
