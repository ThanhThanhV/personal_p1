package com.xdp.erp.accounting.service.export;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.PdfSaveOptions;
import com.aspose.cells.SaveFormat;
import com.aspose.cells.Worksheet;
import tools.jackson.databind.ObjectMapper;
import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.dto.*;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.request.ApTransHeaderFilterReq;
import com.xdp.erp.accounting.request.export.APReportRequest;
import com.xdp.erp.accounting.service.ApTransHeaderService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.CommonDataUtils;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;
import com.xdp.erp.accounting.share.dto.VendorDTO;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.UnitDTO;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.*;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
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
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.excel_helper.ExcelUtils.*;

@Service
@RequiredArgsConstructor
@Transactional
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class APTransHeaderService {

    private final ApTransHeaderRepo apTransHeaderRepo;
    private final ErpMdModuleService erpMdModuleService;
    private final ObjectMapper objectMapper;

    static Logger LOGGER = LoggerFactory.getLogger(APTransHeaderService.class);

    static final String TYPE_REPORT_1 = "trial_balance_detail_report";
    static final String TYPE_REPORT_1_CURRENCY = "trial_balance_detail_currency_report";
    static final String TYPE_REPORT_2 = "account_payable_payment_report";
    static final String TYPE_REPORT_2_DETAIL = "account_payable_payment_report_detail";
    static final String TYPE_REPORT_3 = "invoice_document_report";
    static final String TYPE_REPORT_3_DETAIL = "invoice_document_report_detail";
    static final String TYPE_REPORT_4 = "aged_trial_balance_report";
    static final String TYPE_REPORT_4_DETAIL = "aged_trial_balance_report_detail";
    static final String TYPE_REPORT_5 = "vendor_report";
    static final String TYPE_REPORT_6 = "vendor_detail_report";
    static final String TYPE_REPORT_7 = "document_report";
    static final String TYPE_REPORT_PURCHASE_PAYABLE_ITEM_DETAIL = "purchase_payable_item_detail_report";

    ApTransHeaderService apTransHeaderService;

    /**
     * TYPE_REPORT_1
     * Sổ chi tiết công nợ phải trả
     */
    public ResponseEntity<?> exportDataTrialBalanceDetail(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }
        APReportRequest reportRequest = convertJsonToRequest(jsonData);
        reportRequest.setVendorId(Optional.ofNullable(reportRequest.getVendorId()).orElse(0L));
        String vendorIds = CommonUtils.arrayToString(reportRequest.getVendorIds().toArray(), ",");
        String accountIds = CommonUtils.arrayToString(reportRequest.getAccountIds().toArray(), ",");
        String offsetAccountIds = ObjectUtils.isEmpty(reportRequest.getOffsetAccountIds())
                ? "" : CommonUtils.arrayToString(reportRequest.getOffsetAccountIds().toArray(), ",");
        List<ApTrialBalanceDetailReportDTO> reportDTOs = apTransHeaderService.trialBalanceReport(
                cid, uid,
                ObjectUtils.isEmpty(reportRequest.getVendorIds()) ? "" : vendorIds,
                reportRequest.getVendorId(),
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

        Map<Long, VendorDTO> vendorDTOMap =
                erpMdModuleService.getAllVendorByCid(cid, uid)
                        .stream()
                        .collect(Collectors.toMap(VendorDTO::getId, Function.identity()));

        Map<Long, List<ApTrialBalanceDetailReportDTO>> groupedByVendor =
                reportDTOs.stream()
                        .collect(Collectors.groupingBy(
                                ApTrialBalanceDetailReportDTO::getVendorId,
                                LinkedHashMap::new,
                                Collectors.toList()
                        ));

        List<Map<String, Object>> listResult = new ArrayList<>();

        BigDecimal totalEndDebit = BigDecimal.ZERO;
        BigDecimal totalEndCredit = BigDecimal.ZERO;

        for (Map.Entry<Long, List<ApTrialBalanceDetailReportDTO>> entry : groupedByVendor.entrySet()) {

            Long vendorId = entry.getKey();
            List<ApTrialBalanceDetailReportDTO> vendorRows = entry.getValue();

            VendorDTO vendor = vendorDTOMap.get(vendorId);

//            String vendorDisplay = vendor != null
//                    ? "(" + vendor.getVendorCode() + ") " + vendor.getVendorName().toUpperCase()
//                    : "NHÀ CUNG CẤP KHÔNG XÁC ĐỊNH";
//
//            Map<String, Object> vendorRow = new LinkedHashMap<>();
//            vendorRow.put("documentNumber", vendorDisplay);
//            vendorRow.put("mergeColumn", 7);
//            vendorRow.put("align", Map.of(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY));
//            vendorRow.put("fontStyle", "B");
//            listResult.add(vendorRow);
            int rowIndex = 1;
            for (ApTrialBalanceDetailReportDTO dto : vendorRows) {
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
                row.put("vendorCode", vendor.getVendorCode());
                row.put("vendorName", vendor.getVendorName());
                row.put("documentNumber", dto.getDocumentNumber());
                row.put("postingDate", ExcelUtils.getDateString(dto.getPostingDate()));
                row.put("explain", dto.getDescription());
                row.put("accountCode", account.getAccountCode());
                row.put("offsetAccountCode", offsetAccount.getAccountCode());
                row.put("offsetAccountName", offsetAccount.getAccountName());
                row.put("invoiceNumber", dto.getInvoiceNumber() != null ? dto.getInvoiceNumber() : "");
                row.put("debitAmount", dto.getDebitAmount());
                row.put("creditAmount",
                        ObjectUtils.isNotEmpty(dto.getCreditAmount())
                                ? dto.getCreditAmount()
                                : BigDecimal.ZERO);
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

        ExcelUtils.putAmountToRowDataV2(totalRow, "debitAmount", totalEndDebit);
        ExcelUtils.putAmountToRowDataV2(totalRow, "creditAmount", totalEndCredit);

        listResult.add(totalRow);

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
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Sổ chi tiết công nợ phải trả").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address", address);
        return processExportDataV2(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_1);
    }

    /**
     * TYPE_REPORT_1_CURRENCY
     * Sổ chi tiết công nợ phải trả theo ngoại tệ
     */
    public ResponseEntity<?> exportDataTrialBalanceDetailCurrency(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }
        APReportRequest reportRequest = convertJsonToRequest(jsonData);
        reportRequest.setVendorId(Optional.ofNullable(reportRequest.getVendorId()).orElse(0L));
        String vendorIds = ObjectUtils.isEmpty(reportRequest.getVendorIds())
                ? "" : CommonUtils.arrayToString(reportRequest.getVendorIds().toArray(), ",");
        String accountIds = ObjectUtils.isEmpty(reportRequest.getAccountIds())
                ? "" : CommonUtils.arrayToString(reportRequest.getAccountIds().toArray(), ",");
        String offsetAccountIds = ObjectUtils.isEmpty(reportRequest.getOffsetAccountIds())
                ? "" : CommonUtils.arrayToString(reportRequest.getOffsetAccountIds().toArray(), ",");
        List<ApTrialBalanceDetailCurrencyReportDTO> reportDTOs = apTransHeaderService.trialBalanceCurrencyReport(
                cid, uid,
                vendorIds,
                reportRequest.getVendorId(),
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
        Map<Long, VendorDTO> vendorDTOMap =
                erpMdModuleService.getAllVendorByCid(cid, uid)
                        .stream()
                        .collect(Collectors.toMap(VendorDTO::getId, Function.identity(), (a, b) -> a));

        List<Map<String, Object>> listResult = new ArrayList<>();

        // Tổng cộng số dư cuối kỳ theo từng loại tiền: [quy đổi Nợ, quy đổi Có, nguyên tệ Nợ, nguyên tệ Có]
        Map<Long, BigDecimal[]> totalByCurrency = new LinkedHashMap<>();

        int rowIndex = 1;
        for (ApTrialBalanceDetailCurrencyReportDTO dto : reportDTOs) {
            if (ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v().equals(dto.getDescription())) {
                BigDecimal[] total = totalByCurrency.computeIfAbsent(dto.getCurrencyId(),
                        k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
                total[0] = total[0].add(Optional.ofNullable(dto.getDebitAmount()).orElse(BigDecimal.ZERO));
                total[1] = total[1].add(Optional.ofNullable(dto.getCreditAmount()).orElse(BigDecimal.ZERO));
                total[2] = total[2].add(Optional.ofNullable(dto.getTransactionDebitAmount()).orElse(BigDecimal.ZERO));
                total[3] = total[3].add(Optional.ofNullable(dto.getTransactionCreditAmount()).orElse(BigDecimal.ZERO));
            }
            VendorDTO vendor = vendorDTOMap.get(dto.getVendorId());
            ErpAccountDTO account = accountDTOByMap.getOrDefault(dto.getAccountId(), new ErpAccountDTO());
            ErpAccountDTO offsetAccount = accountDTOByMap.getOrDefault(dto.getOffsetAccountId(), new ErpAccountDTO());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("stt", rowIndex++);
            row.put("vendorCode", vendor != null ? vendor.getVendorCode() : "");
            row.put("vendorName", vendor != null ? vendor.getVendorName() : "");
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
            Object[] row = resultList.get(0);
            if (row.length >= 2) {
                companyName = (String) row[0];
                address = (String) row[1];
            } else if (row.length == 1) {
                companyName = (String) row[0];
            }
        }
        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
        listDataFieldsTemplate.put("reportTitle", "Sổ chi tiết công nợ phải trả theo ngoại tệ".toUpperCase());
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

    public ResponseEntity<?> exportDataTrialBalanceGrouped(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }
        APReportRequest reportRequest = convertJsonToRequest(jsonData);
        reportRequest.setVendorId(Optional.ofNullable(reportRequest.getVendorId()).orElse(0L));
        String vendorIds = CommonUtils.arrayToString(reportRequest.getVendorIds().toArray(), ",");
        String accountIds = CommonUtils.arrayToString(reportRequest.getAccountIds().toArray(), ",");
        String offsetAccountIds = ObjectUtils.isEmpty(reportRequest.getOffsetAccountIds())
                ? "" : CommonUtils.arrayToString(reportRequest.getOffsetAccountIds().toArray(), ",");
        List<ApTrialBalanceDetailReportDTO> reportDTOs = apTransHeaderService.trialBalanceReport(
                cid, uid,
                ObjectUtils.isEmpty(reportRequest.getVendorIds()) ? "" : vendorIds,
                reportRequest.getVendorId(),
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

        Map<Long, VendorDTO> vendorDTOMap =
                erpMdModuleService.getAllVendorByCid(cid, uid)
                        .stream()
                        .collect(Collectors.toMap(VendorDTO::getId, Function.identity()));

        Map<Long, List<ApTrialBalanceDetailReportDTO>> groupedByAccount =
                reportDTOs.stream()
                        .collect(Collectors.groupingBy(
                                dto -> Optional.ofNullable(dto.getAccountId()).orElse(0L),
                                LinkedHashMap::new,
                                Collectors.toList()
                        ));

        List<Map<String, Object>> listResult = new ArrayList<>();

        BigDecimal totalEndDebit = BigDecimal.ZERO;
        BigDecimal totalEndCredit = BigDecimal.ZERO;

        for (Map.Entry<Long, List<ApTrialBalanceDetailReportDTO>> entry : groupedByAccount.entrySet()) {

            Long accountId = entry.getKey();
            List<ApTrialBalanceDetailReportDTO> accountRows = entry.getValue();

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
            for (ApTrialBalanceDetailReportDTO dto : accountRows) {
                if (ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v()
                        .equals(dto.getDescription())) {

                    if (dto.getDebitAmount() != null) {
                        totalEndDebit = totalEndDebit.add(dto.getDebitAmount());
                    }

                    if (dto.getCreditAmount() != null) {
                        totalEndCredit = totalEndCredit.add(dto.getCreditAmount());
                    }
                }
                VendorDTO vendor = vendorDTOMap.get(dto.getVendorId());
                ErpAccountDTO account = accountDTOByMap.get(dto.getAccountId());
                ErpAccountDTO offsetAccount = accountDTOByMap.getOrDefault(dto.getOffsetAccountId(), new ErpAccountDTO());

                Map<String, Object> row = new LinkedHashMap<>();
                row.put("stt", rowIndex++);
                row.put("vendorCode", vendor != null ? vendor.getVendorCode() : "");
                row.put("vendorName", vendor != null ? vendor.getVendorName() : "");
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
                                : BigDecimal.ZERO);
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
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Sổ chi tiết công nợ phải trả").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address", address);
        return processExportDataV2(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_1);
    }

    private String formatAccountCodeName(ErpAccountDTO account) {
        if (account != null && StringUtils.isNotBlank(account.getAccountCode())) {
            return StringUtils.isNotBlank(account.getAccountName())
                    ? account.getAccountCode() + " - " + account.getAccountName()
                    : account.getAccountCode();
        }
        return StringUtils.EMPTY;
    }

    private boolean isSummaryLine(ApTrialBalanceDetailReportDTO dto) {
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
     * Sổ chi tiết thanh toán với người bán
     */
    public ResponseEntity<?> exportDataAccountPayablePaymentReport(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        APReportRequest reportRequest = convertJsonToRequest(jsonData);

        reportRequest.setVendorId(Optional.ofNullable(reportRequest.getVendorId()).orElse(0L));

        if (ObjectUtils.isEmpty(reportRequest.getVendorIds())) {
            reportRequest.setVendorIds(Set.of(0L));
        }

        if (ObjectUtils.isEmpty(reportRequest.getAccountIds())) {
            reportRequest.setAccountIds(Set.of(0L));
        }

        String vendorIds = CommonUtils.arrayToString(reportRequest.getVendorIds().toArray(), ",");
        String accountIds = CommonUtils.arrayToString(reportRequest.getAccountIds().toArray(), ",");
        String offsetAccountIds = ObjectUtils.isEmpty(reportRequest.getOffsetAccountIds())
                ? "" : CommonUtils.arrayToString(reportRequest.getOffsetAccountIds().toArray(), ",");

        List<ApAccountsPayablePaymentsReportDTO> reportDTOs = apTransHeaderService.accountsPayablePaymentsReportVer3(
                cid, uid,
                vendorIds,
                reportRequest.getVendorId(),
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

        Map<Long, List<ApAccountsPayablePaymentsReportDTO>> groupedReportDTOs = reportDTOs
                .stream()
                .collect(Collectors.groupingBy(
                        ApAccountsPayablePaymentsReportDTO::getAccountId,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        List<Map<String, Object>> listResult = new ArrayList<>();

        for (Map.Entry<Long, List<ApAccountsPayablePaymentsReportDTO>> entry : groupedReportDTOs.entrySet()) {
            Long accountId = entry.getKey();
            ErpAccountDTO accountDTO = accountDTOByMap.getOrDefault(accountId, new ErpAccountDTO());
            String accountName = ObjectUtils.isNotEmpty(accountDTO)
                    ? (accountDTO.getAccountCode() + " - " + accountDTO.getAccountName())
                    : StringUtils.EMPTY;

            List<ApAccountsPayablePaymentsReportDTO> DTOs = entry.getValue();

            // Tao dong Tai khoan
            Map<String, Object> accountRow = new LinkedHashMap<>();
            accountRow.put("postingDate", "Tài khoản: " + accountName);
            accountRow.put("mergeColumn", 8); // Danh dau Merge tu Column 1 den Column 8 cua dong
            listResult.add(accountRow);

            int rowIndex = 1;
            for (ApAccountsPayablePaymentsReportDTO dto : DTOs) {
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
                rowData.put("offsetAccountCode", formatAccountCodeName(offsetAccountDTO));
                rowData.put("discountDueDate", ExcelUtils.getDateString(dto.getDiscountDueDate()));
                rowData.put("accountDebitBalance", dto.getAccountDebitBalance());
                rowData.put("accountCreditBalance", dto.getAccountCreditBalance());
                rowData.put("localDebitAmount", dto.getLocalDebitAmount());
                rowData.put("localCreditAmount", dto.getLocalCreditAmount());

                BigDecimal currentAccountDebitBalance = ObjectUtils.isNotEmpty(dto.getAccountDebitBalance())
                        ? dto.getAccountDebitBalance().abs()
                        : BigDecimal.ZERO;
                ExcelUtils.putAmountToRowData(rowData, "accountDebitBalance", currentAccountDebitBalance);

                BigDecimal currentAccountCreditBalance = ObjectUtils.isNotEmpty(dto.getAccountCreditBalance())
                        ? dto.getAccountCreditBalance().abs()
                        : BigDecimal.ZERO;
                ExcelUtils.putAmountToRowData(rowData, "accountCreditBalance", currentAccountCreditBalance);

                BigDecimal currentLocalDebitAmount = ObjectUtils.isNotEmpty(dto.getLocalDebitAmount())
                        ? dto.getLocalDebitAmount().abs()
                        : BigDecimal.ZERO;
                ExcelUtils.putAmountToRowData(rowData, "localDebitAmount", currentLocalDebitAmount);

                BigDecimal currentLocalCreditAmount = ObjectUtils.isNotEmpty(dto.getLocalCreditAmount())
                        ? dto.getLocalCreditAmount().abs()
                        : BigDecimal.ZERO;
                ExcelUtils.putAmountToRowData(rowData, "localCreditAmount", currentLocalCreditAmount);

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
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Sổ chi tiết thanh toán với người bán").toUpperCase());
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

        APReportRequest reportRequest = convertJsonToRequest(jsonData);

        reportRequest.setVendorId(Optional.ofNullable(reportRequest.getVendorId()).orElse(0L));

        if (ObjectUtils.isEmpty(reportRequest.getVendorIds())) {
            reportRequest.setVendorIds(Set.of(0L));
        }

        if (ObjectUtils.isEmpty(reportRequest.getAccountIds())) {
            reportRequest.setAccountIds(Set.of(0L));
        }

        String vendorIds = CommonUtils.arrayToString(reportRequest.getVendorIds().toArray(), ",");
        String accountIds = CommonUtils.arrayToString(reportRequest.getAccountIds().toArray(), ",");
        String offsetAccountIds = ObjectUtils.isEmpty(reportRequest.getOffsetAccountIds())
                ? "" : CommonUtils.arrayToString(reportRequest.getOffsetAccountIds().toArray(), ",");

        List<ApAccountsPayablePaymentsReportDTO> reportDTOs = apTransHeaderService.accountsPayablePaymentsReportVer3(
                cid, uid,
                vendorIds,
                reportRequest.getVendorId(),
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
        for (ApAccountsPayablePaymentsReportDTO dto : reportDTOs) {
            ErpAccountDTO accountDTO = accountDTOByMap.getOrDefault(dto.getAccountId(), new ErpAccountDTO());
            ErpAccountDTO offsetAccountDTO = accountDTOByMap.getOrDefault(dto.getOffsetAccountId(), new ErpAccountDTO());

            String accountDisplay = StringUtils.EMPTY;
            if (ObjectUtils.isNotEmpty(accountDTO) && StringUtils.isNotBlank(accountDTO.getAccountCode())) {
                accountDisplay = StringUtils.isNotBlank(accountDTO.getAccountName())
                        ? (accountDTO.getAccountCode() + " - " + accountDTO.getAccountName())
                        : accountDTO.getAccountCode();
            }

            Map<String, Object> rowData = new LinkedHashMap<>();
            rowData.put("stt", rowIndex++);
            rowData.put("postingDate", ExcelUtils.getDateString(dto.getPostingDate()));
            rowData.put("accountCode", "Tài khoản: " + accountDisplay);
            rowData.put("documentNumber", dto.getDocumentNumber());
            rowData.put("documentDate", ExcelUtils.getDateString(dto.getDocumentDate()));
            rowData.put("explain", ObjectUtils.isEmpty(dto.getOffsetAccountId())
                    ? ExcelUtils.getExplain(dto.getDescription())
                    : dto.getDescription()
            );
            rowData.put("offsetAccountId", dto.getOffsetAccountId());
            rowData.put("offsetAccountCode", formatAccountCodeName(offsetAccountDTO));
            rowData.put("discountDueDate", ExcelUtils.getDateString(dto.getDiscountDueDate()));
            rowData.put("accountDebitBalance", dto.getAccountDebitBalance());
            rowData.put("accountCreditBalance", dto.getAccountCreditBalance());
            rowData.put("localDebitAmount", dto.getLocalDebitAmount());
            rowData.put("localCreditAmount", dto.getLocalCreditAmount());

            BigDecimal currentAccountDebitBalance = ObjectUtils.isNotEmpty(dto.getAccountDebitBalance())
                    ? dto.getAccountDebitBalance().abs()
                    : BigDecimal.ZERO;
            ExcelUtils.putAmountToRowData(rowData, "accountDebitBalance", currentAccountDebitBalance);

            BigDecimal currentAccountCreditBalance = ObjectUtils.isNotEmpty(dto.getAccountCreditBalance())
                    ? dto.getAccountCreditBalance().abs()
                    : BigDecimal.ZERO;
            ExcelUtils.putAmountToRowData(rowData, "accountCreditBalance", currentAccountCreditBalance);

            BigDecimal currentLocalDebitAmount = ObjectUtils.isNotEmpty(dto.getLocalDebitAmount())
                    ? dto.getLocalDebitAmount().abs()
                    : BigDecimal.ZERO;
            ExcelUtils.putAmountToRowData(rowData, "localDebitAmount", currentLocalDebitAmount);

            BigDecimal currentLocalCreditAmount = ObjectUtils.isNotEmpty(dto.getLocalCreditAmount())
                    ? dto.getLocalCreditAmount().abs()
                    : BigDecimal.ZERO;
            ExcelUtils.putAmountToRowData(rowData, "localCreditAmount", currentLocalCreditAmount);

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
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Sổ chi tiết thanh toán với người bán").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address", address);

        return processExportDataV2(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_2_DETAIL);
    }

    /**
     * TYPE_REPORT_3
     * Bảng kê hóa đơn, chứng từ hàng hóa, dịch vụ mua vào
     */
    public ResponseEntity<?> exportDataInvoiceDocuments(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }
        APReportRequest reportRequest = convertJsonToRequest(jsonData);
        List<ListOfInvoiceDocumentsReportDTO> reportDTOs = apTransHeaderService.listOfInvoiceDocumentsReport(
                cid, uid,
                reportRequest.getFromDate(),
                reportRequest.getToDate(),
                reportRequest.getFromDateInvoice(),
                reportRequest.getToDateInvoice()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }
        // Lay du lieu Nha cung cap Map theo ID
        Map<Long, VendorDTO> vendorDTOByMap = CommonDataUtils.getVendorDTOByMap(cid, uid);

        ListOfInvoiceDocumentsReportDTO findNullTaxCategoryDTO = reportDTOs.stream()
                .filter(dto -> ObjectUtils.isEmpty(dto.getTaxCategoryId()))
                .findFirst()
                .orElse(null);

        List<ListOfInvoiceDocumentsReportDTO> filteredNullTaxCategoryDTOs = reportDTOs.stream()
                .filter(dto -> ObjectUtils.isNotEmpty(dto.getTaxCategoryId()))
                .collect(Collectors.toList());

        Map<Integer, List<ListOfInvoiceDocumentsReportDTO>> groupedReportDTOs = filteredNullTaxCategoryDTOs
                .stream()
                .collect(Collectors.groupingBy(
                        dto -> Optional.ofNullable(dto.getTaxCategoryId()).orElse(0),
                        LinkedHashMap::new,
                        Collectors.toList()
                ));
        List<Map<String, Object>> listResult = new ArrayList<>();
        for (Map.Entry<Integer, List<ListOfInvoiceDocumentsReportDTO>> entry : groupedReportDTOs.entrySet()) {
            Integer taxCategory = entry.getKey();
            String taxCategoryName = getTaxCategoryName(taxCategory);

            List<ListOfInvoiceDocumentsReportDTO> DTOs = entry.getValue();

            // Tao dong Tax Category
            Map<String, Object> taxCategoryRow = new LinkedHashMap<>();
            taxCategoryRow.put("stt", taxCategoryName);
            taxCategoryRow.put("mergeColumn", 9);  // Merge từ Column 1 đến Column 9 trước cột revenueNonTax
            listResult.add(taxCategoryRow);

            int rowIndex = 1;
            for (ListOfInvoiceDocumentsReportDTO dto : DTOs) {
                VendorDTO vendorDTO = vendorDTOByMap.getOrDefault(dto.getVendorId(), new VendorDTO());

                Map<String, Object> rowData = new LinkedHashMap<>();
                rowData.put("stt", rowIndex++);
                rowData.put("level", dto.getLevel());
                rowData.put("vendorId", dto.getVendorId());
                rowData.put("vendorCode", ObjectUtils.isNotEmpty(vendorDTO)
                        ? vendorDTO.getVendorCode()
                        : StringUtils.EMPTY);
                rowData.put("vendorName", ObjectUtils.isNotEmpty(vendorDTO)
                        ? vendorDTO.getVendorName()
                        : StringUtils.EMPTY);
                rowData.put("documentNumber", dto.getDocumentNumber());
                rowData.put("invoiceFormat", dto.getInvoiceFormat());
                rowData.put("invoiceSign", dto.getInvoiceSign());
                rowData.put("invoiceNumber", dto.getInvoiceNumber());
                rowData.put("invoiceDate", ExcelUtils.getDateString(dto.getInvoiceDate()));
                rowData.put("salesPersonName", dto.getSalesPersonName());
                rowData.put("address", dto.getAddress());
                rowData.put("salesPersonTaxCode", dto.getSalesPersonTaxCode());
                rowData.put("gtgtHaveDeducted", dto.getGtgtHaveDeducted());
                rowData.put("revenueNonTax", dto.getRevenueNonTax());
                BigDecimal taxRate = dto.getTaxRate();
                String taxRateDisplay = (taxRate != null)
                        ? taxRate.stripTrailingZeros().toPlainString() + "%"
                        : "KCT";
                rowData.put("taxRate", taxRateDisplay);
                rowData.put("totalAmount", dto.getTotalAmount());
                rowData.put("noted", dto.getNoted());
                rowData.put("taxCategoryId", dto.getTaxCategoryId());
                rowData.put("taxCategoryName", taxCategoryName);
                if (ObjectUtils.isNotEmpty(dto.getLevel()) && dto.getLevel() == 0) {
                    rowData.put("stt", "Tổng cộng");
                    rowData.put("mergeColumn", 9);
                }
                listResult.add(rowData);
            }
        }
        Map<String, Object> rowDataTotal = new LinkedHashMap<>();
        rowDataTotal.put("stt", "Tổng số tiền của các loại hàng hóa dịch vụ");
        rowDataTotal.put("mergeColumn", 9);  // Merge từ Column 1 đến Column 9 trước cột gtgtHaveDeducted
        rowDataTotal.put("gtgtHaveDeducted", findNullTaxCategoryDTO != null ? findNullTaxCategoryDTO.getGtgtHaveDeducted() : BigDecimal.ZERO);
        rowDataTotal.put("revenueNonTax", findNullTaxCategoryDTO != null ? findNullTaxCategoryDTO.getRevenueNonTax() : BigDecimal.ZERO);
        rowDataTotal.put("totalAmount", findNullTaxCategoryDTO != null ? findNullTaxCategoryDTO.getTotalAmount() : BigDecimal.ZERO);
        listResult.add(rowDataTotal);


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
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Bảng kê hóa đơn, chứng từ hàng hóa, dịch vụ mua vào").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address",address);
        return processExportDataV2(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_3);
    }

    public ResponseEntity<?> exportDataInvoiceDocumentsDetail(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }
        APReportRequest reportRequest = convertJsonToRequest(jsonData);
        List<ListOfInvoiceDocumentsReportDTO> reportDTOs = apTransHeaderService.listOfInvoiceDocumentsReport(
                cid, uid,
                reportRequest.getFromDate(),
                reportRequest.getToDate(),
                reportRequest.getFromDateInvoice(),
                reportRequest.getToDateInvoice()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        List<Map<String, Object>> listResult = new ArrayList<>();
        BigDecimal sumRevenueNonTax = BigDecimal.ZERO;
        BigDecimal sumGtgtHaveDeducted = BigDecimal.ZERO;
        BigDecimal sumTotalAmount = BigDecimal.ZERO;

        int rowIndex = 1;
        for (ListOfInvoiceDocumentsReportDTO dto : reportDTOs) {
            if (dto.getLevel() == null || dto.getLevel() <= 0) {
                continue;
            }

            String taxCategoryName = getTaxCategoryName(dto.getTaxCategoryId());
            BigDecimal taxRate = dto.getTaxRate();
            String taxRateDisplay = (taxRate != null)
                    ? taxRate.stripTrailingZeros().toPlainString() + "%"
                    : "KCT";

            Map<String, Object> rowData = new LinkedHashMap<>();
            rowData.put("stt", rowIndex++);
            rowData.put("documentNumber", dto.getDocumentNumber());
            rowData.put("invoiceFormat", dto.getInvoiceFormat());
            rowData.put("invoiceSign", dto.getInvoiceSign());
            rowData.put("taxCategoryName", taxCategoryName);
            rowData.put("invoiceNumber", dto.getInvoiceNumber());
            rowData.put("invoiceDate", ExcelUtils.getDateString(dto.getInvoiceDate()));
            rowData.put("salesPersonName", dto.getSalesPersonName());
            rowData.put("address", dto.getAddress());
            rowData.put("salesPersonTaxCode", dto.getSalesPersonTaxCode());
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

        ListOfInvoiceDocumentsReportDTO grandTotalDTO = reportDTOs.stream()
                .filter(dto -> dto.getLevel() != null && dto.getLevel() == -1)
                .findFirst()
                .orElse(null);

        BigDecimal finalRevenueNonTax = grandTotalDTO != null ? grandTotalDTO.getRevenueNonTax() : sumRevenueNonTax;
        BigDecimal finalGtgtHaveDeducted = grandTotalDTO != null ? grandTotalDTO.getGtgtHaveDeducted() : sumGtgtHaveDeducted;
        BigDecimal finalTotalAmount = grandTotalDTO != null ? grandTotalDTO.getTotalAmount() : sumTotalAmount;

        Map<String, Object> rowDataTotal = new LinkedHashMap<>();
        rowDataTotal.put("stt", "Tổng cộng");
        rowDataTotal.put("mergeColumn", 10);
        rowDataTotal.put("gtgtHaveDeducted", finalGtgtHaveDeducted);
        rowDataTotal.put("revenueNonTax", finalRevenueNonTax);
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
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Bảng kê hóa đơn, chứng từ hàng hóa, dịch vụ mua vào").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address", address);
        return processExportDataV2(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_3_DETAIL);
    }

    /**
     * TYPE_REPORT_4
     * Sổ chi tiết công nợ phải trả
     */
    public ResponseEntity<?> exportDataAgedTrialBalance(Long cid, String uid, MultipartFile file, String jsonData, ZoneId zone) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }
        APReportRequest reportRequest = convertJsonToRequest(jsonData);
        if (ObjectUtils.isEmpty(reportRequest.getVendorIds())) {
            reportRequest.setVendorIds(Set.of(0L));
        }
        if (ObjectUtils.isEmpty(reportRequest.getAccountIds())) {
            reportRequest.setAccountIds(Set.of(0L));
        }
        String vendorIds = CommonUtils.arrayToString(reportRequest.getVendorIds().toArray(), ",");
        String accountIds = CommonUtils.arrayToString(reportRequest.getAccountIds().toArray(), ",");
        List<ApAgedTrialBalanceReportDTO> reportDTOs = apTransHeaderService.listAgedTrialBalance(
                cid, uid,
                vendorIds,
                accountIds,
                reportRequest.getToDate(),
                zone,
                reportRequest.getPaymentStatus()
        );
        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }
        Map<Long, List<ApAgedTrialBalanceReportDTO>> groupedReportDTOs = reportDTOs.stream()
                .collect(Collectors.groupingBy(
                        ApAgedTrialBalanceReportDTO::getVendorId,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));
        // Lay du lieu Nha cung cap Map theo ID
        Map<Long, VendorDTO> vendorDTOByMap = CommonDataUtils.getVendorDTOByMap(cid, uid);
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
            String vendorName = ObjectUtils.isNotEmpty(vendorDTO)
                    ? (vendorDTO.getVendorCode() + " - " + vendorDTO.getVendorName())
                    : StringUtils.EMPTY;

            List<ApAgedTrialBalanceReportDTO> DTOs = entry.getValue();

            // Tao dong Nhom cac dong con
            Map<String, Object> groupByRow = new LinkedHashMap<>();
            groupByRow.put("stt", index);
            groupByRow.put("documentNumber", "Nhà cung cấp: " + vendorName);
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
                rowData.put( "beforeDue1To30Amount", currentBeforeDue1To30Amount);
                rowData.put( "beforeDue31To60Amount", currentBeforeDue31To60Amount);
                rowData.put( "beforeDueOver60Amount", currentBeforeDueOver60Amount);
                rowData.put( "totalDebitDueAmount", currentTotalDebitDueAmount);

                listResult.add(rowData);
            }
        }

        Map<String, Object> sumRow = new LinkedHashMap<>();
        sumRow.put("documentNumber", "Tổng cộng");
        sumRow.put("mergeColumn", 4);

        sumRow.put( "totalDebitAmount", sumTotalDebitAmount);
        sumRow.put( "nonDueAmount", sumNonDueAmount);
        sumRow.put( "beforeDue1To30Amount", sumBeforeDue1To30Amount);
        sumRow.put( "beforeDue31To60Amount", sumBeforeDue31To60Amount);
        sumRow.put( "beforeDueOver60Amount", sumBeforeDueOver60Amount);
        sumRow.put( "totalDebitDueAmount", sumTotalDebitDueAmount);
        listResult.add(sumRow);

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
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Sổ chi tiết công nợ theo tuổi nợ").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address", address);

        return processExportDataV2(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_4);
    }

    // Cột trạng thái thanh toán / ngày thanh toán / số chứng từ thanh toán của báo cáo tuổi nợ
    private static void putAgedPaymentInfo(Map<String, Object> rowData, ApAgedTrialBalanceReportDTO dto) {
        rowData.put("paymentStatus", com.xdp.erp.accounting.utils.Constants.agedPaymentStatusLabel(dto.getPaymentStatus()));
        rowData.put("paymentDate", ExcelUtils.getDateString(dto.getPaymentDate()));
        rowData.put("paymentDocumentNumber", dto.getPaymentDocumentNumber());
    }

    public ResponseEntity<?> exportDataAgedTrialBalanceDetail(Long cid, String uid, MultipartFile file, String jsonData, ZoneId zone) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }
        APReportRequest reportRequest = convertJsonToRequest(jsonData);
        if (ObjectUtils.isEmpty(reportRequest.getVendorIds())) {
            reportRequest.setVendorIds(Set.of(0L));
        }
        if (ObjectUtils.isEmpty(reportRequest.getAccountIds())) {
            reportRequest.setAccountIds(Set.of(0L));
        }
        String vendorIds = CommonUtils.arrayToString(reportRequest.getVendorIds().toArray(), ",");
        String accountIds = CommonUtils.arrayToString(reportRequest.getAccountIds().toArray(), ",");
        List<ApAgedTrialBalanceReportDTO> reportDTOs = apTransHeaderService.listAgedTrialBalance(
                cid, uid,
                vendorIds,
                accountIds,
                reportRequest.getToDate(),
                zone,
                reportRequest.getPaymentStatus()
        );
        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        Map<Long, VendorDTO> vendorDTOByMap = CommonDataUtils.getVendorDTOByMap(cid, uid);
        List<Map<String, Object>> listResult = new LinkedList<>();

        BigDecimal sumTotalDebitAmount = BigDecimal.ZERO;
        BigDecimal sumNonDueAmount = BigDecimal.ZERO;
        BigDecimal sumBeforeDue1To30Amount = BigDecimal.ZERO;
        BigDecimal sumBeforeDue31To60Amount = BigDecimal.ZERO;
        BigDecimal sumBeforeDueOver60Amount = BigDecimal.ZERO;
        BigDecimal sumTotalDebitDueAmount = BigDecimal.ZERO;

        int rowIndex = 1;
        for (ApAgedTrialBalanceReportDTO dto : reportDTOs) {
            if (ObjectUtils.isNotEmpty(dto.getDocumentNumber())
                    && dto.getDocumentNumber().equalsIgnoreCase("Total")) {
                continue;
            }

            VendorDTO vendorDTO = vendorDTOByMap.getOrDefault(dto.getVendorId(), new VendorDTO());
            String vendorDisplay = StringUtils.EMPTY;
            if (ObjectUtils.isNotEmpty(vendorDTO) && StringUtils.isNotBlank(vendorDTO.getVendorCode())) {
                vendorDisplay = StringUtils.isNotBlank(vendorDTO.getVendorName())
                        ? (vendorDTO.getVendorCode() + " - " + vendorDTO.getVendorName())
                        : vendorDTO.getVendorCode();
            }

            BigDecimal currentTotalDebitAmount = dto.getTotalDebitAmount();
            BigDecimal currentNonDueAmount = dto.getNonDueAmount();
            BigDecimal currentBeforeDue1To30Amount = dto.getBeforeDue1_30Amount();
            BigDecimal currentBeforeDue31To60Amount = dto.getBeforeDue31_60Amount();
            BigDecimal currentBeforeDueOver60Amount = dto.getBeforeDueOver60Amount();
            BigDecimal currentTotalDebitDueAmount = dto.getTotalDebitDueAmount();

            if (currentTotalDebitAmount != null) sumTotalDebitAmount = sumTotalDebitAmount.add(currentTotalDebitAmount);
            if (currentNonDueAmount != null) sumNonDueAmount = sumNonDueAmount.add(currentNonDueAmount);
            if (currentBeforeDue1To30Amount != null) sumBeforeDue1To30Amount = sumBeforeDue1To30Amount.add(currentBeforeDue1To30Amount);
            if (currentBeforeDue31To60Amount != null) sumBeforeDue31To60Amount = sumBeforeDue31To60Amount.add(currentBeforeDue31To60Amount);
            if (currentBeforeDueOver60Amount != null) sumBeforeDueOver60Amount = sumBeforeDueOver60Amount.add(currentBeforeDueOver60Amount);
            if (currentTotalDebitDueAmount != null) sumTotalDebitDueAmount = sumTotalDebitDueAmount.add(currentTotalDebitDueAmount);

            Map<String, Object> rowData = new LinkedHashMap<>();
            rowData.put("stt", rowIndex++);
            rowData.put("documentNumber", dto.getDocumentNumber());
            rowData.put("postingDate", ExcelUtils.getDateString(dto.getPostingDate()));
            rowData.put("invoiceNumber", dto.getInvoiceNumber());
            rowData.put("vendorCode", vendorDisplay);
            rowData.put("description", dto.getDescription());
            rowData.put("totalDebitAmount", currentTotalDebitAmount);
            rowData.put("nonDueAmount", currentNonDueAmount);
            rowData.put("inDueDate", ExcelUtils.getDateString(dto.getInDueDate()));
            rowData.put("dueAmount", dto.getDueAmount());
            rowData.put("beforeDue1To30Amount", currentBeforeDue1To30Amount);
            rowData.put("beforeDue31To60Amount", currentBeforeDue31To60Amount);
            rowData.put("beforeDueOver60Amount", currentBeforeDueOver60Amount);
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
        sumRow.put("beforeDue1To30Amount", sumBeforeDue1To30Amount);
        sumRow.put("beforeDue31To60Amount", sumBeforeDue31To60Amount);
        sumRow.put("beforeDueOver60Amount", sumBeforeDueOver60Amount);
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
     * Danh sách nhà cung cấp
     */
    public ResponseEntity<?> exportDataVendors(Long cid, String uid, MultipartFile file, String jsonData,
                                               String search, Pageable pageable) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        APReportRequest reportRequest = convertJsonToRequest(jsonData);

        String vendorIds = null;
        if (reportRequest != null && !ObjectUtils.isEmpty(reportRequest.getVendorIds())) {
            vendorIds = CommonUtils.arrayToString(reportRequest.getVendorIds().toArray(), ",");
        }

        Page<ApVendorDTO> vendorDTOPage = apTransHeaderService.searchApVendor(
                cid, uid,
                vendorIds,
                search, Pageable.unpaged()
        );

        List<ApVendorDTO> reportDTOs = vendorDTOPage.getContent();

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        // Lay du lieu Nha cung cap Map theo ID
        Map<Long, VendorDTO> vendorDTOByMap = CommonDataUtils.getVendorDTOByMap(cid, uid);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<Map<String, Object>> listResult = reportDTOs
                .stream()
                .map(item -> {
                    VendorDTO vendorDTO = vendorDTOByMap.getOrDefault(item.getVendorId(), new VendorDTO());

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("taxCode", item.getTaxCode());
                    rowData.put("vendorCode", ObjectUtils.isNotEmpty(vendorDTO)
                            ? vendorDTO.getVendorCode()
                            : StringUtils.EMPTY);
                    rowData.put("vendorName", ObjectUtils.isNotEmpty(vendorDTO)
                            ? vendorDTO.getVendorName()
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
    public ResponseEntity<?> exportDataVendorDetail(Long cid, String uid, MultipartFile file, String jsonData,
                                                    String search, Pageable pageable) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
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
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        // Lay du lieu Nha cung cap Map theo ID
        Map<Long, VendorDTO> vendorDTOByMap = CommonDataUtils.getVendorDTOByMap(cid, uid);

        // Lay du lieu Loai giao dich Map theo ID
        Map<Long, TransactionTypeDTO> transactionTypeDTOByMap = CommonDataUtils.getTransactionTypeDTOByMap(cid, uid);

        // Lay du lieu Dieu khoan thanh toan Map theo ID
        Map<Long, TermDTO> termDTOByMap = CommonDataUtils.getTermDTOByMap(cid, uid, StringUtils.EMPTY);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<Map<String, Object>> listResult = reportDTOs
                .stream()
                .map(item -> {
                    VendorDTO vendorDTO = vendorDTOByMap.getOrDefault(item.getVendorId(), new VendorDTO());
                    TransactionTypeDTO transactionTypeDTO = transactionTypeDTOByMap.getOrDefault(item.getTransactionTypeId(), new TransactionTypeDTO());
                    TermDTO termDTO = termDTOByMap.getOrDefault(item.getTermId(), new TermDTO());

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("vendorId", item.getVendorId());
                    rowData.put("vendorCode", ObjectUtils.isNotEmpty(vendorDTO)
                            ? vendorDTO.getVendorCode()
                            : StringUtils.EMPTY);
                    rowData.put("vendorName", ObjectUtils.isNotEmpty(vendorDTO)
                            ? vendorDTO.getVendorName()
                            : StringUtils.EMPTY);
                    rowData.put("transStageName", ExcelUtils.getStateName(item.getTransStage()));
                    rowData.put("transactionType", ObjectUtils.isNotEmpty(transactionTypeDTO)
                            ? (transactionTypeDTO.getTransactionTypeCode() + " - " + transactionTypeDTO.getTransactionTypeName())
                            : StringUtils.EMPTY);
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
    public ResponseEntity<?> exportDataDocument(Long cid, String uid, MultipartFile file, String jsonData, Pageable pageable) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        ApTransHeaderFilterReq request = convertJsonToRequest2(jsonData);

        Page<ApDocumentDTO> documentDTOPage = apTransHeaderService.filterDocument(cid, uid, request, -1, pageable);

        List<ApDocumentDTO> reportDTOs = documentDTOPage.getContent();

        if (ObjectUtils.isNotEmpty(reportDTOs) && ObjectUtils.isNotEmpty(request.getApTranHeaderIds())) {
            reportDTOs = CommonUtils.filterBy(reportDTOs, item -> request.getApTranHeaderIds().contains(item.getId()));
        }

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        // Lay du lieu Nha cung cap Map theo ID
        Map<Long, VendorDTO> vendorDTOByMap = CommonDataUtils.getVendorDTOByMap(cid, uid);

        // Lay du lieu Loai giao dich Map theo ID
        Map<Long, TransactionTypeDTO> transactionTypeDTOByMap = CommonDataUtils.getTransactionTypeDTOByMap(cid, uid);

        // Lay du lieu Dieu khoan thanh toan Map theo ID
        Map<Long, TermDTO> termDTOByMap = CommonDataUtils.getTermDTOByMap(cid, uid, StringUtils.EMPTY);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<Map<String, Object>> listResult = reportDTOs
                .stream()
                .map(item -> {
                    VendorDTO vendorDTO = vendorDTOByMap.getOrDefault(item.getVendorId(), new VendorDTO());
                    TransactionTypeDTO transactionTypeDTO = transactionTypeDTOByMap.getOrDefault(item.getTransactionTypeId(), new TransactionTypeDTO());
                    TermDTO termDTO = termDTOByMap.getOrDefault(item.getTermId(), new TermDTO());

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("vendorId", item.getVendorId());
                    rowData.put("vendorCode", ObjectUtils.isNotEmpty(vendorDTO)
                            ? vendorDTO.getVendorCode()
                            : StringUtils.EMPTY);
                    rowData.put("vendorName", ObjectUtils.isNotEmpty(vendorDTO)
                            ? vendorDTO.getVendorName()
                            : StringUtils.EMPTY);
                    rowData.put("transStageName", ExcelUtils.getStateName(item.getTransStage()));
                    rowData.put("transactionType", ObjectUtils.isNotEmpty(transactionTypeDTO)
                            ? (transactionTypeDTO.getTransactionTypeCode() + " - " + transactionTypeDTO.getTransactionTypeName())
                            : StringUtils.EMPTY);
                    rowData.put("documentNumber", item.getDocumentNumber());
                    rowData.put("printFormatNumber", item.getPrintFormatNumber());
                    rowData.put("cancelStatus", ExcelUtils.getStatusCancel(item.getCancelStatus()));
                    rowData.put("rootDocumentNumber", item.getRootDocumentNumber());
                    rowData.put("docDate", ExcelUtils.getDateString(item.getDocDate()));
                    rowData.put("postingDate", ExcelUtils.getDateString(item.getPostingDate()));
                    rowData.put("invoiceNumber", item.getInvoiceNumber());
                    rowData.put("description", item.getDescription());

                    // FIX lỗi null
                    rowData.put("termName", ObjectUtils.isNotEmpty(termDTO)
                            ? termDTO.getTermName()
                            : StringUtils.EMPTY);

                    ExcelUtils.putAmountToRowData(rowData, "totalPaymentAmount", item.getTotalPaymentAmount());
                    ExcelUtils.putAmountToRowData(rowData, "prepaidAmount", item.getPrepaidAmount());

                    return rowData;
                })
                .collect(Collectors.toList());

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return processExportData(file, listDataFieldsTemplate, listResult, request.getExportType(), TYPE_REPORT_7);
    }

    
    /**
     * Sổ chi tiết công nợ phải trả theo mặt hàng
     */
    public ResponseEntity<?> exportDataPurchasePayableItemDetail(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }
        APReportRequest reportRequest = convertJsonToRequest(jsonData);
        reportRequest.setVendorId(Optional.ofNullable(reportRequest.getVendorId()).orElse(0L));
        String vendorIds = reportRequest.getVendorIds() != null
                ? CommonUtils.arrayToString(reportRequest.getVendorIds().toArray(), ",")
                : "";
        String accountIds = reportRequest.getAccountIds() != null
                ? CommonUtils.arrayToString(reportRequest.getAccountIds().toArray(), ",")
                : "";
        String offsetAccountIds = ObjectUtils.isEmpty(reportRequest.getOffsetAccountIds())
                ? "" : CommonUtils.arrayToString(reportRequest.getOffsetAccountIds().toArray(), ",");

        List<ApPurchasePayableItemDetailReportDTO> reportDTOs = apTransHeaderService.purchasePayableItemDetailReport(
                cid, uid,
                vendorIds,
                reportRequest.getVendorId(),
                accountIds,
                offsetAccountIds,
                ObjectUtils.isEmpty(reportRequest.getSearch()) ? "" : reportRequest.getSearch(),
                reportRequest.getFromDate(),
                reportRequest.getToDate()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        List<Map<String, Object>> listResult = new ArrayList<>();
        for (ApPurchasePayableItemDetailReportDTO dto : reportDTOs) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("vendorCode", dto.getVendorCode());
            row.put("vendorName", dto.getVendorName());
            row.put("postingDate", ExcelUtils.getDateString(dto.getPostingDate()));
            row.put("docDate", ExcelUtils.getDateString(dto.getDocDate()));
            row.put("documentNumber", dto.getDocumentNumber());
            row.put("invoiceNumber", dto.getInvoiceNumber());
            String desc = dto.getDescription();
            if ("ITEM_LINE".equals(dto.getRowType()) || "TAX_LINE".equals(dto.getRowType())) {
                desc = "    " + (desc != null ? desc : "");
            }
            row.put("description", desc);
            row.put("accountCode", dto.getAccountCode());
            row.put("offsetAccountCode", dto.getOffsetAccountCode());
            row.put("unit", dto.getUnit());
            row.put("quantity", dto.getQuantity());
            row.put("unitPrice", dto.getUnitPrice());
            row.put("payableAmount", dto.getPayableAmount());
            row.put("discountAmount", dto.getDiscountAmount());
            row.put("paidAmount", dto.getPaidAmount());
            row.put("balance", dto.getBalance());
            row.put("fontStyle", dto.getFontStyle());
            listResult.add(row);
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
        listDataFieldsTemplate.put("reportTitle", "SỔ CHI TIẾT CÔNG NỢ PHẢI TRẢ THEO MẶT HÀNG");
        listDataFieldsTemplate.put("companyName", companyName != null ? companyName.toUpperCase() : "");
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address", address != null ? address : "");

        return processExportDataV2(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_PURCHASE_PAYABLE_ITEM_DETAIL);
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
            case TYPE_REPORT_PURCHASE_PAYABLE_ITEM_DETAIL:
                listHeader = renderExcelHeaderPurchasePayableItemDetail();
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
            case TYPE_REPORT_2_DETAIL:
                listHeader = renderExcelHeaderAccountPayablePaymentsDetail();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "postingDate"
                );
                break;
            case TYPE_REPORT_3:
                listHeader = renderExcelHeaderInvoiceDocuments();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_3_DETAIL:
                listHeader = renderExcelHeaderInvoiceDocumentsDetail();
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
            case TYPE_REPORT_4_DETAIL:
                listHeader = renderExcelHeaderAgedTrialBalanceDetail();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_5:
                listHeader = renderExcelHeaderVendors();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_6:
                listHeader = renderExcelHeaderVendorDetail();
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

            int dataStartRow = 9;
            if (typeReport.equals(TYPE_REPORT_3)) {
                dataStartRow = 7;
            }

            if(typeReport.equals(TYPE_REPORT_1)){
                forceLeftAlignGroupRowsByText(finalWorkbook, "(", 7, dataStartRow);
            }
            if(typeReport.equals(TYPE_REPORT_1_CURRENCY)){
                forceLeftAlignGroupRowsByText(finalWorkbook, "Tổng cộng", 9, dataStartRow);
            }
            if(typeReport.equals(TYPE_REPORT_3)){
                // STT → CENTER (chỉ căn giữa cột STT của dòng dữ liệu chi tiết, bỏ qua các dòng nhóm/tổng bị merge)
                forceCenterAlignIndexColumn(
                        finalWorkbook,
                        dataStartRow,
                        0   // STT thường là cột A = 0
                );
            }
            if(typeReport.equals(TYPE_REPORT_4)){
                forceLeftAlignGroupRowsByText(finalWorkbook, "Nhà cung cấp", 8, dataStartRow);
            }

            // Apply bold and left alignment to all merged/total rows across all reports
            forceLeftAlignMergedRows(finalWorkbook, listResult, dataStartRow);
            // Tính startRow cho footer
            com.aspose.cells.Worksheet sheet = finalWorkbook.getWorksheets().get(0);
            int lastDataRow = sheet.getCells().getMaxDataRow();
            // Thêm footer
            createReportFooter(finalWorkbook, listDataFieldsTemplate, lastDataRow + 1);

        } catch (Exception e) {
            LOGGER.error("Error adding footer: " + e.getMessage());
            throw e;
        }
        // ===== EXPORT RA FORMAT CUỐI CÙNG (PDF hoặc EXCEL) =====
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

    private void forceCenterAlignIndexColumn(com.aspose.cells.Workbook wb,
                                             int dataStartRow,
                                             int indexCol) {

        com.aspose.cells.Worksheet ws = wb.getWorksheets().get(0);
        com.aspose.cells.Cells cells = ws.getCells();
        int maxRow = cells.getMaxDataRow();

        for (int r = dataStartRow; r <= maxRow; r++) {
            com.aspose.cells.Cell c = cells.get(r, indexCol);
            if (c == null || c.isMerged()) continue;

            com.aspose.cells.Style s = c.getStyle();
            s.setHorizontalAlignment(com.aspose.cells.TextAlignmentType.CENTER);
            c.setStyle(s);
        }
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

    private void forceLeftAlignMergedRows(com.aspose.cells.Workbook wb,
                                          List<Map<String, Object>> listResult,
                                          int dataStartRow) {

        com.aspose.cells.Worksheet ws = wb.getWorksheets().get(0);
        com.aspose.cells.Cells cells = ws.getCells();
        int maxCol = cells.getMaxDataColumn();

        for (int i = 0; i < listResult.size(); i++) {
            Object mergeColumnValue = listResult.get(i).get("mergeColumn");
            if (!(mergeColumnValue instanceof Integer) || (Integer) mergeColumnValue <= 1) {
                continue;
            }

            int r = dataStartRow + i;
            int endCol = Math.min(maxCol, (Integer) mergeColumnValue - 1);

            for (int c = 0; c <= endCol; c++) {
                com.aspose.cells.Cell cc = cells.get(r, c);
                if (cc == null) continue;
                com.aspose.cells.Style s = cc.getStyle();

                if (c <= endCol) {
                    s.setHorizontalAlignment(com.aspose.cells.TextAlignmentType.LEFT);
                }
                s.getFont().setBold(true);

                cc.setStyle(s);
            }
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
            case TYPE_REPORT_2_DETAIL:
                listHeader = renderExcelHeaderAccountPayablePaymentsDetail();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "postingDate"
                );
                break;
            case TYPE_REPORT_3:
                listHeader = renderExcelHeaderInvoiceDocuments();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_3_DETAIL:
                listHeader = renderExcelHeaderInvoiceDocumentsDetail();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "documentNumber"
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
            case TYPE_REPORT_4_DETAIL:
                listHeader = renderExcelHeaderAgedTrialBalanceDetail();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_5:
                listHeader = renderExcelHeaderVendors();
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_6:
                listHeader = renderExcelHeaderVendorDetail();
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

        // STYLE MỚI CHO SỐ TIỀN: Căn phải + Định dạng số
        Map<String, Object> styleAlignRightNumber = new HashMap<>();
        styleAlignRightNumber.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleAlignRightNumber.put("isWrapText", false);
        styleAlignRightNumber.put("format", "#,##0");
        renderHeaderExcel.put("vendorCode", new ExcelHeaderDTO("Mã nhà cung cấp", styleAlignLeft));
        renderHeaderExcel.put("vendorName", new ExcelHeaderDTO("Tên nhà cung cấp", styleAlignLeft));
        renderHeaderExcel.put("document", new ExcelHeaderDTO("Chứng từ",
                List.of(
                        new ExcelHeaderChildDTO("documentNumber", "Số chứng từ", styleAlignLeft),
                        new ExcelHeaderChildDTO("postingDate", "Ngày tháng", styleAlignLeft)
                ),
                styleAlignLeft
        ));
        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("explain", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("accountCode", new ExcelHeaderDTO("Tài khoản", styleAlignLeft));
        renderHeaderExcel.put("offsetAccountCode", new ExcelHeaderDTO("Tài khoản đối ứng", styleAlignLeft));

        renderHeaderExcel.put("amount", new ExcelHeaderDTO(
                "Số tiền",
                List.of(
                        new ExcelHeaderChildDTO(
                                "debitAmount",
                                "Nợ",
                                Map.of(
                                        Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY,
                                        "format", "#,##0",
                                        "width", 20d
                                )
                        ),
                        new ExcelHeaderChildDTO(
                                "creditAmount",
                                "Có",
                                Map.of(
                                        Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY,
                                        "format", "#,##0",
                                        "width", 20d
                                )
                        )
                ),
                styleAlignRightNumber
        ));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_1_CURRENCY
     * Sổ chi tiết công nợ phải trả theo ngoại tệ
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

        renderHeaderExcel.put("vendorCode", new ExcelHeaderDTO("Mã nhà cung cấp", styleAlignLeft));
        renderHeaderExcel.put("vendorName", new ExcelHeaderDTO("Tên nhà cung cấp", styleAlignLeft));
        renderHeaderExcel.put("document", new ExcelHeaderDTO("Chứng từ",
                List.of(
                        new ExcelHeaderChildDTO("documentNumber", "Số chứng từ", styleAlignLeft),
                        new ExcelHeaderChildDTO("postingDate", "Ngày tháng", styleAlignLeft)
                ),
                styleAlignLeft
        ));
        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("explain", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("accountCode", new ExcelHeaderDTO("Tài khoản", styleAlignLeft));
        renderHeaderExcel.put("offsetAccountCode", new ExcelHeaderDTO("Tài khoản đối ứng", styleAlignLeft));
        renderHeaderExcel.put("currencyCode", new ExcelHeaderDTO("Loại tiền", styleAlignCenter));
        renderHeaderExcel.put("transactionAmount", new ExcelHeaderDTO(
                "Số tiền nguyên tệ",
                List.of(
                        new ExcelHeaderChildDTO("transactionDebitAmount", "Nợ", styleTransactionNumber),
                        new ExcelHeaderChildDTO("transactionCreditAmount", "Có", styleTransactionNumber)
                ),
                styleTransactionNumber
        ));
        renderHeaderExcel.put("amount", new ExcelHeaderDTO(
                "Số tiền quy đổi",
                List.of(
                        new ExcelHeaderChildDTO("debitAmount", "Nợ", styleAlignRightNumber),
                        new ExcelHeaderChildDTO("creditAmount", "Có", styleAlignRightNumber)
                ),
                styleAlignRightNumber
        ));
        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_2
     * Sổ chi tiết thanh toán với người bán
     */
    private List<ExcelHeader> renderExcelHeaderAccountPayablePayments() {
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

        renderHeaderExcel.put(
                "postingDate",
                new ExcelHeaderDTO("Ngày, tháng ghi sổ", styleAlignLeft)
        );

        renderHeaderExcel.put(
                "document",
                new ExcelHeaderDTO(
                        "Chứng từ",
                        List.of(
                                new ExcelHeaderChildDTO("documentNumber", "Số chứng từ", styleAlignLeft),
                                new ExcelHeaderChildDTO("documentDate", "Ngày tháng", styleAlignLeft)
                        ),
                        styleAlignLeft
                )
        );

        renderHeaderExcel.put("explain", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("offsetAccountCode", new ExcelHeaderDTO("Tài khoản đối ứng", styleAlignLeft));
        renderHeaderExcel.put("discountDueDate", new ExcelHeaderDTO("Thời hạn được chiết khấu", styleAlignLeft));

        renderHeaderExcel.put(
                "arise",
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

    private List<ExcelHeader> renderExcelHeaderAccountPayablePaymentsDetail() {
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

        renderHeaderExcel.put(
                "postingDate",
                new ExcelHeaderDTO("Ngày, tháng ghi sổ", styleAlignLeft)
        );

        renderHeaderExcel.put(
                "accountCode",
                new ExcelHeaderDTO("Tài khoản", styleAlignLeft)
        );

        renderHeaderExcel.put(
                "document",
                new ExcelHeaderDTO(
                        "Chứng từ",
                        List.of(
                                new ExcelHeaderChildDTO("documentNumber", "Số chứng từ", styleAlignLeft),
                                new ExcelHeaderChildDTO("documentDate", "Ngày tháng", styleAlignLeft)
                        ),
                        styleAlignLeft
                )
        );

        renderHeaderExcel.put("explain", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("offsetAccountCode", new ExcelHeaderDTO("Tài khoản đối ứng", styleAlignLeft));
        renderHeaderExcel.put("discountDueDate", new ExcelHeaderDTO("Thời hạn được chiết khấu", styleAlignLeft));

        renderHeaderExcel.put(
                "arise",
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

    /**
     * TYPE_REPORT_3
     * Bảng kê hóa đơn, chứng từ hàng hóa, dịch vụ mua vào gom theo loại thuế
     */
    private List<ExcelHeader> renderExcelHeaderInvoiceDocuments() {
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
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleTextWide));
        renderHeaderExcel.put("invoiceFormat", new ExcelHeaderDTO("Mẫu số hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("invoiceSign", new ExcelHeaderDTO("Ký hiệu hóa đơn", styleAlignLeft));
        renderHeaderExcel.put(
                "invoiceDoc",
                new ExcelHeaderDTO(
                        "Số hóa đơn, chứng từ mua vào",
                        List.of(
                                new ExcelHeaderChildDTO("invoiceNumber", "Số hóa đơn", styleAlignLeft),
                                new ExcelHeaderChildDTO("invoiceDate", "Ngày, tháng, năm lập hóa đơn", styleAlignLeft)
                        ),
                        styleAlignLeft
                )
        );
        renderHeaderExcel.put("salesPersonName", new ExcelHeaderDTO("Tên người bán", styleTextWide));
        renderHeaderExcel.put("address", new ExcelHeaderDTO("Địa chỉ người bán", styleTextWide));
        renderHeaderExcel.put("salesPersonTaxCode", new ExcelHeaderDTO("Mã số thuế người bán", styleAlignLeft));
        renderHeaderExcel.put("revenueNonTax", new ExcelHeaderDTO("Giá trị HHDV mua vào chưa có thuế", styleAlignRightNumber));
        renderHeaderExcel.put("taxRate", new ExcelHeaderDTO("Thuế suất", styleAlignLeft));
        renderHeaderExcel.put("gtgtHaveDeducted", new ExcelHeaderDTO("Thuế GTGT đủ điều kiện khấu trừ thuế", styleAlignRightNumber));
        renderHeaderExcel.put("totalAmount", new ExcelHeaderDTO("Tổng cộng", styleAlignRightNumber));
        renderHeaderExcel.put("noted", new ExcelHeaderDTO("Ghi chú", styleAlignLeft));
        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_3_detail
     * Bảng kê hóa đơn, chứng từ hàng hóa, dịch vụ mua vào danh sách chi tiết
     */
    private List<ExcelHeader> renderExcelHeaderInvoiceDocumentsDetail() {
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

        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleTextWide));
        renderHeaderExcel.put("invoiceFormat", new ExcelHeaderDTO("Mẫu số hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("invoiceSign", new ExcelHeaderDTO("Ký hiệu hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("taxCategoryName", new ExcelHeaderDTO("Loại thuế", styleTextWide));
        renderHeaderExcel.put(
                "invoiceDoc",
                new ExcelHeaderDTO(
                        "Số hóa đơn, chứng từ mua vào",
                        List.of(
                                new ExcelHeaderChildDTO("invoiceNumber", "Số hóa đơn", styleAlignLeft),
                                new ExcelHeaderChildDTO("invoiceDate", "Ngày, tháng, năm lập hóa đơn", styleAlignLeft)
                        ),
                        styleAlignLeft
                )
        );
        renderHeaderExcel.put("salesPersonName", new ExcelHeaderDTO("Tên người bán", styleTextWide));
        renderHeaderExcel.put("address", new ExcelHeaderDTO("Địa chỉ người bán", styleTextWide));
        renderHeaderExcel.put("salesPersonTaxCode", new ExcelHeaderDTO("Mã số thuế người bán", styleAlignLeft));
        renderHeaderExcel.put("revenueNonTax", new ExcelHeaderDTO("Giá trị HHDV mua vào chưa có thuế", styleAlignRightNumber));
        renderHeaderExcel.put("taxRate", new ExcelHeaderDTO("Thuế suất", styleAlignLeft));
        renderHeaderExcel.put("gtgtHaveDeducted", new ExcelHeaderDTO("Thuế GTGT đủ điều kiện khấu trừ thuế", styleAlignRightNumber));
        renderHeaderExcel.put("totalAmount", new ExcelHeaderDTO("Tổng tiền", styleAlignRightNumber));
        renderHeaderExcel.put("noted", new ExcelHeaderDTO("Ghi chú", styleAlignLeft));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_4
     * Sổ chi tiết công nợ phải trả gom nhóm theo nhà cung cấp
     */
    private List<ExcelHeader> renderExcelHeaderAgedTrialBalance() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();
        Map<String, Object> styleAlignLeft = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY
        );
        Map<String, Object> styleAlignRightNumber = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY,
                "format", "#,##0",
                "isWrapText", false,
                "width", 10d
        );
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Số hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("totalDebitAmount", new ExcelHeaderDTO("Tổng nợ", styleAlignRightNumber));
        renderHeaderExcel.put("nonDueAmount", new ExcelHeaderDTO("Nợ trong hạn", styleAlignRightNumber));
        renderHeaderExcel.put("inDueDate", new ExcelHeaderDTO("Ngày đến hạn", styleAlignLeft));
        renderHeaderExcel.put("dueAmount", new ExcelHeaderDTO("Nợ đến hạn", styleAlignRightNumber));
        renderHeaderExcel.put("debitOverdue",
                new ExcelHeaderDTO(
                        "Nợ quá hạn",
                        List.of(
                                new ExcelHeaderChildDTO("beforeDue1To30Amount", "1-30 ngày", styleAlignRightNumber),
                                new ExcelHeaderChildDTO("beforeDue31To60Amount", "31-60 ngày", styleAlignRightNumber),
                                new ExcelHeaderChildDTO("beforeDueOver60Amount", ">= 60 ngày", styleAlignRightNumber),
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
     * TYPE_REPORT_4_DETAIL
     * Sổ chi tiết công nợ phải trả dạng chi tiết
     */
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
                "width", 10d
        );
        renderHeaderExcel.put("stt", new ExcelHeaderDTO("STT", styleStt));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Số hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("vendorCode", new ExcelHeaderDTO("Nhà cung cấp", styleAlignLeft));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("totalDebitAmount", new ExcelHeaderDTO("Tổng nợ", styleAlignRightNumber));
        renderHeaderExcel.put("nonDueAmount", new ExcelHeaderDTO("Nợ trong hạn", styleAlignRightNumber));
        renderHeaderExcel.put("inDueDate", new ExcelHeaderDTO("Ngày đến hạn", styleAlignLeft));
        renderHeaderExcel.put("dueAmount", new ExcelHeaderDTO("Nợ đến hạn", styleAlignRightNumber));
        renderHeaderExcel.put("debitOverdue",
                new ExcelHeaderDTO(
                        "Nợ quá hạn",
                        List.of(
                                new ExcelHeaderChildDTO("beforeDue1To30Amount", "1-30 ngày", styleAlignRightNumber),
                                new ExcelHeaderChildDTO("beforeDue31To60Amount", "31-60 ngày", styleAlignRightNumber),
                                new ExcelHeaderChildDTO("beforeDueOver60Amount", ">= 60 ngày", styleAlignRightNumber),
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
     * TYPE_REPORT_5
     * Danh sách nhà cung cấp
     */
    private List<ExcelHeader> renderExcelHeaderVendors() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        Map<String, Object> styleAlignLeft = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY
        );

        Map<String, Object> styleAlignRightNumber = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY,
                "format", "#,##0",
                "isWrapText", false,
                "width", 20d
        );

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("index", styleAlignLeft));
        renderHeaderExcel.put("vendorCode", new ExcelHeaderDTO("Mã nhà cung cấp", styleAlignLeft));
        renderHeaderExcel.put("taxCode", new ExcelHeaderDTO("Mã số thuế", styleAlignLeft));
        renderHeaderExcel.put("vendorName", new ExcelHeaderDTO("Tên nhà cung cấp", styleAlignLeft));
        renderHeaderExcel.put("address1", new ExcelHeaderDTO("Địa chỉ", styleAlignLeft));
        renderHeaderExcel.put("contactName", new ExcelHeaderDTO("Người liên hệ", styleAlignLeft));
        renderHeaderExcel.put("contactPhone", new ExcelHeaderDTO("Điện thoại", styleAlignLeft));
        renderHeaderExcel.put("contactEmail", new ExcelHeaderDTO("Email", styleAlignLeft));

        renderHeaderExcel.put("downPayment",
                new ExcelHeaderDTO("Trả trước nhà cung cấp", styleAlignRightNumber));

        renderHeaderExcel.put("dept",
                new ExcelHeaderDTO("Phải trả nhà cung cấp", styleAlignRightNumber));

        renderHeaderExcel.put("deptRemain",
                new ExcelHeaderDTO("Công nợ còn lại", styleAlignRightNumber));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_6
     * Danh sách nhà cung cấp chi tiết
     */
    private List<ExcelHeader> renderExcelHeaderVendorDetail() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        Map<String, Object> styleAlignLeft = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY
        );

        Map<String, Object> styleAlignRightNumber = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY,
                "format", "#,##0",
                "isWrapText", false,
                "width", 20d
        );

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("index", styleAlignLeft));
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

        renderHeaderExcel.put("prepaidAmount",
                new ExcelHeaderDTO("Trả trước nhà cung cấp", styleAlignRightNumber));

        renderHeaderExcel.put("totalPaymentAmount",
                new ExcelHeaderDTO("Phải trả nhà cung cấp", styleAlignRightNumber));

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
                "format", "#,##0",
                "isWrapText", false,
                "width", 20d
        );

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("index", styleAlignLeft));
        renderHeaderExcel.put("transStageName", new ExcelHeaderDTO("Trạng thái", styleAlignLeft));
        renderHeaderExcel.put("vendorName", new ExcelHeaderDTO("Tên nhà cung cấp", styleAlignLeft));
        renderHeaderExcel.put("transactionType", new ExcelHeaderDTO("Loại giao dịch", styleAlignLeft));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
        renderHeaderExcel.put("printFormatNumber", new ExcelHeaderDTO("Số chứng từ in", styleAlignLeft));
        renderHeaderExcel.put("cancelStatus", new ExcelHeaderDTO("Trạng thái hủy", styleAlignLeft));
        renderHeaderExcel.put("rootDocumentNumber", new ExcelHeaderDTO("Chứng từ hủy", styleAlignLeft));
        renderHeaderExcel.put("docDate", new ExcelHeaderDTO("Ngày chứng từ", styleAlignLeft));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày hạch toán", styleAlignLeft));
        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Số hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));

        renderHeaderExcel.put("prepaidAmount",
                new ExcelHeaderDTO("Trả trước nhà cung cấp", styleAlignRightNumber));

        renderHeaderExcel.put("totalPaymentAmount",
                new ExcelHeaderDTO("Phải trả nhà cung cấp", styleAlignRightNumber));

        renderHeaderExcel.put("termName", new ExcelHeaderDTO("Điều khoản thanh toán", styleAlignLeft));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    private APReportRequest convertJsonToRequest(String jsonData) {
        APReportRequest reportRequest;
        try {
            ObjectMapper objectMapper = new ObjectMapper();
            jsonData = jsonData.replace("\n", StringUtils.EMPTY).replace(" ", StringUtils.EMPTY);
            reportRequest = objectMapper.readValue(jsonData, APReportRequest.class);
        } catch (Exception e) {
            LOGGER.error(e.getMessage());
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.error_convert_json);
        }

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_file);
        }

        return reportRequest;
    }

    private ApTransHeaderFilterReq convertJsonToRequest2(String jsonData) {
        ApTransHeaderFilterReq request;
        try {
            jsonData = jsonData.replace("\n", StringUtils.EMPTY).replace(" ", StringUtils.EMPTY);
            request = objectMapper.readValue(jsonData, ApTransHeaderFilterReq.class);
        } catch (Exception e) {
            LOGGER.error(e.getMessage());
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.error_convert_json);
        }

        if (ObjectUtils.isEmpty(request.getExportType()) || request.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_file);
        }

        return request;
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


    /**
     * Header Sổ chi tiết công nợ phải trả theo mặt hàng (16 cột)
     */
    private List<ExcelHeader> renderExcelHeaderPurchasePayableItemDetail() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        Map<String, Object> styleAlignLeft = Map.of(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);
        Map<String, Object> styleAlignCenter = Map.of(Constants.ALIGN_KEY, Constants.ALIGN_CENTER_KEY);
        Map<String, Object> styleAlignRightNumber = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY,
                "isWrapText", false,
                "format", "#,##0",
                "width", 18d
        );

        renderHeaderExcel.put("vendorCode", new ExcelHeaderDTO("Mã KH/NCC", styleAlignLeft));
        renderHeaderExcel.put("vendorName", new ExcelHeaderDTO("Tên KH/NCC", styleAlignLeft));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày HT", styleAlignCenter));
        renderHeaderExcel.put("docDate", new ExcelHeaderDTO("Ngày CT", styleAlignCenter));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số Chứng từ", styleAlignLeft));
        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Số HĐ GTGT", styleAlignLeft));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("accountCode", new ExcelHeaderDTO("Tài khoản", styleAlignCenter));
        renderHeaderExcel.put("offsetAccountCode", new ExcelHeaderDTO("TK đối ứng", styleAlignCenter));
        renderHeaderExcel.put("unit", new ExcelHeaderDTO("ĐVT", styleAlignCenter));
        renderHeaderExcel.put("quantity", new ExcelHeaderDTO("Số lượng", styleAlignRightNumber));
        renderHeaderExcel.put("unitPrice", new ExcelHeaderDTO("Đơn giá", styleAlignRightNumber));
        renderHeaderExcel.put("payableAmount", new ExcelHeaderDTO("Số phải trả", styleAlignRightNumber));
        renderHeaderExcel.put("discountAmount", new ExcelHeaderDTO("CK / Giảm trừ", styleAlignRightNumber));
        renderHeaderExcel.put("paidAmount", new ExcelHeaderDTO("Số đã trả", styleAlignRightNumber));
        renderHeaderExcel.put("balance", new ExcelHeaderDTO("Số dư", styleAlignRightNumber));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

}
