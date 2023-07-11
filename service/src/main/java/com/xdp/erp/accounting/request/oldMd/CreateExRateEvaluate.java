package com.xdp.erp.accounting.request.oldMd;

import com.xdp.erp.accounting.dto.oldMd.ERERateDTO;
import com.xdp.erp.md.share.dto.ExRateEvaluateDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.Date;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CreateExRateEvaluate {

    private Long id;

    private Long fiscalYearId;

    private Long periodId;

    private Long documentTypeId;

    private Long transactionTypeId;

    private Long sobId;

    private Integer exRateEvaluateStage;

    private Long exchangeRateTypeId;

    private Date postingDate;

    private Date docDate;

    private String description;

    private String exRateEvaluateNumber;

    private Long invoiceFormatId;

    private Long accountingDeclarationId;

    private Long reEvaluateAccountId;

    private Date createDate;

    private String createBy;

    private Date modifiedDate;

    private String updateBy;

    private Long approvedBy;

    private Date approvedDate;

    private List<ERERateDTO> exRateDTOList;

    public static CreateExRateEvaluate ofFromExRateEvaluateDTO(ExRateEvaluateDTO request) {
        return CreateExRateEvaluate.builder()
                .id(request.getId())
                .fiscalYearId(request.getFiscalYearId())
                .periodId(request.getPeriodId())
                .documentTypeId(request.getDocumentTypeId())
                .transactionTypeId(request.getTransactionTypeId())
                .sobId(request.getSobId())
                .exRateEvaluateNumber(request.getExRateEvaluateNumber())
                .exRateEvaluateStage(request.getExRateEvaluateStage())
                .exchangeRateTypeId(request.getExchangeRateTypeId())
                .postingDate(request.getPostingDate())
                .docDate(request.getDocDate())
                .invoiceFormatId(request.getInvoiceFormatId())
                .accountingDeclarationId(request.getAccountingDeclarationId())
                .reEvaluateAccountId(request.getReEvaluateAccountId())
                .createDate(request.getCreateDate())
                .createBy(request.getCreateBy())
                .modifiedDate(request.getModifiedDate())
                .updateBy(request.getUpdateBy())
                .approvedBy(request.getApprovedBy())
                .approvedDate(request.getApprovedDate())
                .description(request.getDescription())
                .build();
    }

}

