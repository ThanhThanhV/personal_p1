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
public class ApAgedTrialBalanceReportDTO {
    private Date postingDate;

    private String documentNumber;

    private Date billingDate;

    private String invoiceNumber;

    private String description;

    private String vendorId;

    private Long accountId;

    private BigDecimal nonDueAmount = BigDecimal.ZERO;

    private BigDecimal totalDebitAmount = BigDecimal.ZERO;

    private BigDecimal beforeDue1_30Amount = BigDecimal.ZERO;

    private BigDecimal beforeDue31_60Amount = BigDecimal.ZERO;

    private BigDecimal beforeDueOver60Amount = BigDecimal.ZERO;

    private BigDecimal beforeDueTotalAmount = BigDecimal.ZERO;

    private BigDecimal overDue1_30Amount = BigDecimal.ZERO;

    private BigDecimal overDue31_60Amount = BigDecimal.ZERO;

    private BigDecimal overDueOver60Amount = BigDecimal.ZERO;

    private BigDecimal overDueTotalAmount = BigDecimal.ZERO;
}
