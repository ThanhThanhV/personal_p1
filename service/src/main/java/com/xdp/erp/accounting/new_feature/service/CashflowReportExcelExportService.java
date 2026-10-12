package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.new_feature.constant.ApplicationConstant.ValidationCode;
import com.xdp.erp.accounting.new_feature.dto.request.CashflowReportFilterReq;
import com.xdp.erp.accounting.new_feature.dto.response.*;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.UnitDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.xdp.erp.accounting.new_feature.utils.CashflowCommonUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class CashflowReportExcelExportService {

    private final CashflowReportService reportService;
    private final ObjectMapper objectMapper;
    private final ErpMdModuleService erpMdModuleService;

    private static final String FONT_FAMILY = "Times New Roman";

    public ResponseEntity<?> exportReportExcel(Long cid, String uid, MultipartFile file, String jsonData, CashflowReportFilterReq directReq) {
        CashflowReportFilterReq req = parseFilterReq(jsonData, directReq);
        CashflowReportMatrixResponse reportData = reportService.generateReport(cid, uid, req);
        return buildExcelResponse(cid, uid, file, req, reportData);
    }

    public ResponseEntity<?> exportReportSnapshotExcel(Long cid, String uid, MultipartFile file, String jsonData, CashflowReportFilterReq directReq) {
        CashflowReportFilterReq req = parseFilterReq(jsonData, directReq);
        CashflowReportMatrixResponse reportData = reportService.generateReportFromSnapshot(cid, uid, req);
        return buildExcelResponse(cid, uid, file, req, reportData);
    }

    private CashflowReportFilterReq parseFilterReq(String jsonData, CashflowReportFilterReq directReq) {
        CashflowReportFilterReq req = directReq;
        if (req == null && StringUtils.hasText(jsonData)) {
            try {
                req = objectMapper.readValue(jsonData, CashflowReportFilterReq.class);
            } catch (Exception ex) {
                log.warn("Failed to parse jsonData into CashflowReportFilterReq: {}", ex.getMessage());
            }
        }
        return req != null ? req : new CashflowReportFilterReq();
    }

    private ResponseEntity<?> buildExcelResponse(Long cid, String uid, MultipartFile file, CashflowReportFilterReq req, CashflowReportMatrixResponse reportData) {

        // Lấy thông tin công ty từ MDM (Đơn vị báo cáo, Địa chỉ, Loại tiền)
        String companyName = "";
        String companyAddress = "";
        String currencyName = "VND";
        try {
            Map<String, Object> companyDTO = erpMdModuleService.getCompanyById(cid, uid);
            if (companyDTO != null) {
                if (companyDTO.get("companyName") != null) companyName = companyDTO.get("companyName").toString();
                if (companyDTO.get("address") != null) companyAddress = companyDTO.get("address").toString();
                if (companyDTO.get("localCurrencyId") != null) {
                    UnitDTO unitDTO = erpMdModuleService.getUnitById(cid, uid, ((Number) companyDTO.get("localCurrencyId")).longValue());
                    if (unitDTO != null && StringUtils.hasText(unitDTO.getName())) {
                        currencyName = unitDTO.getName();
                    }
                }
            }
        } catch (Exception ex) {
            log.debug("Get company info for report error: {}", ex.getMessage());
        }

        XSSFWorkbook workbook = null;
        boolean isCustomTemplate = false;

        if (file != null && !file.isEmpty()) {
            try {
                InputStream is = file.getInputStream();
                workbook = new XSSFWorkbook(is);
                isCustomTemplate = true;
                replaceTemplatePlaceholders(workbook, companyName, companyAddress, currencyName, reportData.getYear());
            } catch (Exception ex) {
                log.warn("Failed to load uploaded template, generating default workbook: {}", ex.getMessage());
                workbook = new XSSFWorkbook();
                isCustomTemplate = false;
            }
        } else {
            workbook = new XSSFWorkbook();
        }

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            DataFormat dataFormat = workbook.createDataFormat();
            short currencyFormat = dataFormat.getFormat("#,##0");

            // Khởi tạo các Styles theo quy chuẩn Báo cáo Kế toán SiciX ERP
            XSSFCellStyle metaBoldLeftStyle = createMetaBoldLeftStyle(workbook);
            XSSFCellStyle metaNormalLeftStyle = createMetaNormalLeftStyle(workbook);
            XSSFCellStyle metaBoldRightStyle = createMetaBoldRightStyle(workbook);
            XSSFCellStyle metaItalicRightStyle = createMetaItalicRightStyle(workbook);

            XSSFCellStyle titleStyle = createTitleStyle(workbook);
            XSSFCellStyle subtitleStyle = createSubtitleStyle(workbook);
            XSSFCellStyle unitStyle = createUnitStyle(workbook);

            XSSFCellStyle headerStyle = createHeaderStyle(workbook);
            XSSFCellStyle subHeaderStyle = createSubHeaderStyle(workbook);

            XSSFCellStyle level1Style = createLevel1Style(workbook);
            XSSFCellStyle level1AmountStyle = createLevel1AmountStyle(workbook, level1Style, currencyFormat);

            XSSFCellStyle level2GroupStyle = createLevel2GroupStyle(workbook);
            XSSFCellStyle level2GroupAmountStyle = createLevel2GroupAmountStyle(workbook, level2GroupStyle, currencyFormat);

            XSSFCellStyle dataStyle = createDataStyle(workbook);
            XSSFCellStyle dataAmountStyle = createDataAmountStyle(workbook, dataStyle, currencyFormat);
            XSSFCellStyle dataCenterStyle = createDataCenterStyle(workbook, dataStyle);

            XSSFCellStyle signDateStyle = createSignDateStyle(workbook);
            XSSFCellStyle signTitleStyle = createSignTitleStyle(workbook);
            XSSFCellStyle signNoteStyle = createSignNoteStyle(workbook);

            Sheet sheet;
            if (isCustomTemplate && workbook.getNumberOfSheets() > 0) {
                sheet = workbook.getSheetAt(0);
            } else {
                sheet = workbook.createSheet("Báo cáo dòng tiền");
            }
            sheet.setDisplayGridlines(true);

            String displayType = CashflowCommonUtils.normalizeDisplayType(reportData.getDisplayType());
            boolean showForecast = "FORECAST".equals(displayType);
            boolean showActual = "ACTUAL".equals(displayType);
            boolean showVariance = "VARIANCE".equals(displayType);
            int colsPerPeriod = (showForecast || showActual || showVariance) ? 1 : 3;

            List<CashflowReportPeriodDTO> periods = reportData.getPeriods() != null ? reportData.getPeriods() : java.util.Collections.emptyList();
            int totalDataCols = Math.max(6, 2 + periods.size() * colsPerPeriod);

            int rowIdx = sheet.getLastRowNum();
            if (rowIdx > 0 || isCustomTemplate) {
                rowIdx = sheet.getLastRowNum() + 1;
            } else {
                rowIdx = 0;
            }

            if (!isCustomTemplate) {
                // 1. Khối Header Doanh nghiệp & Thông tư Bộ Tài chính
                Row compRow = sheet.createRow(rowIdx++);
                compRow.setHeightInPoints(18);
                createCell(compRow, 0, "Đơn vị báo cáo: " + companyName, metaBoldLeftStyle);
                createMergedCell(sheet, compRow, 0, 3, "Đơn vị báo cáo: " + companyName, metaBoldLeftStyle);

                int rightColStart = Math.max(4, totalDataCols - 4);
                createMergedCell(sheet, compRow, rightColStart, totalDataCols - 1, "Mẫu số B03 – DN", metaBoldRightStyle);

                Row addrRow = sheet.createRow(rowIdx++);
                addrRow.setHeightInPoints(18);
                createMergedCell(sheet, addrRow, 0, 3, "Địa chỉ: " + companyAddress, metaNormalLeftStyle);
                createMergedCell(sheet, addrRow, rightColStart, totalDataCols - 1, "(Ban hành theo Thông tư số 200/2014/TT-BTC)", metaItalicRightStyle);

                rowIdx++; // Dòng trống

                // 2. Tiêu đề chính
                Row titleRow = sheet.createRow(rowIdx++);
                titleRow.setHeightInPoints(26);
                createMergedCell(sheet, titleRow, 0, totalDataCols - 1, "BÁO CÁO DÒNG TIỀN", titleStyle);

                // 3. Phụ đề kỳ báo cáo
                Row subRow = sheet.createRow(rowIdx++);
                subRow.setHeightInPoints(20);
                String displayLabel = switch (displayType) {
                    case "FORECAST" -> "Chỉ Dự báo";
                    case "ACTUAL" -> "Chỉ Thực tế";
                    case "VARIANCE" -> "Chỉ Chênh lệch";
                    default -> "Dự báo, Thực tế & Chênh lệch";
                };
                String subText;
                if (req != null && (StringUtils.hasText(req.getFromDate()) || StringUtils.hasText(req.getToDate()))) {
                    String f = StringUtils.hasText(req.getFromDate()) ? req.getFromDate() : "...";
                    String t = StringUtils.hasText(req.getToDate()) ? req.getToDate() : "...";
                    subText = "Kỳ báo cáo: Từ " + f + " đến " + t + "  |  Hiển thị: " + displayLabel;
                } else {
                    subText = "Năm tài chính: " + reportData.getYear() + "  |  Hiển thị: " + displayLabel;
                }
                createMergedCell(sheet, subRow, 0, totalDataCols - 1, subText, subtitleStyle);

                // 4. Đơn vị tính
                Row unitRow = sheet.createRow(rowIdx++);
                unitRow.setHeightInPoints(18);
                createMergedCell(sheet, unitRow, totalDataCols - 3, totalDataCols - 1, "Đơn vị tính: " + currencyName, unitStyle);
            }

            // 5. Header Bảng dữ liệu (2 tầng)
            int headerRow1Idx = rowIdx++;
            int headerRow2Idx = rowIdx++;
            Row hRow1 = sheet.createRow(headerRow1Idx);
            Row hRow2 = sheet.createRow(headerRow2Idx);
            hRow1.setHeightInPoints(26);
            hRow2.setHeightInPoints(24);

            // Cột STT
            createCell(hRow1, 0, "STT", headerStyle);
            createCell(hRow2, 0, "", headerStyle);
            sheet.addMergedRegion(new CellRangeAddress(headerRow1Idx, headerRow2Idx, 0, 0));

            // Cột Diễn giải
            createCell(hRow1, 1, "Diễn giải", headerStyle);
            createCell(hRow2, 1, "", headerStyle);
            sheet.addMergedRegion(new CellRangeAddress(headerRow1Idx, headerRow2Idx, 1, 1));

            // Các cột Kỳ báo cáo
            int currentCol = 2;
            for (CashflowReportPeriodDTO period : periods) {
                if (colsPerPeriod == 3) {
                    createCell(hRow1, currentCol, period.getPeriodName(), headerStyle);
                    createCell(hRow1, currentCol + 1, "", headerStyle);
                    createCell(hRow1, currentCol + 2, "", headerStyle);
                    sheet.addMergedRegion(new CellRangeAddress(headerRow1Idx, headerRow1Idx, currentCol, currentCol + 2));

                    createCell(hRow2, currentCol, "Dự báo", subHeaderStyle);
                    createCell(hRow2, currentCol + 1, "Thực tế", subHeaderStyle);
                    createCell(hRow2, currentCol + 2, "Chênh lệch", subHeaderStyle);
                    currentCol += 3;
                } else {
                    createCell(hRow1, currentCol, period.getPeriodName(), headerStyle);
                    String subTitle = showForecast ? "Dự báo" : (showActual ? "Thực tế" : "Chênh lệch");
                    createCell(hRow2, currentCol, subTitle, subHeaderStyle);
                    currentCol += 1;
                }
            }

            // 6. Điền dữ liệu các dòng chỉ tiêu
            int stt = 1;
            for (CashflowReportMatrixRow rowData : reportData.getRows()) {
                Row row = sheet.createRow(rowIdx++);
                row.setHeightInPoints(22);

                boolean isLevel1 = (rowData.getLevel() != null && rowData.getLevel() == 1) || Boolean.TRUE.equals(rowData.getIsBold());
                boolean isLevel2Group = (rowData.getLevel() != null && rowData.getLevel() == 2 && Boolean.TRUE.equals(rowData.getIsGroup()));

                XSSFCellStyle curTextStyle = isLevel1 ? level1Style : (isLevel2Group ? level2GroupStyle : dataStyle);
                XSSFCellStyle curAmtStyle = isLevel1 ? level1AmountStyle : (isLevel2Group ? level2GroupAmountStyle : dataAmountStyle);

                // Cột STT
                String sttStr = "";
                if (!CashflowCommonUtils.isBalanceRow(rowData.getRowKey())) {
                    sttStr = String.valueOf(stt++);
                }
                createCell(row, 0, sttStr, dataCenterStyle);

                // Cột Diễn giải (thụt lề theo cấp bậc)
                String prefix = "";
                if (rowData.getLevel() != null && rowData.getLevel() == 2 && !Boolean.TRUE.equals(rowData.getIsGroup())) {
                    prefix = "    ";
                } else if (rowData.getLevel() != null && rowData.getLevel() >= 3) {
                    prefix = "        ";
                } else if (isLevel2Group) {
                    prefix = "  ";
                }
                createCell(row, 1, prefix + (rowData.getDisplayName() != null ? rowData.getDisplayName() : ""), curTextStyle);

                // Các cột số tiền
                int cellCol = 2;
                for (CashflowReportPeriodDTO period : periods) {
                    CashflowPeriodAmountDTO val = rowData.getValues() != null
                            ? rowData.getValues().get(period.getPeriodKey())
                            : null;

                    BigDecimal fVal = (val != null && val.getForecastAmount() != null) ? val.getForecastAmount() : BigDecimal.ZERO;
                    BigDecimal aVal = (val != null && val.getActualAmount() != null) ? val.getActualAmount() : BigDecimal.ZERO;
                    BigDecimal vVal = (val != null && val.getVariance() != null) ? val.getVariance() : aVal.subtract(fVal);

                    if (colsPerPeriod == 3) {
                        createCell(row, cellCol++, fVal.doubleValue(), curAmtStyle);
                        createCell(row, cellCol++, aVal.doubleValue(), curAmtStyle);
                        createCell(row, cellCol++, vVal.doubleValue(), curAmtStyle);
                    } else if (showForecast) {
                        createCell(row, cellCol++, fVal.doubleValue(), curAmtStyle);
                    } else if (showActual) {
                        createCell(row, cellCol++, aVal.doubleValue(), curAmtStyle);
                    } else {
                        createCell(row, cellCol++, vVal.doubleValue(), curAmtStyle);
                    }
                }
            }

            // 7. Khối Chân chữ ký chuẩn Kế toán (Người lập biểu, Kế toán trưởng, Tổng giám đốc)
            rowIdx++; // Dòng trống

            int signDateRowIdx = rowIdx++;
            Row signDateRow = sheet.createRow(signDateRowIdx);
            signDateRow.setHeightInPoints(20);

            int rightBlockStart = Math.max(2, totalDataCols - 4);
            createMergedCell(sheet, signDateRow, rightBlockStart, totalDataCols - 1, "Ngày ... tháng ... năm ...", signDateStyle);

            int signTitleRowIdx = rowIdx++;
            Row signTitleRow = sheet.createRow(signTitleRowIdx);
            signTitleRow.setHeightInPoints(22);

            int sectionWidth = totalDataCols / 3;
            int col1Start = 0;
            int col1End = Math.max(1, sectionWidth - 1);
            int col2Start = col1End + 1;
            int col2End = Math.max(col2Start, sectionWidth * 2 - 1);
            int col3Start = col2End + 1;
            int col3End = totalDataCols - 1;

            createMergedCell(sheet, signTitleRow, col1Start, col1End, "Người lập biểu", signTitleStyle);
            createMergedCell(sheet, signTitleRow, col2Start, col2End, "Kế toán trưởng", signTitleStyle);
            createMergedCell(sheet, signTitleRow, col3Start, col3End, "Tổng giám đốc", signTitleStyle);

            int signNoteRowIdx = rowIdx++;
            Row signNoteRow = sheet.createRow(signNoteRowIdx);
            signNoteRow.setHeightInPoints(18);

            createMergedCell(sheet, signNoteRow, col1Start, col1End, "(Ký, họ tên)", signNoteStyle);
            createMergedCell(sheet, signNoteRow, col2Start, col2End, "(Ký, họ tên)", signNoteStyle);
            createMergedCell(sheet, signNoteRow, col3Start, col3End, "(Ký, họ tên, đóng dấu)", signNoteStyle);

            Row signSpaceRow = sheet.createRow(rowIdx++);
            signSpaceRow.setHeightInPoints(45);

            // Căn chỉnh độ rộng cột
            sheet.setColumnWidth(0, 7 * 256);
            sheet.setColumnWidth(1, 42 * 256);
            for (int c = 2; c < totalDataCols; c++) {
                sheet.setColumnWidth(c, 18 * 256);
            }

            workbook.write(out);
            byte[] excelBytes = out.toByteArray();
            ByteArrayResource resource = new ByteArrayResource(excelBytes);
            String filename = "Bao_Cao_Dong_Tien_" + reportData.getYear() + ".xlsx";

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename)
                    .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(resource);

        } catch (Exception ex) {
            log.error("Error generating Excel cashflow report: {}", ex.getMessage(), ex);
            throw new BusinessException(ValidationCode.cashflow_forecast_export_error);
        } finally {
            try {
                workbook.close();
            } catch (Exception ignored) {}
        }
    }

    private void replaceTemplatePlaceholders(Workbook workbook, String companyName, String address, String currency, Integer year) {
        for (int s = 0; s < workbook.getNumberOfSheets(); s++) {
            Sheet sheet = workbook.getSheetAt(s);
            for (Row r : sheet) {
                for (Cell c : r) {
                    if (c.getCellType() == CellType.STRING) {
                        String val = c.getStringCellValue();
                        if (val.contains("${companyName}")) val = val.replace("${companyName}", companyName != null ? companyName : "");
                        if (val.contains("${companyAddress}")) val = val.replace("${companyAddress}", address != null ? address : "");
                        if (val.contains("${address}")) val = val.replace("${address}", address != null ? address : "");
                        if (val.contains("${reportName}")) val = val.replace("${reportName}", "BÁO CÁO DÒNG TIỀN");
                        if (val.contains("${reportTitle}")) val = val.replace("${reportTitle}", "BÁO CÁO DÒNG TIỀN");
                        if (val.contains("${localCurrency}")) val = val.replace("${localCurrency}", currency != null ? currency : "VND");
                        if (val.contains("${currency}")) val = val.replace("${currency}", currency != null ? currency : "VND");
                        if (val.contains("${fiscalYear}")) val = val.replace("${fiscalYear}", year != null ? String.valueOf(year) : "");
                        c.setCellValue(val);
                    }
                }
            }
        }
    }

    private void createCell(Row row, int colIdx, String value, CellStyle style) {
        Cell cell = row.createCell(colIdx);
        cell.setCellValue(value != null ? value : "");
        if (style != null) cell.setCellStyle(style);
    }

    private void createCell(Row row, int colIdx, Double value, CellStyle style) {
        Cell cell = row.createCell(colIdx);
        cell.setCellValue(value != null ? value : 0.0);
        if (style != null) cell.setCellStyle(style);
    }

    private void createMergedCell(Sheet sheet, Row row, int startCol, int endCol, String text, CellStyle style) {
        for (int c = startCol; c <= endCol; c++) {
            Cell cell = row.createCell(c);
            if (c == startCol) {
                cell.setCellValue(text != null ? text : "");
            }
            if (style != null) {
                cell.setCellStyle(style);
            }
        }
        if (endCol > startCol) {
            sheet.addMergedRegion(new CellRangeAddress(row.getRowNum(), row.getRowNum(), startCol, endCol));
        }
    }

    // ========== CÁC STYLES CHUẨN KẾ TOÁN (TIMES NEW ROMAN) ==========

    private XSSFCellStyle createMetaBoldLeftStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setFontName(FONT_FAMILY);
        font.setFontHeightInPoints((short) 11);
        font.setBold(true);
        style.setFont(font);
        style.setAlignment(HorizontalAlignment.LEFT);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    private XSSFCellStyle createMetaNormalLeftStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setFontName(FONT_FAMILY);
        font.setFontHeightInPoints((short) 11);
        style.setFont(font);
        style.setAlignment(HorizontalAlignment.LEFT);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    private XSSFCellStyle createMetaBoldRightStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setFontName(FONT_FAMILY);
        font.setFontHeightInPoints((short) 11);
        font.setBold(true);
        style.setFont(font);
        style.setAlignment(HorizontalAlignment.RIGHT);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    private XSSFCellStyle createMetaItalicRightStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setFontName(FONT_FAMILY);
        font.setFontHeightInPoints((short) 10);
        font.setItalic(true);
        style.setFont(font);
        style.setAlignment(HorizontalAlignment.RIGHT);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    private XSSFCellStyle createTitleStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setFontName(FONT_FAMILY);
        font.setFontHeightInPoints((short) 16);
        font.setBold(true);
        font.setColor(IndexedColors.BLACK.getIndex());
        style.setFont(font);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    private XSSFCellStyle createSubtitleStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setFontName(FONT_FAMILY);
        font.setFontHeightInPoints((short) 11);
        font.setItalic(true);
        style.setFont(font);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    private XSSFCellStyle createUnitStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setFontName(FONT_FAMILY);
        font.setFontHeightInPoints((short) 10);
        font.setItalic(true);
        style.setFont(font);
        style.setAlignment(HorizontalAlignment.RIGHT);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    private XSSFCellStyle createHeaderStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setFontName(FONT_FAMILY);
        font.setFontHeightInPoints((short) 11);
        font.setBold(true);
        font.setColor(IndexedColors.BLACK.getIndex());
        style.setFont(font);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setWrapText(true);
        setBorders(style);
        return style;
    }

    private XSSFCellStyle createSubHeaderStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setFontName(FONT_FAMILY);
        font.setFontHeightInPoints((short) 10);
        font.setBold(true);
        font.setColor(IndexedColors.BLACK.getIndex());
        style.setFont(font);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        setBorders(style);
        return style;
    }

    private XSSFCellStyle createLevel1Style(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setFontName(FONT_FAMILY);
        font.setFontHeightInPoints((short) 11);
        font.setBold(true);
        style.setFont(font);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        setBorders(style);
        return style;
    }

    private XSSFCellStyle createLevel1AmountStyle(XSSFWorkbook workbook, XSSFCellStyle baseStyle, short format) {
        XSSFCellStyle style = workbook.createCellStyle();
        style.cloneStyleFrom(baseStyle);
        style.setDataFormat(format);
        style.setAlignment(HorizontalAlignment.RIGHT);
        return style;
    }

    private XSSFCellStyle createLevel2GroupStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setFontName(FONT_FAMILY);
        font.setFontHeightInPoints((short) 10);
        font.setBold(true);
        style.setFont(font);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        setBorders(style);
        return style;
    }

    private XSSFCellStyle createLevel2GroupAmountStyle(XSSFWorkbook workbook, XSSFCellStyle baseStyle, short format) {
        XSSFCellStyle style = workbook.createCellStyle();
        style.cloneStyleFrom(baseStyle);
        style.setDataFormat(format);
        style.setAlignment(HorizontalAlignment.RIGHT);
        return style;
    }

    private XSSFCellStyle createDataStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setFontName(FONT_FAMILY);
        font.setFontHeightInPoints((short) 10);
        style.setFont(font);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        setBorders(style);
        return style;
    }

    private XSSFCellStyle createDataAmountStyle(XSSFWorkbook workbook, XSSFCellStyle baseStyle, short format) {
        XSSFCellStyle style = workbook.createCellStyle();
        style.cloneStyleFrom(baseStyle);
        style.setDataFormat(format);
        style.setAlignment(HorizontalAlignment.RIGHT);
        return style;
    }

    private XSSFCellStyle createDataCenterStyle(XSSFWorkbook workbook, XSSFCellStyle baseStyle) {
        XSSFCellStyle style = workbook.createCellStyle();
        style.cloneStyleFrom(baseStyle);
        style.setAlignment(HorizontalAlignment.CENTER);
        return style;
    }

    private XSSFCellStyle createSignDateStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setFontName(FONT_FAMILY);
        font.setFontHeightInPoints((short) 11);
        font.setItalic(true);
        style.setFont(font);
        style.setAlignment(HorizontalAlignment.RIGHT);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    private XSSFCellStyle createSignTitleStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setFontName(FONT_FAMILY);
        font.setFontHeightInPoints((short) 11);
        font.setBold(true);
        style.setFont(font);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    private XSSFCellStyle createSignNoteStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setFontName(FONT_FAMILY);
        font.setFontHeightInPoints((short) 10);
        font.setItalic(true);
        style.setFont(font);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    private void setBorders(XSSFCellStyle style) {
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
    }
}
