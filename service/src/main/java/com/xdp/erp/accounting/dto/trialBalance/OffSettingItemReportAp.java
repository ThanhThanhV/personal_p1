package com.xdp.erp.accounting.dto.trialBalance;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@SuperBuilder
@NoArgsConstructor
public class OffSettingItemReportAp {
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
    private Long vendorId;
    private String description;
    private Instant postingDate;
    private Instant documentDate;
    private String invoiceNumber;
    private Long transHeaderId;
    private Integer apDocType;
    // Loại tiền của chứng từ AP (ap.fromCurrencyId) — dùng cho sổ chi tiết công nợ theo ngoại tệ
    private Long currencyId;

    public OffSettingItemReportAp(Long id, Long offsetHeaderId, Long debitAcct, Long creditAcct, BigDecimal localAmount, BigDecimal transactionAmount, Integer postingType, Long referenceDebitId, Long referenceCreditId, String documentNumber, Long accountId, Long vendorId, String description, Instant postingDate, Instant documentDate, String invoiceNumber, Long transHeaderId, Integer apDocType, Long currencyId) {
        this(id, offsetHeaderId, debitAcct, creditAcct, localAmount, transactionAmount, postingType, referenceDebitId, referenceCreditId,
                documentNumber, accountId, vendorId, description, postingDate, documentDate, invoiceNumber, transHeaderId, apDocType);
        this.currencyId = currencyId;
    }

    public OffSettingItemReportAp(Long id, Long offsetHeaderId, Long debitAcct, Long creditAcct, BigDecimal localAmount, BigDecimal transactionAmount, Integer postingType, Long referenceDebitId, Long referenceCreditId, String documentNumber, Long accountId, Long vendorId, String description, Instant postingDate, Instant documentDate, Long transHeaderId, Integer apDocType) {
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
        this.vendorId = vendorId;
        this.description = description;
        this.postingDate = postingDate;
        this.documentDate = documentDate;
        this.transHeaderId = transHeaderId;
        this.apDocType = apDocType;
    }

    public OffSettingItemReportAp(Long id, Long offsetHeaderId, Long debitAcct, Long creditAcct, BigDecimal localAmount, BigDecimal transactionAmount, Integer postingType, Long referenceDebitId, Long referenceCreditId, String documentNumber, Long accountId, Long vendorId, String description, Instant postingDate, Instant documentDate, String invoiceNumber, Long transHeaderId, Integer apDocType) {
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
        this.vendorId = vendorId;
        this.description = description;
        this.postingDate = postingDate;
        this.documentDate = documentDate;
        this.invoiceNumber = invoiceNumber;
        this.transHeaderId = transHeaderId;
        this.apDocType = apDocType;
    }
}
