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
public class GlUpdateAccountHistoryDTO {

    public GlUpdateAccountHistoryDTO(Long headerId, Long companyId, String createBy, Instant postingDate, String documentNumber, Long fromCurrencyId, Long periodId, Long itemId, Integer recordType, Long accountId, BigDecimal baseAmount, BigDecimal localAmount) {
        this.headerId = headerId;
        this.companyId = companyId;
        this.createBy = createBy;
        this.postingDate = postingDate;
        this.documentNumber = documentNumber;
        this.fromCurrencyId = fromCurrencyId;
        this.periodId = periodId;
        this.itemId = itemId;
        this.recordType = recordType;
        this.accountId = accountId;
        this.baseAmount = baseAmount;
        this.localAmount = localAmount;
    }

    //header
    private Long headerId;

    private Long companyId;

    private String createBy;

    private Instant postingDate;

    private String documentNumber;

    private Long fromCurrencyId;

    private Long periodId;

    //item
    private Long itemId;

    private Integer recordType;

    private Long accountId;

    private BigDecimal baseAmount;

    private BigDecimal localAmount;

    private BigDecimal debitAmount;

    private BigDecimal creditAmount;

}
