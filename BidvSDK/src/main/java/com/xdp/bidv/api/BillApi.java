package com.xdp.bidv.api;

import com.xdp.bidv.request.GetBillRequest;
import com.xdp.bidv.request.PayBillRequest;
import com.xdp.bidv.response.GetBillResponse;
import com.xdp.bidv.response.PayBillResponse;
import com.xdp.bidv.service.BillService;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.tenant.TenantManager;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/bidv-pat")
@RequiredArgsConstructor
public class BillApi {
    @Value("${nspace.service.vietqr.cid}")
    private Long companyId;
    private final BillService billService;
    @Autowired
    private TenantManager tm;


    @PostMapping("/getbill")
    public ResponseEntity<GetBillResponse> getBill(@RequestBody GetBillRequest request) {
        try {
            tm.setCurrentTenant(String.valueOf(companyId));
            GetBillResponse response = billService.getBill(companyId, request);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            throw new BusinessException("not found tenant");
        }
    }

    @PostMapping("/paybill")
    public ResponseEntity<PayBillResponse> payBill(@RequestBody PayBillRequest request) {
        try {
            tm.setCurrentTenant(String.valueOf(companyId));
            PayBillResponse response = billService.payBill(companyId, request);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            throw new BusinessException("not found tenant");
        }
    }
}

