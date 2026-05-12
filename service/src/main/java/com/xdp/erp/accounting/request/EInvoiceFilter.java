package com.xdp.erp.accounting.request;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class EInvoiceFilter extends XDPBaseDTO {
    public String srcApp;
    public List<Long> customerIds;
    public List<Long> refIds;
    public List<Integer> invoiceStatus;
    public Instant fromDate;
    public Instant toDate;
    public String search;
}
