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
public class AddForecastItemReq {
    private Long cashflowTypeId;
    private String cashflowTypeCode;
    private Long transactionTypeId;
    private String transactionTypeCode;
    private String transactionTypeName;
    private String forecastingMethod;
    private Instant forecastDate;
    private String documentNo;
    private String source;
    private String refDocumentId;
    private BigDecimal amount;
    private String description;
}
