package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import jakarta.persistence.Column;
import java.math.BigDecimal;
import java.util.Date;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class InvoiceDTO extends XDPBaseDTO {
    private Long id;
    private Long transHeaderId;
    private String invoiceNumber;
    private String invoiceSign;
    private String invoiceFormat;
    private Long partnerIssueId;
    private Integer taxCategory;
    private String type;
    private Integer taxType;
    private Date postingDate;
    private Long srcApp;
    private String url;
    private Date invoiceDate;
    private String invoiceAdjustmentUrl;

}

