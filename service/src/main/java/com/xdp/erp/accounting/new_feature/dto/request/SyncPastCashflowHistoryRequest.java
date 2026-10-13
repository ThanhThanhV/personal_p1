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
@Schema(description = "Yêu cầu đồng bộ snapshot lịch sử dòng tiền các kỳ trong quá khứ")
public class SyncPastCashflowHistoryRequest {

    @Schema(description = "Từ kỳ/tháng (Định dạng MM/yyyy hoặc yyyy-MM). Nếu null tự động quét từ chứng từ/hóa đơn sớm nhất", example = "01/2024")
    private String fromDate;

    @Schema(description = "Đến kỳ/tháng (Định dạng MM/yyyy hoặc yyyy-MM). Nếu null mặc định đến hết tháng trước hiện tại", example = "05/2026")
    private String toDate;

    @Schema(description = "Chế độ chạy thử preview danh sách kỳ sẽ sync mà không ghi DB", example = "false")
    @Builder.Default
    private Boolean dryRun = false;
}
