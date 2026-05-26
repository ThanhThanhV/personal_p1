package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.request.oldMd.CreateExRateEvaluate;
import com.xdp.erp.accounting.share.dto.ExRateEvaluateDTO;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.xdp.lib.annotation.IdSnowflake;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import org.springframework.data.annotation.LastModifiedDate;

import java.time.Instant;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ExRateEvaluate extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private Long fiscalYearId;
    @Column
    private Long periodId;
    @Column
    private Long invoiceFormatId;
    @Column
    private Long documentTypeId;
    @Column
    private Long transactionTypeId;
    @Column
    private Long sobId;
    @Column
    private Integer exRateEvaluateStage;

    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant postingDate;

    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant docDate;

    @Column
    private String description;

    @Column
    private String exRateEvaluateNumber;

    @Column
    private Long accountingDeclarationId;

    @Column
    private String approvedBy;

    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant approvedDate;


    public static ExRateEvaluate of(Long cid, String uid, ExRateEvaluateDTO request) {
        return ExRateEvaluate.builder()
                .fiscalYearId(request.getFiscalYearId())
                .periodId(request.getPeriodId())
                .invoiceFormatId(request.getInvoiceFormatId())
                .sobId(request.getSobId())
                .exRateEvaluateStage(request.getExRateEvaluateStage())
                .postingDate(request.getPostingDate())
                .docDate(request.getDocDate())
                .description(request.getDescription())
                .documentTypeId(request.getDocumentTypeId())
                .transactionTypeId(request.getTransactionTypeId())
                .accountingDeclarationId(request.getAccountingDeclarationId())

                .build();

    }



    public static ExRateEvaluateDTO toDTO(ExRateEvaluate request) {
        return ExRateEvaluateDTO.builder()
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .id(request.getId())
                .status(request.getStatus())
                .fiscalYearId(request.getFiscalYearId())
                .periodId(request.getPeriodId())
                .invoiceFormatId(request.getInvoiceFormatId())
                .sobId(request.getSobId())
                .exRateEvaluateStage(request.getExRateEvaluateStage())
                .postingDate(request.getPostingDate())
                .docDate(request.getDocDate())
                .description(request.getDescription())
                .exRateEvaluateNumber(request.getExRateEvaluateNumber())
                .documentTypeId(request.getDocumentTypeId())
                .transactionTypeId(request.getTransactionTypeId())
                .accountingDeclarationId(request.getAccountingDeclarationId())

                .build();
    }

    public static ExRateEvaluateDTO toDTOFromCreateExRateEvaluate(CreateExRateEvaluate request) {
        return ExRateEvaluateDTO.builder()

                .fiscalYearId(request.getFiscalYearId())
                .periodId(request.getPeriodId())
                .invoiceFormatId(request.getInvoiceFormatId())
                .sobId(request.getSobId())
                .exRateEvaluateStage(request.getExRateEvaluateStage())
                .postingDate(request.getPostingDate())
                .docDate(request.getDocDate())
                .description(request.getDescription())
                .exRateEvaluateNumber(request.getExRateEvaluateNumber())
                .invoiceFormatId(request.getInvoiceFormatId())
                .documentTypeId(request.getDocumentTypeId())
                .transactionTypeId(request.getTransactionTypeId())
                .accountingDeclarationId(request.getAccountingDeclarationId())
                
                .build();
    }

    public ExRateEvaluateDTO toDTO(){
        return toDTO(this);
    }


}

