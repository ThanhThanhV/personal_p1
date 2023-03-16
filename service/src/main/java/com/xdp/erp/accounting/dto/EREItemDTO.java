package com.xdp.erp.accounting.dto;


import com.xdp.erp.accounting.model.ArPaymentHeader;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class EREItemDTO extends XDPBaseDTO {

    private Long id;

    private Long exchangeRateEvaluateId;

    private Long accountId;

    private String accountCode;

    private Long customerId;

    private Long transactionHeaderId;

    private String documentNumber;

    private Long documentTypeId;

    private BigDecimal baseAmount;

    private Long exchangeRateId;

    private BigDecimal documentExRate;

    private BigDecimal exRateEvaluate;


}

