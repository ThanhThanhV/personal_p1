package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.md.sdk.dto.BaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ErpContractDTO extends BaseDTO {
    private Long id;
    // Ngay ap dung
    private Instant effectiveDate;
    // Ngay ket thuc
    private Instant maturityDate;
    // So hop dong
    private String name;
    // Hop dong tin dung nam truoc
    private Long referenceId;
    // Tien te
    private Long currencyId;
    // Doi tuong cho vay
    private Long objectId;
    // Loai doi tuong VENDOR/CUSTOMER
    private String objectType;
    // Loai san pham tai chinh <> Dai han/ngan han
    private Long productTypeId;
    // Han muc hop dong
    private BigDecimal limitAmount;
    // Han muc con lai
    private BigDecimal balance;
    // Dien giai
    private String description;
    // danh sach tai san dam bao
    private List<CollateralAssetContractDTO> collateralAssetContracts;
    // Tong gia tri tai san dam bao
    private BigDecimal totalCollateralAssetAmount;
    // Han muc theo tai san dam bao
    private BigDecimal limitAmountByCollateralAsset;

    private Long companyId;
}
