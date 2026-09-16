package com.xdp.erp.accounting.new_feature.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Bộ lọc tra cứu Báo cáo Dòng tiền (Dự báo vs Thực tế)")
public class CashflowReportFilterReq {

    @Schema(description = "Năm tài chính (VD: 2026). Nếu không truyền fromDate/toDate, mặc định lấy cả năm này.", example = "2026")
    private Integer year;

    @Schema(description = "Từ tháng/năm (Định dạng MM/yyyy, VD: 02/2025)", example = "02/2025")
    private String fromDate;

    @Schema(description = "Đến tháng/năm (Định dạng MM/yyyy, VD: 05/2026)", example = "05/2026")
    private String toDate;

    @Schema(description = "Loại hiển thị cột: ALL (Tất cả - mặc định), FORECAST (Chỉ Dự báo), ACTUAL (Chỉ Thực tế)", example = "ALL")
    @Builder.Default
    private String displayType = "ALL";

    @Schema(description = "Tháng hiện tại dùng để tổng hợp cột Lũy kế đến tháng hiện tại (1 - 12)", example = "6")
    private Integer currentMonth;

    @Schema(description = "ID đơn vị tiền tệ quy đổi (nếu có)")
    private Long currencyId;
}
