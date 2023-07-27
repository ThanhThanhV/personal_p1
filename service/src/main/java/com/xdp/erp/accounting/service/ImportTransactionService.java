package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ImportGlTransError;
import com.xdp.erp.accounting.dto.oldMd.GlTransDetailsDTO;
import com.xdp.erp.accounting.dto.oldMd.GlTransHeaderDTO;
import com.xdp.erp.accounting.request.oldMd.CreateGlTransHeader;
import com.xdp.erp.md.share.dto.DocumentTypeDTO;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import lombok.RequiredArgsConstructor;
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
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ImportTransactionService {


    private static final String[] HEADERS_IMPORT_TRANSACTION_HEADERS = {"id", "company_id","approved_by",
            "approved_date","description","doc_date","document_type_id",
            "edit_from_id","exchange_rate","exchange_rate_id", "fiscal_year_id","from_currency_id","func_id","func_type",
            "module_id","period_id","posting_date","posting_type","reference_document", "sale_person_id",
            "sob_id","transaction_stage","transaction_type_id"};

    private static final String[] HEADERS_IMPORT_TRANSACTION_DETAILS = {"id","account_id",
            "description","gl_trans_header_id","local_amount","record_type","transaction_amount","reference_item_id",
            "segment01", "segment02", "segment03", "segment04", "segment05", "segment06",
            "segment07", "segment08", "segment09", "segment10"};

    private static final String HEADER_SHEET_NAME = "gl_trans_header";

    private static final String DETAIL_SHEET_NAME = "gl_trans_detail";

    private final GlTransHeaderService glTransHeaderService;

    private final ErpMdModuleService erpMdModuleService;

    public ResponseEntity<ByteArrayResource> handleImportGlTrans(Long cid, String uid, MultipartFile inputFile) throws IOException {
        List<GlTransHeaderDTO> glTransHeaderDTOS = importTransGL(cid, uid, inputFile);
        List<GlTransDetailsDTO> glTransDetailsDTOS = importTransDetailGl(cid, uid, inputFile);

        List<CreateGlTransHeader> createGlTransHeaders = new ArrayList<>();
        List<DocumentTypeDTO> documentTypeDTOS = erpMdModuleService.getAllDocumentType(cid, uid);

        List<ImportGlTransError> importTransError = new ArrayList<>();
        for (GlTransHeaderDTO glTransHeaderDTO : glTransHeaderDTOS) {
            CreateGlTransHeader createGlTransHeader = MapperUtils.map(glTransHeaderDTO, CreateGlTransHeader.class);
            List<GlTransDetailsDTO> items = glTransDetailsDTOS.stream().filter(dt -> dt.getGlTransHeaderId().equals(glTransHeaderDTO.getId()))
                    .collect(Collectors.toList());
            createGlTransHeader.setItems(items);

            DocumentTypeDTO documentTypeDTO = documentTypeDTOS.stream().filter(dt -> dt.getId().equals(glTransHeaderDTO.getDocumentTypeId()))
                    .findFirst().orElse(new DocumentTypeDTO());
            createGlTransHeader.setInvoiceFormatId(documentTypeDTO.getInvoiceFormatId());
            
            createGlTransHeaders.add(createGlTransHeader);
        }
        for (CreateGlTransHeader createGlTransHeader : createGlTransHeaders) {
            try {
                glTransHeaderService.createGeneralLedger(cid, uid, createGlTransHeader);
            } catch (Exception e) {
                ImportGlTransError importGlTransError = MapperUtils.map(createGlTransHeader, ImportGlTransError.class);
                importGlTransError.setMessageError(e.getMessage());
                importTransError.add(importGlTransError);
            }
        }
        return exportExcelError(importTransError);
    }
    private List<GlTransHeaderDTO> importTransGL(Long cid, String uid, MultipartFile inputFile) throws IOException {
        List<GlTransHeaderDTO> glTransHeaderList = new ArrayList<>();
        InputStream file = inputFile.getInputStream();
        Workbook workbook;
        workbook = new XSSFWorkbook(file);

        Sheet sheet = workbook.getSheet(HEADER_SHEET_NAME);

        checkHeader(sheet, HEADERS_IMPORT_TRANSACTION_HEADERS);
        Iterator<Row> rows = sheet.iterator();
        int rowNumber = 0;
        while (rows.hasNext()) {
            Row currentRow = rows.next();
            if (rowNumber == 0) {
                rowNumber++;
                continue;
            }
            Iterator<Cell> cellInRow = currentRow.iterator();
            //Create new transaction
            GlTransHeaderDTO glTransHeaderDTO = new GlTransHeaderDTO();
            DataFormatter formatter = new DataFormatter();
            while (cellInRow.hasNext()) {
                Cell currentCell = cellInRow.next();
                int cellIdx = currentCell.getColumnIndex();
                String value = getDataFromCellString(formatter, currentCell);
                switch (cellIdx) {
                    case 0:
                        glTransHeaderDTO.setId(parseLong(value));
                        break;
                    case 1:
                        glTransHeaderDTO.setCompanyId(parseLong(value));
                        break;
                    case 2:
                        glTransHeaderDTO.setApprovedBy(value);
                        break;
                    case 3:
                        glTransHeaderDTO.setApprovedDate(parseStringToDate(value));
                        break;
                    case 4:
                        glTransHeaderDTO.setDescription(value);
                        break;
                    case 5:
                        glTransHeaderDTO.setDocDate(parseStringToDate(value));
                        break;
                    case 6:
                        glTransHeaderDTO.setDocumentTypeId(parseLong(value));
                        break;
                    case 7:
                        glTransHeaderDTO.setEditFromId(parseLong(value));
                        break;
                    case 8:
                        glTransHeaderDTO.setExchangeRate(parseBigDecimal(value));
                        break;
                    case 9:
                        glTransHeaderDTO.setExchangeRateId(parseLong(value));
                        break;
                    case 10:
                        glTransHeaderDTO.setFiscalYearId(parseLong(value));
                        break;
                    case 11:
                        glTransHeaderDTO.setFromCurrencyId(parseLong(value));
                        break;
                    case 12:
                        glTransHeaderDTO.setFuncId(parseLong(value));
                        break;
                    case 13:
                        glTransHeaderDTO.setFuncType(parseInteger(value));
                        break;
                    case 14:
                        glTransHeaderDTO.setModuleId(parseLong(value));
                        break;
                    case 15:
                        glTransHeaderDTO.setPeriodId(parseLong(value));
                        break;
                    case 16:
                        glTransHeaderDTO.setPostingDate(parseStringToDate(value));
                        break;
                    case 17:
                        glTransHeaderDTO.setPostingType(parseInteger(value));
                        break;
                    case 18:
                        glTransHeaderDTO.setReferenceDocument(value);
                        break;
                    case 19:
                        glTransHeaderDTO.setSalePersonId(parseLong(value));
                        break;
                    case 20:
                        glTransHeaderDTO.setSobId(parseLong(value));
                        break;
                    case 21:
                        glTransHeaderDTO.setTransactionStage(parseInteger(value));
                        break;
                    case 22:
                        glTransHeaderDTO.setTransactionTypeId(parseLong(value));
                        break;
                    default:
                        break;
                }
            }
            glTransHeaderList.add(glTransHeaderDTO);
        }
        return glTransHeaderList;
    }

    private ResponseEntity<ByteArrayResource> exportExcelError(List<ImportGlTransError> transErrors) throws IOException {
        String filename = "TransactionGl_Result.xlsx";
        Workbook workbook = getWorkbook(filename);
        createHeaderSheet(transErrors, workbook);
        createDetailSheet(transErrors, workbook);

        return createOutputFile(workbook, filename);
    }

    private void createHeaderSheet(List<ImportGlTransError> transErrors, Workbook workbook) {
        Sheet headerSheet = workbook.createSheet(HEADER_SHEET_NAME);
        Row headerRow = headerSheet.createRow(0);
        for (int col = 0; col < HEADERS_IMPORT_TRANSACTION_HEADERS.length; col++) {
            Cell cell = headerRow.createCell(col);
            cell.setCellValue(HEADERS_IMPORT_TRANSACTION_HEADERS[col]);
        }
        Cell cell = headerRow.createCell(HEADERS_IMPORT_TRANSACTION_HEADERS.length);
        cell.setCellValue("Error Message");

        int rowIdx = 1;
        for (ImportGlTransError glTransError : transErrors) {
            Row row = headerSheet.createRow(rowIdx++);
            row.createCell(1).setCellValue(glTransError.getId());
            row.createCell(2).setCellValue(glTransError.getCompanyId());
            row.createCell(3).setCellValue(glTransError.getApprovedBy());
            row.createCell(4).setCellValue(glTransError.getApprovedDate());
            row.createCell(5).setCellValue(glTransError.getDescription());
            row.createCell(6).setCellValue(glTransError.getDocDate());
            row.createCell(7).setCellValue(glTransError.getDocumentTypeId());
            row.createCell(8).setCellValue(glTransError.getEditFromId());
            row.createCell(9).setCellValue(glTransError.getExchangeRate().toString());
            row.createCell(10).setCellValue(glTransError.getExchangeRateId());
            row.createCell(11).setCellValue(glTransError.getFiscalYearId());
            row.createCell(12).setCellValue(glTransError.getFromCurrencyId());
            row.createCell(13).setCellValue(glTransError.getFuncId());
            row.createCell(14).setCellValue(glTransError.getFuncType());
            row.createCell(15).setCellValue(glTransError.getModuleId());
            row.createCell(16).setCellValue(glTransError.getPeriodId());
            row.createCell(17).setCellValue(glTransError.getPostingDate());
            row.createCell(18).setCellValue(glTransError.getPostingType());
            row.createCell(19).setCellValue(glTransError.getReferenceDocument());
            row.createCell(20).setCellValue(glTransError.getSalePersonId());
            row.createCell(21).setCellValue(glTransError.getSobId());
            row.createCell(22).setCellValue(glTransError.getTransactionStage());
            row.createCell(23).setCellValue(glTransError.getTransactionTypeId());
            row.createCell(24).setCellValue(glTransError.getMessageError());
        }
        int numberOfColumn = headerSheet.getRow(0).getPhysicalNumberOfCells();
        autosizeColumn(headerSheet , numberOfColumn);
    }


    private Sheet createDetailSheet(List<ImportGlTransError> transErrors, Workbook workbook) {
        Sheet detailSheet = workbook.createSheet(DETAIL_SHEET_NAME);
        Row headerRow = detailSheet.createRow(0);
        for (int col = 0; col < HEADERS_IMPORT_TRANSACTION_DETAILS.length; col++) {
            Cell cell = headerRow.createCell(col);
            cell.setCellValue(HEADERS_IMPORT_TRANSACTION_DETAILS[col]);
        }
        Cell cell = headerRow.createCell(HEADERS_IMPORT_TRANSACTION_DETAILS.length);
        cell.setCellValue("Error Message");

        int rowIdx = 1;
        for (ImportGlTransError glTransError : transErrors) {
            Row row = detailSheet.createRow(rowIdx++);
            for (GlTransDetailsDTO glTd : glTransError.getItems()) {
                row.createCell(1).setCellValue(glTd.getId());
                row.createCell(2).setCellValue(glTd.getAccountId());
                row.createCell(3).setCellValue(glTd.getDescription());
                row.createCell(4).setCellValue(glTransError.getId());
                row.createCell(5).setCellValue((RichTextString) glTd.getLocalAmount());
                row.createCell(6).setCellValue(glTd.getRecordType());
                row.createCell(7).setCellValue((RichTextString) glTd.getTransactionAmount());
                row.createCell(8).setCellValue(glTd.getReferenceItemId());
            }
        }
        int numberOfColumn = detailSheet.getRow(0).getPhysicalNumberOfCells();
        autosizeColumn(detailSheet , numberOfColumn);
        return detailSheet;
    }

    public ResponseEntity<ByteArrayResource> createOutputFile(Workbook workbook, String fileName) throws IOException {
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

    private List<GlTransDetailsDTO> importTransDetailGl(Long cid, String uid, MultipartFile inputFile) throws IOException {
        List<GlTransDetailsDTO> glTransDetailsDTOS = new ArrayList<>();

        boolean isXls = inputFile.getOriginalFilename().endsWith("xls");
        InputStream file = inputFile.getInputStream();
        Workbook workbook;
        if (isXls) {
            workbook = new HSSFWorkbook(file);
        } else {
            workbook = new XSSFWorkbook(file);
        }
        Sheet sheet = workbook.getSheet(DETAIL_SHEET_NAME);

        checkHeader(sheet, HEADERS_IMPORT_TRANSACTION_DETAILS);
        Iterator<Row> rows = sheet.iterator();
        int rowNumber = 0;
        while (rows.hasNext()) {
            Row currentRow = rows.next();
            if (rowNumber == 0) {
                rowNumber++;
                continue;
            }
            Iterator<Cell> cellInRow = currentRow.iterator();
            //Create new transaction
            GlTransDetailsDTO glTransDetailsDTO = new GlTransDetailsDTO();
            DataFormatter formatter = new DataFormatter();
            while (cellInRow.hasNext()) {
                Cell currentCell = cellInRow.next();
                int cellIdx = currentCell.getColumnIndex();
                String value = getDataFromCellString(formatter, currentCell);
                switch (cellIdx) {
                    case 0:
                        glTransDetailsDTO.setId(parseLong(value));
                        break;
                    case 1:
                        glTransDetailsDTO.setAccountId(parseLong(value));
                        break;
                    case 2:
                        glTransDetailsDTO.setDescription(value);
                        break;
                    case 3:
                        glTransDetailsDTO.setGlTransHeaderId(parseLong(value));
                        break;
                    case 4:
                        glTransDetailsDTO.setLocalAmount(parseBigDecimal(value));
                        break;
                    case 5:
                        glTransDetailsDTO.setRecordType(parseInteger(value));
                        break;
                    case 6:
                        glTransDetailsDTO.setTransactionAmount(parseBigDecimal(value));
                        break;
                    case 7:
                        glTransDetailsDTO.setReferenceItemId(parseLong(value));
                        break;
                    case 8:
                        glTransDetailsDTO.setSegment01(parseLong(value));
                        break;
                    case 9:
                        glTransDetailsDTO.setSegment02(parseLong(value));
                        break;
                    case 10:
                        glTransDetailsDTO.setSegment03(parseLong(value));
                        break;
                    case 11:
                        glTransDetailsDTO.setSegment04(parseLong(value));
                        break;
                    case 12:
                        glTransDetailsDTO.setSegment05(parseLong(value));
                        break;
                    case 13:
                        glTransDetailsDTO.setSegment06(parseLong(value));
                        break;
                    case 14:
                        glTransDetailsDTO.setSegment07(parseLong(value));
                        break;
                    case 15:
                        glTransDetailsDTO.setSegment08(parseLong(value));
                        break;
                    case 16:
                        glTransDetailsDTO.setSegment09(parseLong(value));
                        break;
                    case 17:
                        glTransDetailsDTO.setSegment10(parseLong(value));
                        break;
                    default:
                        break;
                }
            }
            glTransDetailsDTOS.add(glTransDetailsDTO);
        }

        return glTransDetailsDTOS;
    }


    public void autosizeColumn(Sheet sheet, int lastColumn) {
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
    public Workbook getWorkbook(String excelFilePath) throws IOException {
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
    private void checkHeader(Sheet sheet, String[] HEADERS){
        for (int col = 0; col < sheet.getRow(0).getPhysicalNumberOfCells(); col++) {
            try{
                if (!HEADERS[col].equals(sheet.getRow(0).getCell(col).toString())){
                    throw new BusinessException("Header invalid");
                }
            }catch (Exception e){
                throw new BusinessException("Check header failed");
            }
        }
    }

    public String getDataFromCellString(DataFormatter formatter, Cell cell) {
        String data = formatter.formatCellValue(cell).trim();
        return data.length() == 0 ? "" : data;
    }

    private BigDecimal parseBigDecimal(String strValue) {
        BigDecimal value;
        try {
            value = BigDecimal.valueOf(parseLong(strValue));
        } catch (Exception e) {
            value = null;
        }
        return value;
    }

    private Long parseLong(String strValue) {
        Long value;
        try {
            value = Long.parseLong(strValue);
        } catch (Exception e) {
            value = null;
        }
        return value;
    }

    private Integer parseInteger(String strValue) {
        Integer value;
        try {
            value = Integer.parseInt(strValue);
        } catch (Exception e) {
            value = null;
        }
        return value;
    }

    public static Date parseStringToDate(String dateString) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS");
        try {
            return sdf.parse(dateString);
        } catch (ParseException e) {
            e.printStackTrace();
            return null;
        }
    }

    private String setValue(Object value) {
        return value != null ? value.toString() : "";
    }
}
