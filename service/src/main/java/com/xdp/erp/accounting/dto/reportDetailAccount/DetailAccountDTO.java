package com.xdp.erp.accounting.dto.reportDetailAccount;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class DetailAccountDTO {

    private Long transHeaderId;
    private Instant postingDate;
    private Instant docDate;
    private Long docTypeId;
    private String docTypeCode;
    private String docTypeName;
    private String documentNumber;
    private String description;
    private BigDecimal localAmount = BigDecimal.ZERO;
    private BigDecimal exchangeRate = BigDecimal.ZERO;
    private Long creditAccountId;
    private Long debitAccountId;

    private Long transactionTypeId;

    private Integer postingType;

    private BigDecimal debitAmount = BigDecimal.ZERO;
    private BigDecimal creditAmount = BigDecimal.ZERO;
    private Long offsetAccountId;
    private String offsetAccountCode;
    private String offsetAccountName;
    private BigDecimal outstandingBalance = BigDecimal.ZERO;
    private Long referenceCreditId;
    private Long referenceDebitId;
    private Long funcId;
    private Boolean apTransVendorEqual = Boolean.FALSE;
    private Boolean arTransCustomerEqual = Boolean.FALSE;
    private Long offSettingAccountItemId;

    public DetailAccountDTO(Long transHeaderId, Instant postingDate, Instant docDate,
                            Long docTypeId, String documentNumber, String description,
                            BigDecimal localAmount, Long creditAccountId, Long debitAccountId,
                            Integer postingType, Long referenceCreditId, Long referenceDebitId, Long funcId) {
        this.transHeaderId = transHeaderId;
        this.postingDate = postingDate;
        this.docDate = docDate;
        this.docTypeId = docTypeId;
        this.documentNumber = documentNumber;
        this.description = description;
        this.localAmount = localAmount;
        this.creditAccountId = creditAccountId;
        this.debitAccountId = debitAccountId;
        this.postingType = postingType;
        this.referenceCreditId = referenceCreditId;
        this.referenceDebitId = referenceDebitId;
        this.funcId = funcId;
    }

    public DetailAccountDTO(Long transHeaderId, Instant postingDate, Instant docDate,
                            Long docTypeId, String documentNumber, String description,
                            BigDecimal localAmount, BigDecimal exchangeRate, Long creditAccountId, Long debitAccountId,
                            Integer postingType, Long referenceCreditId, Long referenceDebitId, Long funcId) {
        this.transHeaderId = transHeaderId;
        this.postingDate = postingDate;
        this.docDate = docDate;
        this.docTypeId = docTypeId;
        this.documentNumber = documentNumber;
        this.description = description;
        this.localAmount = localAmount;
        this.exchangeRate = exchangeRate;
        this.creditAccountId = creditAccountId;
        this.debitAccountId = debitAccountId;
        this.postingType = postingType;
        this.referenceCreditId = referenceCreditId;
        this.referenceDebitId = referenceDebitId;
        this.funcId = funcId;
    }

    public DetailAccountDTO(Long transHeaderId, Instant postingDate, Instant docDate,
                            Long docTypeId, String documentNumber, String description,
                            BigDecimal localAmount, Long creditAccountId, Long debitAccountId,
                            Integer postingType, Long referenceCreditId, Long referenceDebitId, Long funcId, Long offSettingAccountItemId) {
        this.transHeaderId = transHeaderId;
        this.postingDate = postingDate;
        this.docDate = docDate;
        this.docTypeId = docTypeId;
        this.documentNumber = documentNumber;
        this.description = description;
        this.localAmount = localAmount;
        this.creditAccountId = creditAccountId;
        this.debitAccountId = debitAccountId;
        this.postingType = postingType;
        this.referenceCreditId = referenceCreditId;
        this.referenceDebitId = referenceDebitId;
        this.funcId = funcId;
        this.offSettingAccountItemId = offSettingAccountItemId;
    }

    public DetailAccountDTO(Long transHeaderId, Instant postingDate, Instant docDate,
                            Long docTypeId, String documentNumber, String description,
                            BigDecimal localAmount, Long creditAccountId, Long debitAccountId,
                            Integer postingType, Long referenceCreditId, Long referenceDebitId, Long funcId, Boolean apTransVendorEqual,
                            Boolean arTransCustomerEqual, Long offSettingAccountItemId) {
        this.transHeaderId = transHeaderId;
        this.postingDate = postingDate;
        this.docDate = docDate;
        this.docTypeId = docTypeId;
        this.documentNumber = documentNumber;
        this.description = description;
        this.localAmount = localAmount;
        this.creditAccountId = creditAccountId;
        this.debitAccountId = debitAccountId;
        this.postingType = postingType;
        this.referenceCreditId = referenceCreditId;
        this.referenceDebitId = referenceDebitId;
        this.funcId = funcId;
        this.apTransVendorEqual = apTransVendorEqual;
        this.arTransCustomerEqual = arTransCustomerEqual;
        this.offSettingAccountItemId = offSettingAccountItemId;
    }

}
