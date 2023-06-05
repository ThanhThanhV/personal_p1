package com.xdp.erp.accounting.dto.trialBalance;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class TrialBalanceDTO {
    private Long accountId;
    private String accountName;
    private BigDecimal debitAmount;
    private BigDecimal creditAmount;
    private BigDecimal ptdDebitAmount;
    private BigDecimal ptdCreditAmount;

    private BigDecimal endPeriod;

    private BigDecimal endDebitAmount;

    private BigDecimal endCreditAmount;

    public TrialBalanceDTO(Long accountId, BigDecimal debitAmount, BigDecimal creditAmount, BigDecimal ptdDebitAmount, BigDecimal ptdCreditAmount, BigDecimal endPeriod) {
        this.accountId = accountId;
        this.debitAmount = debitAmount;
        this.creditAmount = creditAmount;
        this.ptdDebitAmount = ptdDebitAmount;
        this.ptdCreditAmount = ptdCreditAmount;
        this.endPeriod = endPeriod;
    }
}
