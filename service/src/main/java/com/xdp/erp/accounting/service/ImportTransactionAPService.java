package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ApTransDetailDTO;
import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
import com.xdp.erp.accounting.dto.ExtendAccountDTO;
import com.xdp.erp.accounting.dto.ExtendTransCoaDTO;
import com.xdp.erp.accounting.request.CreateApTransHeaderDTO;
import com.xdp.erp.md.share.base.XDPBaseDTO;
import com.xdp.erp.md.share.dto.*;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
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
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.ExcelCommon.*;
import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@RequiredArgsConstructor
public class ImportTransactionAPService {


    private static final String[] HEADERS_IMPORT_TRANSACTION_HEADERS = {"id","ap_doc_type","approved_by",
            "approved_date","base_line_date","cancel_status","cit_tax_id","clearing_header_id",
            "description","discount_amount","doc_date","document_type_id","due_date","exchange_rate","exchange_rate_id",
            "fiscal_year_id", "from_currency_id","house_bank_id","internal_transaction","internal_unit","invoice_id",
            "is_clearing","is_payment_block","module_id", "payment_amount","payment_method","period_id","posting_date",
            "posting_type","reference_document","root_document_number","sale_person_id","sale_person_id_receive","sob_id",
            "tax_cal", "term_id", "trans_stage","transaction_type_id","vat_tax_id","vendor_id", "account_bank"};

    private static final String[] HEADERS_IMPORT_TRANSACTION_DETAILS = {"id","account_id",
            "ap_trans_header_id","base_amount","description","local_amount","record_type","vendor_id","clearing_status",
            "customer_id", "document_number_header", "due_date", "reference_item_id", "is_money", "block_status",
            "is_exchange_rate_diff", "transfer_amount", "index_item", "segment01", "segment02", "segment03", "segment04", "segment05", "segment06",
            "segment07", "segment08", "segment09", "segment10"};

    private static final String HEADER_SHEET_NAME = "ap_trans_header";

    private static final String DETAIL_SHEET_NAME = "ap_trans_details";

    private final ApTransHeaderService apTransHeaderService;

    private final ErpMdModuleService erpMdModuleService;

    private final ImportLogService importLogService;

    private final ExecutorService executorService;


    public void handleImportAPTrans(Long cid, String uid, MultipartFile inputFile) throws IOException {
        List<ApTransHeaderDTO> apTransHeaderDTOS = importTransAP(cid, uid, inputFile);
        List<ApTransDetailDTO> apTransDetailsDTOS = importTransDetailAP(cid, uid, inputFile);

        List<DocumentTypeDTO> documentTypeDTOS = erpMdModuleService.getAllDocumentType(cid, uid);


        ExchangeRateDTO baseExchangeRate = erpMdModuleService.getBaseExchangeRate(cid, uid);
        Long fromCurrency = baseExchangeRate.getFromCurrency();
        List<ExtendPeriodDTO> extendPeriodDTOS = erpMdModuleService.getAllPeriod(cid, uid);
        List<ExtendTransCoaDTO> transCoaDTOS = erpMdModuleService.getAllExtendTransCoa(cid, uid);
        List<ExtendAccountDTO> extendAccountDTOS = erpMdModuleService.getAllExtendAccount(cid, uid);

        ExtendSalePersonDTO salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);
        Set<Long> accountRevenueCost = getAccountIdsByType(extendAccountDTOS, Constants.ACCOUNT_TYPE_REVENUE_COST);
        Set<Long> accountExpense = getAccountIdsByType(extendAccountDTOS, Constants.ACCOUNT_TYPE_EXPENSE_ITEM);

        List<AccountDTO> listAccountCustomer = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.customer.v());
        List<AccountDTO> listAccountVendor = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.vendor.v());

        for (ApTransHeaderDTO apTransHeaderDTO : apTransHeaderDTOS) {
            CreateApTransHeaderDTO createApTransHeaderDTO = MapperUtils.map(apTransHeaderDTO, CreateApTransHeaderDTO.class);
            List<ApTransDetailDTO> items = apTransDetailsDTOS.stream().filter(dt -> dt.getApTransHeaderId().equals(createApTransHeaderDTO.getId()))
                    .collect(Collectors.toList());
            createApTransHeaderDTO.setItems(items);
            DocumentTypeDTO documentTypeDTO = documentTypeDTOS.stream().filter(dt -> dt.getId().equals(createApTransHeaderDTO.getDocumentTypeId()))
                    .findFirst().orElse(new DocumentTypeDTO());
            createApTransHeaderDTO.setInvoiceFormatId(documentTypeDTO.getInvoiceFormatId());

            executorService.submit(() ->  createAPTrans(cid, uid, createApTransHeaderDTO,
                    fromCurrency, extendPeriodDTOS, transCoaDTOS, extendAccountDTOS,
                    salePersonDTO, accountRevenueCost, accountExpense, listAccountCustomer, listAccountVendor));
        }
    }

    private void createAPTrans(Long cid, String uid, CreateApTransHeaderDTO createApTransHeaderDTO,
                               Long fromCurrency,
                               List<ExtendPeriodDTO> extendPeriodDTOS,
                               List<ExtendTransCoaDTO> transCoaDTOS,
                               List<ExtendAccountDTO> extendAccountDTOS,
                               ExtendSalePersonDTO salePersonDTO,
                               Set<Long> accountRevenueCost,
                               Set<Long> accountExpense,
                               List<AccountDTO> listAccountCustomer,
                               List<AccountDTO> listAccountVendor) {
        String message = "";
        Long apTransId = null;
        try {
            message = validateAPRequest(cid, uid, createApTransHeaderDTO,
                    fromCurrency, extendPeriodDTOS, transCoaDTOS, extendAccountDTOS);
            if (ObjectUtils.isEmpty(message)) {
                ApTransHeaderDTO apTransHeader = apTransHeaderService.createForImport(cid, uid, createApTransHeaderDTO, salePersonDTO, accountRevenueCost, accountExpense, listAccountCustomer, listAccountVendor);
                message = "success";
                apTransId = apTransHeader.getId();
                apTransHeaderService.createGlForImport(cid, uid, apTransHeader, salePersonDTO, accountRevenueCost, accountExpense);
            }
        } catch (Exception e) {
            message = "DEV_ERROR";
        }
        importLogService.saveImportLog(cid, uid, createApTransHeaderDTO.getId(), apTransId, Constants.MODULE_ID.AP.v().intValue(), message);
    }

    private String validateAPRequest(Long cid, String uid,
                                     CreateApTransHeaderDTO request,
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
        if (Objects.isNull(request.getVendorId())) {
            message.append(errorMessage("vendor_id_is_null")).append(";");
        }
        if (Objects.isNull(request.getApDocType())) {
            message.append(errorMessage("doc_type_is_null")).append(";");
        }
        if (Objects.isNull(request.getCancelStatus())) {
            message.append(errorMessage("cancel_status_is_null")).append(";");
        }

        //postingType
        if (Objects.isNull(request.getPostingType())) {
            message.append(errorMessage("posting_type_is_null")).append(";");
        } else {
            List<ExtendPeriodDTO> periodDTO = extendPeriodDTOS.stream().filter(p -> p.getId().equals(request.getPeriodId())).collect(Collectors.toList());
            for (var item : periodDTO) {
                if (!item.getIsOpen()) {
                    message.append(errorMessage("period_not_open")).append(";");
                }
            }
        }
        //validate account
        ExtendTransCoaDTO transCoaDTO = transCoaDTOS.stream().filter(p -> p.getSobId().equals(request.getSobId())
                && p.getTransactionTypeId().equals(request.getTransactionTypeId())).findFirst().orElse(null);
        if (transCoaDTO == null) {
            message.append(errorMessage("TransCoa-not-found-with-sobId-and-transTypeId")).append(";");////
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
            if (item.getLocalAmount() == null || item.getLocalAmount().compareTo(BigDecimal.ZERO) == 0) {
                String msg = "local_amount_"+ item.getId()+"_is_null_or_zero";
                message.append(msg).append(";");
            }

            if (Objects.isNull(item.getClearingStatus())) {
                String msg = "clearing_status_"+ item.getId()+"_is_null";
                message.append(msg).append(";");
            }

            if (Objects.isNull(item.getVendorId())) {
                String msg = "vendor_id_"+ item.getId()+"_is_null";
                message.append(msg).append(";");
            }

            if (Objects.isNull(item.getBlockStatus())) {
                String msg = "block_status_"+ item.getId()+"_is_null";
                message.append(msg).append(";");
            }

            if (Objects.isNull(item.getIndexItem())) {
                String msg = "index_"+ item.getId()+"_is_null";
                message.append(msg).append(";");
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

//        if (debit.compareTo(BigDecimal.ZERO) == 0 || credit.compareTo(BigDecimal.ZERO) == 0) {
//            message.append(errorMessage("debit_or_credit_is_zero")).append(";");
//        }
        if (debit.subtract(credit).compareTo(BigDecimal.ZERO) != 0) {
            message.append(errorMessage("debit_and_credit_not_equal")).append(";");///
        }
        return message.toString();
    }


    public ResponseEntity<ByteArrayResource> getTemplateAP(Long cid, String uid) throws IOException {
        String filename = "Template_Import_AP.xlsx";
        return exportTemplateExample(cid, uid, filename, HEADER_SHEET_NAME, HEADERS_IMPORT_TRANSACTION_HEADERS,
                DETAIL_SHEET_NAME, HEADERS_IMPORT_TRANSACTION_DETAILS);
    }



    private List<ApTransHeaderDTO> importTransAP(Long cid, String uid, MultipartFile inputFile) throws IOException {
        List<ApTransHeaderDTO> apTransHeaderList = new ArrayList<>();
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
            if (!hasData(currentRow)) {
                continue;
            }
            Iterator<Cell> cellInRow = currentRow.iterator();
            //Create new transaction
            ApTransHeaderDTO apTransHeaderDTO = new ApTransHeaderDTO();
            DataFormatter formatter = new DataFormatter();
            while (cellInRow.hasNext()) {
                Cell currentCell = cellInRow.next();
                int cellIdx = currentCell.getColumnIndex();
                String value = getDataFromCellString(formatter, currentCell);
                switch (cellIdx) {
                    case 0:
                        apTransHeaderDTO.setId(parseLong(value));
                        break;
                    case 1:
                        apTransHeaderDTO.setApDocType(parseInteger(value));
                        break;
                    case 2:
                        apTransHeaderDTO.setApproveBy(value);
                        break;
                    case 3:
                        apTransHeaderDTO.setApproveDate(parseStringToDate(value));
                        break;
                    case 4:
                        apTransHeaderDTO.setBaseLineDate(parseStringToDate(value));
                        break;
                    case 5:
                        apTransHeaderDTO.setCancelStatus(parseInteger(value));
                        break;
                    case 6:
                        apTransHeaderDTO.setCitTaxId(parseLong(value));
                        break;
                    case 7:
                        apTransHeaderDTO.setClearingHeaderId(parseLong(value));
                        break;
                    case 8:
                        apTransHeaderDTO.setDescription(value);
                        break;
                    case 9:
                        apTransHeaderDTO.setDiscountAmount(parseBigDecimal(value));
                        break;
                    case 10:
                        apTransHeaderDTO.setDocDate(parseStringToDate(value));
                        break;
                    case 11:
                        apTransHeaderDTO.setDocumentTypeId(parseLong(value));
                        break;
                    case 12:
                        apTransHeaderDTO.setDueDate(parseStringToDate(value));
                        break;
                    case 13:
                        apTransHeaderDTO.setExchangeRate(parseBigDecimal(value));
                        break;
                    case 14:
                        apTransHeaderDTO.setExchangeRateId(parseLong(value));
                        break;
                    case 15:
                        apTransHeaderDTO.setFiscalYearId(parseLong(value));
                        break;
                    case 16:
                        apTransHeaderDTO.setFromCurrencyId(parseLong(value));
                        break;
                    case 17:
                        apTransHeaderDTO.setHouseBankId(parseLong(value));
                        break;
                    case 18:
                        apTransHeaderDTO.setInternalTransaction(parseInteger(value) == 1);
                        break;
                    case 19:
                        apTransHeaderDTO.setInternalUnit(parseLong(value));
                        break;
                    case 20:
                        apTransHeaderDTO.setInvoiceId(parseLong(value));
                        break;
                    case 21:
                        apTransHeaderDTO.setIsClearing(parseInteger(value) == 1);
                        break;
                    case 22:
                        apTransHeaderDTO.setIsPaymentBlock(parseInteger(value) == 1);
                        break;
                    case 23:
                        apTransHeaderDTO.setModuleId(parseLong(value));
                    case 24:
                        apTransHeaderDTO.setPaymentAmount(parseBigDecimal(value));
                        break;
                    case 25:
                        apTransHeaderDTO.setPaymentMethod(parseInteger(value));
                        break;
                    case 26:
                        apTransHeaderDTO.setPeriodId(parseLong(value));
                        break;
                    case 27:
                        apTransHeaderDTO.setPostingDate(parseStringToDate(value));
                        break;
                    case 28:
                        apTransHeaderDTO.setPostingType(parseInteger(value));
                        break;
                    case 29:
                        apTransHeaderDTO.setReferenceDocument(value);
                        break;
                    case 30:
                        apTransHeaderDTO.setRootDocumentNumber(value);
                        break;
                    case 31:
                        apTransHeaderDTO.setSalePersonId(parseLong(value));
                        break;
                    case 32:
                        apTransHeaderDTO.setSalePersonIdReceive(parseLong(value));
                        break;
                    case 33:
                        apTransHeaderDTO.setSobId(parseLong(value));
                        break;
                    case 34:
                        apTransHeaderDTO.setTaxCal(parseInteger(value) == 1);
                    case 35:
                        apTransHeaderDTO.setTermId(parseLong(value));
                        break;
                    case 36:
                        apTransHeaderDTO.setTransStage(parseInteger(value));
                        break;
                    case 37:
                        apTransHeaderDTO.setTransactionTypeId(parseLong(value));
                        break;
                    case 38:
                        apTransHeaderDTO.setVatTaxId(parseLong(value));
                        break;
                    case 39:
                        apTransHeaderDTO.setVendorId(parseLong(value));
                        break;
                    case 40:
                        apTransHeaderDTO.setAccountBank(parseLong(value));
                        break;
                    default:
                        break;
                }
            }
            if (!ObjectUtils.isEmpty(apTransHeaderDTO.getId())) {
                apTransHeaderList.add(apTransHeaderDTO);
            }
        }
        return apTransHeaderList;
    }

    private List<ApTransDetailDTO> importTransDetailAP(Long cid, String uid, MultipartFile inputFile) throws IOException {
        List<ApTransDetailDTO> apTransDetailsDTOS = new ArrayList<>();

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
            if (!hasData(currentRow)) {
                continue;
            }
            Iterator<Cell> cellInRow = currentRow.iterator();
            //Create new transaction
            ApTransDetailDTO apTransDetailsDTO = new ApTransDetailDTO();
            DataFormatter formatter = new DataFormatter();
            while (cellInRow.hasNext()) {
                Cell currentCell = cellInRow.next();
                int cellIdx = currentCell.getColumnIndex();
                String value = getDataFromCellString(formatter, currentCell);
                switch (cellIdx) {
                    case 0:
                        apTransDetailsDTO.setId(parseLong(value));
                        break;
                    case 1:
                        apTransDetailsDTO.setAccountId(parseLong(value));
                        break;
                    case 2:
                        apTransDetailsDTO.setApTransHeaderId(parseLong(value));
                        break;
                    case 3:
                        apTransDetailsDTO.setBaseAmount(parseBigDecimal(value));
                        break;
                    case 4:
                        apTransDetailsDTO.setDescription(value);
                        break;
                    case 5:
                        apTransDetailsDTO.setLocalAmount(parseBigDecimal(value));
                        break;
                    case 6:
                        apTransDetailsDTO.setRecordType(parseInteger(value));
                        break;
                    case 7:
                        apTransDetailsDTO.setVendorId(parseLong(value));
                        break;
                    case 8:
                        apTransDetailsDTO.setClearingStatus(parseInteger(value));
                        break;
                    case 9:
                        apTransDetailsDTO.setCustomerId(parseLong(value));
                        break;
                    case 10:
                        apTransDetailsDTO.setDocumentNumberHeader(value);
                        break;
                    case 11:
                        apTransDetailsDTO.setDueDate(parseStringToDate(value));
                        break;
                    case 12:
                        apTransDetailsDTO.setReferenceItemId(parseLong(value));
                        break;
                    case 13:
                        apTransDetailsDTO.setIsMoney(parseInteger(value) == 1);
                        break;
                    case 14:
                        apTransDetailsDTO.setBlockStatus(parseInteger(value));
                        break;
                    case 15:
                        apTransDetailsDTO.setIsExchangeRateDiff(parseInteger(value) == 1);
                        break;
                    case 16:
                        apTransDetailsDTO.setTransferAmount(parseBigDecimal(value));
                        break;
                    case 17:
                        apTransDetailsDTO.setIndexItem(parseInteger(value));
                        break;
                    case 18:
                        apTransDetailsDTO.setSegment01(parseLong(value));
                        break;
                    case 19:
                        apTransDetailsDTO.setSegment02(parseLong(value));
                        break;
                    case 20:
                        apTransDetailsDTO.setSegment03(parseLong(value));
                        break;
                    case 21:
                        apTransDetailsDTO.setSegment04(parseLong(value));
                        break;
                    case 22:
                        apTransDetailsDTO.setSegment05(parseLong(value));
                        break;
                    case 23:
                        apTransDetailsDTO.setSegment06(parseLong(value));
                        break;
                    case 24:
                        apTransDetailsDTO.setSegment07(parseLong(value));
                        break;
                    case 25:
                        apTransDetailsDTO.setSegment08(parseLong(value));
                        break;
                    case 26:
                        apTransDetailsDTO.setSegment09(parseLong(value));
                        break;
                    case 27:
                        apTransDetailsDTO.setSegment10(parseLong(value));
                        break;
                    default:
                        break;
                }
            }
            if (!ObjectUtils.isEmpty(apTransDetailsDTO.getId())) {
                apTransDetailsDTOS.add(apTransDetailsDTO);
            }
        }

        return apTransDetailsDTOS;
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


    public List<Object> importDataHeader(Long cid, String uid, MultipartFile file, Map<Object, Object> objectMap) throws IOException {
        if (file.isEmpty()) {
            throw new BusinessException("file-can-not-be-empty");
        }

        // Lấy phần tử đầu tiên từ Map
        Map.Entry<Object, Object> firstEntry = objectMap.entrySet().iterator().next();
        Object key = firstEntry.getKey();
        Object valueKey = firstEntry.getValue();

        // Sử dụng key và value lấy được
        Class<?> modelClass = (Class<?>) key;
        Class<?> dtoClass = (Class<?>) valueKey;
        List<Object> dtoList = new ArrayList<>();

        try (InputStream excelFile = file.getInputStream()) {
            Workbook workbook = new XSSFWorkbook(excelFile);
            Sheet datatypeSheet = workbook.getSheetAt(0);

            if (datatypeSheet == null) {
                throw new BusinessException("Sheet 'header' not found");
            }

            DataFormatter formatter = new DataFormatter();

            // Duyệt qua từng hàng, bắt đầu từ hàng thứ hai
            for (int i = 1; i <= datatypeSheet.getLastRowNum(); i++) {
                Row currentRow = datatypeSheet.getRow(i);
                Object dtoInstance = dtoClass.getDeclaredConstructor().newInstance();
                Iterator<Cell> cellIterator = currentRow.cellIterator();

                while (cellIterator.hasNext()) {
                    Cell currentCell = cellIterator.next();
                    int columnIndex = currentCell.getColumnIndex();
                    String header = formatter.formatCellValue(datatypeSheet.getRow(0).getCell(columnIndex)); // Lấy tên tiêu đề từ hàng đầu tiên
                    String value = formatter.formatCellValue(currentCell);

                    // Gọi phương thức Field của DTO với tên tiêu đề và giá trị
                    Method setFieldMethod = dtoClass.getMethod("Field", String.class, String.class);
                    setFieldMethod.invoke(dtoInstance, header, value);
                }

                dtoList.add(dtoInstance);
            }

            workbook.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
        return dtoList;
    }



    public List<Object> importDataDeails(Long cid, String uid, MultipartFile file, Map<Object, Object> objectMap) throws IOException {
        if (file.isEmpty()) {
            throw new BusinessException("file-can-not-be-empty");
        }

        // Lấy phần tử đầu tiên từ Map
        Map.Entry<Object, Object> firstEntry = objectMap.entrySet().iterator().next();
        Object key = firstEntry.getKey();
        Object valueKey = firstEntry.getValue();

        // Sử dụng key và value lấy được
        Class<?> modelClass = (Class<?>) key;
        Class<?> dtoClass = (Class<?>) valueKey;
        List<Object> dtoList = new ArrayList<>();

        try (InputStream excelFile = file.getInputStream()) {
            Workbook workbook = new XSSFWorkbook(excelFile);
            Sheet datatypeSheet = workbook.getSheetAt(1);

            if (datatypeSheet == null) {
                throw new BusinessException("Sheet 'details' not found");
            }

            DataFormatter formatter = new DataFormatter();

            // Duyệt qua từng hàng, bắt đầu từ hàng thứ hai
            for (int i = 1; i <= datatypeSheet.getLastRowNum(); i++) {
                Row currentRow = datatypeSheet.getRow(i);
                Object dtoInstance = dtoClass.getDeclaredConstructor().newInstance();
                Iterator<Cell> cellIterator = currentRow.cellIterator();

                while (cellIterator.hasNext()) {
                    Cell currentCell = cellIterator.next();
                    int columnIndex = currentCell.getColumnIndex();
                    String header = formatter.formatCellValue(datatypeSheet.getRow(0).getCell(columnIndex)); // Lấy tên tiêu đề từ hàng đầu tiên
                    String value = formatter.formatCellValue(currentCell);

                    // Gọi phương thức Field của DTO với tên tiêu đề và giá trị
                    Method setFieldMethod = dtoClass.getMethod("Field", String.class, String.class);
                    setFieldMethod.invoke(dtoInstance, header, value);
                }

                dtoList.add(dtoInstance);
            }

            workbook.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
        return dtoList;
    }





//    public List<Object> importDataHeader(Long cid, String uid, MultipartFile file, Map<Object, Object> objectMap) throws IOException {
//        if (file.isEmpty()) {
//            throw new BusinessException("file-can-not-be-empty");
//        }
//
//        // Lấy phần tử đầu tiên từ Map
//        Map.Entry<Object, Object> firstEntry = objectMap.entrySet().iterator().next();
//        Object key = firstEntry.getKey();
//        Object valueKey = firstEntry.getValue();
//
//        // Sử dụng key và value lấy được
//        Class<?> modelClass = (Class<?>) key;
//        Class<?> dtoClass = (Class<?>) valueKey;
//        List<Object> dtoList = new ArrayList<>();
//
//        try (InputStream excelFile = file.getInputStream()) {
//            Workbook workbook = new XSSFWorkbook(excelFile);
//            Sheet datatypeSheet =  workbook.getSheetAt(0);
//
//            if (datatypeSheet == null) {
//                throw new BusinessException("Sheet 'header' not found");
//            }
//
//            DataFormatter formatter = new DataFormatter();
//            Iterator<Row> iterator = datatypeSheet.iterator();
//
//            // Bỏ qua hàng đầu tiên (tiêu đề)
//            if (iterator.hasNext()) {
//                iterator.next();
//            }
//            while (iterator.hasNext()) {
//                Row currentRow = iterator.next();
//                Object dtoInstance = dtoClass.getDeclaredConstructor().newInstance();
//                Iterator<Cell> cellIterator = currentRow.cellIterator();
//                int cellIdx = 0;
//
//                while (cellIterator.hasNext()) {
//                    Cell currentCell = cellIterator.next();
//                    String value = formatter.formatCellValue(currentCell);
//                    Method setFieldMethod = dtoClass.getMethod("Field", int.class, String.class);
//                    setFieldMethod.invoke(dtoInstance, cellIdx, value);
//                    cellIdx++;
//                }
//
//
//                dtoList.add(dtoInstance);
//            }
//            workbook.close();
//
//        } catch (Exception e) {
//            e.printStackTrace();
//        }
//        return dtoList;
//    }



//    public List<Object> importDataDeails(Long cid, String uid, MultipartFile file, Map<Object, Object> objectMap) throws IOException {
//        if (file.isEmpty()) {
//            throw new BusinessException("file-can-not-be-empty");
//        }
//
//        Map.Entry<Object, Object> firstEntry = objectMap.entrySet().iterator().next();
//        Object key = firstEntry.getKey();
//        Object Keyvalue = firstEntry.getValue();
//
//        Class<?> modelClass = (Class<?>) key;
//        Class<?> dtoClass = (Class<?>) Keyvalue;
//        List<Object> dtoList = new ArrayList<>();
//
//        try (InputStream excelFile = file.getInputStream()) {
//            Workbook workbook = new XSSFWorkbook(excelFile);
//            Sheet datatypeSheet =  workbook.getSheetAt(1);
//
//            if (datatypeSheet == null) {
//                throw new BusinessException("Sheet 'details' not found");
//            }
//
//            DataFormatter formatter = new DataFormatter();
//            Iterator<Row> iterator = datatypeSheet.iterator();
//
//            // Bỏ qua hàng đầu tiên (tiêu đề)
//            if (iterator.hasNext()) {
//                iterator.next();
//            }
//            while (iterator.hasNext()) {
//                Row currentRow = iterator.next();
//                Object dtoInstance = dtoClass.getDeclaredConstructor().newInstance();
//                Iterator<Cell> cellIterator = currentRow.cellIterator();
//                int cellIdx = 0;
//
//                while (cellIterator.hasNext()) {
//                    Cell currentCell = cellIterator.next();
//                    String value = formatter.formatCellValue(currentCell);
//                    Method setFieldMethod = dtoClass.getMethod("Field", int.class, String.class);
//                    setFieldMethod.invoke(dtoInstance, cellIdx, value);
//                    cellIdx++;
//                }
//
//                    dtoList.add(dtoInstance);
//            }
//            workbook.close();
//
//        } catch (Exception e) {
//            e.printStackTrace();
//        }
//        return dtoList;
//    }

}


