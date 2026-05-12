package com.xdp.erp.accounting.share;

import com.xdp.erp.accounting.share.dto.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class UnitDTO  extends XDPBaseDTO {
    private Long id;
    private String unitCode;
    private String unitName;
    private Integer unitType;
    private Long standardUnitId;
    private Double exchangeRate;
    private String description;
}
