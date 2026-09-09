package com.xdp.erp.accounting.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ToolAllocationReportRequest {

    @Schema(description = "From date in format yyyy-MM-dd", example = "2024-01-01", name = "fromDate")
    private String fromDate;
    @Schema(description = "To date in format yyyy-MM-dd", example = "2024-12-31", name = "toDate")
    private String toDate;
    @Schema(description = "sobId", example = "12345", name = "sobId")
    private Long sobId;
    @Schema(description = "companyId", example = "137", name = "companyId")
    private Long companyId;
    // Giữ Boolean (nullable), KHÔNG đổi sang primitive boolean: với @AllArgsConstructor + @Builder +
    // -parameters, Jackson có thể deserialize qua constructor all-args, nên field initializer
    // "= Boolean.FALSE" không đáng tin cậy (JSON thiếu field -> null bị gán đè qua constructor).
    // Primitive boolean còn tệ hơn: 2 bean ObjectMapper xung đột trong project (AppConfig vs
    // JsonObjectConfig, xem JsonObjectConfig#objectMapper @ConditionalOnMissingBean) khiến bean nào
    // active phụ thuộc thứ tự load config — bean "trần" của AppConfig không có
    // FAIL_ON_NULL_FOR_PRIMITIVES=false nên throw luôn khi map null vào primitive qua constructor.
    // -> luôn coi null là "chưa chọn" (false) tại nơi dùng bằng Boolean.TRUE.equals(...), không unbox
    // trực tiếp getFullyAllocated(). Xem AssetAccountingService (dòng gọi getFullyAllocated()).
    @Schema(description = "fullyAllocated", example = "false", name = "fullyAllocated")
    @Builder.Default
    private Boolean fullyAllocated = Boolean.FALSE;
    @Schema(description = "assetType", example = "1", name = "assetType")
    private Integer assetType;
    @Schema(description = "assetGroup", example = "[1, 2, 3]", name = "assetGroup")
    private List<Long> assetGroup;
    @Schema(description = "asset", example = "[1, 2, 3]", name = "asset")
    private List<Long> asset;
    @Schema(description = "valueAccount", example = "[1, 2, 3]", name = "valueAccount")
    private List<Long> valueAccount;
    @Schema(description = "accumulatedDeprAccount", example = "[1, 2, 3]", name = "accumulatedDeprAccount")
    private List<Long> expenseAccount;
    @Schema(description = "deprAccount", example = "[1, 2, 3]", name = "deprAccount")
    private List<Long> deprAccount;
}
