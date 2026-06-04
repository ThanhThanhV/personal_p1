package com.xdp.erp.accounting.new_feature.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TreasuryForecastPeriodResponse {

    private Long refForecastId;

    private String periodName;

    private Instant periodFrom;

    private Instant periodTo;

}
