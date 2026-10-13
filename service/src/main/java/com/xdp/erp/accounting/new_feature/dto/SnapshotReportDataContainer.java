package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.erp.accounting.new_feature.model.CashflowForecastHistory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.YearMonth;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * DTO chứa dữ liệu snapshot đã được truy vấn từ DB, phục vụ cho generateReportFromSnapshot
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SnapshotReportDataContainer {
    private Map<YearMonth, Map<String, CashflowForecastHistory>> monthlyDataMap;
    private List<CashflowForecastHistory> pastHistories;
    private Map<String, CashflowForecastHistory> prevMonthSnapshot;
    private Map<String, CashflowForecastHistory> earliestMonthSnapshot;

    public static SnapshotReportDataContainer empty() {
        return SnapshotReportDataContainer.builder()
                .monthlyDataMap(Collections.emptyMap())
                .pastHistories(Collections.emptyList())
                .prevMonthSnapshot(Collections.emptyMap())
                .earliestMonthSnapshot(Collections.emptyMap())
                .build();
    }
}
