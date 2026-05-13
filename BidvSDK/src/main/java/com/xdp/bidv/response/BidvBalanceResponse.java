package com.xdp.bidv.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class BidvBalanceResponse {

    private String errorCode;

    private String errorDesc;

    public static BidvBalanceResponse success() {
        return new BidvBalanceResponse("000", "Success");
    }

    public static BidvBalanceResponse error(String message) {
        return new BidvBalanceResponse("999", message);
    }
}