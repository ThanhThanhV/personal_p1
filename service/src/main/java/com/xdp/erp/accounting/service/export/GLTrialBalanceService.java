package com.xdp.erp.accounting.service.export;

import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.dto.trialBalance.AccountTrialBalanceDTO;
import com.xdp.erp.accounting.dto.trialBalance.TrialBalanceDTO;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.request.export.GLReportRequest;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.service.TrialBalanceService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelRowDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelStyleDTO;
import com.xdp.md.sdk.dto.erp.*;

import com.xdp.md.sdk.dto.UnitDTO;import com.xdp.lib.exceptions.BusinessException;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.*; 
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class GLTrialBalanceService {

    static Logger LOGGER = LoggerFactory.getLogger(GLTrialBalanceService.class);

    private final ErpMdModuleService erpMdModuleService;

    TrialBalanceService trialBalanceService;

    /**
     * Bảng cân đối số phát sinh
     */
    public ResponseEntity<?> exportDataReportTrialBalance(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        GLReportRequest reportRequest = convertJsonToDTO(jsonData);

        TrialBalanceDTO trialBalanceDTO = trialBalanceService.reportTrialBalance(
                cid, uid,
                reportRequest.getFiscalYearId(),
                reportRequest.getFromPeriod(),
                reportRequest.getToPeriod(),
                reportRequest.getSobId(),
                reportRequest.getReportId(),
                reportRequest.getSearch(),
                reportRequest.getLevel(),
                reportRequest.getStrAccountIds()
        );

        List<AccountTrialBalanceDTO> reportDTOs = trialBalanceDTO.getAccountTrialBalanceDTO();

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        AtomicReference<Double> lengthTotalDebitAmount = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthTotalCreditAmount = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthTotalPtdDebitAmount = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthTotalPtdCreditAmount = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthTotalEndDebitAmount = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthTotalEndCreditAmount = new AtomicReference<>(25d);
        AtomicReference<Double> lengthAccountName = new AtomicReference<>(30d);

        BigDecimal totalDebitAmount = trialBalanceDTO.getTotalDebitAmount();
        BigDecimal totalCreditAmount = trialBalanceDTO.getTotalCreditAmount();
        BigDecimal totalPtdDebitAmount = trialBalanceDTO.getTotalPtdDebitAmount();
        BigDecimal totalPtdCreditAmount = trialBalanceDTO.getTotalPtdCreditAmount();
        BigDecimal totalEndDebitAmount = trialBalanceDTO.getTotalEndDebitAmount();
        BigDecimal totalEndCreditAmount = trialBalanceDTO.getTotalEndCreditAmount();

        List<ExcelRowDTO> excelRowDTOs = List.of(
                new ExcelRowDTO("stt", new ExcelStyleDTO(Constants.ALIGN_CENTER_KEY, 0)),
                new ExcelRowDTO("level", new ExcelStyleDTO(Constants.ALIGN_CENTER_KEY, 0)),
                new ExcelRowDTO("accountCode", new ExcelStyleDTO(Constants.ALIGN_LEFT_KEY, 0)),
                new ExcelRowDTO("accountName", new ExcelStyleDTO(Constants.ALIGN_LEFT_KEY, 0)),
                new ExcelRowDTO("debitAmount", new ExcelStyleDTO(Constants.ALIGN_RIGHT_KEY, 0)),
                new ExcelRowDTO("creditAmount", new ExcelStyleDTO(Constants.ALIGN_RIGHT_KEY, 0)),
                new ExcelRowDTO("ptdDebitAmount", new ExcelStyleDTO(Constants.ALIGN_RIGHT_KEY, 0)),
                new ExcelRowDTO("ptdCreditAmount", new ExcelStyleDTO(Constants.ALIGN_RIGHT_KEY, 0)),
                new ExcelRowDTO("endDebitAmount", new ExcelStyleDTO(Constants.ALIGN_RIGHT_KEY, 0)),
                new ExcelRowDTO("endCreditAmount", new ExcelStyleDTO(Constants.ALIGN_RIGHT_KEY, 0))

        );

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = reportDTOs
                .stream()
                .map(dto -> {
                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("level", dto.getLevel());
                    rowData.put("accountCode", dto.getAccountCode());
                    rowData.put("accountName", dto.getAccountName());
                    if (dto.getAccountName() != null) {
                        lengthAccountName.updateAndGet(v -> Math.max(v, (double) dto.getAccountName().length()));
                    }
                    rowData.put("debitAmount", dto.getDebitAmount() != null && !ExcelUtils.shouldDisplayBlank(dto.getDebitAmount()) ?
                            dto.getDebitAmount().abs() : null);
                    rowData.put("creditAmount", dto.getCreditAmount() != null && !ExcelUtils.shouldDisplayBlank(dto.getCreditAmount()) ?
                            dto.getCreditAmount().abs() : null);
                    rowData.put("ptdDebitAmount", dto.getPtdDebitAmount() != null && !ExcelUtils.shouldDisplayBlank(dto.getPtdDebitAmount()) ?
                            dto.getPtdDebitAmount().abs() : null);
                    rowData.put("ptdCreditAmount", dto.getPtdCreditAmount() != null && !ExcelUtils.shouldDisplayBlank(dto.getPtdCreditAmount()) ?
                            dto.getPtdCreditAmount().abs() : null);
                    rowData.put("endDebitAmount", dto.getEndDebitAmount() != null && !ExcelUtils.shouldDisplayBlank(dto.getEndDebitAmount()) ?
                            dto.getEndDebitAmount().abs() : null);
                    rowData.put("endCreditAmount", dto.getEndCreditAmount() != null && !ExcelUtils.shouldDisplayBlank(dto.getEndCreditAmount()) ?
                            dto.getEndCreditAmount().abs() : null);


                    ExcelRow excelRow = new ExcelRow();

                    boolean isParent = (dto.getLevel() != null && dto.getLevel() == 1)
                            || (dto.getAccountCode() != null && dto.getAccountCode().trim().length() <= 3);

                    List<String> fontStyles = new ArrayList<>();
                    if (isParent) {
                        fontStyles.add(Constants.BOLD_STYLE_KEY);
                    }
                    Map<String, Object> styleCustomMap = ExcelUtils.customFontStyles(fontStyles, excelRowDTOs);
                    if (isParent) {
                        for (ExcelRowDTO colDto : excelRowDTOs) {
                            Map<String, Object> colStyle = (Map<String, Object>) styleCustomMap.get(colDto.getCode());
                            if (colStyle != null) {
                                colStyle.put(Constants.BACKGROUND_COLOR_KEY, "#F2F4F7");
                            }
                        }
                    }
                    excelRow.setStyle(styleCustomMap);

                    excelRow.setData(rowData);

                    return excelRow;
                })
                .collect(Collectors.toList());

        String valueTotalDebitAmount = CommonUtils.formatAmount(totalDebitAmount.abs());
        String valueTotalCreditAmount = CommonUtils.formatAmount(totalCreditAmount.abs());
        String valueTotalPtdDebitAmount = CommonUtils.formatAmount(totalPtdDebitAmount.abs());
        String valueTotalPtdCreditAmount = CommonUtils.formatAmount(totalPtdCreditAmount.abs());
        String valueTotalEndDebitAmount = CommonUtils.formatAmount(totalEndDebitAmount.abs());
        String valueTotalEndCreditAmount = CommonUtils.formatAmount(totalEndCreditAmount.abs());

        lengthTotalDebitAmount.updateAndGet(v -> Math.max(v, valueTotalDebitAmount.length()));
        lengthTotalCreditAmount.updateAndGet(v -> Math.max(v, valueTotalCreditAmount.length()));
        lengthTotalPtdDebitAmount.updateAndGet(v -> Math.max(v, valueTotalPtdDebitAmount.length()));
        lengthTotalPtdCreditAmount.updateAndGet(v -> Math.max(v, valueTotalPtdCreditAmount.length()));
        lengthTotalEndDebitAmount.updateAndGet(v -> Math.max(v, valueTotalEndDebitAmount.length()));
        lengthTotalEndCreditAmount.updateAndGet(v -> Math.max(v, valueTotalEndCreditAmount.length()));

        ExcelRow excelRow = new ExcelRow();
        Map<String, Object> sumRow = new LinkedHashMap<>();
        sumRow.put("accountCode", "Tổng cộng");
        sumRow.put("debitAmount", ObjectUtils.isNotEmpty(totalDebitAmount) && !ExcelUtils.shouldDisplayBlank(totalDebitAmount) ?
                totalDebitAmount.abs() : null);
        sumRow.put("creditAmount", ObjectUtils.isNotEmpty(totalCreditAmount) && !ExcelUtils.shouldDisplayBlank(totalCreditAmount) ?
                totalCreditAmount.abs() : null);
        sumRow.put("ptdDebitAmount", ObjectUtils.isNotEmpty(totalPtdDebitAmount) && !ExcelUtils.shouldDisplayBlank(totalPtdDebitAmount) ?
                totalPtdDebitAmount.abs() : null);
        sumRow.put("ptdCreditAmount", ObjectUtils.isNotEmpty(totalPtdCreditAmount) && !ExcelUtils.shouldDisplayBlank(totalPtdCreditAmount) ?
                totalPtdCreditAmount.abs() : null);
        sumRow.put("endDebitAmount", ObjectUtils.isNotEmpty(totalEndDebitAmount) && !ExcelUtils.shouldDisplayBlank(totalEndDebitAmount) ?
                totalEndDebitAmount.abs() : null);
        sumRow.put("endCreditAmount", ObjectUtils.isNotEmpty(totalEndCreditAmount) && !ExcelUtils.shouldDisplayBlank(totalEndCreditAmount) ?
                totalEndCreditAmount.abs() : null);

        // Style Column Row Sum
        Map<String, Object> sumStyle = new HashMap<>();
        sumStyle.put("mergeColumn", 3);
        sumStyle.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);
        sumStyle.put(Constants.FONT_STYLE_KEY, List.of("B"));
        sumStyle.put(Constants.BACKGROUND_COLOR_KEY, "#EAECF0");

        Map<String, Object> sumRowStyles = new HashMap<>();
        sumRowStyles.put("accountCode", sumStyle);
        for (ExcelRowDTO colDto : excelRowDTOs) {
            if (!"accountCode".equals(colDto.getCode()) && !"stt".equals(colDto.getCode()) && !"level".equals(colDto.getCode())) {
                Map<String, Object> colStyle = new HashMap<>();
                colStyle.put(Constants.ALIGN_KEY, colDto.getExcelStyleDTO().getAlign());
                colStyle.put(Constants.FONT_STYLE_KEY, List.of("B"));
                colStyle.put(Constants.BACKGROUND_COLOR_KEY, "#EAECF0");
                sumRowStyles.put(colDto.getCode(), colStyle);
            }
        }
        excelRow.setStyle(sumRowStyles);
        excelRow.setData(sumRow);
        excelRows.add(excelRow);

        // Style Width Header
        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("accountName", lengthAccountName.get());
        styleWidthRow.put("debitAmount", lengthTotalDebitAmount.get());
        styleWidthRow.put("creditAmount", lengthTotalCreditAmount.get());
        styleWidthRow.put("ptdDebitAmount", lengthTotalPtdDebitAmount.get());
        styleWidthRow.put("ptdCreditAmount", lengthTotalPtdCreditAmount.get());
        styleWidthRow.put("endDebitAmount", lengthTotalEndDebitAmount.get());
        styleWidthRow.put("endCreditAmount", lengthTotalEndCreditAmount.get());

        List<ExcelHeader> excelHeaders = renderExcelHeaderReportTrialBalance(styleWidthRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        FiscalYearDTO fiscalYearDTO = erpMdModuleService.getFiscalYearDTO(cid, uid, reportRequest.getFiscalYearId());

        String companyName = "", companyAddress = "", currencyName = "";

        Map<String, Object> companyCodeDTO = erpMdModuleService.getCompanyById(cid, uid);

        if(companyCodeDTO != null) {
//            CurrencyDTO currencyDTO = erpMdModuleService.findCurrencyDTOById(cid, uid, (Long) companyCodeDTO.get("localCurrencyId"));
            UnitDTO unitDTO = erpMdModuleService.getUnitById(cid, uid, (Long) companyCodeDTO.get("localCurrencyId"));            companyName = (companyCodeDTO.get("companyName") == null) ? "" : (String) companyCodeDTO.get("companyName");
            companyAddress = (companyCodeDTO.get("address") == null) ? "" : (String) companyCodeDTO.get("address");
            currencyName = unitDTO.getName();

        }

        PeriodDTO period1 = erpMdModuleService.getPeriod(cid, uid, reportRequest.getFromPeriod());
        PeriodDTO period2 = erpMdModuleService.getPeriod(cid, uid, reportRequest.getToPeriod());

        // Header "Từ ngày - đến ngày" lấy NGÀY BẮT ĐẦU của kỳ bắt đầu và NGÀY KẾT THÚC của kỳ kết
        // thúc (không phải tên kỳ) để khớp đúng khoảng thời gian report đã tính.
        String strPeriod1 = "", strPeriod2 = "";

        if (period1 != null && period1.getStartDate() != null) {
            strPeriod1 = DateTimeUtils.formatDate(period1.getStartDate(), DateTimeUtils.FORMAT_4);
        }
        if (period2 != null && period2.getEndDate() != null) {
            strPeriod2 = DateTimeUtils.formatDate(period2.getEndDate(), DateTimeUtils.FORMAT_4);
        }

        listDataFieldsTemplate.put("companyName", companyName);
        listDataFieldsTemplate.put("companyAddress", companyAddress);
        listDataFieldsTemplate.put("address", companyAddress);
        listDataFieldsTemplate.put("localCurrency", currencyName);
        listDataFieldsTemplate.put("reportName", ConstantsAccounting.getLocalisedText("trial-balance-rp").toUpperCase());
        listDataFieldsTemplate.put("reportTitle", ConstantsAccounting.getLocalisedText("trial-balance-rp").toUpperCase());
        listDataFieldsTemplate.put("fiscalYear", (fiscalYearDTO == null) ? "" : fiscalYearDTO.getFiscalYear());
        listDataFieldsTemplate.put("fromDate", strPeriod1);
        listDataFieldsTemplate.put("toDate", strPeriod2);
        listDataFieldsTemplate.put("createDate", DateTimeUtils.getDateTimeNow());
        listDataFieldsTemplate.put("formNo", "Mẫu số S06-DN");
        listDataFieldsTemplate.put("circularInfo", "(Kèm theo Thông tư số 99/2025/TT-BTC ngày 27 tháng 10 năm 2025 của Bộ trưởng Bộ Tài chính)");

        return ExcelUtils.processExportDataV2(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    private List<ExcelHeader> renderExcelHeaderReportTrialBalance(Map<String, Object> styleWidthRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put(Constants.ALIGN_KEY, Constants.ALIGN_CENTER_KEY);
        styleAlignCenter.put("widthRow", styleWidthRow);
        styleAlignCenter.put(Constants.BACKGROUND_COLOR_KEY, "#EAECF0");

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);
        styleAlignLeft.put("widthRow", styleWidthRow);
        styleAlignLeft.put(Constants.BACKGROUND_COLOR_KEY, "#EAECF0");

        // Custom style align phai
        Map<String, Object> styleWidthAlignRight = new HashMap<>();
        styleWidthAlignRight.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleWidthAlignRight.put("widthRow", styleWidthRow);
        styleWidthAlignRight.put(Constants.BACKGROUND_COLOR_KEY, "#EAECF0");

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("STT", styleAlignCenter));
        renderHeaderExcel.put("level", new ExcelHeaderDTO("Cấp độ tài khoản", styleAlignCenter));
        renderHeaderExcel.put("accountCode", new ExcelHeaderDTO("Tài khoản", styleAlignLeft));
        renderHeaderExcel.put("accountName", new ExcelHeaderDTO("Tên tài khoản", styleAlignLeft));

        renderHeaderExcel.put("openingBalance", new ExcelHeaderDTO("Số dư đầu kỳ",
                List.of(
                        new ExcelHeaderChildDTO("ptdDebitAmount", "debit", styleWidthAlignRight),
                        new ExcelHeaderChildDTO("ptdCreditAmount", "credit", styleWidthAlignRight)
                ),
                styleAlignLeft
        ));

        renderHeaderExcel.put("inBalance", new ExcelHeaderDTO("Số phát sinh trong kỳ",
                List.of(
                        new ExcelHeaderChildDTO("debitAmount", "debit", styleWidthAlignRight),
                        new ExcelHeaderChildDTO("creditAmount", "credit", styleWidthAlignRight)
                ),
                styleAlignLeft
        ));

        renderHeaderExcel.put("closingBalance", new ExcelHeaderDTO("Số dư cuối kỳ",
                List.of(
                        new ExcelHeaderChildDTO("endDebitAmount", "debit", styleWidthAlignRight),
                        new ExcelHeaderChildDTO("endCreditAmount", "credit", styleWidthAlignRight)
                ),
                styleAlignLeft
        ));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    private GLReportRequest convertJsonToDTO(String jsonData) {
        GLReportRequest reportRequest = ExcelUtils.convertJsonToDTO(jsonData, GLReportRequest.class);

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_file);
        }

        return reportRequest;
    }

}
