package com.xdp.erp.accounting.new_feature.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Số tiền Dự báo và Thực tế theo từng kỳ")
public class CashflowPeriodAmountDTO {

    @Schema(description = "Số tiền Dự báo", example = "100000000.00")
    @Builder.Default
    private BigDecimal forecastAmount = BigDecimal.ZERO;

    @Schema(description = "Số tiền Thực tế (đã thanh toán)", example = "95000000.00")
    @Builder.Default
    private BigDecimal actualAmount = BigDecimal.ZERO;

    @Schema(description = "Chênh lệch (Thực tế - Dự báo)", example = "-5000000.00")
    @Builder.Default
    private BigDecimal variance = BigDecimal.ZERO;

    public static CashflowPeriodAmountDTO of(BigDecimal forecast, BigDecimal actual) {
        BigDecimal f = forecast != null ? forecast : BigDecimal.ZERO;
        BigDecimal a = actual != null ? actual : BigDecimal.ZERO;
        return CashflowPeriodAmountDTO.builder()
                .forecastAmount(f)
                .actualAmount(a)
                .variance(a.subtract(f))
                .build();
    }
}
