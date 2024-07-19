package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.EInvoiceDTO;
import com.xdp.erp.accounting.dto.InvoiceDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.utils.Constants;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.apache.poi.hpsf.GUID;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.math.BigDecimal;
import java.util.Date;
import java.util.UUID;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class EInvoice extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    private Long refId;
    private String srcApp;
    private UUID invoiceGuid;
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
    private UUID relatedInvoiceGuid;




    public static EInvoice of(Long cid, String uid, EInvoiceDTO request){
        return EInvoice.builder()
                .id(request.getId())
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .createDate(new Date())
                .modifiedDate(new Date())
                .status(request.getStatus() != null ? request.getStatus() : Constants.STATUS_ACTIVE)
                .srcApp(request.getSrcApp())
                .refId(request.getRefId())
                .invoiceGuid(request.getInvoiceGuid())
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
                .build();
    }

    public EInvoiceDTO toDTO(){
        return toDTO(this);
    }

}

