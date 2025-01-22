package com.xdp.erp.accounting.request.report;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Year;
@Data
@AllArgsConstructor
@NoArgsConstructor
public class FixedAssetsReportRequest {
    Long fiscalYearId;
}
