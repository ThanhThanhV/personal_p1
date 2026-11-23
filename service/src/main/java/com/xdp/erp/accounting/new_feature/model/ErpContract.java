package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.new_feature.dto.ErpContractDTO;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import com.xdp.lib.annotation.IdSnowflake;
import com.xdp.lib.dto.RequestContext;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "erp_contract")
@EqualsAndHashCode(callSuper = false)
public class ErpContract extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    // Ngay ap dung
    private Instant effectiveDate;
    // Ngay ket thuc
    private Instant maturityDate;
    // Hop dong tin dung nam truoc
    private Long referenceId;
    // So hop dong
    private String name;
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
    // Tong gia tri tai san dam bao
    private BigDecimal totalCollateralAssetAmount;
    // Han muc theo tai san dam bao
    private BigDecimal limitAmountByCollateralAsset;

    private Long companyId;

    public void updateFrom(RequestContext requestContext, ErpContractDTO erpContractDTO) {
        this.setEffectiveDate(erpContractDTO.getEffectiveDate());
        this.setMaturityDate(erpContractDTO.getMaturityDate());
        this.setName(erpContractDTO.getName());
        this.setCurrencyId(erpContractDTO.getCurrencyId());
        this.setObjectId(erpContractDTO.getObjectId());
        this.setObjectType(erpContractDTO.getObjectType());
        this.setProductTypeId(erpContractDTO.getProductTypeId());
        this.setReferenceId(erpContractDTO.getReferenceId());
        this.setLimitAmount(erpContractDTO.getLimitAmount());
        this.setBalance(erpContractDTO.getBalance());
        this.setStatus(erpContractDTO.getStatus());
        this.setDescription(erpContractDTO.getDescription());
        this.setTotalCollateralAssetAmount(erpContractDTO.getTotalCollateralAssetAmount());
        this.setLimitAmountByCollateralAsset(erpContractDTO.getLimitAmountByCollateralAsset());
    }

    public static ErpContract of(RequestContext context, ErpContractDTO erpContractDTO) {
        return ErpContract.builder()
                .effectiveDate(erpContractDTO.getEffectiveDate())
                .maturityDate(erpContractDTO.getMaturityDate())
                .name(erpContractDTO.getName())
                .referenceId(erpContractDTO.getReferenceId())
                .currencyId(erpContractDTO.getCurrencyId())
                .objectId(erpContractDTO.getObjectId())
                .objectType(erpContractDTO.getObjectType())
                .productTypeId(erpContractDTO.getProductTypeId())
                .limitAmount(erpContractDTO.getLimitAmount())
                .balance(erpContractDTO.getBalance())
                .description(erpContractDTO.getDescription())
                .totalCollateralAssetAmount(erpContractDTO.getTotalCollateralAssetAmount())
                .limitAmountByCollateralAsset(erpContractDTO.getLimitAmountByCollateralAsset())
                .companyId(context.getCompanyId())
                .status(erpContractDTO.getStatus() != null ? erpContractDTO.getStatus() : 1)
                .createBy(context.getRequester())
                .build();
    }

    public ErpContractDTO toDTO(){
        return ErpContractDTO.builder()
                .id(this.getId())
                .effectiveDate(this.getEffectiveDate())
                .maturityDate(this.getMaturityDate())
                .name(this.getName())
                .referenceId(this.getReferenceId())
                .currencyId(this.getCurrencyId())
                .objectId(this.getObjectId())
                .objectType(this.getObjectType())
                .productTypeId(this.getProductTypeId())
                .limitAmount(this.getLimitAmount())
                .balance(this.getBalance())
                .description(this.getDescription())
                .totalCollateralAssetAmount(this.getTotalCollateralAssetAmount())
                .limitAmountByCollateralAsset(this.getLimitAmountByCollateralAsset())
                .status(this.getStatus())
                .createBy(this.getCreateBy())
                .build();
    }
}
