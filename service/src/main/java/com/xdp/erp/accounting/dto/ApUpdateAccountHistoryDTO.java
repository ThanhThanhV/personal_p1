package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@SuperBuilder
//@AllArgsConstructor
@NoArgsConstructor
public class ApUpdateAccountHistoryDTO {


    public ApUpdateAccountHistoryDTO(Long headerId, Long companyId, String createBy, Long vendorHeaderId, Instant postingDate, String documentNumber, Integer apDocType, Long fromCurrencyId, Long periodId, Long itemId, Integer recordType, Long accountId, BigDecimal baseAmount, BigDecimal localAmount, Long vendorItemId) {
        this.headerId = headerId;
        this.companyId = companyId;
        this.createBy = createBy;
        this.vendorHeaderId = vendorHeaderId;
        this.postingDate = postingDate;
        this.documentNumber = documentNumber;
        this.apDocType = apDocType;
        this.fromCurrencyId = fromCurrencyId;
        this.periodId = periodId;
        this.itemId = itemId;
        this.recordType = recordType;
        this.accountId = accountId;
        this.baseAmount = baseAmount;
        this.localAmount = localAmount;
        this.vendorItemId = vendorItemId;
    }

    //header
    private Long headerId;

    private Long companyId;

    private String createBy;

    private Long vendorHeaderId;

    private Instant postingDate;

    private String documentNumber;

    private Integer apDocType;

    private Long fromCurrencyId;

    private Long periodId;

    //item
    private Long itemId;

    private Integer recordType;

    private Long accountId;

    private BigDecimal baseAmount;

    private BigDecimal localAmount;

    private Long vendorItemId;

    private BigDecimal debitAmount;

    private BigDecimal creditAmount;

}
