package com.xdp.erp.accounting.share.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@EqualsAndHashCode(callSuper = true)
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CarryForwardItemDTO extends XDPBasePersistModel<Long> {

    private Long id;

    private String year;

    private String month;

    private Integer accountForwardType;

    private String description;

    private Long accountIdSender;

    private Long accountIdReceiver;

    private BigDecimal localAmount;

    private Integer sequence;

    private Long carryForwardId;


}

