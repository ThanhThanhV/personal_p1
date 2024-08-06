package com.xdp.erp.accounting.utils.bkav_helper.base;

import com.google.gson.Gson;
import com.xdp.lib.utils.EntityCloneUtils;
import com.xdp.lib.utils.MapperUtils;

import java.util.Map;

public class Convertor {
	public static String toJson(Object data, RefData refData) {
		if (refData == null)
			return "RefData is null";
		if (!(data instanceof Object))
			return "Data is not instance of object";
		Gson gson = new Gson();
		refData.data = gson.toJson(data);
		return null;
	}

	public static String fromJson(String jsonData, Class<?> type, RefData refData) {
		if (type == null)
			return "Type is null";
		if (refData == null)
			return "RefData is null";
		if (StringEx.isNullOrWhiteSpace(jsonData))
			return "Json data is empty";
		Gson gson = new Gson();
		try {
			// Replace all instances of "1900-01-01T00:00:00" with null
			jsonData = jsonData.replace("\"0001-01-01T00:00:00\"", "null");
			refData.data = gson.fromJson(jsonData, type);
		} catch (Exception ex) {
			return ex.toString();
		}
		return null;
	}


}
