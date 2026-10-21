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
public class ApPurchasePayableItemDetailReportDTO {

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

    private Long vendorId;

    private String vendorCode;

    private String vendorName;

    private String invoiceNumber;

    private Long transHeaderId;

    private Integer apDocType;

    private List<ApTrialBalanceItemDTO> items;

    private String rowType;

    private String unit;

    private Double quantity;

    private BigDecimal unitPrice;

    private BigDecimal payableAmount;

    private BigDecimal discountAmount;

    private BigDecimal paidAmount;

    private BigDecimal balance;

    private String fontStyle;

    private Long referenceItemId;
}
