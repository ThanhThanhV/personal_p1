package com.xdp.erp.accounting.share.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AccountHistoryDTO extends XDPBaseDTO {
    private Long id;

    private Long accountId;

    private Long periodId;

    private BigDecimal ptdCreditBalance;

    private BigDecimal ptdDebitBalance;

    private BigDecimal endBalance;

    private BigDecimal debitAmount;

    private BigDecimal  creditAmount;
}