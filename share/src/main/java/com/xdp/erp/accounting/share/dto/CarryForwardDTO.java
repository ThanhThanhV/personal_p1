package com.xdp.erp.accounting.share.dto;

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
public class CarryForwardDTO extends XDPBaseDTO {

    private Long id;

    private Long sobId;

    private Long currencyId;

    private String description;

    private String carryForwardNumber;

    private Instant postingDate;

    private Instant docDate;

    private Long fiscalYearId;

    private Long periodId;

    private Integer carryForwardStage;

    private BigDecimal exchangeRate;

    private Long salePersonId;

    private Long transactionTypeId;

    private Long documentTypeId;

    private Long moduleId;


}

