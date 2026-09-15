package com.xdp.erp.accounting.dto.oldMd;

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
public class GlTransDetailsDTO extends XDPBaseDTO {

    private Long id;

    private Long glTransHeaderId;

    private Long cashflowTypeId;

    private Long accountId;

    private Integer recordType;

    private BigDecimal transactionAmount;

    private BigDecimal localAmount;

    private String description;

    private Long referenceItemId;

    private Long segment01 = 0l;

    private Long segment02 = 0l;

    private Long segment03 = 0l;

    private Long segment04 = 0l;

    private Long segment05 = 0l;

    private Long segment06 = 0l;

    private Long segment07 = 0l;

    private Long segment08 = 0l;

    private Long segment09 = 0l;

    private Long segment10 = 0l;

    private Long taxId;

    private Boolean isTax;
}

