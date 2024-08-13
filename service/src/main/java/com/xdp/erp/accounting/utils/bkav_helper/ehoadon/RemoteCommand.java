package com.xdp.erp.accounting.utils.bkav_helper.ehoadon;


import com.xdp.erp.accounting.utils.bkav_helper.base.Convertor;
import com.xdp.erp.accounting.utils.bkav_helper.base.RefData;
import com.xdp.erp.accounting.utils.bkav_helper.base.StringEx;
import com.xdp.erp.accounting.utils.bkav_helper.security.AES;
import com.xdp.erp.accounting.utils.bkav_helper.security.Zip;
import com.xdp.erp.accounting.utils.bkav_helper.tempuri.WSPublicEHoaDonSoapProxy;
import com.xdp.lib.utils.MapperUtils;

import java.nio.charset.StandardCharsets;
import java.util.List;

public class RemoteCommand {
	String partnerGUID, partnerToken;
	public RemoteCommand(String partnerGUID, String partnerToken) {
		this.partnerGUID = partnerGUID;
		this.partnerToken = partnerToken;
	}

	public String TransferData(int cmdType, Object data, RefData refResult, Integer isList) {
		if (refResult == null)
			return "RefResult is null";
		RefData refData = refResult;
		String msg = prepareData(cmdType, data, refData);
		if (msg != null)
			return msg;

		WSPublicEHoaDonSoapProxy wsEHD = null;
		String resData;
		try {
			wsEHD = new WSPublicEHoaDonSoapProxy();
			resData = wsEHD.execCommand(partnerGUID, (String) refData.data);
		} catch (Exception ex) {
			return ex.toString();
		} finally {
		}
		if(cmdType == CommandTypes.GetInvoiceDataWS || cmdType == CommandTypes.GetInvoiceDataWSByDateRange) {
			return processResponseData(resData, refResult, new InvoiceDataWS(), isList);
		}
		if(cmdType == CommandTypes.SendEmail
				|| cmdType == CommandTypes.SendEmailAndReceiver
				|| cmdType == CommandTypes.GetStatusOfInvoice) {
			return processResponseData(resData, refResult, new Result(), isList);
		}

		return processResponseData(resData, refResult, new InvoiceResult(), isList);
	}

	String prepareData(int cmdType, Object data, RefData refData) {
		if (refData == null)
			return "RefResult is null";
		if (data == null)
			return "Data is null";

		CommandData cmdData = new CommandData();
		cmdData.CmdType = cmdType;
		cmdData.CommandObject = data;

		String msg = Convertor.toJson(cmdData, refData);
		if (msg != null)
			return msg;
		// for debugging
		// write refData.data to file

		msg = StringEx.getBytes(refData.data, StandardCharsets.UTF_8, refData);
		if (msg != null)
			return msg;

		msg = Zip.gzipCompress((byte[]) refData.data, refData);
		if (msg != null)
			return msg;

		msg = AES.encryptToBase64(partnerToken, refData.data, refData);
		if (msg != null)
			return msg;

		return msg;
	}

	String processResponseData(String resData, RefData refResult, Object classType, Integer isList) {
		if (StringEx.isNullOrWhiteSpace(resData))
			return "Response data is empty";

		RefData refData = refResult;
		String msg = AES.decryptFromBase64(partnerToken, resData, refData);
		if (msg != null)
			return msg;

		msg = Zip.gzipDecompress(refData.data, refData);
		if (msg != null)
			return msg;

		String jsonData = new String((byte[]) refData.data, StandardCharsets.UTF_8);
		Result result = new Result();
		msg = Convertor.fromJson(jsonData, result.getClass(), refData);
		if (msg != null)
			return msg;
		result = (Result) refData.data;
		if (result.Status != Result.SUCCESSFUL)
			return result.Object.toString();

		//List<InvoiceResult> lsInvResult = new ArrayList<InvoiceResult>();

        if (classType.getClass() == InvoiceResult.class) {
			if(isList == BkavConstant.RESULT_LIST) {
				InvoiceResult[] lsInvResult = new InvoiceResult[0];
				msg = Convertor.fromJson(result.Object.toString(), lsInvResult.getClass(), refData);
				if (msg != null)
					return msg;
				refResult.data = refData.data;
			} else {
				InvoiceResult invResult = new InvoiceResult();
				msg = Convertor.fromJson(result.Object.toString(), invResult.getClass(), refData);
				if (msg != null)
					return msg;
				refResult.data = refData.data;
			}
        } else if (classType.getClass().equals(InvoiceDataWS.class)) {
			if(isList == BkavConstant.RESULT_LIST) {
//				InvoiceDataWS[] lsInvDataWS = new InvoiceDataWS[0];
//				msg = Convertor.fromJson(result.Object.toString(), lsInvDataWS.getClass(), refData);
//				if (msg != null)
//					return msg;

				refResult.data = result.Object;
			} else {
				InvoiceDataWS invDataWS = new InvoiceDataWS();
				msg = Convertor.fromJson(result.Object.toString(), invDataWS.getClass(), refData);
				if (msg != null)
					return msg;
				refResult.data = refData.data;
			}
		} else if (classType.getClass().equals(Result.class)) {
			if(isList == BkavConstant.RESULT_LIST) {
//				InvoiceDataWS[] lsInvDataWS = new InvoiceDataWS[0];
//				msg = Convertor.fromJson(result.Object.toString(), lsInvDataWS.getClass(), refData);
//				if (msg != null)
//					return msg;

				refResult.data = result.Object;
			} else {

				refResult.data = refData.data;
			}
		}

		return msg;

	}
}
