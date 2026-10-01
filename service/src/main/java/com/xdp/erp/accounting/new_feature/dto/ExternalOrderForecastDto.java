package com.xdp.erp.accounting.new_feature.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ExternalOrderForecastDto {
    private String orderId;
    private String orderCode;
    private Instant forecastDate;
    private BigDecimal amount;
    private String accountCode;
    private String description;
    private String status;
    private String transCode;
    private Long cashflowTypeId;
    private String cashflowTypeCode;
    private Long currencyId;
    private String currencyCode;
    private BigDecimal exchangeRate;
}
