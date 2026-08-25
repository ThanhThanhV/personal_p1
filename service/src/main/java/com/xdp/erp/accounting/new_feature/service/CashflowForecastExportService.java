package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.new_feature.constant.ApplicationConstant;
import com.xdp.erp.accounting.new_feature.dto.*;
import com.xdp.lib.exceptions.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CashflowForecastExportService {

    private final CashflowForecastService forecastService;
    private final ObjectMapper objectMapper;
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    public ResponseEntity<?> exportForecastExcel(Long cid, String uid, MultipartFile file, String jsonData) {
        ExportForecastReq req = convertJsonToRequest(jsonData);
        List<CashflowForecastHeaderDTO> forecastList = new ArrayList<>();

        // 1. Thu thập danh sách Bảng dự báo theo mảng IDs hoặc single id
        if (req != null && !CollectionUtils.isEmpty(req.getIds())) {
            for (Long id : req.getIds()) {
                addForecastById(cid, id, forecastList);
            }
        } else if (req != null && req.getId() != null) {
            addForecastById(cid, req.getId(), forecastList);
        }
        // 2. Thu thập danh sách theo mảng forecastPeriods hoặc single period
        else if (req != null && !CollectionUtils.isEmpty(req.getForecastPeriods())) {
            for (String period : req.getForecastPeriods()) {
                addForecastByPeriod(cid, period, forecastList);
            }
        } else if (req != null && StringUtils.hasText(req.getPeriod())) {
            addForecastByPeriod(cid, req.getPeriod(), forecastList);
        }

        if (forecastList.isEmpty()) {
            throw new BusinessException(ApplicationConstant.CASHFLOW_FORECAST_EXPORT_NOT_FOUND_DATA);
        }

        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            // Shared Styles & Formats
            DataFormat dataFormat = workbook.createDataFormat();
            short currencyFormat = dataFormat.getFormat("#,##0");
            short dateFormat = dataFormat.getFormat("dd/mm/yyyy");

            XSSFCellStyle titleStyle = createTitleStyle(workbook);
            XSSFCellStyle subtitleStyle = createSubtitleStyle(workbook);
            XSSFCellStyle infoLabelStyle = createInfoLabelStyle(workbook);
            XSSFCellStyle infoValueStyle = createInfoValueStyle(workbook, currencyFormat);
            XSSFCellStyle headerStyle = createHeaderStyle(workbook);
            XSSFCellStyle level1Style = createLevel1Style(workbook);
            XSSFCellStyle level1AmountStyle = createLevel1AmountStyle(workbook, level1Style, currencyFormat);
            XSSFCellStyle dataStyle = createDataStyle(workbook);
            XSSFCellStyle dataAmountStyle = createDataAmountStyle(workbook, dataStyle, currencyFormat);
            XSSFCellStyle dataCenterStyle = createDataCenterStyle(workbook, dataStyle);

            boolean isSingle = (forecastList.size() == 1);

            // Render Sheet cho từng Bảng dự báo trong danh sách
            for (CashflowForecastHeaderDTO forecast : forecastList) {
                String safePeriod = forecast.getForecastPeriod() != null ? forecast.getForecastPeriod().replace("/", "_") : String.valueOf(forecast.getId());
                
                String summarySheetName = isSingle ? "Tổng hợp Dự báo" : "Tổng hợp_" + safePeriod;
                String detailSheetName = isSingle ? "Chi tiết Chứng từ" : "Chi tiết_" + safePeriod;

                // Cắt bớt nếu tên sheet vượt quá giới hạn 31 ký tự của Excel
                if (summarySheetName.length() > 31) summarySheetName = summarySheetName.substring(0, 31);
                if (detailSheetName.length() > 31) detailSheetName = detailSheetName.substring(0, 31);

                // --- 1. RENDER SHEET TỔNG HỢP ---
                Sheet sheet1 = workbook.createSheet(summarySheetName);
                sheet1.setDisplayGridlines(true);

                renderSummarySheet(sheet1, forecast, titleStyle, subtitleStyle, infoLabelStyle, infoValueStyle,
                        headerStyle, level1Style, level1AmountStyle, dataStyle, dataAmountStyle, dataCenterStyle);

                // --- 2. RENDER SHEET CHI TIẾT CHỨNG TỪ ---
                Sheet sheet2 = workbook.createSheet(detailSheetName);
                sheet2.setDisplayGridlines(true);

                renderDetailBreakdownSheet(sheet2, forecast, titleStyle, subtitleStyle, headerStyle,
                        dataStyle, dataAmountStyle, dataCenterStyle, dateFormat);
            }

            workbook.write(out);
            byte[] excelBytes = out.toByteArray();
            ByteArrayResource resource = new ByteArrayResource(excelBytes);
            String filename = "Bang_Du_Bao_Dong_Tien.xlsx";

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename)
                    .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(resource);

        } catch (Exception ex) {
            log.error("Error generating Excel forecast report: {}", ex.getMessage(), ex);
            throw new BusinessException(ApplicationConstant.CASHFLOW_FORECAST_EXPORT_ERROR);
        }
    }

    private void addForecastById(Long cid, Long id, List<CashflowForecastHeaderDTO> forecastList) {
        try {
            CashflowForecastHeaderDTO forecast = forecastService.getById(cid, id);
            if (forecast != null) {
                forecastList.add(forecast);
            }
        } catch (Exception ex) {
            log.warn("Not found forecast ID: {}", id);
        }
    }

    private void addForecastByPeriod(Long cid, String period, List<CashflowForecastHeaderDTO> forecastList) {
        if (StringUtils.hasText(period)) {
            try {
                CashflowForecastHeaderDTO forecast = forecastService.getByPeriod(cid, period.trim());
                if (forecast != null) {
                    forecastList.add(forecast);
                }
            } catch (Exception ex) {
                log.warn("Not found forecast for period {}: {}", period, ex.getMessage());
            }
        }
    }

    private ExportForecastReq convertJsonToRequest(String jsonData) {
        if (!StringUtils.hasText(jsonData)) {
            return new ExportForecastReq();
        }
        try {
            return objectMapper.readValue(jsonData, ExportForecastReq.class);
        } catch (Exception e) {
            log.error("Error convert jsonData to ExportForecastReq: {}", e.getMessage());
            throw new BusinessException(ApplicationConstant.CASHFLOW_FORECAST_EXPORT_ERROR);
        }
    }

    private void renderSummarySheet(
            Sheet sheet, CashflowForecastHeaderDTO forecast,
            XSSFCellStyle titleStyle, XSSFCellStyle subtitleStyle,
            XSSFCellStyle infoLabelStyle, XSSFCellStyle infoValueStyle,
            XSSFCellStyle headerStyle, XSSFCellStyle level1Style, XSSFCellStyle level1AmountStyle,
            XSSFCellStyle dataStyle, XSSFCellStyle dataAmountStyle, XSSFCellStyle dataCenterStyle) {

        int rowIdx = 0;

        // Title
        Row titleRow = sheet.createRow(rowIdx++);
        titleRow.setHeightInPoints(28);
        Cell titleCell = titleRow.createCell(0);
        titleCell.setCellValue("KẾ HOẠCH DỰ BÁO DÒNG TIỀN THEO KỲ");
        titleCell.setCellStyle(titleStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowIdx - 1, rowIdx - 1, 0, 5));

        // Subtitle (Kỳ dự báo)
        Row subRow = sheet.createRow(rowIdx++);
        subRow.setHeightInPoints(20);
        Cell subCell = subRow.createCell(0);
        subCell.setCellValue("Kỳ: " + (forecast.getForecastPeriod() != null ? forecast.getForecastPeriod() : "N/A") +
                "  |  Loại kỳ: " + (forecast.getPeriodType() != null ? forecast.getPeriodType() : "MONTH"));
        subCell.setCellStyle(subtitleStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowIdx - 1, rowIdx - 1, 0, 5));

        rowIdx++; // Empty line

        // Metadata block (Tiền đầu kỳ, Dòng tiền thuần, Tiền cuối kỳ)
        Row info1 = sheet.createRow(rowIdx++);
        createCell(info1, 0, "Tiền & Tương đương tiền Đầu kỳ:", infoLabelStyle);
        createCell(info1, 1, forecast.getOpeningBalance() != null ? forecast.getOpeningBalance().doubleValue() : 0.0, infoValueStyle);

        Row info2 = sheet.createRow(rowIdx++);
        createCell(info2, 0, "Dòng tiền thuần trong kỳ (Net):", infoLabelStyle);
        createCell(info2, 1, forecast.getNetCashflow() != null ? forecast.getNetCashflow().doubleValue() : 0.0, infoValueStyle);

        Row info3 = sheet.createRow(rowIdx++);
        createCell(info3, 0, "Tiền & Tương đương tiền Cuối kỳ:", infoLabelStyle);
        createCell(info3, 1, forecast.getClosingBalance() != null ? forecast.getClosingBalance().doubleValue() : 0.0, infoValueStyle);

        rowIdx++; // Empty line

        // Table Header
        Row tableHeader = sheet.createRow(rowIdx++);
        tableHeader.setHeightInPoints(25);
        createCell(tableHeader, 0, "STT", headerStyle);
        createCell(tableHeader, 1, "Mã Loại Dòng tiền", headerStyle);
        createCell(tableHeader, 2, "Tên Loại Dòng tiền", headerStyle);
        createCell(tableHeader, 3, "Nhóm", headerStyle);
        createCell(tableHeader, 4, "Tính chất", headerStyle);
        createCell(tableHeader, 5, "Số tiền Dự báo (VNĐ)", headerStyle);

        // Table Body
        int stt = 1;
        List<CashflowForecastDetailDTO> details = forecast.getDetails() != null ? forecast.getDetails() : new ArrayList<>();
        for (CashflowForecastDetailDTO item : details) {
            Row row = sheet.createRow(rowIdx++);
            row.setHeightInPoints(20);

            boolean isBold = (item.getIsBold() != null && item.getIsBold() == 1);
            XSSFCellStyle rowStyle = isBold ? level1Style : dataStyle;
            XSSFCellStyle amtStyle = isBold ? level1AmountStyle : dataAmountStyle;

            createCell(row, 0, String.valueOf(stt++), dataCenterStyle);
            createCell(row, 1, item.getCashflowTypeCode() != null ? item.getCashflowTypeCode() : "", rowStyle);
            createCell(row, 2, item.getCashflowTypeName() != null ? item.getCashflowTypeName() : "", rowStyle);
            createCell(row, 3, item.getCashflowTypeGroupName() != null ? item.getCashflowTypeGroupName() : (item.getCashflowTypeGroup() != null ? item.getCashflowTypeGroup() : ""), dataCenterStyle);
            createCell(row, 4, item.getNatureName() != null ? item.getNatureName() : (item.getNature() != null ? item.getNature() : ""), dataCenterStyle);
            createCell(row, 5, item.getForecastAmount() != null ? item.getForecastAmount().doubleValue() : 0.0, amtStyle);
        }

        // Auto-fit columns
        sheet.setColumnWidth(0, 8 * 256);
        sheet.setColumnWidth(1, 18 * 256);
        sheet.setColumnWidth(2, 45 * 256);
        sheet.setColumnWidth(3, 18 * 256);
        sheet.setColumnWidth(4, 15 * 256);
        sheet.setColumnWidth(5, 25 * 256);
    }

    private void renderDetailBreakdownSheet(
            Sheet sheet, CashflowForecastHeaderDTO forecast,
            XSSFCellStyle titleStyle, XSSFCellStyle subtitleStyle, XSSFCellStyle headerStyle,
            XSSFCellStyle dataStyle, XSSFCellStyle dataAmountStyle, XSSFCellStyle dataCenterStyle, short dateFormat) {

        int rowIdx = 0;

        // Title
        Row titleRow = sheet.createRow(rowIdx++);
        titleRow.setHeightInPoints(28);
        Cell titleCell = titleRow.createCell(0);
        titleCell.setCellValue("CHI TIẾT CHỨNG TỪ & HÓA ĐƠN NGUỒN DỰ BÁO");
        titleCell.setCellStyle(titleStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowIdx - 1, rowIdx - 1, 0, 8));

        // Subtitle
        Row subRow = sheet.createRow(rowIdx++);
        subRow.setHeightInPoints(20);
        Cell subCell = subRow.createCell(0);
        subCell.setCellValue("Kỳ: " + (forecast.getForecastPeriod() != null ? forecast.getForecastPeriod() : "N/A"));
        subCell.setCellStyle(subtitleStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowIdx - 1, rowIdx - 1, 0, 8));

        rowIdx++; // Empty line

        // Table Header
        Row tableHeader = sheet.createRow(rowIdx++);
        tableHeader.setHeightInPoints(25);
        createCell(tableHeader, 0, "STT", headerStyle);
        createCell(tableHeader, 1, "Mã Loại Dòng tiền", headerStyle);
        createCell(tableHeader, 2, "Tên Loại Dòng tiền", headerStyle);
        createCell(tableHeader, 3, "Ngày Dự báo", headerStyle);
        createCell(tableHeader, 4, "Số Chứng từ / HĐ", headerStyle);
        createCell(tableHeader, 5, "Mã Đơn / HĐ Gốc", headerStyle);
        createCell(tableHeader, 6, "Nguồn", headerStyle);
        createCell(tableHeader, 7, "Số tiền (VNĐ)", headerStyle);
        createCell(tableHeader, 8, "Diễn giải / Ghi chú", headerStyle);

        // Lấy tất cả items từ các details
        List<CashflowForecastItemDTO> allItems = forecastService.getDetails(forecast.getId());

        int stt = 1;
        for (CashflowForecastItemDTO item : allItems) {
            Row row = sheet.createRow(rowIdx++);
            row.setHeightInPoints(20);

            createCell(row, 0, String.valueOf(stt++), dataCenterStyle);
            createCell(row, 1, item.getCashflowTypeCode() != null ? item.getCashflowTypeCode() : "", dataStyle);
            createCell(row, 2, item.getCashflowTypeName() != null ? item.getCashflowTypeName() : "", dataStyle);
            createCell(row, 3, item.getForecastDate() != null ? DATE_FORMATTER.format(item.getForecastDate()) : "", dataCenterStyle);
            createCell(row, 4, item.getDocumentNo() != null ? item.getDocumentNo() : "", dataStyle);
            createCell(row, 5, item.getRefDocumentId() != null ? item.getRefDocumentId() : "", dataStyle);
            createCell(row, 6, item.getSource() != null ? item.getSource() : "", dataCenterStyle);
            createCell(row, 7, item.getAmount() != null ? item.getAmount().doubleValue() : 0.0, dataAmountStyle);
            createCell(row, 8, item.getDescription() != null ? item.getDescription() : "", dataStyle);
        }

        // Auto-fit columns
        sheet.setColumnWidth(0, 8 * 256);
        sheet.setColumnWidth(1, 15 * 256);
        sheet.setColumnWidth(2, 30 * 256);
        sheet.setColumnWidth(3, 14 * 256);
        sheet.setColumnWidth(4, 20 * 256);
        sheet.setColumnWidth(5, 20 * 256);
        sheet.setColumnWidth(6, 12 * 256);
        sheet.setColumnWidth(7, 22 * 256);
        sheet.setColumnWidth(8, 40 * 256);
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

    private XSSFCellStyle createTitleStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 16);
        font.setColor(IndexedColors.DARK_BLUE.getIndex());
        style.setFont(font);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    private XSSFCellStyle createSubtitleStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setItalic(true);
        font.setFontHeightInPoints((short) 11);
        style.setFont(font);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    private XSSFCellStyle createInfoLabelStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 11);
        style.setFont(font);
        return style;
    }

    private XSSFCellStyle createInfoValueStyle(XSSFWorkbook workbook, short format) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 11);
        style.setFont(font);
        style.setDataFormat(format);
        style.setAlignment(HorizontalAlignment.LEFT);
        return style;
    }

    private XSSFCellStyle createHeaderStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 11);
        font.setColor(IndexedColors.WHITE.getIndex());
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        setBorders(style);
        return style;
    }

    private XSSFCellStyle createLevel1Style(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 11);
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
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

    private XSSFCellStyle createDataStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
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

    private void setBorders(XSSFCellStyle style) {
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
    }
}
