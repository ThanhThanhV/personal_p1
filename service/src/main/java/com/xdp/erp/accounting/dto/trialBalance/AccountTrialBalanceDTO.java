package com.xdp.erp.accounting.dto.trialBalance;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AccountTrialBalanceDTO {

    private Long accountId;
    private Integer level;

    private String accountName;

    private String accountCode;

    private BigDecimal debitAmount;

    private BigDecimal creditAmount;

    private BigDecimal ptdDebitAmount;

    private BigDecimal ptdCreditAmount;

    private BigDecimal endPeriod;

    private BigDecimal endDebitAmount;

    private BigDecimal endCreditAmount;

    private Long parentId;

    public AccountTrialBalanceDTO(Long accountId, BigDecimal debitAmount, BigDecimal creditAmount, BigDecimal ptdDebitAmount, BigDecimal ptdCreditAmount, BigDecimal endPeriod) {
        this.accountId = accountId;
        this.debitAmount = debitAmount;
        this.creditAmount = creditAmount;
        this.ptdDebitAmount = ptdDebitAmount;
        this.ptdCreditAmount = ptdCreditAmount;
        this.endPeriod = endPeriod;
    }

}
