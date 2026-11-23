package com.xdp.erp.accounting.new_feature.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class CollateralAssetContractDTO {
    private Long id;
    // id tai san dam bao
    private Long collateralAssetId;
    // Mã TSĐB
    private String code;
    // Tên Tài sản đảm bảo
    private String name;
    // Loại tiền
    private Long currencyId;
    // Tỷ giá
    private BigDecimal exchangeRate;
    // Giá trị nguyên tệ
    private BigDecimal originalAmount;
    // Giá trị bản tệ
    private BigDecimal convertedAmount;
    // Mo ta
    private String description;
    // id hop dong
    private Long contractId;
    // ma hop dong
    private String contractCode;
    // trang thai
    private Integer status;
}
