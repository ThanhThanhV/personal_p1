package com.xdp.erp.accounting.new_feature.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Thông tin Cột Kỳ Báo cáo")
public class CashflowReportPeriodDTO {

    @Schema(description = "Mã định danh kỳ (VD: PREV_YEAR, CURRENT_YTD, M01, M02..., FULL_YEAR)", example = "M01")
    private String periodKey;

    @Schema(description = "Tên hiển thị kỳ (VD: Lũy kế đến 31/12/2025, Tháng 1, Năm tài chính)", example = "Tháng 1")
    private String periodName;

    @Schema(description = "Tháng trong năm (1 - 12, null nếu là kỳ lũy kế hoặc cả năm)", example = "1")
    private Integer month;

    @Schema(description = "Đánh dấu là cột lũy kế", example = "false")
    private Boolean isCumulative;
}
