package com.xdp.erp.accounting.new_feature.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterestSnapshot {

    private Long id;

    private Long treasuryProfileId;

    private Instant effectiveDate;

    private Long interestType;

    private BigDecimal interestRate;

    private BigDecimal overdueInterestRate;

    private Long interestCalculationMethod;

    private String description;

    private String state;

    private BigDecimal referenceRate;

    private BigDecimal marginRate;

    private BigDecimal overdueMultiplier;

    private String dayCountConvention;

    private String principalBasis;

    private Integer compoundFrequency;
}
