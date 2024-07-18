package com.xdp.erp.accounting.service.export;

import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.dto.AccountBalanceDTO;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.request.export.GLReportRequest;
import com.xdp.erp.accounting.service.AccountBalanceService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;
import com.xdp.lib.exceptions.BusinessException;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@Log4j2
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class GLAccountBalanceService {

    static Logger LOGGER = LoggerFactory.getLogger(GLAccountBalanceService.class);

    AccountBalanceService accountBalanceService;

    /**
     * Báo cáo số dư tài khoản
     */
    public ResponseEntity<?> exportDataReportAccountBalance(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        GLReportRequest reportRequest = convertJsonToDTO(jsonData);

        List<AccountBalanceDTO> reportDTOs = accountBalanceService.getDataAccountBalance(
                cid, uid,
                reportRequest.getFromDate(),
                reportRequest.getToDate(),
                reportRequest.getSobId()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        // Sap xep theo thu tu So truoc Chu sau, theo dinh dang tang dan
        CommonUtils.sortListByField(reportDTOs, AccountBalanceDTO::getAccountCode, true);

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        AtomicReference<Double> lengthAccountName = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthTransactionDrAmount = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthTransactionCrAmount = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthOpeningBalanceCredit = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthOpeningBalanceDebit = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthClosingBalanceDebit = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthClosingBalanceCredit = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);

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

                    rowData.put("transactionDrAmount", valueTransactionDrAmount);
                    rowData.put("transactionCrAmount", valueTransactionCrAmount);

                    if (ObjectUtils.isNotEmpty(dto.getObType())) {
                        switch (dto.getObType()) {
                            case 0:
                                rowData.put("openingBalanceDebit", BigDecimal.ZERO);
                                rowData.put("openingBalanceCredit", BigDecimal.ZERO);
                                break;
                            case 1:
                                rowData.put("openingBalanceDebit", valueOpeningBalance);
                                rowData.put("openingBalanceCredit", BigDecimal.ZERO);
                                lengthOpeningBalanceDebit.updateAndGet(v -> Math.max(v, valueOpeningBalance.length()));
                                break;
                            case 2:
                                rowData.put("openingBalanceDebit", BigDecimal.ZERO);
                                rowData.put("openingBalanceCredit", valueOpeningBalance);
                                lengthOpeningBalanceCredit.updateAndGet(v -> Math.max(v, valueOpeningBalance.length()));
                                break;
                            default:
                                break;
                        }
                    } else {
                        rowData.put("openingBalanceDebit", BigDecimal.ZERO);
                        rowData.put("openingBalanceCredit", BigDecimal.ZERO);
                    }

                    if (ObjectUtils.isNotEmpty(dto.getCbType())) {
                        switch (dto.getCbType()) {
                            case 0:
                                rowData.put("closingBalanceDebit", 0);
                                rowData.put("closingBalanceCredit", 0);
                                break;
                            case 1:
                                rowData.put("closingBalanceDebit", valueClosingBalance);
                                rowData.put("closingBalanceCredit", 0);
                                lengthClosingBalanceDebit.updateAndGet(v -> Math.max(v, valueClosingBalance.length()));
                                break;
                            case 2:
                                rowData.put("closingBalanceDebit", 0);
                                rowData.put("closingBalanceCredit", valueClosingBalance);
                                lengthClosingBalanceCredit.updateAndGet(v -> Math.max(v, valueClosingBalance.length()));
                                break;
                            default:
                                break;
                        }
                    } else {
                        rowData.put("closingBalanceDebit", BigDecimal.ZERO);
                        rowData.put("closingBalanceCredit", BigDecimal.ZERO);
                    }

                    ExcelRow excelRow = new ExcelRow();
                    excelRow.setStyle(styleAlignLeft);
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

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    private List<ExcelHeader> renderExcelHeaderReportAccountBalance(Map<String, Object> styleWidthRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        // Custom style align phai
        Map<String, Object> styleWidthAlignRight = new HashMap<>();
        styleWidthAlignRight.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleWidthAlignRight.put("widthRow", styleWidthRow);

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

    private GLReportRequest convertJsonToDTO(String jsonData) {
        GLReportRequest reportRequest = ExcelUtils.convertJsonToDTO(jsonData, GLReportRequest.class);

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException("common.export.not_found.file");
        }

        return reportRequest;
    }

}
