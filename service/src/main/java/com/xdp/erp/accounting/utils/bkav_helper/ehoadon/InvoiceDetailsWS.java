package com.xdp.erp.accounting.utils.bkav_helper.ehoadon;

public class InvoiceDetailsWS {
	public InvoiceDetailsWS() {
		ItemCode = "";
		UnitName = "";
		Qty = 0;
		Price = 0;
		Amount = 0;
		TaxRateID = 0;
		TaxAmount = 0;
		IsDiscount = false;
		IsIncrease = null;
		ItemTypeID = 0;
	}

	public String ItemName;
	public String ItemCode;
	public String UnitName;
	public double Qty;
	public double Price;
	public double Amount;
	public int TaxRateID;
	public double TaxRate;
	public double TaxAmount;
	public boolean IsDiscount;
	public double DiscountRate;
	public double DiscountAmount;
	public Boolean IsIncrease;
	public String UserDefineDetails;
	public byte ItemTypeID;
}