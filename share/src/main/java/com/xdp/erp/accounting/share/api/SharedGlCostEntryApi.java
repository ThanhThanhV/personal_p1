package com.xdp.erp.accounting.share.api;

import com.xdp.erp.accounting.share.dto.GlCostEntryLineShareDto;
import com.xdp.erp.accounting.share.dto.GlCostEntrySearchShareDto;
import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.dto.RequestContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;

/**
 * Bien gioi voi erp-accounting-service (`POST /gl-trans-header/cost-entries/search`) - tim but toan
 * GL cac TK 621/622/627 theo khoang ngay, dung boi mrp-service (productCost B3.2 - Tong hop CP phat
 * sinh) de thay the input thu cong costEntries. Doi xung SharedPricingAPI ben scm-inv-sdk.
 */
@Service
public class SharedGlCostEntryApi extends XDPAbstractApiClient {

    @Value("${nspace.service.erp-accounting.url:nothing}")
    private String erpAccountingServiceUrl;
    @Value("${nspace.service.erp-accounting.key:nothing}")
    private String erpAccountingServiceKey;

    public SharedGlCostEntryApi(RestClient restClient) {
        super(restClient);
    }

    private HttpHeaders createHeader(RequestContext context) {
        return createDefaultHeaders(context, erpAccountingServiceKey);
    }

    public List<GlCostEntryLineShareDto> searchCostEntries(RequestContext context, GlCostEntrySearchShareDto search) {
        String url = UriComponentsBuilder
                .fromUriString(erpAccountingServiceUrl)
                .path("/gl-trans-header/cost-entries/search")
                .toUriString();

        return exchangeList(url, HttpMethod.POST, search, createHeader(context),
                new ParameterizedTypeReference<BaseResponse<List<GlCostEntryLineShareDto>>>() {
                }, false
        );
    }
}
