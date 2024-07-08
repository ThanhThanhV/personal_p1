package com.xdp.erp.accounting.utils.excel_helper;

import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.lib.utils.MapUtils;
import com.xdp.lib.utils.MessageContext;
import org.apache.commons.lang.StringUtils;
import org.apache.commons.lang3.ObjectUtils;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

public class ExcelHeaderConverter {

    public static List<ExcelHeader> convertToHeaders(Map<String, ExcelHeaderDTO> renderHeaderExcel) {
        List<ExcelHeader> listHeader = new LinkedList<>();

        for (Map.Entry<String, ExcelHeaderDTO> entry : renderHeaderExcel.entrySet()) {
            String key = entry.getKey();
            ExcelHeaderDTO dto = entry.getValue();
            String locate = MessageContext.getMessage(dto.getLocate());

            // Process style alignment for parent header
            Map<String, Object> styleAlign = new LinkedHashMap<>();
            processStyleAlign(dto.getStyleAlign(), styleAlign, key);

            // Process children headers
            List<ExcelHeader> children = new ArrayList<>();
            if (dto.getChildren() != null) {
                for (ExcelHeaderChildDTO childDTO : dto.getChildren()) {
                    String childKey = childDTO.getKey();
                    String childLocate = MessageContext.getMessage(childDTO.getLocate());

                    // Process style alignment for child header
                    Map<String, Object> childStyleAlign = new LinkedHashMap<>();
                    processStyleAlign(childDTO.getStyleAlign(), childStyleAlign, childKey);

                    children.add(new ExcelHeader(childKey, childLocate, childStyleAlign, childDTO.getTypeValue()));
                }
            }

            ExcelHeader header = new ExcelHeader(key, locate, styleAlign, dto.getTypeValue());
            header.setChildren(children);
            listHeader.add(header);
        }

        return listHeader;
    }

    private static void processStyleAlign(Map<String, Object> styleAlign, Map<String, Object> newStyleAlign, String key) {
        newStyleAlign.put("align", styleAlign.getOrDefault("align", StringUtils.EMPTY));

        Double defaultWidth = (Double) styleAlign.getOrDefault("width", Constants.DEFAULT_COLUMN_WIDTH);
        Object widthRow = styleAlign.getOrDefault("widthRow", Collections.emptyMap());
        if (widthRow instanceof Map) {
            Map<String, Double> widthRowMap = (Map<String, Double>) widthRow;
            Double lengthWidth = widthRowMap.get(key);
            if (lengthWidth != null) {
                newStyleAlign.put("width", lengthWidth);
            } else {
                newStyleAlign.put("width", defaultWidth);
            }
        } else {
            newStyleAlign.put("width", defaultWidth);
        }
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
                                       List<ExcelRow> excelRows) {
        excelSheet.setHeaders(excelHeaders);
        excelSheet.setBody(excelRows);
    }

    public static void setupExcelSheet(ExcelSheet excelSheet,
                                       List<ExcelHeader> excelHeaders,
                                       List<Map<String, Object>> listResult,
                                       Map<String, Object> styleAlign,
                                       String mergeColumnKey) {
        excelSheet.setHeaders(excelHeaders);
        excelSheet.setBody(
                listResult.stream().map(item -> {
                    List<String> fontStyles = ObjectUtils.isEmpty(item.get("fontStyle"))
                            ? List.of()
                            : Arrays.stream(MapUtils.getString(item, "fontStyle").split("\\s*,\\s*"))
                            .map(String::trim)
                            .collect(Collectors.toList());  // B, U, I

                    Integer mergeColumn = MapUtils.getInteger(item, "mergeColumn", 1);

                    Map<String, Object> style = Map.of(
                            "mergeColumn", mergeColumn,
                            "align", styleAlign,
                            "fontStyle", fontStyles
                    );

                    ExcelRow row = new ExcelRow();
                    row.setStyle(Map.of(mergeColumnKey, style));
                    row.setData(item);
                    return row;
                }).collect(Collectors.toList())
        );
    }

}
