package com.xdp.erp.accounting.dto.Report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * DTO cho báo cáo Thẻ tài sản (asset card), xây dựng theo hướng module assetAccounting mới:
 * phần thông tin đầu thẻ (nguyên giá, giá trị hiện tại, hao mòn lũy kế, tình trạng, thanh lý...)
 * lấy từ bảng AssetAccounting cục bộ - nguồn dữ liệu chuẩn sau khi xây assetAccounting,
 * thay vì chỉ dựa vào asset bên MD service như report cũ.
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportAssetCardDTO {
    // ----- Thông tin chung của tài sản (MD) -----
    private Long assetId;
    private String assetCode;
    private String assetName;
    private String groupName;
    private String organizationName;
    private String unitName;
    private Integer usefulLife;

    // ----- Thông tin đầu thẻ (nguồn: AssetAccounting) -----
    private Integer assetStatus;
    private Instant startDeprDate;
    private Integer expiredUl;
    private BigDecimal initialValue;
    private BigDecimal currentValue;
    private BigDecimal accumulatedDepr;
    private BigDecimal remainAmount;
    private Instant liquidatedDate;
    private Integer liquidateValue;
    private String liquidateReason;

    // ----- Lịch sử biến động nguyên giá -----
    private List<ReportAssetCardTransactionDTO> transactions;

    // ----- Khấu hao theo năm -----
    private List<ReportAssetCardYearlyDeprDTO> yearlyDepr;
}
