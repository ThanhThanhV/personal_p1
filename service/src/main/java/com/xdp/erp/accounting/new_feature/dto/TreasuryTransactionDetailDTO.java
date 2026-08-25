package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.md.sdk.dto.BaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class TreasuryTransactionDetailDTO extends BaseDTO {

    private Long id;

    private Long treasuryTransactionId;

    private Boolean isTax;

    private Long taxId;

    private Integer recordType;

    private BigDecimal localAmount;

    private BigDecimal transactionAmount;

    private Long accountId;

    private String description;

}
