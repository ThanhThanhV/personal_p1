package com.xdp.erp.accounting.new_feature.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AccountTreasuryHistoryDTO {
    private Long id;
    private Integer status;
    private String createBy;
    private String updateBy;
    private Instant createDate;
    private Instant modifiedDate;

    private Long treasuryProfileId;
    private Long vendorId;
    private Long customerId;
    private Long accountId;
    private Long periodId;

    private BigDecimal openDebitBalance;
    private BigDecimal openCreditBalance;
    private BigDecimal debitAmount;
    private BigDecimal creditAmount;
    private BigDecimal endBalance;
}
