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
public class EREPostingDTO extends XDPBaseDTO {

    private Long id;

    private Long exchangeRateEvaluateId;

    private Long accountId;

    private Long currencyId;

    private Integer recordType;

    private BigDecimal transactionAmount;

    private BigDecimal localAmount;

    private Instant docDate;

    private Instant postingDate;

    private String description;

    private Long reEvaluateAccountId;

    private Integer link;

    private Integer isReverse;

}

