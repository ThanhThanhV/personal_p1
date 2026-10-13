package com.xdp.erp.accounting.new_feature.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Kết quả đồng bộ snapshot lịch sử dòng tiền trong quá khứ")
public class SyncPastCashflowHistoryResponse {

    @Schema(description = "Tổng số kỳ kế toán cần đồng bộ", example = "24")
    private Integer totalPeriods;

    @Schema(description = "Số kỳ đã đồng bộ thành công", example = "24")
    private Integer successCount;

    @Schema(description = "Kỳ bắt đầu", example = "01/2024")
    private String fromPeriod;

    @Schema(description = "Kỳ kết thúc", example = "05/2026")
    private String toPeriod;

    @Schema(description = "Danh sách các kỳ đã được đồng bộ snapshot")
    private List<String> syncedPeriods;

    @Schema(description = "Thông báo kết quả")
    private String message;
}
