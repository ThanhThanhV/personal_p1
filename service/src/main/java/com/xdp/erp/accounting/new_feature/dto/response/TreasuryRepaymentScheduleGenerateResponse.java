package com.xdp.erp.accounting.new_feature.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class TreasuryRepaymentScheduleGenerateResponse {

    private Long treasuryProfileId;

    private Integer generatedSchedules;

    private BigDecimal totalPrincipal;

    private BigDecimal totalInterest;

    private BigDecimal totalPayment;

    private Boolean regenerated;
}