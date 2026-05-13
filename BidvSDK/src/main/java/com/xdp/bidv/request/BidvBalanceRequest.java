package com.xdp.bidv.request;

import lombok.Data;

@Data
public class BidvBalanceRequest {

    private String bankCode;

    /**
     * BIDV gửi:
     * plain JSON transaction
     * -> mã hóa bằng Public Key ERP
     * -> Base64
     */
    private String data;
}
