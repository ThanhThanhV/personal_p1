package com.xdp.erp.accounting.new_feature.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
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
public class UpdateCashflowForecastReq {
    @Size(max = 50, message = "forecastPeriod must not exceed 50 characters")
    private String forecastPeriod;

    @NotNull(message = "startDate is required")
    private Instant startDate;

    @NotNull(message = "endDate is required")
    private Instant endDate;

    @Size(max = 500, message = "description must not exceed 500 characters")
    private String description;

    @PositiveOrZero(message = "openingBalance must be greater than or equal to 0")
    private BigDecimal openingBalance;
}

