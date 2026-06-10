package com.xdp.erp.accounting.share.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.List;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class CoElementDTO extends XDPBaseDTO {
    private Long id;

    private Long transactionItemId;

    private Long transactionHeaderId;

    private Long accountId;

    private Integer recordType;

    private BigDecimal originalAmount;

    private BigDecimal localAmount;

    private String description;

    private Long segment01;

    private Long segment02;

    private Long segment03;

    private Long segment04;

    private Long segment05;

    private Long segment06;

    private Long segment07;

    private Long segment08;

    private Long segment09;

    private Long segment10;
    private Long activityCenterId;
    private Long itemId;
    private List<CoElementDetailDTO> details;
    private Long controllingAreaId;
    private Long secondaryCostElementId;
}
