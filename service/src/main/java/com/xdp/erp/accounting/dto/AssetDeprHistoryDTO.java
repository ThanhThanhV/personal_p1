package com.xdp.erp.accounting.dto;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class AssetDeprHistoryDTO extends XDPBaseDTO {

    private Long id;
    private Long assetDeprHeaderId;
    private Long assetId;
    private Long periodId;
    private BigDecimal deprAmount;
    private BigDecimal accumulatedDepr;
    private Integer expiredUl;
    private BigDecimal remainAmount;

    public AssetDeprHistoryDTO(Long assetId,BigDecimal deprAmount){
        this.assetId = assetId;
        this.deprAmount = deprAmount;
    }
}
