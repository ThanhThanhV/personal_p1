package com.xdp.erp.accounting.request.prePayment;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PrePaymentSettingRequest {
    private Long id;
    private Long acctReceived;
    private BigDecimal rateReceived = BigDecimal.ZERO;
    private BigDecimal amtReceived = BigDecimal.ZERO;
    private PrePaymentAlloRequest allocationRequest;
    private Integer daysAllotted;
}
