package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ArSalesReceivableItemDetailReportDTO {

    private String documentNumber;

    private Instant postingDate;

    private Instant docDate;

    private String description;

    private Long offsetAccountId;

    private String offsetAccountCode;

    @Builder.Default
    private BigDecimal debitAmount = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal creditAmount = BigDecimal.ZERO;

    private String noted;

    private Long accountId;

    private String accountCode;

    private Long customerId;

    private String customerCode;

    private String customerName;

    private String invoiceNumber;

    private Long transHeaderId;

    private Integer arDocType;

    private String rowType;

    private String unit;

    private Double quantity;

    private BigDecimal unitPrice;

    private BigDecimal receivableAmount;

    private BigDecimal payableAmount;

    private BigDecimal discountAmount;

    private BigDecimal settlementDiscount;

    private BigDecimal paidAmount;

    private BigDecimal balance;

    private String fontStyle;

    private Long referenceItemId;
}