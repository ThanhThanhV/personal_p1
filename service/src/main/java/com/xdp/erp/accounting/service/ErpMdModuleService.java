package com.xdp.erp.accounting.service;

import com.esotericsoftware.minlog.Log;
import com.xdp.erp.accounting.share.dto.*;
import com.xdp.md.sdk.dto.UnitDTO;
import tools.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.dto.*;


import com.xdp.erp.accounting.dto.ManagementAccountingDTO;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.Constants;
import com.xdp.md.sdk.dto.erp.*;
import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.md.sdk.dto.scm.ItemDTO;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;

@Service
@Transactional
@Slf4j
public class ErpMdModuleService {

    @Value("${nspace.service.md.URL}")
    public String ErpMDServiceURL;
    //    public String ErpMDServiceURL = "http://localhost:8092";
    @Value("${nspace.service.md.KEY}")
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

    // -------------------------------------------------Asset-------------------------------------------------
    public List<Long> listAssetIdsByAssetTypeIds(
            String uid,
            Long cid,
            List<Integer> ids
    ) {

        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }

        RestTemplate restTemplate = new RestTemplate();

        HttpHeaders headers = new HttpHeaders();
        headers.set("cid", String.valueOf(cid));
        headers.set("uid", uid);
        headers.set("key", ErpMDServiceKey);
        headers.setContentType(MediaType.APPLICATION_JSON);

        Map<String, Object> body = new HashMap<>();
        body.put("types", ids);

        HttpEntity<Map<String, Object>> requestHttp =
                new HttpEntity<>(body, headers);

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(ErpMDServiceURL + "/erp/asset/get-asset-id-by-type");

        ParameterizedTypeReference<BaseResponse<List<Long>>> responseType =
                new ParameterizedTypeReference<>() {};

        var response = restTemplate.exchange(
                builder.toUriString(),
                HttpMethod.POST,
                requestHttp,
                responseType
        );

        BaseResponse<List<Long>> responseBody = response.getBody();

        if (responseBody == null || responseBody.getData() == null) {
            return Collections.emptyList();
        }

        return responseBody.getData();
    }

    public List<SegmentDTO> getAllSegment(Long cid, String uid) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        HttpEntity requestHttp = new HttpEntity<>(headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/segment/list");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<SegmentDTO>>>() {
        };

        List<SegmentDTO> result;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body != null ? body.getData() : new ArrayList<>();
        return result;
    }

    public List<TaxDTO> getListTaxByIds(Long cid, String uid, List<Long> ids, Integer status) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();
        map.put("ids", ids);
        map.put("status", status);

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/tax/list-by-ids");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<TaxDTO>>>() {
        };

        List<TaxDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.POST, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        return result;
    }

    public List<ItemGroupDTO> getListItemGroup(Long cid, String uid) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);


        HttpEntity requestHttp = new HttpEntity<>(headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/item-group/list-by-status");
        builder.queryParam("status", 1);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ItemGroupDTO>>>() {
        };

        List<ItemGroupDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        return result;
    }

    public List<ItemDTO> getAllItem(Long cid, String uid) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("cid", String.valueOf(cid));
        headers.set("uid", String.valueOf(uid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();


        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/item/list");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ItemDTO>>>() {
        };

        List<ItemDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        return result;
    }


    public AssetDTO putAssetDTOById(Long cid, String uid, AssetDTO asset) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);
        ObjectMapper oMapper = new ObjectMapper();
        Map<String, Object> map = oMapper.convertValue(asset, Map.class);

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/asset/dto/" + asset.getId());
        var responseType = new ParameterizedTypeReference<BaseResponse<AssetDTO>>() {
        };


        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.PUT, requestHttp, responseType);
        var body = response.getBody();
        var result = body != null ? body.getData() : null;
        return result;
    }

    public void updateAssetGroup(Long cid, String uid, Long id, Long groupId) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/asset/update-asset-group/" + id + "/" + groupId);
        var responseType = new ParameterizedTypeReference<>() {
        };

        restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.PUT, requestHttp, responseType);
    }


    public AssetDTO getAssetById(Long cid, String uid, Long id) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/asset/" + id);
        var responseType = new ParameterizedTypeReference<BaseResponse<AssetDTO>>() {
        };


        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        var result = body != null ? body.getData() : null;
        return result;
    }

    public AutoFieldDTO getByCodeType(Long cid, String uid, String codeType) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/auto-field/get-by-code-type?codeType=" + codeType);
        var responseType = new ParameterizedTypeReference<BaseResponse<AutoFieldDTO>>() {
        };

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        var result = body != null ? body.getData() : null;
        return result;
    }

    public SegmentDTO getSegmentByCode(Long cid, String uid, String codeType) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/segment/get-by-code/" + codeType);
        var responseType = new ParameterizedTypeReference<BaseResponse<SegmentDTO>>() {
        };

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        var result = body != null ? body.getData() : null;
        return result;
    }

    public List<SegmentDTO> getSegmentByControlling(Long cid, String uid) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/segment/get-by-controlling-area");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<SegmentDTO>>>() {
        };
        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        var result = body != null ? body.getData() : null;
        return result;
    }

    public List<Long> getSegmentIdsByControllingArea(Long cid, String uid) {
        RestTemplate restTemplate = new RestTemplate();
        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);
        HttpEntity<?> requestHttp = new HttpEntity<>(headers);
        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(ErpMDServiceURL + "/erp/controlling-area/get-by-status")
                .queryParam("status", 1);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {};
        try {
            var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
            var body = response.getBody();
            if (body != null && body.getData() != null && !body.getData().isEmpty()) {
                Map<String, Object> activeArea = body.getData().get(0);
                Object segmentIdsObj = activeArea.get("segmentIds");
                if (segmentIdsObj instanceof List) {
                    List<?> list = (List<?>) segmentIdsObj;
                    List<Long> segmentIds = new ArrayList<>();
                    for (Object obj : list) {
                        if (obj instanceof Number) {
                            segmentIds.add(((Number) obj).longValue());
                        }
                    }
                    return segmentIds;
                }
            }
        } catch (Exception e) {
            log.error("Error getting controlling area segments: ", e);
        }
        return Collections.emptyList();
    }

    public CurrencyDetailDTO getCurrencyByCode(Long cid, String uid, String code) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        HttpEntity<?> requestHttp = new HttpEntity<>(headers);
        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(ErpMDServiceURL + "/exchange/currency/get-by-code")
                .queryParam("code", code);

        var responseType = new ParameterizedTypeReference<BaseResponse<CurrencyDetailDTO>>() {};
        ResponseEntity<BaseResponse<CurrencyDetailDTO>> response =
                restTemplate.exchange(
                        builder.build(true).toUri(),
                        HttpMethod.GET,
                        requestHttp,
                        responseType
                );
        BaseResponse<CurrencyDetailDTO> body = response.getBody();
        return body != null ? body.getData() : null;
    }

    public List<AssetGroupDTO> getAllAssetGroup(Long cid, String uid) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/asset-group/get-all");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<AssetGroupDTO>>>() {
        };


        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        var result = body != null ? body.getData() : null;
        return result;
    }

//    public List<Map<String, Object>> listAllAsset(Long cid, String uid) {
//        RestTemplate restTemplate = new RestTemplate();
//
//        final HttpHeaders headers = new HttpHeaders();
//        headers.set("uid", uid);
//        headers.set("cid", String.valueOf(cid));
//        headers.set("key", ErpMDServiceKey);
//
//        Map<String, Object> map = new HashMap<>();
//
//        HttpEntity requestHttp = new HttpEntity<>(map, headers);
//
//        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/asset/get-all");
//        var responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {
//        };
//
//        List<Map<String, Object>> result = null;
//
//        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
//        var body = response.getBody();
//        result = body != null ? body.getData() : new ArrayList<>();
//        return result;
//    }

    public List<TechClearingDTO> listAllTechClearing(Long cid, String uid) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/tech-clearing/list");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<TechClearingDTO>>>() {
        };

        List<TechClearingDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body != null ? body.getData() : new ArrayList<>();
        return result;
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

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/asset/ids");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<AssetDTO>>>() {
        };

        List<AssetDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.POST, requestHttp, responseType);
        var body = response.getBody();
        result = body != null ? body.getData() : new ArrayList<>();
        return result;
    }

    public List<AssetDTO> listAssetForReport(Long cid, String uid, Map<String, Object> request) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = createHeader(uid, cid);

        HttpEntity requestHttp = new HttpEntity<>(request, headers);
        String url = ErpMDServiceURL + "/erp/asset/accounting";
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(url);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<AssetDTO>>>() {
        };

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.POST, requestHttp, responseType);
        return response.getBody() != null ? response.getBody().getData() : new ArrayList<>();
    }

    //-------------------------------------------------Account-------------------------------------------------

    public List<ErpAccountDTO> getAllAccountByCid(Long cid, String uid) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);
        headers.set("uid", uid);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/account/getAllByCid");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ErpAccountDTO>>>() {
        };

        List<ErpAccountDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public ErpAccountDTO getAccountById(String uid, Long cid, Long id) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("cid", String.valueOf(cid));
        headers.set("uid", uid);
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/account/" + id);
        var responseType = new ParameterizedTypeReference<BaseResponse<ErpAccountDTO>>() {
        };

        ErpAccountDTO result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<ErpAccountDTO> listAccountIds(Long cid, String uid, String accountTypeParam) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/account/list-account-with-type").queryParam("accountType", accountTypeParam);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ErpAccountDTO>>>() {
        };

        List<ErpAccountDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<ErpAccountDTO> listByReconAccountType(Long cid, String uid, Integer reconAccountType) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/account/list-by-recon-type").queryParam("reconAccountType", reconAccountType);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ErpAccountDTO>>>() {
        };


        List<ErpAccountDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();


        return result;
    }

    public List<ErpAccountDTO> listByReconAccountTypeWithoutCid(Integer reconAccountType) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/account/list-by-recon-type-no-cid").queryParam("reconAccountType", reconAccountType);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ErpAccountDTO>>>() {
        };


        List<ErpAccountDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();


        return result;
    }

    public List<ErpAccountDTO> listAccountByIds(Long cid, String uid, Set<Long> accountIds) {

        var accountIdsParam = String.join(",", accountIds.stream().map(String::valueOf).toArray(String[]::new));


        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/account/search-by-ids").queryParam("ids", accountIdsParam);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ErpAccountDTO>>>() {
        };

        List<ErpAccountDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<ErpAccountDTO> accountByIds(Long cid, String uid, Set<Long> accountIds) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);
        headers.setContentType(MediaType.APPLICATION_JSON);

        // Convert Set to List and use it as request body
        List<Long> accountIdsList = new ArrayList<>(accountIds);

        HttpEntity<List<Long>> requestHttp = new HttpEntity<>(accountIdsList, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/account/get-by-ids");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ErpAccountDTO>>>() {
        };

        List<ErpAccountDTO> result = null;

        try {
            var response = restTemplate.exchange(
                    builder.buildAndExpand().toUri(),
                    HttpMethod.POST, // Changed to POST to match endpoint
                    requestHttp,
                    responseType
            );
            var body = response.getBody();
            if (body != null) {
                result = body.getData();
            }
        } catch (Exception e) {
            throw e; // or handle gracefully based on your requirements
        }

        return result;
    }

    public List<ErpAccountDTO> listByAccountCode(Long cid, String uid, String accountCode) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/account/list-by-code").queryParam("accountCode", accountCode);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ErpAccountDTO>>>() {
        };


        List<ErpAccountDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();


        return result;
    }

    public List<ErpAccountDTO> getAllByCid(Long cid, String uid) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/account/getAllByCid").queryParam("cid", cid);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ErpAccountDTO>>>() {
        };


        List<ErpAccountDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();


        return result;
    }

    public ErpAccountDTO findByIntermediaryAccount(Long cid, String uid) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/account/find-by-intermediaryAccount");
        var responseType = new ParameterizedTypeReference<BaseResponse<ErpAccountDTO>>() {
        };

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        return body.getData();
    }

    public TransactionTypeDTO findTransactionTypeByCode(Long cid, String uid, String code) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/transaction-type/get-by-code/" + code);
        var responseType = new ParameterizedTypeReference<BaseResponse<TransactionTypeDTO>>() {
        };

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        return body.getData();
    }


    public List<SalePersonDTO> listBySalePersons(Long cid, String uid) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/sale-person/list");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<SalePersonDTO>>>() {
        };
        List<SalePersonDTO> result = null;
        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        return result;
    }

    public List<ErpAccountDTO> listAccountBySobId(Long cid, String uid, Long sobId) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/account/set-of-book").queryParam("sobId", sobId);

        var responseType = new ParameterizedTypeReference<BaseResponse<List<ErpAccountDTO>>>() {
        };


        List<ErpAccountDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();


        return result;
    }

    public List<AccountLevelDTO> listAccountLevel(Long cid, String uid) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/account-level/search");

        var responseType = new ParameterizedTypeReference<BaseResponse<List<AccountLevelDTO>>>() {
        };


        List<AccountLevelDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();


        return result;
    }

    public List<AccountLevelDTO> listAccountLevelByAccountIds(Long cid, String uid, List<Long> accountIds) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        HttpEntity requestHttp = new HttpEntity<>(accountIds, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/account-level/getByAccountIds");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<AccountLevelDTO>>>() {
        };

        List<AccountLevelDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.POST, requestHttp, responseType);
        var body = response.getBody();
        result = body != null ? body.getData() : new ArrayList<>();
        return result;
    }

    /**
     * Danh sach tai khoan cap la (dang hoat dong, khong la cha cua tai khoan nao khac) cua company.
     * Dung de valid dinh khoan (tao moi/cap nhat) o AP, AR, GL: khong duoc dinh khoan tren tai khoan cha.
     */
    public List<ErpAccountDTO> listLeafAccount(Long cid, String uid) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        HttpEntity<?> requestHttp = new HttpEntity<>(headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/account/leaf-account/list");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ErpAccountDTO>>>() {
        };

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        return body != null ? body.getData() : new ArrayList<>();
    }

    /**
     * Valid dinh khoan (AP, AR, GL): moi accountId trong detail phai la tai khoan cap la.
     * Nem BusinessException neu co accountId nao la tai khoan cha (khong phai cap la).
     */
    public void validateLeafAccounts(Long cid, String uid, Set<Long> accountIds) {
        if (accountIds == null || accountIds.isEmpty()) {
            return;
        }

        List<ErpAccountDTO> leafAccounts = listLeafAccount(cid, uid);
        Set<Long> leafAccountIds = leafAccounts.stream()
                .map(ErpAccountDTO::getId)
                .collect(Collectors.toSet());
        Set<Long> nonLeafAccountIds = accountIds.stream()
                .filter(id -> !leafAccountIds.contains(id))
                .collect(Collectors.toSet());

        if (!nonLeafAccountIds.isEmpty()) {
            List<ErpAccountDTO> nonLeafAccounts = listAccountByIds(cid, uid, nonLeafAccountIds);
            List<String> nonLeafAccountCodes = nonLeafAccounts.stream()
                    .map(ErpAccountDTO::getAccountCode)
                    .distinct()
                    .collect(Collectors.toList());
            throw new BusinessException(errorMessage("account_is_not_leaf_account", String.join(", ", nonLeafAccountCodes)));
        }
    }


    //-------------------------------------------------Customer-------------------------------------------------
    public List<CustomerDTO> getAllCustomerByCid(Long cid, String uid) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);
        headers.set("status", String.valueOf(Constants.STATE_ACTIVE));

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/crm-customer/get-all");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {
        };

        List<Map<String, Object>> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        List<CustomerDTO> customerDTOS = new ArrayList<>();

        return mapDataForCrmCustomer(result);
    }

    public List<CustomerDTO> mapDataForCrmCustomer(List<Map<String, Object>> result) {
        List<CustomerDTO> customerDTOS = new ArrayList<>();
        for (Map<String, Object> rs : result) {
            CustomerDTO customerDTO = new CustomerDTO();
            customerDTO.setAccountCode((String) rs.get("accountCode"));
            customerDTO.setAccountName((String) rs.get("accountName"));
            customerDTO.setId(Long.parseLong(rs.get("id").toString()));
            customerDTO.setAddress1((String) rs.get("accountAddress"));
            customerDTO.setAddress2((String) rs.get("accountAddress"));
            customerDTO.setContactName((String) rs.get("contactName"));
            customerDTO.setContactPhone((String) rs.get("accountPhone"));
            customerDTO.setTaxCode((String) rs.get("taxCode"));
            customerDTO.setBankAccount((String) rs.get("bankAccount"));
            customerDTO.setInvoiceReceiveEmail((String) rs.get("invoiceReceiveEmail"));

            customerDTOS.add(customerDTO);
        }
        return customerDTOS;
    }

    public CustomerDTO mapDataForCrmCustomer(Map<String, Object> rs) {
        CustomerDTO customerDTO = new CustomerDTO();
        customerDTO.setAccountCode((String) rs.get("accountCode"));
        customerDTO.setAccountName((String) rs.get("accountName"));
        customerDTO.setId(Long.parseLong(rs.get("id").toString()));
        customerDTO.setAccountAddress((String) rs.get("accountAddress"));
        customerDTO.setAccountPhone((String) rs.get("accountPhone"));
        customerDTO.setTaxCode((String) rs.get("taxCode"));

        return customerDTO;
    }

    public List<CustomerDTO> listCustomerByIds(Long cid, String uid, Set<Long> customerIds) {

        var customerIdsParam = String.join(",", customerIds.stream().map(String::valueOf).toArray(String[]::new));


        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/crm-customer/search-by-ids").queryParam("ids", customerIdsParam);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {
        };

        List<Map<String, Object>> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        List<CustomerDTO> customerDTOS = new ArrayList<>();

        return mapDataForCrmCustomer(result);

    }

    public List<CustomerDTO> listCustomer(Long cid, String uid) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/crm-customer/get-all");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {
        };

        List<Map<String, Object>> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        List<CustomerDTO> customerDTOS = new ArrayList<>();

        return mapDataForCrmCustomer(result);
    }

    public CustomerDTO getCustomerById(Long cid, String uid, Long id) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/crm-customer/" + id.toString());
        var responseType = new ParameterizedTypeReference<BaseResponse<Map<String, Object>>>() {
        };

        Map<String, Object> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        List<CustomerDTO> customerDTOS = new ArrayList<>();

        return mapDataForCrmCustomer(result);
    }

    public com.xdp.erp.accounting.dto.CustomerDTO getCustomerByIdFromCrm(
            Long cid, String uid, Long id) {

        RestTemplate restTemplate = new RestTemplate();

        HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));

        HttpEntity<Void> requestHttp = new HttpEntity<>(headers);

        String url = ErpMDServiceURL + "/crm-customer/" + id;

        ParameterizedTypeReference<BaseResponse<com.xdp.erp.accounting.dto.CustomerDTO>> responseType =
                new ParameterizedTypeReference<>() {};

        try {
            ResponseEntity<BaseResponse<com.xdp.erp.accounting.dto.CustomerDTO>> response =
                    restTemplate.exchange(url, HttpMethod.GET, requestHttp, responseType);

            BaseResponse<com.xdp.erp.accounting.dto.CustomerDTO> body = response.getBody();

            if (body == null || body.getData() == null) {
                return null;
            }

            return body.getData();

        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            return null;
        }
    }


    //-------------------------------------------------Tax-------------------------------------------------
    public List<TaxCoaDTO> listTaxCoa(Long cid, String uid) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/tax-coa/get-all");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<TaxCoaDTO>>>() {
        };


        List<TaxCoaDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();


        return result;
    }

    public List<TaxDTO> listTax(Long cid, String uid) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/tax/list");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<TaxDTO>>>() {
        };


        List<TaxDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();


        return result;
    }

    public List<TaxCoaDTO> listTaxCoaDTO(Long cid, String uid, List<Long> taxIds) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        HttpEntity requestHttp = new HttpEntity<>(taxIds, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/tax-coa/list");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<TaxCoaDTO>>>() {
        };

        List<TaxCoaDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.POST, requestHttp, responseType);
        var body = response.getBody();
        result = body != null ? body.getData() : new ArrayList<>();
        return result;
    }

    //-------------------------------------------------Vendor-------------------------------------------------
    public List<VendorDTO> getAllVendorByCid(Long cid, String uid) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);
        headers.set("status", String.valueOf(Constants.STATE_ACTIVE));

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/scm/vendor/get-all");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {
        };

        List<Map<String, Object>> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        return mapToSCMVendor(result);
    }

    public List<VendorDTO> mapToSCMVendor(List<Map<String, Object>> result) {
        List<VendorDTO> vendorDTOS = new ArrayList<>();
        for (Map<String, Object> rs : result) {
            VendorDTO vendorDTO = new VendorDTO();
            vendorDTO.setVendorCode((String) rs.get("code"));
            vendorDTO.setVendorName((String) rs.get("nameViPri"));
            vendorDTO.setId(Long.parseLong(rs.get("id").toString()));
            vendorDTO.setAddress1((String) rs.get("address1"));
            vendorDTO.setAddress2((String) rs.get("address2"));
            vendorDTO.setTaxCode((String) rs.get("taxCode"));
            vendorDTOS.add(vendorDTO);
        }
        return vendorDTOS;
    }

    public VendorDTO mapToSCMVendor(Map<String, Object> rs) {
        VendorDTO vendorDTO = new VendorDTO();
        vendorDTO.setVendorCode((String) rs.get("code"));
        vendorDTO.setVendorName((String) rs.get("nameViPri"));
        vendorDTO.setId(Long.parseLong(rs.get("id").toString()));
        vendorDTO.setAddress1((String) rs.get("address1"));
        vendorDTO.setAddress2((String) rs.get("address2"));
        vendorDTO.setTaxCode((String) rs.get("taxCode"));
        return vendorDTO;
    }

    public List<VendorDTO> listVendor(Long cid, String uid) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/scm/vendor/get-all");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {
        };

        List<Map<String, Object>> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        return mapToSCMVendor(result);
    }

    public List<VendorDTO> findByVendorIds(Long cid, String uid, Set<Long> vendorIds) {

        var vendorIdsParam = String.join(",", vendorIds.stream().map(String::valueOf).toArray(String[]::new));

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/scm/vendor/search-by-ids").queryParam("ids", vendorIdsParam);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {
        };

        List<Map<String, Object>> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        return mapToSCMVendor(result);
    }


    public VendorDTO findVendorById(Long cid, String uid, Long vendorId) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/scm/vendor/" + vendorId);
        var responseType = new ParameterizedTypeReference<BaseResponse<Map<String, Object>>>() {
        };

        Map<String, Object> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        return mapToSCMVendor(result);
    }

    /** NCC gắn với nhân viên (vendor.uidStaff = uid tài khoản nhân viên); null nếu chưa khai báo. */
    public VendorDTO findVendorByUidStaff(Long cid, String uid, String uidStaff) {
        RestTemplate restTemplate = new RestTemplate();
        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/scm/vendor/by-uid-staff")
                .queryParam("uidStaff", uidStaff);
        var responseType = new ParameterizedTypeReference<BaseResponse<Map<String, Object>>>() {
        };
        var response = restTemplate.exchange(builder.encode().build().toUri(), HttpMethod.GET, new HttpEntity<>(headers), responseType);
        var body = response.getBody();
        return body == null || body.getData() == null ? null : mapToSCMVendor(body.getData());
    }

    /** Id khách hàng gắn với nhân viên (customer.uidStaff = uid tài khoản nhân viên); null nếu chưa khai báo. */
    public Long findCustomerIdByUidStaff(Long cid, String uid, String uidStaff) {
        RestTemplate restTemplate = new RestTemplate();
        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/crm-customer/by-uid-staff")
                .queryParam("uidStaff", uidStaff);
        var responseType = new ParameterizedTypeReference<BaseResponse<Map<String, Object>>>() {
        };
        var response = restTemplate.exchange(builder.encode().build().toUri(), HttpMethod.GET, new HttpEntity<>(headers), responseType);
        var body = response.getBody();
        Object id = body == null || body.getData() == null ? null : body.getData().get("id");
        return id == null ? null : Long.valueOf(id.toString());
    }

    /** uid tài khoản người dùng (userMappingId) của nhân viên HCM; null nếu không tìm thấy / chưa gắn tài khoản. */
    public String getEmployeeUserMappingId(Long cid, String uid, Long employeeId) {
        RestTemplate restTemplate = new RestTemplate();
        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);
        headers.setContentType(MediaType.APPLICATION_JSON);
        Map<String, Object> payload = new HashMap<>();
        payload.put("ids", List.of(employeeId));
        var responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {
        };
        var response = restTemplate.exchange(ErpMDServiceURL + "/hcm_employee/getByIds", HttpMethod.POST,
                new HttpEntity<>(payload, headers), responseType);
        var body = response.getBody();
        if (body == null || body.getData() == null) {
            return null;
        }
        return body.getData().stream()
                .filter(x -> x != null && x.get("userMappingId") != null)
                .map(x -> x.get("userMappingId").toString())
                .filter(s -> !s.isBlank())
                .findFirst()
                .orElse(null);
    }

    public VendorDTO saveVendor(Long cid, String uid, VendorDTO vendor) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);


        HttpEntity requestHttp = new HttpEntity<>(vendor, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/scm/vendor/");
        var responseType = new ParameterizedTypeReference<BaseResponse<Map<String, Object>>>() {
        };

        Map<String, Object> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        return mapToSCMVendor(result);

    }


    //-------------------------------------------------ExchangeRate-------------------------------------------------

    public ExchangeRateDTO getBaseExchangeRate(Long cid, String uid) {
        Log.info("---->cid: " + cid + " uid: " + uid);
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/exchange-rate/get-base-exchange-rate");
        var responseType = new ParameterizedTypeReference<BaseResponse<ExchangeRateDTO>>() {
        };

        ExchangeRateDTO result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<ExchangeRateDTO> listExchangeRateByIds(Long cid, String uid, List<Long> exchangeRateIds) {

        var exchangeRateIdsParam = String.join(",", exchangeRateIds.stream().map(String::valueOf).toArray(String[]::new));

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/exchange-rate/searchByIds").queryParam("ids", exchangeRateIdsParam);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ExchangeRateDTO>>>() {
        };

        List<ExchangeRateDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<ExchangeRateDTO> getExchangeRateByCurrencyIds(Long cid, String uid, List<Long> currencyIds) {

        var currencyIdsParam = String.join(",", currencyIds.stream().map(String::valueOf).toArray(String[]::new));

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/exchange-rate/get-exchange-rate-by-currency").queryParam("currencyIds", currencyIdsParam);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ExchangeRateDTO>>>() {
        };

        List<ExchangeRateDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<UnitDTO> getListUnitDTOByIds(Long cid, String uid, List<Long> ids) {
        RestTemplate restTemplate = new RestTemplate();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        HttpEntity<List<Long>> requestHttp = new HttpEntity<>(ids, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/unit/ids");
        ParameterizedTypeReference<BaseResponse<List<UnitDTO>>> responseType =
                new ParameterizedTypeReference<>() {};

        ResponseEntity<BaseResponse<List<UnitDTO>>> response =
                restTemplate.exchange(builder.build().toUri(), HttpMethod.POST, requestHttp, responseType);

        BaseResponse<List<UnitDTO>> body = response.getBody();
        return body != null ? body.getData() : Collections.emptyList();
    }


    public List<ExchangeRateDTO> getExchangeRateByDate(Long cid, String uid, Instant postingDate, HashSet<Long> currencyIdList, Long exchangeRateTypeId) {
        SimpleDateFormat simpleDateFormat = new SimpleDateFormat("yyyy/MM/dd");
        String dateParam = simpleDateFormat.format(postingDate);

        String currencyIds = String.join(",", currencyIdList.stream().map(String::valueOf).toArray(String[]::new));

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/exchange-rate/get-by-date")
                .queryParam("postingDate", dateParam)
                .queryParam("currencyId", currencyIds)
                .queryParam("exchangeRateTypeId", exchangeRateTypeId);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ExchangeRateDTO>>>() {
        };

        List<ExchangeRateDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public ExchangeRateDTO getExchangeRate(Long cid, String uid, Long exchangeRateId) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/exchange-rate/" + exchangeRateId);
        var responseType = new ParameterizedTypeReference<BaseResponse<ExchangeRateDTO>>() {
        };


        ExchangeRateDTO result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();


        return result;
    }


    //-------------------------------------------------Period-------------------------------------------------


    public Map<String, Integer> findPeriodNumberByIdAndCompanyIdAndStatus(String uid, Long cid, Long id) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("cid", String.valueOf(cid));
        headers.set("uid", uid);
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/period/get-by-period-number/" + id);
        var responseType = new ParameterizedTypeReference<BaseResponse<Map<String, Integer>>>() {
        };

        Map<String, Integer> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<Map<String, Integer>> findAllPeriodNumberByIdAndCompanyIdAndStatus(
            String uid,
            Long cid,
            List<Long> ids
    ) {

        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }

        RestTemplate restTemplate = new RestTemplate();

        HttpHeaders headers = new HttpHeaders();
        headers.set("cid", String.valueOf(cid));
        headers.set("uid", uid);
        headers.set("key", ErpMDServiceKey);
        headers.setContentType(MediaType.APPLICATION_JSON);

        Map<String, Object> body = new HashMap<>();
        body.put("ids", ids);

        HttpEntity<Map<String, Object>> requestHttp =
                new HttpEntity<>(body, headers);

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(ErpMDServiceURL + "/erp/period/get-by-period-number");

        ParameterizedTypeReference<BaseResponse<List<Map<String, Integer>>>> responseType =
                new ParameterizedTypeReference<>() {};

        var response = restTemplate.exchange(
                builder.toUriString(),
                HttpMethod.POST,
                requestHttp,
                responseType
        );

        BaseResponse<List<Map<String, Integer>>> responseBody = response.getBody();

        if (responseBody == null || responseBody.getData() == null) {
            return Collections.emptyList();
        }

        return responseBody.getData();
    }


    public List<ExtendPeriodDTO> getPeriodByIdAndModuleId(Long cid, String uid, Long periodId, Long moduleId) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/period/module").queryParam("periodId", periodId).queryParam("moduleId", moduleId);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ExtendPeriodDTO>>>() {
        };


        List<ExtendPeriodDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();


        return result;
    }

    public List<ExtendPeriodDTO> getPeriodByFiscalYearId(Long cid, String uid, Long fiscalYearId) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/period/fiscal-year/" + fiscalYearId);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ExtendPeriodDTO>>>() {
        };


        List<ExtendPeriodDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<PeriodDTO> getBeforePeriod(Long cid, String uid, Long periodId) {


        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/period/get-before-period").queryParam("period", periodId);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<PeriodDTO>>>() {
        };

        List<PeriodDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<PeriodDTO> getBetweenPeriod(Long cid, String uid, Instant fromDate, Instant toDate) {

        SimpleDateFormat simpleDateFormat = new SimpleDateFormat("yyyy/MM/dd");

        String fromDateParam = fromDate.toString();

        String toDateParam = toDate.toString();

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/period/get-between-period").queryParam("fromDate", fromDateParam).queryParam("toDate", toDateParam);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<PeriodDTO>>>() {
        };

        List<PeriodDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<PeriodDTO> getAfterPeriod(Long cid, String uid, Long periodId) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/period/get-after-period").queryParam("period", periodId);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<PeriodDTO>>>() {
        };

        List<PeriodDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }


    public PeriodDTO getPeriodByDate(Long cid, String uid, Instant date) {

        SimpleDateFormat simpleDateFormat = new SimpleDateFormat("yyyy/MM/dd");

        String dateParam = simpleDateFormat.format(Date.from(date));

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/period/get-by-date").queryParam("date", dateParam);
        var responseType = new ParameterizedTypeReference<BaseResponse<PeriodDTO>>() {
        };

        PeriodDTO result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<PeriodDTO> getBeforePeriodByDate(Long cid, String uid, Instant date) {
        String dateParam = date.toString();

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/period/get-before-period-by-date").queryParam("startDate", dateParam);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<PeriodDTO>>>() {
        };

        List<PeriodDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<PeriodDTO> getAllPeriodDTO(Long cid, String uid) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/period/get-all?status=1");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<PeriodDTO>>>() {
        };

        List<PeriodDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }


    public PeriodDTO getPeriod(Long cid, String uid, Long periodId) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/period/get-by-id/" + periodId);
        var responseType = new ParameterizedTypeReference<BaseResponse<PeriodDTO>>() {
        };


        PeriodDTO result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();


        return result;
    }

    public List<PeriodDTO> listPeriodByIds(Long cid, String uid, List<Long> ids) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        map.put("ids", ids);

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/period/ids");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<PeriodDTO>>>() {
        };

        List<PeriodDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.POST, requestHttp, responseType);
        var body = response.getBody();
        result = body != null ? body.getData() : new ArrayList<>();
        return result;
    }

    public List<FiscalYearDTO> listFiscalYearByIds(Long cid, String uid, List<Long> ids) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        map.put("ids", ids);

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/fiscal-year/ids");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<FiscalYearDTO>>>() {
        };

        List<FiscalYearDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.POST, requestHttp, responseType);
        var body = response.getBody();
        result = body != null ? body.getData() : new ArrayList<>();
        return result;
    }

    //-------------------------------------------------AccountRef-------------------------------------------------
    public List<AccountForwardDTO> getAccountRefBySobId(Long cid, String uid, Long sobId) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/account-forward/account-forward-ref/" + sobId);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<AccountForwardDTO>>>() {
        };


        List<AccountForwardDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();


        return result;
    }

    //-------------------------------------------------SalePerson-------------------------------------------------
    public ExtendSalePersonDTO getSalePersonByUid(Long cid, String uid) {
        RestTemplate restTemplate = new RestTemplate();
        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);
        Map<String, Object> map = new HashMap<>();
        HttpEntity requestHttp = new HttpEntity<>(map, headers);
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/hcm_employee/get-by-uid");
        var responseType = new ParameterizedTypeReference<BaseResponse<ExtendSalePersonDTO>>() {
        };
        ExtendSalePersonDTO result = null;
        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        return result;
    }

    public List<SalePersonDTO> getSalePersonByIds(Long cid, String uid, List<Long> ids) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/sale-person/search-by-ids").queryParam("ids", String.join(",", ids.stream().map(String::valueOf).toArray(String[]::new)));
        var responseType = new ParameterizedTypeReference<BaseResponse<List<SalePersonDTO>>>() {
        };


        List<SalePersonDTO> result = new ArrayList<>();

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();


        return result;
    }

    //-------------------------------------------------PaymentMethod-------------------------------------------------
    public List<PaymentMethodDTO> getAllPaymentMethod(Long cid, String uid) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/payment-method/get-all");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {
        };

        List<Map<String, Object>> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        List<PaymentMethodDTO> paymentMethodDTOS = new ArrayList<>();
        for (var rs : result) {
            PaymentMethodDTO paymentMethodDTO = MapperUtils.map(rs, PaymentMethodDTO.class);
            paymentMethodDTOS.add(paymentMethodDTO);
        }
        return paymentMethodDTOS;
    }


    //-------------------------------------------------DocumentType-------------------------------------------------
    public DocumentTypeDTO getDocumentType(Long cid, String uid, Long documentTypeId) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/document-type/" + documentTypeId.toString());
        var responseType = new ParameterizedTypeReference<BaseResponse<DocumentTypeDTO>>() {
        };


        DocumentTypeDTO result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();


        return result;
    }

    public DocumentTypeDTO getDocumentTypeById(Long cid, String uid, Long documentTypeId) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/document-type/" + documentTypeId).queryParam("id", documentTypeId);
        var responseType = new ParameterizedTypeReference<BaseResponse<DocumentTypeDTO>>() {
        };

        DocumentTypeDTO result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<DocumentTypeDTO> getListDocumentTypes(Long cid, String uid, Set<Long> documentTypeIds) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();
        map.put("ids", documentTypeIds);

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "//list-by-ids");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<DocumentTypeDTO>>>() {
        };

        List<DocumentTypeDTO> result;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.POST, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<DocumentTypeDTO> getAllDocumentType(Long cid, String uid) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/document-type/list/all");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {
        };

        List<Map<String, Object>> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        List<DocumentTypeDTO> documentTypeDTOS = new ArrayList<>();
        for (var rs : result) {
            DocumentTypeDTO documentTypeDTO = MapperUtils.map(rs, DocumentTypeDTO.class);
            documentTypeDTOS.add(documentTypeDTO);
        }
        return documentTypeDTOS;
    }

    //-------------------------------------------------AccountForward-------------------------------------------------

    public List<Map<String, Object>> getListAccountForward(Long cid, String uid) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/account-forward/list");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {
        };


        List<Map<String, Object>> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    //-------------------------------------------------InvoiceFormat-------------------------------------------------
    public InvoiceFormatLogDTO createInvoiceFormatLog(Long cid, String uid, InvoiceFormatLogDTO dto) {
        RestTemplate restTemplate = new RestTemplate();
        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);
        Map<String, Object> map = new HashMap<>();
        map.put("headerTransId", dto.getHeaderTransId());
        map.put("invoiceFormatId", dto.getInvoiceFormatId());
        HttpEntity requestHttp = new HttpEntity<>(map, headers);
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/invoice-format-log");
        var responseType = new ParameterizedTypeReference<BaseResponse<InvoiceFormatLogDTO>>() {};
        InvoiceFormatLogDTO result = null;
        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.POST, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        return result;

    }

    //-------------------------------------------------Report-------------------------------------------------

    public ReportDTO getReportById(Long cid, String uid, Long reportId) {
        String url = ErpMDServiceURL + "/report/" + reportId;
        try {
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);

            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<ReportDTO>>() {
                    });
            if (ObjectUtils.isEmpty(response.getBody())) {
                return new ReportDTO();
            }
            return response.getBody().getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            throw new RuntimeException(e.getMessage());
        }
    }

    //-------------------------------------------------ReportCriteria-------------------------------------------------
    public List<ReportCriteriaDTO> getReportCriteriaByReportId(String uid, Long cid, Long reportId) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/report-criteria/get-by-report-id/" + reportId);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {
        };

        List<Map<String, Object>> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        List<ReportCriteriaDTO> criteriaDTOS = new ArrayList<>();
        for (Map<String, Object> rs : result) {
            ReportCriteriaDTO criteriaDTO = new ReportCriteriaDTO();
            criteriaDTO.setId(Long.parseLong(rs.get("id").toString()));
            criteriaDTO.setDisclosure((String) rs.get("disclosure"));
            criteriaDTO.setCriteriaName((String) rs.get("criteriaName"));
            criteriaDTO.setCriteriaCode((String) rs.get("criteriaCode"));
            criteriaDTO.setIsBold((Boolean) rs.get("isBold"));
            criteriaDTO.setIsItalic((Boolean) rs.get("isItalic"));
            criteriaDTO.setBsType((Integer) rs.get("bsType"));
            criteriaDTO.setPnlType((Integer) rs.get("pnlType"));
            criteriaDTO.setCompareWith((Long) rs.get("compareWith"));
            if (rs.get("parentId") != null) {
                criteriaDTO.setParentId(Long.parseLong(rs.get("parentId").toString()));
            }
            criteriaDTO.setStatus((Integer) rs.get("status"));
            criteriaDTOS.add(criteriaDTO);
        }
        return criteriaDTOS;
    }

    public List<AccountCriteriaDTO> getAccountCriteriaByCriteriaReportIds(Long cid, List<Long> reportCriteriaIds) {
        String reportCriteriaParam = String.join(",", reportCriteriaIds.stream().map(String::valueOf).toArray(String[]::new));

        RestTemplate restTemplate = new RestTemplate();
        final HttpHeaders headers = new HttpHeaders();

        headers.set("cid", String.valueOf(cid));
        headers.set("uid", "system");
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/account-criteria/getByListCriteriaId").queryParam("ids", reportCriteriaParam);

        var responseType = new ParameterizedTypeReference<BaseResponse<List<AccountCriteriaDTO>>>() {
        };

        List<AccountCriteriaDTO> result;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);

        var body = response.getBody();

        result = body.getData();

        return result;
    }

    //-------------------------------------------------SOB-------------------------------------------------
    public List<SetOfBookDTO> getAllSobByCoaIds(Long cid, String uid, Set<Long> coaIds) {
        String coaIdStr = String.join(",", coaIds.stream().map(String::valueOf).toArray(String[]::new));
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/set-of-book/get-by-coaIds").queryParam("coaIds", coaIdStr);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<SetOfBookDTO>>>() {
        };

        List<SetOfBookDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        return result;
    }

    public List<ErpAccountDTO> getAccountBySobIdAndTransTypeId(Long cid, String uid, Long sobId, Long transTypeId) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("cid", String.valueOf(cid));
        headers.set("uid", uid);
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(ErpMDServiceURL + "/erp/account/get-by-sobId-and-trans-typeId")
                .queryParam("sobId", sobId)
                .queryParam("transTypeId", transTypeId);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ErpAccountDTO>>>() {
        };

        List<ErpAccountDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public TransCoaDTO getTransCoaBySobIdAndTransactionTypeId(Long cid, String uid, Long sobId, Long transTypeId) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("cid", String.valueOf(cid));
        headers.set("uid", uid);
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(ErpMDServiceURL + "/erp/trans-coa/get-by-sobId-and-transTypeId")
                .queryParam("sobId", sobId)
                .queryParam("transTypeId", transTypeId);
        var responseType = new ParameterizedTypeReference<BaseResponse<TransCoaDTO>>() {
        };

        TransCoaDTO result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<TransCoaDTO> getTransCoaByCode(Long cid, String uid, String transTypeCode) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("cid", String.valueOf(cid));
        headers.set("uid", uid);
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();
        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        // 1. Keep the placeholder in the URL string
        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(ErpMDServiceURL + "/erp/trans-coa/list-trans-by-code/{transactionTypeCode}");

        var responseType = new ParameterizedTypeReference<BaseResponse<List<TransCoaDTO>>>() {};

        // 2. Pass the variable into buildAndExpand to fill the placeholder
        var response = restTemplate.exchange(
                builder.buildAndExpand(transTypeCode).toUri(),
                HttpMethod.GET,
                requestHttp,
                responseType
        );

        return response.getBody().getData();
    }

    public List<TransCoaDTO> getTransCoaById(Long cid, String uid, Long transTypeId) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("cid", String.valueOf(cid));
        headers.set("uid", uid);
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();
        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        // 1. Keep the placeholder in the URL string
        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(ErpMDServiceURL + "/erp/trans-coa/list-trans/{transTypeId}");

        var responseType = new ParameterizedTypeReference<BaseResponse<List<TransCoaDTO>>>() {};

        // 2. Pass the variable into buildAndExpand to fill the placeholder
        var response = restTemplate.exchange(
                builder.buildAndExpand(transTypeId).toUri(),
                HttpMethod.GET,
                requestHttp,
                responseType
        );

        return response.getBody().getData();
    }

    public List<ProcessAutoGetAccountDTO> processGetTransCoaBySobIdAndTransactionTypeId(Long cid, String uid, Long sobId, Long transTypeId) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("cid", String.valueOf(cid));
        headers.set("uid", uid);
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(ErpMDServiceURL + "/erp/account/process-get-by-sobId-and-trans-typeId")
                .queryParam("sobId", sobId)
                .queryParam("transTypeId", transTypeId);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ProcessAutoGetAccountDTO>>>() {
        };

        List<ProcessAutoGetAccountDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<TransactionTypeDTO> getAllTransactionType(Long cid, String uid) {
        RestTemplate restTemplate = new RestTemplate();
        final HttpHeaders headers = new HttpHeaders();
        headers.set("cid", String.valueOf(cid));
        headers.set("uid", uid);
        headers.set("key", ErpMDServiceKey);
        Map<String, Object> map = new HashMap<>();
        HttpEntity requestHttp = new HttpEntity<>(map, headers);
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/transaction-type/list");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<TransactionTypeDTO>>>() {};
        List<TransactionTypeDTO> result = null;
        var response = restTemplate.exchange(builder.buildAndExpand().toUri(),
                HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<TransactionTypeDTO> getTransactionTypeDTOs(Long cid, String uid) {
        String url = ErpMDServiceURL + "/erp/transaction-type/list";
        try {
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);
            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<List<TransactionTypeDTO>>>() {
                    });
            if (ObjectUtils.isEmpty(response.getBody())) {
                return new ArrayList<>();
            }
            return response.getBody().getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            throw new RuntimeException(e.getMessage());
        }
    }

    public List<CashflowTypeDTO> getAllCashflowTypes(Long cid, String uid) {
        String url = ErpMDServiceURL + "/erp/cashflow-types/get-all";
        try {
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);
            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<List<CashflowTypeDTO>>>() {
                    });
            if (ObjectUtils.isEmpty(response.getBody()) || ObjectUtils.isEmpty(response.getBody().getData())) {
                return new ArrayList<>();
            }
            return response.getBody().getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            return new ArrayList<>();
        }
    }

    public List<TermDTO> getTermDTOs(Long cid, String uid) {
            String url = ErpMDServiceURL + "/erp/term/list";
        try {
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);
            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<List<TermDTO>>>() {
                    });
            if (ObjectUtils.isEmpty(response.getBody())) {
                return new ArrayList<>();
            }
            return response.getBody().getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            throw new RuntimeException(e.getMessage());
        }
    }

    public List<TaxDTO> getTaxDTOs(Long cid, String uid, Set<Long> ids) {
        String url = ErpMDServiceURL + "/erp/tax/list-by-ids";
        try {
            HttpMethod method = HttpMethod.POST;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);

            Map<String, Object> payload = new HashMap<>();
            payload.put("ids", ids);

            var request = new HttpEntity<>(payload, headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<List<TaxDTO>>>() {
                    });
            if (ObjectUtils.isEmpty(response.getBody())) {
                return new ArrayList<>();
            }
            return response.getBody().getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            throw new RuntimeException(e.getMessage());
        }
    }

    public SetOfBookDTO getSetOfBookDTO(Long cid, String uid, Long sobId) {
        String url = ErpMDServiceURL + "/erp/set-of-book/" + sobId;
        try {
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);

            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<SetOfBookDTO>>() {
                    });
            if (ObjectUtils.isEmpty(response.getBody())) {
                return new SetOfBookDTO();
            }
            return response.getBody().getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            throw new RuntimeException(e.getMessage());
        }
    }

    public List<SetOfBookDTO> getSetOfBookDTOs(Long cid, String uid) {
        String url = ErpMDServiceURL + "/erp/set-of-book/search-all";
        try {
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);

            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<List<SetOfBookDTO>>>() {
                    });
            if (ObjectUtils.isEmpty(response.getBody())) {
                return new ArrayList<>();
            }
            return response.getBody().getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            throw new RuntimeException(e.getMessage());
        }
    }

    public List<AccountChartDTO> getAccountChartDTOs(Long cid, String uid) {
        String url = ErpMDServiceURL + "/erp/account-chart/list";
        try {
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);

            Map<String, Object> params = new HashMap<>();
            params.put("page", 0);
            params.put("pageSize", 999);
            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<List<AccountChartDTO>>>() {
                    }, params);

            BaseResponse<List<AccountChartDTO>> resp = response.getBody();
            if (ObjectUtils.isEmpty(resp)) {
                return new ArrayList<>();
            }

            return resp.getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            throw new RuntimeException(e.getMessage());
        }
    }

    public List<ManagementAccountingDTO> getAccountManagementDTOs(Long cid, String uid) {
        String url = ErpMDServiceURL + "/erp/management-accounting/list";
        try {
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);

            Map<String, Object> params = new HashMap<>();
            params.put("page", 0);
            params.put("pageSize", 999);
            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<List<ManagementAccountingDTO>>>() {
                    }, params);

            BaseResponse<List<ManagementAccountingDTO>> resp = response.getBody();
            if (ObjectUtils.isEmpty(resp)) {
                return new ArrayList<>();
            }

            return resp.getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            throw new RuntimeException(e.getMessage());
        }
    }

    public List<FiscalYearDTO> getFiscalYearDTOs(Long cid, String uid) {
        String url = ErpMDServiceURL + "/erp/fiscal-year/list";
        try {
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);

            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<List<FiscalYearDTO>>>() {
                    });

            BaseResponse<List<FiscalYearDTO>> resp = response.getBody();
            if (ObjectUtils.isEmpty(resp)) {
                return new ArrayList<>();
            }

            return resp.getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            throw new RuntimeException(e.getMessage());
        }
    }

    public List<Object> getAllFiscalYearDTOs(Long cid, String uid) {
        String url = ErpMDServiceURL + "/erp/fiscal-year/list-all";
        try {
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);

            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<List<Object>>>() {
                    });

            BaseResponse<List<Object>> resp = response.getBody();
            if (ObjectUtils.isEmpty(resp)) {
                return new ArrayList<>();
            }

            return resp.getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            throw new RuntimeException(e.getMessage());
        }
    }

    public FiscalYearDTO getFiscalYearDTO(Long cid, String uid, Long id) {
        String url = ErpMDServiceURL + "/erp/fiscal-year/" + id;
        try {
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);

            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<FiscalYearDTO>>() {
                    });

            BaseResponse<FiscalYearDTO> resp = response.getBody();
            if (ObjectUtils.isEmpty(resp)) {
                return new FiscalYearDTO();
            }

            return resp.getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            throw new RuntimeException(e.getMessage());
        }
    }

    public List<BankDTO> getBankDTOs(Long cid, String uid) {
        String url = ErpMDServiceURL + "/bank/list";
        try {
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);

            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<List<BankDTO>>>() {
                    });

            BaseResponse<List<BankDTO>> resp = response.getBody();
            if (ObjectUtils.isEmpty(resp)) {
                return new ArrayList<>();
            }

            return resp.getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            throw new RuntimeException(e.getMessage());
        }
    }

    public BankDTO findBankDTOById(Long cid, String uid, Long id) {
        String url = ErpMDServiceURL + "/bank/" + id;
        try {
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);

            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<BankDTO>>() {
                    });

            BaseResponse<BankDTO> resp = response.getBody();
            if (ObjectUtils.isEmpty(resp)) {
                return null;
            }

            return resp.getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            throw new RuntimeException(e.getMessage());
        }
    }

    public List<HouseBankDTO> getHouseBankDTOs(Long cid, String uid) {
        String url = ErpMDServiceURL + "/erp/house-bank/list-all";
        try {
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);

            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<List<HouseBankDTO>>>() {
                    });

            BaseResponse<List<HouseBankDTO>> resp = response.getBody();
            if (ObjectUtils.isEmpty(resp)) {
                return new ArrayList<>();
            }

            return resp.getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            throw new RuntimeException(e.getMessage());
        }
    }

    public HouseBankDTO findHouseBankDTOById(Long cid, String uid, Long id) {
        String url = ErpMDServiceURL + "/erp/house-bank/" + id;
        try {
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);

            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<HouseBankDTO>>() {
                    });

            BaseResponse<HouseBankDTO> resp = response.getBody();
            if (ObjectUtils.isEmpty(resp)) {
                return null;
            }

            return resp.getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            throw new RuntimeException(e.getMessage());
        }
    }

    public CustomerDTO findCustomerDTOById(Long cid, String uid, Long id) {
        String url = ErpMDServiceURL + "/crm-customer/" + id;
        try {
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);

            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<CustomerDTO>>() {
                    });

            BaseResponse<CustomerDTO> resp = response.getBody();
            if (ObjectUtils.isEmpty(resp)) {
                return null;
            }

            return resp.getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            throw new RuntimeException(e.getMessage());
        }
    }

    public com.xdp.erp.accounting.dto.CustomerDTO saveCustomer(
            Long cid, String uid, com.xdp.erp.accounting.dto.CustomerDTO customer) {

        RestTemplate restTemplate = new RestTemplate();

        HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));

        HttpEntity<com.xdp.erp.accounting.dto.CustomerDTO> requestHttp =
                new HttpEntity<>(customer, headers);

        String url = ErpMDServiceURL + "/crm-customer/" + customer.getId();

        ParameterizedTypeReference<BaseResponse<com.xdp.erp.accounting.dto.CustomerDTO>> responseType =
                new ParameterizedTypeReference<>() {};

        try {

            ResponseEntity<BaseResponse<com.xdp.erp.accounting.dto.CustomerDTO>> response =
                    restTemplate.exchange(url, HttpMethod.PUT, requestHttp, responseType);

            BaseResponse<com.xdp.erp.accounting.dto.CustomerDTO> body = response.getBody();

            if (body == null || body.getData() == null) {
                return null;
            }

            return body.getData();

        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            throw new RuntimeException(e.getMessage());
        }
    }

    public VendorDTO findVendorDTOById(Long cid, String uid, Long id) {
        String url = ErpMDServiceURL + "/scm/vendor/" + id;
        try {
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);

            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<VendorDTO>>() {
                    });

            BaseResponse<VendorDTO> resp = response.getBody();
            if (ObjectUtils.isEmpty(resp)) {
                return null;
            }

            return resp.getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            return null;
        }
    }

    public List<ExtendPeriodDTO> getAllPeriod(Long cid, String uid) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("cid", String.valueOf(cid));
        headers.set("uid", uid);
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(ErpMDServiceURL + "/erp/period/get-all-period");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ExtendPeriodDTO>>>() {
        };

        List<ExtendPeriodDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(),
                HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<ExtendPeriodDTO> getAllPeriod(Long cid, String uid, Long moduleId) {
        return getAllPeriod(cid, uid).stream().filter(p -> Objects.equals(p.getModuleId(), moduleId)).collect(Collectors.toList());
    }


    public List<ExtendTransCoaDTO> getAllExtendTransCoa(Long cid, String uid) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("cid", String.valueOf(cid));
        headers.set("uid", uid);
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(ErpMDServiceURL + "/erp/trans-coa/get-extend-coa");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {
        };

        List<Map<String, Object>> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        List<ExtendTransCoaDTO> extendTransCoaDTOS = new ArrayList<>();
        for (Map<String, Object> rs : result) {
            ExtendTransCoaDTO extendTransCoaDTO = MapperUtils.map(rs, ExtendTransCoaDTO.class);
            extendTransCoaDTOS.add(extendTransCoaDTO);
        }
        return extendTransCoaDTOS;
    }

    public List<ExtendAccountDTO> getAllExtendAccount(Long cid, String uid) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("cid", String.valueOf(cid));
        headers.set("uid", uid);
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(ErpMDServiceURL + "/erp/account/get-list-extend-account");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {
        };

        List<Map<String, Object>> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        List<ExtendAccountDTO> extendAccountDTOS = new ArrayList<>();
        for (Map<String, Object> rs : result) {
            ExtendAccountDTO extendAccountDTO = MapperUtils.map(rs, ExtendAccountDTO.class);
            extendAccountDTOS.add(extendAccountDTO);
        }
        return extendAccountDTOS;
    }

    public PrintFormatDTO getPrintFormat(Long cid, String uid, Long printFormatId) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/print-format/" + printFormatId);
        var responseType = new ParameterizedTypeReference<BaseResponse<PrintFormatDTO>>() {
        };


        PrintFormatDTO result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return result;
    }

    public List<UnitDTO> listUnitByIds(Long cid, String uid, List<Long> ids) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        map.put("ids", ids);

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/unit/list?type=currency");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<UnitDTO>>>() {};

        List<UnitDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body != null ? body.getData() : new ArrayList<>();
        return result;
    }

    public UnitDTO getUnitById(Long cid, String uid, Long id) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();
        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/unit/" + id);
        var responseType = new ParameterizedTypeReference<BaseResponse<UnitDTO>>() {
        };

        UnitDTO result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body != null ? body.getData() : new UnitDTO();
        return result;
    }

    public List<SegmentValueDTO> listSegmentValueByIds(Long cid, String uid, List<Long> ids) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        map.put("ids", ids);

        HttpEntity requestHttp = new HttpEntity<>(map, headers);
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/segment-value/ids");

        var responseType = new ParameterizedTypeReference<BaseResponse<List<SegmentValueDTO>>>() {
        };

        List<SegmentValueDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.POST, requestHttp, responseType);
        var body = response.getBody();
        result = body != null ? body.getData() : new ArrayList<>();
        return result;
    }

    public List<SegmentValueDTO> getAllSegmentValue(Long cid, String uid) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        HttpEntity requestHttp = new HttpEntity<>(headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/segment-value/list");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<SegmentValueDTO>>>() {
        };

        List<SegmentValueDTO> result;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body != null ? body.getData() : new ArrayList<>();
        return result;
    }

    public List<Map<String, Object>> listCompanyInfo(Long cid, String uid) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/company/get-all?status=1");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {
        };

        List<Map<String, Object>> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body != null ? body.getData() : new ArrayList<>();
        return result;
    }

    public PrintFormatLogDTO createPrintFormatLog(Long cid, String uid, PrintFormatLogDTO dto) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);
        HttpEntity requestHttp = new HttpEntity<>(dto, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/print-format-log");

        var responseType = new ParameterizedTypeReference<BaseResponse<PrintFormatLogDTO>>() {
        };

        PrintFormatLogDTO result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.POST, requestHttp, responseType);

        var body = response.getBody();

        result = body.getData();

        return result;
    }

    public List<Map<String, Object>> getOrgByParents(Long cid, String uid, List<Long> ids) {
        try {
            URI uri = new URI(ErpMDServiceURL + "/organization/get-by-parents");
            HttpMethod method = HttpMethod.POST;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);
            Map<String, Object> body = new HashMap<>();
            if (!ids.isEmpty()) {
                body.put("ids", ids);
            }
            HttpEntity request = new HttpEntity<>(body, headers);
            ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>> responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {
            };
            ResponseEntity response = restTemplate.exchange(uri, method, request, responseType);
            BaseResponse<List<Map<String, Object>>> resp = (BaseResponse<List<Map<String, Object>>>) response.getBody();
            return resp.getData();
        } catch (Exception e) {
            throw new RuntimeException(e.getMessage());
        }
    }

    public List<OrganizationDTO> getOrgByIds(Long cid, String uid, List<Long> ids) {
        try {
            URI uri = new URI(ErpMDServiceURL + "/organization/list-by-ids");
            HttpMethod method = HttpMethod.POST;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);
            Map<String, Object> body = new HashMap<>();
            if (!ids.isEmpty()) {
                body.put("ids", ids);
            }
            HttpEntity request = new HttpEntity<>(body, headers);
            ParameterizedTypeReference<BaseResponse<List<OrganizationDTO>>> responseType = new ParameterizedTypeReference<BaseResponse<List<OrganizationDTO>>>() {
            };
            ResponseEntity response = restTemplate.exchange(uri, method, request, responseType);
            BaseResponse<List<OrganizationDTO>> resp = (BaseResponse<List<OrganizationDTO>>) response.getBody();
            return resp.getData();
        } catch (Exception e) {
            throw new RuntimeException(e.getMessage());
        }
    }

    public List<AutoFieldDTO> getAutoFieldByModuleIdAndFuncType(Long cid, String uid, Long moduleId, Integer funcType) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity requestEntity = new HttpEntity<>(headers);

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(ErpMDServiceURL + "/erp/auto-field/list").queryParam("moduleId", moduleId)
                .queryParam("funcType", funcType);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<AutoFieldDTO>>>() {
        };


        List<AutoFieldDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(),
                HttpMethod.GET, requestEntity, responseType);
        var body = response.getBody();
        result = body.getData();
        return result;
    }

    public List<Map<String, Object>> getParentAndChildAccountReportForTrialBalance(Long cid, String uid, Long reportId) {
        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = createHeader(uid, cid);

        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity requestEntity = new HttpEntity<>(headers);

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(ErpMDServiceURL + "/erp/report/list-trial-balance/" + reportId);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<Map<String, Object>>>>() {
        };

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(),
                HttpMethod.GET, requestEntity, responseType);
        var body = response.getBody();
        return body.getData();
    }


    //-------------------------------------------------Currency-------------------------------------------------
    public List<UnitDTO> getAllUnitCurrencyByCid(Long cid, String uid) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/unit/list?type=currency");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<UnitDTO>>>() {
        };

        List<UnitDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return MapperUtils.map(result, UnitDTO.class);
    }

    public List<CompanyCodeDTO> getListCompanyCode(Long cid, String uid) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/company/get-all?status=1");
        var responseType = new ParameterizedTypeReference<BaseResponse<List<CompanyCodeDTO>>>() {
        };

        List<CompanyCodeDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return MapperUtils.map(result, CompanyCodeDTO.class);
    }

    public Map<String, Object> getCompanyById(Long cid, String uid) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/company/get-by-currencyId");
        var responseType = new ParameterizedTypeReference<BaseResponse<Map<String, Object>>>() {
        };

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        Map<String, Object> result = body.getData();

        return result;
    }

    public List<ExchangeRateDTO> getListExchangeRateByIds(Long cid, String uid, String ids) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);

        Map<String, Object> map = new HashMap<>();

        HttpEntity requestHttp = new HttpEntity<>(map, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/erp/exchange-rate/searchByIds?ids=" + ids);
        var responseType = new ParameterizedTypeReference<BaseResponse<List<ExchangeRateDTO>>>() {
        };

        List<ExchangeRateDTO> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();

        return MapperUtils.map(result, ExchangeRateDTO.class);
    }


    public VendorDTO processAutoCreate(Long cid, String uid, VendorDTO dto) {

        RestTemplate restTemplate = new RestTemplate();

        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", ErpMDServiceKey);


        HttpEntity requestHttp = new HttpEntity<>(dto, headers);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(ErpMDServiceURL + "/scm/vendor/auto-create");

        var responseType = new ParameterizedTypeReference<BaseResponse<Map<String, Object>>>() {
        };

        Map<String, Object> result = null;

        var response = restTemplate.exchange(builder.buildAndExpand().toUri(), HttpMethod.GET, requestHttp, responseType);
        var body = response.getBody();
        result = body.getData();
        return mapToSCMVendor(result);

    }

    public List<ErpAccountDTO> getListErpContractByCid(Long cid, String uid) {
        String url = ErpMDServiceURL + "/erp/contract/get-list-by-company";
        try {
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);

            Map<String, Object> params = new HashMap<>();

            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<List<ErpAccountDTO>>>() {
                    }, params);

            BaseResponse<List<ErpAccountDTO>> resp = response.getBody();
            if (ObjectUtils.isEmpty(resp)) {
                return new ArrayList<>();
            }

            return resp.getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            throw new RuntimeException(e.getMessage());
        }
    }

    public ErpContractDTO getErpContractById(Long cid, String uid, Long id) {
        String url = ErpMDServiceURL + "/erp/contract/" + id;
        try {
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);

            Map<String, Object> params = new HashMap<>();

            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<ErpContractDTO>>() {
                    }, params);

            BaseResponse<ErpContractDTO> resp = response.getBody();
            if (ObjectUtils.isEmpty(resp)) {
                return null;
            }

            return resp.getData();
        } catch (Exception e) {
            log.error("---> ERP-MD-Service ---> Call API: [{}], Message Error: [{}]", url, e);
            throw new RuntimeException(e.getMessage());
        }
    }


}
