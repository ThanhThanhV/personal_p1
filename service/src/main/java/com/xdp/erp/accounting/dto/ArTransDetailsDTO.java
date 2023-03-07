package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import com.xdp.erp.md.share.dto.CarryForwardDTO;
import com.xdp.erp.md.share.dto.CarryForwardItemDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import javax.persistence.Column;
import java.math.BigDecimal;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ArTransDetailsDTO extends XDPBaseDTO {
    private Long id;

    private Long arTransHeaderId;

    private Long accountId;

    private Integer recordType;

    private BigDecimal localAmount;

    private BigDecimal baseAmount;

    private String description;

    private Long segment01 = 0L;

    private Long segment02 = 0L;

    private Long segment03 = 0L;

    private Long segment04 = 0L;

    private Long segment05 = 0L;

    private Long segment06 = 0L;

    private Long segment07 = 0L;

    private Long segment08 = 0L;

    private Long segment09 = 0L;

    private Long segment10 = 0L;

}

