package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import javax.persistence.Column;
import java.math.BigDecimal;
import java.util.Date;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ContraHeaderDTO extends XDPBaseDTO {
    private Long id;

    private Date clearingDate;

    private BigDecimal payAmountTotal;

    private BigDecimal transAmountTotal;

    private BigDecimal balanceAmountTotal;

}

