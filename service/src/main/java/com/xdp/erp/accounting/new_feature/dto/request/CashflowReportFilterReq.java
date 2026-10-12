package com.xdp.erp.accounting.new_feature.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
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
    @Min(value = 1900, message = "year must be >= 1900")
    @Max(value = 2100, message = "year must be <= 2100")
    private Integer year;

    @Schema(description = "Từ tháng/năm (Định dạng MM/yyyy, VD: 02/2025)", example = "02/2025")
    @Pattern(regexp = "^(0[1-9]|1[0-2])/\\d{4}$", message = "fromDate must be in format MM/yyyy")
    private String fromDate;

    @Schema(description = "Đến tháng/năm (Định dạng MM/yyyy, VD: 05/2026)", example = "05/2026")
    @Pattern(regexp = "^(0[1-9]|1[0-2])/\\d{4}$", message = "toDate must be in format MM/yyyy")
    private String toDate;

    @Schema(description = "Loại hiển thị cột: ALL (Tất cả - mặc định), FORECAST (Chỉ Dự báo), ACTUAL (Chỉ Thực tế), VARIANCE (Chỉ Chênh lệch)", example = "ALL")
    @Builder.Default
    @Pattern(regexp = "^(ALL|FORECAST|ACTUAL|VARIANCE)$", message = "displayType must be ALL, FORECAST, ACTUAL, or VARIANCE")
    private String displayType = "ALL";

    @Schema(description = "Tháng hiện tại dùng để tổng hợp cột Lũy kế đến tháng hiện tại (1 - 12)", example = "6")
    @Min(value = 1, message = "currentMonth must be between 1 and 12")
    @Max(value = 12, message = "currentMonth must be between 1 and 12")
    private Integer currentMonth;

    @Schema(description = "ID đơn vị tiền tệ quy đổi (nếu có)")
    private Long currencyId;
}
