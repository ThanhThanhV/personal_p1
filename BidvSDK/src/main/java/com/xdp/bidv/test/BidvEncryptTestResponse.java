package com.xdp.bidv.test;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class BidvEncryptTestResponse {

    private String bankCode;

    /**
     * Data đã PGP encrypt + Base64 giống BIDV gửi.
     */
    private String data;
}
