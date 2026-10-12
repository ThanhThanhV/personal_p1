package com.xdp.erp.accounting.new_feature.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * DTO phân rã số dư tiền thực tế thành 3 loại:
 * 1. Tiền mặt (TK 111)
 * 2. Tiền gửi ngân hàng (TK 112)
 * 3. Kỳ phiếu / Tiền gửi tiết kiệm (TGTK) dưới 1 tháng (TK 128 / 1281)
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Phân rã số dư tiền theo 3 loại: Tiền mặt, Tiền gửi NH, Kỳ phiếu / TGTK dưới 1 tháng")
public class CashBalanceBreakdownDTO {

    @Schema(description = "Tiền mặt (Tài khoản 111*)")
    @Builder.Default
    private BigDecimal cashAmount = BigDecimal.ZERO;

    @Schema(description = "Tiền gửi ngân hàng (Tài khoản 112*)")
    @Builder.Default
    private BigDecimal bankAmount = BigDecimal.ZERO;

    @Schema(description = "Kỳ phiếu / TGTK dưới 1 tháng (Tài khoản 128*, 1281*)")
    @Builder.Default
    private BigDecimal depositAmount = BigDecimal.ZERO;

    @Schema(description = "Tổng cộng số dư tiền = Tiền mặt + Tiền gửi NH + Kỳ phiếu/TGTK")
    @Builder.Default
    private BigDecimal totalAmount = BigDecimal.ZERO;

    public static CashBalanceBreakdownDTO of(BigDecimal cash, BigDecimal bank, BigDecimal deposit) {
        BigDecimal c = cash != null ? cash : BigDecimal.ZERO;
        BigDecimal b = bank != null ? bank : BigDecimal.ZERO;
        BigDecimal d = deposit != null ? deposit : BigDecimal.ZERO;
        return CashBalanceBreakdownDTO.builder()
                .cashAmount(c)
                .bankAmount(b)
                .depositAmount(d)
                .totalAmount(c.add(b).add(d))
                .build();
    }
}
