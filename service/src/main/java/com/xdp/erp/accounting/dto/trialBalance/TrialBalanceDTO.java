package com.xdp.erp.accounting.dto.trialBalance;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class TrialBalanceDTO {

    private List<AccountTrialBalanceDTO> accountTrialBalanceDTO;

    private BigDecimal totalDebitAmount = BigDecimal.ZERO;

    private BigDecimal totalCreditAmount = BigDecimal.ZERO;

    private BigDecimal totalPtdDebitAmount = BigDecimal.ZERO;

    private BigDecimal totalPtdCreditAmount = BigDecimal.ZERO;

    private BigDecimal totalEndDebitAmount = BigDecimal.ZERO;

    private BigDecimal totalEndCreditAmount = BigDecimal.ZERO;

}
