package com.xdp.erp.accounting.new_feature.dto.request;

import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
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

    @Size(max = 50, message = "forecastPeriod must not exceed 50 characters")
    private String forecastPeriod;

    @Size(max = 20, message = "periodType must not exceed 20 characters")
    private String periodType;

    private Instant fromDate;
    private Instant toDate;

    @Size(max = 255, message = "keyword must not exceed 255 characters")
    private String keyword;
    private Integer status;
}
