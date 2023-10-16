package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import javax.persistence.Column;
import java.math.BigDecimal;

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
    private Long invoicingPartyId;
    private Long partnerIssueId;
    private Integer taxCategory;
    private String type;

}

