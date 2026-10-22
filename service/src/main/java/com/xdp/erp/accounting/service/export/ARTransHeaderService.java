package com.xdp.erp.accounting.service.export;

import com.aspose.cells.*;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import tools.jackson.databind.ObjectMapper;
import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.dto.*;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.request.ArTransHeaderFilterReq;
import com.xdp.erp.accounting.request.export.ARReportRequest;
import com.xdp.erp.accounting.service.ArTransHeaderService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.CommonDataUtils;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;
import com.xdp.md.sdk.dto.UnitDTO;
import com.xdp.md.sdk.dto.erp.*;
import com.xdp.lib.exceptions.BusinessException;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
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
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.excel_helper.ExcelUtils.*;

@Service
@RequiredArgsConstructor
@Transactional
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ARTransHeaderService {
    private final ApTransHeaderRepo apTransHeaderRepo;
    private final ErpMdModuleService erpMdModuleService;

    static Logger LOGGER = LoggerFactory.getLogger(ARTransHeaderService.class);

    static final String TYPE_REPORT_1 = "trial_balance_detail_report";
    static final String TYPE_REPORT_1_CURRENCY = "trial_balance_detail_currency_report";
    static final String TYPE_REPORT_2 = "account_payable_payment_report";
    static final String TYPE_REPORT_2_DETAIL = "account_payable_payment_report_detail";
    static final String TYPE_REPORT_3 = "invoice_sales_report";
    static final String TYPE_REPORT_3_DETAIL = "invoice_sales_report_detail";
    static final String TYPE_REPORT_4 = "aged_trial_balance_report";
    static final String TYPE_REPORT_4_DETAIL = "aged_trial_balance_report_detail";
    static final String TYPE_REPORT_5 = "custom_report";
    static final String TYPE_REPORT_6 = "custom_detail_report";
    static final String TYPE_REPORT_7 = "document_report";
    static final String TYPE_REPORT_SALES_RECEIVABLE_ITEM_DETAIL = "sales_receivable_item_detail_report";

    private String formatAccountCodeName(ErpAccountDTO account) {
        if (account != null && StringUtils.isNotBlank(account.getAccountCode())) {
            return StringUtils.isNotBlank(account.getAccountName())
                    ? account.getAccountCode() + " - " + account.getAccountName()
                    : account.getAccountCode();
        }
        return StringUtils.EMPTY;
    }

    ArTransHeaderService arTransHeaderService;

    /**
     * TYPE_REPORT_1
     * Sổ chi tiết công nợ phải thu
     */
    public ResponseEntity<?> exportDataTrialBalanceDetail(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        ARReportRequest reportRequest = convertJsonToRequest(jsonData);

        reportRequest.setCustomerId(Optional.ofNullable(reportRequest.getCustomerId()).orElse(0L));

        String customerIds = CommonUtils.arrayToString(reportRequest.getCustomerIds().toArray(), ",");
        String accountIds = CommonUtils.arrayToString(reportRequest.getAccountIds().toArray(), ",");
        String offsetAccountIds = ObjectUtils.isEmpty(reportRequest.getOffsetAccountIds())
                ? "" : CommonUtils.arrayToString(reportRequest.getOffsetAccountIds().toArray(), ",");

        List<ArTrialBalanceDetailReportDTO> reportDTOs = arTransHeaderService.trialBalanceDetailReportV2(
                cid, uid,
                ObjectUtils.isEmpty(reportRequest.getCustomerIds()) ? "" : customerIds,
                reportRequest.getCustomerId(),
                ObjectUtils.isEmpty(reportRequest.getAccountIds()) ? "" : accountIds,
                offsetAccountIds,
                ObjectUtils.isEmpty(reportRequest.getSearch()) ? "" : reportRequest.getSearch(),
                reportRequest.getFromDate(),
                reportRequest.getToDate()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        // Lay du lieu Tai khoan Map theo ID
        Map<Long, ErpAccountDTO> accountDTOByMap = CommonDataUtils.getAccountDTOByMap(cid, uid);

        Map<Long, List<ArTrialBalanceDetailReportDTO>> groupedByCustomer =
                reportDTOs.stream()
                        .collect(Collectors.groupingBy(
                                ArTrialBalanceDetailReportDTO::getCustomerId,
                                LinkedHashMap::new,
                                Collectors.toList()
                        ));

        List<Map<String, Object>> listResult = new ArrayList<>();

        Map<Long, CustomerDTO> customerDTOMap =
                erpMdModuleService.getAllCustomerByCid(cid, uid)
                        .stream()
                        .collect(Collectors.toMap(
                                CustomerDTO::getId,
                                Function.identity(),
                                BinaryOperator.maxBy(
                                        Comparator.comparing(
                                                CustomerDTO::getCreateDate,
                                                Comparator.nullsFirst(Comparator.naturalOrder())
                                        )
                                )
                        ));

        BigDecimal totalEndDebit = BigDecimal.ZERO;
        BigDecimal totalEndCredit = BigDecimal.ZERO;

        for (Map.Entry<Long, List<ArTrialBalanceDetailReportDTO>> entry : groupedByCustomer.entrySet()) {
            Long customerId = entry.getKey();
            List<ArTrialBalanceDetailReportDTO> customerRows = entry.getValue();
            CustomerDTO customer = customerDTOMap.get(customerId);
            String customerDisplay = customer != null
                    ? "(" + customer.getAccountCode() + ") " + customer.getAccountName().toUpperCase()
                    : "KHÁCH HÀNG KHÔNG XÁC ĐỊNH";
            int rowIndex = 1;
            for (ArTrialBalanceDetailReportDTO dto : customerRows) {
                if (ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v()
                        .equals(dto.getDescription())) {

                    if (dto.getDebitAmount() != null) {
                        totalEndDebit = totalEndDebit.add(dto.getDebitAmount());
                    }
                    if (dto.getCreditAmount() != null) {
                        totalEndCredit = totalEndCredit.add(dto.getCreditAmount());
                    }
                }
                ErpAccountDTO account = accountDTOByMap.getOrDefault(dto.getAccountId(), new ErpAccountDTO());
                ErpAccountDTO offsetAccount = accountDTOByMap.getOrDefault(dto.getOffsetAccountId(), new ErpAccountDTO());
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("stt", rowIndex++);
                row.put("customerCode", customer.getAccountCode());
                row.put("customerName", customer.getAccountName());
                row.put("documentNumber", dto.getDocumentNumber());
                row.put("postingDate", ExcelUtils.getDateString(dto.getPostingDate()));
                row.put("invoiceNumber", dto.getInvoiceNumber() != null ? dto.getInvoiceNumber() : "");
                row.put("explain", dto.getDescription());
                row.put("accountCode", account.getAccountCode());
                row.put("offsetAccountCode", offsetAccount.getAccountCode());
                row.put("offsetAccountName", offsetAccount.getAccountName());
                row.put( "debitAmount", dto.getDebitAmount());
                row.put("creditAmount",
                        ObjectUtils.isNotEmpty(dto.getCreditAmount())
                                ? dto.getCreditAmount()
                                : BigDecimal.ZERO
                );
                mapDescription(row, dto.getDescription());
                listResult.add(row);
            }
        }

        Map<String, Object> totalRow = new LinkedHashMap<>();
        totalRow.put(
                "documentNumber",
                "Tổng cộng"
        );
        totalRow.put("mergeColumn", 8);

        totalRow.put( "debitAmount", totalEndDebit);
        totalRow.put( "creditAmount", totalEndCredit);

        listResult.add(totalRow);

        Map<Long, ErpAccountDTO> ErpAccountDTOS = erpMdModuleService.getAllAccountByCid(cid, uid)
                .stream()
                .collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity()));


        List<Object[]> resultList = apTransHeaderRepo.getCompanyInfo(cid);
        String companyName = "";
        String address = "";

        if (resultList != null && !resultList.isEmpty()) {
            Object[] row = resultList.getFirst(); // Lấy hàng đầu tiên
            // Kiểm tra row có 2 phần tử
            if (row.length >= 2) {
                companyName = (String) row[0];
                address = (String) row[1];
            }else if (row.length == 1){
                companyName = (String) row[0];
            }
        }
        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Sổ chi tiết công nợ phải thu").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address", address);
        return processExportDataV2(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_1);
    }

    public ResponseEntity<?> exportDataTrialBalanceGrouped(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        ARReportRequest reportRequest = convertJsonToRequest(jsonData);
        reportRequest.setCustomerId(Optional.ofNullable(reportRequest.getCustomerId()).orElse(0L));

        String customerIds = CommonUtils.arrayToString(reportRequest.getCustomerIds().toArray(), ",");
        String accountIds = CommonUtils.arrayToString(reportRequest.getAccountIds().toArray(), ",");
        String offsetAccountIds = ObjectUtils.isEmpty(reportRequest.getOffsetAccountIds())
                ? "" : CommonUtils.arrayToString(reportRequest.getOffsetAccountIds().toArray(), ",");

        List<ArTrialBalanceDetailReportDTO> reportDTOs = arTransHeaderService.trialBalanceDetailReportV2(
                cid, uid,
                ObjectUtils.isEmpty(reportRequest.getCustomerIds()) ? "" : customerIds,
                reportRequest.getCustomerId(),
                ObjectUtils.isEmpty(reportRequest.getAccountIds()) ? "" : accountIds,
                offsetAccountIds,
                ObjectUtils.isEmpty(reportRequest.getSearch()) ? "" : reportRequest.getSearch(),
                reportRequest.getFromDate(),
                reportRequest.getToDate()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        Map<Long, ErpAccountDTO> accountDTOByMap = CommonDataUtils.getAccountDTOByMap(cid, uid);

        Map<Long, List<ArTrialBalanceDetailReportDTO>> groupedByAccount =
                reportDTOs.stream()
                        .collect(Collectors.groupingBy(
                                dto -> dto.getAccountId() != null ? dto.getAccountId() : 0L,
                                LinkedHashMap::new,
                                Collectors.toList()
                        ));

        List<Map<String, Object>> listResult = new ArrayList<>();

        Map<Long, CustomerDTO> customerDTOMap =
                erpMdModuleService.getAllCustomerByCid(cid, uid)
                        .stream()
                        .collect(Collectors.toMap(
                                CustomerDTO::getId,
                                Function.identity(),
                                BinaryOperator.maxBy(
                                        Comparator.comparing(
                                                CustomerDTO::getCreateDate,
                                                Comparator.nullsFirst(Comparator.naturalOrder())
                                        )
                                )
                        ));

        BigDecimal totalEndDebit = BigDecimal.ZERO;
        BigDecimal totalEndCredit = BigDecimal.ZERO;

        for (Map.Entry<Long, List<ArTrialBalanceDetailReportDTO>> entry : groupedByAccount.entrySet()) {
            Long accountId = entry.getKey();
            List<ArTrialBalanceDetailReportDTO> accountRows = entry.getValue();
            ErpAccountDTO accountDTO = (accountId != null && accountId != 0L) ? accountDTOByMap.get(accountId) : null;
            String accountStr = formatAccountCodeName(accountDTO);
            String groupDisplay = StringUtils.isNotBlank(accountStr) ? ("Tài khoản: " + accountStr) : "Nhóm không tài khoản";

            Map<String, Object> accountHeaderRow = new LinkedHashMap<>();
            accountHeaderRow.put("documentNumber", groupDisplay);
            accountHeaderRow.put("mergeColumn", 7);
            accountHeaderRow.put("align", Map.of(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY));
            accountHeaderRow.put("fontStyle", "B");
            listResult.add(accountHeaderRow);

            int rowIndex = 1;
            for (ArTrialBalanceDetailReportDTO dto : accountRows) {
                if (ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v()
                        .equals(dto.getDescription())) {

                    if (dto.getDebitAmount() != null) {
                        totalEndDebit = totalEndDebit.add(dto.getDebitAmount());
                    }
                    if (dto.getCreditAmount() != null) {
                        totalEndCredit = totalEndCredit.add(dto.getCreditAmount());
                    }
                }
                CustomerDTO customer = customerDTOMap.get(dto.getCustomerId());
                ErpAccountDTO account = accountDTOByMap.getOrDefault(dto.getAccountId(), new ErpAccountDTO());
                ErpAccountDTO offsetAccount = accountDTOByMap.getOrDefault(dto.getOffsetAccountId(), new ErpAccountDTO());
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("stt", rowIndex++);
                row.put("customerCode", customer != null ? customer.getAccountCode() : "");
                row.put("customerName", customer != null ? customer.getAccountName() : "");
                row.put("documentNumber", dto.getDocumentNumber());
                row.put("postingDate", ExcelUtils.getDateString(dto.getPostingDate()));
                row.put("explain", dto.getDescription());
                row.put("accountCode", formatAccountCodeName(account));
                row.put("offsetAccountCode", offsetAccount.getAccountCode());
                row.put("offsetAccountName", offsetAccount.getAccountName());
                row.put("invoiceNumber", dto.getInvoiceNumber() != null ? dto.getInvoiceNumber() : "");
                row.put("debitAmount", dto.getDebitAmount());
                row.put("creditAmount",
                        ObjectUtils.isNotEmpty(dto.getCreditAmount())
                                ? dto.getCreditAmount()
                                : BigDecimal.ZERO
                );
                mapDescription(row, dto.getDescription());
                listResult.add(row);
            }
        }

        Map<String, Object> totalRow = new LinkedHashMap<>();
        totalRow.put("documentNumber", "Tổng cộng");
        totalRow.put("mergeColumn", 8);
        ExcelUtils.putAmountToRowDataV2(totalRow, "debitAmount", totalEndDebit);
        ExcelUtils.putAmountToRowDataV2(totalRow, "creditAmount", totalEndCredit);
        listResult.add(totalRow);

        List<Object[]> resultList = apTransHeaderRepo.getCompanyInfo(cid);
        String companyName = "";
        String address = "";

        if (resultList != null && !resultList.isEmpty()) {
            Object[] row = resultList.get(0);
            if (row.length >= 2) {
                companyName = (String) row[0];
                address = (String) row[1];
            } else if (row.length == 1) {
                companyName = (String) row[0];
            }
        }
        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Sổ chi tiết công nợ phải thu (Gom nhóm tài khoản)").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address", address);

        return processExportDataV2(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_1);
    }

    /**
     * TYPE_REPORT_1_CURRENCY
     * Sổ chi tiết công nợ phải thu theo ngoại tệ
     */
    public ResponseEntity<?> exportDataTrialBalanceDetailCurrency(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        ARReportRequest reportRequest = convertJsonToRequest(jsonData);

        reportRequest.setCustomerId(Optional.ofNullable(reportRequest.getCustomerId()).orElse(0L));

        String customerIds = ObjectUtils.isEmpty(reportRequest.getCustomerIds())
                ? "" : CommonUtils.arrayToString(reportRequest.getCustomerIds().toArray(), ",");
        String accountIds = ObjectUtils.isEmpty(reportRequest.getAccountIds())
                ? "" : CommonUtils.arrayToString(reportRequest.getAccountIds().toArray(), ",");
        String offsetAccountIds = ObjectUtils.isEmpty(reportRequest.getOffsetAccountIds())
                ? "" : CommonUtils.arrayToString(reportRequest.getOffsetAccountIds().toArray(), ",");

        List<ArTrialBalanceDetailCurrencyReportDTO> reportDTOs = arTransHeaderService.trialBalanceDetailCurrencyReport(
                cid, uid,
                customerIds,
                reportRequest.getCustomerId(),
                accountIds,
                offsetAccountIds,
                reportRequest.getCurrencyId(),
                ObjectUtils.isEmpty(reportRequest.getSearch()) ? "" : reportRequest.getSearch(),
                reportRequest.getFromDate(),
                reportRequest.getToDate()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        Map<Long, ErpAccountDTO> accountDTOByMap = CommonDataUtils.getAccountDTOByMap(cid, uid);
        Map<Long, UnitDTO> currencyDTOByMap = CommonDataUtils.getCurrencyDTOByMap(cid, uid);

        Map<Long, CustomerDTO> customerDTOMap =
                erpMdModuleService.getAllCustomerByCid(cid, uid)
                        .stream()
                        .collect(Collectors.toMap(
                                CustomerDTO::getId,
                                Function.identity(),
                                BinaryOperator.maxBy(
                                        Comparator.comparing(
                                                CustomerDTO::getCreateDate,
                                                Comparator.nullsFirst(Comparator.naturalOrder())
                                        )
                                )
                        ));

        List<Map<String, Object>> listResult = new ArrayList<>();

        // Tổng cộng số dư cuối kỳ theo từng loại tiền: [quy đổi Nợ, quy đổi Có, nguyên tệ Nợ, nguyên tệ Có]
        Map<Long, BigDecimal[]> totalByCurrency = new LinkedHashMap<>();

        int rowIndex = 1;
        for (ArTrialBalanceDetailCurrencyReportDTO dto : reportDTOs) {
            if (ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v().equals(dto.getDescription())) {
                BigDecimal[] total = totalByCurrency.computeIfAbsent(dto.getCurrencyId(),
                        k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
                total[0] = total[0].add(Optional.ofNullable(dto.getDebitAmount()).orElse(BigDecimal.ZERO));
                total[1] = total[1].add(Optional.ofNullable(dto.getCreditAmount()).orElse(BigDecimal.ZERO));
                total[2] = total[2].add(Optional.ofNullable(dto.getTransactionDebitAmount()).orElse(BigDecimal.ZERO));
                total[3] = total[3].add(Optional.ofNullable(dto.getTransactionCreditAmount()).orElse(BigDecimal.ZERO));
            }
            CustomerDTO customer = customerDTOMap.get(dto.getCustomerId());
            ErpAccountDTO account = accountDTOByMap.getOrDefault(dto.getAccountId(), new ErpAccountDTO());
            ErpAccountDTO offsetAccount = accountDTOByMap.getOrDefault(dto.getOffsetAccountId(), new ErpAccountDTO());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("stt", rowIndex++);
            row.put("customerCode", customer != null ? customer.getAccountCode() : "");
            row.put("customerName", customer != null ? customer.getAccountName() : "");
            row.put("documentNumber", dto.getDocumentNumber());
            row.put("postingDate", ExcelUtils.getDateString(dto.getPostingDate()));
            row.put("invoiceNumber", dto.getInvoiceNumber() != null ? dto.getInvoiceNumber() : "");
            row.put("explain", dto.getDescription());
            row.put("accountCode", account.getAccountCode());
            row.put("offsetAccountCode", offsetAccount.getAccountCode());
            row.put("currencyCode", currencyCode(currencyDTOByMap, dto.getCurrencyId()));
            ExcelUtils.putAmountToRowDataV2(row, "transactionDebitAmount", dto.getTransactionDebitAmount());
            ExcelUtils.putAmountToRowDataV2(row, "transactionCreditAmount", dto.getTransactionCreditAmount());
            ExcelUtils.putAmountToRowDataV2(row, "debitAmount", dto.getDebitAmount());
            ExcelUtils.putAmountToRowDataV2(row, "creditAmount", dto.getCreditAmount());
            mapDescription(row, dto.getDescription());
            listResult.add(row);
        }

        // Nguyên tệ khác loại không cộng chung được -> mỗi loại tiền 1 dòng Tổng cộng
        for (Map.Entry<Long, BigDecimal[]> entry : totalByCurrency.entrySet()) {
            BigDecimal[] total = entry.getValue();
            Map<String, Object> totalRow = new LinkedHashMap<>();
            totalRow.put("documentNumber", totalByCurrency.size() > 1
                    ? "Tổng cộng (" + currencyCode(currencyDTOByMap, entry.getKey()) + ")"
                    : "Tổng cộng");
            totalRow.put("mergeColumn", 9);
            ExcelUtils.putAmountToRowDataV2(totalRow, "transactionDebitAmount", total[2]);
            ExcelUtils.putAmountToRowDataV2(totalRow, "transactionCreditAmount", total[3]);
            ExcelUtils.putAmountToRowDataV2(totalRow, "debitAmount", total[0]);
            ExcelUtils.putAmountToRowDataV2(totalRow, "creditAmount", total[1]);
            listResult.add(totalRow);
        }

        List<Object[]> resultList = apTransHeaderRepo.getCompanyInfo(cid);
        String companyName = "";
        String address = "";
        if (resultList != null && !resultList.isEmpty()) {
            Object[] row = resultList.getFirst();
            if (row.length >= 2) {
                companyName = (String) row[0];
                address = (String) row[1];
            } else if (row.length == 1) {
                companyName = (String) row[0];
            }
        }
        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
        listDataFieldsTemplate.put("reportTitle", "Sổ chi tiết công nợ phải thu theo ngoại tệ".toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address", address);
        return processExportDataV2(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_1_CURRENCY);
    }

    private String currencyCode(Map<Long, UnitDTO> currencyDTOByMap, Long currencyId) {
        UnitDTO currency = currencyId == null ? null : currencyDTOByMap.get(currencyId);
        return currency != null && StringUtils.isNotBlank(currency.getCode()) ? currency.getCode() : "";
    }

    private boolean isSummaryLine(ArTrialBalanceDetailReportDTO dto) {
        return ConstantsAccounting.TRANSACTION_PERIOD.OPEN_BALANCE.v().equals(dto.getDescription())
                || ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v().equals(dto.getDescription())
                || ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v().equals(dto.getDescription());
    }

    private void mapDescription(Map<String, Object> row, String description) {
        if (description != null) {
            switch (description) {
                case "1":
                    row.put("explain", "Số dư đầu kỳ");
                    break;
                case "2":
                    row.put("explain", "Số phát sinh trong kỳ");
                    break;
                case "3":
                    row.put("explain", "Số dư cuối kỳ");
                    break;
                default:
                    break;
            }
        }
    }

    /**
     * TYPE_REPORT_2
     * Sổ chi tiết công nợ phải thu khách hàng
     */
    public ResponseEntity<?> exportDataAccountPayablePaymentReport(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        ARReportRequest reportRequest = convertJsonToRequest(jsonData);

        reportRequest.setCustomerId(Optional.ofNullable(reportRequest.getCustomerId()).orElse(0L));

        if (ObjectUtils.isEmpty(reportRequest.getCustomerIds())) {
            reportRequest.setCustomerIds(Set.of(0L));
        }

        if (ObjectUtils.isEmpty(reportRequest.getAccountIds())) {
            reportRequest.setAccountIds(Set.of(0L));
        }

        String customerIds = CommonUtils.arrayToString(reportRequest.getCustomerIds().toArray(), ",");
        String accountIds = CommonUtils.arrayToString(reportRequest.getAccountIds().toArray(), ",");
        String offsetAccountIds = ObjectUtils.isEmpty(reportRequest.getOffsetAccountIds())
                ? "" : CommonUtils.arrayToString(reportRequest.getOffsetAccountIds().toArray(), ",");

        List<ArAccountsReceivablePaymentsReportDTO> reportDTOs = arTransHeaderService.accountsReceivablePaymentsReportVer3(
                cid, uid,
                customerIds,
                reportRequest.getCustomerId(),
                accountIds,
                offsetAccountIds,
                ObjectUtils.isEmpty(reportRequest.getSearch()) ? "" : reportRequest.getSearch(),
                reportRequest.getFromDate(),
                reportRequest.getToDate()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        // Lay du lieu Tai khoan Map theo ID
        Map<Long, ErpAccountDTO> accountDTOByMap = CommonDataUtils.getAccountDTOByMap(cid, uid);

        Map<Long, List<ArAccountsReceivablePaymentsReportDTO>> groupedReportDTOs = reportDTOs
                .stream()
                .collect(Collectors.groupingBy(
                        ArAccountsReceivablePaymentsReportDTO::getAccountId,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        List<Map<String, Object>> listResult = new ArrayList<>();

        for (Map.Entry<Long, List<ArAccountsReceivablePaymentsReportDTO>> entry : groupedReportDTOs.entrySet()) {
            Long accountId = entry.getKey();
            ErpAccountDTO accountDTO = accountDTOByMap.getOrDefault(accountId, new ErpAccountDTO());
            String accountName = ObjectUtils.isNotEmpty(accountDTO)
                    ? (accountDTO.getAccountCode() + " - " + accountDTO.getAccountName())
                    : StringUtils.EMPTY;

            List<ArAccountsReceivablePaymentsReportDTO> DTOs = entry.getValue();

            // Tao dong Tai khoan
            Map<String, Object> accountRow = new LinkedHashMap<>();
            accountRow.put("postingDate", "Tài khoản: " + accountName);
            accountRow.put("mergeColumn", 8); // Danh dau Merge tu Column 1 den Column 8 cua dong
            listResult.add(accountRow);

            int rowIndex = 1;
            for (ArAccountsReceivablePaymentsReportDTO dto : DTOs) {
                ErpAccountDTO offsetAccountDTO = accountDTOByMap.getOrDefault(dto.getOffsetAccountId(), new ErpAccountDTO());

                Map<String, Object> rowData = new LinkedHashMap<>();
                rowData.put("stt", rowIndex++);
                rowData.put("postingDate", ExcelUtils.getDateString(dto.getPostingDate()));
                rowData.put("documentNumber", dto.getDocumentNumber());
                rowData.put("documentDate", ExcelUtils.getDateString(dto.getDocumentDate()));
                // rowData.put("description", dto.getDescription());
                rowData.put("explain", ObjectUtils.isEmpty(dto.getOffsetAccountId())
                        ? ExcelUtils.getExplain(dto.getDescription())
                        : dto.getDescription()
                );
                rowData.put("offsetAccountId", dto.getOffsetAccountId());
                rowData.put("offsetAccountCode", ObjectUtils.isNotEmpty(offsetAccountDTO)
                        ? offsetAccountDTO.getAccountCode()
                        : StringUtils.EMPTY);
                rowData.put("offsetAccountName", ObjectUtils.isNotEmpty(offsetAccountDTO)
                        ? offsetAccountDTO.getAccountName()
                        : StringUtils.EMPTY);
                rowData.put("discountDueDate", ExcelUtils.getDateString(dto.getDiscountDueDate()));

                BigDecimal currentAccountDebitBalance = ObjectUtils.isNotEmpty(dto.getAccountDebitBalance())
                        ? dto.getAccountDebitBalance().abs()
                        : BigDecimal.ZERO;
                rowData.put( "accountDebitBalance", currentAccountDebitBalance);

                BigDecimal currentAccountCreditBalance = ObjectUtils.isNotEmpty(dto.getAccountCreditBalance())
                        ? dto.getAccountCreditBalance().abs()
                        : BigDecimal.ZERO;
                rowData.put("accountCreditBalance", currentAccountCreditBalance);

                BigDecimal currentLocalDebitAmount = ObjectUtils.isNotEmpty(dto.getLocalDebitAmount())
                        ? dto.getLocalDebitAmount().abs()
                        : BigDecimal.ZERO;
                rowData.put( "localDebitAmount", currentLocalDebitAmount);

                BigDecimal currentLocalCreditAmount = ObjectUtils.isNotEmpty(dto.getLocalCreditAmount())
                        ? dto.getLocalCreditAmount().abs()
                        : BigDecimal.ZERO;
                rowData.put( "localCreditAmount", currentLocalCreditAmount);

                listResult.add(rowData);
            }
        }

        Map<Long, ErpAccountDTO> ErpAccountDTOS = erpMdModuleService.getAllAccountByCid(cid, uid)
                .stream()
                .collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity()));

        List<Object[]> resultList = apTransHeaderRepo.getCompanyInfo(cid);
        String companyName = "";
        String address = "";

        if (resultList != null && !resultList.isEmpty()) {
            Object[] row = resultList.get(0); // Lấy hàng đầu tiên
            // Kiểm tra row có 2 phần tử
            if (row.length >= 2) {
                companyName = (String) row[0];
                address = (String) row[1];
            }else if (row.length == 1){
                companyName = (String) row[0];
            }
        }
        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Sổ chi tiết thanh toán với người mua").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address", address);
        return processExportDataV2(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_2);
    }

    public ResponseEntity<?> exportDataAccountPayablePaymentReportDetail(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        ARReportRequest reportRequest = convertJsonToRequest(jsonData);
        reportRequest.setCustomerId(Optional.ofNullable(reportRequest.getCustomerId()).orElse(0L));

        if (ObjectUtils.isEmpty(reportRequest.getCustomerIds())) {
            reportRequest.setCustomerIds(Set.of(0L));
        }

        if (ObjectUtils.isEmpty(reportRequest.getAccountIds())) {
            reportRequest.setAccountIds(Set.of(0L));
        }

        String customerIds = CommonUtils.arrayToString(reportRequest.getCustomerIds().toArray(), ",");
        String accountIds = CommonUtils.arrayToString(reportRequest.getAccountIds().toArray(), ",");
        String offsetAccountIds = ObjectUtils.isEmpty(reportRequest.getOffsetAccountIds())
                ? "" : CommonUtils.arrayToString(reportRequest.getOffsetAccountIds().toArray(), ",");

        List<ArAccountsReceivablePaymentsReportDTO> reportDTOs = arTransHeaderService.accountsReceivablePaymentsReportVer3(
                cid, uid,
                customerIds,
                reportRequest.getCustomerId(),
                accountIds,
                offsetAccountIds,
                ObjectUtils.isEmpty(reportRequest.getSearch()) ? "" : reportRequest.getSearch(),
                reportRequest.getFromDate(),
                reportRequest.getToDate()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        Map<Long, ErpAccountDTO> accountDTOByMap = CommonDataUtils.getAccountDTOByMap(cid, uid);

        List<Map<String, Object>> listResult = new ArrayList<>();

        int rowIndex = 1;
        for (ArAccountsReceivablePaymentsReportDTO dto : reportDTOs) {
            ErpAccountDTO accountDTO = accountDTOByMap.getOrDefault(dto.getAccountId(), new ErpAccountDTO());
            ErpAccountDTO offsetAccountDTO = accountDTOByMap.getOrDefault(dto.getOffsetAccountId(), new ErpAccountDTO());

            Map<String, Object> rowData = new LinkedHashMap<>();
            rowData.put("stt", rowIndex++);
            rowData.put("postingDate", ExcelUtils.getDateString(dto.getPostingDate()));
            rowData.put("accountCode", formatAccountCodeName(accountDTO));
            rowData.put("documentNumber", dto.getDocumentNumber());
            rowData.put("documentDate", ExcelUtils.getDateString(dto.getDocumentDate()));
            rowData.put("explain", ObjectUtils.isEmpty(dto.getOffsetAccountId())
                    ? ExcelUtils.getExplain(dto.getDescription())
                    : dto.getDescription()
            );
            rowData.put("offsetAccountId", dto.getOffsetAccountId());
            rowData.put("offsetAccountCode", formatAccountCodeName(offsetAccountDTO));
            rowData.put("discountDueDate", ExcelUtils.getDateString(dto.getDiscountDueDate()));

            BigDecimal currentAccountDebitBalance = ObjectUtils.isNotEmpty(dto.getAccountDebitBalance())
                    ? dto.getAccountDebitBalance().abs()
                    : BigDecimal.ZERO;
            rowData.put("accountDebitBalance", currentAccountDebitBalance);

            BigDecimal currentAccountCreditBalance = ObjectUtils.isNotEmpty(dto.getAccountCreditBalance())
                    ? dto.getAccountCreditBalance().abs()
                    : BigDecimal.ZERO;
            rowData.put("accountCreditBalance", currentAccountCreditBalance);

            BigDecimal currentLocalDebitAmount = ObjectUtils.isNotEmpty(dto.getLocalDebitAmount())
                    ? dto.getLocalDebitAmount().abs()
                    : BigDecimal.ZERO;
            rowData.put("localDebitAmount", currentLocalDebitAmount);

            BigDecimal currentLocalCreditAmount = ObjectUtils.isNotEmpty(dto.getLocalCreditAmount())
                    ? dto.getLocalCreditAmount().abs()
                    : BigDecimal.ZERO;
            rowData.put("localCreditAmount", currentLocalCreditAmount);

            listResult.add(rowData);
        }

        List<Object[]> resultList = apTransHeaderRepo.getCompanyInfo(cid);
        String companyName = "";
        String address = "";

        if (resultList != null && !resultList.isEmpty()) {
            Object[] row = resultList.get(0);
            if (row.length >= 2) {
                companyName = (String) row[0];
                address = (String) row[1];
            } else if (row.length == 1) {
                companyName = (String) row[0];
            }
        }
        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Sổ chi tiết thanh toán với khách hàng").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address", address);

        return processExportDataV2(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_2_DETAIL);
    }

    /**
     * TYPE_REPORT_3
     * Bảng kê hóa đơn, chứng từ hàng hóa, dịch vụ bán ra
     */
    public ResponseEntity<?> exportDataInvoiceSales(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }
        ARReportRequest reportRequest = convertJsonToRequest(jsonData);
        List<SalesInvoiceListReportDTO> reportDTOs = arTransHeaderService.listInvoiceReport(cid, uid,
                DateTimeUtils.normalizeFromDate(reportRequest.getFromDate()),
                DateTimeUtils.normalizeToDateExclusive(reportRequest.getToDate()),
                DateTimeUtils.normalizeFromDate(reportRequest.getFromDateInvoice()),
                DateTimeUtils.normalizeToDateExclusive(reportRequest.getToDateInvoice())
        );
        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }
        // Lay du lieu Khach hang Map theo ID
        Map<Long, CustomerDTO> customerDTOByMap = CommonDataUtils.getCustomerDTOByMap(cid, uid);
        // Lay du lieu Thue Map theo ID
        Set<Long> taxIds = CommonUtils.extractSetValues(reportDTOs, SalesInvoiceListReportDTO::getTaxId);
        Map<Long, TaxDTO> taxDTOByMap = CommonDataUtils.getTaxDTOs(cid, uid, taxIds);
        Map<Long, List<SalesInvoiceListReportDTO>> groupedReportDTOs = reportDTOs
                .stream()
                .collect(Collectors.groupingBy(
                        SalesInvoiceListReportDTO::getTaxId,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));
        List<Map<String, Object>> listResult = new ArrayList<>();
        Map <String, Object> totalSum = new LinkedHashMap<>();
        BigDecimal sumRevenueNonTaxAll = BigDecimal.valueOf(0L);
        BigDecimal sumGtgtHaveDeductedAll = BigDecimal.valueOf(0L);
        BigDecimal sumTotalAmountAll = BigDecimal.valueOf(0L);
        for (Map.Entry<Long, List<SalesInvoiceListReportDTO>> entry : groupedReportDTOs.entrySet()) {
            Long taxId = entry.getKey();
            TaxDTO taxDTO = taxDTOByMap.getOrDefault(taxId, new TaxDTO());
            List<SalesInvoiceListReportDTO> DTOs = entry.getValue();
            // Tao dong Tax
            Map<String, Object> taxRow = new LinkedHashMap<>();
            taxRow.put("stt", ObjectUtils.isNotEmpty(taxDTO) ? taxDTO.getTaxName() : StringUtils.EMPTY);
            taxRow.put("mergeColumn", 12);  // Merge tu Column 1 den cot Thue GTGT
            listResult.add(taxRow);
            BigDecimal sumRevenueNonTax = BigDecimal.valueOf(0L);
            BigDecimal sumGtgtHaveDeducted = BigDecimal.valueOf(0L);
            BigDecimal sumTotalAmount = BigDecimal.valueOf(0L);
            int rowIndex = 1;
            for (SalesInvoiceListReportDTO dto : DTOs) {
                CustomerDTO customerDTO = customerDTOByMap.getOrDefault(dto.getCustomerId(), new CustomerDTO());
                Map<String, Object> rowData = new LinkedHashMap<>();
                rowData.put("stt", rowIndex++);
                rowData.put("level", dto.getLevel());
                rowData.put("invoiceNumber", dto.getInvoiceNumber());
                rowData.put("invoiceDate", ExcelUtils.getDateString(dto.getInvoiceDate()));
                rowData.put("customerId", dto.getCustomerId());
                rowData.put("customerCode", ObjectUtils.isNotEmpty(customerDTO)
                        ? customerDTO.getAccountCode()
                        : StringUtils.EMPTY);
                rowData.put("customerName", ObjectUtils.isNotEmpty(customerDTO)
                        ? customerDTO.getAccountName()
                        : StringUtils.EMPTY);
                rowData.put("salesPersonName", dto.getSalesPersonName());
                rowData.put("salesPersonTaxCode", dto.getSalesPersonTaxCode());
                rowData.put("noted", dto.getNoted());
                rowData.put("taxId", dto.getTaxId());
                rowData.put("taxName", taxDTO.getTaxName());
                rowData.put("revenueNonTax", dto.getRevenueNonTax());
                BigDecimal taxRate = dto.getTaxRate();
                rowData.put("taxRate", taxRate != null ? taxRate.stripTrailingZeros().toPlainString() + "%" : "KCT");
                rowData.put("gtgtHaveDeducted", dto.getGtgtHaveDeducted());
                rowData.put("documentNumber", dto.getDocumentNumber());
                rowData.put("invoiceFormat", dto.getInvoiceFormat());
                rowData.put("invoiceSign", dto.getInvoiceSign());
                rowData.put("address", dto.getAddress());
                rowData.put("totalAmount", dto.getTotalAmount());
                listResult.add(rowData);
                sumRevenueNonTax = sumRevenueNonTax.add(dto.getRevenueNonTax());
                sumGtgtHaveDeducted = sumGtgtHaveDeducted.add(dto.getGtgtHaveDeducted());
                sumTotalAmount = sumTotalAmount.add(dto.getTotalAmount());
                sumRevenueNonTaxAll = sumRevenueNonTaxAll.add(dto.getRevenueNonTax());
                sumGtgtHaveDeductedAll = sumGtgtHaveDeductedAll.add(dto.getGtgtHaveDeducted());
                sumTotalAmountAll = sumTotalAmountAll.add(dto.getTotalAmount());
            }
            Map<String, Object> rowSum = new LinkedHashMap<>();
            rowSum.put("stt", "Tổng cộng");
            rowSum.put("mergeColumn", 9);  // Danh dau Merge tu Column 1 den Column 5 cua dong
            ExcelUtils.putAmountToRowData(rowSum, "revenueNonTax", sumRevenueNonTax);
            ExcelUtils.putAmountToRowData(rowSum, "gtgtHaveDeducted", sumGtgtHaveDeducted);
            ExcelUtils.putAmountToRowData(rowSum, "totalAmount", sumTotalAmount);
            listResult.add(rowSum);
        }
        totalSum.put("stt", "Tổng số tiền của các loại GTGT");
        totalSum.put("mergeColumn", 9);
        ExcelUtils.putAmountToRowData(totalSum, "revenueNonTax", sumRevenueNonTaxAll);
        ExcelUtils.putAmountToRowData(totalSum, "gtgtHaveDeducted",
                sumGtgtHaveDeductedAll);
        ExcelUtils.putAmountToRowData(totalSum, "totalAmount", sumTotalAmountAll);
        listResult.add(totalSum);

        Map<Long, ErpAccountDTO> ErpAccountDTOS = erpMdModuleService.getAllAccountByCid(cid, uid)
                .stream()
                .collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity()));


        List<Object[]> resultList = apTransHeaderRepo.getCompanyInfo(cid);
        String companyName = "";
        String address = "";

        if (resultList != null && !resultList.isEmpty()) {
            Object[] row = resultList.get(0); // Lấy hàng đầu tiên
            // Kiểm tra row có 2 phần tử
            if (row.length >= 2) {
                companyName = (String) row[0];
                address = (String) row[1];
            }else if (row.length == 1){
                companyName = (String) row[0];
            }
        }
        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Bảng kê hóa đơn, chứng từ hàng hóa, dịch vụ bán ra").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address", address);

        return processExportDataV2(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_3);
    }

    public ResponseEntity<?> exportDataInvoiceSalesDetail(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }
        ARReportRequest reportRequest = convertJsonToRequest(jsonData);
        List<SalesInvoiceListReportDTO> reportDTOs = arTransHeaderService.listInvoiceReport(cid, uid,
                DateTimeUtils.normalizeFromDate(reportRequest.getFromDate()),
                DateTimeUtils.normalizeToDateExclusive(reportRequest.getToDate()),
                DateTimeUtils.normalizeFromDate(reportRequest.getFromDateInvoice()),
                DateTimeUtils.normalizeToDateExclusive(reportRequest.getToDateInvoice())
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        Map<Long, CustomerDTO> customerDTOByMap = CommonDataUtils.getCustomerDTOByMap(cid, uid);
        Set<Long> taxIds = CommonUtils.extractSetValues(reportDTOs, SalesInvoiceListReportDTO::getTaxId);
        Map<Long, TaxDTO> taxDTOByMap = CommonDataUtils.getTaxDTOs(cid, uid, taxIds);
        List<Map<String, Object>> listResult = new ArrayList<>();
        BigDecimal sumRevenueNonTax = BigDecimal.ZERO;
        BigDecimal sumGtgtHaveDeducted = BigDecimal.ZERO;
        BigDecimal sumTotalAmount = BigDecimal.ZERO;

        int rowIndex = 1;
        for (SalesInvoiceListReportDTO dto : reportDTOs) {
            if (dto.getLevel() != null && dto.getLevel() <= 0) {
                continue;
            }
            CustomerDTO customerDTO = customerDTOByMap.getOrDefault(dto.getCustomerId(), new CustomerDTO());
            TaxDTO taxDTO = taxDTOByMap.get(dto.getTaxId());
            String taxName = StringUtils.isNotBlank(dto.getTaxName())
                    ? dto.getTaxName()
                    : (taxDTO != null && StringUtils.isNotBlank(taxDTO.getTaxName()) ? taxDTO.getTaxName() : "");
            String customerName = StringUtils.isNotBlank(dto.getSalesPersonName())
                    ? dto.getSalesPersonName()
                    : (customerDTO != null ? customerDTO.getAccountName() : "");
            String customerTaxCode = StringUtils.isNotBlank(dto.getSalesPersonTaxCode())
                    ? dto.getSalesPersonTaxCode()
                    : (customerDTO != null ? customerDTO.getTaxCode() : "");

            BigDecimal taxRate = dto.getTaxRate();
            String taxRateDisplay = (taxRate != null)
                    ? taxRate.stripTrailingZeros().toPlainString() + "%"
                    : "KCT";

            Map<String, Object> rowData = new LinkedHashMap<>();
            rowData.put("stt", rowIndex++);
            rowData.put("documentNumber", dto.getDocumentNumber());
            rowData.put("invoiceFormat", dto.getInvoiceFormat());
            rowData.put("invoiceSign", dto.getInvoiceSign());
            rowData.put("taxName", taxName);
            rowData.put("invoiceNumber", dto.getInvoiceNumber());
            rowData.put("invoiceDate", ExcelUtils.getDateString(dto.getInvoiceDate()));
            rowData.put("salesPersonName", customerName);
            rowData.put("address", dto.getAddress());
            rowData.put("salesPersonTaxCode", customerTaxCode);
            rowData.put("revenueNonTax", dto.getRevenueNonTax());
            rowData.put("taxRate", taxRateDisplay);
            rowData.put("gtgtHaveDeducted", dto.getGtgtHaveDeducted());
            rowData.put("totalAmount", dto.getTotalAmount());
            rowData.put("noted", dto.getNoted());

            if (dto.getRevenueNonTax() != null) sumRevenueNonTax = sumRevenueNonTax.add(dto.getRevenueNonTax());
            if (dto.getGtgtHaveDeducted() != null) sumGtgtHaveDeducted = sumGtgtHaveDeducted.add(dto.getGtgtHaveDeducted());
            if (dto.getTotalAmount() != null) sumTotalAmount = sumTotalAmount.add(dto.getTotalAmount());

            listResult.add(rowData);
        }

        SalesInvoiceListReportDTO grandTotalDTO = reportDTOs.stream()
                .filter(dto -> dto.getLevel() != null && dto.getLevel() == -1)
                .findFirst()
                .orElse(null);

        BigDecimal finalRevenueNonTax = grandTotalDTO != null ? grandTotalDTO.getRevenueNonTax() : sumRevenueNonTax;
        BigDecimal finalGtgtHaveDeducted = grandTotalDTO != null ? grandTotalDTO.getGtgtHaveDeducted() : sumGtgtHaveDeducted;
        BigDecimal finalTotalAmount = grandTotalDTO != null ? grandTotalDTO.getTotalAmount() : sumTotalAmount;

        Map<String, Object> rowDataTotal = new LinkedHashMap<>();
        rowDataTotal.put("stt", "Tổng cộng");
        rowDataTotal.put("mergeColumn", 10);
        rowDataTotal.put("revenueNonTax", finalRevenueNonTax);
        rowDataTotal.put("gtgtHaveDeducted", finalGtgtHaveDeducted);
        rowDataTotal.put("totalAmount", finalTotalAmount);
        listResult.add(rowDataTotal);

        List<Object[]> resultList = apTransHeaderRepo.getCompanyInfo(cid);
        String companyName = "";
        String address = "";

        if (resultList != null && !resultList.isEmpty()) {
            Object[] row = resultList.get(0);
            if (row.length >= 2) {
                companyName = (String) row[0];
                address = (String) row[1];
            } else if (row.length == 1) {
                companyName = (String) row[0];
            }
        }
        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Bảng kê hóa đơn, chứng từ hàng hóa, dịch vụ bán ra").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address", address);
        return processExportDataV2(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_3_DETAIL);
    }

    /**
     * TYPE_REPORT_4
     * Sổ chi tiết công nợ phải thu theo tuổi nợ
     */
    public ResponseEntity<?> exportDataAgedTrialBalance(Long cid, String uid, MultipartFile file, String jsonData, ZoneId zone) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        ARReportRequest reportRequest = convertJsonToRequest(jsonData);

        if (ObjectUtils.isEmpty(reportRequest.getCustomerIds())) {
            reportRequest.setCustomerIds(Set.of(0L));
        }

        if (ObjectUtils.isEmpty(reportRequest.getAccountIds())) {
            reportRequest.setAccountIds(Set.of(0L));
        }

        String customerIds = CommonUtils.arrayToString(reportRequest.getCustomerIds().toArray(), ",");
        String accountIds = CommonUtils.arrayToString(reportRequest.getAccountIds().toArray(), ",");

        List<ArAgedTrialBalanceReportDTO> reportDTOs = arTransHeaderService.listAgedTrialBalance(
                cid, uid,
                customerIds,
                accountIds,
                reportRequest.getToDate(),
                zone,
                reportRequest.getPaymentStatus()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        // Lay du lieu Khach hang Map theo ID
        Map<Long, CustomerDTO> customerDTOByMap = CommonDataUtils.getCustomerDTOByMap(cid, uid);

        Map<Long, List<ArAgedTrialBalanceReportDTO>> groupedReportDTOs = reportDTOs.stream()
                .collect(Collectors.groupingBy(
                        ArAgedTrialBalanceReportDTO::getCustomerId,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        List<Map<String, Object>> listResult = new LinkedList<>();

        BigDecimal sumTotalDebitAmount = BigDecimal.ZERO;
        BigDecimal sumNonDueAmount = BigDecimal.ZERO;
        BigDecimal sumOverDue1To30Amount = BigDecimal.ZERO;
        BigDecimal sumOverDue31To60Amount = BigDecimal.ZERO;
        BigDecimal sumOverDueOver60Amount = BigDecimal.ZERO;
        BigDecimal sumTotalDebitDueAmount = BigDecimal.ZERO;

        int index = 1;
        for (Map.Entry<Long, List<ArAgedTrialBalanceReportDTO>> entry : groupedReportDTOs.entrySet()) {
            Long customerId = entry.getKey();
            CustomerDTO customerDTO = customerDTOByMap.getOrDefault(customerId, new CustomerDTO());
            String customerName = ObjectUtils.isNotEmpty(customerDTO)
                    ? (customerDTO.getAccountCode() + " - " + customerDTO.getAccountName())
                    : StringUtils.EMPTY;

            List<ArAgedTrialBalanceReportDTO> DTOs = entry.getValue();

            // Tao dong Nhom cac dong con
            Map<String, Object> groupByRow = new LinkedHashMap<>();
            groupByRow.put("stt", index);
            groupByRow.put("documentNumber", "Mã Khách Hàng: " + customerName);
            groupByRow.put("mergeColumn", 8);  // Danh dau Merge tu Column 1 den Column 8 cua dong
            listResult.add(groupByRow);
            index++;

            int rowIndex = 1;
            for (ArAgedTrialBalanceReportDTO dto : DTOs) {
                Map<String, Object> rowData = new LinkedHashMap<>();
                rowData.put("stt", rowIndex++);

                BigDecimal currentTotalDebitAmount = dto.getTotalDebitAmount();
                BigDecimal currentNonDueAmount = dto.getNonDueAmount();
                if (dto.getDueAmount() != null && dto.getDueAmount().compareTo(BigDecimal.ZERO) != 0) {
                    currentNonDueAmount = dto.getDueAmount();
                }
                if (dto.getInDueAmount() != null && dto.getInDueAmount().compareTo(BigDecimal.ZERO) != 0) {
                    currentNonDueAmount = dto.getInDueAmount();
                }
                BigDecimal currentOverDue1To30Amount = dto.getOverDue1_30Amount();
                BigDecimal currentOverDue31To60Amount = dto.getOverDue31_60Amount();
                BigDecimal currentOverDueOver60Amount = dto.getOverDueOver60Amount();
                BigDecimal currentTotalDebitDueAmount = dto.getTotalDebitDueAmount();

                if (ObjectUtils.isNotEmpty(dto.getDocumentNumber())
                        && dto.getDocumentNumber().equalsIgnoreCase("Total")) {
                    rowData.put("documentNumber", "Tổng Cộng theo đối tượng");
                    rowData.put("mergeColumn", 4);  // Danh dau Merge tu Column 1 den Column 4 cua dong
                    sumTotalDebitAmount = sumTotalDebitAmount.add(currentTotalDebitAmount);
                    sumNonDueAmount = sumNonDueAmount.add(currentNonDueAmount);
                    sumOverDue1To30Amount = sumOverDue1To30Amount.add(currentOverDue1To30Amount);
                    sumOverDue31To60Amount = sumOverDue31To60Amount.add(currentOverDue31To60Amount);
                    sumOverDueOver60Amount = sumOverDueOver60Amount.add(currentOverDueOver60Amount);
                    sumTotalDebitDueAmount = sumTotalDebitDueAmount.add(currentTotalDebitDueAmount);
                } else {
                    rowData.put("customerId", dto.getCustomerId());
                    rowData.put("customerCode", customerDTO.getAccountCode());
                    rowData.put("customerName", customerDTO.getAccountName());

                    rowData.put("documentNumber", dto.getDocumentNumber());
                    rowData.put("postingDate", ExcelUtils.getDateString(dto.getPostingDate()));
                    rowData.put("invoiceNumber", dto.getInvoiceNumber());
                    rowData.put("description", dto.getDescription());
                    rowData.put("inDueDate", ExcelUtils.getDateString(dto.getInDueDate()));
                    BigDecimal currentDueAmount = dto.getDueAmount();
                    rowData.put( "dueAmount", currentDueAmount);
                    putAgedPaymentInfo(rowData, dto);
                }
                rowData.put("dueDay", dto.getDueDay());
                rowData.put( "dueDay", dto.getDueDay());
                rowData.put( "totalDebitAmount", currentTotalDebitAmount);
                rowData.put( "nonDueAmount", currentNonDueAmount);
                rowData.put( "overDue1To30Amount", currentOverDue1To30Amount);
                rowData.put( "overDue31To60Amount", currentOverDue31To60Amount);
                rowData.put( "overDueOver60Amount", currentOverDueOver60Amount);
                rowData.put( "totalDebitDueAmount", currentTotalDebitDueAmount);
                listResult.add(rowData);
            }
        }
        Map<String, Object> sumRow = new LinkedHashMap<>();
        sumRow.put("documentNumber", "Tổng cộng");
        sumRow.put("mergeColumn", 4);

        sumRow.put( "totalDebitAmount", sumTotalDebitAmount);
        sumRow.put( "nonDueAmount", sumNonDueAmount);
        sumRow.put( "overDue1To30Amount", sumOverDue1To30Amount);
        sumRow.put( "overDue31To60Amount", sumOverDue31To60Amount);
        sumRow.put( "overDueOver60Amount", sumOverDueOver60Amount);
        sumRow.put( "totalDebitDueAmount", sumTotalDebitDueAmount);
        listResult.add(sumRow);

        Map<Long, ErpAccountDTO> ErpAccountDTOS = erpMdModuleService.getAllAccountByCid(cid, uid)
                .stream()
                .collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity()));


        List<Object[]> resultList = apTransHeaderRepo.getCompanyInfo(cid);
        String companyName = "";
        String address = "";

        if (resultList != null && !resultList.isEmpty()) {
            Object[] row = resultList.get(0); // Lấy hàng đầu tiên
            // Kiểm tra row có 2 phần tử
            if (row.length >= 2) {
                companyName = (String) row[0];
                address = (String) row[1];
            }else if (row.length == 1){
                companyName = (String) row[0];
            }
        }
        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Sổ chi tiết công nợ phải thu theo tuổi nợ").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address", address);

        return processExportDataV2(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_4);
    }

    // Cột trạng thái thanh toán / ngày thanh toán / số chứng từ thanh toán của báo cáo tuổi nợ
    private static void putAgedPaymentInfo(Map<String, Object> rowData, ArAgedTrialBalanceReportDTO dto) {
        rowData.put("paymentStatus", com.xdp.erp.accounting.utils.Constants.agedPaymentStatusLabel(dto.getPaymentStatus()));
        rowData.put("paymentDate", ExcelUtils.getDateString(dto.getPaymentDate()));
        rowData.put("paymentDocumentNumber", dto.getPaymentDocumentNumber());
    }

    public ResponseEntity<?> exportDataAgedTrialBalanceDetail(Long cid, String uid, MultipartFile file, String jsonData, ZoneId zone) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        ARReportRequest reportRequest = convertJsonToRequest(jsonData);

        if (ObjectUtils.isEmpty(reportRequest.getCustomerIds())) {
            reportRequest.setCustomerIds(Set.of(0L));
        }

        if (ObjectUtils.isEmpty(reportRequest.getAccountIds())) {
            reportRequest.setAccountIds(Set.of(0L));
        }

        String customerIds = CommonUtils.arrayToString(reportRequest.getCustomerIds().toArray(), ",");
        String accountIds = CommonUtils.arrayToString(reportRequest.getAccountIds().toArray(), ",");

        List<ArAgedTrialBalanceReportDTO> reportDTOs = arTransHeaderService.listAgedTrialBalance(
                cid, uid,
                customerIds,
                accountIds,
                reportRequest.getToDate(),
                zone,
                reportRequest.getPaymentStatus()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        Map<Long, CustomerDTO> customerDTOByMap = CommonDataUtils.getCustomerDTOByMap(cid, uid);

        List<Map<String, Object>> listResult = new LinkedList<>();

        BigDecimal sumTotalDebitAmount = BigDecimal.ZERO;
        BigDecimal sumNonDueAmount = BigDecimal.ZERO;
        BigDecimal sumOverDue1To30Amount = BigDecimal.ZERO;
        BigDecimal sumOverDue31To60Amount = BigDecimal.ZERO;
        BigDecimal sumOverDueOver60Amount = BigDecimal.ZERO;
        BigDecimal sumTotalDebitDueAmount = BigDecimal.ZERO;

        int rowIndex = 1;
        for (ArAgedTrialBalanceReportDTO dto : reportDTOs) {
            if (ObjectUtils.isNotEmpty(dto.getDocumentNumber())
                    && dto.getDocumentNumber().equalsIgnoreCase("Total")) {
                continue;
            }

            CustomerDTO customerDTO = customerDTOByMap.getOrDefault(dto.getCustomerId(), new CustomerDTO());
            String customerDisplay = StringUtils.EMPTY;
            if (ObjectUtils.isNotEmpty(customerDTO) && StringUtils.isNotBlank(customerDTO.getAccountCode())) {
                customerDisplay = StringUtils.isNotBlank(customerDTO.getAccountName())
                        ? (customerDTO.getAccountCode() + " - " + customerDTO.getAccountName())
                        : customerDTO.getAccountCode();
            }

            BigDecimal currentTotalDebitAmount = dto.getTotalDebitAmount();
            BigDecimal currentNonDueAmount = dto.getNonDueAmount();
            if (dto.getDueAmount() != null && dto.getDueAmount().compareTo(BigDecimal.ZERO) != 0) {
                currentNonDueAmount = dto.getDueAmount();
            }
            if (dto.getInDueAmount() != null && dto.getInDueAmount().compareTo(BigDecimal.ZERO) != 0) {
                currentNonDueAmount = dto.getInDueAmount();
            }
            BigDecimal currentOverDue1To30Amount = dto.getOverDue1_30Amount();
            BigDecimal currentOverDue31To60Amount = dto.getOverDue31_60Amount();
            BigDecimal currentOverDueOver60Amount = dto.getOverDueOver60Amount();
            BigDecimal currentTotalDebitDueAmount = dto.getTotalDebitDueAmount();

            if (currentTotalDebitAmount != null) sumTotalDebitAmount = sumTotalDebitAmount.add(currentTotalDebitAmount);
            if (currentNonDueAmount != null) sumNonDueAmount = sumNonDueAmount.add(currentNonDueAmount);
            if (currentOverDue1To30Amount != null) sumOverDue1To30Amount = sumOverDue1To30Amount.add(currentOverDue1To30Amount);
            if (currentOverDue31To60Amount != null) sumOverDue31To60Amount = sumOverDue31To60Amount.add(currentOverDue31To60Amount);
            if (currentOverDueOver60Amount != null) sumOverDueOver60Amount = sumOverDueOver60Amount.add(currentOverDueOver60Amount);
            if (currentTotalDebitDueAmount != null) sumTotalDebitDueAmount = sumTotalDebitDueAmount.add(currentTotalDebitDueAmount);

            Map<String, Object> rowData = new LinkedHashMap<>();
            rowData.put("stt", rowIndex++);
            rowData.put("documentNumber", dto.getDocumentNumber());
            rowData.put("postingDate", ExcelUtils.getDateString(dto.getPostingDate()));
            rowData.put("invoiceNumber", dto.getInvoiceNumber());
            rowData.put("customerCode", customerDisplay);
            rowData.put("description", dto.getDescription());
            rowData.put("totalDebitAmount", currentTotalDebitAmount);
            rowData.put("nonDueAmount", currentNonDueAmount);
            rowData.put("inDueDate", ExcelUtils.getDateString(dto.getInDueDate()));
            rowData.put("dueAmount", dto.getDueAmount());
            rowData.put("overDue1To30Amount", currentOverDue1To30Amount);
            rowData.put("overDue31To60Amount", currentOverDue31To60Amount);
            rowData.put("overDueOver60Amount", currentOverDueOver60Amount);
            rowData.put("dueDay", dto.getDueDay());
            rowData.put("totalDebitDueAmount", currentTotalDebitDueAmount);
            putAgedPaymentInfo(rowData, dto);

            listResult.add(rowData);
        }

        Map<String, Object> sumRow = new LinkedHashMap<>();
        sumRow.put("documentNumber", "Tổng cộng");
        sumRow.put("mergeColumn", 6);
        sumRow.put("totalDebitAmount", sumTotalDebitAmount);
        sumRow.put("nonDueAmount", sumNonDueAmount);
        sumRow.put("overDue1To30Amount", sumOverDue1To30Amount);
        sumRow.put("overDue31To60Amount", sumOverDue31To60Amount);
        sumRow.put("overDueOver60Amount", sumOverDueOver60Amount);
        sumRow.put("totalDebitDueAmount", sumTotalDebitDueAmount);
        listResult.add(sumRow);

        List<Object[]> resultList = apTransHeaderRepo.getCompanyInfo(cid);
        String companyName = "";
        String address = "";

        if (resultList != null && !resultList.isEmpty()) {
            Object[] row = resultList.get(0);
            if (row.length >= 2) {
                companyName = (String) row[0];
                address = (String) row[1];
            } else if (row.length == 1) {
                companyName = (String) row[0];
            }
        }
        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Sổ chi tiết công nợ theo tuổi nợ").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address", address);

        return processExportDataV2(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_4_DETAIL);
    }

    /**
     * TYPE_REPORT_5
     * Danh sách khách hàng
     */
    public ResponseEntity<?> exportDataCustomers(Long cid, String uid, MultipartFile file, String jsonData,
                                                 String search, Pageable pageable) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        ARReportRequest reportRequest = convertJsonToRequest(jsonData);

        String customerIds = CommonUtils.arrayToString(reportRequest.getCustomerIds().toArray(), ",");

        Page<ArCustomerDTO> customerDTOPage = arTransHeaderService.searchArCustomer(
                cid, uid,
                customerIds,
                search, pageable
        );

        List<ArCustomerDTO> reportDTOs = customerDTOPage.getContent();

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        // Lay du lieu Khach hang Map theo ID
        Map<Long, CustomerDTO> customerDTOByMap = CommonDataUtils.getCustomerDTOByMap(cid, uid);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<Map<String, Object>> listResult = reportDTOs
                .stream()
                .map(item -> {
                    CustomerDTO customerDTO = customerDTOByMap.getOrDefault(item.getCustomerId(), new CustomerDTO());

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("taxCode", item.getTaxCode());
                    rowData.put("customerCode", ObjectUtils.isNotEmpty(customerDTO)
                            ? customerDTO.getAccountCode()
                            : StringUtils.EMPTY);
                    rowData.put("customerName", ObjectUtils.isNotEmpty(customerDTO)
                            ? customerDTO.getAccountName()
                            : StringUtils.EMPTY);
                    rowData.put("address1", item.getAddress1());
                    rowData.put("contactName", item.getContactName());
                    rowData.put("contactPhone", item.getContactPhone());
                    rowData.put("contactEmail", item.getContactEmail());

                    ExcelUtils.putAmountToRowData(rowData, "downPayment", item.getDownPayment());
                    ExcelUtils.putAmountToRowData(rowData, "dept", item.getDept());
                    ExcelUtils.putAmountToRowData(rowData, "deptRemain", item.getDeptRemain());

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
    public ResponseEntity<?> exportDataCustomerDetail(Long cid, String uid, MultipartFile file, String jsonData,
                                                      String search, Pageable pageable) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        ARReportRequest reportRequest = convertJsonToRequest(jsonData);

        reportRequest.setCustomerId(Optional.ofNullable(reportRequest.getCustomerId()).orElse(-1L));

        if (ObjectUtils.isEmpty(reportRequest.getTransStageIds())) {
            reportRequest.setTransStageIds(Set.of(0));
        }
        String transStageIds = CommonUtils.arrayToString(reportRequest.getTransStageIds().toArray(), ",");

        if (ObjectUtils.isEmpty(reportRequest.getArTranHeaderIds())) {
            reportRequest.setArTranHeaderIds(new HashSet<>());
        }

        Page<ArDocumentDTO> documentDTOPage = arTransHeaderService.searchAllDocument(
                cid, uid,
                reportRequest.getCustomerId(),
                reportRequest.getFromDate(),
                reportRequest.getToDate(),
                search, transStageIds,
                pageable
        );

        List<ArDocumentDTO> reportDTOs = documentDTOPage.getContent();

        if (ObjectUtils.isNotEmpty(reportDTOs) && ObjectUtils.isNotEmpty(reportRequest.getArTranHeaderIds())) {
            reportDTOs = CommonUtils.filterBy(reportDTOs, item -> reportRequest.getArTranHeaderIds().contains(item.getId()));
        }

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        // Lay du lieu Khach hang Map theo ID
        Map<Long, CustomerDTO> customerDTOMap = CommonDataUtils.getCustomerDTOByMap(cid, uid);

        // Lay du lieu Loai giao dich Map theo ID
        Map<Long, TransactionTypeDTO> transactionTypeDTOByMap = CommonDataUtils.getTransactionTypeDTOByMap(cid, uid);

        // Lay du lieu Dieu khoan thanh toan Map theo ID
        Map<Long, TermDTO> termDTOByMap = CommonDataUtils.getTermDTOByMap(cid, uid, StringUtils.EMPTY);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<Map<String, Object>> listResult = reportDTOs
                .stream()
                .map(item -> {
                    CustomerDTO customerDTO = customerDTOMap.getOrDefault(item.getCustomerId(), new CustomerDTO());
                    TransactionTypeDTO transactionTypeDTO = transactionTypeDTOByMap.getOrDefault(item.getTransactionTypeId(), new TransactionTypeDTO());
                    TermDTO termDTO = termDTOByMap.getOrDefault(item.getTermId(), new TermDTO());

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("customerId", item.getCustomerId());
                    rowData.put("customerCode", ObjectUtils.isNotEmpty(customerDTO)
                            ? customerDTO.getAccountCode()
                            : StringUtils.EMPTY);
                    rowData.put("customerName", ObjectUtils.isNotEmpty(customerDTO)
                            ? customerDTO.getAccountName()
                            : StringUtils.EMPTY);
                    rowData.put("transStageName", ExcelUtils.getStateName(item.getTransStage()));
                    rowData.put("transactionType",
                            transactionTypeDTO.getTransactionTypeCode() + " - " + transactionTypeDTO.getTransactionTypeName()
                    );
                    rowData.put("documentNumber", item.getDocumentNumber());
                    rowData.put("printFormatNumber", item.getPrintFormatNumber());
                    rowData.put("cancelStatus", ExcelUtils.getStatusCancel(item.getCancelStatus()));
                    rowData.put("rootDocumentNumber", item.getRootDocumentNumber());
                    rowData.put("docDate", ExcelUtils.getDateString(item.getDocDate()));
                    rowData.put("postingDate", ExcelUtils.getDateString(item.getPostingDate()));
                    rowData.put("invoiceNumber", item.getInvoiceNumber());
                    rowData.put("description", item.getDescription());
                    rowData.put("termName", termDTO.getTermName());

                    ExcelUtils.putAmountToRowData(rowData, "totalPaymentAmount", item.getTotalPaymentAmount());
                    ExcelUtils.putAmountToRowData(rowData, "prepaidAmount", item.getPrepaidAmount());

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
    public ResponseEntity<?> exportDataDocument(Long cid, String uid, MultipartFile file, String jsonData, Pageable pageable)
            throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        ArTransHeaderFilterReq request = convertJsonToRequest2(jsonData);

        Page<ArDocumentDTO> documentDTOPage = arTransHeaderService.filterDocument(cid, uid, request, -1, pageable);

        List<ArDocumentDTO> reportDTOs = documentDTOPage.getContent();

        if (ObjectUtils.isNotEmpty(reportDTOs) && ObjectUtils.isNotEmpty(request.getArTranHeaderIds())) {
            reportDTOs = CommonUtils.filterBy(reportDTOs, item -> request.getArTranHeaderIds().contains(item.getId()));
        }

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        // Lay du lieu Khach hang Map theo ID
        Map<Long, CustomerDTO> customerDTOByMap = CommonDataUtils.getCustomerDTOByMap(cid, uid);

        // Lay du lieu Loai giao dich Map theo ID
        Map<Long, TransactionTypeDTO> transactionTypeDTOByMap = CommonDataUtils.getTransactionTypeDTOByMap(cid, uid);

        // Lay du lieu Dieu khoan thanh toan Map theo ID
        Map<Long, TermDTO> termDTOByMap = CommonDataUtils.getTermDTOByMap(cid, uid, StringUtils.EMPTY);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<Map<String, Object>> listResult = reportDTOs
                .stream()
                .map(item -> {
                    CustomerDTO customerDTO = customerDTOByMap.getOrDefault(item.getCustomerId(), new CustomerDTO());
                    TransactionTypeDTO transactionTypeDTO = transactionTypeDTOByMap.getOrDefault(item.getTransactionTypeId(), new TransactionTypeDTO());
                    TermDTO termDTO = termDTOByMap.getOrDefault(item.getTermId(), new TermDTO());

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("customerId", item.getCustomerId());
                    rowData.put("customerCode", ObjectUtils.isNotEmpty(customerDTO)
                            ? customerDTO.getAccountCode()
                            : StringUtils.EMPTY);
                    rowData.put("customerName", ObjectUtils.isNotEmpty(customerDTO)
                            ? customerDTO.getAccountName()
                            : StringUtils.EMPTY);
                    rowData.put("transStageName", ExcelUtils.getStateName(item.getTransStage()));
                    rowData.put("transactionType", ObjectUtils.isNotEmpty(transactionTypeDTO)
                            ? (transactionTypeDTO.getTransactionTypeCode() + " - " + transactionTypeDTO.getTransactionTypeName())
                            : StringUtils.EMPTY
                    );
                    rowData.put("documentNumber", item.getDocumentNumber());
                    rowData.put("printFormatNumber", item.getPrintFormatNumber());
                    rowData.put("cancelStatus", ExcelUtils.getStatusCancel(item.getCancelStatus()));
                    rowData.put("rootDocumentNumber", item.getRootDocumentNumber());
                    rowData.put("docDate", ExcelUtils.getDateString(item.getDocDate()));
                    rowData.put("postingDate", ExcelUtils.getDateString(item.getPostingDate()));
                    rowData.put("invoiceNumber", item.getInvoiceNumber());
                    rowData.put("description", item.getDescription());
                    rowData.put("termName", termDTO.getTermName());

                    ExcelUtils.putAmountToRowData(rowData, "totalPaymentAmount", item.getTotalPaymentAmount());
                    ExcelUtils.putAmountToRowData(rowData, "prepaidAmount", item.getPrepaidAmount());

                    return rowData;
                })
                .collect(Collectors.toList());

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return processExportData(file, listDataFieldsTemplate, listResult, request.getExportType(), TYPE_REPORT_7);
    }

    
    /**
     * Sổ chi tiết công nợ phải thu theo mặt hàng
     */
    public ResponseEntity<?> exportDataSalesReceivableItemDetail(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }
        ARReportRequest reportRequest = convertJsonToRequest(jsonData);
        reportRequest.setCustomerId(Optional.ofNullable(reportRequest.getCustomerId()).orElse(0L));
        String customerIds = reportRequest.getCustomerIds() != null
                ? CommonUtils.arrayToString(reportRequest.getCustomerIds().toArray(), ",")
                : "";
        String accountIds = reportRequest.getAccountIds() != null
                ? CommonUtils.arrayToString(reportRequest.getAccountIds().toArray(), ",")
                : "";
        String offsetAccountIds = ObjectUtils.isEmpty(reportRequest.getOffsetAccountIds())
                ? "" : CommonUtils.arrayToString(reportRequest.getOffsetAccountIds().toArray(), ",");

        List<ArSalesReceivableItemDetailReportDTO> reportDTOs = arTransHeaderService.salesReceivableItemDetailReport(
                cid, uid,
                customerIds,
                reportRequest.getCustomerId(),
                accountIds,
                offsetAccountIds,
                ObjectUtils.isEmpty(reportRequest.getSearch()) ? "" : reportRequest.getSearch(),
                reportRequest.getFromDate(),
                reportRequest.getToDate()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        Map<Long, com.xdp.erp.accounting.dto.CustomerDTO> customerDTOMap = erpMdModuleService.getAllCustomerByCid(cid, uid)
                .stream()
                .collect(Collectors.toMap(com.xdp.erp.accounting.dto.CustomerDTO::getId, Function.identity(), (c1, c2) -> c1));

        Map<Long, List<ArSalesReceivableItemDetailReportDTO>> groupedByCustomer =
                reportDTOs.stream()
                        .collect(Collectors.groupingBy(
                                dto -> dto.getCustomerId() != null ? dto.getCustomerId() : 0L,
                                LinkedHashMap::new,
                                Collectors.toList()
                        ));

        List<Map<String, Object>> listResult = new ArrayList<>();

        Double totalGrandQuantity = 0.0;
        BigDecimal totalGrandReceivable = BigDecimal.ZERO;
        BigDecimal totalGrandCollected = BigDecimal.ZERO;
        BigDecimal finalGrandBalance = BigDecimal.ZERO;

        for (Map.Entry<Long, List<ArSalesReceivableItemDetailReportDTO>> entry : groupedByCustomer.entrySet()) {
            Long customerId = entry.getKey();
            List<ArSalesReceivableItemDetailReportDTO> customerRows = entry.getValue();
            com.xdp.erp.accounting.dto.CustomerDTO customer = customerDTOMap.get(customerId);

            String customerCode = customer != null ? customer.getAccountCode() : "";
            String customerName = customer != null ? customer.getAccountName() : "";
            if (StringUtils.isEmpty(customerCode)) {
                for (ArSalesReceivableItemDetailReportDTO r : customerRows) {
                    if (StringUtils.isNotEmpty(r.getCustomerCode())) {
                        customerCode = r.getCustomerCode();
                        customerName = r.getCustomerName();
                        break;
                    }
                }
            }

            // 1. Số dư đầu kỳ (TK 131: Dư Nợ đầu kỳ = Nợ đầu kỳ - Có đầu kỳ)
            ArSalesReceivableItemDetailReportDTO openLine = customerRows.stream()
                    .filter(x -> ConstantsAccounting.TRANSACTION_PERIOD.OPEN_BALANCE.v().equals(x.getDescription()))
                    .findFirst()
                    .orElse(null);

            BigDecimal openDebit = openLine != null && openLine.getDebitAmount() != null ? openLine.getDebitAmount() : BigDecimal.ZERO;
            BigDecimal openCredit = openLine != null && openLine.getCreditAmount() != null ? openLine.getCreditAmount() : BigDecimal.ZERO;
            BigDecimal runningBalance = openDebit.subtract(openCredit);

            Map<String, Object> openRow = new LinkedHashMap<>();
            openRow.put("customerCode", customerCode);
            openRow.put("customerName", customerName);
            openRow.put("description", "Số dư đầu kỳ");
            openRow.put("balance", runningBalance);
            openRow.put("fontStyle", "B");
            listResult.add(openRow);

            // 2. Chứng từ phát sinh
            Map<String, List<ArSalesReceivableItemDetailReportDTO>> docMap = new LinkedHashMap<>();
            for (ArSalesReceivableItemDetailReportDTO line : customerRows) {
                if (StringUtils.isNotEmpty(line.getDocumentNumber())) {
                    docMap.computeIfAbsent(line.getDocumentNumber(), k -> new ArrayList<>()).add(line);
                }
            }

            Double customerTotalQuantity = 0.0;
            BigDecimal customerTotalReceivable = BigDecimal.ZERO;
            BigDecimal customerTotalCollected = BigDecimal.ZERO;

            for (Map.Entry<String, List<ArSalesReceivableItemDetailReportDTO>> docEntry : docMap.entrySet()) {
                String docNo = docEntry.getKey();
                List<ArSalesReceivableItemDetailReportDTO> docGroup = docEntry.getValue();
                ArSalesReceivableItemDetailReportDTO firstLine = docGroup.get(0);

                String postingDateStr = ExcelUtils.getDateString(firstLine.getPostingDate());
                String docDateStr = ExcelUtils.getDateString(firstLine.getDocDate() != null ? firstLine.getDocDate() : firstLine.getPostingDate());
                String invoiceNo = firstLine.getInvoiceNumber() != null ? firstLine.getInvoiceNumber() : "";
                String docDesc = StringUtils.isNotEmpty(firstLine.getDescription()) ? firstLine.getDescription() : "";
                String lineCustomerCode = StringUtils.isNotEmpty(firstLine.getCustomerCode()) ? firstLine.getCustomerCode() : customerCode;
                String lineCustomerName = StringUtils.isNotEmpty(firstLine.getCustomerName()) ? firstLine.getCustomerName() : customerName;

                BigDecimal docReceivable = BigDecimal.ZERO;
                BigDecimal docCollected = BigDecimal.ZERO;
                for (ArSalesReceivableItemDetailReportDTO l : docGroup) {
                    if (l.getDebitAmount() != null) docReceivable = docReceivable.add(l.getDebitAmount());
                    if (l.getCreditAmount() != null) docCollected = docCollected.add(l.getCreditAmount());
                }

                List<ArTrialBalanceItemDTO> itemsWithDetails = null;
                for (ArSalesReceivableItemDetailReportDTO l : docGroup) {
                    if (ObjectUtils.isNotEmpty(l.getItems())) {
                        itemsWithDetails = l.getItems();
                        break;
                    }
                }

                if (docReceivable.compareTo(BigDecimal.ZERO) > 0) {
                    // --- CHỨNG TỪ BÁN HÀNG ---
                    Map<String, Object> headerRow = new LinkedHashMap<>();
                    headerRow.put("customerCode", lineCustomerCode);
                    headerRow.put("customerName", lineCustomerName);
                    headerRow.put("postingDate", postingDateStr);
                    headerRow.put("docDate", docDateStr);
                    headerRow.put("documentNumber", docNo);
                    headerRow.put("invoiceNumber", invoiceNo);
                    headerRow.put("description", StringUtils.isNotEmpty(docDesc) ? docDesc : ("Bán hàng theo hóa đơn số " + (StringUtils.isNotEmpty(invoiceNo) ? invoiceNo : docNo)));
                    headerRow.put("fontStyle", "B");
                    listResult.add(headerRow);

                    Double docQuantity = 0.0;
                    if (ObjectUtils.isNotEmpty(itemsWithDetails)) {
                        for (ArTrialBalanceItemDTO it : itemsWithDetails) {
                            Double itQty = it.getQuantity() != null ? it.getQuantity() : 0.0;
                            docQuantity += itQty;

                            Map<String, Object> itemRow = new LinkedHashMap<>();
                            String itemDesc = (StringUtils.isNotEmpty(it.getItemCode()) ? it.getItemCode() + " - " : "") + (it.getItemName() != null ? it.getItemName() : "");
                            itemRow.put("description", "    " + itemDesc);
                            itemRow.put("accountCode", firstLine.getAccountCode());
                            itemRow.put("offsetAccountCode", firstLine.getOffsetAccountCode());
                            itemRow.put("unit", it.getUnit());
                            itemRow.put("quantity", it.getQuantity());
                            itemRow.put("unitPrice", it.getUnitPrice());
                            itemRow.put("receivableAmount", it.getAmountBeforeTax());
                            itemRow.put("discountAmount", it.getDiscountAmount());
                            listResult.add(itemRow);
                        }

                        // Dòng thuế GTGT bán ra (TK 33311)
                        BigDecimal itemsBeforeTaxSum = BigDecimal.ZERO;
                        for (ArTrialBalanceItemDTO it : itemsWithDetails) {
                            if (it.getAmountBeforeTax() != null) itemsBeforeTaxSum = itemsBeforeTaxSum.add(it.getAmountBeforeTax());
                        }

                        ArSalesReceivableItemDetailReportDTO taxLine = null;
                        for (ArSalesReceivableItemDetailReportDTO l : docGroup) {
                            if ((l.getOffsetAccountCode() != null && l.getOffsetAccountCode().startsWith("333")) ||
                                (l.getDescription() != null && l.getDescription().toLowerCase().contains("thuế"))) {
                                taxLine = l;
                                break;
                            }
                        }

                        BigDecimal taxAmount = taxLine != null && taxLine.getDebitAmount() != null ? taxLine.getDebitAmount() : (docReceivable.compareTo(itemsBeforeTaxSum) > 0 ? docReceivable.subtract(itemsBeforeTaxSum) : BigDecimal.ZERO);
                        String taxOffset = taxLine != null ? taxLine.getOffsetAccountCode() : (docGroup.size() > 1 ? docGroup.get(1).getOffsetAccountCode() : "33311");

                        if (taxAmount.compareTo(BigDecimal.ZERO) > 0) {
                            Map<String, Object> taxRow = new LinkedHashMap<>();
                            taxRow.put("description", "    Thuế GTGT");
                            taxRow.put("accountCode", firstLine.getAccountCode());
                            taxRow.put("offsetAccountCode", taxOffset);
                            taxRow.put("receivableAmount", taxAmount);
                            listResult.add(taxRow);
                        }
                    } else {
                        for (ArSalesReceivableItemDetailReportDTO line : docGroup) {
                            Map<String, Object> lineRow = new LinkedHashMap<>();
                            lineRow.put("description", "    " + (StringUtils.isNotEmpty(line.getDescription()) ? line.getDescription() : docDesc));
                            lineRow.put("accountCode", line.getAccountCode());
                            lineRow.put("offsetAccountCode", line.getOffsetAccountCode());
                            lineRow.put("receivableAmount", line.getDebitAmount());
                            listResult.add(lineRow);
                        }
                    }

                    runningBalance = runningBalance.add(docReceivable).subtract(docCollected);
                    customerTotalQuantity += docQuantity;
                    customerTotalReceivable = customerTotalReceivable.add(docReceivable);
                    customerTotalCollected = customerTotalCollected.add(docCollected);

                    Map<String, Object> subtotalRow = new LinkedHashMap<>();
                    subtotalRow.put("description", "Cộng theo chứng từ");
                    if (docQuantity > 0) subtotalRow.put("quantity", docQuantity);
                    subtotalRow.put("receivableAmount", docReceivable);
                    if (docCollected.compareTo(BigDecimal.ZERO) > 0) subtotalRow.put("collectedAmount", docCollected);
                    subtotalRow.put("balance", runningBalance);
                    subtotalRow.put("fontStyle", "B");
                    listResult.add(subtotalRow);
                } else if (docCollected.compareTo(BigDecimal.ZERO) > 0) {
                    // --- CHỨNG TỪ THU TIỀN ---
                    Map<String, Object> payRow = new LinkedHashMap<>();
                    payRow.put("customerCode", lineCustomerCode);
                    payRow.put("customerName", lineCustomerName);
                    payRow.put("postingDate", postingDateStr);
                    payRow.put("docDate", docDateStr);
                    payRow.put("documentNumber", docNo);
                    payRow.put("invoiceNumber", invoiceNo);
                    payRow.put("description", StringUtils.isNotEmpty(docDesc) ? docDesc : "Thu tiền khách hàng");
                    payRow.put("accountCode", firstLine.getAccountCode());
                    payRow.put("offsetAccountCode", firstLine.getOffsetAccountCode());
                    payRow.put("collectedAmount", docCollected);
                    payRow.put("fontStyle", "B");
                    listResult.add(payRow);

                    runningBalance = runningBalance.subtract(docCollected);
                    customerTotalCollected = customerTotalCollected.add(docCollected);

                    Map<String, Object> subtotalRow = new LinkedHashMap<>();
                    subtotalRow.put("description", "Cộng theo chứng từ");
                    subtotalRow.put("collectedAmount", docCollected);
                    subtotalRow.put("balance", runningBalance);
                    subtotalRow.put("fontStyle", "B");
                    listResult.add(subtotalRow);
                }
            }

            totalGrandQuantity += customerTotalQuantity;
            totalGrandReceivable = totalGrandReceivable.add(customerTotalReceivable);
            totalGrandCollected = totalGrandCollected.add(customerTotalCollected);
            finalGrandBalance = runningBalance;
        }

        // Dòng Tổng cộng
        if (!listResult.isEmpty()) {
            Map<String, Object> grandTotalRow = new LinkedHashMap<>();
            grandTotalRow.put("description", "Tổng cộng");
            if (totalGrandQuantity > 0) grandTotalRow.put("quantity", totalGrandQuantity);
            grandTotalRow.put("receivableAmount", totalGrandReceivable);
            grandTotalRow.put("collectedAmount", totalGrandCollected);
            grandTotalRow.put("balance", finalGrandBalance);
            grandTotalRow.put("fontStyle", "B");
            listResult.add(grandTotalRow);
        }

        List<Object[]> resultList = apTransHeaderRepo.getCompanyInfo(cid);
        String companyName = "";
        String address = "";

        if (resultList != null && !resultList.isEmpty()) {
            Object[] row = resultList.get(0);
            if (row.length >= 2) {
                companyName = (String) row[0];
                address = (String) row[1];
            } else if (row.length == 1) {
                companyName = (String) row[0];
            }
        }

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
        listDataFieldsTemplate.put("reportTitle", "SỔ CHI TIẾT CÔNG NỢ PHẢI THU THEO MẶT HÀNG");
        listDataFieldsTemplate.put("companyName", companyName != null ? companyName.toUpperCase() : "");
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address", address != null ? address : "");

        return processExportDataV2(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_SALES_RECEIVABLE_ITEM_DETAIL);
    }

    private ResponseEntity<?> processExportDataV2(MultipartFile file,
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

        // NẾU KHÔNG CÓ FILE TEMPLATE -> TẠO MỚI BẰNG ASPOSE
        if (inputStream == null) {
            com.aspose.cells.Workbook asposeWorkbook = new com.aspose.cells.Workbook();

            // TẠO HEADER REPORT bằng Aspose
            createReportHeaderAspose(asposeWorkbook, listDataFieldsTemplate);

            // Ghi ra ByteArrayOutputStream
            ByteArrayOutputStream tempOutputStream = new ByteArrayOutputStream();
            asposeWorkbook.save(tempOutputStream, com.aspose.cells.SaveFormat.XLSX);
            asposeWorkbook.dispose();

            // Chuyển thành InputStream
            inputStream = new ByteArrayInputStream(tempOutputStream.toByteArray());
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
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);
        // Tao cac cot
        // Cai nay tu tao kieu gi ra List<ExcelColumn> tuong ung voi cac cot trong file excel
        List<ExcelHeader> listHeader;
        switch (typeReport) {
            case TYPE_REPORT_SALES_RECEIVABLE_ITEM_DETAIL:
                listHeader = renderExcelHeaderSalesReceivableItemDetail();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "documentNumber"
                );
                break;
            case TYPE_REPORT_1:
                listHeader = renderExcelHeaderTrialBalance();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "documentNumber"
                );
                break;
            case TYPE_REPORT_1_CURRENCY:
                listHeader = renderExcelHeaderTrialBalanceCurrency();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "documentNumber"
                );
                break;
            case TYPE_REPORT_2:
                listHeader = renderExcelHeaderAccountPayablePayments();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "postingDate"
                );
                break;
            case TYPE_REPORT_3:
                listHeader = renderExcelHeaderInvoiceSales();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_4:
                listHeader = renderExcelHeaderAgedTrialBalance();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "documentNumber"
                );
                break;
            case TYPE_REPORT_2_DETAIL:
                listHeader = renderExcelHeaderAccountPayablePaymentsDetail();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "postingDate"
                );
                break;
            case TYPE_REPORT_3_DETAIL:
                listHeader = renderExcelHeaderInvoiceSalesDetail();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_4_DETAIL:
                listHeader = renderExcelHeaderAgedTrialBalanceDetail();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_5:
                listHeader = renderExcelHeaderCustomers();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_6:
                listHeader = renderExcelHeaderCustomerDetail();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_7:
                listHeader = renderExcelHeaderDocument();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            default:
                throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.report_not_found);
        }
        List<ExcelSheet> excelSheets = List.of(excelSheet);
        // Goi ham xu ly export
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream tempDataOutputStream = new ByteArrayOutputStream();
        // Export data vào Excel trước (luôn là XLSX)
        processor.createTemplate(inputStream, excelSheets, tempDataOutputStream, SaveFormat.XLSX);
        // ===== THÊM FOOTER VÀO WORKBOOK =====
        com.aspose.cells.Workbook finalWorkbook = null;
        try {
            // Load workbook đã có data
            finalWorkbook = new com.aspose.cells.Workbook(
                    new ByteArrayInputStream(tempDataOutputStream.toByteArray())
            );
            if(typeReport.equals(TYPE_REPORT_1)){
                int dataStartRow = 9;
                forceLeftAlignGroupRowsByText(finalWorkbook, "(", 7, dataStartRow);
            }
            if(typeReport.equals(TYPE_REPORT_1_CURRENCY)){
                int dataStartRow = 9;
                forceLeftAlignGroupRowsByText(finalWorkbook, "Tổng cộng", 9, dataStartRow);
            }
            if(typeReport.equals(TYPE_REPORT_3)){
                int dataStartRow = 9;
                // 1️⃣ STT → CENTER
                forceCenterAlignIndexColumn(
                        finalWorkbook,
                        dataStartRow,
                        0   // STT thường là cột A = 0
                );
                forceLeftAlignGroupRowsByText(finalWorkbook, "Thuế suất đầu ra", 6, dataStartRow);
                forceLeftAlignGroupRowsByText(finalWorkbook, "Tổng cộng", 5, dataStartRow);
                forceLeftAlignGroupRowsByText(finalWorkbook, "Tổng số tiền của các loại GTGT", 5, dataStartRow);
            }
            if(typeReport.equals(TYPE_REPORT_4)){
                int dataStartRow = 9;
                forceLeftAlignGroupRowsByText(finalWorkbook, "Mã Khách Hàng:", 8, dataStartRow);
                forceLeftAlignGroupRowsByText(finalWorkbook, "Tổng Cộng theo đối tượng", 4, dataStartRow);
                forceLeftAlignGroupRowsByText(finalWorkbook, "Tổng cộng", 4, dataStartRow);
                // 2️⃣ Căn phải các cột tiền / số
                forceRightAlignByColumns(
                        finalWorkbook,
                        dataStartRow,  4, 5, 7, 8, 9, 11
                );
            }
            // Tính startRow cho footer
            com.aspose.cells.Worksheet sheet = finalWorkbook.getWorksheets().get(0);
            int lastDataRow = sheet.getCells().getMaxDataRow();

            // Thêm footer
            createReportFooter(finalWorkbook, listDataFieldsTemplate, lastDataRow + 1);

        } catch (Exception e) {
            LOGGER.error("Error adding footer: " + e.getMessage());
            throw e;
        }

        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);

        switch (type) {
            case "pdf":
                PdfSaveOptions pdfOptions = new PdfSaveOptions();
                pdfOptions.setAllColumnsInOnePagePerSheet(true);
                for (int i = 0; i < finalWorkbook.getWorksheets().getCount(); i++) {
                    Worksheet ws = finalWorkbook.getWorksheets().get(i);
                    ws.autoFitRows(); // căn dòng theo text
                    ws.getPageSetup().setFitToPagesWide(1);
                    ws.getPageSetup().setFitToPagesTall(0);
                }
                finalWorkbook.save(byteArrayOutputStream, pdfOptions);
                headers.setContentDispositionFormData("attachment", "example.pdf");
                break;
            case "excel":
                finalWorkbook.save(byteArrayOutputStream, com.aspose.cells.SaveFormat.XLSX);
                headers.setContentDispositionFormData("attachment", "example.xlsx");
                break;
            default:
                throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.type_not_found);
        }
        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }

    private void forceLeftAlignGroupRowsByText(com.aspose.cells.Workbook wb,
                                               String groupPrefix,
                                               int mergeWidth,
                                               int dataStartRow) {

        com.aspose.cells.Worksheet ws = wb.getWorksheets().get(0);
        com.aspose.cells.Cells cells = ws.getCells();

        int maxRow = cells.getMaxDataRow();
        int maxCol = cells.getMaxDataColumn();

        for (int r = dataStartRow; r <= maxRow; r++) {

            int startCol = -1;

            // tìm cell chứa "Mã khách hàng:"
            for (int c = 0; c <= maxCol; c++) {
                com.aspose.cells.Cell cell = cells.get(r, c);
                String v = cell.getStringValue();
                if (v != null && v.startsWith(groupPrefix)) {
                    startCol = c;
                    break;
                }
            }
            if (startCol == -1) continue;

            // áp style cho vùng mergeWidth cột tính từ startCol
            int endCol = Math.min(maxCol, startCol + mergeWidth - 1);
            for (int c = startCol; c <= endCol; c++) {
                com.aspose.cells.Cell cc = cells.get(r, c);
                com.aspose.cells.Style s = cc.getStyle();

                // căn trái
                s.setHorizontalAlignment(com.aspose.cells.TextAlignmentType.LEFT);

                // bôi đậm (✅ sửa trực tiếp font)
                s.getFont().setBold(true);

                cc.setStyle(s);
            }
        }
    }

    private void forceRightAlignByColumns(com.aspose.cells.Workbook wb,
                                          int dataStartRow,
                                          int... amountCols) {

        com.aspose.cells.Worksheet ws = wb.getWorksheets().get(0);
        com.aspose.cells.Cells cells = ws.getCells();
        int maxRow = cells.getMaxDataRow();

        for (int col : amountCols) {
            for (int r = dataStartRow; r <= maxRow; r++) {   // ✅ bỏ header
                com.aspose.cells.Cell c = cells.get(r, col);
                com.aspose.cells.Style s = c.getStyle();
                s.setHorizontalAlignment(com.aspose.cells.TextAlignmentType.RIGHT);
                c.setStyle(s);
            }
        }
    }

    private void forceCenterAlignIndexColumn(com.aspose.cells.Workbook wb,
                                             int dataStartRow,
                                             int indexCol) {

        com.aspose.cells.Worksheet ws = wb.getWorksheets().get(0);
        com.aspose.cells.Cells cells = ws.getCells();
        int maxRow = cells.getMaxDataRow();

        for (int r = dataStartRow; r <= maxRow; r++) {
            com.aspose.cells.Cell c = cells.get(r, indexCol);
            if (c == null) continue;

            com.aspose.cells.Style s = c.getStyle();
            s.setHorizontalAlignment(com.aspose.cells.TextAlignmentType.CENTER);
            c.setStyle(s);
        }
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
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        // Tao cac cot
        // Cai nay tu tao kieu gi ra List<ExcelColumn> tuong ung voi cac cot trong file excel
        List<ExcelHeader> listHeader;
        switch (typeReport) {
            case TYPE_REPORT_1:
                listHeader = renderExcelHeaderTrialBalance();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "documentNumber"
                );
                break;
            case TYPE_REPORT_2:
                listHeader = renderExcelHeaderAccountPayablePayments();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "postingDate"
                );
                break;
            case TYPE_REPORT_3:
                listHeader = renderExcelHeaderInvoiceSales();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_4:
                listHeader = renderExcelHeaderAgedTrialBalance();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "documentNumber"
                );
                break;
            case TYPE_REPORT_2_DETAIL:
                listHeader = renderExcelHeaderAccountPayablePaymentsDetail();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "postingDate"
                );
                break;
            case TYPE_REPORT_3_DETAIL:
                listHeader = renderExcelHeaderInvoiceSalesDetail();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_4_DETAIL:
                listHeader = renderExcelHeaderAgedTrialBalanceDetail();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "documentNumber"
                );
                break;
            case TYPE_REPORT_5:
                listHeader = renderExcelHeaderCustomers();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_6:
                listHeader = renderExcelHeaderCustomerDetail();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_7:
                listHeader = renderExcelHeaderDocument();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            default:
                throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.report_not_found);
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
                throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.type_not_found);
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
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        Map<String, Object> styleAlignRightNumber = new HashMap<>();
        styleAlignRightNumber.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleAlignRightNumber.put("isWrapText", false);
        styleAlignRightNumber.put("format", "#,##0");
        styleAlignRightNumber.put("width", Double.valueOf(20));
        renderHeaderExcel.put("customerCode", new ExcelHeaderDTO("Mã khách hàng", styleAlignLeft));
        renderHeaderExcel.put("customerName", new ExcelHeaderDTO("Tên khách hàng", styleAlignLeft));
        renderHeaderExcel.put("document",
                new ExcelHeaderDTO(
                        "Chứng từ",
                        List.of(
                                new ExcelHeaderChildDTO("documentNumber", "Số chứng từ", styleAlignLeft),
                                new ExcelHeaderChildDTO("postingDate", "Ngày tháng", styleAlignLeft)
                        ),
                        styleAlignLeft
                )
        );
        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("explain", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("accountCode", new ExcelHeaderDTO("Tài khoản", styleAlignLeft));
        renderHeaderExcel.put("offsetAccountCode", new ExcelHeaderDTO("Tài khoản đối ứng", styleAlignLeft));
        renderHeaderExcel.put("amount",
                new ExcelHeaderDTO(
                        "Số tiền",
                        List.of(
                                new ExcelHeaderChildDTO("debitAmount", "Nợ", styleAlignRightNumber),
                                new ExcelHeaderChildDTO("creditAmount", "Có", styleAlignRightNumber)
                        ),
                        styleAlignRightNumber
                )
        );
        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_1_CURRENCY
     * Sổ chi tiết công nợ phải thu theo ngoại tệ
     */
    private List<ExcelHeader> renderExcelHeaderTrialBalanceCurrency() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put(Constants.ALIGN_KEY, Constants.ALIGN_CENTER_KEY);

        // Nguyên tệ có thể có phần thập phân (USD, EUR...)
        Map<String, Object> styleTransactionNumber = new HashMap<>();
        styleTransactionNumber.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleTransactionNumber.put("isWrapText", false);
        styleTransactionNumber.put("format", "#,##0.00");
        styleTransactionNumber.put("width", Double.valueOf(20));

        Map<String, Object> styleAlignRightNumber = new HashMap<>();
        styleAlignRightNumber.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleAlignRightNumber.put("isWrapText", false);
        styleAlignRightNumber.put("format", "#,##0");
        styleAlignRightNumber.put("width", Double.valueOf(20));

        renderHeaderExcel.put("customerCode", new ExcelHeaderDTO("Mã khách hàng", styleAlignLeft));
        renderHeaderExcel.put("customerName", new ExcelHeaderDTO("Tên khách hàng", styleAlignLeft));
        renderHeaderExcel.put("document",
                new ExcelHeaderDTO(
                        "Chứng từ",
                        List.of(
                                new ExcelHeaderChildDTO("documentNumber", "Số chứng từ", styleAlignLeft),
                                new ExcelHeaderChildDTO("postingDate", "Ngày tháng", styleAlignLeft)
                        ),
                        styleAlignLeft
                )
        );
        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("explain", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("accountCode", new ExcelHeaderDTO("Tài khoản", styleAlignLeft));
        renderHeaderExcel.put("offsetAccountCode", new ExcelHeaderDTO("Tài khoản đối ứng", styleAlignLeft));
        renderHeaderExcel.put("currencyCode", new ExcelHeaderDTO("Loại tiền", styleAlignCenter));
        renderHeaderExcel.put("transactionAmount",
                new ExcelHeaderDTO(
                        "Số tiền nguyên tệ",
                        List.of(
                                new ExcelHeaderChildDTO("transactionDebitAmount", "Nợ", styleTransactionNumber),
                                new ExcelHeaderChildDTO("transactionCreditAmount", "Có", styleTransactionNumber)
                        ),
                        styleTransactionNumber
                )
        );
        renderHeaderExcel.put("amount",
                new ExcelHeaderDTO(
                        "Số tiền quy đổi",
                        List.of(
                                new ExcelHeaderChildDTO("debitAmount", "Nợ", styleAlignRightNumber),
                                new ExcelHeaderChildDTO("creditAmount", "Có", styleAlignRightNumber)
                        ),
                        styleAlignRightNumber
                )
        );
        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_2
     * Sổ chi tiết thanh toán với người bán
     */
    private List<ExcelHeader> renderExcelHeaderAccountPayablePayments() {

        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        Map<String, Object> styleAlignRightNumber = new HashMap<>();
        styleAlignRightNumber.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleAlignRightNumber.put("isWrapText", false);
        styleAlignRightNumber.put("format", "#,##0");
        styleAlignRightNumber.put("width", Double.valueOf(20));

        renderHeaderExcel.put("postingDate",
                new ExcelHeaderDTO("Ngày, tháng ghi sổ", styleAlignLeft)
        );

        renderHeaderExcel.put("document",
                new ExcelHeaderDTO(
                        "Chứng từ",
                        List.of(
                                new ExcelHeaderChildDTO("documentNumber", "Số Hiệu", styleAlignLeft),
                                new ExcelHeaderChildDTO("documentDate", "Ngày tháng", styleAlignLeft)
                        ),
                        styleAlignLeft
                )
        );

        renderHeaderExcel.put("explain", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("offsetAccountCode", new ExcelHeaderDTO("Tài khoản đối ứng", styleAlignLeft));
        renderHeaderExcel.put("discountDueDate", new ExcelHeaderDTO("Thời hạn được chiết khấu", styleAlignLeft));

        renderHeaderExcel.put("arise",
                new ExcelHeaderDTO(
                        "Số phát sinh",
                        List.of(
                                new ExcelHeaderChildDTO("localDebitAmount", "Nợ", styleAlignRightNumber),
                                new ExcelHeaderChildDTO("localCreditAmount", "Có", styleAlignRightNumber)
                        ),
                        styleAlignRightNumber
                )
        );

        renderHeaderExcel.put("surplus",
                new ExcelHeaderDTO(
                        "Số dư",
                        List.of(
                                new ExcelHeaderChildDTO("accountDebitBalance", "Nợ", styleAlignRightNumber),
                                new ExcelHeaderChildDTO("accountCreditBalance", "Có", styleAlignRightNumber)
                        ),
                        styleAlignRightNumber
                )
        );

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_3
     * Bảng kê hóa đơn, chứng từ hàng hóa, dịch vụ mua vào
     */
    private List<ExcelHeader> renderExcelHeaderInvoiceSales() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();
        // Custom style align trai
        Map<String, Object> styleCenter = new HashMap<>();
        styleCenter.put(Constants.ALIGN_KEY, Constants.ALIGN_CENTER_KEY);
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);
        Map<String, Object> styleAlignLeftAndWidth = new HashMap<>();
        styleAlignLeftAndWidth.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);
        styleAlignLeftAndWidth.put("width", Double.valueOf(40));
        Map<String, Object> styleAlignRightNumber = new HashMap<>();
        styleAlignRightNumber.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleAlignRightNumber.put("isWrapText", false);
        styleAlignRightNumber.put("format", "#,##0");
        Map<String, Object> styleAlignRightNumberWidth = new HashMap<>();
        styleAlignRightNumberWidth.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleAlignRightNumberWidth.put("format", "#,##0");
        styleAlignRightNumberWidth.put("width", Double.valueOf(20));
        renderHeaderExcel.put("stt", new ExcelHeaderDTO("index", styleCenter));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
        renderHeaderExcel.put("invoiceFormat", new ExcelHeaderDTO("Mẫu số hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("invoiceSign", new ExcelHeaderDTO("Ký hiệu hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("invoiceSales", new ExcelHeaderDTO("Hoá đơn, chứng từ bán ra",
                List.of(
                        new ExcelHeaderChildDTO("invoiceNumber", "Số hóa đơn", styleAlignLeft),
                        new ExcelHeaderChildDTO("invoiceDate", "Ngày, tháng, năm phát hành", styleAlignLeft)
                ),
                styleAlignLeft
        ));
        renderHeaderExcel.put("salesPersonName", new ExcelHeaderDTO("Tên người mua", styleAlignLeft));
        renderHeaderExcel.put("address", new ExcelHeaderDTO("Địa chỉ người mua", styleAlignLeft));
        renderHeaderExcel.put("salesPersonTaxCode", new ExcelHeaderDTO("Mã số thuế người mua", styleAlignLeft));
        renderHeaderExcel.put("revenueNonTax", new ExcelHeaderDTO("Doanh số bán chưa có thuế GTGT", styleAlignRightNumberWidth));
        renderHeaderExcel.put("taxRate", new ExcelHeaderDTO("Thuế suất", styleAlignLeft));
        renderHeaderExcel.put("gtgtHaveDeducted", new ExcelHeaderDTO("Thuế GTGT", styleAlignRightNumberWidth));
        renderHeaderExcel.put("totalAmount", new ExcelHeaderDTO("Tổng cộng", styleAlignRightNumberWidth));
        renderHeaderExcel.put("noted", new ExcelHeaderDTO("Ghi chú", styleAlignLeftAndWidth));
        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_4
     * Sổ chi tiết công nợ theo tuổi nợ
     */
    private List<ExcelHeader> renderExcelHeaderAgedTrialBalance() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        Map<String, Object> styleAlignLeft = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY
        );

        Map<String, Object> styleAlignRightNumber = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY,
                "isWrapText", false,
                "format", "#,##0",
                "width", 20d
        );

        renderHeaderExcel.put("documentNumber",
                new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));

        renderHeaderExcel.put("postingDate",
                new ExcelHeaderDTO("Ngày hóa đơn", styleAlignLeft));

        renderHeaderExcel.put("invoiceNumber",
                new ExcelHeaderDTO("Số hóa đơn", styleAlignLeft));

        renderHeaderExcel.put("description",
                new ExcelHeaderDTO("Diễn giải", styleAlignLeft));

        renderHeaderExcel.put("totalDebitAmount",
                new ExcelHeaderDTO("Tổng nợ", styleAlignRightNumber));

        renderHeaderExcel.put("nonDueAmount",
                new ExcelHeaderDTO("Nợ trong hạn", styleAlignRightNumber));

        renderHeaderExcel.put("inDueDate",
                new ExcelHeaderDTO("Ngày đến hạn", styleAlignLeft));

        renderHeaderExcel.put("dueAmount",
                new ExcelHeaderDTO("Nợ đến hạn", styleAlignRightNumber));

        renderHeaderExcel.put("debitOverdue", new ExcelHeaderDTO("Nợ quá hạn",
                List.of(
                        new ExcelHeaderChildDTO("overDue1To30Amount", "1-30 ngày", styleAlignRightNumber),
                        new ExcelHeaderChildDTO("overDue31To60Amount", "31-60 ngày", styleAlignRightNumber),
                        new ExcelHeaderChildDTO("overDueOver60Amount", ">= 60 ngày", styleAlignRightNumber),
                        new ExcelHeaderChildDTO("dueDay", "Số ngày QH", styleAlignRightNumber),
                        new ExcelHeaderChildDTO("totalDebitDueAmount", "Tổng", styleAlignRightNumber)
                ),
                styleAlignLeft
        ));

        renderHeaderExcel.put("paymentStatus",
                new ExcelHeaderDTO("Trạng thái thanh toán", styleAlignLeft));

        renderHeaderExcel.put("paymentDate",
                new ExcelHeaderDTO("Ngày thanh toán", styleAlignLeft));

        renderHeaderExcel.put("paymentDocumentNumber",
                new ExcelHeaderDTO("Số CT thanh toán", styleAlignLeft));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_5
     * Danh sách khách hàng
     */
    private List<ExcelHeader> renderExcelHeaderCustomers() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        Map<String, Object> styleAlignLeft = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY
        );

        Map<String, Object> styleAlignRightNumber = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY,
                "isWrapText", false,
                "format", "#,##0",
                "width", 20d
        );

        renderHeaderExcel.put("stt",
                new ExcelHeaderDTO("index", styleAlignLeft));

        renderHeaderExcel.put("customerCode",
                new ExcelHeaderDTO("Mã khách hàng", styleAlignLeft));

        renderHeaderExcel.put("taxCode",
                new ExcelHeaderDTO("Mã số thuế", styleAlignLeft));

        renderHeaderExcel.put("customerName",
                new ExcelHeaderDTO("Tên khách hàng", styleAlignLeft));

        renderHeaderExcel.put("address1",
                new ExcelHeaderDTO("Địa chỉ", styleAlignLeft));

        renderHeaderExcel.put("contactName",
                new ExcelHeaderDTO("Người liên hệ", styleAlignLeft));

        renderHeaderExcel.put("contactPhone",
                new ExcelHeaderDTO("Điện thoại", styleAlignLeft));

        renderHeaderExcel.put("downPayment",
                new ExcelHeaderDTO("Khách hàng trả trước", styleAlignRightNumber));

        renderHeaderExcel.put("dept",
                new ExcelHeaderDTO("Công nợ phải thu", styleAlignRightNumber));

        renderHeaderExcel.put("deptRemain",
                new ExcelHeaderDTO("Công nợ còn lại", styleAlignRightNumber));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_6
     * Danh sách khách hàng chi tiết
     */
    private List<ExcelHeader> renderExcelHeaderCustomerDetail() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        Map<String, Object> styleAlignLeft = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY
        );

        Map<String, Object> styleAlignRightNumber = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY,
                "isWrapText", false,
                "format", "#,##0",
                "width", 20d
        );

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("index", styleAlignLeft));
        renderHeaderExcel.put("transStageName", new ExcelHeaderDTO("Trạng thái", styleAlignLeft));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
        renderHeaderExcel.put("transactionType", new ExcelHeaderDTO("Loại giao dịch", styleAlignLeft));
        renderHeaderExcel.put("printFormatNumber", new ExcelHeaderDTO("Số chứng từ in", styleAlignLeft));
        renderHeaderExcel.put("cancelStatus", new ExcelHeaderDTO("Trạng thái hủy", styleAlignLeft));
        renderHeaderExcel.put("rootDocumentNumber", new ExcelHeaderDTO("Chứng từ hủy", styleAlignLeft));
        renderHeaderExcel.put("docDate", new ExcelHeaderDTO("Ngày chứng từ", styleAlignLeft));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày hạch toán", styleAlignLeft));
        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Số hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));

        renderHeaderExcel.put("prepaidAmount",
                new ExcelHeaderDTO("Khách hàng trả trước", styleAlignRightNumber));

        renderHeaderExcel.put("totalPaymentAmount",
                new ExcelHeaderDTO("Công nợ phải thu", styleAlignRightNumber));

        renderHeaderExcel.put("termName", new ExcelHeaderDTO("Điều khoản thanh toán", styleAlignLeft));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_7
     * Quản lý giao dịch
     */
    private List<ExcelHeader> renderExcelHeaderDocument() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        Map<String, Object> styleAlignLeft = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY
        );

        Map<String, Object> styleAlignRightNumber = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY,
                "isWrapText", false,
                "format", "#,##0",
                "width", 20d
        );

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("index", styleAlignLeft));
        renderHeaderExcel.put("transStageName", new ExcelHeaderDTO("Trạng thái", styleAlignLeft));
        renderHeaderExcel.put("customerName", new ExcelHeaderDTO("Tên khách hàng", styleAlignLeft));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
        renderHeaderExcel.put("transactionType", new ExcelHeaderDTO("Loại giao dịch", styleAlignLeft));
        renderHeaderExcel.put("printFormatNumber", new ExcelHeaderDTO("Số chứng từ in", styleAlignLeft));
        renderHeaderExcel.put("cancelStatus", new ExcelHeaderDTO("Trạng thái hủy", styleAlignLeft));
        renderHeaderExcel.put("rootDocumentNumber", new ExcelHeaderDTO("Chứng từ hủy", styleAlignLeft));
        renderHeaderExcel.put("docDate", new ExcelHeaderDTO("Ngày chứng từ", styleAlignLeft));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày hạch toán", styleAlignLeft));
        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Số hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));

        renderHeaderExcel.put(
                "prepaidAmount",
                new ExcelHeaderDTO("Khách hàng trả trước", styleAlignRightNumber)
        );

        renderHeaderExcel.put(
                "totalPaymentAmount",
                new ExcelHeaderDTO("Công nợ phải thu", styleAlignRightNumber)
        );

        renderHeaderExcel.put("termName", new ExcelHeaderDTO("Điều khoản thanh toán", styleAlignLeft));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    private ARReportRequest convertJsonToRequest(String jsonData) {
        ARReportRequest reportRequest;
        try {
            ObjectMapper objectMapper = new ObjectMapper();
            jsonData = jsonData.replace("\n", StringUtils.EMPTY).replace(" ", StringUtils.EMPTY);
            reportRequest = objectMapper.readValue(jsonData, ARReportRequest.class);
        } catch (Exception e) {
            LOGGER.error(e.getMessage());
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.error_convert_json);
        }

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_file);
        }

        return reportRequest;
    }

    private ArTransHeaderFilterReq convertJsonToRequest2(String jsonData) {
        ArTransHeaderFilterReq request;
        try {
            ObjectMapper objectMapper = new ObjectMapper();
            jsonData = jsonData.replace("\n", StringUtils.EMPTY);
            // Normalize timezone offset from +HHMM to +HH:MM so Instant can be parsed
            jsonData = jsonData.replaceAll("([+-])(\\d{2})(\\d{2})\"", "$1$2:$3\"");
            request = objectMapper.readValue(jsonData, ArTransHeaderFilterReq.class);
        } catch (Exception e) {
            LOGGER.error(e.getMessage());
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.error_convert_json);
        }

        if (ObjectUtils.isEmpty(request.getExportType()) || request.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_file);
        }

        return request;
    }

    private List<ExcelHeader> renderExcelHeaderAccountPayablePaymentsDetail() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();
        Map<String, Object> styleAlignLeft = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY,
                "width", 20d
        );
        Map<String, Object> styleStt = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY,
                "width", 5d
        );
        Map<String, Object> styleAlignRightNumber = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY,
                "format", "#,##0",
                "isWrapText", false,
                "width", 20d
        );

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("STT", styleStt));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày, tháng ghi sổ", styleAlignLeft));
        renderHeaderExcel.put("accountCode", new ExcelHeaderDTO("Tài khoản", styleAlignLeft));
        renderHeaderExcel.put("document",
                new ExcelHeaderDTO(
                        "Chứng từ",
                        List.of(
                                new ExcelHeaderChildDTO("documentNumber", "Số hiệu", styleAlignLeft),
                                new ExcelHeaderChildDTO("documentDate", "Ngày, tháng", styleAlignLeft)
                        ),
                        styleAlignLeft
                )
        );
        renderHeaderExcel.put("explain", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("offsetAccountCode", new ExcelHeaderDTO("Tài khoản đối ứng", styleAlignLeft));
        renderHeaderExcel.put("discountDueDate", new ExcelHeaderDTO("Thời hạn được chiết khấu", styleAlignLeft));
        renderHeaderExcel.put(
                "arising",
                new ExcelHeaderDTO(
                        "Số phát sinh",
                        List.of(
                                new ExcelHeaderChildDTO("localDebitAmount", "Nợ", styleAlignRightNumber),
                                new ExcelHeaderChildDTO("localCreditAmount", "Có", styleAlignRightNumber)
                        ),
                        styleAlignRightNumber
                )
        );
        renderHeaderExcel.put(
                "surplus",
                new ExcelHeaderDTO(
                        "Số dư",
                        List.of(
                                new ExcelHeaderChildDTO("accountDebitBalance", "Nợ", styleAlignRightNumber),
                                new ExcelHeaderChildDTO("accountCreditBalance", "Có", styleAlignRightNumber)
                        ),
                        styleAlignRightNumber
                )
        );

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    private List<ExcelHeader> renderExcelHeaderInvoiceSalesDetail() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();
        Map<String, Object> styleAlignLeft = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY,
                "width", 20d
        );
        Map<String, Object> styleStt = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY,
                "width", 5d
        );
        Map<String, Object> styleAlignRightNumber = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY,
                "format", "#,##0",
                "isWrapText", false,
                "width", 20d
        );

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("STT", styleStt));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
        renderHeaderExcel.put("invoiceFormat", new ExcelHeaderDTO("Mẫu số hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("taxName", new ExcelHeaderDTO("Loại thuế", styleAlignLeft));
        renderHeaderExcel.put("invoiceSign", new ExcelHeaderDTO("Ký hiệu hóa đơn", styleAlignLeft));
        renderHeaderExcel.put(
                "invoiceDoc",
                new ExcelHeaderDTO(
                        "Hóa đơn chứng từ bán ra",
                        List.of(
                                new ExcelHeaderChildDTO("invoiceNumber", "Số hóa đơn", styleAlignLeft),
                                new ExcelHeaderChildDTO("invoiceDate", "Ngày, tháng, năm phát hành", styleAlignLeft)
                        ),
                        styleAlignLeft
                )
        );
        renderHeaderExcel.put("salesPersonName", new ExcelHeaderDTO("Tên người mua", styleAlignLeft));
        renderHeaderExcel.put("address", new ExcelHeaderDTO("Địa chỉ người mua", styleAlignLeft));
        renderHeaderExcel.put("salesPersonTaxCode", new ExcelHeaderDTO("Mã số thuế người mua", styleAlignLeft));
        renderHeaderExcel.put("revenueNonTax", new ExcelHeaderDTO("Doanh số bán chưa có thuế GTGT", styleAlignRightNumber));
        renderHeaderExcel.put("taxRate", new ExcelHeaderDTO("Thuế suất", styleAlignLeft));
        renderHeaderExcel.put("gtgtHaveDeducted", new ExcelHeaderDTO("Thuế GTGT", styleAlignRightNumber));
        renderHeaderExcel.put("totalAmount", new ExcelHeaderDTO("Tổng tiền", styleAlignRightNumber));
        renderHeaderExcel.put("noted", new ExcelHeaderDTO("Ghi chú", styleAlignLeft));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    private List<ExcelHeader> renderExcelHeaderAgedTrialBalanceDetail() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();
        Map<String, Object> styleAlignLeft = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY
        );
        Map<String, Object> styleStt = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY,
                "width", 5d
        );
        Map<String, Object> styleAlignRightNumber = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY,
                "format", "#,##0",
                "isWrapText", false,
                "width", 20d
        );
        Map<String, Object> styleTextWide = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY,
                "width", 40d
        );
        renderHeaderExcel.put("stt", new ExcelHeaderDTO("STT", styleStt));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Số hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("customerCode", new ExcelHeaderDTO("Khách hàng", styleTextWide));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Diễn giải", styleTextWide));
        renderHeaderExcel.put("totalDebitAmount", new ExcelHeaderDTO("Tổng nợ", styleAlignRightNumber));
        renderHeaderExcel.put("nonDueAmount", new ExcelHeaderDTO("Nợ trong hạn", styleAlignRightNumber));
        renderHeaderExcel.put("inDueDate", new ExcelHeaderDTO("Ngày đến hạn", styleAlignLeft));
        renderHeaderExcel.put("dueAmount", new ExcelHeaderDTO("Nợ đến hạn", styleAlignRightNumber));
        renderHeaderExcel.put("debitOverdue",
                new ExcelHeaderDTO(
                        "Nợ quá hạn",
                        List.of(
                                new ExcelHeaderChildDTO("overDue1To30Amount", "1-30 ngày", styleAlignRightNumber),
                                new ExcelHeaderChildDTO("overDue31To60Amount", "31-60 ngày", styleAlignRightNumber),
                                new ExcelHeaderChildDTO("overDueOver60Amount", ">= 60 ngày", styleAlignRightNumber),
                                new ExcelHeaderChildDTO("dueDay", "Số ngày QH", styleAlignRightNumber),
                                new ExcelHeaderChildDTO("totalDebitDueAmount", "Tổng", styleAlignRightNumber)
                        ),
                        styleAlignRightNumber
                )
        );
        renderHeaderExcel.put("paymentStatus", new ExcelHeaderDTO("Trạng thái thanh toán", styleAlignLeft));
        renderHeaderExcel.put("paymentDate", new ExcelHeaderDTO("Ngày thanh toán", styleAlignLeft));
        renderHeaderExcel.put("paymentDocumentNumber", new ExcelHeaderDTO("Số CT thanh toán", styleAlignLeft));
        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }


    /**
     * Header Sổ chi tiết công nợ phải thu theo mặt hàng (17 cột chuẩn mẫu ảnh)
     */
    private List<ExcelHeader> renderExcelHeaderSalesReceivableItemDetail() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        Map<String, Object> styleAlignLeft = Map.of(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);
        Map<String, Object> styleAlignCenter = Map.of(Constants.ALIGN_KEY, Constants.ALIGN_CENTER_KEY);
        Map<String, Object> styleAlignRightNumber = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY,
                "isWrapText", false,
                "format", "#,##0",
                "width", 18d
        );

        renderHeaderExcel.put("customerCode", new ExcelHeaderDTO("Mã khách hàng", styleAlignLeft));
        renderHeaderExcel.put("customerName", new ExcelHeaderDTO("Tên khách hàng", styleAlignLeft));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày hạch toán", styleAlignCenter));
        renderHeaderExcel.put("docDate", new ExcelHeaderDTO("Ngày chứng từ", styleAlignCenter));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số Chứng từ", styleAlignLeft));
        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Số HĐ GTGT", styleAlignLeft));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("accountCode", new ExcelHeaderDTO("Tài khoản", styleAlignCenter));
        renderHeaderExcel.put("offsetAccountCode", new ExcelHeaderDTO("Tài khoản đối ứng", styleAlignCenter));
        renderHeaderExcel.put("unit", new ExcelHeaderDTO("Đơn vị tính", styleAlignCenter));
        renderHeaderExcel.put("quantity", new ExcelHeaderDTO("Số lượng", styleAlignRightNumber));
        renderHeaderExcel.put("unitPrice", new ExcelHeaderDTO("Đơn giá", styleAlignRightNumber));
        renderHeaderExcel.put("receivableAmount", new ExcelHeaderDTO("Số phải thu", styleAlignRightNumber));
        renderHeaderExcel.put("discountAmount", new ExcelHeaderDTO("Chiết khấu", styleAlignRightNumber));
        renderHeaderExcel.put("otherDiscountAmount", new ExcelHeaderDTO("CK thanh toán/ giảm trừ khác", styleAlignRightNumber));
        renderHeaderExcel.put("collectedAmount", new ExcelHeaderDTO("Số đã thu", styleAlignRightNumber));
        renderHeaderExcel.put("balance", new ExcelHeaderDTO("Số dư", styleAlignRightNumber));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

}
