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

    @Value("${nspace.service.scm-invoice.url")
    private String scmInvoiceUrl;

    @Value("${nspace.service.scm-invoice.key")
    private String scmInvoiceKey;

    public Map<String, List<ApTrialBalanceItemDTO>> fetchItemsByDocNumbers(Long companyId, String uid, Collection<String> docNumbers) {
        if (docNumbers == null || docNumbers.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            String url = scmInvoiceUrl + "/ap-invoice-header/items-by-docs";

            HttpHeaders headers = new HttpHeaders();
            headers.set("cid", String.valueOf(companyId));
            headers.set("uid", StringUtils.hasText(uid) ? uid : "system");
            headers.set("key", scmInvoiceKey);
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<Collection<String>> request = new HttpEntity<>(docNumbers, headers);
            ResponseEntity<BaseResponse<Map<String, List<ApTrialBalanceItemDTO>>>> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    request,
                    new ParameterizedTypeReference<BaseResponse<Map<String, List<ApTrialBalanceItemDTO>>>>() {}
            );

            if (response.getBody() != null && response.getBody().getData() != null) {
                return response.getBody().getData();
            }
        } catch (Exception e) {
            log.warn("[ScmInvoiceShareService] Could not fetch items by doc numbers from {}: {}", scmInvoiceUrl, e.getMessage());
        }
        return Collections.emptyMap();
    }

    public Map<String, List<com.xdp.erp.accounting.dto.ArTrialBalanceItemDTO>> fetchArItemsByDocNumbers(Long companyId, String uid, Collection<String> docNumbers) {
        if (docNumbers == null || docNumbers.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            String url = scmInvoiceUrl + "/ar-invoice-header/items-by-docs";

            HttpHeaders headers = new HttpHeaders();
            headers.set("cid", String.valueOf(companyId));
            headers.set("uid", StringUtils.hasText(uid) ? uid : "system");
            headers.set("key", scmInvoiceKey);
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<Collection<String>> request = new HttpEntity<>(docNumbers, headers);
            ResponseEntity<BaseResponse<Map<String, List<com.xdp.erp.accounting.dto.ArTrialBalanceItemDTO>>>> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    request,
                    new ParameterizedTypeReference<BaseResponse<Map<String, List<com.xdp.erp.accounting.dto.ArTrialBalanceItemDTO>>>>() {}
            );

            if (response.getBody() != null && response.getBody().getData() != null) {
                return response.getBody().getData();
            }
        } catch (Exception e) {
            log.warn("[ScmInvoiceShareService] Could not fetch AR items by doc numbers from {}: {}", scmInvoiceUrl, e.getMessage());
        }
        return Collections.emptyMap();
    }

}
