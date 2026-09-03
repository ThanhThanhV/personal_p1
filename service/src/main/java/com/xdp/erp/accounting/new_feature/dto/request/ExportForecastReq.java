package com.xdp.erp.accounting.new_feature.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ExportForecastReq {
    // Single ID hoặc ID alias
    @JsonAlias({"id", "forecastHeaderId"})
    private Long id;

    // Danh sách các ID Bảng dự báo cần export
    private List<Long> ids;

    // Single period alias (hỗ trợ cả "period" lẫn "forecastPeriod")
    @JsonAlias({"period", "forecastPeriod"})
    private String period;

    // Hoặc danh sách các Kỳ dự báo cần export (vd: ["01/2026", "02/2026"])
    private List<String> forecastPeriods;

    // Loại file xuất (EXCEL, etc.)
    private String exportType;
}
