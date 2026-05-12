package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.utils.Constants;
import com.xdp.md.sdk.dto.erp.AssetDTO;

import com.xdp.lib.dto.BaseResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional
@Slf4j
public class ExecuteAssetService {
    @Value("${nspace.service.asset.url}")
    public String ErpMDServiceURL;
    //    public String ErpMDServiceURL = "http://localhost:8092";
    @Value("${nspace.service.asset.key}")
    public String ErpMDServiceKey;

    protected HttpEntity<ResponseEntity> getRequest(String requestUserId, long companyId) {
        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", requestUserId);
        headers.set("cid", String.valueOf(companyId));
        headers.set("key", ErpMDServiceKey);
        HttpEntity<ResponseEntity> request = new HttpEntity<>(headers);
        return request;
    }

    protected HttpHeaders createHeader(String userId, Long companyId) {
        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", userId);
        headers.set("cid", String.valueOf(companyId));
        headers.set("key", ErpMDServiceKey);
        return headers;
    }

    public List<AssetDTO> listAssetByIds(Long cid, String uid, List<Long> ids) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        map.put("ids", ids);
        map.put("status", Constants.ENTITY_ACTIVE);

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/asset/ids");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<AssetDTO>>>() {
        };

        List<AssetDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.POST, requestHttp, responseType);
        var body = response.getBody();
        result = body != null ? body.getData() : new ArrayList<>();
        return result;
    }
}
