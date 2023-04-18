package com.xdp.erp.accounting.dto;


import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class EREPostingDTO extends XDPBaseDTO {

    private Long id;

    private Long exchangeRateEvaluateId;

    private Long accountId;

    private Long exchangeRateId;

    private Long partnerId;

    private Integer recordType;

    private BigDecimal transactionAmount;

    private BigDecimal localAmount;

    private String description;

    private Long contraAccountId;

}

