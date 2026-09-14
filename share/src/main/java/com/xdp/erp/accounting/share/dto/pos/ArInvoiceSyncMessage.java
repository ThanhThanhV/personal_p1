package com.xdp.erp.accounting.share.dto.pos;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Builder
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ArInvoiceSyncMessage {
    private Long invoiceId;
    private Long cashflowTypeId;
    private String docNo;
    private Instant docDate;
    private Instant postingDate;
    private Long customerId;
    private String currency;
    private String transCode;
    private String partnerInvoiceId;
    private Double exchangeRate;
    private String description;
    private Instant dueDate;
    private String invoiceNo;
    private String invoiceSign;
    private String invoiceFormat;
    private Instant invoiceDate;
    private Integer cancelStatus;
    private String uid;
    private List<ArInvoiceSyncDetail> details;
}

