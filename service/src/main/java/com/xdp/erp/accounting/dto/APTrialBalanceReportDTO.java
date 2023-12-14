package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class APTrialBalanceReportDTO {

    private Integer level;

    private Long accountId;

    private Long vendorId;

    private BigDecimal openDebitAmount = BigDecimal.ZERO; // số dư nợ đầu kỳ

    private BigDecimal openCreditAmount = BigDecimal.ZERO; // số dư có đầu kỳ

    private BigDecimal debitAmount = BigDecimal.ZERO; // số phát sinh nợ trong kỳ

    private BigDecimal creditAmount = BigDecimal.ZERO; // số phát sinh có trong kỳ

    private BigDecimal closeDebitAmount = BigDecimal.ZERO; // số dư nợ cuối kỳ

    private BigDecimal closeCreditAmount = BigDecimal.ZERO; // số dư có cuối kỳ
}
