package com.xdp.erp.accounting.service;

import com.xdp.erp.inv.share.dto.PoIrHisDTO;
import com.xdp.erp.inv.share.dto.PoPostingDTO;
import com.xdp.erp.md.share.dto.VendorDTO;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.*;

@Service
@Transactional
@Log4j2
public class ErpInvService {

    @Value("${nspace.service.inv-service.url}")
    public String InvServiceURL;
    @Value("${nspace.service.inv-service.key}")
    public String InvServiceKey;

    public void poHistoryFromAP(Long cid, String uid, List<PoIrHisDTO> poIrHisDTOList) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", InvServiceKey);

        HttpEntity requestHttp = new HttpEntity<>(poIrHisDTOList, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(InvServiceURL + "/purchase-order/po-his-ap");
        var responseType = new ParameterizedTypeReference<>() {
        };

        restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.POST, requestHttp, responseType);
    }

    public void poPosting(Long cid, String uid, List<PoPostingDTO> payload) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", InvServiceKey);

        HttpEntity requestHttp = new HttpEntity<>(payload, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(InvServiceURL + "/purchase-order/posting-po");
        var responseType = new ParameterizedTypeReference<>() {
        };

        restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.POST, requestHttp, responseType);
    }



}
