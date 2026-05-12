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
public class ArUpdateAccountHistoryDTO {

    public ArUpdateAccountHistoryDTO(Long headerId, Long companyId, String createBy, Long customerHeaderId, Instant postingDate, String documentNumber, Integer arDocType, Long fromCurrencyId, Long periodId, Long itemId, Integer recordType, Long accountId, BigDecimal baseAmount, BigDecimal localAmount, Long customerItemId) {
        this.headerId = headerId;
        this.companyId = companyId;
        this.createBy = createBy;
        this.customerHeaderId = customerHeaderId;
        this.postingDate = postingDate;
        this.documentNumber = documentNumber;
        this.arDocType = arDocType;
        this.fromCurrencyId = fromCurrencyId;
        this.periodId = periodId;
        this.itemId = itemId;
        this.recordType = recordType;
        this.accountId = accountId;
        this.baseAmount = baseAmount;
        this.localAmount = localAmount;
        this.customerItemId = customerItemId;
    }

    //header
    private Long headerId;

    private Long companyId;

    private String createBy;

    private Long customerHeaderId;

    private Instant postingDate;

    private String documentNumber;

    private Integer arDocType;

    private Long fromCurrencyId;

    private Long periodId;

    //item
    private Long itemId;

    private Integer recordType;

    private Long accountId;

    private BigDecimal baseAmount;

    private BigDecimal localAmount;

    private Long customerItemId;

    private BigDecimal debitAmount;

    private BigDecimal creditAmount;

}
