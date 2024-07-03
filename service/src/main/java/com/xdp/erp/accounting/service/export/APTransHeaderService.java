package com.xdp.erp.accounting.service.export;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.dto.*;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.request.ApTransHeaderFilterReq;
import com.xdp.erp.accounting.request.export.APReportRequest;
import com.xdp.erp.accounting.service.ApTransHeaderService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderConverter;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderDTO;
import com.xdp.erp.md.share.dto.AccountDTO;
import com.xdp.erp.md.share.dto.TermDTO;
import com.xdp.erp.md.share.dto.TransactionTypeDTO;
import com.xdp.erp.md.share.dto.VendorDTO;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapUtils;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@Log4j2
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class APTransHeaderService {

    static Logger LOGGER = LoggerFactory.getLogger(APTransHeaderService.class);

    static final String TYPE_REPORT_1 = "trial_balance_detail_report";
    static final String TYPE_REPORT_2 = "account_payable_payment_report";
    static final String TYPE_REPORT_3 = "invoice_document_report";
    static final String TYPE_REPORT_4 = "aged_trial_balance_report";
    static final String TYPE_REPORT_5 = "vendor_report";
    static final String TYPE_REPORT_6 = "vendor_detail_report";
    static final String TYPE_REPORT_7 = "document_report";

    ApTransHeaderService apTransHeaderService;
    ErpMdModuleService erpMdModuleService;

    /**
     * TYPE_REPORT_1
     * Sổ chi tiết công nợ phải trả
     */
    public ResponseEntity<?> exportDataTrialBalanceDetail(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        APReportRequest reportRequest = convertJsonToRequest(jsonData);

        reportRequest.setVendorId(Optional.ofNullable(reportRequest.getVendorId()).orElse(0L));

        if (ObjectUtils.isEmpty(reportRequest.getVendorIds())) {
            reportRequest.setVendorIds(Set.of(0L));
        }

        String vendorIds = CommonUtils.arrayToString(reportRequest.getVendorIds().toArray(), ",");
        String accountIds = CommonUtils.arrayToString(reportRequest.getAccountIds().toArray(), ",");

        List<ApTrialBalanceDetailReportDTO> reportDTOs = apTransHeaderService.trialBalanceReport(
                cid, uid,
                vendorIds,
                reportRequest.getVendorId(),
                accountIds,
                reportRequest.getFromDate(),
                reportRequest.getToDate()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        // Lay du lieu Tai khoan Map theo ID
        Map<Long, AccountDTO> accountDTOByMap = getAccountDTOByMap(cid);

        List<Map<String, Object>> mappedResult = reportDTOs
                .stream()
                .map(dto -> {
                    AccountDTO accountDTO = accountDTOByMap.getOrDefault(dto.getAccountId(), new AccountDTO());
                    AccountDTO offsetAccountDTO = accountDTOByMap.getOrDefault(dto.getOffsetAccountId(), new AccountDTO());

                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("accountId", dto.getAccountId());
                    map.put("accountCode", accountDTO.getAccountCode());
                    map.put("accountName", accountDTO.getAccountName());
                    map.put("documentNumber", dto.getDocumentNumber());
                    map.put("postingDate", getDateString(dto.getPostingDate()));
                    map.put("invoiceNumber", dto.getInvoiceNumber());
                    map.put("description", dto.getDescription());
                    map.put("explain", dto.getDescription());
                    map.put("offsetAccountId", dto.getOffsetAccountId());
                    map.put("offsetAccountCode", offsetAccountDTO.getAccountCode());
                    map.put("offsetAccountName", offsetAccountDTO.getAccountName());
                    map.put("debitAmount", dto.getDebitAmount());
                    map.put("creditAmount", dto.getCreditAmount());
                    map.put("note", StringUtils.EMPTY);

                    return map;
                }).collect(Collectors.toList());

        List<Map<String, Object>> listResult = processCalculateDataTrialBalance(mappedResult);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return processExportData(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_1);
    }

    /**
     * TYPE_REPORT_2
     * Sổ chi tiết thanh toán với người bán
     */
    public ResponseEntity<?> exportDataAccountPayablePaymentReport(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        APReportRequest reportRequest = convertJsonToRequest(jsonData);

        reportRequest.setVendorId(Optional.ofNullable(reportRequest.getVendorId()).orElse(0L));

        if (ObjectUtils.isEmpty(reportRequest.getVendorIds())) {
            reportRequest.setVendorIds(Set.of(0L));
        }

        String vendorIds = CommonUtils.arrayToString(reportRequest.getVendorIds().toArray(), ",");
        String accountIds = CommonUtils.arrayToString(reportRequest.getAccountIds().toArray(), ",");

        List<ApAccountsPayablePaymentsReportDTO> reportDTOs = apTransHeaderService.accountsPayablePaymentsReportVer3(
                cid, uid,
                vendorIds,
                reportRequest.getVendorId(),
                accountIds,
                reportRequest.getFromDate(),
                reportRequest.getToDate()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        List<AccountDTO> accountDTOs = erpMdModuleService.getAllAccountByCid(cid);

        Map<Long, AccountDTO> accountDTOByMap = CommonUtils.collectToMap(
                accountDTOs,
                AccountDTO::getId,
                Function.identity(),
                Comparator.comparing(AccountDTO::getCreateDate).reversed()
        );

        List<Map<String, Object>> mappedResult = reportDTOs
                .stream()
                .map(dto -> {
                    AccountDTO accountDTO = accountDTOByMap.getOrDefault(dto.getAccountId(), new AccountDTO());
                    AccountDTO offsetAccountDTO = accountDTOByMap.getOrDefault(dto.getOffsetAccountId(), new AccountDTO());

                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("accountId", dto.getAccountId());
                    map.put("accountCode", accountDTO.getAccountCode());
                    map.put("accountName", accountDTO.getAccountName());
                    map.put("postingDate", getDateString(dto.getPostingDate()));
                    map.put("documentNumber", dto.getDocumentNumber());
                    map.put("documentDate", getDateString(dto.getDocumentDate()));
                    map.put("description", dto.getDescription());
                    map.put("explain", dto.getDescription());
                    map.put("offsetAccountId", dto.getOffsetAccountId());
                    map.put("offsetAccountCode", offsetAccountDTO.getAccountCode());
                    map.put("offsetAccountName", offsetAccountDTO.getAccountName());
                    map.put("discountDueDate", getDateString(dto.getDiscountDueDate()));
                    map.put("accountDebitBalance", dto.getAccountDebitBalance());
                    map.put("accountCreditBalance", dto.getAccountCreditBalance());
                    map.put("localDebitAmount", dto.getLocalDebitAmount());
                    map.put("localCreditAmount", dto.getLocalCreditAmount());
                    map.put("mote", StringUtils.EMPTY);

                    return map;
                }).collect(Collectors.toList());

        List<Map<String, Object>> listResult = processCalculateDataAccountPayablePayment(mappedResult);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return processExportData(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_2);
    }

    /**
     * TYPE_REPORT_3
     * Bảng kê hóa đơn, chứng từ hàng hóa, dịch vụ mua vào
     */
    public ResponseEntity<?> exportDataInvoiceDocuments(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        APReportRequest reportRequest = convertJsonToRequest(jsonData);

        List<ListOfInvoiceDocumentsReportDTO> reportDTOs = apTransHeaderService.listOfInvoiceDocumentsReport(
                cid, uid,
                reportRequest.getFromDate(),
                reportRequest.getToDate()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        // Lay du lieu Nha cung cap Map theo ID
        Map<Long, VendorDTO> vendorDTOByMap = getVendorDTOByMap(cid, uid);

        List<Map<String, Object>> mappedResult = reportDTOs
                .stream()
                .map(dto -> {
                    VendorDTO vendorDTO = vendorDTOByMap.getOrDefault(dto.getVendorId(), new VendorDTO());

                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("level", dto.getLevel());
                    map.put("vendorId", dto.getVendorId());
                    map.put("vendorCode", vendorDTO.getVendorCode());
                    map.put("vendorName", vendorDTO.getVendorName());
                    map.put("invoiceNumber", dto.getInvoiceNumber());
                    map.put("invoiceDate", getDateString(dto.getInvoiceDate()));
                    map.put("salesPersonName", dto.getSalesPersonName());
                    map.put("salesPersonTaxCode", dto.getSalesPersonTaxCode());
                    map.put("revenueNonTax", dto.getRevenueNonTax());
                    map.put("gtgtHaveDeducted", dto.getGtgtHaveDeducted());
                    map.put("noted", dto.getNoted());
                    map.put("taxCategoryId", dto.getTaxCategoryId());
                    map.put("taxCategoryName", getTaxCategoryName(dto.getTaxCategoryId()));

                    return map;
                })
                //.sorted(Comparator.comparing(o -> MapUtils.getInteger(o, "taxCategoryId")))
                .collect(Collectors.toList());

        List<Map<String, Object>> listResult = processCalculateDataInvoiceDocuments(mappedResult);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return processExportData(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_3);
    }

    /**
     * TYPE_REPORT_4
     * Sổ chi tiết công nợ phải trả
     */
    public ResponseEntity<?> exportDataAgedTrialBalance(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        APReportRequest reportRequest = convertJsonToRequest(jsonData);

        if (ObjectUtils.isEmpty(reportRequest.getVendorIds())) {
            reportRequest.setVendorIds(Set.of(0L));
        }

        String vendorIds = CommonUtils.arrayToString(reportRequest.getVendorIds().toArray(), ",");
        String accountIds = CommonUtils.arrayToString(reportRequest.getAccountIds().toArray(), ",");

        List<ApAgedTrialBalanceReportDTO> reportDTOs = apTransHeaderService.listAgedTrialBalance(
                cid, uid,
                vendorIds,
                accountIds,
                reportRequest.getToDate()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        Map<Long, List<ApAgedTrialBalanceReportDTO>> groupedReportDTOs = reportDTOs.stream()
                .collect(Collectors.groupingBy(
                        ApAgedTrialBalanceReportDTO::getVendorId,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        // Lay du lieu Nha cung cap Map theo ID
        Map<Long, VendorDTO> vendorDTOByMap = getVendorDTOByMap(cid, uid);

        List<Map<String, Object>> listResult = new LinkedList<>();

        BigDecimal sumTotalDebitAmount = BigDecimal.ZERO;
        BigDecimal sumNonDueAmount = BigDecimal.ZERO;
        BigDecimal sumBeforeDue1To30Amount = BigDecimal.ZERO;
        BigDecimal sumBeforeDue31To60Amount = BigDecimal.ZERO;
        BigDecimal sumBeforeDueOver60Amount = BigDecimal.ZERO;
        BigDecimal sumTotalDebitDueAmount = BigDecimal.ZERO;

        int index = 1;
        for (Map.Entry<Long, List<ApAgedTrialBalanceReportDTO>> entry : groupedReportDTOs.entrySet()) {
            Long vendorId = entry.getKey();
            VendorDTO vendorDTO = vendorDTOByMap.getOrDefault(vendorId, new VendorDTO());

            List<ApAgedTrialBalanceReportDTO> DTOs = entry.getValue();

            // Tao dong Nhom cac dong con
            Map<String, Object> groupByRow = new LinkedHashMap<>();
            groupByRow.put("stt", index);
            groupByRow.put("documentNumber", "Nhà cung cấp: " + vendorDTO.getVendorCode() + " - " + vendorDTO.getVendorName());
            groupByRow.put("mergeColumn", 8);  // Danh dau Merge tu Column 1 den Column 8 cua dong
            listResult.add(groupByRow);
            index++;

            int rowIndex = 1;
            for (ApAgedTrialBalanceReportDTO dto : DTOs) {
                Map<String, Object> rowData = new LinkedHashMap<>();
                rowData.put("stt", rowIndex++);

                BigDecimal currentTotalDebitAmount = dto.getTotalDebitAmount();
                BigDecimal currentNonDueAmount = dto.getNonDueAmount();
                BigDecimal currentBeforeDue1To30Amount = dto.getBeforeDue1_30Amount();
                BigDecimal currentBeforeDue31To60Amount = dto.getBeforeDue31_60Amount();
                BigDecimal currentBeforeDueOver60Amount = dto.getBeforeDueOver60Amount();
                BigDecimal currentTotalDebitDueAmount = dto.getTotalDebitDueAmount();

                if (ObjectUtils.isNotEmpty(dto.getDocumentNumber())
                        && dto.getDocumentNumber().equalsIgnoreCase("Total")) {
                    rowData.put("documentNumber", "Tổng Cộng theo đối tượng");
                    rowData.put("mergeColumn", 4);  // Danh dau Merge tu Column 1 den Column 4 cua dong

                    sumTotalDebitAmount = sumTotalDebitAmount.add(currentTotalDebitAmount);
                    sumNonDueAmount = sumNonDueAmount.add(currentNonDueAmount);
                    sumBeforeDue1To30Amount = sumBeforeDue1To30Amount.add(currentBeforeDue1To30Amount);
                    sumBeforeDue31To60Amount = sumBeforeDue31To60Amount.add(currentBeforeDue31To60Amount);
                    sumBeforeDueOver60Amount = sumBeforeDueOver60Amount.add(currentBeforeDueOver60Amount);
                    sumTotalDebitDueAmount = sumTotalDebitDueAmount.add(currentTotalDebitDueAmount);
                } else {
                    rowData.put("vendorId", dto.getVendorId());
                    rowData.put("vendorCode", vendorDTO.getVendorCode());
                    rowData.put("vendorName", vendorDTO.getVendorName());

                    rowData.put("documentNumber", dto.getDocumentNumber());
                    rowData.put("postingDate", getDateString(dto.getPostingDate()));
                    rowData.put("invoiceNumber", dto.getInvoiceNumber());
                    rowData.put("description", dto.getDescription());
                    rowData.put("inDueDate", getDateString(dto.getInDueDate()));
                }
                rowData.put("dueDay", dto.getDueDay());

                ExcelHeaderConverter.putAmountToRowData(rowData, "totalDebitAmount", currentTotalDebitAmount);
                ExcelHeaderConverter.putAmountToRowData(rowData, "nonDueAmount", currentNonDueAmount);
                ExcelHeaderConverter.putAmountToRowData(rowData, "beforeDue1To30Amount", currentBeforeDue1To30Amount);
                ExcelHeaderConverter.putAmountToRowData(rowData, "beforeDue31To60Amount", currentBeforeDue31To60Amount);
                ExcelHeaderConverter.putAmountToRowData(rowData, "beforeDueOver60Amount", currentBeforeDueOver60Amount);
                ExcelHeaderConverter.putAmountToRowData(rowData, "totalDebitDueAmount", currentTotalDebitDueAmount);

                listResult.add(rowData);
            }
        }

        Map<String, Object> sumRow = new LinkedHashMap<>();
        sumRow.put("documentNumber", "Tổng cộng");
        sumRow.put("mergeColumn", 4);

        ExcelHeaderConverter.putAmountToRowData(sumRow, "totalDebitAmount", sumTotalDebitAmount);
        ExcelHeaderConverter.putAmountToRowData(sumRow, "nonDueAmount", sumNonDueAmount);
        ExcelHeaderConverter.putAmountToRowData(sumRow, "beforeDue1To30Amount", sumBeforeDue1To30Amount);
        ExcelHeaderConverter.putAmountToRowData(sumRow, "beforeDue31To60Amount", sumBeforeDue31To60Amount);
        ExcelHeaderConverter.putAmountToRowData(sumRow, "beforeDueOver60Amount", sumBeforeDueOver60Amount);
        ExcelHeaderConverter.putAmountToRowData(sumRow, "totalDebitDueAmount", sumTotalDebitDueAmount);
        listResult.add(sumRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return processExportData(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_4);
    }

    /**
     * TYPE_REPORT_5
     * Danh sách nhà cung cấp
     */
    public ResponseEntity<?> exportDataVendors(Long cid, String uid, MultipartFile file, String jsonData,
                                               String search, Pageable pageable) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        APReportRequest reportRequest = convertJsonToRequest(jsonData);

        /*if (ObjectUtils.isEmpty(reportRequest.getVendorIds())) {
            reportRequest.setVendorIds(Set.of(0L));
        }*/

        String vendorIds = CommonUtils.arrayToString(reportRequest.getVendorIds().toArray(), ",");

        Page<ApVendorDTO> vendorDTOPage = apTransHeaderService.searchApVendor(
                cid, uid,
                vendorIds,
                search, pageable
        );

        List<ApVendorDTO> reportDTOs = vendorDTOPage.getContent();

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        // Lay du lieu Nha cung cap Map theo ID
        Map<Long, VendorDTO> vendorDTOByMap = getVendorDTOByMap(cid, uid);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<Map<String, Object>> listResult = reportDTOs
                .stream()
                .map(item -> {
                    Map<String, Object> rowData = new LinkedHashMap<>();

                    VendorDTO vendorDTO = vendorDTOByMap.getOrDefault(item.getVendorId(), new VendorDTO());

                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("taxCode", item.getTaxCode());
                    rowData.put("vendorCode", vendorDTO.getVendorCode());
                    rowData.put("vendorName", vendorDTO.getVendorName());
                    rowData.put("address1", item.getAddress1());
                    rowData.put("contactName", item.getContactName());
                    rowData.put("contactPhone", item.getContactPhone());
                    rowData.put("contactEmail", item.getContactEmail());

                    ExcelHeaderConverter.putAmountToRowData(rowData, "downPayment", item.getDownPayment());
                    ExcelHeaderConverter.putAmountToRowData(rowData, "dept", item.getDept());
                    ExcelHeaderConverter.putAmountToRowData(rowData, "deptRemain", item.getDeptRemain());

                    return rowData;
                })
                .collect(Collectors.toList());

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return processExportData(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_5);
    }

    /**
     * TYPE_REPORT_6
     * Danh sách nhà cung cấp chi tiết
     */
    public ResponseEntity<?> exportDataVendorDetail(Long cid, String uid, MultipartFile file, String jsonData,
                                                    String search, Pageable pageable) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        APReportRequest reportRequest = convertJsonToRequest(jsonData);

        reportRequest.setVendorId(Optional.ofNullable(reportRequest.getVendorId()).orElse(-1L));

        if (ObjectUtils.isEmpty(reportRequest.getTransStageIds())) {
            reportRequest.setTransStageIds(Set.of(0));
        }

        String transStageIds = CommonUtils.arrayToString(reportRequest.getTransStageIds().toArray(), ",");

        if (ObjectUtils.isEmpty(reportRequest.getApTranHeaderIds())) {
            reportRequest.setApTranHeaderIds(new HashSet<>());
        }

        Page<ApDocumentDTO> documentDTOPage = apTransHeaderService.searchAllDocument(
                cid, uid,
                reportRequest.getVendorId(),
                reportRequest.getFromDate(),
                reportRequest.getToDate(),
                search, transStageIds,
                pageable
        );

        List<ApDocumentDTO> reportDTOs = documentDTOPage.getContent();

        if (ObjectUtils.isNotEmpty(reportDTOs) && ObjectUtils.isNotEmpty(reportRequest.getApTranHeaderIds())) {
            reportDTOs = CommonUtils.filterBy(reportDTOs, item -> reportRequest.getApTranHeaderIds().contains(item.getId()));
        }

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        // Lay du lieu Nha cung cap Map theo ID
        Map<Long, VendorDTO> vendorDTOByMap = getVendorDTOByMap(cid, uid);

        // Lay du lieu Loai giao dich Map theo ID
        Map<Long, TransactionTypeDTO> transactionTypeDTOByMap = getTransactionTypeDTOByMap(cid, uid);

        // Lay du lieu Dieu khoan thanh toan Map theo ID
        Map<Long, TermDTO> termDTOByMap = getTermDTOByMap(cid, uid, StringUtils.EMPTY);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<Map<String, Object>> listResult = reportDTOs
                .stream()
                .map(item -> {
                    Map<String, Object> rowData = new LinkedHashMap<>();

                    VendorDTO vendorDTO = vendorDTOByMap.getOrDefault(item.getVendorId(), new VendorDTO());
                    TransactionTypeDTO transactionTypeDTO = transactionTypeDTOByMap
                            .getOrDefault(item.getTransactionTypeId(), new TransactionTypeDTO());
                    TermDTO termDTO = termDTOByMap.getOrDefault(item.getTermId(), new TermDTO());

                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("vendorId", item.getVendorId());
                    rowData.put("vendorCode", vendorDTO.getVendorCode());
                    rowData.put("vendorName", vendorDTO.getVendorName());
                    rowData.put("transStageName", getStatusTransStage(item.getTransStage()));
                    rowData.put("transactionType",
                            transactionTypeDTO.getTransactionTypeCode() + " - " + transactionTypeDTO.getTransactionTypeName()
                    );
                    rowData.put("documentNumber", item.getDocumentNumber());
                    rowData.put("printFormatNumber", item.getPrintFormatNumber());
                    rowData.put("cancelStatus", getStatusCancel(item.getCancelStatus()));
                    rowData.put("rootDocumentNumber", item.getRootDocumentNumber());
                    rowData.put("docDate", getDateString(item.getDocDate()));
                    rowData.put("postingDate", getDateString(item.getPostingDate()));
                    rowData.put("invoiceNumber", item.getInvoiceNumber());
                    rowData.put("description", item.getDescription());
                    rowData.put("termName", termDTO.getTermName());

                    ExcelHeaderConverter.putAmountToRowData(rowData, "totalPaymentAmount", item.getTotalPaymentAmount());
                    ExcelHeaderConverter.putAmountToRowData(rowData, "prepaidAmount", item.getPrepaidAmount());

                    return rowData;
                })
                .collect(Collectors.toList());

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return processExportData(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_6);
    }

    /**
     * TYPE_REPORT_7
     * Quản lý giao dịch
     */
    public ResponseEntity<?> exportDataDocument(Long cid, String uid, MultipartFile file, String jsonData, Pageable pageable) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        ApTransHeaderFilterReq request = convertJsonToRequest2(jsonData);

        Page<ApDocumentDTO> documentDTOPage = apTransHeaderService.filterDocument(cid, uid, request, pageable);

        List<ApDocumentDTO> reportDTOs = documentDTOPage.getContent();

        if (ObjectUtils.isNotEmpty(reportDTOs) && ObjectUtils.isNotEmpty(request.getApTranHeaderIds())) {
            reportDTOs = CommonUtils.filterBy(reportDTOs, item -> request.getApTranHeaderIds().contains(item.getId()));
        }

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        // Lay du lieu Nha cung cap Map theo ID
        Map<Long, VendorDTO> vendorDTOByMap = getVendorDTOByMap(cid, uid);

        // Lay du lieu Loai giao dich Map theo ID
        Map<Long, TransactionTypeDTO> transactionTypeDTOByMap = getTransactionTypeDTOByMap(cid, uid);

        // Lay du lieu Dieu khoan thanh toan Map theo ID
        Map<Long, TermDTO> termDTOByMap = getTermDTOByMap(cid, uid, StringUtils.EMPTY);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<Map<String, Object>> listResult = reportDTOs
                .stream()
                .map(item -> {
                    Map<String, Object> rowData = new LinkedHashMap<>();

                    VendorDTO vendorDTO = vendorDTOByMap.getOrDefault(item.getVendorId(), new VendorDTO());
                    TransactionTypeDTO transactionTypeDTO = transactionTypeDTOByMap
                            .getOrDefault(item.getTransactionTypeId(), new TransactionTypeDTO());
                    TermDTO termDTO = termDTOByMap.getOrDefault(item.getTermId(), new TermDTO());

                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("vendorId", item.getVendorId());
                    rowData.put("vendorCode", vendorDTO.getVendorCode());
                    rowData.put("vendorName", vendorDTO.getVendorName());
                    rowData.put("transStageName", getStatusTransStage(item.getTransStage()));
                    rowData.put("transactionType",
                            transactionTypeDTO.getTransactionTypeCode() + " - " + transactionTypeDTO.getTransactionTypeName()
                    );
                    rowData.put("documentNumber", item.getDocumentNumber());
                    rowData.put("printFormatNumber", item.getPrintFormatNumber());
                    rowData.put("cancelStatus", getStatusCancel(item.getCancelStatus()));
                    rowData.put("rootDocumentNumber", item.getRootDocumentNumber());
                    rowData.put("docDate", getDateString(item.getDocDate()));
                    rowData.put("postingDate", getDateString(item.getPostingDate()));
                    rowData.put("invoiceNumber", item.getInvoiceNumber());
                    rowData.put("description", item.getDescription());
                    rowData.put("termName", termDTO.getTermName());

                    ExcelHeaderConverter.putAmountToRowData(rowData, "totalPaymentAmount", item.getTotalPaymentAmount());
                    ExcelHeaderConverter.putAmountToRowData(rowData, "prepaidAmount", item.getPrepaidAmount());

                    return rowData;
                })
                .collect(Collectors.toList());

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return processExportData(file, listDataFieldsTemplate, listResult, request.getExportType(), TYPE_REPORT_7);
    }

    /**
     * TYPE_REPORT_1
     * Sổ chi tiết công nợ phải trả
     */
    private List<Map<String, Object>> processCalculateDataTrialBalance(List<Map<String, Object>> listResult) {
        Map<String, List<Map<String, Object>>> groupedData = listResult.stream()
                .collect(Collectors.groupingBy(
                        item -> item.get("accountCode") + " - " + item.get("accountName"),
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        List<Map<String, Object>> finalData = new ArrayList<>();

        for (Map.Entry<String, List<Map<String, Object>>> entry : groupedData.entrySet()) {
            String account = entry.getKey();
            List<Map<String, Object>> group = entry.getValue();

            // Tao dong Tai khoan
            Map<String, Object> accountRow = new LinkedHashMap<>();
            accountRow.put("documentNumber", "Tài khoản: " + account);
            accountRow.put("mergeColumn", 8); // Danh dau Merge tu Column 1 den Column 8 cua dong
            finalData.add(accountRow);

            int rowIndex = 1;
            for (Map<String, Object> item : group) {
                Map<String, Object> rowData = new LinkedHashMap<>(item);
                rowData.put("stt", rowIndex++);

                String explain = MapUtils.getString(item, "description", StringUtils.EMPTY);
                rowData.put("explain", getExplain(explain));

                double currentDebitAmount = MapUtils.getDouble(rowData, "debitAmount", 0D);

                double currentCreditAmount = MapUtils.getDouble(rowData, "creditAmount", 0D);
                currentCreditAmount = Math.abs(currentCreditAmount);

                ExcelHeaderConverter.putAmountToRowData(rowData, "debitAmount", currentDebitAmount);
                ExcelHeaderConverter.putAmountToRowData(rowData, "creditAmount", currentCreditAmount);

                finalData.add(rowData);
            }
        }

        return finalData;
    }

    /**
     * TYPE_REPORT_2
     * Sổ chi tiết thanh toán với người bán
     */
    private List<Map<String, Object>> processCalculateDataAccountPayablePayment(List<Map<String, Object>> listResult) {
        Map<String, List<Map<String, Object>>> groupedData = listResult.stream()
                .collect(Collectors.groupingBy(
                        item -> item.get("accountCode") + " - " + item.get("accountName"),
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        List<Map<String, Object>> finalData = new ArrayList<>();

        for (Map.Entry<String, List<Map<String, Object>>> entry : groupedData.entrySet()) {
            String account = entry.getKey();
            List<Map<String, Object>> group = entry.getValue();

            // Tao dong Tai khoan
            Map<String, Object> accountRow = new LinkedHashMap<>();
            accountRow.put("postingDate", "Tài khoản: " + account);
            accountRow.put("mergeColumn", 8); // Danh dau Merge tu Column 1 den Column 8 cua dong
            finalData.add(accountRow);

            int rowIndex = 1;
            for (Map<String, Object> item : group) {
                Map<String, Object> rowData = new LinkedHashMap<>(item);
                rowData.put("stt", rowIndex++);

                String explain = MapUtils.getString(item, "description", StringUtils.EMPTY);
                rowData.put("explain", getExplain(explain));

                double currentAccountDebitBalance = MapUtils.getDouble(rowData, "accountDebitBalance", 0D);

                double currentAccountCreditBalance = MapUtils.getDouble(rowData, "accountCreditBalance", 0D);
                currentAccountCreditBalance = Math.abs(currentAccountCreditBalance);

                double currentLocalDebitAmount = MapUtils.getDouble(rowData, "localDebitAmount", 0D);

                double currentLocalCreditAmount = MapUtils.getDouble(rowData, "localCreditAmount", 0D);
                currentLocalCreditAmount = Math.abs(currentLocalCreditAmount);

                ExcelHeaderConverter.putAmountToRowData(rowData, "accountDebitBalance", currentAccountDebitBalance);
                ExcelHeaderConverter.putAmountToRowData(rowData, "accountCreditBalance", currentAccountCreditBalance);
                ExcelHeaderConverter.putAmountToRowData(rowData, "localDebitAmount", currentLocalDebitAmount);
                ExcelHeaderConverter.putAmountToRowData(rowData, "localCreditAmount", currentLocalCreditAmount);

                finalData.add(rowData);
            }
        }

        return finalData;
    }

    /**
     * TYPE_REPORT_3
     * Bảng kê hóa đơn, chứng từ hàng hóa, dịch vụ mua vào
     */
    private List<Map<String, Object>> processCalculateDataInvoiceDocuments(List<Map<String, Object>> listResult) {
        Map<String, List<Map<String, Object>>> groupedData = listResult.stream()
                .collect(Collectors.groupingBy(
                        item -> MapUtils.getString(item, "taxCategoryName", StringUtils.EMPTY),
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        List<Map<String, Object>> finalData = new ArrayList<>();

        for (Map.Entry<String, List<Map<String, Object>>> entry : groupedData.entrySet()) {
            String category = entry.getKey();
            List<Map<String, Object>> group = entry.getValue();

            // Tao dong Category
            Map<String, Object> categoryRow = new LinkedHashMap<>();
            categoryRow.put("stt", category);
            categoryRow.put("mergeColumn", 8);  // Danh dau Merge tu Column 1 den Column 8 cua dong
            finalData.add(categoryRow);

            int rowIndex = 1;
            for (Map<String, Object> item : group) {
                Map<String, Object> rowData = new LinkedHashMap<>(item);
                rowData.put("stt", rowIndex++);

                double currentRevenueNonTax = MapUtils.getDouble(rowData, "revenueNonTax", 0D);
                double currentGTGTHaveDeducted = MapUtils.getDouble(rowData, "gtgtHaveDeducted", 0D);

                ExcelHeaderConverter.putAmountToRowData(rowData, "revenueNonTax", currentRevenueNonTax);
                ExcelHeaderConverter.putAmountToRowData(rowData, "gtgtHaveDeducted", currentGTGTHaveDeducted);

                int level = MapUtils.getInteger(rowData, "level", null);
                if (ObjectUtils.isNotEmpty(level) && level == 0) {
                    rowData.put("stt", "Tổng cộng");
                }

                finalData.add(rowData);
            }
        }

        return finalData;
    }

    private ResponseEntity<?> processExportData(MultipartFile file,
                                                Map<String, Object> listDataFieldsTemplate,
                                                List<Map<String, Object>> result,
                                                String type, String typeReport) throws Exception {
        InputStream inputStream = null;
        if (file != null && !file.isEmpty()) {
            try {
                inputStream = file.getInputStream();
            } catch (Exception e) {
                LOGGER.error(e.getMessage());
            }
        }

        if (inputStream != null) {
            Workbook workbook = new XSSFWorkbook(inputStream);
            Sheet sheet = workbook.getSheetAt(0);
            for (Row row : sheet) {
                for (Cell cell : row) {
                    if (cell.getCellType() == CellType.STRING) {
                        String cellValue = cell.getStringCellValue();
                        for (Map.Entry<String, Object> entry : listDataFieldsTemplate.entrySet()) {
                            String placeholder = "${" + entry.getKey() + "}";
                            if (cellValue.contains(placeholder)) {
                                cellValue = cellValue.replace(placeholder, entry.getValue().toString());
                            }
                        }
                        cell.setCellValue(cellValue);
                    }
                }
            }

            // Ghi workbook đã cập nhật vào một ByteArrayOutputStream
            ByteArrayOutputStream updatedInputStream = new ByteArrayOutputStream();
            workbook.write(updatedInputStream);
            workbook.close();
            inputStream.close();

            // Đổi inputStream thành updatedInputStream
            inputStream = new ByteArrayInputStream(updatedInputStream.toByteArray());
        }

        List<Map<String, Object>> listResult = new ArrayList<>(result);

        // Tao format List ExcelSheet
        ExcelSheet excelSheet = new ExcelSheet();

        // Ten trung voi ten Sheet trong template hoac de trong
        excelSheet.setName("Sheet1");
        excelSheet.setCode("Sheet1");

        // Tao Style cho Sheet, cau hinh In
        Map<String, Object> styleExcelSheet = new HashMap<>();
        Map<String, Object> paperSetup = new HashMap<>();
        paperSetup.put("orientation", PageOrientationType.LANDSCAPE);
        styleExcelSheet.put("paperSetup", paperSetup);
        excelSheet.setStyle(styleExcelSheet);

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        // Tao cac cot
        // Cai nay tu tao kieu gi ra List<ExcelColumn> tuong ung voi cac cot trong file excel
        List<ExcelHeader> listHeader;
        switch (typeReport) {
            case TYPE_REPORT_1:
                listHeader = renderExcelHeaderTrialBalance();
                excelSheet.setHeaders(listHeader);
                ExcelHeaderConverter.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "documentNumber"
                );
                break;
            case TYPE_REPORT_2:
                listHeader = renderExcelHeaderAccountPayablePayments();
                excelSheet.setHeaders(listHeader);
                ExcelHeaderConverter.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "postingDate"
                );
                break;
            case TYPE_REPORT_3:
                listHeader = renderExcelHeaderInvoiceDocuments();
                excelSheet.setHeaders(listHeader);
                ExcelHeaderConverter.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_4:
                listHeader = renderExcelHeaderAgedTrialBalance();
                excelSheet.setHeaders(listHeader);
                ExcelHeaderConverter.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "documentNumber"
                );
                break;
            case TYPE_REPORT_5:
                listHeader = renderExcelHeaderVendors();
                excelSheet.setHeaders(listHeader);
                ExcelHeaderConverter.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_6:
                listHeader = renderExcelHeaderVendorDetail();
                excelSheet.setHeaders(listHeader);
                ExcelHeaderConverter.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_7:
                listHeader = renderExcelHeaderDocument();
                excelSheet.setHeaders(listHeader);
                ExcelHeaderConverter.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            default:
                throw new BusinessException("Not Found Report");
        }

        List<ExcelSheet> excelSheets = List.of(excelSheet);

        // Goi ham xu ly export
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);

        switch (type) {
            case "pdf":
                processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
                headers.setContentDispositionFormData("attachment", "example.pdf");
                break;
            case "excel":
                processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
                headers.setContentDispositionFormData("attachment", "example.xlsx");
                break;
            default:
                throw new BusinessException("Type note found");
        }

        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }

    /**
     * TYPE_REPORT_1
     * Sổ chi tiết công nợ phải trả
     */
    private List<ExcelHeader> renderExcelHeaderTrialBalance() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        renderHeaderExcel.put("document", new ExcelHeaderDTO("Chứng từ",
                List.of(
                        new ExcelHeaderChildDTO("documentNumber", "Số hiệu", styleAlignLeft),
                        new ExcelHeaderChildDTO("postingDate", "Ngày tháng", styleAlignLeft)
                ),
                styleAlignLeft
        ));

        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("explain", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("offsetAccountCode", new ExcelHeaderDTO("Số hiệu TK đối ứng", styleAlignLeft));

        renderHeaderExcel.put("amount", new ExcelHeaderDTO("Số tiền",
                List.of(
                        new ExcelHeaderChildDTO("debitAmount", "debit", styleAlignLeft),
                        new ExcelHeaderChildDTO("creditAmount", "credit", styleAlignLeft)
                ),
                styleAlignLeft
        ));

        renderHeaderExcel.put("note", new ExcelHeaderDTO("Ghi chú", styleAlignLeft));

        return ExcelHeaderConverter.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_2
     * Sổ chi tiết thanh toán với người bán
     */
    private List<ExcelHeader> renderExcelHeaderAccountPayablePayments() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày, tháng ghi sổ", styleAlignLeft));

        renderHeaderExcel.put("document", new ExcelHeaderDTO("Chứng từ",
                List.of(
                        new ExcelHeaderChildDTO("documentNumber", "Số hiệu", styleAlignLeft),
                        new ExcelHeaderChildDTO("documentDate", "Ngày tháng", styleAlignLeft)
                ),
                styleAlignLeft
        ));

        renderHeaderExcel.put("explain", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("offsetAccountCode", new ExcelHeaderDTO("Tài khoản đối ứng", styleAlignLeft));
        renderHeaderExcel.put("discountDueDate", new ExcelHeaderDTO("Thời hạn được chiết khấu", styleAlignLeft));

        renderHeaderExcel.put("arise", new ExcelHeaderDTO("Số phát sinh",
                List.of(
                        new ExcelHeaderChildDTO("localDebitAmount", "debit", styleAlignLeft),
                        new ExcelHeaderChildDTO("localCreditAmount", "credit", styleAlignLeft)
                ),
                styleAlignLeft
        ));

        renderHeaderExcel.put("surplus", new ExcelHeaderDTO("Số dư",
                List.of(
                        new ExcelHeaderChildDTO("accountDebitBalance", "debit", styleAlignLeft),
                        new ExcelHeaderChildDTO("accountCreditBalance", "credit", styleAlignLeft)
                ),
                styleAlignLeft
        ));

        return ExcelHeaderConverter.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_3
     * Bảng kê hóa đơn, chứng từ hàng hóa, dịch vụ mua vào
     */
    private List<ExcelHeader> renderExcelHeaderInvoiceDocuments() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("index", styleAlignLeft));
        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Số hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("invoiceDate", new ExcelHeaderDTO("Ngày, tháng, năm lập hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("salesPersonName", new ExcelHeaderDTO("Tên người bán", styleAlignLeft));
        renderHeaderExcel.put("salesPersonTaxCode", new ExcelHeaderDTO("Mã số thuế người bán", styleAlignLeft));
        renderHeaderExcel.put("revenueNonTax", new ExcelHeaderDTO("Doanh số mua chưa có thuế", styleAlignLeft));
        renderHeaderExcel.put("gtgtHaveDeducted", new ExcelHeaderDTO("Thuế GTGT đủ điều kiện khấu trừ thuế", styleAlignLeft));
        renderHeaderExcel.put("noted", new ExcelHeaderDTO("Ghi chú", styleAlignLeft));

        return ExcelHeaderConverter.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_4
     * Sổ chi tiết công nợ phải trả
     */
    private List<ExcelHeader> renderExcelHeaderAgedTrialBalance() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Số hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("totalDebitAmount", new ExcelHeaderDTO("Tổng nợ", styleAlignLeft));
        renderHeaderExcel.put("nonDueAmount", new ExcelHeaderDTO("Nợ trong hạn", styleAlignLeft));
        renderHeaderExcel.put("inDueDate", new ExcelHeaderDTO("Ngày đến hạn", styleAlignLeft));
        // renderHeaderExcel.put("?", new ExcelHeaderDTO("Nợ đến hạn", styleAlignLeft));

        renderHeaderExcel.put("debitOverdue", new ExcelHeaderDTO("Nợ quá hạn",
                List.of(
                        new ExcelHeaderChildDTO("beforeDue1To30Amount", "<= 30 ngày", styleAlignLeft),
                        new ExcelHeaderChildDTO("beforeDue31To60Amount", "31-60 ngày", styleAlignLeft),
                        new ExcelHeaderChildDTO("beforeDueOver60Amount", ">= 60 ngày", styleAlignLeft),
                        new ExcelHeaderChildDTO("dueDay", "Số ngày QH", styleAlignLeft),
                        new ExcelHeaderChildDTO("totalDebitDueAmount", "Tổng", styleAlignLeft)
                ),
                styleAlignLeft
        ));

        return ExcelHeaderConverter.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_5
     * Danh sách nhà cung cấp
     */
    private List<ExcelHeader> renderExcelHeaderVendors() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("index", styleAlignLeft));
        renderHeaderExcel.put("vendorCode", new ExcelHeaderDTO("Mã nhà cung cấp", styleAlignLeft));
        renderHeaderExcel.put("taxCode", new ExcelHeaderDTO("Mã số thuế", styleAlignLeft));
        renderHeaderExcel.put("vendorName", new ExcelHeaderDTO("Tên nhà cung cấp", styleAlignLeft));
        renderHeaderExcel.put("address1", new ExcelHeaderDTO("Địa chỉ", styleAlignLeft));
        renderHeaderExcel.put("contactName", new ExcelHeaderDTO("Người liên hệ", styleAlignLeft));
        renderHeaderExcel.put("contactPhone", new ExcelHeaderDTO("Điện thoại", styleAlignLeft));
        renderHeaderExcel.put("contactEmail", new ExcelHeaderDTO("Email", styleAlignLeft));
        renderHeaderExcel.put("downPayment", new ExcelHeaderDTO("Trả trước nhà cung cấp", styleAlignLeft));
        renderHeaderExcel.put("dept", new ExcelHeaderDTO("Phải trả nhà cung cấp", styleAlignLeft));
        renderHeaderExcel.put("deptRemain", new ExcelHeaderDTO("Công nợ còn lại", styleAlignLeft));

        return ExcelHeaderConverter.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_6
     * Danh sách nhà cung cấp chi tiết
     */
    private List<ExcelHeader> renderExcelHeaderVendorDetail() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        renderHeaderExcel.put("stt", new ExcelHeaderDTO(StringUtils.EMPTY, styleAlignLeft));
        renderHeaderExcel.put("transStageName", new ExcelHeaderDTO("Trạng thái", styleAlignLeft));
        renderHeaderExcel.put("transactionType", new ExcelHeaderDTO("Loại giao dịch", styleAlignLeft));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
        renderHeaderExcel.put("printFormatNumber", new ExcelHeaderDTO("Số chứng từ in", styleAlignLeft));
        renderHeaderExcel.put("cancelStatus", new ExcelHeaderDTO("Trạng thái hủy", styleAlignLeft));
        renderHeaderExcel.put("rootDocumentNumber", new ExcelHeaderDTO("Chứng từ hủy", styleAlignLeft));
        renderHeaderExcel.put("docDate", new ExcelHeaderDTO("Ngày chứng từ", styleAlignLeft));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày hạch toán", styleAlignLeft));
        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Số hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("totalPaymentAmount", new ExcelHeaderDTO("Trả trước nhà cung cấp", styleAlignLeft));
        renderHeaderExcel.put("prepaidAmount", new ExcelHeaderDTO("Phải trả nhà cung cấp", styleAlignLeft));
        renderHeaderExcel.put("termName", new ExcelHeaderDTO("Điều khoản thanh toán", styleAlignLeft));

        return ExcelHeaderConverter.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_7
     * Quản lý giao dịch
     */
    private List<ExcelHeader> renderExcelHeaderDocument() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        renderHeaderExcel.put("stt", new ExcelHeaderDTO(StringUtils.EMPTY, styleAlignLeft));
        renderHeaderExcel.put("transStageName", new ExcelHeaderDTO("Trạng thái", styleAlignLeft));
        renderHeaderExcel.put("transactionType", new ExcelHeaderDTO("Loại giao dịch", styleAlignLeft));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
        renderHeaderExcel.put("printFormatNumber", new ExcelHeaderDTO("Số chứng từ in", styleAlignLeft));
        renderHeaderExcel.put("cancelStatus", new ExcelHeaderDTO("Trạng thái hủy", styleAlignLeft));
        renderHeaderExcel.put("rootDocumentNumber", new ExcelHeaderDTO("Chứng từ hủy", styleAlignLeft));
        renderHeaderExcel.put("docDate", new ExcelHeaderDTO("Ngày chứng từ", styleAlignLeft));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày hạch toán", styleAlignLeft));
        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Số hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("totalPaymentAmount", new ExcelHeaderDTO("Trả trước nhà cung cấp", styleAlignLeft));
        renderHeaderExcel.put("prepaidAmount", new ExcelHeaderDTO("Phải trả nhà cung cấp", styleAlignLeft));
        renderHeaderExcel.put("termName", new ExcelHeaderDTO("Điều khoản thanh toán", styleAlignLeft));

        return ExcelHeaderConverter.convertToHeaders(renderHeaderExcel);
    }

    private APReportRequest convertJsonToRequest(String jsonData) {
        APReportRequest reportRequest;
        try {
            ObjectMapper objectMapper = new ObjectMapper();
            jsonData = jsonData.replace("\n", StringUtils.EMPTY).replace(" ", StringUtils.EMPTY);
            reportRequest = objectMapper.readValue(jsonData, APReportRequest.class);
        } catch (Exception e) {
            LOGGER.error(e.getMessage());
            throw new BusinessException("Error Convert Json");
        }

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException("common.export.not_found.file");
        }

        return reportRequest;
    }

    private ApTransHeaderFilterReq convertJsonToRequest2(String jsonData) {
        ApTransHeaderFilterReq request;
        try {
            ObjectMapper objectMapper = new ObjectMapper();
            jsonData = jsonData.replace("\n", StringUtils.EMPTY).replace(" ", StringUtils.EMPTY);
            request = objectMapper.readValue(jsonData, ApTransHeaderFilterReq.class);
        } catch (Exception e) {
            LOGGER.error(e.getMessage());
            throw new BusinessException("Error Convert Json");
        }

        if (ObjectUtils.isEmpty(request.getExportType()) || request.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException("common.export.not_found.file");
        }

        return request;
    }

    private String getStatusTransStage(Integer value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case 1:
                name = "Nháp";
                break;
            case 2:
                name = "Chờ phê duyệt";
                break;
            case 3:
                name = "Duyệt";
                break;
            case 4:
                name = "Từ chối";
                break;
            default:
                break;
        }
        return name;
    }


    private String getStatusCancel(Integer value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case 0:
                name = "Chứng từ bình thường";
                break;
            case 1:
                name = "Chứng từ hủy";
                break;
            case 2:
                name = "Chứng từ bị hủy";
                break;
            default:
                break;
        }
        return name;
    }

    private String getExplain(String value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case "1":
                name = "Số dư đầu tháng";
                break;
            case "2":
                name = "Tổng số phát sinh";
                break;
            case "3":
                name = "Số dư cuối tháng";
                break;
            default:
                break;
        }
        return name;
    }

    private String getTaxCategoryName(Integer value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case 1:
                name = "1. Hàng hoá, dịch vụ dùng riêng cho SXKD chịu thuế GTGT và sử dụng cho các hoạt động cung cấp hàng hoá, dịch vụ không kê khai, nộp thuế GTGT đủ điều kiện khấu trừ thuế";
                break;
            case 2:
                name = "2. Hàng hoá, dịch vụ dùng chung cho SXKD chịu thuế và không chịu thuế đủ điều kiện khấu trừ thuế";
                break;
            case 3:
                name = "3. Hàng hóa, dịch vụ dùng cho dự án đầu tư đủ điều kiện được khấu trừ thuế";
                break;
        }
        return name;
    }

    private String getDateString(Date date) {
        return ObjectUtils.isNotEmpty(date)
                ? DateTimeUtils.formatDate(date, DateTimeUtils.FORMAT_4)
                : null;
    }

    private Map<Long, AccountDTO> getAccountDTOByMap(Long cid) {
        List<AccountDTO> accountDTOs = erpMdModuleService.getAllAccountByCid(cid);
        return CommonUtils.collectToMap(
                accountDTOs,
                AccountDTO::getId,
                Function.identity(),
                Comparator.comparing(AccountDTO::getCreateDate).reversed()
        );
    }

    private Map<Long, VendorDTO> getVendorDTOByMap(Long cid, String uid) {
        List<VendorDTO> vendorDTOs = erpMdModuleService.getAllVendorByCid(cid, uid);
        return CommonUtils.collectToMap(
                vendorDTOs,
                VendorDTO::getId,
                Function.identity(),
                Comparator.comparing(VendorDTO::getCreateDate).reversed()
        );
    }

    private Map<Long, TransactionTypeDTO> getTransactionTypeDTOByMap(Long cid, String uid) {
        List<TransactionTypeDTO> transactionTypeDTOs = erpMdModuleService.getTransactionTypeDTOs(cid, uid);
        return CommonUtils.collectToMap(
                transactionTypeDTOs,
                TransactionTypeDTO::getId,
                Function.identity(),
                Comparator.comparing(TransactionTypeDTO::getCreateDate).reversed()
        );
    }

    private Map<Long, TermDTO> getTermDTOByMap(Long cid, String uid, String search) {
        List<TermDTO> termDTOs = erpMdModuleService.getTermDTOs(cid, uid, search);
        return CommonUtils.collectToMap(
                termDTOs,
                TermDTO::getId,
                Function.identity(),
                Comparator.comparing(TermDTO::getCreateDate).reversed()
        );
    }

}
