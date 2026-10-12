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
public class InterestCalculationDetailDTO {

    private Long interestId;

    private Instant periodFrom;

    private Instant periodTo;

    private Integer interestDays;

    private BigDecimal interestRate;

    private Long interestCalculationMethodId;

    private BigDecimal principal;

    private BigDecimal interestAmount;
}
