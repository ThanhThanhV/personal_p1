package com.xdp.erp.accounting.utils.excel_helper;

import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.lib.utils.MapUtils;
import com.xdp.lib.utils.MessageContext;
import org.apache.commons.lang.StringUtils;
import org.apache.commons.lang3.ObjectUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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
        rowData.put(key, ObjectUtils.isNotEmpty(amount) && amount != 0
                ? CommonUtils.formatAmount(BigDecimal.valueOf(amount))
                : StringUtils.EMPTY
        );
    }

    public static void putAmountToRowData(Map<String, Object> rowData, String key, BigDecimal amount) {
        rowData.put(key, ObjectUtils.isNotEmpty(amount) && amount.doubleValue() != 0
                ? CommonUtils.formatAmount(amount)
                : StringUtils.EMPTY
        );
    }

    public static void setupExcelSheet(ExcelSheet excelSheet,
                                       List<ExcelHeader> excelHeaders,
                                       List<Map<String, Object>> listResult,
                                       Map<String, Object> styleAlign,
                                       String mergeColumnKey) {
        excelSheet.setHeaders(excelHeaders);
        excelSheet.setBody(
                listResult.stream().map(item -> {
                    ExcelRow row = new ExcelRow();
                    row.setStyle(Map.of(mergeColumnKey, Map.of(
                            "mergeColumn", MapUtils.getInteger(item, "mergeColumn", 1),
                            "align", styleAlign
                            // "fontStyle", List.of("B") // B, U, I
                    )));
                    row.setData(item);
                    return row;
                }).collect(Collectors.toList())
        );
    }

}
