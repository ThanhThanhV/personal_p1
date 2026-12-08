package com.xdp.erp.accounting.service.export;

import tools.jackson.databind.ObjectMapper;
import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.dto.APTrialBalanceReportDTO;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.request.ReportExportRequest;
import com.xdp.erp.accounting.request.export.APReportRequest;
import com.xdp.erp.accounting.service.AccountVendorHistoryService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.CommonDataUtils;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;

import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.erp.accounting.share.dto.VendorDTO;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapUtils;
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
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class APAccountVendorHistoryService {

    // Các cột tiền: giá trị 0 để trống khi xuất Excel
    private static final String[] AMOUNT_KEYS = {
            "openDebitAmount", "openCreditAmount", "debitAmount", "creditAmount", "closeDebitAmount", "closeCreditAmount"
    };

    static Logger LOGGER = LoggerFactory.getLogger(APAccountVendorHistoryService.class);

    AccountVendorHistoryService accountVendorHistoryService;
    private final ApTransHeaderRepo apTransHeaderRepo;
    private final ErpMdModuleService erpMdModuleService;

    public ResponseEntity<?> exportDataTrialBalance(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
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

        List<APTrialBalanceReportDTO> reportDTOs = accountVendorHistoryService.listTrialBalanceV2(
                cid, uid,
                vendorIds,
                accountIds,
                reportRequest.getFromDate(),
                reportRequest.getToDate(),
                reportRequest.getSobId()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        // Lay du lieu Tai khoan Map theo ID
        Map<Long, ErpAccountDTO> accountDTOByMap = CommonDataUtils.getAccountDTOByMap(cid, uid);

        // Lay du lieu Nha cung cap Map theo ID
        Map<Long, VendorDTO> vendorDTOByMap = CommonDataUtils.getVendorDTOByMap(cid, uid);

        Map<Long, List<APTrialBalanceReportDTO>> groupedReportDTOs = reportDTOs
                .stream()
                .collect(Collectors.groupingBy(
                        APTrialBalanceReportDTO::getAccountId,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        List<ExcelRow> excelRows = new ArrayList<>();

        BigDecimal totalOpenDebitAmount = BigDecimal.ZERO;
        BigDecimal totalOpenCreditAmount = BigDecimal.ZERO;
        BigDecimal totalDebitAmount = BigDecimal.ZERO;
        BigDecimal totalCreditAmount = BigDecimal.ZERO;
        BigDecimal totalCloseDebitAmount = BigDecimal.ZERO;
        BigDecimal totalCloseCreditAmount = BigDecimal.ZERO;

        for (Map.Entry<Long, List<APTrialBalanceReportDTO>> entry : groupedReportDTOs.entrySet()) {
            Long accountId = entry.getKey();
            ErpAccountDTO accountDTO = accountDTOByMap.getOrDefault(accountId, null);
            String accountName = ObjectUtils.isNotEmpty(accountDTO)
                    ? (accountDTO.getAccountCode() + " - " + accountDTO.getAccountName())
                    : StringUtils.EMPTY;

            List<APTrialBalanceReportDTO> DTOs = entry.getValue();

            // Tao dong Tai khoan
            Map<String, Object> accountRow = new LinkedHashMap<>();
            accountRow.put("stt", "Tài khoản: " + accountName);

            // Style Column Row Account
            Map<String, Object> style = Map.of(
                    "mergeColumn", 9, // Danh dau Merge tu Column 1 den Column 9 cua dong
                    Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY,
                    Constants.FONT_STYLE_KEY, List.of("") // B, U, I
            );

            ExcelRow excelRow = new ExcelRow();
            excelRow.setData(accountRow);
            excelRow.setStyle(Map.of("stt", style));
            excelRows.add(excelRow);

            int rowIndex = 1;
            for (APTrialBalanceReportDTO dto : DTOs) {
                VendorDTO vendorDTO = vendorDTOByMap.getOrDefault(dto.getVendorId(), null);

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
                rowData.put("openDebitAmount", dto.getOpenDebitAmount());
                rowData.put("openCreditAmount", ObjectUtils.isNotEmpty(dto.getOpenCreditAmount())
                        ? dto.getOpenCreditAmount()
                        : BigDecimal.ZERO);
                rowData.put("debitAmount", dto.getDebitAmount());
                rowData.put("creditAmount", ObjectUtils.isNotEmpty(dto.getCreditAmount())
                        ? dto.getCreditAmount()
                        : BigDecimal.ZERO);
                rowData.put("closeDebitAmount", dto.getCloseDebitAmount());
                rowData.put("closeCreditAmount", ObjectUtils.isNotEmpty(dto.getCloseCreditAmount())
                        ? dto.getCloseCreditAmount()
                        : BigDecimal.ZERO);

                BigDecimal currentOpenDebitAmount = dto.getOpenDebitAmount();
                BigDecimal currentOpenCreditAmount = ObjectUtils.isNotEmpty(dto.getOpenCreditAmount())
                        ? dto.getOpenCreditAmount()
                        : BigDecimal.ZERO;
                BigDecimal currentDebitAmount = dto.getDebitAmount();
                BigDecimal currentCreditAmount = ObjectUtils.isNotEmpty(dto.getCreditAmount())
                        ? dto.getCreditAmount()
                        : BigDecimal.ZERO;
                BigDecimal currentCloseDebitAmount = dto.getCloseDebitAmount();
                BigDecimal currentCloseCreditAmount = ObjectUtils.isNotEmpty(dto.getCloseCreditAmount())
                        ? dto.getCloseCreditAmount()
                        : BigDecimal.ZERO;

                excelRow = new ExcelRow();
                excelRow.setStyle(styleAlignLeft);

                int level = MapUtils.getInteger(rowData, "level", null);
                if (ObjectUtils.isNotEmpty(level) && level == 0) {
                    rowData.put("stt", "Tổng cộng");

                    totalOpenDebitAmount = totalOpenDebitAmount.add(currentOpenDebitAmount);
                    totalOpenCreditAmount = totalOpenCreditAmount.add(currentOpenCreditAmount);
                    totalDebitAmount = totalDebitAmount.add(currentDebitAmount);
                    totalCreditAmount = totalCreditAmount.add(currentCreditAmount);
                    totalCloseDebitAmount = totalCloseDebitAmount.add(currentCloseDebitAmount);
                    totalCloseCreditAmount = totalCloseCreditAmount.add(currentCloseCreditAmount);

                    // Style Column Row Data
                    style = Map.of(
                            "mergeColumn", 3, // Danh dau Merge tu Column 1 den Column 3 cua dong
                            Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY,
                            Constants.FONT_STYLE_KEY, List.of("") // B, U, I
                    );
                    excelRow.setStyle(style);
                }

                ExcelUtils.blankZeroAmounts(rowData, AMOUNT_KEYS);
                excelRow.setData(rowData);
                excelRows.add(excelRow);
            }
        }

        Map<String, Object> sumRow = new LinkedHashMap<>();
        sumRow.put("stt", "Tổng cộng");

        ExcelUtils.putAmountToRowData(sumRow, "openDebitAmount", totalOpenDebitAmount);
        ExcelUtils.putAmountToRowData(sumRow, "openCreditAmount", totalOpenCreditAmount);
        ExcelUtils.putAmountToRowData(sumRow, "debitAmount", totalDebitAmount);
        ExcelUtils.putAmountToRowData(sumRow, "creditAmount", totalCreditAmount);
        ExcelUtils.putAmountToRowData(sumRow, "closeDebitAmount", totalCloseDebitAmount);
        ExcelUtils.putAmountToRowData(sumRow, "closeCreditAmount", totalCloseCreditAmount);

        // Style Column Row Sum
        Map<String, Object> style = Map.of(
                "mergeColumn", 3, // Danh dau Merge tu Column 1 den Column 3 cua dong
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY,
                Constants.FONT_STYLE_KEY, List.of("") // B, U, I
        );

        ExcelRow excelRow = new ExcelRow();
        ExcelUtils.blankZeroAmounts(sumRow, AMOUNT_KEYS);
        excelRow.setData(sumRow);
        excelRow.setStyle(Map.of("stt", style));
        excelRows.add(excelRow);

        // Style Width Header
        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("stt", 8D);                // Thu nhỏ cột STT
        styleWidthRow.put("vendorName", 40D);        // Tăng kích thước cột Tên nhà cung cấp
        // Các cột còn lại giữ nguyên
        styleWidthRow.put("openDebitAmount", 22D);
        styleWidthRow.put("openCreditAmount", 22D);
        styleWidthRow.put("debitAmount", 22D);
        styleWidthRow.put("creditAmount", 22D);
        styleWidthRow.put("closeDebitAmount", 22D);
        styleWidthRow.put("closeCreditAmount", 22D);

        List<ExcelHeader> excelHeaders = renderExcelHeader(styleWidthRow);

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
            } else if (row.length == 1) {
                companyName = (String) row[0];
            }
        }
        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Báo cáo tổng hợp công nợ phải trả").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address", address);

        return ExcelUtils.processExportDataV2(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    public ResponseEntity<?> exportDataDetail(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        APReportRequest req = convertJsonToRequest(jsonData);
        if (req == null) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        Set<Long> accountIdsSet = req.getAccountIds() != null ? req.getAccountIds() : Set.of(0L);
        Set<Long> vendorIdsSet = req.getVendorIds() != null ? req.getVendorIds() : Set.of(0L);

        String accountIdsStr = accountIdsSet.isEmpty() ? "0" : CommonUtils.arrayToString(accountIdsSet.toArray(), ",");
        String vendorIdsStr = vendorIdsSet.isEmpty() ? "0" : CommonUtils.arrayToString(vendorIdsSet.toArray(), ",");

        Instant fromDate = req.getFromDate();
        Instant toDate = req.getToDate();

        List<APTrialBalanceReportDTO> reportDTOs = accountVendorHistoryService.listTrialBalanceV2(
                cid, uid, vendorIdsStr, accountIdsStr, fromDate, toDate, req.getSobId()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        Map<Long, ErpAccountDTO> accountDTOByMap = CommonDataUtils.getAccountDTOByMap(cid, uid);
        Map<Long, VendorDTO> vendorDTOByMap = CommonDataUtils.getVendorDTOByMap(cid, uid);

        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        List<ExcelRow> excelRows = new ArrayList<>();

        BigDecimal totalOpenDebitAmount = BigDecimal.ZERO;
        BigDecimal totalOpenCreditAmount = BigDecimal.ZERO;
        BigDecimal totalDebitAmount = BigDecimal.ZERO;
        BigDecimal totalCreditAmount = BigDecimal.ZERO;
        BigDecimal totalCloseDebitAmount = BigDecimal.ZERO;
        BigDecimal totalCloseCreditAmount = BigDecimal.ZERO;

        List<APTrialBalanceReportDTO> detailDTOs = reportDTOs.stream()
                .filter(dto -> dto.getLevel() != null && dto.getLevel() != 0 && dto.getVendorId() != null && dto.getVendorId() != 0L)
                .collect(Collectors.toList());

        if (detailDTOs.isEmpty()) {
            detailDTOs = reportDTOs;
        }

        int rowIndex = 1;
        for (APTrialBalanceReportDTO dto : detailDTOs) {
            VendorDTO vendorDTO = vendorDTOByMap.getOrDefault(dto.getVendorId(), null);
            ErpAccountDTO accountDTO = accountDTOByMap.getOrDefault(dto.getAccountId(), null);

            String accountCodeName = ObjectUtils.isNotEmpty(accountDTO)
                    ? (StringUtils.isNotBlank(accountDTO.getAccountName())
                            ? accountDTO.getAccountCode() + " - " + accountDTO.getAccountName()
                            : accountDTO.getAccountCode())
                    : StringUtils.EMPTY;

            Map<String, Object> rowData = new LinkedHashMap<>();
            rowData.put("stt", rowIndex++);
            rowData.put("level", dto.getLevel());
            rowData.put("vendorId", dto.getVendorId());
            rowData.put("vendorCode", ObjectUtils.isNotEmpty(vendorDTO) ? vendorDTO.getVendorCode() : StringUtils.EMPTY);
            rowData.put("vendorName", ObjectUtils.isNotEmpty(vendorDTO) ? vendorDTO.getVendorName() : StringUtils.EMPTY);
            rowData.put("accountId", dto.getAccountId());
            rowData.put("accountCode", accountCodeName);
            rowData.put("openDebitAmount", dto.getOpenDebitAmount());
            rowData.put("openCreditAmount", ObjectUtils.isNotEmpty(dto.getOpenCreditAmount()) ? dto.getOpenCreditAmount() : BigDecimal.ZERO);
            rowData.put("debitAmount", dto.getDebitAmount());
            rowData.put("creditAmount", ObjectUtils.isNotEmpty(dto.getCreditAmount()) ? dto.getCreditAmount() : BigDecimal.ZERO);
            rowData.put("closeDebitAmount", dto.getCloseDebitAmount());
            rowData.put("closeCreditAmount", ObjectUtils.isNotEmpty(dto.getCloseCreditAmount()) ? dto.getCloseCreditAmount() : BigDecimal.ZERO);

            totalOpenDebitAmount = totalOpenDebitAmount.add(dto.getOpenDebitAmount() != null ? dto.getOpenDebitAmount() : BigDecimal.ZERO);
            totalOpenCreditAmount = totalOpenCreditAmount.add(dto.getOpenCreditAmount() != null ? dto.getOpenCreditAmount() : BigDecimal.ZERO);
            totalDebitAmount = totalDebitAmount.add(dto.getDebitAmount() != null ? dto.getDebitAmount() : BigDecimal.ZERO);
            totalCreditAmount = totalCreditAmount.add(dto.getCreditAmount() != null ? dto.getCreditAmount() : BigDecimal.ZERO);
            totalCloseDebitAmount = totalCloseDebitAmount.add(dto.getCloseDebitAmount() != null ? dto.getCloseDebitAmount() : BigDecimal.ZERO);
            totalCloseCreditAmount = totalCloseCreditAmount.add(dto.getCloseCreditAmount() != null ? dto.getCloseCreditAmount() : BigDecimal.ZERO);

            ExcelRow excelRow = new ExcelRow();
            excelRow.setStyle(styleAlignLeft);
            ExcelUtils.blankZeroAmounts(rowData, AMOUNT_KEYS);
            excelRow.setData(rowData);
            excelRows.add(excelRow);
        }

        Map<String, Object> sumRow = new LinkedHashMap<>();
        sumRow.put("stt", "Tổng cộng");

        ExcelUtils.putAmountToRowData(sumRow, "openDebitAmount", totalOpenDebitAmount);
        ExcelUtils.putAmountToRowData(sumRow, "openCreditAmount", totalOpenCreditAmount);
        ExcelUtils.putAmountToRowData(sumRow, "debitAmount", totalDebitAmount);
        ExcelUtils.putAmountToRowData(sumRow, "creditAmount", totalCreditAmount);
        ExcelUtils.putAmountToRowData(sumRow, "closeDebitAmount", totalCloseDebitAmount);
        ExcelUtils.putAmountToRowData(sumRow, "closeCreditAmount", totalCloseCreditAmount);

        Map<String, Object> style = Map.of(
                "mergeColumn", 4,
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY,
                Constants.FONT_STYLE_KEY, List.of("")
        );

        ExcelRow excelRow = new ExcelRow();
        ExcelUtils.blankZeroAmounts(sumRow, AMOUNT_KEYS);
        excelRow.setData(sumRow);
        excelRow.setStyle(Map.of("stt", style));
        excelRows.add(excelRow);

        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("stt", 8D);
        styleWidthRow.put("vendorName", 40D);
        styleWidthRow.put("accountCode", 35D);
        styleWidthRow.put("openDebitAmount", 22D);
        styleWidthRow.put("openCreditAmount", 22D);
        styleWidthRow.put("debitAmount", 22D);
        styleWidthRow.put("creditAmount", 22D);
        styleWidthRow.put("closeDebitAmount", 22D);
        styleWidthRow.put("closeCreditAmount", 22D);

        List<ExcelHeader> excelHeaders = renderExcelHeader(styleWidthRow);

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
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Báo cáo tổng hợp công nợ phải trả").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", fromDate != null ? ExcelUtils.formatDate(fromDate) : req.getFromDate());
        listDataFieldsTemplate.put("toDate", toDate != null ? ExcelUtils.formatDate(toDate) : req.getToDate());
        listDataFieldsTemplate.put("address", address);

        String exportType = req.getExportType();
        if (ObjectUtils.isEmpty(exportType)) {
            exportType = "excel";
        }

        return ExcelUtils.processExportDataV2(null, listDataFieldsTemplate, excelHeaders, excelRows, exportType);
    }

    private List<ExcelHeader> renderExcelHeader(Map<String, Object> styleWidthRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        // Custom style align trai
        Map<String, Object> styleWidthAlignRight = new HashMap<>();
        styleWidthAlignRight.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleWidthAlignRight.put("widthRow", styleWidthRow);

        // Style cho cột STT (có width)
        Map<String, Object> styleStt = new HashMap<>(styleAlignLeft);
        if (styleWidthRow.containsKey("stt")) {
            styleStt.put("widthRow", Map.of("stt", styleWidthRow.get("stt")));
        }
        renderHeaderExcel.put("stt", new ExcelHeaderDTO("index", styleStt));

        // Style cho cột Mã nhà cung cấp (có width nếu có)
        Map<String, Object> styleVendorCode = new HashMap<>(styleAlignLeft);
        if (styleWidthRow.containsKey("vendorCode")) {
            styleVendorCode.put("widthRow", Map.of("vendorCode", styleWidthRow.get("vendorCode")));
        }
        renderHeaderExcel.put("vendorCode", new ExcelHeaderDTO("Mã nhà cung cấp", styleVendorCode));

        // Style cho cột Tên nhà cung cấp (có width nếu có)
        Map<String, Object> styleVendorName = new HashMap<>(styleAlignLeft);
        if (styleWidthRow.containsKey("vendorName")) {
            styleVendorName.put("widthRow", Map.of("vendorName", styleWidthRow.get("vendorName")));
        }
        renderHeaderExcel.put("vendorName", new ExcelHeaderDTO("Tên nhà cung cấp", styleVendorName));

        // Style cho cột Tài khoản (có width nếu có)
        if (styleWidthRow.containsKey("accountCode")) {
            Map<String, Object> styleAccountCode = new HashMap<>(styleAlignLeft);
            styleAccountCode.put("widthRow", Map.of("accountCode", styleWidthRow.get("accountCode")));
            renderHeaderExcel.put("accountCode", new ExcelHeaderDTO("Tài khoản", styleAccountCode));
        }


        renderHeaderExcel.put("openingBalance", new ExcelHeaderDTO("Số dư đầu kỳ",
                List.of(
                        new ExcelHeaderChildDTO("openDebitAmount", "debit", styleWidthAlignRight),
                        new ExcelHeaderChildDTO("openCreditAmount", "credit", styleWidthAlignRight)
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
                        new ExcelHeaderChildDTO("closeDebitAmount", "debit", styleWidthAlignRight),
                        new ExcelHeaderChildDTO("closeCreditAmount", "credit", styleWidthAlignRight)
                ),
                styleAlignLeft
        ));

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

}
