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
public class AvailableForecastDocumentDTO {
    private String refDocumentId;
    private String documentNo;
    private String source;
    private String forecastingMethod;
    private String nature;
    private Long partnerId;
    private String partnerCode;
    private String partnerName;
    private Instant forecastDate;
    private BigDecimal amount;
    private String description;
    private Boolean overdue;
    private Long currencyId;
    private String currencyCode;
    private BigDecimal exchangeRate;
    private BigDecimal originalAmount;
}
