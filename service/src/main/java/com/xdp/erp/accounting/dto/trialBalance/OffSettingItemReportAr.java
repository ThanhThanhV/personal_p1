package com.xdp.erp.accounting.dto.trialBalance;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@SuperBuilder
@NoArgsConstructor
public class OffSettingItemReportAr {
    private Long id;
    private Long offsetHeaderId;
    private Long debitAcct;
    private Long creditAcct;
    private BigDecimal localAmount;
    private BigDecimal transactionAmount;
    private Integer postingType;
    private Long referenceDebitId;
    private Long referenceCreditId;
    private String documentNumber;
    private Long accountId;
    private Long customerId;
    private String description;
    private Instant postingDate;
    private Instant documentDate;
    private String invoiceNumber;
    private Long transHeaderId;
    private Integer arDocType;

    public OffSettingItemReportAr(Long id, Long offsetHeaderId, Long debitAcct, Long creditAcct, BigDecimal localAmount, BigDecimal transactionAmount, Integer postingType, Long referenceDebitId, Long referenceCreditId, String documentNumber, Long accountId, Long customerId, String description, Instant postingDate, Instant documentDate, Long transHeaderId, Integer arDocType) {
        this.id = id;
        this.offsetHeaderId = offsetHeaderId;
        this.debitAcct = debitAcct;
        this.creditAcct = creditAcct;
        this.localAmount = localAmount;
        this.transactionAmount = transactionAmount;
        this.postingType = postingType;
        this.referenceDebitId = referenceDebitId;
        this.referenceCreditId = referenceCreditId;
        this.documentNumber = documentNumber;
        this.accountId = accountId;
        this.customerId = customerId;
        this.description = description;
        this.postingDate = postingDate;
        this.documentDate = documentDate;
        this.transHeaderId = transHeaderId;
        this.arDocType = arDocType;
    }

    public OffSettingItemReportAr(Long id, Long offsetHeaderId, Long debitAcct, Long creditAcct, BigDecimal localAmount, BigDecimal transactionAmount, Integer postingType, Long referenceDebitId, Long referenceCreditId, String documentNumber, Long accountId, Long customerId, String description, Instant postingDate, Instant documentDate, String invoiceNumber, Long transHeaderId, Integer arDocType) {
        this.id = id;
        this.offsetHeaderId = offsetHeaderId;
        this.debitAcct = debitAcct;
        this.creditAcct = creditAcct;
        this.localAmount = localAmount;
        this.transactionAmount = transactionAmount;
        this.postingType = postingType;
        this.referenceDebitId = referenceDebitId;
        this.referenceCreditId = referenceCreditId;
        this.documentNumber = documentNumber;
        this.accountId = accountId;
        this.customerId = customerId;
        this.description = description;
        this.postingDate = postingDate;
        this.documentDate = documentDate;
        this.invoiceNumber = invoiceNumber;
        this.transHeaderId = transHeaderId;
        this.arDocType = arDocType;
    }
}
