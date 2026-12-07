 package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.new_feature.dto.EofficeAdvancePaymentDTO;
import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.exceptions.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

/**
 * Gọi API eoffice-service-v2 (eoffice-service-v3) qua gateway.
 */
@Slf4j
@Service
public class EofficeService {

    @Value("${nspace.service.eoffice.url:${nspace.service.eoffice.URL:${ROUTE_CONTEXT:http://dev-api.xdp.vn/xdp}/eoffice/eoffice-service-v2}}")
    private String eofficeUrl;

    @Value("${nspace.service.eoffice.key:${nspace.service.eoffice.KEY:${API_KEY:test}}}")
    private String eofficeKey;

    private final RestTemplate restTemplate = new RestTemplate();

    /** Chi tiết đề nghị tạm ứng / thanh toán (kèm người thụ hưởng - involve). */
    public EofficeAdvancePaymentDTO getAdvancePayment(Long cid, String uid, Long id) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("uid", uid);
        headers.set("cid", String.valueOf(cid));
        headers.set("key", eofficeKey);
        var responseType = new ParameterizedTypeReference<BaseResponse<EofficeAdvancePaymentDTO>>() {
        };
        try {
            var response = restTemplate.exchange(eofficeUrl + "/advance-payment/" + id, HttpMethod.GET,
                    new HttpEntity<>(headers), responseType);
            var body = response.getBody();
            var data = body == null ? null : body.getData();
            if (data == null) {
                throw new BusinessException("Không tìm thấy đề nghị " + id + " bên eoffice");
            }
            return data;
        } catch (HttpStatusCodeException e) {
            log.error("Get eoffice advance-payment {} error: {} {}", id, e.getStatusCode(), e.getResponseBodyAsString());
            throw new BusinessException("Không lấy được đề nghị " + id + " từ eoffice: " + e.getStatusCode());
        }
    }
}
