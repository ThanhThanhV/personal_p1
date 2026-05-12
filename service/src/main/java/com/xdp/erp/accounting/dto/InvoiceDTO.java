package com.xdp.erp.accounting.dto;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Instant;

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
    private Instant postingDate;
    private Long srcApp;
    private String url;
    private Instant invoiceDate;
    private String invoiceAdjustmentUrl;

}

