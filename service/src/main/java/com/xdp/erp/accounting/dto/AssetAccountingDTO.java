package com.xdp.erp.accounting.dto;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class AssetAccountingDTO extends XDPBaseDTO {
    private Long id;
    private Long assetId;
    private Integer assetStatus;
    private Instant startDeprDate;
    private Integer expiredUl;
    private BigDecimal initialValue;
    private BigDecimal currentValue;
    private BigDecimal accumulatedDepr;
    private Instant liquidatedDate;
    private Integer liquidateValue;
    private String liquidateReason;

}
