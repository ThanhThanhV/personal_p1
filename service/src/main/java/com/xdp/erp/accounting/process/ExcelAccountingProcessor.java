package com.xdp.erp.accounting.process;

import com.aspose.cells.*;
import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.utils.excel_helper.ExcelProcessor;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapUtils;
import org.apache.commons.lang3.ObjectUtils;

import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.*;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ExcelAccountingProcessor {
    public final static Integer DEFAULT_ROOT_COLUMN = 0;

    public final static String DECIMAL_WITH_GROUP_SEPARATOR = "#,##0";
    public final static String DECIMAL_WITH_GROUP_SEPARATOR_2 = "_-* #,##0_-;-* #,##0_-;_-* \"-\"??_-;_-@_-";
    private final static String DATE_FORMAT = "dd/MM/yyyy";
    public final static String ROWCOUNT = "rowCount";

    public void createTemplateToPdf(InputStream tempFile, List<ExcelSheet> excelSheets, OutputStream outputStream) throws Exception {
        Workbook workbook = createWorkbook(tempFile, excelSheets, null);
        if (workbook != null) {
            PdfSaveOptions saveOptions = new PdfSaveOptions();
            saveOptions.setAllColumnsInOnePagePerSheet(true);
            workbook.save(outputStream, saveOptions);
            workbook.dispose();
        }

    }

    public void createTemplate(InputStream tempFile, List<ExcelSheet> excelSheets, OutputStream outputStream, Integer saveFormat) throws Exception {
        Workbook workbook = createWorkbook(tempFile, excelSheets, null);
        if (workbook != null) {
            workbook.save(outputStream, saveFormat != null ? saveFormat : SaveFormat.XLSX);
            workbook.dispose();
        }
    }

    public Workbook createWorkbook(InputStream tempFile, List<ExcelSheet> excelSheets, Style defaultCellStyle) throws Exception {
        Workbook wb;
        try {
            if (tempFile != null) {
                wb = new Workbook(tempFile);
            } else {
                wb = new Workbook();
            }
            if (defaultCellStyle == null) {
                defaultCellStyle = getDefaultCellStyle();
            }
            //Integer indexSheet = 0;
            Style style = wb.getDefaultStyle();
            style.getFont().setName(Constants.DEFAULT_FONT_NAME);
            style.getFont().setSize(Constants.DEFAULT_FONT_SIZE);
            wb.setDefaultStyle(style);
            wb.getSettings().setAutoCompressPictures(true);
            wb.getSettings().setNumberDecimalSeparator('.');
            wb.getSettings().setNumberGroupSeparator(',');
            for (ExcelSheet excelSheet : excelSheets) {
                Worksheet sheet = wb.getWorksheets().get(excelSheet.getName());
                if (sheet == null) {
                    if (excelSheet.getName() != null && !excelSheet.getName().isBlank()) {
                        sheet = wb.getWorksheets().add(excelSheet.getName());
                    } else {
                        sheet = wb.getWorksheets().get(wb.getWorksheets().add());
                    }
                    sheet.setName(excelSheet.getName());
                }
                processTable(excelSheet, sheet, defaultCellStyle);
                sheet.autoFitRows();
                sheet.unprotect();
                // sheet.autoFitColumns();
            }
            wb.calculateFormula();
            wb.getWorksheets().setActiveSheetIndex(0);
            wb.getWorksheets().get(0).setActiveCell("A1");
        } catch (Exception ex) {
            throw new BusinessException("create-excel-error", ex);
        }
        return wb;
    }

    protected void processTable(ExcelSheet excelSheet, Worksheet sheet, Style defaultCellStyle) {
        try {
            Range headerOldRange = sheet.getWorkbook().getWorksheets().getRangeByName(Constants.HEADER_KEY + "_" + sheet.getIndex());
            if (headerOldRange != null) {
                headerOldRange.getWorksheet().getCells().clear();
            }
            Range contentOldRange = sheet.getWorkbook().getWorksheets().getRangeByName(Constants.CONTENT_KEY + "_" + sheet.getIndex());
            if (contentOldRange != null) {
                contentOldRange.getWorksheet().getCells().clear();
            }
            sheet.setName(excelSheet.getName());
            sheet.autoFitRows(true);
            Cells cells = sheet.getCells();
            FindOptions findOptions = new FindOptions();
            findOptions.setLookAtType(LookAtType.CONTAINS);
            findOptions.setLookInType(LookInType.VALUES);
            findOptions.setCaseSensitive(false);

            Cell root = cells.find("${data}", null, findOptions);
            Integer rootColumnIndex = DEFAULT_ROOT_COLUMN;
            if (root == null) {
                int rootRowIndex = sheet.getCells().getMaxRow() + 1;
                root = cells.get(rootRowIndex, rootColumnIndex);
            } else {
                rootColumnIndex = root.getColumn();
            }
            StyleFlag unlockFlag = new StyleFlag();
            unlockFlag.setLocked(false);
            Style unlockStyle = sheet.getCells().getStyle();
            unlockStyle.setLocked(false);
            sheet.getCells().applyStyle(unlockStyle, unlockFlag);
            root = cells.get(root.getRow(), root.getColumn());
            Integer headerDepth = maxDeep(excelSheet.getHeaders());
            List<ExcelHeader> excelHeaders = new LinkedList<>();
            cells.insertRows(root.getRow() + 1, headerDepth - 1);
            //root = cells.get(root.getRow()-headerDepth+1, root.getColumn());
            Cell header = createColumns(root, root, excelSheet.getHeaders(), cells, root.getStyle(), headerDepth, excelHeaders);
            //List<ExcelCell> excelHeaders = maxCols(excelSheet.getHeaders(), new ArrayList<>());
            if (excelHeaders != null && !excelHeaders.isEmpty()) {
                Range headerRange = cells.createRange(root.getRow(), root.getColumn(), headerDepth, excelHeaders.size());
                headerRange.setName(Constants.HEADER_KEY + "_" + sheet.getIndex());
                Style style = new Style();
                style.copy(defaultCellStyle);
                StyleFlag styleFlag = new StyleFlag();
                styleFlag.setBorders(true);
                styleFlag.setFontBold(true);
                styleFlag.setVerticalAlignment(true);
                styleFlag.setHorizontalAlignment(true);
                styleFlag.setWrapText(true);
                style.getFont().setBold(true);
                style.setVerticalAlignment(TextAlignmentType.CENTER);
                style.setHorizontalAlignment(TextAlignmentType.CENTER);
                headerRange.applyStyle(style, styleFlag);
            }

            Cell rootContent = cells.get(header.getRow() + headerDepth, rootColumnIndex);
            List<ExcelRow> excelRows = excelSheet.getBody();
            cells.insertRows(rootContent.getRow() + 1, excelRows.size());
            //rootContent = cells.get(rootContent.getRow()-excelRows.size(), rootContent.getColumn());
            Map<String, Object> result = createRows(rootContent, excelHeaders, excelSheet.getBody(), cells, defaultCellStyle);
            if (result != null && result.get(ROWCOUNT) != null) {
                Integer rowCount = (Integer) result.get(ROWCOUNT);
                Range contentRange = cells.createRange(rootContent.getRow(), rootContent.getColumn(), rowCount, excelHeaders.size());
                contentRange.setName(Constants.CONTENT_KEY + "_" + sheet.getIndex());
                /*StyleFlag styleFlag = new StyleFlag();
                styleFlag.setBorders(true);
                styleFlag.setFont(true);
                styleFlag.setFontSize(true);
                styleFlag.setWrapText(true);
                contentRange.applyStyle(defaultCellStyle, styleFlag);*/
//                if (excelSheet.getProps().containsKey(Constants.FREEZE_KEY)) {
//                    String freeze = excelSheet.getProps().get(Constants.FREEZE_KEY).toString();
//                    if (freeze.equalsIgnoreCase(Constants.INTERSECT_KEY)) {
//                        sheet.freezePanes(rootContent.getRow(), rootContent.getColumn() + 1, sheet.getCells().getMaxRow(), sheet.getCells().getMaxColumn());
//                    } else if (freeze.equalsIgnoreCase(Constants.COLUMN_KEY)) {
//                        sheet.freezePanes(rootContent.getRow(), rootContent.getColumn() + 1, 0, sheet.getCells().getMaxColumn());
//                    } else if (freeze.equalsIgnoreCase(Constants.ROW_KEY)) {
//                        sheet.freezePanes(rootContent.getRow(), rootContent.getColumn() + 1, sheet.getCells().getMaxRow(), 0);
//                    }
//                }
            }
//            sheet.autoFitColumns();
//            sheet.autoFitRows();
            if (excelSheet.getStyle() != null) {
                Map<String, Object> styles = excelSheet.getStyle();
                if (styles.get("paperSetup") != null && styles.get("paperSetup") instanceof Map) {
                    Map<String, Object> paperSetup = (Map<String, Object>) styles.get("paperSetup");
                    if (paperSetup.get("orientation") != null && paperSetup.get("orientation") instanceof Integer) {
                        sheet.getPageSetup().setOrientation((Integer) paperSetup.get("orientation"));
                    }
                    if (paperSetup.get("paperSize") != null && paperSetup.get("paperSize") instanceof Integer) {
                        sheet.getPageSetup().setPaperSize((int) paperSetup.get("paperSize"));
                    }
                }
            }
//            if (excelSheet.getPassword() != null && !excelSheet.getPassword().isBlank()) {
//                Protection protection = sheet.getProtection();
//
//                protection.setAllowEditingContent(false);
//                protection.setPassword(excelSheet.getPassword());
//
//                Map<String, Object> protectionMapper = (Map<String, Object>) excelSheet.getProps().get(Constants.PROTECTION_KEY);
//                if (protectionMapper != null && !protectionMapper.isEmpty()) {
//                    protection.setAllowSelectingLockedCell((Boolean) protectionMapper.get("selectedLockedCells"));
//                    protection.setAllowSelectingUnlockedCell((Boolean) protectionMapper.get("selectedUnlockedCells"));
//                    protection.setAllowFormattingCell((Boolean) protectionMapper.get("formatCells"));
//                    protection.setAllowFormattingColumn((Boolean) protectionMapper.get("formatColumns"));
//                    protection.setAllowFormattingRow((Boolean) protectionMapper.get("formatRows"));
//                    protection.setAllowInsertingColumn((Boolean) protectionMapper.get("insertColumns"));
//                    protection.setAllowInsertingRow((Boolean) protectionMapper.get("insertRows"));
//                    protection.setAllowInsertingHyperlink((Boolean) protectionMapper.get("insertHyperlink"));
//                    protection.setAllowDeletingColumn((Boolean) protectionMapper.get("deleteColumns"));
//                    protection.setAllowDeletingRow((Boolean) protectionMapper.get("deleteRows"));
//                    protection.setAllowSorting((Boolean) protectionMapper.get("sort"));
//                    protection.setAllowFiltering((Boolean) protectionMapper.get("useAutoFilter"));
//                    protection.setAllowUsingPivotTable((Boolean) protectionMapper.get("usePivotTableAndPivotChart"));
//                    protection.setAllowEditingObject((Boolean) protectionMapper.get("editObjects"));
//                    protection.setAllowEditingScenario((Boolean) protectionMapper.get("editScenarios"));
//                }
//            } else {
//                //unlock all cell
//                Protection protection = sheet.getProtection();
//                protection.setAllowSelectingLockedCell(true);
//                protection.setAllowSelectingUnlockedCell(true);
//                protection.setAllowFiltering(true);
//                protection.setAllowSorting(true);
//                protection.setAllowInsertingColumn(true);
//                protection.setAllowInsertingRow(true);
//                protection.setAllowEditingContent(false);
//                protection.setAllowEditingObject(false);
//                protection.setAllowEditingScenario(false);
//            }
//            if (excelSheet.isProtect()) {
//                sheet.protect(ProtectionType.ALL, excelSheet.getPassword(), null);
//            }
            sheet.protect(ProtectionType.ALL);
            if (excelSheet.getProps().containsKey(Constants.PROPS_KEY)) {
                fillData(excelSheet, sheet, findOptions);
            }
            findOptions.setRegexKey(true);
            String regex = "\\$\\{(?<name>.*?)\\}";
            Cell found = null;
            Pattern pattern = Pattern.compile(regex);
            String NAME_KEY = "name";
            do {
                found = cells.find(regex, found, findOptions);
                if (found != null) {
                    Matcher matcher = pattern.matcher(found.getValue().toString());
                    while (matcher.find()) {
                        String name = matcher.group(NAME_KEY);
                        if (!name.equalsIgnoreCase(Constants.DATA_KEY)) {
                            String value = found.getValue().toString();
                            value = value.replace("${" + name + "}", "");
                            found.setValue(value);
                        }
                    }
                }
            } while (found != null);
        } catch (Exception e) {
            throw new BusinessException("create_excel_template_error", e);
        }
    }

    protected int maxDeep(List<ExcelHeader> cols) {
        Integer maxDepth = 0;
        for (ExcelHeader col : cols) {
            Integer depth = computeHeight(col);
            if (maxDepth < depth) {
                maxDepth = depth;
            }
        }
        return maxDepth;
    }

    protected Integer computeHeight(ExcelHeader header) {
        int levels = 0;
        if (header.getChildren() != null) {
            for (ExcelHeader child : header.getChildren()) {
                int childHeight = computeHeight(child);
                if (child.getChildren() == null || child.getChildren().isEmpty()) {
                    childHeight = childHeight + 1;
                }
                if (childHeight > levels) {
                    levels = childHeight;
                }
            }
        }
        return levels + 1;
    }


    protected Style getDefaultCellStyle() {
        Style style = new Style();
        style.setHorizontalAlignment(TextAlignmentType.CENTER);
        style.setVerticalAlignment(TextAlignmentType.CENTER);
        style.setBorder(BorderType.TOP_BORDER, CellBorderType.THIN, Color.getBlack());
        style.setBorder(BorderType.BOTTOM_BORDER, CellBorderType.THIN, Color.getBlack());
        style.setBorder(BorderType.LEFT_BORDER, CellBorderType.THIN, Color.getBlack());
        style.setBorder(BorderType.RIGHT_BORDER, CellBorderType.THIN, Color.getBlack());
        style.setLocked(false);
        style.setTextWrapped(true);
        Font font = style.getFont();
        font.setName(Constants.DEFAULT_FONT_NAME);
        font.setSize(Constants.DEFAULT_FONT_SIZE);
        return style;
    }

    protected Cell createColumns(Cell root, Cell currentCell, List<ExcelHeader> cols, Cells cells, Style style, Integer max, List<ExcelHeader> headerData) throws Exception {
        for (ExcelHeader col : cols) {
            Cell result = createColumn(root, currentCell, col, cells, style, max, headerData);
            if (result != null) {
                currentCell = result;
            }
        }
        return currentCell;
    }

    protected Cell createColumn(Cell root, Cell currentCell, ExcelHeader header, Cells cells, Style style, Integer max, List<ExcelHeader> headerData) throws Exception {
        if (header.getName() != null && header.getCode() != null) {
            currentCell.setValue(header.getName());
            StyleFlag styleColumnFlag = getStyleFlag();
            Style styleColumn = null;
            Map<String, Object> styleConfig = header.getStyle();
            if (styleConfig != null && !styleConfig.isEmpty()) {
                styleColumn = getCustomStyle(styleColumn, styleColumnFlag, styleConfig);

            } else {
                styleColumn = style;
                styleColumnFlag.setWrapText(true);
                styleColumn.setTextWrapped(true);
            }

            Double columnValueWidth = ObjectUtils.isNotEmpty(styleConfig)
                    && ObjectUtils.isNotEmpty(styleConfig.get(Constants.WIDTH_KEY))
                    ? (Double) styleConfig.get(Constants.WIDTH_KEY)
                    : Constants.DEFAULT_COLUMN_WIDTH;
            cells.setColumnWidth(currentCell.getColumn(), columnValueWidth);
            currentCell.setStyle(styleColumn, styleColumnFlag);

            if (header.getChildren() != null && !header.getChildren().isEmpty()) {
                int childRowIndex = currentCell.getRow() + 1;
                int childColIndex = currentCell.getColumn();
                Cell child = createColumns(root, cells.get(childRowIndex, childColIndex), header.getChildren(), cells, style, max, headerData);
                int totalColumns = child.getColumn() - currentCell.getColumn();
                if (totalColumns > 0) {
                    cells.merge(currentCell.getRow(), currentCell.getColumn(), 1, totalColumns);
                    Range range = cells.get(currentCell.getRow(), currentCell.getColumn()).getMergedRange();

                    if (range != null) {
                        range.setStyle(style);
                    } else {
                        cells.get(currentCell.getRow(), currentCell.getColumn()).setStyle(style);
                    }
                    currentCell = cells.get(currentCell.getRow(), child.getColumn());
                } else {
                    int mergeRow = root.getRow() + max - 1 - currentCell.getRow();
                    if (mergeRow > 0) {
                        cells.merge(currentCell.getRow(), currentCell.getColumn(), mergeRow + 1, 1);
                        cells.get(currentCell.getRow(), currentCell.getColumn()).getMergedRange().setStyle(style);
                    }
                    currentCell = cells.get(currentCell.getRow(), currentCell.getColumn() + 1);
                }
            } else {
                headerData.add(header);
                int mergeRow = root.getRow() + max - 1 - currentCell.getRow();
                if (mergeRow > 0) {
                    cells.merge(currentCell.getRow(), currentCell.getColumn(), mergeRow + 1, 1);
                    cells.get(currentCell.getRow(), currentCell.getColumn()).getMergedRange().setStyle(style);
                }
                currentCell = cells.get(currentCell.getRow(), currentCell.getColumn() + 1);
            }
        }
        return currentCell;
    }

    public StyleFlag getStyleFlag() {
        return getStyleFlag(null);
    }

    public StyleFlag getStyleFlag(Map<String, Object> config) {
        StyleFlag styleFlag = new StyleFlag();
        if (config != null && !config.isEmpty()) {
            config.keySet().forEach(key -> {
                if (key.equalsIgnoreCase(Constants.BACKGROUND_COLOR_KEY)) {
                    styleFlag.setCellShading(true);
                }
            });
        } else {
            styleFlag.setAll(true);
        }
        return styleFlag;
    }

    public Style getCustomStyle(Style style, StyleFlag styleFlag, Map<String, Object> config) {
        style = new Style();
        style.setHorizontalAlignment(TextAlignmentType.CENTER);
        style.setVerticalAlignment(TextAlignmentType.CENTER);
        if (config.containsKey(Constants.BACKGROUND_COLOR_KEY)) {
            Color color = hex2Rgb(config.get(Constants.BACKGROUND_COLOR_KEY).toString());
            style.setPattern(BackgroundType.VERTICAL_STRIPE);
            style.setForegroundColor(color);
            style.setBackgroundColor(color);
        }
        style.setBorder(BorderType.TOP_BORDER, CellBorderType.THIN, Color.getBlack());
        style.setBorder(BorderType.BOTTOM_BORDER, CellBorderType.THIN, Color.getBlack());
        style.setBorder(BorderType.LEFT_BORDER, CellBorderType.THIN, Color.getBlack());
        style.setBorder(BorderType.RIGHT_BORDER, CellBorderType.THIN, Color.getBlack());
        style.setTextWrapped(true);
        styleFlag.setWrapText(true);
        Font font = style.getFont();
        font.setName(Constants.DEFAULT_FONT_NAME);
        font.setSize(Constants.DEFAULT_FONT_SIZE);
        return style;
    }

    public Color hex2Rgb(String hex) {
        try {
            hex = hex.replace("#", "");
            switch (hex.length()) {
                case 6:
                    return Color.fromArgb(
                            Integer.valueOf(hex.substring(0, 2), 16),
                            Integer.valueOf(hex.substring(2, 4), 16),
                            Integer.valueOf(hex.substring(4, 6), 16));
                case 8:
                    return Color.fromArgb(
                            Integer.valueOf(hex.substring(0, 2), 16),
                            Integer.valueOf(hex.substring(2, 4), 16),
                            Integer.valueOf(hex.substring(4, 6), 16),
                            Integer.valueOf(hex.substring(6, 8), 16));
            }
        } catch (Exception ex) {
            return Color.getWhite();
        }
        return Color.getWhite();
    }


    protected Map<String, Object> createRows(Cell root, List<ExcelHeader> headers, List<ExcelRow> rows, Cells cells, Style defaultStyle) throws Exception {
        Map<String, Object> mapData = new ConcurrentHashMap<>();
        Cell currentCell;
        Integer indexRow = 0;
        for (ExcelRow row : rows) {
            if (row.isHidden()) {
                continue;
            }
            Map<String, Object> dataRow = row.getData();
            Map<String, Object> styleRow = row.getStyle();
            if (dataRow == null) dataRow = new ConcurrentHashMap<>();
            if (styleRow == null) styleRow = new ConcurrentHashMap<>();
            for (int columnIndex = 0; columnIndex < headers.size(); columnIndex++) {
                ExcelHeader header = headers.get(columnIndex);
                Object valueCell = dataRow.get(header.getCode());
                Map<String, Object> styleCell = MapUtils.getMap(styleRow, header.getCode());
                currentCell = cells.get(root.getRow() + indexRow, root.getColumn() + columnIndex);
                mapData = createRow(currentCell, mapData, header, valueCell, styleCell, cells, defaultStyle);
//                Integer mergeColumn = MapUtils.getInteger(mapData, "mergeColumn", 1);
//                columnIndex += mergeColumn - 1;
            }
            indexRow++;
        }
        mapData.put("rowCount", indexRow);
        return mapData;
    }

    protected Map<String, Object> createRow(Cell currentCell, Map<String, Object> mapData,
                                            ExcelHeader header, Object dataCell, Map<String, Object> mapStyle, Cells cells, Style defaultStyle) throws Exception {
        Map<String, Object> styleConfig = new ConcurrentHashMap<>();
        Style styleCell = new Style();
        StyleFlag styleCellFlag = new StyleFlag();
        if (header.getStyle() != null && !header.getStyle().isEmpty()) {
            styleConfig = header.getStyle();
            styleCell = defaultStyle;
            getStyle(styleConfig, styleCell, styleCellFlag);
        }
        mapData.put(Constants.ROW_KEY, currentCell.getName());

        if (mapStyle != null && !mapStyle.isEmpty()) {
            styleCell = defaultStyle;
            ExcelProcessor.getStyle(mapStyle, styleCell, styleCellFlag);
        }
        if (dataCell != null) {
            if (header.getTypeValue() != null && header.getTypeValue().equals("number")) {
                try {
                    BigDecimal value = new BigDecimal(dataCell.toString());
                    currentCell.putValue(value);
                    styleCell.setCustom(DECIMAL_WITH_GROUP_SEPARATOR);
                    styleCellFlag.setNumberFormat(true);
                } catch (Exception ex) {
                    currentCell.putValue(dataCell);
                }
            } else if (dataCell instanceof Date) {
                {
                    styleCell.setCustom(DATE_FORMAT);
                    styleCellFlag.setNumberFormat(true);
                }
                currentCell.putValue(dataCell);

            } else if(dataCell instanceof BigDecimal) {
                styleCell.setCustom(DECIMAL_WITH_GROUP_SEPARATOR);
                styleCellFlag.setNumberFormat(true);
                currentCell.putValue(dataCell);
            } else {
                currentCell.putValue(dataCell);
            }

            styleCellFlag.setWrapText(true);
            styleCell.setTextWrapped(true);

            Double columnValueWidth = ObjectUtils.isNotEmpty(styleConfig)
                    && ObjectUtils.isNotEmpty(styleConfig.get(Constants.WIDTH_KEY))
                    ? (Double) styleConfig.get(Constants.WIDTH_KEY)
                    : Constants.DEFAULT_COLUMN_WIDTH;
            cells.setColumnWidth(currentCell.getColumn(), columnValueWidth);
        }
        // Set cau hinh style cho Cell
        currentCell.setStyle(styleCell, styleCellFlag);

        Integer mergeRow = MapUtils.getInteger(mapStyle, "mergeRow", 1);
        Integer mergeColumn = MapUtils.getInteger(mapStyle, "mergeColumn", 1);
        if (mergeRow != 1 || mergeColumn != 1) {
        int startColumn = currentCell.getColumn() - (mergeColumn - 1);
        startColumn = Math.max(0, startColumn);
        Range rangeMerge = cells.createRange(currentCell.getRow(), startColumn, mergeRow, mergeColumn);
            rangeMerge.merge();
            rangeMerge.setName("group_" + currentCell.getName());
            Cell firstCell = cells.get(currentCell.getRow(), startColumn);
            firstCell.putValue(dataCell);
            styleCell.setHorizontalAlignment(TextAlignmentType.LEFT);
            styleCell.setVerticalAlignment(TextAlignmentType.CENTER);
            rangeMerge.applyStyle(styleCell, styleCellFlag);
        }
        //mapData.put("mergeColumn", mergeColumn);
        return mapData;
    }

    public void getStyle(Map<String, Object> mapStyle, Style style, StyleFlag styleFlag) {
        style.setTextWrapped(true);
        style.getFont().setBold(false);
        style.getFont().setUnderline(FontUnderlineType.NONE);
        style.getFont().setItalic(false);

        styleFlag.setFontBold(false);
        styleFlag.setFontUnderline(false);
        styleFlag.setFontItalic(false);
        styleFlag.setBorders(true);
        styleFlag.setFont(true);
        styleFlag.setFontSize(true);
        styleFlag.setWrapText(true);
        styleFlag.setIndent(true);

        Integer fontSize = Constants.DEFAULT_FONT_SIZE;

        if (mapStyle != null && !mapStyle.isEmpty()) {
            if (mapStyle.get(Constants.SIZE_KEY) != null) {
                fontSize = Integer.valueOf(mapStyle.get(Constants.SIZE_KEY).toString());
            }
            if (mapStyle.get(Constants.ALIGN_KEY) != null) {
                String align = mapStyle.get(Constants.ALIGN_KEY).toString();
                int textAlignmentType = TextAlignmentType.LEFT;
                if (Constants.ALIGN_LEFT_KEY.equalsIgnoreCase(align)) {
                    textAlignmentType = TextAlignmentType.LEFT;
                } else if (Constants.ALIGN_RIGHT_KEY.equalsIgnoreCase(align)) {
                    textAlignmentType = TextAlignmentType.RIGHT;
                } else if (Constants.ALIGN_CENTER_KEY.equalsIgnoreCase(align)) {
                    textAlignmentType = TextAlignmentType.CENTER;
                } else if (Constants.ALIGN_JUSTIFY_KEY.equalsIgnoreCase(align)) {
                    textAlignmentType = TextAlignmentType.JUSTIFY;
                }
                styleFlag.setHorizontalAlignment(true);
                style.setHorizontalAlignment(textAlignmentType);
            } else {
                styleFlag.setHorizontalAlignment(true);
                style.setHorizontalAlignment(TextAlignmentType.RIGHT);
            }
            if (mapStyle.get(Constants.FONT_STYLE_KEY) != null) {
                List<String> fontStyles = (List<String>) mapStyle.get(Constants.FONT_STYLE_KEY);
                for (String fontStyle : fontStyles) {
                    if (fontStyle.equalsIgnoreCase(Constants.BOLD_STYLE_KEY)) {
                        styleFlag.setFontBold(true);
                        style.getFont().setBold(true);
                    }
                    if (fontStyle.equalsIgnoreCase(Constants.UNDERLINE_STYLE_KEY)) {
                        styleFlag.setFontUnderline(true);
                        style.getFont().setUnderline(FontUnderlineType.SINGLE);
                    }
                    if (fontStyle.equalsIgnoreCase(Constants.ITALIC_STYLE_KEY)) {
                        styleFlag.setFontItalic(true);
                        style.getFont().setItalic(true);
                    }
                }
            }

            if (mapStyle.get(Constants.FONT_COLOR_KEY) != null) {
                String fontColor = mapStyle.get(Constants.FONT_COLOR_KEY).toString();
                styleFlag.setFontColor(true);
                style.getFont().setColor(hex2Rgb(fontColor));
            }
            if (mapStyle.get(Constants.BACKGROUND_COLOR_KEY) != null) {
                String backgroundColor = mapStyle.get(Constants.BACKGROUND_COLOR_KEY).toString();
                styleFlag.setCellShading(true);
                style.setPattern(BackgroundType.SOLID);
                style.setForegroundColor(hex2Rgb(backgroundColor));
            }
            if (mapStyle.get("formatNumber") != null) {
                Integer customFormat = MapUtils.getInteger(mapStyle, "formatNumber", 0);
                style.setNumber(customFormat);
                //styleFlag.setNumberFormat(true); xét khi try thành công
            }
            if (mapStyle.get("dataFormat") != null) {
                style.setCustom(mapStyle.get("dataFormat").toString());
            } else {
                style.setCustom(DECIMAL_WITH_GROUP_SEPARATOR_2);
            }
            if (MapUtils.getBoolean(mapStyle, "lock", false)) {
                styleFlag.setLocked(true);
                style.setLocked(true);
            }
            if (mapStyle.get("indentLevel") != null) {
                Integer indentLevel = MapUtils.getInteger(mapStyle, "indentLevel", 0);
                style.setIndentLevel(indentLevel);
            }
        } else {
            styleFlag.setHorizontalAlignment(true);
            style.setHorizontalAlignment(TextAlignmentType.LEFT);
            style.setIndentLevel(0);
        }

        styleFlag.setFontSize(true);
        style.getFont().setSize(fontSize);
        styleFlag.setFontName(true);
        style.getFont().setName(Constants.DEFAULT_FONT_NAME);
    }

    public void fillData(ExcelSheet excelSheet, Worksheet worksheet, FindOptions findOptions) {
        if (findOptions == null) {
            findOptions = new FindOptions();
            findOptions.setLookAtType(LookAtType.CONTAINS);
            findOptions.setLookInType(LookInType.VALUES);
            findOptions.setCaseSensitive(false);
        }
        Object propsObject = excelSheet.getProps().get(Constants.PROPS_KEY);
        if (propsObject != null && propsObject instanceof Map) {
            Map<String, Object> props = (Map<String, Object>) propsObject;
            if (props != null && !props.isEmpty()) {
                FindOptions finalFindOptions = findOptions;
                if (props != null && !props.isEmpty() && props.containsKey(Constants.NAME)) {
                    Object value = props.get(Constants.NAME);
                    if (value instanceof HashMap) {
                        String replaceString = ((HashMap<?, ?>) value).get(worksheet.getName()).toString();
                        replace(worksheet, finalFindOptions, Constants.NAME, replaceString);
                        replace(worksheet, finalFindOptions, Constants.NAME.toUpperCase(), replaceString.toUpperCase());
                    }
                }
                props.forEach((key, value) -> {
                    if (value != null) {
                        String replaceString = value.toString();
                        replace(worksheet, finalFindOptions, key, replaceString);
                        replace(worksheet, finalFindOptions, key.toUpperCase(), replaceString.toUpperCase());
                    }
                });
            }
        }
    }

    public void replace(Worksheet worksheet, FindOptions findOptions, String key, String value) {
        StringBuffer keyPattern = new StringBuffer("${");
        keyPattern.append(key).append("}");
        Cell cell = null;
        do {
            cell = worksheet.getCells().find(keyPattern.toString(), cell, findOptions);
            if (cell != null) {
                String label = cell.getStringValue();
                label = label.replace(keyPattern.toString(), value);
                cell.setValue(label);
            }
        } while (cell != null);
    }
}