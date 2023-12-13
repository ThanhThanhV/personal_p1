package com.xdp.erp.accounting.dto.trialBalance;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;

@Data
@SuperBuilder
@NoArgsConstructor
public class OffSettingItemReport {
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
    private Long vendorId;
    private String description;
    private Date postingDate;
    private Date documentDate;
    private Long apTransHeaderId;

    public OffSettingItemReport(Long id, Long offsetHeaderId, Long debitAcct, Long creditAcct, BigDecimal localAmount, BigDecimal transactionAmount, Integer postingType, Long referenceDebitId, Long referenceCreditId, String printFormatNumber, Long accountId, Long vendorId, String description, Date postingDate, Date documentDate, Long apTransHeaderId) {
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
        this.vendorId = vendorId;
        this.description = description;
        this.postingDate = postingDate;
        this.documentDate = documentDate;
        this.apTransHeaderId = apTransHeaderId;
    }
}
