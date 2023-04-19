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
public class EREPostingDTO extends XDPBaseDTO {

    private Long id;

    private Long exchangeRateEvaluateId;

    private Long accountId;

    private Long fromCurrencyId;

    private Long partnerId;

    private Integer recordType;

    private BigDecimal transactionAmount;

    private BigDecimal localAmount;

    private Date docDate;

    private Date postingDate;

    private String description;

    private Long offSetAccountId;

    private Long documentNumber;

    private Integer isReverse;

}

