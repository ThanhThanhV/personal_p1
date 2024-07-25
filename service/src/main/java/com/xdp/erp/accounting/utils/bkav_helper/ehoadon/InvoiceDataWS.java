package com.xdp.erp.accounting.utils.bkav_helper.ehoadon;

import java.util.List;

public class InvoiceDataWS
{
    public InvoiceDataWS()
    {
        Invoice = null;
        ListInvoiceDetailsWS = null;
        ListInvoiceAttachFileWS = null;
        PartnerInvoiceID = 0L;
        PartnerInvoiceStringID = null;
    }

    public InvoiceWS Invoice;
    public List<InvoiceDetailsWS> ListInvoiceDetailsWS;
    public List<InvoiceAttachFileWS> ListInvoiceAttachFileWS;
    
    public Long PartnerInvoiceID;
    public String PartnerInvoiceStringID;

}
