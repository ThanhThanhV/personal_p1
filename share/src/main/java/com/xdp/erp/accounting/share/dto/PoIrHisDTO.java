package com.xdp.erp.accounting.share.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PoIrHisDTO extends XDPBaseDTO {
    private Long id;
    private Long apDetailsId;
    private Long poDetailsId;
    private Long poHeaderId;
    private Integer apQuantity;
    private BigDecimal apLocalAmount;
    private BigDecimal apBaseAmount;
    private Long tax;
    private Integer apDocType;
    private Integer recordType;
    private Long currency;
    private Long itemId;
    private BigDecimal taxAmount;
}
