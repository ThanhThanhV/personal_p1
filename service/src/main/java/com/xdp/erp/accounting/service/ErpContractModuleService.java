package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.EContractCreditFacilityDTO;
import com.xdp.erp.accounting.dto.EContractDTO;
import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.exceptions.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;



@Service
@Transactional
@Slf4j
public class ErpContractModuleService {

    @Value("${nspace.service.e-contract.URL}")
    public String erpContractServiceURL;

    @Value("${nspace.service.e-contract.KEY}")
    public String erpContractServiceKey;

    protected HttpHeaders createHeader(String userId, Long companyId) {
        final HttpHeaders headers = new HttpHeaders();
        headers.set("uid", userId);
        headers.set("cid", String.valueOf(companyId));
        headers.set("key", erpContractServiceKey);
        return headers;
    }

    public EContractDTO getContractDetail(Long cid, String uid, Long contractId) {
        try {
            String url = erpContractServiceURL + "/contract/" + contractId;
            HttpMethod method = HttpMethod.GET;
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = createHeader(uid, cid);

            var request = new HttpEntity<>(headers);
            var response = restTemplate.exchange(url, method, request,
                    new ParameterizedTypeReference<BaseResponse<EContractDTO>>() {
                    });
            if (ObjectUtils.isEmpty(response.getBody())) {
                throw new BusinessException("Cannot-found-e-contract-with-id-" + contractId);
            }
            return response.getBody().getData();
        } catch (Exception e) {
            throw new RuntimeException(e.getMessage());
        }
    }

    /** Tổng hạn mức tín dụng của hợp đồng (theo hàng hoá hoặc TSĐB, do contract-service quyết định). */
    public EContractCreditFacilityDTO getCreditFacility(Long cid, String uid, Long contractId) {
        try {
            // includeDisbursed=false: kế toán chỉ cần tổng hạn mức (số đã giải ngân tự tính trong DB của
            // mình) — không để contract-service gọi ngược lại kế toán trong lúc đang giữ khoá giải ngân.
            String url = erpContractServiceURL + "/contract/" + contractId + "/credit-facility?includeDisbursed=false";
            var request = new HttpEntity<>(createHeader(uid, cid));
            var response = new RestTemplate().exchange(url, HttpMethod.GET, request,
                    new ParameterizedTypeReference<BaseResponse<EContractCreditFacilityDTO>>() {
                    });
            EContractCreditFacilityDTO data = response.getBody() == null ? null : response.getBody().getData();
            if (data == null || data.getTotalLimit() == null) {
                throw new BusinessException("Cannot-found-e-contract-credit-facility-with-id-" + contractId);
            }
            return data;
        } catch (Exception e) {
            throw new RuntimeException(e.getMessage());
        }
    }
}
