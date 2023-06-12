package com.xdp.erp.accounting.request.prePayment;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class CreatePrePaymentSettingRequest {
    private Long prepaymentId;
    private Long acctReceived;
    private BigDecimal rateReceived;
    private BigDecimal amtReceived;
    private PrePaymentAlloRequest allocationRequest;
}
