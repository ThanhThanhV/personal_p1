package com.xdp.erp.accounting.utils;

// ReportExcelExporter.java
import com.xdp.erp.accounting.request.ReportExportRequest;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.Objects;

public class ReportExcelExporter {

    // Cột: STT | Mã NCC | Tên NCC | (Số dư đầu kỳ: Nợ,Có) | (Phát sinh: Nợ,Có) | (Số dư cuối kỳ: Nợ,Có)
    private static final int COL_STT = 0;
    private static final int COL_VENDOR_CODE = 1;
    private static final int COL_VENDOR_NAME = 2;
    private static final int COL_OPEN_DEBIT = 3;
    private static final int COL_OPEN_CREDIT = 4;
    private static final int COL_PERIOD_DEBIT = 5;
    private static final int COL_PERIOD_CREDIT = 6;
    private static final int COL_END_DEBIT = 7;
    private static final int COL_END_CREDIT = 8;

    public byte[] export(ReportExportRequest req) throws Exception {
        try (Workbook wb = new XSSFWorkbook();
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {

            Sheet sheet = wb.createSheet("Report");

            Styles styles = new Styles(wb);

            int r = 0;

            // Title
            Row titleRow = sheet.createRow(r++);
            titleRow.setHeightInPoints(22);
            Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue(nullToEmpty(req.reportTitle));
            titleCell.setCellStyle(styles.title);
            sheet.addMergedRegion(new CellRangeAddress(titleRow.getRowNum(), titleRow.getRowNum(), 0, COL_END_CREDIT));

            // Subtitle (date range)
            Row subRow = sheet.createRow(r++);
            Cell subCell = subRow.createCell(0);
            subCell.setCellValue(buildRange(req.fromDate, req.toDate));
            subCell.setCellStyle(styles.subTitle);
            sheet.addMergedRegion(new CellRangeAddress(subRow.getRowNum(), subRow.getRowNum(), 0, COL_END_CREDIT));

            Row infoRow1 = sheet.createRow(r++);
            Cell infoCell1 = infoRow1.createCell(0);
            infoCell1.setCellValue("Đơn vị báo cáo: " + nullToEmpty(req.reportUnit));
            infoCell1.setCellStyle(styles.metaLeft);
            sheet.addMergedRegion(new CellRangeAddress(infoRow1.getRowNum(), infoRow1.getRowNum(), 0, COL_END_CREDIT));

            Row infoRow2 = sheet.createRow(r++);
            Cell infoCell2 = infoRow2.createCell(0);
            infoCell2.setCellValue("Địa chỉ: " + nullToEmpty(req.address));
            infoCell2.setCellStyle(styles.metaLeft);
            sheet.addMergedRegion(new CellRangeAddress(infoRow2.getRowNum(), infoRow2.getRowNum(), 0, COL_END_CREDIT));

            r++; // blank line

            // Header (2 rows)
            int headerTop = r;
            Row h1 = sheet.createRow(r++);
            Row h2 = sheet.createRow(r++);

            // Set header heights
            h1.setHeightInPoints(18);
            h2.setHeightInPoints(18);

            // Static merged headers
            createMergedHeader(sheet, h1, h2, COL_STT, "STT", styles.header);
            createMergedHeader(sheet, h1, h2, COL_VENDOR_CODE, "Mã nhà cung cấp", styles.header);
            createMergedHeader(sheet, h1, h2, COL_VENDOR_NAME, "Tên nhà cung cấp", styles.header);

            // Group headers
            createGroupHeader(sheet, h1, h2, COL_OPEN_DEBIT, COL_OPEN_CREDIT, "Số dư đầu kỳ", styles.header);
            createGroupHeader(sheet, h1, h2, COL_PERIOD_DEBIT, COL_PERIOD_CREDIT, "Số phát sinh trong kỳ", styles.header);
            createGroupHeader(sheet, h1, h2, COL_END_DEBIT, COL_END_CREDIT, "Số dư cuối kỳ", styles.header);

            // Sub headers Nợ/Có
            setHeaderCell(h2, COL_OPEN_DEBIT, "Nợ", styles.header);
            setHeaderCell(h2, COL_OPEN_CREDIT, "Có", styles.header);
            setHeaderCell(h2, COL_PERIOD_DEBIT, "Nợ", styles.header);
            setHeaderCell(h2, COL_PERIOD_CREDIT, "Có", styles.header);
            setHeaderCell(h2, COL_END_DEBIT, "Nợ", styles.header);
            setHeaderCell(h2, COL_END_CREDIT, "Có", styles.header);

            // Apply header style to blanks too (for borders)
            for (int c = 0; c <= COL_END_CREDIT; c++) {
                if (h1.getCell(c) == null) h1.createCell(c).setCellStyle(styles.header);
                if (h2.getCell(c) == null) h2.createCell(c).setCellStyle(styles.header);
            }

            // Freeze below header
            sheet.createFreezePane(0, r);

            // Data
            if (req.groups != null) {
                for (ReportExportRequest.Group g : req.groups) {
                    // Group row "Tài khoản: ..."
                    Row groupRow = sheet.createRow(r++);
                    groupRow.setHeightInPoints(18);

                    Cell gCell = groupRow.createCell(0);
                    gCell.setCellValue("Tài khoản: " + nullToEmpty(g.accountCode) + " - " + nullToEmpty(g.accountName));
                    gCell.setCellStyle(styles.groupRow);
                    sheet.addMergedRegion(new CellRangeAddress(groupRow.getRowNum(), groupRow.getRowNum(), 0, COL_END_CREDIT));

                    // Detail rows
                    if (g.rows != null) {
                        for (ReportExportRequest.Row d : g.rows) {
                            Row row = sheet.createRow(r++);
                            writeDetailRow(row, d, styles);
                        }
                    }

                    // Total row
                    Row totalRow = sheet.createRow(r++);
                    writeTotalRow(totalRow, g.total, styles);

                    r++; // blank line between groups
                }
            }

            // Column widths
            sheet.setColumnWidth(COL_STT, 6 * 256);
            sheet.setColumnWidth(COL_VENDOR_CODE, 16 * 256);
            sheet.setColumnWidth(COL_VENDOR_NAME, 34 * 256);
            for (int c = COL_OPEN_DEBIT; c <= COL_END_CREDIT; c++) {
                sheet.setColumnWidth(c, 18 * 256);
            }

            // Print setup (optional nice)
            sheet.setFitToPage(true);
            PrintSetup ps = sheet.getPrintSetup();
            ps.setLandscape(true);
            ps.setFitWidth((short) 1);
            ps.setFitHeight((short) 0);

            wb.write(bos);
            return bos.toByteArray();
        }
    }

    private void writeDetailRow(Row row, ReportExportRequest.Row d, Styles styles) {
        setText(row, COL_STT, d.stt == null ? "" : String.valueOf(d.stt), styles.cellCenter);
        setText(row, COL_VENDOR_CODE, nullToEmpty(d.vendorCode), styles.cellLeft);
        setText(row, COL_VENDOR_NAME, nullToEmpty(d.vendorName), styles.cellLeft);

        setMoney(row, COL_OPEN_DEBIT, d.openingDebit, styles.money);
        setMoney(row, COL_OPEN_CREDIT, d.openingCredit, styles.money);

        setMoney(row, COL_PERIOD_DEBIT, d.periodDebit, styles.money);
        setMoney(row, COL_PERIOD_CREDIT, d.periodCredit, styles.money);

        setMoney(row, COL_END_DEBIT, d.endingDebit, styles.money);
        setMoney(row, COL_END_CREDIT, d.endingCredit, styles.money);
    }

    private void writeTotalRow(Row row, ReportExportRequest.Totals t, Styles styles) {
        // Merge "Tổng cộng" across first 3 columns
        Cell c0 = row.createCell(0);
        c0.setCellValue("Tổng cộng");
        c0.setCellStyle(styles.totalLabel);

        // style other merged cells as well for border
        for (int c = 1; c <= 2; c++) {
            Cell cc = row.createCell(c);
            cc.setCellStyle(styles.totalLabel);
        }
        row.getSheet().addMergedRegion(new CellRangeAddress(row.getRowNum(), row.getRowNum(), 0, 2));

        setMoney(row, COL_OPEN_DEBIT, t == null ? null : t.openingDebit, styles.totalMoney);
        setMoney(row, COL_OPEN_CREDIT, t == null ? null : t.openingCredit, styles.totalMoney);

        setMoney(row, COL_PERIOD_DEBIT, t == null ? null : t.periodDebit, styles.totalMoney);
        setMoney(row, COL_PERIOD_CREDIT, t == null ? null : t.periodCredit, styles.totalMoney);

        setMoney(row, COL_END_DEBIT, t == null ? null : t.endingDebit, styles.totalMoney);
        setMoney(row, COL_END_CREDIT, t == null ? null : t.endingCredit, styles.totalMoney);
    }

    private void createMergedHeader(Sheet sheet, Row h1, Row h2, int col, String text, CellStyle style) {
        setHeaderCell(h1, col, text, style);
        setHeaderCell(h2, col, "", style);
        sheet.addMergedRegion(new CellRangeAddress(h1.getRowNum(), h2.getRowNum(), col, col));
    }

    private void createGroupHeader(Sheet sheet, Row h1, Row h2, int startCol, int endCol, String text, CellStyle style) {
        setHeaderCell(h1, startCol, text, style);
        // fill cells in the merged region for border consistency
        for (int c = startCol + 1; c <= endCol; c++) {
            setHeaderCell(h1, c, "", style);
        }
        sheet.addMergedRegion(new CellRangeAddress(h1.getRowNum(), h1.getRowNum(), startCol, endCol));
        // h2 cells ("Nợ/Có") will be set later
    }

    private void setHeaderCell(Row row, int col, String text, CellStyle style) {
        Cell cell = row.getCell(col);
        if (cell == null) cell = row.createCell(col);
        cell.setCellValue(text);
        cell.setCellStyle(style);
    }

    private void setText(Row row, int col, String text, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(text);
        cell.setCellStyle(style);
    }

    private void setMoney(Row row, int col, BigDecimal value, CellStyle style) {
        Cell cell = row.createCell(col);
        if (value == null || isZero(value)) {
            // giống nhiều report: để trống nếu 0
            cell.setBlank();
        } else {
            cell.setCellValue(value.doubleValue());
        }
        cell.setCellStyle(style);
    }

    private boolean isZero(BigDecimal v) {
        return v.compareTo(BigDecimal.ZERO) == 0;
    }

    private String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    private String buildRange(String from, String to) {
        if (Objects.toString(from, "").isBlank() && Objects.toString(to, "").isBlank()) return "";
        if (Objects.toString(from, "").isBlank()) return "Đến ngày: " + to;
        if (Objects.toString(to, "").isBlank()) return "Từ ngày: " + from;
        return "Từ ngày: " + from + "  -  Đến ngày: " + to;
    }

    // ---------- Styles ----------
    private static class Styles {
        final CellStyle title;
        final CellStyle subTitle;
        final CellStyle header;

        final CellStyle groupRow;

        final CellStyle cellLeft;
        final CellStyle cellCenter;
        final CellStyle money;

        final CellStyle totalLabel;
        final CellStyle totalMoney;

        final CellStyle metaLeft;

        Styles(Workbook wb) {
            DataFormat df = wb.createDataFormat();

            Font fTitle = wb.createFont();
            fTitle.setBold(true);
            fTitle.setFontHeightInPoints((short) 14);

            Font fSub = wb.createFont();
            fSub.setFontHeightInPoints((short) 10);

            Font fHeader = wb.createFont();
            fHeader.setBold(true);

            Font fGroup = wb.createFont();
            fGroup.setBold(true);

            Font fTotal = wb.createFont();
            fTotal.setBold(true);

            title = wb.createCellStyle();
            //title.setFont(fTitle);
            title.setAlignment(HorizontalAlignment.CENTER);
            title.setVerticalAlignment(VerticalAlignment.CENTER);

            subTitle = wb.createCellStyle();
            //subTitle.setFont(fSub);
            subTitle.setAlignment(HorizontalAlignment.CENTER);
            subTitle.setVerticalAlignment(VerticalAlignment.CENTER);

            header = wb.createCellStyle();
            //header.setFont(fHeader);
            header.setAlignment(HorizontalAlignment.CENTER);
            header.setVerticalAlignment(VerticalAlignment.CENTER);
            header.setWrapText(true);
            setThinBorder(header);

            groupRow = wb.createCellStyle();
            //groupRow.setFont(fGroup);
            groupRow.setAlignment(HorizontalAlignment.LEFT);
            groupRow.setVerticalAlignment(VerticalAlignment.CENTER);
            groupRow.setWrapText(true);

            cellLeft = wb.createCellStyle();
            cellLeft.setAlignment(HorizontalAlignment.LEFT);
            cellLeft.setVerticalAlignment(VerticalAlignment.CENTER);
            setThinBorder(cellLeft);

            cellCenter = wb.createCellStyle();
            cellCenter.setAlignment(HorizontalAlignment.CENTER);
            cellCenter.setVerticalAlignment(VerticalAlignment.CENTER);
            setThinBorder(cellCenter);

            money = wb.createCellStyle();
            money.setAlignment(HorizontalAlignment.RIGHT);
            money.setVerticalAlignment(VerticalAlignment.CENTER);
            money.setDataFormat(df.getFormat("#,##0"));
            setThinBorder(money);

            totalLabel = wb.createCellStyle();
            //totalLabel.setFont(fTotal);
            totalLabel.setAlignment(HorizontalAlignment.LEFT);
            totalLabel.setVerticalAlignment(VerticalAlignment.CENTER);
            setThinBorder(totalLabel);

            totalMoney = wb.createCellStyle();
            totalMoney.cloneStyleFrom(money);
            //totalMoney.setFont(fTotal);

            metaLeft = wb.createCellStyle();
            metaLeft.setAlignment(HorizontalAlignment.LEFT);
            metaLeft.setVerticalAlignment(VerticalAlignment.CENTER);
            // nếu muốn có xuống dòng thì bật
            metaLeft.setWrapText(true);
        }

        private void setThinBorder(CellStyle st) {
            st.setBorderTop(BorderStyle.THIN);
            st.setBorderBottom(BorderStyle.THIN);
            st.setBorderLeft(BorderStyle.THIN);
            st.setBorderRight(BorderStyle.THIN);
        }
    }
}

