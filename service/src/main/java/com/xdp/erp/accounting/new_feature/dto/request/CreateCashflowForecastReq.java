package com.xdp.erp.accounting.new_feature.dto.request;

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
public class CreateCashflowForecastReq {
    private String forecastPeriod; // e.g., "01/2026", "Q1/2026"
    private String periodType; // "MONTH", "QUARTER"
    private Instant startDate;
    private Instant endDate;
    private BigDecimal openingBalance;
    private String description;
}
