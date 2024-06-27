package com.xdp.erp.accounting.utils.excel_helper;

import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.lib.utils.MessageContext;
import org.apache.commons.lang.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

public class ExcelHeaderConverter {

    public static List<ExcelHeader> convertToHeaders(Map<String, ExcelHeaderDTO> renderHeaderExcel) {
        List<ExcelHeader> listHeader = new LinkedList<>();
        for (Map.Entry<String, ExcelHeaderDTO> entry : renderHeaderExcel.entrySet()) {
            String key = entry.getKey();
            ExcelHeaderDTO dto = entry.getValue();
            String locate = MessageContext.getMessage(dto.getLocate());
            List<ExcelHeader> children = new ArrayList<>();

            if (dto.getChildren() != null) {
                for (ExcelHeaderChildDTO childDto : dto.getChildren()) {
                    String childKey = childDto.getKey();
                    String childLocate = MessageContext.getMessage(childDto.getLocate());
                    children.add(new ExcelHeader(childKey, childLocate, childDto.getStyleAlign()));
                }
            }

            ExcelHeader header = new ExcelHeader(key, locate, dto.getStyleAlign());
            header.setChildren(children);
            listHeader.add(header);
        }
        return listHeader;
    }

    public static void putAmountToRowData(Map<String, Object> rowData, String key, double amount) {
        rowData.put(key, amount > 0 ? CommonUtils.formatAmount(BigDecimal.valueOf(amount)) : StringUtils.EMPTY);
    }

}
