package com.xdp.erp.accounting.request.prePayment;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CreatePrePaymentSettingRequest {
    private Long acctReceived;
    private BigDecimal rateReceived;
    private BigDecimal amtReceived;
    private PrePaymentAlloRequest allocationRequest;
}
