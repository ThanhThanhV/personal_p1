package com.xdp.erp.accounting.service;

import com.xdp.erp.md.share.dto.SalePersonDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.dto.BaseResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class AccountConfigService {

    @Value("${nspace.service.user.URL:nothing}")
    public String AccountServiceURL;
    @Value("${nspace.service.user.key:nothing}")
    public String AccountServiceKey;

    protected HttpHeaders createHeader(String userId, Long companyId) {
        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", userId);
        headers.set("cid", String.valueOf(companyId));
        headers.set("key", AccountServiceKey);
        return headers;
    }

    public List<Map<String, Object>> getByUserIds(Long cid, String uid, List<String> ids) {
        try {
            URI uri = new URI(AccountServiceURL + "/user/byIds");
            HttpMethod method = HttpMethod.POST;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);
            Map<String, Object> map = new HashMap<>();

            map.put("users", ids);

            HttpEntity requestHttp = new HttpEntity<>(map, headers);

            var responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {
            };
            var response = restTemplate.exchange(uri, method, requestHttp, responseType);
            var body = response.getBody();
            return body.getData();
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }
}
