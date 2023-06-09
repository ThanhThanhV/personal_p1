package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import javax.persistence.Column;
import java.math.BigDecimal;
import java.util.Date;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class APTrialBalanceReportDTO {

    private Integer level;

    private Long accountId;

    private Long vendorId;

    private BigDecimal openDebitAmount;

    private BigDecimal openCreditAmount;

    private BigDecimal debitAmount;

    private BigDecimal creditAmount;

    private BigDecimal closeDebitAmount;

    private BigDecimal closeCreditAmount;
}
