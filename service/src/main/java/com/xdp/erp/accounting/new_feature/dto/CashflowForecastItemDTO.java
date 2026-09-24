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
public class CashflowForecastItemDTO {
    private Long id;
    private Long companyId;
    private Long forecastHeaderId;
    private Long cashflowTypeId;
    private String cashflowTypeCode;
    private String cashflowTypeName;
    private Instant forecastDate;
    private String documentNo;
    private String refDocumentId;
    private String source; // AP, AR, PO, SO, MANUAL
    private String forecastingMethod;
    private BigDecimal amount;
    private String description;
    private Long accountId;
    private String accountCode;
    private Integer status;
    private Long currencyId;
    private String currencyCode;
    private BigDecimal exchangeRate;
    private BigDecimal originalAmount;
    private Boolean overdue;
}
