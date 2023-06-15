package com.xdp.erp.accounting.dto;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ResultAccountForwardDTO {
    private Long carryForwardItemId;

    private Long accountIdReceiver;
    private Long accountIdSender;
    private BigDecimal endBalanceReceiver;
    private BigDecimal endBalanceSender;
    private BigDecimal localAmount;

    private String description;

    private Integer sequence;

    private Integer accountForwardType;



}

