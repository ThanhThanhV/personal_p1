package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ArAgedTrialBalanceReportDTO {
    private Date postingDate;

    private String documentNumber;

    private Date billingDate;

    private String invoiceNumber;

    private String description;

    private Long customerId;

    private Long accountId;

    private BigDecimal nonDueAmount = BigDecimal.ZERO;

    private BigDecimal totalDebitAmount = BigDecimal.ZERO;

    private BigDecimal totalDebitDueAmount = BigDecimal.ZERO;

    private BigDecimal inDueAmount = BigDecimal.ZERO;

    private BigDecimal dueAmount = BigDecimal.ZERO;

    private Date inDueDate;

    private BigDecimal overDue1_30Amount = BigDecimal.ZERO;

    private BigDecimal overDue31_60Amount = BigDecimal.ZERO;

    private BigDecimal overDueOver60Amount = BigDecimal.ZERO;

    private BigDecimal overDueTotalAmount = BigDecimal.ZERO;

    private int dueDay;

    private Long invoiceId;

    private Long transHeaderId;
}
