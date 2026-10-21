package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.new_feature.constant.ApplicationConstant.ValidationCode;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastDetailDTO;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastHeaderDTO;
import com.xdp.erp.accounting.new_feature.dto.request.CashFlowReportRequest;
import com.xdp.erp.accounting.new_feature.dto.request.CashflowReportFilterReq;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryProfileReportRequest;
import com.xdp.erp.accounting.new_feature.dto.response.*;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastDetailRepo;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHeaderRepo;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.UnitDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.xdp.erp.accounting.new_feature.utils.CashflowCommonUtils;

@Service
@Slf4j
public class CashflowReportExcelExportService {

    private final CashflowReportService reportService;
    private final ObjectMapper objectMapper;
    private final ErpMdModuleService erpMdModuleService;
    private final CashflowForecastHeaderRepo headerRepo;
    private final CashflowForecastDetailRepo detailRepo;

    private static final String FONT_FAMILY = "Times New Roman";
    private final CashflowForecastService cashflowForecastService;

    @Autowired
    public CashflowReportExcelExportService(
            CashflowReportService reportService,
            ObjectMapper objectMapper,
            ErpMdModuleService erpMdModuleService,
            @Autowired(required = false) CashflowForecastHeaderRepo headerRepo,
            @Autowired(required = false) CashflowForecastDetailRepo detailRepo,
            @Autowired(required = false) CashflowForecastService cashflowForecastService
    ) {
        this.reportService = reportService;
        this.objectMapper = objectMapper;
        this.erpMdModuleService = erpMdModuleService;
        this.headerRepo = headerRepo;
        this.detailRepo = detailRepo;
        this.cashflowForecastService = cashflowForecastService;
    }

    public CashflowReportExcelExportService(
            CashflowReportService reportService,
            ObjectMapper objectMapper,
            ErpMdModuleService erpMdModuleService
    ) {
        this(reportService, objectMapper, erpMdModuleService, null, null, null);
    }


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

    public ResponseEntity<?> exportReportExcelV2(
            Long cid,
            String uid,
            MultipartFile file,
            String jsonData) throws Exception {

        CashFlowReportRequest request = convertJsonToRequest(jsonData);

        // 1. Lấy dữ liệu dự báo dòng tiền
        List<CashflowForecastHeaderDTO> data = getExportDataV2(cid, request.getFromDate(), request.getToDate());

        // 2. Sắp xếp các kỳ theo thời gian tăng dần
        data = data.stream()
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(
                        dto -> dto.getForecastPeriod() == null
                                ? null
                                : parseForecastPeriod(dto.getForecastPeriod()),
                        Comparator.nullsLast(Comparator.naturalOrder())
                ))
                .collect(Collectors.toList());

        // 3. Lấy thông tin công ty từ MDM
        String companyName = "";
        String companyAddress = "";
        String currencyName = "VND";

        try {
            Map<String, Object> companyDTO = erpMdModuleService.getCompanyById(cid, uid);

            if (companyDTO != null) {
                if (companyDTO.get("companyName") != null) {
                    companyName = companyDTO.get("companyName").toString();
                }

                if (companyDTO.get("address") != null) {
                    companyAddress = companyDTO.get("address").toString();
                }

                if (companyDTO.get("localCurrencyId") != null) {
                    UnitDTO unitDTO = erpMdModuleService.getUnitById(
                            cid,
                            uid,
                            ((Number) companyDTO.get("localCurrencyId")).longValue()
                    );

                    if (unitDTO != null && StringUtils.hasText(unitDTO.getName())) {
                        currencyName = unitDTO.getName();
                    }
                }
            }
        } catch (Exception ex) {
            log.debug("Get company info for report error: {}", ex.getMessage());
        }

        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

            Sheet sheet = workbook.createSheet("cashflow_forecast");

            // 4. Ghi header tháng, quý và dữ liệu theo logic hiện tại
            writeForecastHeadersByColumn(sheet, data, workbook);

            // 5. Chèn tiêu đề báo cáo lên phía trên dữ liệu
            int titleRowCount = 7;

            if (sheet.getLastRowNum() >= 0) {
                sheet.shiftRows(
                        0,
                        sheet.getLastRowNum(),
                        titleRowCount,
                        true,
                        false
                );
            }

            Row headerRow = sheet.getRow(titleRowCount);
            int totalDataCols = headerRow != null
                    ? Math.max(4, headerRow.getLastCellNum())
                    : Math.max(4, data.size() + 1);

            // header
            writeCashflowReportTitle(
                    sheet,
                    workbook,
                    companyName,
                    companyAddress,
                    currencyName,
                    request,
                    totalDataCols
            );

            // Cố định cột chỉ tiêu và các dòng tiêu đề phía trên header tháng
            sheet.createFreezePane(1, titleRowCount + 1);

            // 6. Xuất file
            workbook.write(outputStream);

            byte[] bytes = outputStream.toByteArray();

            String fileName =
                    "cashflow-forecast-report-" + request.getYear() + ".xlsx";

            return ResponseEntity.ok()
                    .header(
                            HttpHeaders.CONTENT_DISPOSITION,
                            ContentDisposition.attachment()
                                    .filename(fileName, StandardCharsets.UTF_8)
                                    .build()
                                    .toString()
                    )
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .contentLength(bytes.length)
                    .body(bytes);
        }
    }


    private void writeCashflowReportTitle(
            Sheet sheet,
            XSSFWorkbook workbook,
            String companyName,
            String companyAddress,
            String currencyName,
            CashFlowReportRequest request,
            int totalDataCols) {

        int rowIdx = 0;

        // 1. Tạo các style cho khối tiêu đề
        Font normalFont = workbook.createFont();
        normalFont.setFontName("Times New Roman");
        normalFont.setFontHeightInPoints((short) 11);

        Font boldFont = workbook.createFont();
        boldFont.setFontName("Times New Roman");
        boldFont.setFontHeightInPoints((short) 11);
        boldFont.setBold(true);

        Font italicFont = workbook.createFont();
        italicFont.setFontName("Times New Roman");
        italicFont.setFontHeightInPoints((short) 10);
        italicFont.setItalic(true);

        Font titleFont = workbook.createFont();
        titleFont.setFontName("Times New Roman");
        titleFont.setFontHeightInPoints((short) 16);
        titleFont.setBold(true);

        CellStyle metaBoldLeftStyle = workbook.createCellStyle();
        metaBoldLeftStyle.setFont(boldFont);
        metaBoldLeftStyle.setAlignment(HorizontalAlignment.LEFT);
        metaBoldLeftStyle.setVerticalAlignment(VerticalAlignment.CENTER);

        CellStyle metaNormalLeftStyle = workbook.createCellStyle();
        metaNormalLeftStyle.setFont(normalFont);
        metaNormalLeftStyle.setAlignment(HorizontalAlignment.LEFT);
        metaNormalLeftStyle.setVerticalAlignment(VerticalAlignment.CENTER);

        CellStyle metaBoldRightStyle = workbook.createCellStyle();
        metaBoldRightStyle.setFont(boldFont);
        metaBoldRightStyle.setAlignment(HorizontalAlignment.RIGHT);
        metaBoldRightStyle.setVerticalAlignment(VerticalAlignment.CENTER);

        CellStyle metaItalicRightStyle = workbook.createCellStyle();
        metaItalicRightStyle.setFont(italicFont);
        metaItalicRightStyle.setAlignment(HorizontalAlignment.RIGHT);
        metaItalicRightStyle.setVerticalAlignment(VerticalAlignment.CENTER);
        metaItalicRightStyle.setWrapText(true);

        CellStyle titleStyle = workbook.createCellStyle();
        titleStyle.setFont(titleFont);
        titleStyle.setAlignment(HorizontalAlignment.CENTER);
        titleStyle.setVerticalAlignment(VerticalAlignment.CENTER);

        CellStyle subtitleStyle = workbook.createCellStyle();
        subtitleStyle.setFont(normalFont);
        subtitleStyle.setAlignment(HorizontalAlignment.CENTER);
        subtitleStyle.setVerticalAlignment(VerticalAlignment.CENTER);

        CellStyle unitStyle = workbook.createCellStyle();
        unitStyle.setFont(italicFont);
        unitStyle.setAlignment(HorizontalAlignment.RIGHT);
        unitStyle.setVerticalAlignment(VerticalAlignment.CENTER);

        // 2. Xác định vùng cột
        int lastCol = totalDataCols - 1;
        int leftEndCol = Math.min(3, lastCol);
        int rightColStart = Math.max(leftEndCol + 1, totalDataCols - 4);

        // 3. Thông tin doanh nghiệp và thông tư
        Row compRow = sheet.createRow(rowIdx++);
        compRow.setHeightInPoints(20);

        createMergedCell(
                sheet, compRow, 0, leftEndCol,
                "Đơn vị báo cáo: " + companyName,
                metaBoldLeftStyle
        );

        if (rightColStart <= lastCol) {
            createMergedCell(
                    sheet, compRow, rightColStart, lastCol,
                    "Mẫu số B03 – DN",
                    metaBoldRightStyle
            );
        }

        Row addrRow = sheet.createRow(rowIdx++);
        addrRow.setHeightInPoints(20);

        createMergedCell(
                sheet, addrRow, 0, leftEndCol,
                "Địa chỉ: " + companyAddress,
                metaNormalLeftStyle
        );

        if (rightColStart <= lastCol) {
            createMergedCell(
                    sheet, addrRow, rightColStart, lastCol,
                    "(Ban hành theo Thông tư số 200/2014/TT-BTC)",
                    metaItalicRightStyle
            );
        }

        // 4. Dòng trống
        rowIdx++;

        // 5. Tiêu đề chính
        Row titleRow = sheet.createRow(rowIdx++);
        titleRow.setHeightInPoints(30);

        createMergedCell(
                sheet, titleRow, 0, lastCol,
                "BÁO CÁO DỰ BÁO DÒNG TIỀN",
                titleStyle
        );

        // 6. Phụ đề kỳ báo cáo
        Row subRow = sheet.createRow(rowIdx++);
        subRow.setHeightInPoints(24);

        String subText;
        DateTimeFormatter formatter = DateTimeFormatter
                .ofPattern("MM/yyyy")
                .withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

        if (request.getFromDate() != null || request.getToDate() != null) {
            String fromDate = request.getFromDate() != null
                    ? formatter.format(request.getFromDate())
                    : "...";

            String toDate = request.getToDate() != null
                    ? formatter.format(request.getToDate())
                    : "...";

            subText = "Kỳ báo cáo: Từ " + fromDate
                    + " đến " + toDate
                    + " | Dự báo kế hoạch";
        } else {
            subText = "Năm tài chính: " + request.getYear()
                    + " | Dự báo kế hoạch";
        }

        createMergedCell(
                sheet, subRow, 0, lastCol,
                subText,
                subtitleStyle
        );

        // 7. Đơn vị tính
        Row unitRow = sheet.createRow(rowIdx++);
        unitRow.setHeightInPoints(20);

        int unitStartCol = Math.max(0, totalDataCols - 3);

        createMergedCell(
                sheet, unitRow, unitStartCol, lastCol,
                "Đơn vị tính: " + currencyName,
                unitStyle
        );
    }


    private void writeForecastHeadersByColumn(
            Sheet sheet,
            List<CashflowForecastHeaderDTO> data,
            Workbook workbook) {

        if (sheet == null || workbook == null || data == null || data.isEmpty()) {
            return;
        }

        // 1. Tạo style

        // Style tiêu đề cột
        CellStyle headerStyle = workbook.createCellStyle();
        headerStyle.setAlignment(HorizontalAlignment.CENTER);
        headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
        headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        headerStyle.setWrapText(true);
        setCellBorders(headerStyle);

        Font headerFont = workbook.createFont();
        headerFont.setFontName("Times New Roman");
        headerFont.setFontHeightInPoints((short) 11);
        headerFont.setBold(true);
        headerFont.setColor(IndexedColors.BLACK.getIndex());
        headerStyle.setFont(headerFont);

        // Style nhãn thông thường
        CellStyle labelStyle = workbook.createCellStyle();
        labelStyle.setAlignment(HorizontalAlignment.LEFT);
        labelStyle.setVerticalAlignment(VerticalAlignment.CENTER);
        labelStyle.setWrapText(true);
        setCellBorders(labelStyle);

        Font normalFont = workbook.createFont();
        normalFont.setFontName("Times New Roman");
        normalFont.setFontHeightInPoints((short) 11);
        labelStyle.setFont(normalFont);

        // Style số tiền thông thường
        CellStyle amountStyle = workbook.createCellStyle();
        amountStyle.setAlignment(HorizontalAlignment.RIGHT);
        amountStyle.setVerticalAlignment(VerticalAlignment.CENTER);
        amountStyle.setDataFormat(
                workbook.createDataFormat().getFormat("#,##0;[Red](#,##0);-")
        );
        setCellBorders(amountStyle);
        amountStyle.setFont(normalFont);

        // Style nhãn in đậm
        CellStyle boldLabelStyle = workbook.createCellStyle();
        boldLabelStyle.cloneStyleFrom(labelStyle);

        Font boldFont = workbook.createFont();
        boldFont.setFontName("Times New Roman");
        boldFont.setFontHeightInPoints((short) 11);
        boldFont.setBold(true);

        boldLabelStyle.setFont(boldFont);

        // Style số tiền in đậm
        CellStyle boldAmountStyle = workbook.createCellStyle();
        boldAmountStyle.cloneStyleFrom(amountStyle);
        boldAmountStyle.setFont(boldFont);

        // 2. Ghi dòng tiêu đề kỳ

        Row headerRow = sheet.createRow(0);
        headerRow.setHeightInPoints(25);

        Cell titleCell = headerRow.createCell(0);
        titleCell.setCellValue("Chỉ tiêu");
        titleCell.setCellStyle(headerStyle);

        for (int i = 0; i < data.size(); i++) {
            CashflowForecastHeaderDTO header = data.get(i);

            Cell cell = headerRow.createCell(i + 1);
            cell.setCellValue(
                    header.getForecastPeriod() == null
                            ? ""
                            : header.getForecastPeriod());
            cell.setCellStyle(headerStyle);
        }

        // 3. Ghi số dư đầu kỳ

        int rowIndex = writeOpeningBalanceRows(
                sheet,
                1,
                data,
                labelStyle,
                amountStyle,
                boldLabelStyle,
                boldAmountStyle
        );

        // Lưu vị trí kết thúc nhóm số dư đầu kỳ.
        // Các dòng từ 1 đến openingBalanceEndRow - 1 là số dư đầu kỳ.
        int openingBalanceEndRow = rowIndex;

        // 4. Gom detail và sắp xếp theo phân cấp cashflowTypeParentId.

        List<CashflowForecastDetailDTO> sortedDetails =
                buildSortedDetails(data);

        // 5. Tính tổng dòng tiền vào và dòng tiền ra cho từng kỳ.

        BigDecimal[] inflowTotals = new BigDecimal[data.size()];
        BigDecimal[] outflowTotals = new BigDecimal[data.size()];

        Arrays.fill(inflowTotals, BigDecimal.ZERO);
        Arrays.fill(outflowTotals, BigDecimal.ZERO);

        for (CashflowForecastDetailDTO detail : sortedDetails) {

            String nature = detail.getNature();

            if (!"inflow".equalsIgnoreCase(nature)
                    && !"outflow".equalsIgnoreCase(nature)) {
                continue;
            }

            for (int i = 0; i < data.size(); i++) {

                CashflowForecastHeaderDTO header = data.get(i);

                BigDecimal amount = findDetailAmount(
                        header.getDetails(),
                        detail.getCashflowTypeId()
                );

                if (amount == null) {
                    continue;
                }

                if ("inflow".equalsIgnoreCase(nature)) {
                    inflowTotals[i] = inflowTotals[i].add(amount);
                } else {
                    outflowTotals[i] = outflowTotals[i].add(amount);
                }
            }
        }

        // 6. Ghi các tiêu chí.

        String currentNature = null;

        for (CashflowForecastDetailDTO representative : sortedDetails) {

            String nature = representative.getNature();

            boolean isNewGroup = currentNature == null
                    || !currentNature.equalsIgnoreCase(
                    nature == null ? "" : nature);

            if (isNewGroup) {

                currentNature = nature;

                if ("inflow".equalsIgnoreCase(currentNature)) {

                    rowIndex = writeNatureTotalRow(
                            sheet,
                            rowIndex,
                            currentNature,
                            data,
                            inflowTotals,
                            boldLabelStyle,
                            boldAmountStyle
                    );

                } else if ("outflow".equalsIgnoreCase(currentNature)) {

                    rowIndex = writeNatureTotalRow(
                            sheet,
                            rowIndex,
                            currentNature,
                            data,
                            outflowTotals,
                            boldLabelStyle,
                            boldAmountStyle
                    );
                }
            }

            Row row = sheet.createRow(rowIndex++);

            String label = representative.getCashflowTypeName();

            if (label == null || label.isBlank()) {
                label = representative.getCashflowTypeCode();
            }

            if (label == null || label.isBlank()) {
                label = representative.getDescription();
            }

            Cell labelCell = row.createCell(0);
            labelCell.setCellValue(label == null ? "" : label);

            boolean bold = Integer.valueOf(1).equals(representative.getIsBold());

            labelCell.setCellStyle(bold ? boldLabelStyle : labelStyle);

            for (int i = 0; i < data.size(); i++) {

                CashflowForecastHeaderDTO header = data.get(i);

                BigDecimal amount = findDetailAmount(
                        header.getDetails(),
                        representative.getCashflowTypeId()
                );

                Cell amountCell = row.createCell(i + 1);

                if (amount != null) {
                    amountCell.setCellValue(amount.doubleValue());
                } else {
                    amountCell.setBlank();
                }

                amountCell.setCellStyle(bold ? boldAmountStyle : amountStyle
                );
            }
        }

        // 7. Ghi dòng tiền thuần

        int netCashflowRow = rowIndex;

        writeHeaderAmountRow(
                sheet,
                rowIndex++,
                "DÒNG TIỀN TRONG KỲ",
                data,
                CashflowForecastHeaderDTO::getNetCashflow,
                labelStyle,
                amountStyle,
                boldLabelStyle,
                boldAmountStyle,
                true
        );

        // 8. Ghi số dư cuối kỳ

        int closingBalanceRow = rowIndex;

        writeHeaderAmountRow(
                sheet,
                rowIndex,
                "SỐ DƯ CUỐI KỲ",
                data,
                CashflowForecastHeaderDTO::getClosingBalance,
                labelStyle,
                amountStyle,
                boldLabelStyle,
                boldAmountStyle,
                true
        );

        // 9. Bổ sung 4 cột quý bên phải tháng cuối cùng.
        // Số dư đầu quý: lấy số dư đầu kỳ của tháng đầu tiên trong quý.
        // Số dư cuối quý: lấy số dư cuối kỳ của tháng cuối cùng trong quý.
        // Các dòng còn lại: cộng giá trị của các tháng trong quý.

        writeQuarterColumns(
                sheet,
                data,
                headerStyle,
                openingBalanceEndRow,
                netCashflowRow,
                closingBalanceRow
        );

        // 10. Định dạng sheet

        // Cột chỉ tiêu
        sheet.setColumnWidth(0, 45 * 256);

        // Các cột tháng
        for (int i = 1; i <= data.size(); i++) {
            sheet.setColumnWidth(i, 22 * 256);
        }

        // Cột trống phân cách trước các cột quý
        sheet.setColumnWidth(data.size() + 1, 4 * 256);

        // Tăng chiều cao toàn bộ các dòng
        for (int i = 0; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row != null) {
                row.setHeightInPoints(24); // Chiều cao 24 points
            }
        }

        // Cố định 8 dòng đầu, không cố định cột đầu tiên
        sheet.createFreezePane(0, 8);
    }

    private void writeQuarterColumns(
            Sheet sheet,
            List<CashflowForecastHeaderDTO> data,
            CellStyle headerStyle,
            int openingBalanceEndRow,
            int netCashflowRow,
            int closingBalanceRow) {

        if (sheet == null || data == null || data.isEmpty()) {
            return;
        }

        String[] quarterNames = {"Quý I", "Quý II", "Quý III", "Quý IV"};

        // 1. Gom các tháng theo quý.
        List<List<Integer>> quarterMonths = new ArrayList<>();

        for (int i = 0; i < 4; i++) {
            quarterMonths.add(new ArrayList<>());
        }

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM/uuuu");

        for (int i = 0; i < data.size(); i++) {

            String forecastPeriod = data.get(i).getForecastPeriod();

            if (forecastPeriod == null || forecastPeriod.isBlank()) {
                continue;
            }

            try {
                YearMonth yearMonth = YearMonth.parse(forecastPeriod, formatter);
                int quarterIndex = (yearMonth.getMonthValue() - 1) / 3;
                quarterMonths.get(quarterIndex).add(i);

            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("Không thể xác định tháng từ forecastPeriod: " + forecastPeriod, e);
            }
        }

        // 2. Chỉ giữ các quý có tháng dữ liệu.
        List<Integer> existingQuarters = new ArrayList<>();

        for (int q = 0; q < 4; q++) {
            if (!quarterMonths.get(q).isEmpty()) {
                existingQuarters.add(q);
            }
        }

        if (existingQuarters.isEmpty()) {
            return;
        }

        // 3. Chừa một cột trống giữa tháng cuối cùng và quý.
        // Các tháng bắt đầu từ cột 1.
        // Cột tháng cuối cùng: data.size().
        // Cột trống: data.size() + 1.
        // Cột quý đầu tiên: data.size() + 2.
        int quarterStartColumn = data.size() + 2;

        Row headerRow = sheet.getRow(0);

        if (headerRow == null) {
            headerRow = sheet.createRow(0);
        }

        // 4. Ghi header quý.
        for (int i = 0; i < existingQuarters.size(); i++) {
            int quarterIndex = existingQuarters.get(i);
            Cell cell = headerRow.createCell(quarterStartColumn + i);
            cell.setCellValue(quarterNames[quarterIndex]);
            cell.setCellStyle(headerStyle);
        }

        // 5. Ghi giá trị quý cho từng dòng.
        for (int rowIndex = 1;
             rowIndex <= closingBalanceRow;
             rowIndex++) {

            Row row = sheet.getRow(rowIndex);

            if (row == null) {
                continue;
            }

            for (int i = 0; i < existingQuarters.size(); i++) {

                int quarterIndex = existingQuarters.get(i);

                List<Integer> monthIndexes = quarterMonths.get(quarterIndex);

                int quarterColumn = quarterStartColumn + i;

                Cell quarterCell = row.createCell(quarterColumn);

                // Sao chép style từ tháng đầu tiên trong quý.
                int firstMonthColumn = monthIndexes.get(0) + 1;

                Cell firstMonthCell = row.getCell(firstMonthColumn);

                if (firstMonthCell != null) {
                    quarterCell.setCellStyle(firstMonthCell.getCellStyle()
                    );
                }

                // 5.1. Dòng số dư đầu kỳ:
                // Lấy số dư đầu kỳ của tháng đầu tiên trong quý.
                if (rowIndex < openingBalanceEndRow) {

                    copyQuarterBoundaryValue(
                            row,
                            quarterCell,
                            monthIndexes.get(0) + 1
                    );

                    continue;
                }

                // 5.2. Dòng số dư cuối kỳ:
                // Lấy số dư cuối kỳ của tháng cuối cùng trong quý.
                if (rowIndex == closingBalanceRow) {

                    copyQuarterBoundaryValue(
                            row,
                            quarterCell,
                            monthIndexes.get(monthIndexes.size() - 1) + 1
                    );

                    continue;
                }

                // 5.3. Các dòng còn lại:
                // Cộng giá trị của các tháng thuộc quý.
                BigDecimal total = BigDecimal.ZERO;
                boolean hasValue = false;

                for (Integer monthIndex : monthIndexes) {

                    Cell monthCell = row.getCell(monthIndex + 1);

                    if (monthCell == null
                            || monthCell.getCellType() != CellType.NUMERIC) {
                        continue;
                    }

                    total = total.add(
                            BigDecimal.valueOf(
                                    monthCell.getNumericCellValue()
                            )
                    );

                    hasValue = true;
                }

                if (hasValue) {
                    quarterCell.setCellValue(total.doubleValue());
                } else {
                    quarterCell.setBlank();
                }
            }
        }

        // 6. Định dạng cột quý và cột ngăn cách.
        sheet.setColumnWidth(data.size() + 1, 4 * 256);

        for (int i = 0; i < existingQuarters.size(); i++) {
            sheet.setColumnWidth(
                    quarterStartColumn + i,
                    18 * 256
            );
        }
    }

    private void copyQuarterBoundaryValue(
            Row row,
            Cell targetCell,
            int sourceColumn) {

        Cell sourceCell = row.getCell(sourceColumn);

        if (sourceCell == null) {
            targetCell.setBlank();
            return;
        }

        if (sourceCell.getCellType() == CellType.NUMERIC) {
            targetCell.setCellValue(sourceCell.getNumericCellValue());
        } else if (sourceCell.getCellType() == CellType.STRING) {
            targetCell.setCellValue(sourceCell.getStringCellValue());
        } else {
            targetCell.setBlank();
        }

        targetCell.setCellStyle(sourceCell.getCellStyle());
    }



    private List<CashflowForecastDetailDTO> buildSortedDetails(
            List<CashflowForecastHeaderDTO> headers
    ) {
        if (headers == null || headers.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, CashflowForecastDetailDTO> detailMap = new LinkedHashMap<>();

        // Gom các detail, tránh trùng cashflowTypeId giữa các kỳ.
        for (CashflowForecastHeaderDTO header : headers) {
            if (header == null
                    || header.getDetails() == null
                    || header.getDetails().isEmpty()) {
                continue;
            }

            for (CashflowForecastDetailDTO detail : header.getDetails()) {
                if (detail == null || detail.getCashflowTypeId() == null) {
                    continue;
                }

                detailMap.putIfAbsent(
                        detail.getCashflowTypeId(),
                        detail
                );
            }
        }

        // Tách theo nhóm dòng tiền.
        List<CashflowForecastDetailDTO> inflowDetails = new ArrayList<>();
        List<CashflowForecastDetailDTO> outflowDetails = new ArrayList<>();
        List<CashflowForecastDetailDTO> otherDetails = new ArrayList<>();

        for (CashflowForecastDetailDTO detail : detailMap.values()) {
            String nature = detail.getNature();

            if ("inflow".equalsIgnoreCase(nature)) {
                inflowDetails.add(detail);
            } else if ("outflow".equalsIgnoreCase(nature)) {
                outflowDetails.add(detail);
            } else {
                otherDetails.add(detail);
            }
        }

        List<CashflowForecastDetailDTO> result = new ArrayList<>();

        result.addAll(sortDetailsByHierarchy(inflowDetails));
        result.addAll(sortDetailsByHierarchy(outflowDetails));
        result.addAll(sortDetailsByHierarchy(otherDetails));

        return result;
    }

    private List<CashflowForecastDetailDTO> sortDetailsByHierarchy(
            List<CashflowForecastDetailDTO> details
    ) {
        if (details == null || details.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, CashflowForecastDetailDTO> detailMap = new LinkedHashMap<>();

        for (CashflowForecastDetailDTO detail : details) {
            detailMap.putIfAbsent(detail.getCashflowTypeId(), detail);
        }

        Map<Long, List<CashflowForecastDetailDTO>> childrenMap = new HashMap<>();
        List<CashflowForecastDetailDTO> rootDetails = new ArrayList<>();

        for (CashflowForecastDetailDTO detail : detailMap.values()) {
            Long parentId = detail.getCashflowTypeParentId();

            if (parentId == null
                    || !detailMap.containsKey(parentId)
                    || parentId.equals(detail.getCashflowTypeId())) {
                rootDetails.add(detail);
            } else {
                childrenMap.computeIfAbsent(
                        parentId,
                        key -> new ArrayList<>()
                ).add(detail);
            }
        }

        Comparator<CashflowForecastDetailDTO> comparator =
                Comparator.comparing(
                        CashflowForecastDetailDTO::getSort,
                        Comparator.nullsLast(Integer::compareTo)
                );

        rootDetails.sort(comparator);
        childrenMap.values().forEach(children -> children.sort(comparator));

        List<CashflowForecastDetailDTO> result = new ArrayList<>();
        Set<Long> visited = new HashSet<>();

        for (CashflowForecastDetailDTO root : rootDetails) {
            appendDetailHierarchy(root, childrenMap, result, visited);
        }

        // Tránh bỏ sót dữ liệu nếu có vòng lặp hoặc dữ liệu cha con không hợp lệ.
        for (CashflowForecastDetailDTO detail : detailMap.values()) {
            if (!visited.contains(detail.getCashflowTypeId())) {
                appendDetailHierarchy(detail, childrenMap, result, visited);
            }
        }

        return result;
    }

    private void appendDetailHierarchy(
            CashflowForecastDetailDTO detail,
            Map<Long, List<CashflowForecastDetailDTO>> childrenMap,
            List<CashflowForecastDetailDTO> result,
            Set<Long> visited
    ) {
        Long typeId = detail.getCashflowTypeId();

        if (typeId == null || !visited.add(typeId)) {
            return;
        }

        result.add(detail);

        List<CashflowForecastDetailDTO> children = childrenMap.get(typeId);

        if (children == null || children.isEmpty()) {
            return;
        }

        for (CashflowForecastDetailDTO child : children) {
            appendDetailHierarchy(child, childrenMap, result, visited);
        }
    }

    private int writeNatureTotalRow(
            Sheet sheet,
            int rowIndex,
            String nature,
            List<CashflowForecastHeaderDTO> data,
            BigDecimal[] totals,
            CellStyle boldLabelStyle,
            CellStyle boldAmountStyle) {

        Row row = sheet.createRow(rowIndex++);

        String label;

        if ("inflow".equalsIgnoreCase(nature)) {
            label = "DÒNG TIỀN THU";
        } else if ("outflow".equalsIgnoreCase(nature)) {
            label = "DÒNG TIỀN CHI";
        } else {
            label = "DÒNG TIỀN KHÁC";
        }

        Cell labelCell = row.createCell(0);
        labelCell.setCellValue(label);
        labelCell.setCellStyle(boldLabelStyle);

        for (int i = 0; i < data.size(); i++) {

            Cell amountCell = row.createCell(i + 1);
            amountCell.setCellValue(totals[i].doubleValue());
            amountCell.setCellStyle(boldAmountStyle);
        }

        return rowIndex;
    }

    private BigDecimal findDetailAmount(
            List<CashflowForecastDetailDTO> details,
            Long cashflowTypeId) {

        if (details == null || details.isEmpty() || cashflowTypeId == null) {
            return null;
        }

        return details.stream()
                .filter(Objects::nonNull)
                .filter(detail ->
                        cashflowTypeId.equals(detail.getCashflowTypeId()))
                .map(CashflowForecastDetailDTO::getForecastAmount)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    private int writeOpeningBalanceRows(
            Sheet sheet,
            int rowIndex,
            List<CashflowForecastHeaderDTO> data,
            CellStyle labelStyle,
            CellStyle amountStyle,
            CellStyle boldLabelStyle,
            CellStyle boldAmountStyle) {

        writeHeaderAmountRow(
                sheet, rowIndex++, "SỐ DƯ TIỀN ĐẦU KỲ", data,
                CashflowForecastHeaderDTO::getOpeningBalance,
                labelStyle, amountStyle, boldLabelStyle, boldAmountStyle, true
        );

        writeHeaderAmountRow(
                sheet, rowIndex++, "Tiền mặt", data,
                CashflowForecastHeaderDTO::getCashOpeningBalance,
                labelStyle, amountStyle, boldLabelStyle, boldAmountStyle, false
        );

        writeHeaderAmountRow(
                sheet, rowIndex++, "Tiền gửi ngân hàng", data,
                CashflowForecastHeaderDTO::getBankOpeningBalance,
                labelStyle, amountStyle, boldLabelStyle, boldAmountStyle, false
        );

        writeHeaderAmountRow(
                sheet, rowIndex++, "Đầu tư nắm giữ đến ngày đáo hạn", data,
                CashflowForecastHeaderDTO::getInvestmentOpeningBalance,
                labelStyle, amountStyle, boldLabelStyle, boldAmountStyle, false
        );

        return rowIndex;
    }

    private void writeHeaderAmountRow(
            Sheet sheet,
            int rowIndex,
            String label,
            List<CashflowForecastHeaderDTO> data,
            Function<CashflowForecastHeaderDTO, BigDecimal> valueGetter,
            CellStyle labelStyle,
            CellStyle amountStyle,
            CellStyle boldLabelStyle,
            CellStyle boldAmountStyle,
            boolean bold) {

        Row row = sheet.createRow(rowIndex);

        Cell labelCell = row.createCell(0);
        labelCell.setCellValue(label);
        labelCell.setCellStyle(bold ? boldLabelStyle : labelStyle);

        for (int i = 0; i < data.size(); i++) {

            BigDecimal value = valueGetter.apply(data.get(i));

            Cell cell = row.createCell(i + 1);

            if (value != null) {
                cell.setCellValue(value.doubleValue());
            } else {
                cell.setBlank();
            }

            cell.setCellStyle(bold ? boldAmountStyle : amountStyle);
        }
    }

    private void setCellBorders(CellStyle style) {
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
    }

    private YearMonth parseForecastPeriod(String forecastPeriod) {
        return YearMonth.parse(
                forecastPeriod,
                DateTimeFormatter.ofPattern("MM/uuuu")
        );
    }

    public List<CashflowForecastHeaderDTO> getExportDataV2( // TODO
            Long cid,
            Instant fromDate, Instant toDate) {
        return cashflowForecastService.getExportDataV2(cid, fromDate, toDate);
    }

    private CashFlowReportRequest convertJsonToRequest(String jsonData) {
        try {
            ObjectMapper objectMapper = new ObjectMapper();
            JsonNode node = objectMapper.readTree(jsonData);

            CashFlowReportRequest request = new CashFlowReportRequest();

            ZoneId zoneId = ZoneId.of("Asia/Ho_Chi_Minh");
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM/uuuu");

            if (node.hasNonNull("fromDate")) {
                YearMonth month = YearMonth.parse(node.get("fromDate").asText(), formatter);
                request.setFromDate(month.atDay(1).atStartOfDay(zoneId).toInstant());
            }

            if (node.hasNonNull("toDate")) {
                YearMonth month = YearMonth.parse(node.get("toDate").asText(), formatter);

                request.setToDate(month.atEndOfMonth().atTime(LocalTime.MAX).atZone(zoneId).toInstant());
            }

            if (node.hasNonNull("year")) {
                request.setYear(node.get("year").asInt());
            }

            if (node.hasNonNull("exportType")) {
                request.setExportType(node.get("exportType").asText());
            }

            return request;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error converting JSON to CashFlowReportRequest: {}", jsonData, e);
            throw new BusinessException(
                    Constants.ValidationCode.error_convert_json);
        }
    }


}
