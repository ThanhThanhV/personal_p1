package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.*;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.request.CreateArTransHeaderDTO;
import com.xdp.erp.md.share.dto.*;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.utils.MapperUtils;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.ExcelCommon.*;
import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@RequiredArgsConstructor
public class ImportTransactionARService {


    private static final String[] HEADERS_IMPORT_TRANSACTION_HEADERS = {"id","approved_by",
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
            "is_exchange_rate_diff", "transfer_amount", "index", "segment01", "segment02", "segment03", "segment04", "segment05", "segment06",
            "segment07", "segment08", "segment09", "segment10"};

    private static final String HEADER_SHEET_NAME = "ar_trans_header";

    private static final String DETAIL_SHEET_NAME = "ar_trans_details";

    private final ArTransHeaderService arTransHeaderService;

    private final ErpMdModuleService erpMdModuleService;

    private final ExecutorService executorService;

    public ResponseEntity<ByteArrayResource> handleImportARTrans(Long cid, String uid, MultipartFile inputFile) throws IOException {
        List<ArTransHeaderDTO> arTransHeaderDTOS = importTransAR(cid, uid, inputFile);
        List<ArTransDetailsDTO> arTransDetailsDTOS = importTransDetailAR(cid, uid, inputFile);

        List<DocumentTypeDTO> documentTypeDTOS = erpMdModuleService.getAllDocumentType(cid, uid);


        ExchangeRateDTO baseExchangeRate = erpMdModuleService.getBaseExchangeRate(cid, uid);
        Long fromCurrency = baseExchangeRate.getFromCurrency();
        List<ExtendPeriodDTO> extendPeriodDTOS = erpMdModuleService.getAllPeriod(cid, uid);
        List<ExtendTransCoaDTO> transCoaDTOS = erpMdModuleService.getAllExtendTransCoa(cid, uid);
        List<ExtendAccountDTO> extendAccountDTOS = erpMdModuleService.getAllExtendAccount(cid, uid);

        ExtendSalePersonDTO salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);
        Set<Long> accountRevenueCost = getAccountIdsByType(extendAccountDTOS, Constants.ACCOUNT_TYPE_REVENUE_COST);
        Set<Long> accountExpense = getAccountIdsByType(extendAccountDTOS, Constants.ACCOUNT_TYPE_EXPENSE_ITEM);

        List<ImportTransResult> importTransResult = new ArrayList<>();
        for (ArTransHeaderDTO arTransHeaderDTO : arTransHeaderDTOS) {
            CreateArTransHeaderDTO createArTransHeaderDTO = MapperUtils.map(arTransHeaderDTO, CreateArTransHeaderDTO.class);
            List<ArTransDetailsDTO> items = arTransDetailsDTOS.stream().filter(dt -> dt.getArTransHeaderId().equals(createArTransHeaderDTO.getId()))
                    .collect(Collectors.toList());
            createArTransHeaderDTO.setItems(items);

            DocumentTypeDTO documentTypeDTO = documentTypeDTOS.stream().filter(dt -> dt.getId().equals(createArTransHeaderDTO.getDocumentTypeId()))
                    .findFirst().orElse(new DocumentTypeDTO());
            createArTransHeaderDTO.setInvoiceFormatId(documentTypeDTO.getInvoiceFormatId());

            executorService.execute(() -> createARTrans(cid, uid, createArTransHeaderDTO, importTransResult,
                    fromCurrency, extendPeriodDTOS, transCoaDTOS, extendAccountDTOS,
                    salePersonDTO, accountRevenueCost, accountExpense));
        }
        return createResultSheet(importTransResult, HEADER_SHEET_NAME);
    }

    private void createARTrans(Long cid, String uid, CreateArTransHeaderDTO createArTransHeaderDTO,
                               List<ImportTransResult> glTransResults,
                               Long fromCurrency,
                               List<ExtendPeriodDTO> extendPeriodDTOS,
                               List<ExtendTransCoaDTO> transCoaDTOS,
                               List<ExtendAccountDTO> extendAccountDTOS,
                               ExtendSalePersonDTO salePersonDTO,
                               Set<Long> accountRevenueCost,
                               Set<Long> accountExpense) {
        ImportTransResult importTransResult = new ImportTransResult(createArTransHeaderDTO.getId(), "Success");
        try {
            String message = validateARRequest(cid, uid, createArTransHeaderDTO,
                    fromCurrency, extendPeriodDTOS, transCoaDTOS, extendAccountDTOS);
            ImportTransResult importArTransResult = new ImportTransResult(createArTransHeaderDTO.getId(), "Success");
            if (ObjectUtils.isEmpty(message)) {
                ArTransHeaderDTO arTransHeader = arTransHeaderService.createForImport(cid, uid, createArTransHeaderDTO,
                        salePersonDTO, accountRevenueCost, accountExpense);
                arTransHeaderService.createGlForImport(cid, uid, arTransHeader, salePersonDTO, accountRevenueCost, accountExpense);
            } else {
                importArTransResult.setMessageError(message);
            }
        } catch (Exception e) {
            importTransResult.setMessageError(e.getMessage());
        }
        glTransResults.add(importTransResult);
    }

    private String validateARRequest(Long cid, String uid,
                                     CreateArTransHeaderDTO request,
                                     Long fromCurrency,
                                     List<ExtendPeriodDTO> extendPeriodDTOS,
                                     List<ExtendTransCoaDTO> transCoaDTOS,
                                     List<ExtendAccountDTO> extendAccountDTOS) {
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
        } else {
//            List<ExtendPeriodDTO> periodDTO = extendPeriodDTOS.stream().filter(p -> p.getId().equals(request.getPeriodId())).collect(Collectors.toList());
//            for (var item : periodDTO) {
//                if (!item.getIsOpen()) {
//                    message.append(errorMessage("period_not_open")).append(";");
//                }
//            }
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

        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        for (var item : request.getItems()) {
            if (item.getAccountId() == null){
                message.append(errorMessage("account_id_null")).append(";");
            } else {
                if (transCoaDTO != null && transCoaDTO.getGetAllAccount() != 1) {
                    if (!accountIds.contains(item.getAccountId())) {
                        message.append(errorMessage("accountId_not_exist_in_sob_and_trans_type")).append(";");
                    }
                }
                ExtendAccountDTO accountDTO = accountDTOs.stream().filter(a -> a.getId().equals(item.getAccountId())).findFirst().orElse(null);
                if (accountDTO != null) {
                    if (!accountDTO.getCurrencyId().equals(fromCurrency)){
                        if (!accountDTO.getCurrencyId().equals(request.getFromCurrencyId())){
                            message.append(errorMessage("currency-account-not-equals-currency-transaction")).append(";");
                        }
                    }
                }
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

            //validate credit - debit = 0
            if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                if (item.getLocalAmount() != null) {
                    debit = debit.add(item.getLocalAmount());
                }
            } else {
                if (item.getLocalAmount() != null) {
                    credit = credit.add(item.getLocalAmount());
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
                        arTransHeaderDTO.setApprovedBy(value);
                        break;
                    case 2:
                        arTransHeaderDTO.setApprovedDate(parseStringToDate(value));
                        break;
                    case 3:
                        arTransHeaderDTO.setCreditAmount(parseBigDecimal(value));
                        break;
                    case 4:
                        arTransHeaderDTO.setCustomerId(parseLong(value));
                        break;
                    case 5:
                        arTransHeaderDTO.setDebitAmount(parseBigDecimal(value));
                        break;
                    case 6:
                        arTransHeaderDTO.setDescription(value);
                        break;
                    case 7:
                        arTransHeaderDTO.setDocDate(parseStringToDate(value));
                        break;
                    case 8:
                        arTransHeaderDTO.setDocumentTypeId(parseLong(value));
                        break;
                    case 9:
                        arTransHeaderDTO.setDueDate(parseStringToDate(value));
                        break;
                    case 10:
                        arTransHeaderDTO.setExchangeRateId(parseLong(value));
                        break;
                    case 11:
                        arTransHeaderDTO.setInternalTransaction(parseInteger(value));
                        break;
                    case 12:
                        arTransHeaderDTO.setInternalUnit(parseLong(value));
                        break;
                    case 13:
                        arTransHeaderDTO.setModuleId(parseLong(value));
                        break;
                    case 14:
                        arTransHeaderDTO.setOrganizationId(parseLong(value));
                        break;
                    case 15:
                        arTransHeaderDTO.setPeriodId(parseLong(value));
                        break;
                    case 16:
                        arTransHeaderDTO.setPostingDate(parseStringToDate(value));
                        break;
                    case 17:
                        arTransHeaderDTO.setPostingType(parseInteger(value));
                        break;
                    case 18:
                        arTransHeaderDTO.setReferenceDocument(value);
                        break;
                    case 19:
                        arTransHeaderDTO.setSalePersonId(parseLong(value));
                        break;
                    case 20:
                        arTransHeaderDTO.setSobId(parseLong(value));
                        break;
                    case 21:
                        arTransHeaderDTO.setTaxCal(parseInteger(value));
                        break;
                    case 22:
                        arTransHeaderDTO.setTaxId(parseLong(value));
                        break;
                    case 23:
                        arTransHeaderDTO.setTermId(parseLong(value));
                    case 24:
                        arTransHeaderDTO.setTransStage(parseInteger(value));
                        break;
                    case 25:
                        arTransHeaderDTO.setTransactionTypeId(parseLong(value));
                        break;
                    case 26:
                        arTransHeaderDTO.setBaseLineDate(parseStringToDate(value));
                        break;
                    case 27:
                        arTransHeaderDTO.setExchangeRate(parseBigDecimal(value));
                        break;
                    case 28:
                        arTransHeaderDTO.setArDocType(parseInteger(value));
                        break;
                    case 29:
                        arTransHeaderDTO.setDiscountAmount(parseBigDecimal(value));
                        break;
                    case 30:
                        arTransHeaderDTO.setHouseBankId(parseLong(value));
                        break;
                    case 31:
                        arTransHeaderDTO.setPaymentAmount(parseBigDecimal(value));
                        break;
                    case 32:
                        arTransHeaderDTO.setPaymentMethod(parseInteger(value));
                        break;
                    case 33:
                        arTransHeaderDTO.setSalePersonIdReceive(parseLong(value));
                        break;
                    case 34:
                        arTransHeaderDTO.setFromCurrencyId(parseLong(value));
                    case 35:
                        arTransHeaderDTO.setFiscalYearId(parseLong(value));
                        break;
                    case 36:
                        arTransHeaderDTO.setIsClearing(parseInteger(value) == 1);
                        break;
                    case 37:
                        arTransHeaderDTO.setClearingHeaderId(parseLong(value));
                        break;
                    case 38:
                        arTransHeaderDTO.setCancelStatus(parseInteger(value));
                        break;
                    case 39:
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
                    case 18:
                        arTransDetailsDTO.setSegment01(parseLong(value));
                        break;
                    case 19:
                        arTransDetailsDTO.setSegment02(parseLong(value));
                        break;
                    case 20:
                        arTransDetailsDTO.setSegment03(parseLong(value));
                        break;
                    case 21:
                        arTransDetailsDTO.setSegment04(parseLong(value));
                        break;
                    case 22:
                        arTransDetailsDTO.setSegment05(parseLong(value));
                        break;
                    case 23:
                        arTransDetailsDTO.setSegment06(parseLong(value));
                        break;
                    case 24:
                        arTransDetailsDTO.setSegment07(parseLong(value));
                        break;
                    case 25:
                        arTransDetailsDTO.setSegment08(parseLong(value));
                        break;
                    case 26:
                        arTransDetailsDTO.setSegment09(parseLong(value));
                        break;
                    case 27:
                        arTransDetailsDTO.setSegment10(parseLong(value));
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
