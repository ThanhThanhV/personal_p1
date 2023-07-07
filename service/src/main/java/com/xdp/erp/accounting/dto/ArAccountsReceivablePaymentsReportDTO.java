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
public class ArAccountsReceivablePaymentsReportDTO {

    private Date postingDate;

    private String documentNumber;

    private Date documentDate;

    private String description;

    private Long offsetAccountId;

    private Date discountDueDate;

    private BigDecimal baseDebitAmount = BigDecimal.ZERO;

    private BigDecimal baseCreditAmount = BigDecimal.ZERO;

    private Long currencyId;

    private BigDecimal exchangeRate = BigDecimal.ZERO;

    private BigDecimal localDebitAmount = BigDecimal.ZERO;

    private BigDecimal localCreditAmount = BigDecimal.ZERO;

    private BigDecimal accountDebitBalance = BigDecimal.ZERO;

    private BigDecimal accountCreditBalance = BigDecimal.ZERO;

    private Long accountId;

    private Long customerId;

    private Long objectId;

}
