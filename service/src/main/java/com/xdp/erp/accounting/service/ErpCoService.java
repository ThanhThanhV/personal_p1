package com.xdp.erp.accounting.service;

import com.xdp.erp.inv.share.dto.*;
import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.utils.MapperUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional
public class ErpCoService {

    @Value("${nspace.service.inv-co.url}")
    public String coServiceURL;
    @Value("${nspace.service.inv-co.key}")
    public String coServiceKey;

    public Map<Long, String> listActivityCenter(Long cid, String uid) {
        try {

            RestTemplate restTemplate = new RestTemplate();

            final HttpHeaders headers = new HttpHeaders();
            headers.set("uid", uid);
            headers.set("cid", String.valueOf(cid));
            headers.set("key", coServiceKey);

            Map<String, Object> map = new HashMap<>();

            HttpEntity requestHttp = new HttpEntity<>(map, headers);

            UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(coServiceURL + "/activity-center/list-by-status");
            builder.queryParam("status", 1);
            var responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {
            };

            Map<Long, String> result = new HashMap<>();

            var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
            var body = response.getBody();

            if (body != null && body.getData() != null) {
                List<Map<String, Object>> activitis = body.getData();

                // Using streams (Java 8+)
                result = activitis.stream()
                        .collect(Collectors.toMap(
                                activity -> (Long) activity.get("id"),
                                activity -> String.valueOf(activity.get("activityCenterCode"))
                        ));
            }

            return result;
        } catch (Exception e) {
            return new HashMap<>();
        }
    }



}
