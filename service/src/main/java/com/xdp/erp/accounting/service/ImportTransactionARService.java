package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ArTransDetailsDTO;
import com.xdp.erp.accounting.dto.ArTransHeaderDTO;
import com.xdp.erp.accounting.dto.ImportArTransResult;
import com.xdp.erp.accounting.dto.ImportGlTransResult;
import com.xdp.erp.accounting.dto.oldMd.GlTransDetailsDTO;
import com.xdp.erp.accounting.request.CreateArTransHeaderDTO;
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

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@RequiredArgsConstructor
public class ImportTransactionARService {


    private static final String[] HEADERS_IMPORT_TRANSACTION_HEADERS = {"id", "company_id","approved_by",
            "approved_date","credit_amount","customer_id","debit_amount",
            "description","doc_date", "document_type_id","due_date","exchange_rate_id","internal_transaction",
            "internal_unit","module_id","organization_id","period_id","posting_date", "posting_type","reference_document",
            "sale_person_id","sob_id","tax_cal","tax_id","term_id","trans_stage","transaction_type_id", "base_line_date",
            "exchange_rate","ar_doc_type","discount_amount","house_bank_id", "payment_amount","payment_method",
            "sale_person_id_receive","from_currency_id","fiscal_year_id","is_clearing","clearing_header_id","cancel_status",
            "root_document_number"};

    private static final String[] HEADERS_IMPORT_TRANSACTION_DETAILS = {"id","account_id",
            "ar_trans_header_id","base_amount","description","local_amount","record_type","customer_id","clearing_status",
            "document_number_header", "vendor_id", "due_date", "reference_item_id", "is_money", "block_status",
            "is_exchange_rate_diff", "transfer_amount", "index"};

    private static final String HEADER_SHEET_NAME = "ar_trans_header";

    private static final String DETAIL_SHEET_NAME = "ar_trans_details";

    private final ArTransHeaderService arTransHeaderService;

    private final ErpMdModuleService erpMdModuleService;

    public ResponseEntity<ByteArrayResource> handleImportARTrans(Long cid, String uid, MultipartFile inputFile) throws IOException {
        List<ArTransHeaderDTO> arTransHeaderDTOS = importTransAR(cid, uid, inputFile);
        List<ArTransDetailsDTO> arTransDetailsDTOS = importTransDetailAR(cid, uid, inputFile);

        List<CreateArTransHeaderDTO> createArTransHeaderDTOS = new ArrayList<>();
        List<DocumentTypeDTO> documentTypeDTOS = erpMdModuleService.getAllDocumentType(cid, uid);

        List<ImportArTransResult> importTransResult = new ArrayList<>();
        for (ArTransHeaderDTO arTransHeaderDTO : arTransHeaderDTOS) {
            CreateArTransHeaderDTO createArTransHeaderDTO = MapperUtils.map(arTransHeaderDTO, CreateArTransHeaderDTO.class);
            List<ArTransDetailsDTO> items = arTransDetailsDTOS.stream().filter(dt -> dt.getArTransHeaderId().equals(createArTransHeaderDTO.getId()))
                    .collect(Collectors.toList());
            createArTransHeaderDTO.setItems(items);

            DocumentTypeDTO documentTypeDTO = documentTypeDTOS.stream().filter(dt -> dt.getId().equals(createArTransHeaderDTO.getDocumentTypeId()))
                    .findFirst().orElse(new DocumentTypeDTO());
            createArTransHeaderDTO.setInvoiceFormatId(documentTypeDTO.getInvoiceFormatId());

            createArTransHeaderDTOS.add(createArTransHeaderDTO);
        }
        for (CreateArTransHeaderDTO createArTransHeaderDTO : createArTransHeaderDTOS) {
            try {
                String message = validateARRequest(cid, uid, createArTransHeaderDTO);
                ImportArTransResult importArTransResult = MapperUtils.map(createArTransHeaderDTO, ImportArTransResult.class);
                if (ObjectUtils.isEmpty(message)) {
                    arTransHeaderService.create(cid, uid, createArTransHeaderDTO);

                    importArTransResult.setMessageError("Success");
                } else {
                    importArTransResult.setMessageError(message);
                }
                importTransResult.add(importArTransResult);
            } catch (Exception e) {
                ImportArTransResult importArTransResult = MapperUtils.map(createArTransHeaderDTO, ImportArTransResult.class);
                importArTransResult.setMessageError(e.getMessage());
                importTransResult.add(importArTransResult);
            }
        }
        return exportExcelError(importTransResult);
    }
    private List<ArTransHeaderDTO> importTransAR(Long cid, String uid, MultipartFile inputFile) throws IOException {
        List<ArTransHeaderDTO> glTransHeaderList = new ArrayList<>();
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
            ArTransHeaderDTO arTransHeaderDTO = new ArTransHeaderDTO();
            DataFormatter formatter = new DataFormatter();
            while (cellInRow.hasNext()) {
                Cell currentCell = cellInRow.next();
                int cellIdx = currentCell.getColumnIndex();
                String value = getDataFromCellString(formatter, currentCell);
                switch (cellIdx) {
                    case 0:
                        arTransHeaderDTO.setId(parseLong(value));
                        break;
                    case 1:
                        arTransHeaderDTO.setCompanyId(parseLong(value));
                        break;
                    case 2:
                        arTransHeaderDTO.setApprovedBy(value);
                        break;
                    case 3:
                        arTransHeaderDTO.setApprovedDate(parseStringToDate(value));
                        break;
                    case 4:
                        arTransHeaderDTO.setCreditAmount(parseBigDecimal(value));
                        break;
                    case 5:
                        arTransHeaderDTO.setCustomerId(parseLong(value));
                        break;
                    case 6:
                        arTransHeaderDTO.setDebitAmount(parseBigDecimal(value));
                        break;
                    case 7:
                        arTransHeaderDTO.setDescription(value);
                        break;
                    case 8:
                        arTransHeaderDTO.setDocDate(parseStringToDate(value));
                        break;
                    case 9:
                        arTransHeaderDTO.setDocumentTypeId(parseLong(value));
                        break;
                    case 10:
                        arTransHeaderDTO.setDueDate(parseStringToDate(value));
                        break;
                    case 11:
                        arTransHeaderDTO.setExchangeRateId(parseLong(value));
                        break;
                    case 12:
                        arTransHeaderDTO.setInternalTransaction(parseInteger(value));
                        break;
                    case 13:
                        arTransHeaderDTO.setInternalUnit(parseLong(value));
                        break;
                    case 14:
                        arTransHeaderDTO.setModuleId(parseLong(value));
                        break;
                    case 15:
                        arTransHeaderDTO.setOrganizationId(parseLong(value));
                        break;
                    case 16:
                        arTransHeaderDTO.setPeriodId(parseLong(value));
                        break;
                    case 17:
                        arTransHeaderDTO.setPostingDate(parseStringToDate(value));
                        break;
                    case 18:
                        arTransHeaderDTO.setPostingType(parseInteger(value));
                        break;
                    case 19:
                        arTransHeaderDTO.setReferenceDocument(value);
                        break;
                    case 20:
                        arTransHeaderDTO.setSalePersonId(parseLong(value));
                        break;
                    case 21:
                        arTransHeaderDTO.setSobId(parseLong(value));
                        break;
                    case 22:
                        arTransHeaderDTO.setTaxCal(parseInteger(value));
                        break;
                    case 23:
                        arTransHeaderDTO.setTaxId(parseLong(value));
                        break;
                    case 24:
                        arTransHeaderDTO.setTermId(parseLong(value));
                    case 25:
                        arTransHeaderDTO.setTransStage(parseInteger(value));
                        break;
                    case 26:
                        arTransHeaderDTO.setTransactionTypeId(parseLong(value));
                        break;
                    case 27:
                        arTransHeaderDTO.setBaseLineDate(parseStringToDate(value));
                        break;
                    case 28:
                        arTransHeaderDTO.setExchangeRate(parseBigDecimal(value));
                        break;
                    case 29:
                        arTransHeaderDTO.setArDocType(parseInteger(value));
                        break;
                    case 30:
                        arTransHeaderDTO.setDiscountAmount(parseBigDecimal(value));
                        break;
                    case 31:
                        arTransHeaderDTO.setHouseBankId(parseLong(value));
                        break;
                    case 32:
                        arTransHeaderDTO.setPaymentAmount(parseBigDecimal(value));
                        break;
                    case 33:
                        arTransHeaderDTO.setPaymentMethod(parseInteger(value));
                        break;
                    case 34:
                        arTransHeaderDTO.setSalePersonIdReceive(parseLong(value));
                        break;
                    case 35:
                        arTransHeaderDTO.setFromCurrencyId(parseLong(value));
                    case 36:
                        arTransHeaderDTO.setFiscalYearId(parseLong(value));
                        break;
                    case 37:
                        arTransHeaderDTO.setIsClearing(parseInteger(value) == 1);
                        break;
                    case 38:
                        arTransHeaderDTO.setClearingHeaderId(parseLong(value));
                        break;
                    case 39:
                        arTransHeaderDTO.setCancelStatus(parseInteger(value));
                        break;
                    case 40:
                        arTransHeaderDTO.setRootDocumentNumber(value);
                        break;
                    default:
                        break;
                }
            }
            if (!ObjectUtils.isEmpty(arTransHeaderDTO.getId())) {
                glTransHeaderList.add(arTransHeaderDTO);
            }
        }
        return glTransHeaderList;
    }

    private ResponseEntity<ByteArrayResource> exportExcelError(List<ImportArTransResult> transErrors) throws IOException {
        String filename = "TransactionGl_Result.xlsx";
        Workbook workbook = getWorkbook(filename);
        createHeaderSheet(transErrors, workbook);
        createDetailSheet(transErrors, workbook);

        return createOutputFile(workbook, filename);
    }

    private void createHeaderSheet(List<ImportArTransResult> transErrors, Workbook workbook) {
        Sheet headerSheet = workbook.createSheet(HEADER_SHEET_NAME);
        Row headerRow = headerSheet.createRow(0);
        for (int col = 0; col < HEADERS_IMPORT_TRANSACTION_HEADERS.length; col++) {
            Cell cell = headerRow.createCell(col);
            cell.setCellValue(HEADERS_IMPORT_TRANSACTION_HEADERS[col]);
        }
        Cell cell = headerRow.createCell(HEADERS_IMPORT_TRANSACTION_HEADERS.length);
        cell.setCellValue("Error Message");

        int rowIdx = 1;
        for (ImportArTransResult glTransError : transErrors) {
            Row row = headerSheet.createRow(rowIdx++);
            row.createCell(0).setCellValue(setValue(glTransError.getId()));
            row.createCell(1).setCellValue(setValue(glTransError.getCompanyId()));
            row.createCell(2).setCellValue(setValue(glTransError.getApprovedBy()));
            row.createCell(3).setCellValue(setValue(glTransError.getApprovedDate()));
            row.createCell(4).setCellValue(setValue(glTransError.getCreditAmount()));
            row.createCell(5).setCellValue(setValue(glTransError.getCustomerId()));
            row.createCell(6).setCellValue(setValue(glTransError.getDebitAmount()));
            row.createCell(7).setCellValue(setValue(glTransError.getDescription()));
            row.createCell(8).setCellValue(setValue(glTransError.getDocDate()));
            row.createCell(9).setCellValue(setValue(glTransError.getDocumentTypeId()));
            row.createCell(10).setCellValue(setValue(glTransError.getDueDate()));
            row.createCell(11).setCellValue(setValue(glTransError.getExchangeRateId()));
            row.createCell(12).setCellValue(setValue(glTransError.getInternalTransaction()));
            row.createCell(13).setCellValue(setValue(glTransError.getInternalUnit()));
            row.createCell(14).setCellValue(setValue(glTransError.getModuleId()));
            row.createCell(15).setCellValue(setValue(glTransError.getOrganizationId()));
            row.createCell(16).setCellValue(setValue(glTransError.getPeriodId()));
            row.createCell(17).setCellValue(setValue(glTransError.getPostingDate()));
            row.createCell(18).setCellValue(setValue(glTransError.getPostingType()));
            row.createCell(19).setCellValue(setValue(glTransError.getReferenceDocument()));
            row.createCell(20).setCellValue(setValue(glTransError.getSalePersonId()));
            row.createCell(21).setCellValue(setValue(glTransError.getSobId()));
            row.createCell(22).setCellValue(setValue(glTransError.getTaxCal()));
            row.createCell(23).setCellValue(setValue(glTransError.getTaxId()));
            row.createCell(24).setCellValue(setValue(glTransError.getTermId()));
            row.createCell(25).setCellValue(setValue(glTransError.getTransStage()));
            row.createCell(26).setCellValue(setValue(glTransError.getTransactionTypeId()));
            row.createCell(27).setCellValue(setValue(glTransError.getBaseLineDate()));
            row.createCell(28).setCellValue(setValue(glTransError.getExchangeRate()));
            row.createCell(29).setCellValue(setValue(glTransError.getArDocType()));
            row.createCell(30).setCellValue(setValue(glTransError.getDiscountAmount()));
            row.createCell(31).setCellValue(setValue(glTransError.getHouseBankId()));
            row.createCell(32).setCellValue(setValue(glTransError.getPaymentAmount()));
            row.createCell(33).setCellValue(setValue(glTransError.getPaymentMethod()));
            row.createCell(34).setCellValue(setValue(glTransError.getSalePersonIdReceive()));
            row.createCell(35).setCellValue(setValue(glTransError.getFromCurrencyId()));
            row.createCell(36).setCellValue(setValue(glTransError.getFiscalYearId()));
            row.createCell(37).setCellValue(setValue(glTransError.getIsClearing()));
            row.createCell(38).setCellValue(setValue(glTransError.getClearingHeaderId()));
            row.createCell(39).setCellValue(setValue(glTransError.getCancelStatus()));
            row.createCell(40).setCellValue(setValue(glTransError.getRootDocumentNumber()));
            row.createCell(41).setCellValue(setValue(ObjectUtils.isEmpty(glTransError.getMessageError()) ? "UNKNOWN ERROR" : glTransError.getMessageError()));
        }
        int numberOfColumn = headerSheet.getRow(0).getPhysicalNumberOfCells();
        autosizeColumn(headerSheet , numberOfColumn);
    }


    private Sheet createDetailSheet(List<ImportArTransResult> transErrors, Workbook workbook) {
        Sheet detailSheet = workbook.createSheet(DETAIL_SHEET_NAME);
        Row headerRow = detailSheet.createRow(0);
        for (int col = 0; col < HEADERS_IMPORT_TRANSACTION_DETAILS.length; col++) {
            Cell cell = headerRow.createCell(col);
            cell.setCellValue(HEADERS_IMPORT_TRANSACTION_DETAILS[col]);
        }
        Cell cell = headerRow.createCell(HEADERS_IMPORT_TRANSACTION_DETAILS.length);
        cell.setCellValue("Error Message");

        int rowIdx = 1;
        for (ImportArTransResult arTransError : transErrors) {
            for (ArTransDetailsDTO glTd : arTransError.getItems()) {
                Row row = detailSheet.createRow(rowIdx++);

                row.createCell(0).setCellValue(setValue(glTd.getId()));
                row.createCell(1).setCellValue(setValue(glTd.getAccountId()));
                row.createCell(2).setCellValue(setValue(arTransError.getId()));
                row.createCell(3).setCellValue(setValue(glTd.getBaseAmount()));
                row.createCell(4).setCellValue(setValue(glTd.getDescription()));
                row.createCell(5).setCellValue(setValue(glTd.getLocalAmount()));
                row.createCell(6).setCellValue(setValue(glTd.getRecordType()));
                row.createCell(7).setCellValue(setValue(glTd.getCustomerId()));
                row.createCell(8).setCellValue(setValue(glTd.getClearingStatus()));
                row.createCell(9).setCellValue(setValue(glTd.getDocumentNumberHeader()));
                row.createCell(10).setCellValue(setValue(glTd.getVendorId()));
                row.createCell(11).setCellValue(setValue(glTd.getDueDate()));
                row.createCell(12).setCellValue(setValue(glTd.getReferenceItemId()));
                row.createCell(13).setCellValue(setValue(glTd.getIsMoney()));
                row.createCell(14).setCellValue(setValue(glTd.getBlockStatus()));
                row.createCell(15).setCellValue(setValue(glTd.getIsExchangeRateDiff()));
                row.createCell(16).setCellValue(setValue(glTd.getTransferAmount()));
                row.createCell(17).setCellValue(setValue(glTd.getIndexItem()));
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

    private List<ArTransDetailsDTO> importTransDetailAR(Long cid, String uid, MultipartFile inputFile) throws IOException {
        List<ArTransDetailsDTO> arTransDetailsDTOS = new ArrayList<>();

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
            ArTransDetailsDTO arTransDetailsDTO = new ArTransDetailsDTO();
            DataFormatter formatter = new DataFormatter();
            while (cellInRow.hasNext()) {
                Cell currentCell = cellInRow.next();
                int cellIdx = currentCell.getColumnIndex();
                String value = getDataFromCellString(formatter, currentCell);
                switch (cellIdx) {
                    case 0:
                        arTransDetailsDTO.setId(parseLong(value));
                        break;
                    case 1:
                        arTransDetailsDTO.setAccountId(parseLong(value));
                        break;
                    case 2:
                        arTransDetailsDTO.setArTransHeaderId(parseLong(value));
                        break;
                    case 3:
                        arTransDetailsDTO.setBaseAmount(parseBigDecimal(value));
                        break;
                    case 4:
                        arTransDetailsDTO.setDescription(value);
                        break;
                    case 5:
                        arTransDetailsDTO.setLocalAmount(parseBigDecimal(value));
                        break;
                    case 6:
                        arTransDetailsDTO.setRecordType(parseInteger(value));
                        break;
                    case 7:
                        arTransDetailsDTO.setCustomerId(parseLong(value));
                        break;
                    case 8:
                        arTransDetailsDTO.setClearingStatus(parseInteger(value));
                        break;
                    case 9:
                        arTransDetailsDTO.setDocumentNumberHeader(value);
                        break;
                    case 10:
                        arTransDetailsDTO.setVendorId(parseLong(value));
                        break;
                    case 11:
                        arTransDetailsDTO.setDueDate(parseStringToDate(value));
                        break;
                    case 12:
                        arTransDetailsDTO.setReferenceItemId(parseLong(value));
                        break;
                    case 13:
                        arTransDetailsDTO.setIsMoney(parseInteger(value) == 1);
                        break;
                    case 14:
                        arTransDetailsDTO.setBlockStatus(parseInteger(value));
                        break;
                    case 15:
                        arTransDetailsDTO.setIsExchangeRateDiff(parseInteger(value) == 1);
                        break;
                    case 16:
                        arTransDetailsDTO.setTransferAmount(parseBigDecimal(value));
                        break;
                    case 17:
                        arTransDetailsDTO.setIndexItem(parseInteger(value));
                        break;
                    default:
                        break;
                }
            }
            if (!ObjectUtils.isEmpty(arTransDetailsDTO.getId())) {
                arTransDetailsDTOS.add(arTransDetailsDTO);
            }
        }

        return arTransDetailsDTOS;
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

    private String validateARRequest(Long cid, String uid, CreateArTransHeaderDTO request) {
        StringBuilder message = new StringBuilder();
        if (Objects.isNull(request.getTransactionTypeId())) {
            message.append(errorMessage("transaction_type_id_is_null")).append(";");
        }
        if (Objects.isNull(request.getDocumentTypeId())) {
            message.append(errorMessage("document_type_id_is_null")).append(";");
        }
        if (Objects.isNull(request.getExchangeRateId())) {
            message.append(errorMessage("exchange_rate_id_is_null")).append(";");
        }
        if (Objects.isNull(request.getPostingDate())) {
            message.append(errorMessage("posting_date_is_null")).append(";");
        }
        if (Objects.isNull(request.getDocDate())) {
            message.append(errorMessage("doc_date_is_null")).append(";");
        }
        if (Objects.isNull(request.getSobId())) {
            message.append(errorMessage("sob_id_is_null")).append(";");
        }
        if (Objects.isNull(request.getPeriodId())) {
            message.append(errorMessage("period_id_is_null")).append(";");
        }
        if (request.getExchangeRate() == null) {
            message.append(errorMessage("exchange_rate_is_null")).append(";");
        }
        //moduleId
        if (Objects.isNull(request.getModuleId())) {
            message.append(errorMessage("module_id_is_null")).append(";");
        }
        if (Objects.isNull(request.getCustomerId())) {
            message.append(errorMessage("customer_id_is_null")).append(";");
        }
        if (Objects.isNull(request.getArDocType())) {
            message.append(errorMessage("doc_type_is_null")).append(";");
        }
        if (Objects.isNull(request.getCancelStatus())) {
            message.append(errorMessage("cancel_status_is_null")).append(";");
        }
        //postingType
        if (Objects.isNull(request.getPostingType())) {
            message.append(errorMessage("posting_type_is_null")).append(";");
        }else {
            List<ExtendPeriodDTO> periodDTO = erpMdModuleService.getPeriodByIdAndModuleId(cid, uid, request.getPeriodId(), request.getModuleId());
            for (var item : periodDTO) {
                if (!item.getIsOpen()) {
                    message.append(errorMessage("period_is_not_open")).append(";");
                }
            }
        }
        //validate account
        TransCoaDTO transCoaDTO = erpMdModuleService.getTransCoaBySobIdAndTransactionTypeId(cid, uid, request.getSobId(), request.getTransactionTypeId());
        if (transCoaDTO == null) {
            message.append(errorMessage("TransCoa-not-found-with-sobId-and-transTypeId")).append(";");
        }
        if (transCoaDTO.getGetAllAccount() != 1) {
            List<AccountDTO> accountDTO = erpMdModuleService.getAccountBySobIdAndTransTypeId(cid, uid, request.getSobId(), request.getTransactionTypeId());
            List<Long> accountIds = accountDTO.stream().map(AccountDTO::getId).collect(Collectors.toList());
            request.getItems().forEach(t -> {
                if(Objects.isNull(t.getAccountId())) {
                    message.append(errorMessage("account_id_is_null")).append(";");
                }
                if (!accountIds.contains(t.getAccountId())) {
                    message.append(errorMessage("account_id_is_not_exist_in_sob_and_transaction_type")).append(";");
                }
            });
        }

        //getBaseCurrency
        ExchangeRateDTO baseExchangeRate = erpMdModuleService.getBaseExchangeRate(cid, uid);

        Set<Long> listAccountIds = new HashSet<Long>();
        for (var item : request.getItems()) {
            if(item.getAccountId() != null){
                listAccountIds.add(item.getAccountId());
            }else {
                message.append(errorMessage("account_id_is_null")).append(";");
            }

            if (Objects.isNull(item.getClearingStatus())) {
                message.append(errorMessage("clearing_status_is_null")).append(";");
            }

            if (Objects.isNull(item.getCustomerId())) {
                message.append(errorMessage("customer_id_is_null")).append(";");
            }

            if (Objects.isNull(item.getBlockStatus())) {
                message.append(errorMessage("block_status_is_null")).append(";");
            }

            if (Objects.isNull(item.getIndexItem())) {
                message.append(errorMessage("index_is_null")).append(";");
            }
        }
        List<AccountDTO> accountIds = erpMdModuleService.listAccountByIds(cid, uid, listAccountIds );

        for (var accountId : accountIds ){
            if (!accountId.getCurrencyId().equals(baseExchangeRate.getFromCurrency())){
                if (!accountId.getCurrencyId().equals(request.getFromCurrencyId())){
                    message.append(errorMessage("currency-account-not-equals-currency-transaction")).append(";");
                }
            }
        }

        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        for (ArTransDetailsDTO arItem : request.getItems()) {
            //validate credit - debit = 0
            if (arItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                if (arItem.getLocalAmount() != null) {
                    debit = debit.add(arItem.getLocalAmount());
                }
            } else {
                if (arItem.getLocalAmount() != null) {
                    credit = credit.add(arItem.getLocalAmount());
                }
            }
        }
        if (debit.compareTo(BigDecimal.ZERO) == 0 || credit.compareTo(BigDecimal.ZERO) == 0) {
            message.append(errorMessage("debit_or_credit_is_zero")).append(";");
        }
        if (debit.subtract(credit).compareTo(BigDecimal.ZERO) != 0) {
            message.append(errorMessage("debit_and_credit_not_equal")).append(";");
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
