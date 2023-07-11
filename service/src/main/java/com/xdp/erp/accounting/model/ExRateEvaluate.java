package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.request.oldMd.CreateExRateEvaluate;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.dto.ExRateEvaluateDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.util.Date;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ExRateEvaluate extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id", strategy = "com.xdp.lib.generator.SnowflakeId")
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

    @Column
    private Long exchangeRateTypeId;

    @Column
    private Date postingDate;

    @Column
    private Date docDate;

    @Column
    private String description;

    @Column
    private String exRateEvaluateNumber;

    @Column
    private Long accountingDeclarationId;

    @Column
    private Long reEvaluateAccountId;

    @Column
    private String approvedBy;

    @Column
    private Date approvedDate;


    public static ExRateEvaluate of(Long cid, String uid, ExRateEvaluateDTO request) {
        return ExRateEvaluate.builder()
                .fiscalYearId(request.getFiscalYearId())
                .periodId(request.getPeriodId())
                .invoiceFormatId(request.getInvoiceFormatId())
                .sobId(request.getSobId())
                .exRateEvaluateStage(request.getExRateEvaluateStage())
                .exchangeRateTypeId(request.getExchangeRateTypeId())
                .postingDate(request.getPostingDate())
                .docDate(request.getDocDate())
                .description(request.getDescription())
                .documentTypeId(request.getDocumentTypeId())
                .transactionTypeId(request.getTransactionTypeId())
                .accountingDeclarationId(request.getAccountingDeclarationId())
                .reEvaluateAccountId(request.getReEvaluateAccountId())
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
                .exchangeRateTypeId(request.getExchangeRateTypeId())
                .postingDate(request.getPostingDate())
                .docDate(request.getDocDate())
                .description(request.getDescription())
                .exRateEvaluateNumber(request.getExRateEvaluateNumber())
                .documentTypeId(request.getDocumentTypeId())
                .transactionTypeId(request.getTransactionTypeId())
                .accountingDeclarationId(request.getAccountingDeclarationId())
                .reEvaluateAccountId(request.getReEvaluateAccountId())
                .build();
    }

    public static ExRateEvaluateDTO toDTOFromCreateExRateEvaluate(CreateExRateEvaluate request) {
        return ExRateEvaluateDTO.builder()

                .fiscalYearId(request.getFiscalYearId())
                .periodId(request.getPeriodId())
                .invoiceFormatId(request.getInvoiceFormatId())
                .sobId(request.getSobId())
                .exRateEvaluateStage(request.getExRateEvaluateStage())
                .exchangeRateTypeId(request.getExchangeRateTypeId())
                .postingDate(request.getPostingDate())
                .docDate(request.getDocDate())
                .description(request.getDescription())
                .exRateEvaluateNumber(request.getExRateEvaluateNumber())
                .invoiceFormatId(request.getInvoiceFormatId())
                .documentTypeId(request.getDocumentTypeId())
                .transactionTypeId(request.getTransactionTypeId())
                .accountingDeclarationId(request.getAccountingDeclarationId())
                .reEvaluateAccountId(request.getReEvaluateAccountId())
                .build();
    }

    public ExRateEvaluateDTO toDTO(){
        return toDTO(this);
    }


}

