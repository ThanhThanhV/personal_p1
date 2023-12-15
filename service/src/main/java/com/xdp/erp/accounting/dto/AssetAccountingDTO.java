package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class AssetAccountingDTO extends XDPBaseDTO {
    private Long id;
    private Long assetId;
    private Integer assetStatus;
    private Date startDeprDate;
    private Integer expiredUl;
    private BigDecimal initialValue;
    private BigDecimal currentValue;
    private BigDecimal accumulatedDepr;
    private Date liquidatedDate;
    private Integer liquidateValue;
    private String liquidateReason;

}
