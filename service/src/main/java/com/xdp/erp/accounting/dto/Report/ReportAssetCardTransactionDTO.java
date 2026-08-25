package com.xdp.erp.accounting.dto.Report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Một dòng trong bảng "lịch sử biến động nguyên giá" của báo cáo thẻ tài sản.
 * changeAmount: số phát sinh trên tài khoản nguyên giá của riêng chứng từ này (tăng: dương, giảm: âm).
 * accumulatedValue: giá trị nguyên giá lũy kế của tài sản tính đến hết chứng từ này (đã cộng dồn theo thời gian posting).
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportAssetCardTransactionDTO {
    private Long faTransHeaderId;
    private String documentNumber;
    private String description;
    private Instant docDate;
    private Instant postingDate;
    private Integer funcType;
    private String funcTypeName;
    private BigDecimal changeAmount;
    private BigDecimal accumulatedValue;
}
