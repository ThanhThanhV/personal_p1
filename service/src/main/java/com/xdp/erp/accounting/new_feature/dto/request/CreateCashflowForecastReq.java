package com.xdp.erp.accounting.new_feature.dto.request;

import jakarta.validation.constraints.NotBlank;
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
public class CreateCashflowForecastReq {
    @NotBlank(message = "forecastPeriod is required")
    @Size(max = 50, message = "forecastPeriod must not exceed 50 characters")
    private String forecastPeriod; // e.g., "01/2026", "Q1/2026"

    @Size(max = 20, message = "periodType must not exceed 20 characters")
    private String periodType; // "MONTH", "QUARTER"

    @NotNull(message = "startDate is required")
    private Instant startDate;

    @NotNull(message = "endDate is required")
    private Instant endDate;

    @PositiveOrZero(message = "openingBalance must be greater than or equal to 0")
    private BigDecimal openingBalance;

    private BigDecimal bankOpeningBalance;

    private BigDecimal cashOpeningBalance;

    private BigDecimal investmentOpeningBalance;

    @Size(max = 500, message = "description must not exceed 500 characters")
    private String description;
}
