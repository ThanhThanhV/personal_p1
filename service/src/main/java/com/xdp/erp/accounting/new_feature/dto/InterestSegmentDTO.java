package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.erp.accounting.new_feature.model.TreasuryInterest;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Builder
@AllArgsConstructor
public class InterestSegmentDTO {

    private Instant periodFrom;

    private Instant periodTo;

    private TreasuryInterest interest;

    private long interestDays;

    private BigDecimal principal;
}