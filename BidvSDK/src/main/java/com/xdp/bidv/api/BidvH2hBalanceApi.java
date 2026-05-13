package com.xdp.bidv.api;

import com.xdp.bidv.request.BidvBalanceRequest;
import com.xdp.bidv.request.BidvH2hProperties;
import com.xdp.bidv.response.BidvBalanceResponse;
import com.xdp.bidv.service.BidvH2hBalanceService;
import com.xdp.lib.tenant.TenantManager;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bidv")
@RequiredArgsConstructor
public class BidvH2hBalanceApi {
    private final BidvH2hProperties properties;
    @Autowired
    private TenantManager tm;

    private final BidvH2hBalanceService balanceService;

    @PostMapping("/balance-notify")
    public ResponseEntity<BidvBalanceResponse> receiveBalanceNotify(
            @RequestHeader(value = "REQUESTID", required = false) String requestId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody BidvBalanceRequest request
    ) {
        try {
            tm.setCurrentTenant(String.valueOf(properties.getCid()));
            BidvBalanceResponse response = balanceService.receive(
                    properties.getCid(),
                    requestId,
                    authorization,
                    request
            );
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            throw new RuntimeException("not found tenant");
        }
    }
}
