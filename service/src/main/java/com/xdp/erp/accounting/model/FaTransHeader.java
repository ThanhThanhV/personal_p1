package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.FaTransHeaderDTO;
import com.xdp.erp.accounting.request.CreateFaTransHeader;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;

import com.xdp.erp.accounting.utils.Constants;
import com.xdp.workflow.sdk.model.WorkflowProcess;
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

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class FaTransHeader extends XDPBasePersistModel<Long> implements WorkflowProcess {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private Long periodId;
    @Column
    private Long currencyId;
    @Column
    private BigDecimal exchangeRate;
    @Column
    private Integer transactionStage;
    @Column
    private Long moduleId;
    @Column
    private String description;

    private String documentNumber;
    @Column
    private String referenceDocument;
    @Column
    private Integer postingType;
    @Column
    private Long editFromId;
    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant docDate;
    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant postingDate;
    @Column
    private Long sobId;
    @Column
    private Long transactionTypeId;
    @Column
    private Integer funcType;
    @Column
    private Long documentTypeId;
    @Column
    private Long assetId;
    @Column
    private Long assetGroupId;
    @Column
    private Long newAssetGroupId;
    @Column
    private Long salePersonId;
    @Column
    private String approvedBy;
    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant approvedDate;
    @Column
    private Long fiscalYearId;
    @Column
    private String printFormatNumber;
    @Column
    private Integer cancelStatus;
    @Column
    private Long cancelFromId;
    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant startDeprDate;
    @Column
    private Boolean positive;
    @Column
    private Long idFrom;

    private String application;

    @Column
    private String refExportEtc;
    @Column
    private BigDecimal transactionAmount;
    private Long processInstanceId;
    private String state;
    private String type;
    private String adjustType;
    private String exchangeRateType;

    public static FaTransHeader of(Long cid, String uid, CreateFaTransHeader request){
        return FaTransHeader.builder()

                .periodId(request.getPeriodId())
                .currencyId(request.getCurrencyId())
                .exchangeRate(request.getExchangeRate())
                .transactionStage(request.getTransactionStage())
                .moduleId(request.getModuleId())
                .description(request.getDescription())
                .documentNumber(request.getDocumentNumber())
                .referenceDocument(request.getReferenceDocument())
                .postingType(request.getPostingType())
                .editFromId(request.getEditFromId())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .sobId(request.getSobId())
                .transactionTypeId(request.getTransactionTypeId())
                .funcType(request.getFuncType())
                .documentTypeId(request.getDocumentTypeId())
                .assetId(request.getAssetId())
                .assetGroupId(request.getAssetGroupId())
                .newAssetGroupId(request.getNewAssetGroupId())
                .salePersonId(request.getSalePersonId())
                .approvedBy(request.getApprovedBy())
                .approvedDate(request.getApprovedDate())
                .fiscalYearId(request.getFiscalYearId())
                .cancelStatus(request.getCancelStatus() == null ? Constants.CANCEL_STATUS_NORMAL : request.getCancelStatus())
                .startDeprDate(request.getStartDeprDate())
                .positive(request.getPositive() != null ? request.getPositive() : true)
                .printFormatNumber(request.getPrintFormatNumber())
                .cancelFromId(request.getCancelFromId())
                .idFrom(request.getIdFrom())
                .application(request.getApplication())
                .refExportEtc(request.getRefExportEtc())
                .transactionAmount(request.getTransactionAmount())
                .processInstanceId(request.getProcessInstanceId())
                .state(request.getState())
                .type(request.getType())
                .adjustType(request.getAdjustType())
                .exchangeRateType(request.getExchangeRateType())
                .build();

    }

    public static FaTransHeader of(Long cid, String uid, FaTransHeaderDTO request){
        return FaTransHeader.builder()

                .periodId(request.getPeriodId())
                .currencyId(request.getCurrencyId())
                .exchangeRate(request.getExchangeRate())
                .transactionStage(request.getTransactionStage())
                .moduleId(request.getModuleId())
                .description(request.getDescription())
                .documentNumber(request.getDocumentNumber())
                .referenceDocument(request.getReferenceDocument())
                .postingType(request.getPostingType())
                .editFromId(request.getEditFromId())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .sobId(request.getSobId())
                .transactionTypeId(request.getTransactionTypeId())
                .funcType(request.getFuncType())
                .documentTypeId(request.getDocumentTypeId())
                .assetId(request.getAssetId())
                .assetGroupId(request.getAssetGroupId())
                .newAssetGroupId(request.getNewAssetGroupId())
                .salePersonId(request.getSalePersonId())
                .approvedBy(request.getApprovedBy())
                .approvedDate(request.getApprovedDate())
                .fiscalYearId(request.getFiscalYearId())
                .cancelStatus(request.getCancelStatus() == null ? Constants.CANCEL_STATUS_NORMAL : request.getCancelStatus())
                .startDeprDate(request.getStartDeprDate())
                .positive(request.getPositive() != null ? request.getPositive() : true)
                .printFormatNumber(request.getPrintFormatNumber())
                .cancelFromId(request.getCancelFromId())
                .idFrom(request.getIdFrom())
                .application(request.getApplication())
                .refExportEtc(request.getRefExportEtc())
                .transactionAmount(request.getTransactionAmount())
                .processInstanceId(request.getProcessInstanceId())
                .state(request.getState())
                .type(request.getType())
                .adjustType(request.getAdjustType())
                .exchangeRateType(request.getExchangeRateType())
                .build();

    }

    public static FaTransHeaderDTO toDTO(FaTransHeader request){
        return FaTransHeaderDTO.builder()

                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .periodId(request.getPeriodId())
                .currencyId(request.getCurrencyId())
                .exchangeRate(request.getExchangeRate())
                .transactionStage(request.getTransactionStage())
                .moduleId(request.getModuleId())
                .description(request.getDescription())
                .documentNumber(request.getDocumentNumber())
                .referenceDocument(request.getReferenceDocument())
                .postingType(request.getPostingType())
                .editFromId(request.getEditFromId())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .sobId(request.getSobId())
                .transactionTypeId(request.getTransactionTypeId())
                .funcType(request.getFuncType())
                .documentTypeId(request.getDocumentTypeId())
                .assetId(request.getAssetId())
                .assetGroupId(request.getAssetGroupId())
                .newAssetGroupId(request.getNewAssetGroupId())
                .salePersonId(request.getSalePersonId())
                .approvedBy(request.getApprovedBy())
                .approvedDate(request.getApprovedDate())
                .fiscalYearId(request.getFiscalYearId())
                .cancelStatus(request.getCancelStatus())
                .startDeprDate(request.getStartDeprDate())
                .positive(request.getPositive() != null ? request.getPositive() : true)
                .printFormatNumber(request.getPrintFormatNumber())
                .cancelFromId(request.getCancelFromId())
                .idFrom(request.getIdFrom())
                .application(request.getApplication())
                .refExportEtc(request.getRefExportEtc())
                .transactionAmount(request.getTransactionAmount())
                .processInstanceId(request.getProcessInstanceId())
                .state(request.getState())
                .type(request.getType())
                .adjustType(request.getAdjustType())
                .exchangeRateType(request.getExchangeRateType())
                .build();
    }

    public FaTransHeaderDTO toDTO(){
        return toDTO(this);
    }

    public static FaTransHeaderDTO toDTOFromFaTransHeader(Long cid, String uid, CreateFaTransHeader request){

        return FaTransHeaderDTO.builder()
                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())


                .periodId(request.getPeriodId())
                .currencyId(request.getCurrencyId())
                .exchangeRate(request.getExchangeRate())
                .transactionStage(request.getTransactionStage())
                .moduleId(request.getModuleId())
                .description(request.getDescription())
                .documentNumber(request.getDocumentNumber())
                .referenceDocument(request.getReferenceDocument())
                .postingType(request.getPostingType())
                .editFromId(request.getEditFromId())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .sobId(request.getSobId())
                .transactionTypeId(request.getTransactionTypeId())
                .funcType(request.getFuncType())
                .documentTypeId(request.getDocumentTypeId())
                .assetId(request.getAssetId())
                .salePersonId(request.getSalePersonId())
                .approvedBy(request.getApprovedBy())
                .approvedDate(request.getApprovedDate())
                .fiscalYearId(request.getFiscalYearId())
                .cancelStatus(request.getCancelStatus())
                .positive(request.getPositive() != null ? request.getPositive() : true)
                .printFormatNumber(request.getPrintFormatNumber())
                .cancelFromId(request.getCancelFromId())
                .idFrom(request.getIdFrom())
                .application(request.getApplication())
                .refExportEtc(request.getRefExportEtc())
                .transactionAmount(request.getTransactionAmount())
                .processInstanceId(request.getProcessInstanceId())
                .state(request.getState())
                .type(request.getType())
                .adjustType(request.getAdjustType())
                .exchangeRateType(request.getExchangeRateType())
                .build();
    }

}


