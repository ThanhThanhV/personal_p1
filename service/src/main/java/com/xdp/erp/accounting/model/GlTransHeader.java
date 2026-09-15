package com.xdp.erp.accounting.model;


import com.xdp.erp.accounting.dto.ExtendGlTransHeaderDTO;
import com.xdp.erp.accounting.share.dto.CreateGlTransHeader;
import com.xdp.erp.accounting.share.dto.GlTransHeaderDTO;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;

import com.xdp.erp.accounting.utils.Constants;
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
public class GlTransHeader extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    @Column(name = "cashflow_type_id")
    private Long cashflowTypeId;

    @Column
    private Long transactionTypeId;

    @Column
    private Long documentTypeId;

    @Column
    private Long currencyId;

    @Column
    private Long exchangeRateId;

    @Column
    private BigDecimal exchangeRate;

    @Column
    private String description;

    private String documentNumber;

    @Column
    private String referenceDocument; // gencode

    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant docDate;

    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant postingDate;

    @Column
    private Long sobId;

    @Column
    private Long periodId;

    @Column
    private Integer transactionStage;

    @Column
    private Long editFromId;

    @Column
    private Long salePersonId;

    @Column
    private Integer postingType;

    @Column
    private Integer funcType;

    @Column
    private Long funcId;

    @Column
    private String approvedBy;

    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant approvedDate;

    @Column
    private Long moduleId;

    @Column
    private Long fiscalYearId;

    @Column
    private Long paymentMethod;

    @Column
    private String printFormatNumber;

    @Column
    private Long printFormatId;

    @Column
    private Long taxId;

    @Column
    private Boolean taxCal;

    @Column
    private String namePartner;

    @Column
    private String address;

    @Column
    private Integer cancelStatus;

    @Column
    private Long cancelFromId;
    
    private String state;
    private String type;
    private Integer valid;
    private String objectCode;
    private Long objectId;
    private String exchangeRateType;

    public static CreateGlTransHeader toCreate(GlTransHeader request){
        return CreateGlTransHeader.builder()
                .id(request.getId())
                .cashflowTypeId(request.getCashflowTypeId())
                .status(request.getStatus())
                .description(request.getDescription())
                .transactionTypeId(request.getTransactionTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .currencyId(request.getCurrencyId())
                .documentTypeId(request.getDocumentTypeId())
                .referenceDocument(request.getReferenceDocument())
                .documentNumber(request.getDocumentNumber())
                .postingDate(request.getPostingDate())
                .docDate(request.getDocDate())
                .transactionStage(request.getTransactionStage())
                .sobId(request.getSobId())
                .exchangeRate(request.getExchangeRate())
                .postingType(request.getPostingType())
                .funcType(request.getFuncType())
                .funcId(request.getFuncId())
                .periodId(request.getPeriodId())
                .salePersonId(request.getSalePersonId())
                .approvedDate(request.getApprovedDate())
                .approvedBy(request.getApprovedBy())
                .moduleId(request.getModuleId())
                .fiscalYearId(request.getFiscalYearId())
                .paymentMethod(request.getPaymentMethod())
                .printFormatId(request.getPrintFormatId())
                .printFormatNumber(request.getPrintFormatNumber())
                .editFromId(request.getEditFromId())
                .taxId(request.getTaxId())
                .taxCal(request.getTaxCal())
                .namePartner(request.getNamePartner())
                .address(request.getAddress())
                
                .state(request.getState())
                .type(request.getType())
                .cancelStatus(request.getCancelStatus())
                .cancelFromId(request.getCancelFromId())
                .valid(request.getValid())
                .companyId(request.getCompanyId())
                .exchangeRateType(request.getExchangeRateType())
                .build();
    }

    public static GlTransHeaderDTO toDTO(GlTransHeader request){
        return GlTransHeaderDTO.builder()
                .id(request.getId())
                .cashflowTypeId(request.getCashflowTypeId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())
                .description(request.getDescription())
                .transactionTypeId(request.getTransactionTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .currencyId(request.getCurrencyId())
                .documentTypeId(request.getDocumentTypeId())
                .referenceDocument(request.getReferenceDocument())
                .documentNumber(request.getDocumentNumber())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .periodId(request.getPeriodId())
                .transactionStage(request.getTransactionStage())
                .salePersonId(request.getSalePersonId())
                .editFromId(request.getEditFromId())
                .sobId(request.getSobId())
                .exchangeRate(request.getExchangeRate())
                .postingType(request.getPostingType())
                .funcId(request.getFuncId())
                .funcType(request.getFuncType())
                .moduleId(request.getModuleId())
                .fiscalYearId(request.getFiscalYearId())
                .paymentMethod(request.getPaymentMethod())
                .printFormatId(request.getPrintFormatId())
                .taxId(request.getTaxId())
                .taxCal(request.getTaxCal())
                .state(request.getState())
                
                .type(request.getType())
                .namePartner(request.getNamePartner())
                .address(request.getAddress())
                .cancelStatus(request.getCancelStatus())
                .cancelFromId(request.getCancelFromId())
                .valid(request.getValid())
                .exchangeRateType(request.getExchangeRateType())
                .build();
    }

    public static GlTransHeader of(Long cid, String uid, GlTransHeaderDTO request){
        return GlTransHeader.builder()
                .id(request.getId())
                .cashflowTypeId(request.getCashflowTypeId())
                .status(request.getStatus())
                .description(request.getDescription())
                .transactionTypeId(request.getTransactionTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .currencyId(request.getCurrencyId())
                .documentTypeId(request.getDocumentTypeId())
                .referenceDocument(request.getReferenceDocument())
                .documentNumber(request.getDocumentNumber())
                .postingDate(request.getPostingDate())
                .docDate(request.getDocDate())
                .transactionStage(request.getTransactionStage())
                .sobId(request.getSobId())
                .exchangeRate(request.getExchangeRate())
                .postingType(request.getPostingType())
                .funcType(request.getFuncType())
                .funcId(request.getFuncId())
                .periodId(request.getPeriodId() != null ? request.getPeriodId() : null)
                .salePersonId(request.getSalePersonId() != null ? request.getSalePersonId() : null)
                .approvedDate(request.getApprovedDate() != null ? request.getApprovedDate() : null)
                .approvedBy(request.getApprovedBy() != null ? request.getApprovedBy() : null)
                .moduleId(request.getModuleId())
                .fiscalYearId(request.getFiscalYearId())
                .paymentMethod(request.getPaymentMethod())
                .printFormatId(request.getPrintFormatId())
                .printFormatNumber(request.getPrintFormatNumber())
                .editFromId(request.getEditFromId())
                .taxId(request.getTaxId())
                .taxCal(request.getTaxCal())
                .namePartner(request.getNamePartner())
                .address(request.getAddress())
                
                .state(request.getState())
                .type(request.getType())
                .valid(request.getValid())
                .cancelStatus(request.getCancelStatus() == null ? Constants.CANCEL_STATUS_NORMAL : request.getCancelStatus())
                .cancelFromId(request.getCancelFromId())
                .exchangeRateType(request.getExchangeRateType())
                .objectId(request.getObjectId())
                .objectCode(request.getObjectCode())
                .build();
    }

    public GlTransHeaderDTO toDTO(){
        return toDTO(this);
    }


    public static ExtendGlTransHeaderDTO toExtendGlTransHeaderDTO(GlTransHeader request){
        return ExtendGlTransHeaderDTO.builder()
                .id(request.getId())
                .cashflowTypeId(request.getCashflowTypeId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())
                .description(request.getDescription())
                .transactionTypeId(request.getTransactionTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .currencyId(request.getCurrencyId())
                .documentTypeId(request.getDocumentTypeId())
                .referenceDocument(request.getReferenceDocument())
                .documentNumber(request.getDocumentNumber())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .periodId(request.getPeriodId())
                .transactionStage(request.getTransactionStage())
                .salePersonId(request.getSalePersonId())
                .editFromId(request.getEditFromId())
                .sobId(request.getSobId())
                .exchangeRate(request.getExchangeRate())
                .postingType(request.getPostingType())
                .funcId(request.getFuncId())
                .funcType(request.getFuncType())
                .moduleId(request.getModuleId())
                .fiscalYearId(request.getFiscalYearId())
                .paymentMethod(request.getPaymentMethod())
                .printFormatId(request.getPrintFormatId())
                .printFormatNumber(request.getPrintFormatNumber())
                .taxId(request.getTaxId())
                .taxCal(request.getTaxCal())
                .namePartner(request.getNamePartner())
                .address(request.getAddress())
                .cancelStatus(request.getCancelStatus())
                .cancelFromId(request.getCancelFromId())
                
                .state(request.getState())
                .type(request.getType())
                .valid(request.getValid())
                .exchangeRateType(request.getExchangeRateType())
                .build();
    }

    public ExtendGlTransHeaderDTO toExtendGlTransHeaderDTO(){
        return toExtendGlTransHeaderDTO(this);
    }
}


