package com.xdp.erp.accounting.new_feature.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CashflowForecastFilterReq {
    private Long cid;
    private String uid;
    private String forecastPeriod;
    private String periodType;
    private Instant fromDate;
    private Instant toDate;
    private String keyword;
    private Integer status;
}
