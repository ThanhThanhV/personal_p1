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
public class EREItemDTO extends XDPBaseDTO {

    private Long id;

    private Long exchangeRateEvaluateId;

    private Long accountId;

    private Long partnerId;

    private String documentNumber;

    private Long documentTypeId;

    private BigDecimal transactionAmount;

    private Long exchangeRateId;

    private Long fromCurrencyId;

    private BigDecimal documentExRate;

    private BigDecimal exRateEvaluate;

    private BigDecimal diffExRate;

    private Long transactionHeaderId;

    private Long transactionItemId;

}

