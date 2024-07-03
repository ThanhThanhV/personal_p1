package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.EInvoiceDTO;
import com.xdp.erp.accounting.dto.InvoiceDTO;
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
import java.util.Date;
import java.util.Map;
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
    @Column
    private Integer invoiceTypeId;
    @Column
    private Date invoiceDate;
    @Column
    private String buyerName;
    @Column
    private String buyerTaxCode;
    @Column
    private String buyerUnitName;
    @Column
    private String buyerAddress;
    @Column
    private String buyerBankAccount;
    @Column
    private Integer payMethodId;
    @Column
    private Integer receiveTypeId;
    @Column
    private String receiverEmail;
    @Column
    private String receiverMobile;
    @Column
    private String receiverAddress;
    @Column
    private String receiverName;
    @Column
    private String note;
    @Column
    private String userDefined;
    @Column
    private String billCode;
    @Column
    private String currencyId;
    @Column
    private Double exchangeRate;
    @Column
    private UUID invoiceGUID;
    @Column
    private Integer invoiceStatusId;
    @Column
    private String invoiceForm;
    @Column
    private String invoiceSerial;
    @Column
    private String invoiceNo;
    @Column
    private String invoiceCode;
    @Column
    private Date signedDate;
    @Column
    private Integer typeCreateInvoice;
    @Column
    private String originalInvoiceIdentify;



    public static EInvoice of(EInvoiceDTO request){
        return EInvoice.builder()
                .id(request.getId())
                .invoiceTypeId(request.getInvoiceTypeId())
                .invoiceDate(request.getInvoiceDate())
                .buyerName(request.getBuyerName())
                .buyerTaxCode(request.getBuyerTaxCode())
                .buyerUnitName(request.getBuyerUnitName())
                .buyerAddress(request.getBuyerAddress())
                .buyerBankAccount(request.getBuyerBankAccount())
                .payMethodId(request.getPayMethodId())
                .receiveTypeId(request.getReceiveTypeId())
                .receiverEmail(request.getReceiverEmail())
                .receiverMobile(request.getReceiverMobile())
                .receiverAddress(request.getReceiverAddress())
                .receiverName(request.getReceiverName())
                .note(request.getNote())
                .userDefined(request.getUserDefined())
                .billCode(request.getBillCode())
                .currencyId(request.getCurrencyId())
                .exchangeRate(request.getExchangeRate())
                .invoiceGUID(request.getInvoiceGUID())
                .invoiceStatusId(request.getInvoiceStatusId())
                .invoiceForm(request.getInvoiceForm())
                .invoiceSerial(request.getInvoiceSerial())
                .invoiceNo(request.getInvoiceNo())
                .invoiceCode(request.getInvoiceCode())
                .signedDate(request.getSignedDate())
                .typeCreateInvoice(request.getTypeCreateInvoice())
                .originalInvoiceIdentify(request.getOriginalInvoiceIdentify())
                .build();

    }

    public static EInvoiceDTO toDTO(EInvoice request){
        return EInvoiceDTO.builder()
                .id(request.getId())
                .invoiceTypeId(request.getInvoiceTypeId())
                .invoiceDate(request.getInvoiceDate())
                .buyerName(request.getBuyerName())
                .buyerTaxCode(request.getBuyerTaxCode())
                .buyerUnitName(request.getBuyerUnitName())
                .buyerAddress(request.getBuyerAddress())
                .buyerBankAccount(request.getBuyerBankAccount())
                .payMethodId(request.getPayMethodId())
                .receiveTypeId(request.getReceiveTypeId())
                .receiverEmail(request.getReceiverEmail())
                .receiverMobile(request.getReceiverMobile())
                .receiverAddress(request.getReceiverAddress())
                .receiverName(request.getReceiverName())
                .note(request.getNote())
                .userDefined(request.getUserDefined())
                .billCode(request.getBillCode())
                .currencyId(request.getCurrencyId())
                .exchangeRate(request.getExchangeRate())
                .invoiceGUID(request.getInvoiceGUID())
                .invoiceStatusId(request.getInvoiceStatusId())
                .invoiceForm(request.getInvoiceForm())
                .invoiceSerial(request.getInvoiceSerial())
                .invoiceNo(request.getInvoiceNo())
                .invoiceCode(request.getInvoiceCode())
                .signedDate(request.getSignedDate())
                .typeCreateInvoice(request.getTypeCreateInvoice())
                .originalInvoiceIdentify(request.getOriginalInvoiceIdentify())
                .build();
    }

    public EInvoiceDTO toDTO(){
        return toDTO(this);
    }

}

