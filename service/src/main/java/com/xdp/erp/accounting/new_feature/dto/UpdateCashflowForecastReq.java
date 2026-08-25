package com.xdp.erp.accounting.new_feature.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class UpdateCashflowForecastReq {
    private String description;
    private BigDecimal openingBalance;
}
