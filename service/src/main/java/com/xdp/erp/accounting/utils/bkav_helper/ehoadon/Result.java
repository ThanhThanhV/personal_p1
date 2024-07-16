package com.xdp.erp.accounting.utils.bkav_helper.ehoadon;

public class Result {
	public static final int SUCCESSFUL = 0;
	public static final int FAILED = 1;
	
	// 0 - successful, 1 - failed
	public int Status;
	
	// data
	public Object Object;
	public String Code;
	public Boolean isOk;
	public Boolean isError;
}
