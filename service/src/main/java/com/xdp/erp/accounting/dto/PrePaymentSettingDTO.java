package com.xdp.erp.accounting.dto;

import jdk.jfr.Name;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PrePaymentSettingDTO {
    private Long prePaymentSettingId;
    private Long prePaymentId;
    private String prepaymentCode;
    private String prepaymentName;
    private Long prepaymentAcct;
    private Long acctReceived;
    private BigDecimal amtReceived;
    private BigDecimal rateReceived;
    private BigDecimal allocationPerPrepaymentSetting;

    public PrePaymentSettingDTO(Long prePaymentSettingId, Long prePaymentId, String prepaymentCode, String prepaymentName,
                                Long prepaymentAcct, Long acctReceived, BigDecimal amtReceived, BigDecimal rateReceived) {
        this.prePaymentSettingId = prePaymentSettingId;
        this.prePaymentId = prePaymentId;
        this.prepaymentCode = prepaymentCode;
        this.prepaymentName = prepaymentName;
        this.prepaymentAcct = prepaymentAcct;
        this.acctReceived = acctReceived;
        this.amtReceived = amtReceived;
        this.rateReceived = rateReceived;
    }

}
