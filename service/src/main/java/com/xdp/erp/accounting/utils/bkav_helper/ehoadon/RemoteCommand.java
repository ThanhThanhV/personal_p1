package com.xdp.erp.accounting.utils.bkav_helper.ehoadon;


import com.xdp.erp.accounting.utils.bkav_helper.base.Convertor;
import com.xdp.erp.accounting.utils.bkav_helper.base.RefData;
import com.xdp.erp.accounting.utils.bkav_helper.base.StringEx;
import com.xdp.erp.accounting.utils.bkav_helper.security.AES;
import com.xdp.erp.accounting.utils.bkav_helper.security.Zip;
import com.xdp.erp.accounting.utils.bkav_helper.tempuri.WSPublicEHoaDonSoapProxy;

import java.nio.charset.StandardCharsets;

public class RemoteCommand {
	String partnerGUID, partnerToken;
	public RemoteCommand(String partnerGUID, String partnerToken) {
		this.partnerGUID = partnerGUID;
		this.partnerToken = partnerToken;
	}

	public String TransferData(int cmdType, Object data, RefData refResult) {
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

		return processResponseData(resData, refResult);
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

	String processResponseData(String resData, RefData refResult) {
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
		msg = Convertor.fromJson(jsonData, result, refData);
		if (msg != null)
			return msg;
		result = (Result) refData.data;
		if (result.Status != Result.SUCCESSFUL)
			return result.Object.toString();

		//List<InvoiceResult> lsInvResult = new ArrayList<InvoiceResult>();
		InvoiceResult[] lsInvResult = new InvoiceResult[0];
		msg = Convertor.fromJson(result.Object.toString(), lsInvResult, refData);
		if (msg != null)
			return msg;

		refResult.data = refData.data;
		return msg;

	}
}
