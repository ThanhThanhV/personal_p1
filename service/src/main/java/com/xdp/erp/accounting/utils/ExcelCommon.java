package com.xdp.erp.accounting.utils;

import com.xdp.erp.accounting.dto.ImportTransResult;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.lib.exceptions.BusinessException;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public class ExcelCommon {
    public static void autosizeColumn(Sheet sheet, int lastColumn) {
        Workbook workbook = sheet.getWorkbook();

        if (workbook instanceof HSSFWorkbook) {
            HSSFSheet hssfSheet = (HSSFSheet) sheet;
            for (int columnIndex = 0; columnIndex < lastColumn; columnIndex++) {
                hssfSheet.autoSizeColumn(columnIndex);
            }
        } else if (workbook instanceof XSSFWorkbook) {
            XSSFSheet xssfSheet = (XSSFSheet) sheet;
            for (int columnIndex = 0; columnIndex < lastColumn; columnIndex++) {
                xssfSheet.autoSizeColumn(columnIndex);
            }
        } else {
            throw new IllegalArgumentException("Workbook type not supported");
        }
    }
    public static Workbook getWorkbook(String excelFilePath) throws IOException {
        Workbook workbook = null;

        if (excelFilePath.endsWith("xlsx")) {
            workbook = new XSSFWorkbook();
        } else if (excelFilePath.endsWith("xls")) {
            workbook = new HSSFWorkbook();
        } else {
            throw new IllegalArgumentException("The specified file is not Excel file");
        }

        return workbook;
    }

    public static void checkHeader(Sheet sheet, String[] HEADERS){
        if (sheet == null) {
            throw new BusinessException(Constants.ValidationCode.sheet_name_is_wrong);
        }
        for (int col = 0; col < sheet.getRow(0).getPhysicalNumberOfCells(); col++) {
            if (!HEADERS[col].equals(sheet.getRow(0).getCell(col).toString())) {
                throw new BusinessException(errorMessage("header-format-incorrect", sheet.getRow(0).getCell(col).toString(), HEADERS[col]));
            }
        }
    }

    public static String getDataFromCellString(DataFormatter formatter, Cell cell) {
        if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            SimpleDateFormat dateFormat = new SimpleDateFormat(ConstantsAccounting.DATE_IMPORT_FORMAT); // Change the format as needed
            return dateFormat.format(cell.getDateCellValue());
        }
        String data = formatter.formatCellValue(cell).trim();
        return data.length() == 0 ? "" : data;
    }

    public static BigDecimal parseBigDecimal(String strValue) {
        BigDecimal value;
        try {
            value = BigDecimal.valueOf(Double.parseDouble(strValue));
        } catch (Exception e) {
            value = null;
        }
        return value;
    }

    public static Long parseLong(String strValue) {
        Long value;
        try {
            value = Long.parseLong(strValue);
        } catch (Exception e) {
            value = null;
        }
        return value;
    }

    public static Integer parseInteger(String strValue) {
        Integer value;
        try {
            value = Integer.parseInt(strValue);
        } catch (Exception e) {
            value = null;
        }
        return value;
    }

    public static Instant parseStringToDate(String dateString) {
        if (dateString == null || dateString.isEmpty()) {
            return null;
        }
        SimpleDateFormat sdf = new SimpleDateFormat(ConstantsAccounting.DATE_IMPORT_FORMAT);
        try {
            return sdf.parse(dateString).toInstant();
        } catch (ParseException e) {
            e.printStackTrace();
            return null;
        }
    }

    public static boolean hasData(Row row) {
        for (Cell cell : row) {
            if (cell.getCellType() != CellType.BLANK) {
                return true;
            }
        }
        return false;
    }
    public static String setValue(Object value) {
        return value != null ? value.toString() : "";
    }

    public static ResponseEntity<ByteArrayResource> exportTemplateExample(Long cid, String uid, String fileName,
                                                String sheetNameHeader, String[] headerTrans,
                                                String sheetNameDetail, String[] headerDetail) throws IOException {
        Workbook workbook = getWorkbook(fileName);
        createHeaderSheetExample(cid, uid, workbook, sheetNameHeader, headerTrans);
        createHeaderSheetExample(cid, uid, workbook, sheetNameDetail, headerDetail);

        return createOutputFile(workbook, fileName);

    }

    private static void createHeaderSheetExample(Long cid, String uid, Workbook workbook, String sheetName, String[] headers) {
        Sheet headerSheet = workbook.createSheet(sheetName);
        Row headerRow = headerSheet.createRow(0);
        for (int col = 0; col < headers.length; col++) {
            Cell cell = headerRow.createCell(col);
            cell.setCellValue(headers[col]);
        }
        int numberOfColumn = headerSheet.getRow(0).getPhysicalNumberOfCells();
        autosizeColumn(headerSheet , numberOfColumn);
    }

    public static ResponseEntity<ByteArrayResource> createOutputFile(Workbook workbook, String fileName) throws IOException {
        try {
            ByteArrayOutputStream stream = new ByteArrayOutputStream();
            HttpHeaders header = new HttpHeaders();
            header.setContentType(new MediaType("application", "force-download"));
            header.set(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=" + fileName);
            workbook.write(stream);
            return new ResponseEntity<>(new ByteArrayResource(stream.toByteArray()),
                    header, HttpStatus.CREATED);
        } catch (Exception e) {
            throw e;
        }
    }



    public static ResponseEntity<ByteArrayResource> createResultSheet(List<ImportTransResult> transErrors, String sheetName) throws IOException {
        String filename = "TransactionGl_Result.xlsx";
        Workbook workbook = getWorkbook(filename);

        Sheet headerSheet = workbook.createSheet(sheetName);
        Row headerRow = headerSheet.createRow(0);
        Cell cellId = headerRow.createCell(0);
        cellId.setCellValue("Id");
        Cell cell = headerRow.createCell(1);
        cell.setCellValue("Error Message");

        int rowIdx = 1;
        for (ImportTransResult glTransError : transErrors) {
            Row row = headerSheet.createRow(rowIdx++);
            row.createCell(0).setCellValue(setValue(glTransError.getTransId()));
            row.createCell(1).setCellValue(setValue(glTransError.getMessageError()));
        }
        int numberOfColumn = headerSheet.getRow(0).getPhysicalNumberOfCells();
        autosizeColumn(headerSheet , numberOfColumn);

        return createOutputFile(workbook, filename);
    }
}
