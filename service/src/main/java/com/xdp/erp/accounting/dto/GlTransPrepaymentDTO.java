package com.xdp.erp.accounting.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

@Data
public class GlTransPrepaymentDTO {
    private Long id;

    private Long transactionTypeId;

    private Long documentTypeId;

    private Long exchangeRateId;

    private BigDecimal exchangeRate;

    private String description;

    private String documentNumber;

    private String documentNumberRoot;

    private String referenceDocument;

    private Instant docDate;

    private Instant postingDate;

    private Long sobId;

    private Long periodId;

    private Integer transactionStage;

    private Long editFromId;

    private Long sequence;

    private Long salePersonId;

    private Integer postingType;

    private Integer funcType;

    private Long funcId;

    private Long invoiceFormatId;

    private String approvedBy;

    private Instant approvedDate;

    private Long moduleId;

    private Long fromCurrencyId;

    private Long fiscalYearId;

    private Long companyId;

    private BigDecimal totalLocalAmount;

    private BigDecimal totalTransactionAmount;
}
