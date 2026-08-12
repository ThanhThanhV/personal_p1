package com.xdp.erp.accounting.dto.Report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Một dòng trong bảng "khấu hao theo năm" của báo cáo thẻ tài sản.
 * deprAmountInYear: số khấu hao phát sinh riêng trong năm đó.
 * accumulatedDeprToYearEnd: số khấu hao lũy kế tính đến hết năm đó.
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportAssetCardYearlyDeprDTO {
    private String year;
    private BigDecimal deprAmountInYear;
    private BigDecimal accumulatedDeprToYearEnd;
}
