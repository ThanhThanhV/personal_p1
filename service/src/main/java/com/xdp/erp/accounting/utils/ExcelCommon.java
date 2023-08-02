package com.xdp.erp.accounting.utils;

import com.xdp.lib.exceptions.BusinessException;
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
import java.util.Date;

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
        for (int col = 0; col < sheet.getRow(0).getPhysicalNumberOfCells(); col++) {
            if (!HEADERS[col].equals(sheet.getRow(0).getCell(col).toString())) {
                throw new BusinessException("Header "+sheet.getRow(0).getCell(col).toString()+" is different with "+HEADERS[col]);
            }
        }
    }

    public static String getDataFromCellString(DataFormatter formatter, Cell cell) {
        if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            SimpleDateFormat dateFormat = new SimpleDateFormat("MM/dd/yyyy"); // Change the format as needed
            return dateFormat.format(cell.getDateCellValue());
        }
        String data = formatter.formatCellValue(cell).trim();
        return data.length() == 0 ? "" : data;
    }

    public static BigDecimal parseBigDecimal(String strValue) {
        BigDecimal value;
        try {
            value = BigDecimal.valueOf(parseLong(strValue));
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

    public static Date parseStringToDate(String dateString) {
        SimpleDateFormat sdf = new SimpleDateFormat("MM/dd/yyyy");
        try {
            return sdf.parse(dateString);
        } catch (ParseException e) {
            e.printStackTrace();
            return null;
        }
    }

    public static String setValue(Object value) {
        return value != null ? value.toString() : "";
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

}
