package com.xdp.erp.accounting.new_feature.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Kết quả Ma trận Báo cáo Dòng tiền (Dự báo vs Thực tế đa kỳ)")
public class CashflowReportMatrixResponse {

    @Schema(description = "Năm tài chính báo cáo", example = "2026")
    private Integer year;

    @Schema(description = "Loại hiển thị cột (ALL, FORECAST, ACTUAL)", example = "ALL")
    private String displayType;

    @Schema(description = "Tháng hiện tại dùng để tổng hợp lũy kế", example = "6")
    private Integer currentMonth;

    @Schema(description = "Danh sách các cột kỳ thời gian (Lũy kế năm trước, Lũy kế giữa kỳ, 12 Tháng, Năm tài chính)")
    @Builder.Default
    private List<CashflowReportPeriodDTO> periods = new ArrayList<>();

    @Schema(description = "Danh sách các hàng chỉ tiêu ma trận phân cấp")
    @Builder.Default
    private List<CashflowReportMatrixRow> rows = new ArrayList<>();
}
