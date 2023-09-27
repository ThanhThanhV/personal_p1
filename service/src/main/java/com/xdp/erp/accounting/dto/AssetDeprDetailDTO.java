package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class AssetDeprDetailDTO extends XDPBaseDTO {

    private Long id;
    private Long assetDeprHeaderId;
    private Long assetId;
    private Integer sequence;
    private BigDecimal deprAmount = BigDecimal.ZERO;
    private Long segmentValueId;

}
