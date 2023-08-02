package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ExtendAccountDTO;
import com.xdp.erp.accounting.dto.ExtendTransCoaDTO;
import com.xdp.erp.accounting.dto.ImportGlTransResult;
import com.xdp.erp.accounting.dto.oldMd.GlTransDetailsDTO;
import com.xdp.erp.accounting.dto.oldMd.GlTransHeaderDTO;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.request.oldMd.CreateGlTransHeader;
import com.xdp.erp.md.share.dto.*;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.utils.MapperUtils;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.ExcelCommon.*;
import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@RequiredArgsConstructor
public class ImportTransactionService {

    private final Logger logger = org.slf4j.LoggerFactory.getLogger(ImportTransactionService.class);

    private static final String[] HEADERS_IMPORT_TRANSACTION_HEADERS = {"id","approved_by",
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

    private final ExecutorService executorService;

    public ResponseEntity<ByteArrayResource> handleImportGlTrans(Long cid, String uid, MultipartFile inputFile) throws IOException {
        logger.info("Start import transaction at {}", System.currentTimeMillis());
        List<GlTransHeaderDTO> glTransHeaderDTOS = importTransGL(cid, uid, inputFile);
        logger.info("Import gl transaction done at {}", System.currentTimeMillis());
        List<GlTransDetailsDTO> glTransDetailsDTOS = importTransDetailGl(cid, uid, inputFile);
        logger.info("Import gl detail done at {}", System.currentTimeMillis());

        //Get all md data
        logger.info("Get all md data at {}", System.currentTimeMillis());

        List<DocumentTypeDTO> documentTypeDTOS = erpMdModuleService.getAllDocumentType(cid, uid);
        ExchangeRateDTO baseExchangeRate = erpMdModuleService.getBaseExchangeRate(cid, uid);
        Long fromCurrency = baseExchangeRate.getFromCurrency();
        List<ExtendPeriodDTO> extendPeriodDTOS = erpMdModuleService.getAllPeriod(cid, uid);
        List<ExtendTransCoaDTO> transCoaDTOS = erpMdModuleService.getAllExtendTransCoa(cid, uid);
        List<ExtendAccountDTO> extendAccountDTOS = erpMdModuleService.getAllExtendAccount(cid, uid);
        ExtendSalePersonDTO salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);
        Set<Long> accountRevenueCost = getAccountIdsByType(extendAccountDTOS, Constants.ACCOUNT_TYPE_REVENUE_COST);
        Set<Long> accountExpense = getAccountIdsByType(extendAccountDTOS, Constants.ACCOUNT_TYPE_EXPENSE_ITEM);

        logger.info("Get all md done at {}", System.currentTimeMillis());

        List<ImportGlTransResult> importTransResult = new ArrayList<>();
        Map<Long, Long> glIdMap = new HashMap<>();

        logger.info("Starting create gl at {}", System.currentTimeMillis());
        for (GlTransHeaderDTO glTransHeaderDTO : glTransHeaderDTOS) {
            CreateGlTransHeader createGlTransHeader = MapperUtils.map(glTransHeaderDTO, CreateGlTransHeader.class);
            List<GlTransDetailsDTO> items = glTransDetailsDTOS.stream().filter(dt -> dt.getGlTransHeaderId().equals(glTransHeaderDTO.getId()))
                    .collect(Collectors.toList());
            createGlTransHeader.setItems(items);

            DocumentTypeDTO documentTypeDTO = documentTypeDTOS.stream().filter(dt -> dt.getId().equals(glTransHeaderDTO.getDocumentTypeId()))
                    .findFirst().orElse(new DocumentTypeDTO());
            createGlTransHeader.setInvoiceFormatId(documentTypeDTO.getInvoiceFormatId());

            executorService.execute(() -> createGLTrans(cid, uid, createGlTransHeader,
                    importTransResult, fromCurrency, extendPeriodDTOS, transCoaDTOS, extendAccountDTOS,
                    salePersonDTO, accountRevenueCost, accountExpense, glIdMap));
        }
        logger.info("End create gl at {}", System.currentTimeMillis());

        try {
            executorService.awaitTermination(Long.MAX_VALUE, TimeUnit.NANOSECONDS);
        } catch (InterruptedException e) {
            logger.error("Error when import transaction", e);
        }
        Set<Long> createdGlIds = new HashSet<>(glIdMap.values());
        List<GlTransHeader> glTransHeaders = glTransHeaderService.getByListIds(createdGlIds);
        glTransHeaders.forEach(gl -> {
            if (gl.getEditFromId() != null) {
                gl.setEditFromId(glIdMap.get(gl.getEditFromId()));
            }
        });
        return exportExcelError(importTransResult);
    }

    private void createGLTrans(Long cid, String uid, CreateGlTransHeader createGlTransHeader,
                               List<ImportGlTransResult> glTransResults,
                               Long fromCurrency,
                               List<ExtendPeriodDTO> extendPeriodDTOS,
                               List<ExtendTransCoaDTO> transCoaDTOS,
                               List<ExtendAccountDTO> extendAccountDTOS,
                               ExtendSalePersonDTO salePersonDTO,
                               Set<Long> accountRevenueCost,
                               Set<Long> accountExpense,
                               Map<Long, Long> glIdMap) {
        ImportGlTransResult importGlTransResult = new ImportGlTransResult(createGlTransHeader.getId(), "Success");
        try {
            String message = validateCreateGlTransRequest(cid, uid, createGlTransHeader,
                    fromCurrency, extendPeriodDTOS, transCoaDTOS, extendAccountDTOS);
            importGlTransResult = new ImportGlTransResult(createGlTransHeader.getId(), "Success");
            if (ObjectUtils.isEmpty(message)) {
                GlTransHeaderDTO createdGl = glTransHeaderService.createGLForImport(cid, uid, createGlTransHeader,
                        salePersonDTO, accountRevenueCost, accountExpense);
                glIdMap.put(createGlTransHeader.getId(), createdGl.getId());
            } else {
                importGlTransResult.setMessageError(message);
            }
        } catch (Exception e) {
            importGlTransResult.setMessageError(e.getMessage());
        }
        glTransResults.add(importGlTransResult);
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
                        glTransHeaderDTO.setApprovedBy(value);
                        break;
                    case 2:
                        glTransHeaderDTO.setApprovedDate(parseStringToDate(value));
                        break;
                    case 3:
                        glTransHeaderDTO.setDescription(value);
                        break;
                    case 4:
                        glTransHeaderDTO.setDocDate(parseStringToDate(value));
                        break;
                    case 5:
                        glTransHeaderDTO.setDocumentTypeId(parseLong(value));
                        break;
                    case 6:
                        glTransHeaderDTO.setEditFromId(parseLong(value));
                        break;
                    case 7:
                        glTransHeaderDTO.setExchangeRate(parseBigDecimal(value));
                        break;
                    case 8:
                        glTransHeaderDTO.setExchangeRateId(parseLong(value));
                        break;
                    case 9:
                        glTransHeaderDTO.setFiscalYearId(parseLong(value));
                        break;
                    case 10:
                        glTransHeaderDTO.setFromCurrencyId(parseLong(value));
                        break;
                    case 11:
                        glTransHeaderDTO.setFuncId(parseLong(value));
                        break;
                    case 12:
                        glTransHeaderDTO.setFuncType(parseInteger(value));
                        break;
                    case 13:
                        glTransHeaderDTO.setModuleId(parseLong(value));
                        break;
                    case 14:
                        glTransHeaderDTO.setPeriodId(parseLong(value));
                        break;
                    case 15:
                        glTransHeaderDTO.setPostingDate(parseStringToDate(value));
                        break;
                    case 16:
                        glTransHeaderDTO.setPostingType(parseInteger(value));
                        break;
                    case 17:
                        glTransHeaderDTO.setReferenceDocument(value);
                        break;
                    case 18:
                        glTransHeaderDTO.setSalePersonId(parseLong(value));
                        break;
                    case 19:
                        glTransHeaderDTO.setSobId(parseLong(value));
                        break;
                    case 20:
                        glTransHeaderDTO.setTransactionStage(parseInteger(value));
                        break;
                    case 21:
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
        createResultSheet(transErrors, workbook);

        return createOutputFile(workbook, filename);
    }

    private void createResultSheet(List<ImportGlTransResult> transErrors, Workbook workbook) {
        Sheet headerSheet = workbook.createSheet(HEADER_SHEET_NAME);
        Row headerRow = headerSheet.createRow(0);
        Cell cellId = headerRow.createCell(0);
        cellId.setCellValue("Id");
        Cell cell = headerRow.createCell(1);
        cell.setCellValue("Error Message");

        int rowIdx = 1;
        for (ImportGlTransResult glTransError : transErrors) {
            Row row = headerSheet.createRow(rowIdx++);
            row.createCell(0).setCellValue(setValue(glTransError.getGlTransId()));
            row.createCell(1).setCellValue(setValue(glTransError.getMessageError()));
        }
        int numberOfColumn = headerSheet.getRow(0).getPhysicalNumberOfCells();
        autosizeColumn(headerSheet , numberOfColumn);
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

    private String validateCreateGlTransRequest(Long cid, String uid, CreateGlTransHeader request,
                                                Long fromCurrency,
                                                List<ExtendPeriodDTO> extendPeriodDTOS,
                                                List<ExtendTransCoaDTO> transCoaDTOS,
                                                List<ExtendAccountDTO> extendAccountDTOS) {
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
//            List<ExtendPeriodDTO> periodDTO = extendPeriodDTOS.stream().filter(p -> p.getId().equals(request.getPeriodId())).collect(Collectors.toList());
//            for (var item : periodDTO) {
//                if (!item.getIsOpen()) {
//                    message.append(errorMessage("period_not_open")).append(";");
//                }
//            }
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
        ExtendTransCoaDTO transCoaDTO = transCoaDTOS.stream().filter(p -> p.getSobId().equals(request.getSobId())
                && p.getTransactionTypeId().equals(request.getTransactionTypeId())).findFirst().orElse(null);
        if (transCoaDTO == null) {
            message.append(errorMessage("TransCoa-not-found-with-sobId-and-transTypeId")).append(";");
        }

        List<ExtendAccountDTO> accountDTOs = extendAccountDTOS.stream().filter(p -> p.getSobId().equals(request.getSobId())
                && p.getTransactionTypeId().equals(request.getTransactionTypeId())).collect(Collectors.toList());
        Set<Long> accountIds = accountDTOs.stream().map(ExtendAccountDTO::getId).collect(Collectors.toSet());

        for (var item : request.getItems()) {
            if(item.getAccountId() != null) {
                if (transCoaDTO != null && transCoaDTO.getGetAllAccount() != 1) {
                    if (!accountIds.contains(item.getAccountId())) {
                        message.append(errorMessage("accountId_not_exist_in_sob_and_trans_type")).append(";");
                    }
                }
                ExtendAccountDTO accountDTO = accountDTOs.stream().filter(a -> a.getId().equals(item.getAccountId())).findFirst().orElse(null);
                if (accountDTO != null) {
                    if (accountDTO.getReconAccountType() != null && request.getFuncType() == 0){
                        message.append(errorMessage("recon-account-is-not-posting")).append(";");
                    }
                    if (!accountDTO.getCurrencyId().equals(fromCurrency)){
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

    private Set<Long> getAccountIdsByType(List<ExtendAccountDTO> accountDTOS, Integer type) {
        Set<Long> accountIds = new HashSet<>();
        for (ExtendAccountDTO accountDTO : accountDTOS) {
            if (accountDTO.getAccountType().equals(type)) {
                accountIds.add(accountDTO.getId());
            }
        }
        return accountIds;
    }
}
