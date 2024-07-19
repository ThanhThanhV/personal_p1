package com.xdp.erp.accounting.utils.bkav_helper.ehoadon;

import java.util.List;

public class InvoiceDataWS
{
    public InvoiceDataWS()
    {
        Invoice = null;
        ListInvoiceDetailsWS = null;
        ListInvoiceAttachFileWS = null;
        PartnerInvoiceID = 0;
        PartnerInvoiceStringID = null;
    }

    public InvoiceWS Invoice;
    public List<InvoiceDetailsWS> ListInvoiceDetailsWS;
    public List<InvoiceAttachFileWS> ListInvoiceAttachFileWS;
    
    public long PartnerInvoiceID;
    public String PartnerInvoiceStringID;

}
