package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.config.AppConfig;
import com.xdp.erp.accounting.dto.ImportGlTransResult;
import com.xdp.erp.accounting.dto.oldMd.GlTransDetailsDTO;
import com.xdp.erp.accounting.dto.oldMd.GlTransHeaderDTO;
import com.xdp.erp.accounting.request.oldMd.CreateGlTransHeader;
import com.xdp.erp.md.share.dto.*;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@RequiredArgsConstructor
public class ImportTransactionService {

    private Logger logger = org.slf4j.LoggerFactory.getLogger(ImportTransactionService.class);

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

    private static final String DETAIL_SHEET_NAME = "gl_trans_details";

    private final GlTransHeaderService glTransHeaderService;

    private final ErpMdModuleService erpMdModuleService;

    private final ExecutorService executorService;

    public ResponseEntity<ByteArrayResource> handleImportGlTrans(Long cid, String uid, MultipartFile inputFile) throws IOException {
        logger.info("Start import transaction at {}", System.currentTimeMillis());
        List<GlTransHeaderDTO> glTransHeaderDTOS = importTransGL(cid, uid, inputFile);
        logger.info("Import gl transaction done at {}", System.currentTimeMillis());
        List<GlTransDetailsDTO> glTransDetailsDTOS = importTransDetailGl(cid, uid, inputFile);

        List<DocumentTypeDTO> documentTypeDTOS = erpMdModuleService.getAllDocumentType(cid, uid);

        List<ImportGlTransResult> importTransResult = new ArrayList<>();
        List<CreateGlTransHeader> createGlTransHeaders =  new ArrayList<>();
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
        // Split the list into smaller chunks
        List<List<CreateGlTransHeader>> chunks = splitList(createGlTransHeaders, AppConfig.MAX_POOL_SIZE);

        try {
            // Submit tasks to the executor for each chunk of the list
            for (List<CreateGlTransHeader> chunk : chunks) {
                executorService.execute(() -> processChunk(cid, uid, chunk, importTransResult));
            }
        } finally {
            executorService.shutdown();
        }
        try {
            // Wait for all threads to finish their tasks
            executorService.awaitTermination(Long.MAX_VALUE, TimeUnit.NANOSECONDS);
        } catch (InterruptedException e) {
            // Handle any interrupted exceptions
        }
        return exportExcelError(importTransResult);
    }

    private void processChunk(Long cid, String uid, List<CreateGlTransHeader> chunk, List<ImportGlTransResult> glTransResults) {
        for (CreateGlTransHeader createGlTransHeader : chunk) {
            try {
                String message = validateCreateGlTransRequest(uid, createGlTransHeader);
                ImportGlTransResult importGlTransResult = MapperUtils.map(createGlTransHeader, ImportGlTransResult.class);
                if (ObjectUtils.isEmpty(message)) {
                    glTransHeaderService.createGeneralLedgerWithoutValid(cid, uid, createGlTransHeader);
                    importGlTransResult.setMessageError("Success");
                } else {
                    importGlTransResult.setMessageError(message);
                }
                glTransResults.add(importGlTransResult);
            } catch (Exception e) {
                ImportGlTransResult importGlTransResult = MapperUtils.map(createGlTransHeader, ImportGlTransResult.class);
                importGlTransResult.setMessageError(e.getMessage());
                glTransResults.add(importGlTransResult);
            }
        }
    }
    private List<List<CreateGlTransHeader>> splitList(List<CreateGlTransHeader> list, int chunkSize) {
        List<List<CreateGlTransHeader>> chunks = new ArrayList<>();
        for (int i = 0; i < list.size(); i += chunkSize) {
            int end = Math.min(i + chunkSize, list.size());
            chunks.add(list.subList(i, end));
        }
        return chunks;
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
            if (!ObjectUtils.isEmpty(glTransHeaderDTO.getId())) {
                glTransHeaderList.add(glTransHeaderDTO);
            }
        }
        return glTransHeaderList;
    }

    private ResponseEntity<ByteArrayResource> exportExcelError(List<ImportGlTransResult> transErrors) throws IOException {
        String filename = "TransactionGl_Result.xlsx";
        Workbook workbook = getWorkbook(filename);
        createHeaderSheet(transErrors, workbook);
        createDetailSheet(transErrors, workbook);

        return createOutputFile(workbook, filename);
    }

    private void createHeaderSheet(List<ImportGlTransResult> transErrors, Workbook workbook) {
        Sheet headerSheet = workbook.createSheet(HEADER_SHEET_NAME);
        Row headerRow = headerSheet.createRow(0);
        for (int col = 0; col < HEADERS_IMPORT_TRANSACTION_HEADERS.length; col++) {
            Cell cell = headerRow.createCell(col);
            cell.setCellValue(HEADERS_IMPORT_TRANSACTION_HEADERS[col]);
        }
        Cell cell = headerRow.createCell(HEADERS_IMPORT_TRANSACTION_HEADERS.length);
        cell.setCellValue("Error Message");

        int rowIdx = 1;
        for (ImportGlTransResult glTransError : transErrors) {
            Row row = headerSheet.createRow(rowIdx++);
            row.createCell(0).setCellValue(setValue(glTransError.getId()));
            row.createCell(1).setCellValue(setValue(glTransError.getCompanyId()));
            row.createCell(2).setCellValue(setValue(glTransError.getApprovedBy()));
            row.createCell(3).setCellValue(setValue(glTransError.getApprovedDate()));
            row.createCell(4).setCellValue(setValue(glTransError.getDescription()));
            row.createCell(5).setCellValue(setValue(glTransError.getDocDate()));
            row.createCell(6).setCellValue(setValue(glTransError.getDocumentTypeId()));
            row.createCell(7).setCellValue(setValue(glTransError.getEditFromId()));
            row.createCell(8).setCellValue(setValue(glTransError.getExchangeRate().toString()));
            row.createCell(9).setCellValue(setValue(glTransError.getExchangeRateId()));
            row.createCell(10).setCellValue(setValue(glTransError.getFiscalYearId()));
            row.createCell(11).setCellValue(setValue(glTransError.getFromCurrencyId()));
            row.createCell(12).setCellValue(setValue(glTransError.getFuncId()));
            row.createCell(13).setCellValue(setValue(glTransError.getFuncType()));
            row.createCell(14).setCellValue(setValue(glTransError.getModuleId()));
            row.createCell(15).setCellValue(setValue(glTransError.getPeriodId()));
            row.createCell(16).setCellValue(setValue(glTransError.getPostingDate()));
            row.createCell(17).setCellValue(setValue(glTransError.getPostingType()));
            row.createCell(18).setCellValue(setValue(glTransError.getReferenceDocument()));
            row.createCell(19).setCellValue(setValue(glTransError.getSalePersonId()));
            row.createCell(20).setCellValue(setValue(glTransError.getSobId()));
            row.createCell(21).setCellValue(setValue(glTransError.getTransactionStage()));
            row.createCell(22).setCellValue(setValue(glTransError.getTransactionTypeId()));
            row.createCell(23).setCellValue(setValue(ObjectUtils.isEmpty(glTransError.getMessageError()) ? "UNKNOWN ERROR" : glTransError.getMessageError()));
        }
        int numberOfColumn = headerSheet.getRow(0).getPhysicalNumberOfCells();
        autosizeColumn(headerSheet , numberOfColumn);
    }


    private void createDetailSheet(List<ImportGlTransResult> transErrors, Workbook workbook) {
        Sheet detailSheet = workbook.createSheet(DETAIL_SHEET_NAME);
        Row headerRow = detailSheet.createRow(0);
        for (int col = 0; col < HEADERS_IMPORT_TRANSACTION_DETAILS.length; col++) {
            Cell cell = headerRow.createCell(col);
            cell.setCellValue(HEADERS_IMPORT_TRANSACTION_DETAILS[col]);
        }
        Cell cell = headerRow.createCell(HEADERS_IMPORT_TRANSACTION_DETAILS.length);
        cell.setCellValue("Error Message");

        int rowIdx = 1;
        for (ImportGlTransResult glTransError : transErrors) {
            for (GlTransDetailsDTO glTd : glTransError.getItems()) {
                Row row = detailSheet.createRow(rowIdx++);

                row.createCell(0).setCellValue(setValue(glTd.getId()));
                row.createCell(1).setCellValue(setValue(glTd.getAccountId()));
                row.createCell(2).setCellValue(setValue(glTd.getDescription()));
                row.createCell(3).setCellValue(setValue(glTransError.getId()));
                row.createCell(4).setCellValue(setValue(glTd.getLocalAmount()));
                row.createCell(5).setCellValue(setValue(glTd.getRecordType()));
                row.createCell(6).setCellValue(setValue(glTd.getTransactionAmount()));
                row.createCell(7).setCellValue(setValue(glTd.getReferenceItemId()));
                row.createCell(8).setCellValue(setValue(glTd.getSegment01()));
                row.createCell(9).setCellValue(setValue(glTd.getSegment02()));
                row.createCell(10).setCellValue(setValue(glTd.getSegment03()));
                row.createCell(11).setCellValue(setValue(glTd.getSegment04()));
                row.createCell(12).setCellValue(setValue(glTd.getSegment06()));
                row.createCell(13).setCellValue(setValue(glTd.getSegment06()));
                row.createCell(14).setCellValue(setValue(glTd.getSegment07()));
                row.createCell(15).setCellValue(setValue(glTd.getSegment08()));
                row.createCell(15).setCellValue(setValue(glTd.getSegment09()));
                row.createCell(16).setCellValue(setValue(glTd.getSegment10()));
            }
        }
        int numberOfColumn = detailSheet.getRow(0).getPhysicalNumberOfCells();
        autosizeColumn(detailSheet , numberOfColumn);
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
            if (!ObjectUtils.isEmpty(glTransDetailsDTO.getId())) {
                glTransDetailsDTOS.add(glTransDetailsDTO);
            }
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
            if (!HEADERS[col].equals(sheet.getRow(0).getCell(col).toString())) {
                throw new BusinessException("Header "+sheet.getRow(0).getCell(col).toString()+"is different with "+HEADERS[col]);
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
        SimpleDateFormat sdf = new SimpleDateFormat("MM/dd/yyyy");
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

    private String validateCreateGlTransRequest(String uid, CreateGlTransHeader request) {
        StringBuilder message = new StringBuilder();
        if (Objects.isNull(request.getTransactionTypeId())) {
            message.append(errorMessage("transaction_type_id_null")).append(";");
        }
        if (Objects.isNull(request.getDocumentTypeId())) {
            message.append(errorMessage("document_type_id_null")).append(";");
        }
        if (Objects.isNull(request.getExchangeRateId())) {
            message.append(errorMessage("exchange_rate_id_null")).append(";");
        }
        if (request.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())
                && Objects.isNull(request.getFromCurrencyId())) {
            message.append(errorMessage("from_currency_id_null")).append(";");
        }
        if (Objects.isNull(request.getPostingDate())) {
            message.append(errorMessage("posting_date_null")).append(";");
        }
        if (Objects.isNull(request.getDocDate())) {
            message.append(errorMessage("doc_date_null")).append(";");
        }
        if (Objects.isNull(request.getSobId())) {
            message.append(errorMessage("sob_id_null")).append(";");
        }
        if (Objects.isNull(request.getPeriodId())) {
            message.append(errorMessage("period_id_null")).append(";");
        }
        if (Objects.isNull(request.getDocumentNumber())) {
            if (Objects.isNull(request.getInvoiceFormatId())) {
                message.append(errorMessage("invoice_format_id_null")).append(";");
            }
        }
        if (request.getExchangeRate() == null) {
            message.append(errorMessage("exchange_rate_null")).append(";");
        }
        //funcTypeId
        if (Objects.isNull(request.getFuncType())) {
            message.append(errorMessage("func_type_id_null")).append(";");
        } else {
            if (!request.getFuncType().equals(Constants.FUNC_TYPE.gl.v()) && Objects.isNull(request.getFuncId())) {
                message.append(errorMessage("func_id_not_null")).append(";");
            }
        }
        //moduleId
        if (Objects.isNull(request.getModuleId())) {
            message.append(errorMessage("module_id_null")).append(";");
        }
        //postingType
        if (Objects.isNull(request.getPostingType())) {
            message.append(errorMessage("posting_type_null")).append(";");
        }else {
            List<ExtendPeriodDTO> periodDTO = erpMdModuleService.getPeriodByIdAndModuleId(request.getCompanyId(), uid, request.getPeriodId(), request.getModuleId());
            for (var item : periodDTO) {
                if (!item.getIsOpen()) {
                    message.append(errorMessage("period_not_open")).append(";");
                }
            }
        }
        //DocumentNumberRoot
        if (Objects.nonNull(request.getDocumentNumberRoot())) {
            if (Objects.isNull(request.getEditFromId())){
                message.append(errorMessage("edit_from_id_null")).append(";");
            }
        }
        if (request.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            if (Objects.isNull(request.getFiscalYearId())) {
                message.append(errorMessage("fiscal_year_null")).append(";");
            }
        }

        //validate account
        TransCoaDTO transCoaDTO = erpMdModuleService.getTransCoaBySobIdAndTransactionTypeId(request.getCompanyId(), uid, request.getSobId(), request.getTransactionTypeId());
        if (transCoaDTO == null) {
            message.append(errorMessage("TransCoa-not-found-with-sobId-and-transTypeId")).append(";");
        }

        //getBaseCurrency
        ExchangeRateDTO baseExchangeRate = erpMdModuleService.getBaseExchangeRate(request.getCompanyId(), uid);

        List<AccountDTO> accountDTOs = erpMdModuleService.getAccountBySobIdAndTransTypeId(request.getCompanyId(), uid, request.getSobId(), request.getTransactionTypeId());
        List<Long> accountIds = accountDTOs.stream().map(AccountDTO::getId).collect(Collectors.toList());

        for (var item : request.getItems()) {
            if(item.getAccountId() != null){
                if (transCoaDTO != null && transCoaDTO.getGetAllAccount() != 1) {
                    if (!accountIds.contains(item.getAccountId())) {
                        message.append(errorMessage("accountId_not_exist_in_sob_and_trans_type")).append(";");
                    }
                }
                AccountDTO accountDTO = accountDTOs.stream().filter(a -> a.getId().equals(item.getAccountId())).findFirst().orElse(null);
                if (accountDTO != null) {
                    if (accountDTO.getReconAccountType() != null && request.getFuncType() == 0){
                        message.append(errorMessage("recon-account-is-not-posting")).append(";");
                    }
                    if (!accountDTO.getCurrencyId().equals(baseExchangeRate.getFromCurrency())){
                        if (!accountDTO.getCurrencyId().equals(request.getFromCurrencyId())){
                            message.append(errorMessage("currency-account-not-equals-currency-transaction")).append(";");
                        } 
                    }
                }
            } else {
                message.append(errorMessage("account_id_null")).append(";");
            }
        }

        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        for (GlTransDetailsDTO glItem : request.getItems()) {
            if (ObjectUtils.isEmpty(glItem.getRecordType())) {
                message.append(errorMessage("record_type_null", glItem.getId().toString())).append(";");
            } else {
                //validate credit - debit = 0
                if (glItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    if (glItem.getLocalAmount() != null) {
                        debit = debit.add(glItem.getLocalAmount());
                    }
                } else {
                    if (glItem.getLocalAmount() != null) {
                        credit = credit.add(glItem.getLocalAmount());
                    }
                }
            }
        }
        if (debit.compareTo(BigDecimal.ZERO) == 0 || credit.compareTo(BigDecimal.ZERO) == 0) {
            message.append(errorMessage("debit_or_credit_equals_zero", request.getId().toString())).append(";");
        }
        if (debit.subtract(credit).compareTo(BigDecimal.ZERO) != 0) {
            message.append(errorMessage("debit_and_credit_not_equal", request.getId().toString())).append(";");
        }
        return message.toString();
    }

    public ResponseEntity<ByteArrayResource> getTemplateGL(Long cid, String uid) throws IOException {
        String filename = "Template_Import_GL.xlsx";
        Workbook workbook = getWorkbook(filename);
        createHeaderSheetExample(cid, uid, workbook);
        createDetailSheetExample(cid, uid, workbook);

        return createOutputFile(workbook, filename);
    }

    private void createHeaderSheetExample(Long cid, String uid, Workbook workbook) {
        Sheet headerSheet = workbook.createSheet(HEADER_SHEET_NAME);
        Row headerRow = headerSheet.createRow(0);
        for (int col = 0; col < HEADERS_IMPORT_TRANSACTION_HEADERS.length; col++) {
            Cell cell = headerRow.createCell(col);
            cell.setCellValue(HEADERS_IMPORT_TRANSACTION_HEADERS[col]);
        }
        Row exampleRow = headerSheet.createRow(1);
        exampleRow.createCell(1).setCellValue(setValue(cid));
        int numberOfColumn = headerSheet.getRow(0).getPhysicalNumberOfCells();
        autosizeColumn(headerSheet , numberOfColumn);
    }

    private void createDetailSheetExample(Long cid, String uid, Workbook workbook) {
        Sheet detailSheet = workbook.createSheet(DETAIL_SHEET_NAME);
        Row headerRow = detailSheet.createRow(0);
        for (int col = 0; col < HEADERS_IMPORT_TRANSACTION_DETAILS.length; col++) {
            Cell cell = headerRow.createCell(col);
            cell.setCellValue(HEADERS_IMPORT_TRANSACTION_DETAILS[col]);
        }
        int numberOfColumn = detailSheet.getRow(0).getPhysicalNumberOfCells();
        autosizeColumn(detailSheet , numberOfColumn);
    }
}
