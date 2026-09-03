package com.xdp.erp.accounting.new_feature.dto.request;

import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

@Data
public class UpdateCashflowForecastReq {
    private String forecastPeriod;
    private Instant startDate;
    private Instant endDate;
    private String description;
    private BigDecimal openingBalance;
}

