package com.xdp.erp.accounting.integrationBIDV;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/bidv-pat")
@RequiredArgsConstructor
public class BillApi {
    private final BillService billService;

    @PostMapping("/getbill")
    public ResponseEntity<GetBillResponse> getBill(@RequestBody GetBillRequest request) {
        GetBillResponse response = billService.getBill(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/paybill")
    public ResponseEntity<PayBillResponse> payBill(@RequestBody PayBillRequest request) {
        PayBillResponse response = billService.payBill(request);
        return ResponseEntity.ok(response);
    }
}
