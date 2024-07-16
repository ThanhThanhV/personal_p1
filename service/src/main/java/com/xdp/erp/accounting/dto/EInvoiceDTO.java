package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import javax.persistence.Column;
import java.util.Date;
import java.util.UUID;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class EInvoiceDTO extends XDPBaseDTO {
    private Long id;
    private Integer invoiceTypeId;
    private Date invoiceDate;
    private String buyerName;
    private String buyerTaxCode;
    private String buyerUnitName;
    private String buyerAddress;
    private String buyerBankAccount;
    private Integer payMethodId;
    private Integer receiveTypeId;
    private String receiverEmail;
    private String receiverMobile;
    private String receiverAddress;
    private String receiverName;
    private String note;
    private String userDefined;
    private String billCode;
    private String currencyId;
    private Double exchangeRate;
    private UUID invoiceGUID;
    private Integer invoiceStatusId;
    private String invoiceForm;
    private String invoiceSerial;
    private String invoiceNo;
    private String invoiceCode;
    private Date signedDate;
    private Integer typeCreateInvoice;
    private String originalInvoiceIdentify;

}

