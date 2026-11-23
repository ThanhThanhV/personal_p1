package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.new_feature.dto.CollateralAssetContractDTO;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.annotation.IdSnowflake;
import com.xdp.lib.dto.RequestContext;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.apache.commons.collections.CollectionUtils;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "collateral_asset_contract")
public class CollateralAssetContract extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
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

    public static CollateralAssetContract of(RequestContext context, CollateralAssetContractDTO collateralAssetContractDTO) {
        return CollateralAssetContract.builder()
                .collateralAssetId(collateralAssetContractDTO.getCollateralAssetId())
                .code(collateralAssetContractDTO.getCode())
                .name(collateralAssetContractDTO.getName())
                .currencyId(collateralAssetContractDTO.getCurrencyId())
                .exchangeRate(collateralAssetContractDTO.getExchangeRate())
                .originalAmount(collateralAssetContractDTO.getOriginalAmount())
                .convertedAmount(collateralAssetContractDTO.getConvertedAmount())
                .description(collateralAssetContractDTO.getDescription())
                .contractId(collateralAssetContractDTO.getContractId())
                .contractCode(collateralAssetContractDTO.getContractCode())
                .status(Constants.STATUS_ACTIVE)
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .build();
    }

    public CollateralAssetContractDTO toDTO(){
        return CollateralAssetContractDTO.builder()
                .id(this.getId())
                .collateralAssetId(this.getCollateralAssetId())
                .code(this.getCode())
                .name(this.getName())
                .currencyId(this.getCurrencyId())
                .exchangeRate(this.getExchangeRate())
                .originalAmount(this.getOriginalAmount())
                .convertedAmount(this.getConvertedAmount())
                .description(this.getDescription())
                .contractId(this.getContractId())
                .contractCode(this.getContractCode())
                .status(this.getStatus())
                .build();
    }

    public static List<CollateralAssetContractDTO> toDTOList(List<CollateralAssetContract> entities) {
        if (CollectionUtils.isEmpty(entities)) {
            return Collections.emptyList();
        }

        return entities.stream()
                .map(CollateralAssetContract::toDTO)
                .toList();
    }
}
