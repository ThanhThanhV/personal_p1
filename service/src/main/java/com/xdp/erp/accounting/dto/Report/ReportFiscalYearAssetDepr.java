package com.xdp.erp.accounting.dto.Report;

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
public class ReportFiscalYearAssetDepr {
    private Long fiscalYearId;
    private String fiscalYearName;
    private BigDecimal deprAmount;

}
