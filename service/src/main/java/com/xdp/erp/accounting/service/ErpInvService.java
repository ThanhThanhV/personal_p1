package com.xdp.erp.accounting.service;

import com.xdp.erp.inv.share.dto.*;
import com.xdp.erp.md.share.dto.AccountDTO;
import com.xdp.erp.md.share.dto.VendorDTO;
import com.xdp.erp.md.share.dto.ExchangeRateDTO;
import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.utils.MapperUtils;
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

    public List<PurchaseOrderDetailDTO> orderDetailDTOList(Long cid, String uid) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", InvServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(InvServiceURL + "/purchase-order/get-all-details");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<PurchaseOrderDetailDTO>>>() {
        };


        List<PurchaseOrderDetailDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<PurchaseOrderDTO> orderDTOList(Long cid, String uid) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", InvServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(InvServiceURL + "/purchase-order/get-all");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<PurchaseOrderDTO>>>() {
        };


        List<PurchaseOrderDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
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

    List<DoHeaderDTO> getDoHearList(Long cid, String uid) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", InvServiceKey);

        HttpEntity requestHttp = new HttpEntity<>(new HashMap<>(), headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(InvServiceURL + "/do-api/get-all");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<DoHeaderDTO>>>() {
        };

        List<DoHeaderDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return MapperUtils.map(result, DoHeaderDTO.class);
    }

    public List<ARDoDetailDTO> getArListItemByIds(Long cid, String uid, List<Long> ids) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
            headers.set("uid", uid);
            headers.set("cid", String.valueOf(cid));
            headers.set("key", InvServiceKey);

        HttpEntity requestHttp = new HttpEntity<>(ids, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(InvServiceURL + "/do-api/ar-list-item");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ARDoDetailDTO>>>() {
        };

        List<ARDoDetailDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.POST, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

            return MapperUtils.map(result, ARDoDetailDTO.class);
    }



}
