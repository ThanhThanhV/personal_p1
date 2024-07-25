package com.xdp.erp.accounting.utils.bkav_helper.ehoadon;

import java.util.UUID;

public class InvoiceResult {
	public long PartnerInvoiceID;
	public String PartnerInvoiceStringID;

	public UUID InvoiceGUID;

	public String InvoiceForm;
	public String InvoiceSerial;
	public Integer InvoiceNo;

	/// <summary>
	/// 0 - successful, 1 - failed
	/// </summary>
	public int Status;
	public String MessLog;
	/// <summary>
	/// Code to look up this invoice
	/// </summary>
	public String MTC;
}