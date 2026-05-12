package com.xdp.erp.accounting.share.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.time.Instant;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ExRateEvaluateDTO extends XDPBaseDTO {

    private Long id;

    private Long fiscalYearId;

    private Long periodId;

    private Long documentTypeId;

    private Long transactionTypeId;

    private Long sobId;

    private Integer exRateEvaluateStage;

    private Long exchangeRateTypeId;

    private Instant postingDate;

    private Instant docDate;

    private String description;

    private String exRateEvaluateNumber;

    private Long invoiceFormatId;

    private Long accountingDeclarationId;

    private Long reEvaluateAccountId;

    private Instant createDate;

    private String createBy;

    private Instant modifiedDate;

    private String updateBy;

    private Long approvedBy;

    private Instant approvedDate;

}
