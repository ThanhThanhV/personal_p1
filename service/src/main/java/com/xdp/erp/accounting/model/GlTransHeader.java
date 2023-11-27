package com.xdp.erp.accounting.model;


import com.xdp.erp.accounting.dto.ExtendGlTransHeaderDTO;
import com.xdp.erp.accounting.dto.oldMd.GlTransHeaderDTO;
import com.xdp.erp.accounting.request.oldMd.CreateGlTransHeader;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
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
import java.math.BigDecimal;
import java.util.Date;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class GlTransHeader extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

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

    @Column(length = 10)
    private String documentNumber;

    @Column
    private String referenceDocument;

    @Column
    private Date docDate;

    @Column
    private Date postingDate;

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

    @Column
    private Date approvedDate;

    @Column
    private Long moduleId;

    @Column
    private Long fiscalYearId;

    @Column
    private Integer paymentMethod;

    @Column
    private String printFormatNumber;

    @Column
    private Long printFormatId;

    @Column
    private Long taxId;

    @Column
    private Boolean taxCal;

    @Column
    private String invoiceFormat;

    @Column
    private String invoiceSign;

    @Column
    private String invoiceNumber;

    @Column
    private Long partnerId;

    @Column
    private Long taxCategory;

    @Column
    private String namePartner;

    @Column
    private String address;

    public static GlTransHeaderDTO toDTO(GlTransHeader request){
        return GlTransHeaderDTO.builder()
                .id(request.getId())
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
                .invoiceFormat(request.getInvoiceFormat())
                .invoiceSign(request.getInvoiceSign())
                .invoiceNumber(request.getInvoiceNumber())
                .partnerId(request.getPartnerId())
                .taxCategory(request.getTaxCategory())
                .namePartner(request.getNamePartner())
                .address(request.getAddress())
                .build();
    }

    public static GlTransHeader of(Long cid, String uid, GlTransHeaderDTO request){
        return GlTransHeader.builder()
                .id(request.getId())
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
                .invoiceFormat(request.getInvoiceFormat())
                .invoiceSign(request.getInvoiceSign())
                .invoiceNumber(request.getInvoiceNumber())
                .partnerId(request.getPartnerId())
                .taxCategory(request.getTaxCategory())
                .namePartner(request.getNamePartner())
                .address(request.getAddress())
                .build();
    }

    public GlTransHeaderDTO toDTO(){
        return toDTO(this);
    }


    public static ExtendGlTransHeaderDTO toExtendGlTransHeaderDTO(GlTransHeader request){
        return ExtendGlTransHeaderDTO.builder()
                .id(request.getId())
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
                .invoiceFormat(request.getInvoiceFormat())
                .invoiceSign(request.getInvoiceSign())
                .invoiceNumber(request.getInvoiceNumber())
                .partnerId(request.getPartnerId())
                .taxCategory(request.getTaxCategory())
                .namePartner(request.getNamePartner())
                .address(request.getAddress())
                .build();
    }

    public ExtendGlTransHeaderDTO toExtendGlTransHeaderDTO(){
        return toExtendGlTransHeaderDTO(this);
    }
}


