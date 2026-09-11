package com.xdp.erp.accounting.service.export;

import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.dto.AccountBalanceDTO;
import com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO;
import com.xdp.erp.accounting.dto.reportDetailAccount.ReportDetailAccountDTO;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.request.export.GLReportRequest;
import com.xdp.erp.accounting.service.AccountBalanceService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.service.ReportDetailAccountService;
import com.xdp.erp.accounting.utils.CommonDataUtils;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelRowDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelStyleDTO;
import com.xdp.erp.accounting.utils.export_helper.FileServiceHelp;
import com.xdp.md.sdk.dto.UnitDTO;import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*; 
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.FormatMoney.formatValue;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class GLAccountBalanceService {

//    static Logger LOGGER = LoggerFactory.getLogger(GLAccountBalanceService.class);

    AccountBalanceService accountBalanceService;
    ReportDetailAccountService reportDetailAccountService;

    private final ErpMdModuleService erpMdModuleService;
    final FileServiceHelp fileService;
    static final String ACCOUNT_BALANCE = "file_print/1_baocaosodutaikhoan.xlsx";
    static final String ACCOUNT_BALANCE_NAME = "Báo cáo số dư tài khoản";


    /**
     * Báo cáo số dư tài khoản
     */
    public ResponseEntity<?> exportDataReportAccountBalance(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        GLReportRequest reportRequest = convertJsonToDTO(jsonData);
        Instant toDate = reportRequest.getToDate();
        if (toDate != null) {
            reportRequest.setToDate(DateTimeUtils.getEndOfDate(toDate));
        }
        List<AccountBalanceDTO> reportDTOs = accountBalanceService.getDataAccountBalance(
                cid, uid,
                reportRequest.getFromDate(),
                reportRequest.getToDate(),
                reportRequest.getSobId(),
                reportRequest.getSearch(),
                reportRequest.getLevel()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        // Sap xep theo cay phan cap tai khoan (cha truoc, con sau theo level); fallback ve accountCode neu khong co du lieu level
        reportDTOs = sortAccountBalanceByLevel(reportDTOs);

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        Map<String, Object> styleAlignLeftAndBold = new LinkedHashMap<>();
        styleAlignLeftAndBold.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);
        styleAlignLeftAndBold.put(Constants.FONT_STYLE_KEY, Constants.BOLD_STYLE_KEY);

        AtomicReference<Double> lengthAccountName = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthTransactionDrAmount = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthTransactionCrAmount = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthOpeningBalanceCredit = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthOpeningBalanceDebit = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthClosingBalanceDebit = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthClosingBalanceCredit = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);

        List<ExcelRowDTO> excelRowDTOs = List.of(
                new ExcelRowDTO("accountCode", new ExcelStyleDTO(Constants.ALIGN_LEFT_KEY, 0)),
                new ExcelRowDTO("accountName", new ExcelStyleDTO(Constants.ALIGN_LEFT_KEY, 0)),
                new ExcelRowDTO("transactionDrAmount", new ExcelStyleDTO(Constants.ALIGN_RIGHT_KEY, 0)),
                new ExcelRowDTO("transactionCrAmount", new ExcelStyleDTO(Constants.ALIGN_RIGHT_KEY, 0)),
                new ExcelRowDTO("openingBalanceDebit", new ExcelStyleDTO(Constants.ALIGN_RIGHT_KEY, 0)),
                new ExcelRowDTO("openingBalanceCredit", new ExcelStyleDTO(Constants.ALIGN_RIGHT_KEY, 0)),
                new ExcelRowDTO("closingBalanceDebit", new ExcelStyleDTO(Constants.ALIGN_RIGHT_KEY, 0)),
                new ExcelRowDTO("closingBalanceCredit", new ExcelStyleDTO(Constants.ALIGN_RIGHT_KEY, 0))

        );

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = reportDTOs
                .stream()
                .map(dto -> {
                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("accountCode", dto.getAccountCode());
                    rowData.put("accountName", dto.getAccountName());
                    lengthAccountName.updateAndGet(v -> Math.max(v, dto.getAccountName().length()));

                    BigDecimal transactionDrAmount = ObjectUtils.isNotEmpty(dto.getTransactionDrAmount())
                            ? dto.getTransactionDrAmount() //.abs()
                            : BigDecimal.ZERO;
                    String valueTransactionDrAmount = CommonUtils.formatAmount(transactionDrAmount);
                    lengthTransactionDrAmount.updateAndGet(v -> Math.max(v, valueTransactionDrAmount.length()));

                    BigDecimal transactionCrAmount = ObjectUtils.isNotEmpty(dto.getTransactionCrAmount())
                            ? dto.getTransactionCrAmount() //.abs()
                            : BigDecimal.ZERO;
                    String valueTransactionCrAmount = CommonUtils.formatAmount(transactionCrAmount);
                    lengthTransactionCrAmount.updateAndGet(v -> Math.max(v, valueTransactionCrAmount.length()));

                    BigDecimal openingBalance = ObjectUtils.isNotEmpty(dto.getOpeningBalance())
                            ? dto.getOpeningBalance().abs()
                            : BigDecimal.ZERO;
                    String valueOpeningBalance = CommonUtils.formatAmount(openingBalance);

                    BigDecimal closingBalance = ObjectUtils.isNotEmpty(dto.getClosingBalance())
                            ? dto.getClosingBalance().abs()
                            : BigDecimal.ZERO;
                    String valueClosingBalance = CommonUtils.formatAmount(closingBalance);

                    rowData.put("transactionCrAmount", ExcelUtils.shouldDisplayBlank(transactionCrAmount) ? null : transactionCrAmount);
                    rowData.put("transactionDrAmount", ExcelUtils.shouldDisplayBlank(transactionDrAmount) ? null : transactionDrAmount);

                    if (ObjectUtils.isNotEmpty(dto.getObType())) {
                        switch (dto.getObType()) {
                            case 0:
                                rowData.put("openingBalanceDebit", formatValue(BigDecimal.ZERO));
                                rowData.put("openingBalanceCredit", formatValue(BigDecimal.ZERO));
                                break;
                            case 1:
                                rowData.put("openingBalanceDebit", ExcelUtils.shouldDisplayBlank(openingBalance) ? null : openingBalance);
                                rowData.put("openingBalanceCredit", formatValue(BigDecimal.ZERO));
                                lengthOpeningBalanceDebit.updateAndGet(v -> Math.max(v, valueOpeningBalance.length()));
                                break;
                            case 2:
                                rowData.put("openingBalanceDebit", formatValue(BigDecimal.ZERO));
                                rowData.put("openingBalanceCredit", ExcelUtils.shouldDisplayBlank(openingBalance) ? null : openingBalance);
                                lengthOpeningBalanceCredit.updateAndGet(v -> Math.max(v, valueOpeningBalance.length()));
                                break;
                            default:
                                break;
                        }
                    } else {
                        rowData.put("openingBalanceDebit", formatValue(BigDecimal.ZERO));
                        rowData.put("openingBalanceCredit", formatValue(BigDecimal.ZERO));
                    }

                    if (ObjectUtils.isNotEmpty(dto.getCbType())) {
                        switch (dto.getCbType()) {
                            case 0:
                                rowData.put("closingBalanceDebit", formatValue(BigDecimal.ZERO));
                                rowData.put("closingBalanceCredit", formatValue(BigDecimal.ZERO));
                                break;
                            case 1:
                                rowData.put("closingBalanceDebit", ExcelUtils.shouldDisplayBlank(closingBalance) ? null : closingBalance);
                                rowData.put("closingBalanceCredit", formatValue(BigDecimal.ZERO));
                                lengthClosingBalanceDebit.updateAndGet(v -> Math.max(v, valueClosingBalance.length()));
                                break;
                            case 2:
                                rowData.put("closingBalanceDebit", formatValue(BigDecimal.ZERO));
                                rowData.put("closingBalanceCredit", ExcelUtils.shouldDisplayBlank(closingBalance) ? null : closingBalance);
                                lengthClosingBalanceCredit.updateAndGet(v -> Math.max(v, valueClosingBalance.length()));
                                break;
                            default:
                                break;
                        }
                    } else {
                        rowData.put("closingBalanceDebit", formatValue(BigDecimal.ZERO));
                        rowData.put("closingBalanceCredit", formatValue(BigDecimal.ZERO));
                    }

                    List<String> fontStyles = new ArrayList<>();
                    if (dto.getLevel() != null && dto.getLevel() == 1) {
                        fontStyles.add(Constants.BOLD_STYLE_KEY);
                    }
                    Map<String, Object> styleCustomMap = ExcelUtils.customFontStyles(fontStyles, excelRowDTOs);

                    ExcelRow excelRow = new ExcelRow();
                    excelRow.setStyle(styleCustomMap);

                    excelRow.setData(rowData);

                    return excelRow;
                })
                .collect(Collectors.toList());

        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("accountName", lengthAccountName.get());
        styleWidthRow.put("transactionDrAmount", lengthTransactionDrAmount.get());
        styleWidthRow.put("transactionCrAmount", lengthTransactionCrAmount.get());
        styleWidthRow.put("openingBalanceCredit", lengthOpeningBalanceCredit.get());
        styleWidthRow.put("openingBalanceDebit", lengthOpeningBalanceDebit.get());
        styleWidthRow.put("closingBalanceDebit", lengthClosingBalanceDebit.get());
        styleWidthRow.put("closingBalanceCredit", lengthClosingBalanceCredit.get());

        List<ExcelHeader> excelHeaders = renderExcelHeaderReportAccountBalance(styleWidthRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        String companyName = "", companyAddress = "", currencyName = "";

        Map<String, Object> companyCodeDTO = erpMdModuleService.getCompanyById(cid, uid);

        if (companyCodeDTO != null) {
//            CurrencyDTO currencyDTO = erpMdModuleService.findCurrencyDTOById(cid, uid, (Long) companyCodeDTO.get("localCurrencyId"));
            UnitDTO unitDTO = erpMdModuleService.getUnitById(cid, uid, (Long) companyCodeDTO.get("localCurrencyId"));
            companyName = (companyCodeDTO.get("companyName") == null) ? "" : (String) companyCodeDTO.get("companyName");
            companyAddress = (companyCodeDTO.get("address") == null) ? "" : (String) companyCodeDTO.get("address");
            currencyName = unitDTO.getName();

        }

        listDataFieldsTemplate.put("companyName", companyName);
        listDataFieldsTemplate.put("companyAddress", companyAddress);
        listDataFieldsTemplate.put("localCurrency", currencyName);
        listDataFieldsTemplate.put("reportName", ConstantsAccounting.getLocalisedText("acc-balance-report").toUpperCase());
        LocalDate today = LocalDate.now(); // Hoặc ngày bạn muốn dùng
        String formattedDate = String.format("Ngày %02d tháng %02d năm %d",
                today.getDayOfMonth(), today.getMonthValue(), today.getYear());
        listDataFieldsTemplate.put("createDate", formattedDate);
        listDataFieldsTemplate.put("fromDate", DateTimeUtils.convertDateToString(reportRequest.getFromDate(), DateTimeUtils.FORMAT_4));
        listDataFieldsTemplate.put("toDate", DateTimeUtils.convertDateToString(reportRequest.getToDate(), DateTimeUtils.FORMAT_4));
        MultipartFile templateFile = fileService.getMultipartFile(null , ACCOUNT_BALANCE);
        return ExcelUtils.processExportData(templateFile, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }


    /**
     * Báo cáo số dư tài khoản chi tiết
     */
    public ResponseEntity<?> exportDataReportAccountBalanceDetail(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        GLReportRequest reportRequest = convertJsonToDTO(jsonData);

        ReportDetailAccountDTO reportDetailDTO = reportDetailAccountService.reportDetailAccount(
                cid, uid,
                reportRequest.getFromDate(),
                reportRequest.getToDate(),
                reportRequest.getAccountId(),
                reportRequest.getAccountIdOffset(),
                reportRequest.getSearch()
        );

        List<DetailAccountDTO> reportDTOs = reportDetailDTO.getDetailAccountDTOs();

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        // Lay du lieu Tai khoan Map theo ID
        Map<Long, ErpAccountDTO> accountDTOByMap = CommonDataUtils.getAccountDTOByMap(cid, uid);

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        AtomicReference<Double> lengthDebitAmount = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthCreditAmount = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthOutstandingBalance = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthRedundantBalance = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);

        List<ExcelRow> excelRows = new ArrayList<>();

        Map<String, Object> styleFontLeft = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY,
                Constants.FONT_STYLE_KEY, List.of("B") // B, U, I
        );
        Map<String, Object> styleFontRight = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY,
                Constants.FONT_STYLE_KEY, List.of("B") // B, U, I
        );

        // Map<String, Object> mapRow = new LinkedHashMap<>();
        // Map<String, Object> mapStyle = new LinkedHashMap<>();

        // Thêm dòng Số dư đầu kỳ
        addBalanceRow(
                excelRows,
                lengthOutstandingBalance,
                lengthRedundantBalance,
                "Số dư đầu kỳ",
                reportDetailDTO.getPtdOpenAmount(),
                "outstandingBalance",
                "redundantBalance",
                styleFontLeft,
                styleFontRight
        );

        // Thêm dòng Cộng số phát sinh
        addBalanceRow(
                excelRows,
                lengthDebitAmount,
                lengthCreditAmount,
                "Cộng số phát sinh",
                reportDetailDTO.getTotalDebitAmount(),
                reportDetailDTO.getTotalCreditAmount(),
                "debitAmount",
                "creditAmount",
                styleFontLeft,
                styleFontRight
        );

        // Thêm dòng Số dư cuối kỳ
        addBalanceRow(
                excelRows,
                lengthOutstandingBalance,
                lengthRedundantBalance,
                "Số dư cuối kỳ",
                reportDetailDTO.getPtdEndAmount(),
                "outstandingBalance",
                "redundantBalance",
                styleFontLeft,
                styleFontRight
        );

        /*
        // Xử lý dòng đầu tiên ---> Số dư đầu kì
        BigDecimal ptdOpenAmount = ObjectUtils.isNotEmpty(reportDetailDTO.getPtdOpenAmount())
                ? reportDetailDTO.getPtdOpenAmount()
                : BigDecimal.ZERO;
        String valuePtdOpenAmount;

        if (ptdOpenAmount.doubleValue() > 0) {
            valuePtdOpenAmount = CommonUtils.formatAmount(ptdOpenAmount);
        } else if (ptdOpenAmount.doubleValue() < 0) {
            valuePtdOpenAmount = CommonUtils.formatAmount(ptdOpenAmount.abs());
        } else {
            valuePtdOpenAmount = StringUtils.EMPTY;
        }
        lengthOutstandingBalance.updateAndGet(v -> Math.max(v, valuePtdOpenAmount.length()));

        mapRow.put("description", "Số dư đầu kỳ");
        mapRow.put("outstandingBalance", valuePtdOpenAmount);

        mapStyle.put("description", styleFontLeft);
        mapStyle.put("outstandingBalance", styleFontRight);

        ExcelRow excelRow = new ExcelRow();
        excelRow.setStyle(mapStyle);
        excelRow.setData(mapRow);
        excelRows.add(excelRow);
        // Kết thúc ---> Xử lý dòng đầu tiên ---> Số dư đầu kì

        // Xử lý dòng giữa ---> Cộng số phát sinh
        BigDecimal totalDebitAmount = ObjectUtils.isNotEmpty(reportDetailDTO.getTotalDebitAmount())
                ? reportDetailDTO.getTotalDebitAmount().abs()
                : BigDecimal.ZERO;
        String valueTotalDebitAmount = totalDebitAmount.doubleValue() != 0
                ? CommonUtils.formatAmount(totalDebitAmount)
                : StringUtils.EMPTY;
        lengthDebitAmount.updateAndGet(v -> Math.max(v, valueTotalDebitAmount.length()));

        BigDecimal totalCreditAmount = ObjectUtils.isNotEmpty(reportDetailDTO.getTotalCreditAmount())
                ? reportDetailDTO.getTotalCreditAmount().abs()
                : BigDecimal.ZERO;
        String valueTotalCreditAmount = totalCreditAmount.doubleValue() != 0
                ? CommonUtils.formatAmount(totalCreditAmount)
                : StringUtils.EMPTY;
        lengthCreditAmount.updateAndGet(v -> Math.max(v, valueTotalCreditAmount.length()));

        mapRow = new LinkedHashMap<>();
        mapRow.put("description", "Cộng số phát sinh");
        mapRow.put("debitAmount", valueTotalDebitAmount);
        mapRow.put("creditAmount", valueTotalCreditAmount);

        mapStyle = new LinkedHashMap<>();
        mapStyle.put("description", styleFontLeft);
        mapStyle.put("debitAmount", styleFontRight);
        mapStyle.put("creditAmount", styleFontRight);

        excelRow = new ExcelRow();
        excelRow.setStyle(mapStyle);
        excelRow.setData(mapRow);
        excelRows.add(excelRow);
        // Kết thúc ---> Xử lý dòng giữa ---> Cộng số phát sinh

        // Xử lý dòng cuối ---> Số dư cuối kì
        BigDecimal ptdEndAmount = ObjectUtils.isNotEmpty(reportDetailDTO.getPtdEndAmount())
                ? reportDetailDTO.getPtdEndAmount()
                : BigDecimal.ZERO;
        String valuePtdEndAmount;

        if (ptdEndAmount.doubleValue() > 0) {
            valuePtdEndAmount = CommonUtils.formatAmount(ptdEndAmount);
        } else if (ptdEndAmount.doubleValue() < 0) {
            valuePtdEndAmount = CommonUtils.formatAmount(ptdEndAmount.abs());
        } else {
            valuePtdEndAmount = StringUtils.EMPTY;
        }
        lengthRedundantBalance.updateAndGet(v -> Math.max(v, valuePtdEndAmount.length()));

        mapRow = new LinkedHashMap<>();
        mapRow.put("description", "Số dư cuối kì");
        mapRow.put("redundantBalance", valuePtdEndAmount);

        mapStyle = new LinkedHashMap<>();
        mapStyle.put("description", styleFontLeft);
        mapStyle.put("redundantBalance", styleFontRight);

        excelRow = new ExcelRow();
        excelRow.setStyle(mapStyle);
        excelRow.setData(mapRow);
        excelRows.add(excelRow);
        // Kết thúc ---> Xử lý dòng cuối ---> Số dư cuối kì
        */

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> childExcelRows = reportDTOs
                .stream()
                .map(dto -> {
                    ErpAccountDTO accountDTO = accountDTOByMap.getOrDefault(dto.getOffsetAccountId(), null);

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("docDate", ExcelUtils.getDateString(dto.getDocDate()));
                    rowData.put("postingDate", ExcelUtils.getDateString(dto.getPostingDate()));
                    rowData.put("documentNumber", dto.getDocumentNumber());
                    rowData.put("description", dto.getDescription());
                    rowData.put("offsetAccountCode", ObjectUtils.isNotEmpty(accountDTO)
                            ? accountDTO.getAccountCode()
                            : StringUtils.EMPTY);

                    if (ObjectUtils.isNotEmpty(dto.getPostingType())) {
                        BigDecimal creditAmount;
                        BigDecimal debitAmount = switch (dto.getPostingType()) {
                            case 1, 2 -> {
                                creditAmount = ObjectUtils.isNotEmpty(dto.getCreditAmount())
                                        ? dto.getCreditAmount().abs()
                                        : BigDecimal.ZERO;
                                yield ObjectUtils.isNotEmpty(dto.getDebitAmount())
                                        ? dto.getDebitAmount()
                                        : BigDecimal.ZERO;
                            }
                            case 3 -> {
                                creditAmount = ObjectUtils.isNotEmpty(dto.getCreditAmount())
                                        ? dto.getCreditAmount().negate()
                                        : BigDecimal.ZERO;
                                yield ObjectUtils.isNotEmpty(dto.getDebitAmount())
                                        ? dto.getDebitAmount()
                                        : BigDecimal.ZERO;
                            }
                            default -> {
                                creditAmount = BigDecimal.ZERO;
                                yield BigDecimal.ZERO;
                            }
                        };

                        String valueCreditAmount = creditAmount.doubleValue() != 0 ? CommonUtils.formatAmount(creditAmount) : StringUtils.EMPTY;
                        String valueDebitAmount = debitAmount.doubleValue() != 0 ? CommonUtils.formatAmount(debitAmount) : StringUtils.EMPTY;

                        rowData.put("debitAmount", ObjectUtils.isNotEmpty(debitAmount) ? debitAmount : BigDecimal.ZERO);
                        rowData.put("creditAmount", ObjectUtils.isNotEmpty(creditAmount) ? creditAmount : BigDecimal.ZERO);

                        lengthDebitAmount.updateAndGet(v -> Math.max(v, valueDebitAmount.length()));
                        lengthCreditAmount.updateAndGet(v -> Math.max(v, valueCreditAmount.length()));
                    } else {
                        rowData.put("debitAmount", BigDecimal.ZERO);
                        rowData.put("creditAmount", BigDecimal.ZERO);
                    }

                    BigDecimal amountBalance = ObjectUtils.isNotEmpty(dto.getOutstandingBalance())
                            ? dto.getOutstandingBalance()
                            : BigDecimal.ZERO;
                    String valueBalance;

                    if (amountBalance.doubleValue() > 0) {
                        valueBalance = CommonUtils.formatAmount(amountBalance);
                        rowData.put("outstandingBalance", ObjectUtils.isNotEmpty(amountBalance) ? amountBalance.abs() : BigDecimal.ZERO);
                        lengthOutstandingBalance.updateAndGet(v -> Math.max(v, valueBalance.length()));
                    } else if (amountBalance.doubleValue() < 0) {
                        valueBalance = CommonUtils.formatAmount(amountBalance.abs());
                        rowData.put("redundantBalance", ObjectUtils.isNotEmpty(amountBalance) ? amountBalance.abs() : BigDecimal.ZERO);
                        lengthRedundantBalance.updateAndGet(v -> Math.max(v, valueBalance.length()));
                    } else {
                        rowData.put("outstandingBalance", BigDecimal.ZERO);
                        rowData.put("redundantBalance", BigDecimal.ZERO);
                    }

                    ExcelRow childExcelRow = new ExcelRow();
                    childExcelRow.setStyle(styleAlignLeft);
                    childExcelRow.setData(rowData);

                    return childExcelRow;
                })
                .toList();

        excelRows.addAll(1, childExcelRows);

        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("description", 40D);
        styleWidthRow.put("documentNumber", Constants.DEFAULT_COLUMN_WIDTH * 2);
        styleWidthRow.put("debitAmount", lengthDebitAmount.get());
        styleWidthRow.put("creditAmount", lengthCreditAmount.get());
        styleWidthRow.put("outstandingBalance", lengthOutstandingBalance.get());
        styleWidthRow.put("redundantBalance", lengthRedundantBalance.get());

        List<ExcelHeader> excelHeaders = renderExcelHeaderReportAccountBalanceDetail(styleWidthRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        String companyName = "", companyAddress = "", currencyName = "";

        Map<String, Object> companyCodeDTO = erpMdModuleService.getCompanyById(cid, uid);

        if (companyCodeDTO != null) {
//            CurrencyDTO currencyDTO = erpMdModuleService.findCurrencyDTOById(cid, uid, (Long) companyCodeDTO.get("localCurrencyId"));
            UnitDTO unitDTO = erpMdModuleService.getUnitById(cid, uid, (Long) companyCodeDTO.get("localCurrencyId"));            companyName = (companyCodeDTO.get("companyName") == null) ? "" : (String) companyCodeDTO.get("companyName");
            companyAddress = (companyCodeDTO.get("address") == null) ? "" : (String) companyCodeDTO.get("address");
            currencyName = unitDTO.getName();

        }

        ErpAccountDTO ErpAccountDTO = erpMdModuleService.getAccountById(uid, cid, reportRequest.getAccountId());

        String reportTitle = ConstantsAccounting.getLocalisedText("acc-balance-detail-rp").toUpperCase();
        LocalDate today = LocalDate.now();
        String formattedDate = String.format("Ngày %02d tháng %02d năm %d",
                today.getDayOfMonth(), today.getMonthValue(), today.getYear());

        String accountCodeAndName = "";
        if (ErpAccountDTO != null) {
            String accountCode = StringUtils.trimToEmpty(ErpAccountDTO.getAccountCode());
            String accountName = StringUtils.trimToEmpty(ErpAccountDTO.getAccountName());
            accountCodeAndName = StringUtils.isNotEmpty(accountCode)
                    ? accountCode + " - " + accountName
                    : accountName;
        }

        listDataFieldsTemplate.put("companyName", companyName);
        listDataFieldsTemplate.put("companyAddress", companyAddress);
        listDataFieldsTemplate.put("localCurrency", currencyName);
        listDataFieldsTemplate.put("account", accountCodeAndName);
        listDataFieldsTemplate.put("reportName", reportTitle);
        listDataFieldsTemplate.put("createDate", DateTimeUtils.getDateTimeNow());
        // Cac key duoi day danh rieng cho fallback dung Aspose khi FE khong gui kem file template
        // (ExcelUtils.createReportHeaderAspose / createReportFooter doc dung cac ten key nay)
        listDataFieldsTemplate.put("address", companyAddress);
        listDataFieldsTemplate.put("reportTitle", reportTitle);
        listDataFieldsTemplate.put("fromDate", DateTimeUtils.convertDateToString(reportRequest.getFromDate(), DateTimeUtils.FORMAT_4));
        listDataFieldsTemplate.put("toDate", DateTimeUtils.convertDateToString(reportRequest.getToDate(), DateTimeUtils.FORMAT_4));
        listDataFieldsTemplate.put("signDate", formattedDate);

        // Chi tu sinh tieu de + chan ky (Aspose) khi FE khong gui kem file template.
        // Neu FE co gui file, giu nguyen hanh vi cu (khong tu them chan ky, tranh lap voi
        // chan ky/tieu de da co san trong template).
        boolean noTemplate = file == null || file.isEmpty();
        return noTemplate
                ? ExcelUtils.processExportDataV2(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType())
                : ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());    }

    private List<ExcelHeader> renderExcelHeaderReportAccountBalance(Map<String, Object> styleWidthRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put(Constants.ALIGN_KEY, Constants.ALIGN_CENTER_KEY);
        styleAlignCenter.put("widthRow", styleWidthRow);

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);
        styleAlignLeft.put("widthRow", styleWidthRow);

        // Custom style align phai
        Map<String, Object> styleWidthAlignRight = new HashMap<>();
        styleWidthAlignRight.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleWidthAlignRight.put("widthRow", styleWidthRow);

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("STT", styleAlignCenter));
        renderHeaderExcel.put("accountCode", new ExcelHeaderDTO("Tài khoản", styleAlignLeft));
        renderHeaderExcel.put("accountName", new ExcelHeaderDTO("Tên tài khoản", styleAlignLeft));

        renderHeaderExcel.put("openingBalance", new ExcelHeaderDTO("Số dư đầu kỳ",
                List.of(
                        new ExcelHeaderChildDTO("openingBalanceDebit", "debit", styleWidthAlignRight),
                        new ExcelHeaderChildDTO("openingBalanceCredit", "credit", styleWidthAlignRight)
                ),
                styleAlignLeft
        ));

        renderHeaderExcel.put("inBalance", new ExcelHeaderDTO("Số phát sinh trong kỳ",
                List.of(
                        new ExcelHeaderChildDTO("transactionDrAmount", "debit", styleWidthAlignRight),
                        new ExcelHeaderChildDTO("transactionCrAmount", "credit", styleWidthAlignRight)
                ),
                styleAlignLeft
        ));

        renderHeaderExcel.put("closingBalance", new ExcelHeaderDTO("Số dư cuối kỳ",
                List.of(
                        new ExcelHeaderChildDTO("closingBalanceDebit", "debit", styleWidthAlignRight),
                        new ExcelHeaderChildDTO("closingBalanceCredit", "credit", styleWidthAlignRight)
                ),
                styleAlignLeft
        ));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    public static List<ExcelHeader> renderExcelHeaderReportAccountBalanceDetail(Map<String, Object> styleWidthRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        // Custom style align trai
        Map<String, Object> styleWidthAlignLeft = new HashMap<>();
        styleWidthAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);
        styleWidthAlignLeft.put("widthRow", styleWidthRow);

        // Custom style align phai
        Map<String, Object> styleWidthAlignRight = new HashMap<>();
        styleWidthAlignRight.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleWidthAlignRight.put("widthRow", styleWidthRow);

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("STT", styleAlignLeft));
        renderHeaderExcel.put("docDate", new ExcelHeaderDTO("Ngày ghi sổ", styleAlignLeft));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày chứng từ", styleAlignLeft));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleWidthAlignLeft));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Diễn giải", styleWidthAlignLeft));
        renderHeaderExcel.put("offsetAccountCode", new ExcelHeaderDTO("Tài khoản đối ứng", styleAlignLeft));
        renderHeaderExcel.put("debitAmount", new ExcelHeaderDTO("Phát sinh nợ", styleWidthAlignRight));
        renderHeaderExcel.put("creditAmount", new ExcelHeaderDTO("Phát sinh có", styleWidthAlignRight));
        renderHeaderExcel.put("outstandingBalance", new ExcelHeaderDTO("Số dư nợ", styleWidthAlignRight));
        renderHeaderExcel.put("redundantBalance", new ExcelHeaderDTO("Số dư có", styleWidthAlignRight));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    /**
     * Sap xep danh sach so du tai khoan theo cay phan cap (cha truoc, cac con sap theo accountCode sau),
     * duyet pre-order tu goc xuong. Neu du lieu khong co level/parentId (khong truyen level khi query),
     * fallback ve sap xep phang theo accountCode nhu truoc.
     */
    private List<AccountBalanceDTO> sortAccountBalanceByLevel(List<AccountBalanceDTO> reportDTOs) {
        boolean hasHierarchy = reportDTOs.stream().anyMatch(dto -> dto.getLevel() != null);
        if (!hasHierarchy) {
            CommonUtils.sortListByField(reportDTOs, AccountBalanceDTO::getAccountCode, true);
            return reportDTOs;
        }

        Comparator<AccountBalanceDTO> codeComparator = Comparator.comparing(AccountBalanceDTO::getAccountCode, (c1, c2) -> {
            boolean n1 = CommonUtils.isNumeric(c1);
            boolean n2 = CommonUtils.isNumeric(c2);
            if (n1 && n2) {
                return Long.compare(Long.parseLong(c1), Long.parseLong(c2));
            }
            return n1 ? -1 : (n2 ? 1 : c1.compareTo(c2));
        });

        Set<Long> ids = reportDTOs.stream().map(AccountBalanceDTO::getAccountId).collect(Collectors.toSet());

        Map<Long, List<AccountBalanceDTO>> childrenByParentId = reportDTOs.stream()
                .filter(dto -> dto.getParentId() != null && ids.contains(dto.getParentId()))
                .collect(Collectors.groupingBy(AccountBalanceDTO::getParentId));

        List<AccountBalanceDTO> roots = reportDTOs.stream()
                .filter(dto -> dto.getParentId() == null || !ids.contains(dto.getParentId()))
                .sorted(codeComparator)
                .collect(Collectors.toList());

        List<AccountBalanceDTO> sorted = new ArrayList<>();
        for (AccountBalanceDTO root : roots) {
            appendWithChildren(root, childrenByParentId, codeComparator, sorted);
        }
        return sorted;
    }

    private void appendWithChildren(
            AccountBalanceDTO node,
            Map<Long, List<AccountBalanceDTO>> childrenByParentId,
            Comparator<AccountBalanceDTO> codeComparator,
            List<AccountBalanceDTO> result
    ) {
        result.add(node);
        childrenByParentId.getOrDefault(node.getAccountId(), List.of())
                .stream()
                .sorted(codeComparator)
                .forEach(child -> appendWithChildren(child, childrenByParentId, codeComparator, result));
    }

    private GLReportRequest convertJsonToDTO(String jsonData) {
        GLReportRequest reportRequest = ExcelUtils.convertJsonToDTO(jsonData, GLReportRequest.class);

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_file);
        }

        return reportRequest;
    }

    public static void addBalanceRow(List<ExcelRow> excelRows,
                                     AtomicReference<Double> maxLength1,
                                     AtomicReference<Double> maxLength2,
                                     String description,
                                     BigDecimal value1, BigDecimal value2,
                                     String dataKey1, String dataKey2,
                                     Map<String, Object> styleKeyLeft, Map<String, Object> styleKeyRight) {
        BigDecimal formattedValue1 = (value1 != null) ? value1.abs() : BigDecimal.ZERO;
        BigDecimal formattedValue2 = (value2 != null) ? value2.abs() : BigDecimal.ZERO;

        BigDecimal formattedString1 = (formattedValue1.doubleValue() != 0) ? formattedValue1 : BigDecimal.ZERO;
        BigDecimal formattedString2 = (formattedValue2.doubleValue() != 0) ? formattedValue2 : BigDecimal.ZERO;

        maxLength1.updateAndGet(v -> Math.max(v, CommonUtils.formatAmount(formattedString1).length()));
        maxLength2.updateAndGet(v -> Math.max(v, CommonUtils.formatAmount(formattedString2).length()));

        Map<String, Object> mapRow = new LinkedHashMap<>();
        mapRow.put("description", description);
        mapRow.put(dataKey1, formattedString1);
        mapRow.put(dataKey2, formattedString2);

        Map<String, Object> mapStyle = new LinkedHashMap<>();
        mapStyle.put("description", styleKeyLeft);
        mapStyle.put(dataKey1, styleKeyRight);
        mapStyle.put(dataKey2, styleKeyRight);

        ExcelRow excelRow = new ExcelRow();
        excelRow.setStyle(mapStyle);
        excelRow.setData(mapRow);
        excelRows.add(excelRow);
    }

    public static void addBalanceRow(List<ExcelRow> excelRows,
                                     AtomicReference<Double> maxLengthRef1,
                                     AtomicReference<Double> maxLengthRef2,
                                     String description, BigDecimal amount, String dataKey1, String dataKey2,
                                     Map<String, Object> styleKeyLeft, Map<String, Object> styleKeyRight) {
        Map<String, Object> mapRow = new LinkedHashMap<>();
        Map<String, Object> mapStyle = new LinkedHashMap<>();

        BigDecimal formattedAmount = (amount != null) ? amount : BigDecimal.ZERO;
        String formattedValue;
        if (formattedAmount.doubleValue() > 0) {
            formattedValue = CommonUtils.formatAmount(formattedAmount);
            mapRow.put(dataKey1, formattedAmount);
            mapStyle.put(dataKey1, styleKeyRight);
        } else if (formattedAmount.doubleValue() < 0) {
            formattedValue = CommonUtils.formatAmount(formattedAmount.abs());
            mapRow.put(dataKey2, formattedAmount.abs());
            mapStyle.put(dataKey2, styleKeyRight);
        } else {
            formattedValue = StringUtils.EMPTY;
            mapRow.put(dataKey1, formattedValue);
            mapRow.put(dataKey2, formattedValue);
        }

        maxLengthRef1.updateAndGet(v -> Math.max(v, formattedValue.length()));
        maxLengthRef2.updateAndGet(v -> Math.max(v, formattedValue.length()));

        mapRow.put("description", description);
        mapStyle.put("description", styleKeyLeft);

        ExcelRow excelRow = new ExcelRow();
        excelRow.setStyle(mapStyle);
        excelRow.setData(mapRow);
        excelRows.add(excelRow);
    }

}

