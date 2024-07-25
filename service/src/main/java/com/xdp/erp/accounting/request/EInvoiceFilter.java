package com.xdp.erp.accounting.request;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

import static com.xdp.erp.accounting.utils.ExcelCommon.*;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class EInvoiceFilter extends XDPBaseDTO {
    public String srcApp;
    public List<Long> customerIds;
    public List<Long> refIds;
    public List<Integer> invoiceStatus;
    public Date fromDate;
    public Date toDate;
    public String search;
}
