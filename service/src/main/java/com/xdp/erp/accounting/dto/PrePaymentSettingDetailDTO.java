package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PrePaymentSettingDetailDTO {

    private Long id;
    private Long prepaymentId;
    private BigDecimal rateReceived;
    private BigDecimal amtReceived;
    private Long acctReceived;
    private Integer daysAllotted;

    PrePaymentAlloDTO prePaymentAlloDTO;
}

