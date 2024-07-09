package com.xdp.erp.accounting.service.export;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.dto.trialBalance.AccountTrialBalanceDTO;
import com.xdp.erp.accounting.dto.trialBalance.TrialBalanceDTO;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.request.export.GLReportRequest;
import com.xdp.erp.accounting.service.TrialBalanceService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderDTO;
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
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@Log4j2
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class GLTrialBalanceService {

    static Logger LOGGER = LoggerFactory.getLogger(GLTrialBalanceService.class);

    TrialBalanceService trialBalanceService;

    /**
     * Bảng cân đối số phát sinh
     */
    public ResponseEntity<?> exportDataTrialBalance(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        GLReportRequest reportRequest = convertJsonToDTO(jsonData);

        TrialBalanceDTO trialBalanceDTO = trialBalanceService.reportTrialBalance(
                cid, uid,
                reportRequest.getFiscalYearId(),
                reportRequest.getFromPeriod(),
                reportRequest.getToPeriod(),
                reportRequest.getSobId(),
                reportRequest.getReportId()
        );

        List<AccountTrialBalanceDTO> reportDTOs = trialBalanceDTO.getAccountTrialBalanceDTO();

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        BigDecimal totalDebitAmount = trialBalanceDTO.getTotalDebitAmount();
        BigDecimal totalCreditAmount = trialBalanceDTO.getTotalCreditAmount();
        BigDecimal totalPtdDebitAmount = trialBalanceDTO.getTotalPtdDebitAmount();
        BigDecimal totalPtdCreditAmount = trialBalanceDTO.getTotalPtdCreditAmount();
        BigDecimal totalEndDebitAmount = trialBalanceDTO.getTotalEndDebitAmount();
        BigDecimal totalEndCreditAmount = trialBalanceDTO.getTotalEndCreditAmount();

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = reportDTOs
                .stream()
                .map(dto -> {
                    ExcelRow excelRow = new ExcelRow();
                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("accountCode", dto.getAccountCode());
                    rowData.put("accountName", dto.getAccountName());
                    rowData.put("debitAmount", CommonUtils.formatAmount(dto.getDebitAmount().abs()));
                    rowData.put("creditAmount", CommonUtils.formatAmount(dto.getCreditAmount().abs()));
                    rowData.put("ptdDebitAmount", CommonUtils.formatAmount(dto.getPtdDebitAmount().abs()));
                    rowData.put("ptdCreditAmount", CommonUtils.formatAmount(dto.getPtdCreditAmount().abs()));
                    rowData.put("endDebitAmount", CommonUtils.formatAmount(dto.getEndDebitAmount().abs()));
                    rowData.put("endCreditAmount", CommonUtils.formatAmount(dto.getEndCreditAmount().abs()));

                    excelRow.setStyle(styleAlignLeft);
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

        ExcelRow excelRow = new ExcelRow();
        Map<String, Object> sumRow = new LinkedHashMap<>();
        sumRow.put("accountCode", "Tổng cộng");
        sumRow.put("debitAmount", valueTotalDebitAmount);
        sumRow.put("creditAmount", valueTotalCreditAmount);
        sumRow.put("ptdDebitAmount", valueTotalPtdDebitAmount);
        sumRow.put("ptdCreditAmount", valueTotalPtdCreditAmount);
        sumRow.put("endDebitAmount", valueTotalEndDebitAmount);
        sumRow.put("endCreditAmount", valueTotalEndCreditAmount);

        // Style Column Row Sum
        Map<String, Object> style = Map.of(
                "mergeColumn", 2,
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY,
                Constants.FONT_STYLE_KEY, List.of("B") // B, U, I
        );

        excelRow.setStyle(Map.of("accountCode", style));
        excelRow.setData(sumRow);
        excelRows.add(excelRow);

        // Style Width Header
        Map<String, Object> styleWithRow = new LinkedHashMap<>();
        styleWithRow.put("debitAmount", (double) valueTotalDebitAmount.length());
        styleWithRow.put("creditAmount", (double) valueTotalCreditAmount.length());
        styleWithRow.put("ptdDebitAmount", (double) valueTotalPtdDebitAmount.length());
        styleWithRow.put("ptdCreditAmount", (double) valueTotalPtdCreditAmount.length());
        styleWithRow.put("endDebitAmount", (double) valueTotalEndDebitAmount.length());
        styleWithRow.put("endCreditAmount", (double) valueTotalEndCreditAmount.length());

        List<ExcelHeader> excelHeaders = renderExcelHeaderTrialBalance(styleWithRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    private List<ExcelHeader> renderExcelHeaderTrialBalance(Map<String, Object> styleWithRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        // Custom style align phai
        Map<String, Object> styleWithAlignRight = new HashMap<>();
        styleWithAlignRight.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleWithAlignRight.put("widthRow", styleWithRow);

        renderHeaderExcel.put("accountCode", new ExcelHeaderDTO("Tài khoản", styleAlignLeft));
        renderHeaderExcel.put("accountName", new ExcelHeaderDTO("Tên tài khoản", styleAlignLeft));

        renderHeaderExcel.put("openingBalance", new ExcelHeaderDTO("Số dư đầu kỳ",
                List.of(
                        new ExcelHeaderChildDTO("ptdDebitAmount", "debit", styleWithAlignRight),
                        new ExcelHeaderChildDTO("ptdCreditAmount", "credit", styleWithAlignRight)
                ),
                styleAlignLeft
        ));

        renderHeaderExcel.put("inBalance", new ExcelHeaderDTO("Số phát sinh trong kỳ",
                List.of(
                        new ExcelHeaderChildDTO("debitAmount", "debit", styleWithAlignRight),
                        new ExcelHeaderChildDTO("creditAmount", "credit", styleWithAlignRight)
                ),
                styleAlignLeft
        ));

        renderHeaderExcel.put("closingBalance", new ExcelHeaderDTO("Số dư cuối kỳ",
                List.of(
                        new ExcelHeaderChildDTO("endDebitAmount", "debit", styleWithAlignRight),
                        new ExcelHeaderChildDTO("endCreditAmount", "credit", styleWithAlignRight)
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
