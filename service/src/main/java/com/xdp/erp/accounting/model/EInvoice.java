package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.EInvoiceDTO;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;

import com.xdp.erp.accounting.utils.Constants;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.xdp.lib.annotation.IdSnowflake;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.Instant;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class EInvoice extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    private Long refId;
    private String srcApp;
    private String invoiceGuid;
    private Long partnerInvoiceID;
    private Integer invoiceStatus;
    private Integer taxStatus;
    private String invoiceSerial;
    private String invoiceForm;
    private Integer invoiceNo;
    private String invoiceDate;
    private String documentNo;
    private String printNo;
    private Long customerId;
    private BigDecimal beforeTaxAmount;
    private BigDecimal taxAmount;
    private String relatedInvoiceGuid;
    private String invoiceIdentify;
    private String originalInvoiceIdentify;
    private String invoiceReceiveEmail;




    public static EInvoice of(Long cid, String uid, EInvoiceDTO request){
        return EInvoice.builder()
                .id(request.getId())
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .createDate(Instant.now())
                .modifiedDate(Instant.now())
                .status(request.getStatus() != null ? request.getStatus() : Constants.STATUS_ACTIVE)
                .srcApp(request.getSrcApp())
                .refId(request.getRefId())
                .invoiceGuid(request.getInvoiceGuid())
                .partnerInvoiceID(request.getPartnerInvoiceID())
                .invoiceStatus(request.getInvoiceStatus())
                .taxStatus(request.getTaxStatus())
                .invoiceSerial(request.getInvoiceSerial())
                .invoiceForm(request.getInvoiceForm())
                .invoiceNo(request.getInvoiceNo())
                .invoiceDate(request.getInvoiceDate())
                .documentNo(request.getDocumentNo())
                .printNo(request.getPrintNo())
                .customerId(request.getCustomerId())
                .beforeTaxAmount(request.getBeforeTaxAmount())
                .taxAmount(request.getTaxAmount())
                .relatedInvoiceGuid(request.getRelatedInvoiceGuid())
                .originalInvoiceIdentify(request.getOriginalInvoiceIdentify())
                .invoiceIdentify(request.getInvoiceIdentify())
                .invoiceReceiveEmail(request.getInvoiceReceiveEmail())
                .build();

    }

    public static EInvoiceDTO toDTO(EInvoice request){
        return EInvoiceDTO.builder()
                .id(request.getId())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())
                .status(request.getStatus())
                .srcApp(request.getSrcApp())
                .refId(request.getRefId())
                .invoiceGuid(request.getInvoiceGuid())
                .partnerInvoiceID(request.getPartnerInvoiceID())
                .invoiceStatus(request.getInvoiceStatus())
                .taxStatus(request.getTaxStatus())
                .invoiceSerial(request.getInvoiceSerial())
                .invoiceForm(request.getInvoiceForm())
                .invoiceNo(request.getInvoiceNo())
                .invoiceDate(request.getInvoiceDate())
                .documentNo(request.getDocumentNo())
                .printNo(request.getPrintNo())
                .customerId(request.getCustomerId())
                .beforeTaxAmount(request.getBeforeTaxAmount())
                .taxAmount(request.getTaxAmount())
                .relatedInvoiceGuid(request.getRelatedInvoiceGuid())
                .originalInvoiceIdentify(request.getOriginalInvoiceIdentify())
                .invoiceIdentify(request.getInvoiceIdentify())
                .invoiceReceiveEmail(request.getInvoiceReceiveEmail())
                .build();
    }

    public EInvoiceDTO toDTO(){
        return toDTO(this);
    }

}

