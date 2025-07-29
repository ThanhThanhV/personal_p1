package com.xdp.erp.accounting.dto;

import com.xdp.erp.accounting.utils.bkav_helper.ehoadon.InvoiceDataWS;
import com.xdp.erp.accounting.utils.bkav_helper.ehoadon.InvoiceResult;
import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.apache.poi.hpsf.GUID;

import jakarta.persistence.Column;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.UUID;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class EInvoiceDTO extends XDPBaseDTO {
    private Long id;
    private String srcApp;
    private Long refId;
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

    private InvoiceDataWS invoice;
    private InvoiceResult result;


}

