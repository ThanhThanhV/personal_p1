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
    private Instant forecastDate;
    private String documentNo;
    private BigDecimal amount;
    private String description;
}
