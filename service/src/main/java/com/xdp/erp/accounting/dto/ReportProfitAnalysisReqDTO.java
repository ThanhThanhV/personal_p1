package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Instant;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ReportProfitAnalysisReqDTO {
    private Long reportId;
    private Instant date;
    private Long controllingAreaId;
    private Long segmentId;
    private Long thisFiscalYearId;
    private Long fromPeriodThisYear;
    private Long toPeriodThisYear;
    private Long prevFiscalYearId;
    private Long fromPeriodPrevYear;
    private Long toPeriodPrevYear;
}
