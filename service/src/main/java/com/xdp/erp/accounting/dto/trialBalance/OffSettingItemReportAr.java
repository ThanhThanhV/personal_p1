package com.xdp.erp.accounting.dto.trialBalance;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;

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
    private String printFormatNumber;
    private Long accountId;
    private Long customerId;
    private String description;
    private Date postingDate;
    private Date documentDate;
    private String invoiceNumber;

    public OffSettingItemReportAr(Long id, Long offsetHeaderId, Long debitAcct, Long creditAcct, BigDecimal localAmount, BigDecimal transactionAmount, Integer postingType, Long referenceDebitId, Long referenceCreditId, String printFormatNumber, Long accountId, Long customerId, String description, Date postingDate, Date documentDate) {
        this.id = id;
        this.offsetHeaderId = offsetHeaderId;
        this.debitAcct = debitAcct;
        this.creditAcct = creditAcct;
        this.localAmount = localAmount;
        this.transactionAmount = transactionAmount;
        this.postingType = postingType;
        this.referenceDebitId = referenceDebitId;
        this.referenceCreditId = referenceCreditId;
        this.printFormatNumber = printFormatNumber;
        this.accountId = accountId;
        this.customerId = customerId;
        this.description = description;
        this.postingDate = postingDate;
        this.documentDate = documentDate;
    }

    public OffSettingItemReportAr(Long id, Long offsetHeaderId, Long debitAcct, Long creditAcct, BigDecimal localAmount, BigDecimal transactionAmount, Integer postingType, Long referenceDebitId, Long referenceCreditId, String printFormatNumber, Long accountId, Long customerId, String description, Date postingDate, Date documentDate,String invoiceNumber) {
        this.id = id;
        this.offsetHeaderId = offsetHeaderId;
        this.debitAcct = debitAcct;
        this.creditAcct = creditAcct;
        this.localAmount = localAmount;
        this.transactionAmount = transactionAmount;
        this.postingType = postingType;
        this.referenceDebitId = referenceDebitId;
        this.referenceCreditId = referenceCreditId;
        this.printFormatNumber = printFormatNumber;
        this.accountId = accountId;
        this.customerId = customerId;
        this.description = description;
        this.postingDate = postingDate;
        this.documentDate = documentDate;
        this.invoiceNumber = invoiceNumber;
    }
}
