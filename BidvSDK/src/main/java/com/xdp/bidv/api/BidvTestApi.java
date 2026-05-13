package com.xdp.bidv.api;

import com.xdp.bidv.service.BidvPgpDecryptService;
import com.xdp.bidv.test.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/test/bidv")
@RequiredArgsConstructor
public class BidvTestApi {

    private final BidvPgpEncryptTestService encryptTestService;

    private final BidvPgpDecryptService decryptService;

    @PostMapping("/encrypt")
    public ResponseEntity<BidvEncryptTestResponse> encrypt(
            @RequestBody BidvEncryptTestRequest request
    ) {
        String data = encryptTestService.encryptLikeBidv(request.getPlainJson());

        return ResponseEntity.ok(
                new BidvEncryptTestResponse("BIDV", data)
        );
    }

    @PostMapping("/decrypt")
    public ResponseEntity<BidvDecryptTestResponse> decrypt(
            @RequestBody BidvDecryptTestRequest request
    ) {
        String decryptedData = decryptService.decryptBidvData(request.getData());

        return ResponseEntity.ok(
                new BidvDecryptTestResponse(decryptedData)
        );
    }
}
