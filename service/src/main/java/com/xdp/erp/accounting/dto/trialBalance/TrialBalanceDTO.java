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

    public TrialBalanceDTO(Long accountId, BigDecimal debitAmount, BigDecimal creditAmount, BigDecimal ptdDebitAmount, BigDecimal ptdCreditAmount) {
        this.accountId = accountId;
        this.debitAmount = debitAmount;
        this.creditAmount = creditAmount;
        this.ptdDebitAmount = ptdDebitAmount;
        this.ptdCreditAmount = ptdCreditAmount;
    }
}
