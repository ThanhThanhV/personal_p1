package com.xdp.erp.accounting.service.export;

import tools.jackson.databind.ObjectMapper;
import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.dto.ARTrialBalanceReportDTO;
import com.xdp.erp.accounting.dto.CustomerDTO;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.request.export.ARReportRequest;
import com.xdp.erp.accounting.service.AccountCustomerHistoryService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.CommonDataUtils;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapUtils;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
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
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ARAccountCustomerHistoryService {

    // Các cột tiền: giá trị 0 để trống khi xuất Excel
    private static final String[] AMOUNT_KEYS = {
            "openDebitAmount", "openCreditAmount", "debitAmount", "creditAmount", "closeDebitAmount", "closeCreditAmount"
    };

    static Logger LOGGER = LoggerFactory.getLogger(ARAccountCustomerHistoryService.class);

    AccountCustomerHistoryService accountCustomerHistoryService;
    private final ApTransHeaderRepo apTransHeaderRepo;
    private final ErpMdModuleService erpMdModuleService;

    public ResponseEntity<?> exportDataTrialBalance(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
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

        List<ARTrialBalanceReportDTO> reportDTOs = accountCustomerHistoryService.listTrialBalanceV2(
                cid, uid,
                customerIds,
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

        // Lay du lieu Khach hang Map theo ID
        Map<Long, CustomerDTO> customerDTOByMap = CommonDataUtils.getCustomerDTOByMap(cid, uid);

        Map<Long, List<ARTrialBalanceReportDTO>> groupedReportDTOs = reportDTOs
                .stream()
                .collect(Collectors.groupingBy(
                        ARTrialBalanceReportDTO::getAccountId,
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

        for (Map.Entry<Long, List<ARTrialBalanceReportDTO>> entry : groupedReportDTOs.entrySet()) {
            Long accountId = entry.getKey();
            ErpAccountDTO accountDTO = accountDTOByMap.getOrDefault(accountId, new ErpAccountDTO());
            String accountName = ObjectUtils.isNotEmpty(accountDTO)
                    ? (accountDTO.getAccountCode() + " - " + accountDTO.getAccountName())
                    : StringUtils.EMPTY;

            List<ARTrialBalanceReportDTO> DTOs = entry.getValue();

            // Tao dong Tai khoan
            Map<String, Object> accountRow = new LinkedHashMap<>();
            accountRow.put("stt", "Tài khoản: " + accountName);

            // Style Column Row Sum
            Map<String, Object> style = Map.of(
                    "mergeColumn", 9, // Danh dau Merge tu Column 1 den Column 9 cua dong
                    Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY,
                    Constants.FONT_STYLE_KEY, List.of("") // B, U, I
            );

            ExcelRow excelRow = new ExcelRow();
            excelRow.setStyle(Map.of("stt", style));
            excelRow.setData(accountRow);
            excelRows.add(excelRow);

            int rowIndex = 1;
            for (ARTrialBalanceReportDTO dto : DTOs) {
                CustomerDTO customerDTO = customerDTOByMap.getOrDefault(dto.getCustomerId(), null);

                Map<String, Object> rowData = new LinkedHashMap<>();
                rowData.put("stt", rowIndex++);
                rowData.put("level", dto.getLevel());
                rowData.put("customerId", dto.getCustomerId());
                rowData.put("customerCode", ObjectUtils.isNotEmpty(customerDTO)
                        ? customerDTO.getAccountCode()
                        : StringUtils.EMPTY);
                rowData.put("customerName", ObjectUtils.isNotEmpty(customerDTO)
                        ? customerDTO.getAccountName()
                        : StringUtils.EMPTY);
                rowData.put("openCreditAmount", dto.getOpenCreditAmount());
                rowData.put("debitAmount", dto.getDebitAmount());
                rowData.put("creditAmount", dto.getCreditAmount());
                rowData.put("closeDebitAmount", dto.getCloseDebitAmount());
                rowData.put("closeCreditAmount", dto.getCloseCreditAmount());

                BigDecimal currentOpenDebitAmount = dto.getOpenDebitAmount();
                rowData.put( "openDebitAmount", currentOpenDebitAmount);

                BigDecimal currentOpenCreditAmount = ObjectUtils.isNotEmpty(dto.getOpenCreditAmount())
                        ? dto.getOpenCreditAmount()
                        : BigDecimal.ZERO;
                rowData.put("openCreditAmount", currentOpenCreditAmount);

                BigDecimal currentDebitAmount = dto.getDebitAmount();
                rowData.put( "debitAmount", currentDebitAmount);

                BigDecimal currentCreditAmount = ObjectUtils.isNotEmpty(dto.getCreditAmount())
                        ? dto.getCreditAmount()
                        : BigDecimal.ZERO;
                rowData.put( "creditAmount", currentCreditAmount);

                BigDecimal currentCloseDebitAmount = dto.getCloseDebitAmount();
                rowData.put( "closeDebitAmount", currentCloseDebitAmount);

                BigDecimal currentCloseCreditAmount = ObjectUtils.isNotEmpty(dto.getCloseCreditAmount())
                        ? dto.getCloseCreditAmount()
                        : BigDecimal.ZERO;
                rowData.put( "closeCreditAmount", currentCloseCreditAmount);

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

        sumRow.put( "openDebitAmount", totalOpenDebitAmount);
        sumRow.put( "openCreditAmount", totalOpenCreditAmount);
        sumRow.put( "debitAmount", totalDebitAmount);
        sumRow.put( "creditAmount", totalCreditAmount);
        sumRow.put( "closeDebitAmount", totalCloseDebitAmount);
        sumRow.put( "closeCreditAmount", totalCloseCreditAmount);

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
        styleWidthRow.put("stt", 8D);
        styleWidthRow.put("customerName", 40D);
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
            }else if (row.length == 1){
                companyName = (String) row[0];
            }
        }
        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Tổng hợp công nợ phải thu khách hàng").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address", address);

        return ExcelUtils.processExportDataV2(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    private List<ExcelHeader> renderExcelHeader(Map<String, Object> styleWidthRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        // Style cho cột STT (có width)
        Map<String, Object> styleStt = new HashMap<>(styleAlignLeft);
        if (styleWidthRow.containsKey("stt")) {
            styleStt.put("widthRow", Map.of("stt", styleWidthRow.get("stt")));
        }
        renderHeaderExcel.put("stt", new ExcelHeaderDTO("index", styleStt));

        // Style cho cột Mã khách hàng (có width nếu có)
        Map<String, Object> styleVendorCode = new HashMap<>(styleAlignLeft);
        if (styleWidthRow.containsKey("customerCode")) {
            styleVendorCode.put("widthRow", Map.of("customerCode", styleWidthRow.get("customerCode")));
        }
        renderHeaderExcel.put("customerCode", new ExcelHeaderDTO("Mã khách hàng", styleVendorCode));

        // Style cho cột Tên khách hàng (có width nếu có)
        Map<String, Object> styleVendorName = new HashMap<>(styleAlignLeft);
        if (styleWidthRow.containsKey("customerName")) {
            styleVendorName.put("widthRow", Map.of("customerName", styleWidthRow.get("customerName")));
        }
        renderHeaderExcel.put("customerName", new ExcelHeaderDTO("Tên khách hàng", styleVendorName));

        // Style cho cột Mã tài khoản
        if (styleWidthRow.containsKey("accountCode")) {
            Map<String, Object> styleAccountCode = new HashMap<>(styleAlignLeft);
            styleAccountCode.put("widthRow", Map.of("accountCode", styleWidthRow.get("accountCode")));
            renderHeaderExcel.put("accountCode", new ExcelHeaderDTO("Tài khoản", styleAccountCode));
        }

        // Style cho cột Tên tài khoản
        if (styleWidthRow.containsKey("accountName")) {
            Map<String, Object> styleAccountName = new HashMap<>(styleAlignLeft);
            styleAccountName.put("widthRow", Map.of("accountName", styleWidthRow.get("accountName")));
            renderHeaderExcel.put("accountName", new ExcelHeaderDTO("Tên tài khoản", styleAccountName));
        }

        Map<String, Object> styleWidthAlignRight = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY,
                "format", "#,##0",
                "isWrapText", false,
                "width", 20d
        );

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

    public ResponseEntity<?> exportDataTrialBalanceDetail(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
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

        List<ARTrialBalanceReportDTO> reportDTOs = accountCustomerHistoryService.listTrialBalanceV2(
                cid, uid,
                customerIds,
                accountIds,
                reportRequest.getFromDate(),
                reportRequest.getToDate(),
                reportRequest.getSobId()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        Map<Long, ErpAccountDTO> accountDTOByMap = CommonDataUtils.getAccountDTOByMap(cid, uid);
        Map<Long, CustomerDTO> customerDTOByMap = CommonDataUtils.getCustomerDTOByMap(cid, uid);

        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        List<ExcelRow> excelRows = new ArrayList<>();

        BigDecimal totalOpenDebitAmount = BigDecimal.ZERO;
        BigDecimal totalOpenCreditAmount = BigDecimal.ZERO;
        BigDecimal totalDebitAmount = BigDecimal.ZERO;
        BigDecimal totalCreditAmount = BigDecimal.ZERO;
        BigDecimal totalCloseDebitAmount = BigDecimal.ZERO;
        BigDecimal totalCloseCreditAmount = BigDecimal.ZERO;

        List<ARTrialBalanceReportDTO> detailDTOs = reportDTOs.stream()
                .filter(dto -> dto.getLevel() != null && dto.getLevel() != 0 && dto.getCustomerId() != null && dto.getCustomerId() != 0L)
                .collect(Collectors.toList());

        if (detailDTOs.isEmpty()) {
            detailDTOs = reportDTOs;
        }

        int rowIndex = 1;
        for (ARTrialBalanceReportDTO dto : detailDTOs) {
            CustomerDTO customerDTO = customerDTOByMap.getOrDefault(dto.getCustomerId(), null);
            ErpAccountDTO accountDTO = accountDTOByMap.getOrDefault(dto.getAccountId(), null);

            String accountCodeName = ObjectUtils.isNotEmpty(accountDTO)
                    ? (StringUtils.isNotBlank(accountDTO.getAccountName())
                            ? accountDTO.getAccountCode() + " - " + accountDTO.getAccountName()
                            : accountDTO.getAccountCode())
                    : StringUtils.EMPTY;

            Map<String, Object> rowData = new LinkedHashMap<>();
            rowData.put("stt", rowIndex++);
            rowData.put("level", dto.getLevel());
            rowData.put("customerId", dto.getCustomerId());
            rowData.put("customerCode", ObjectUtils.isNotEmpty(customerDTO) ? customerDTO.getAccountCode() : StringUtils.EMPTY);
            rowData.put("customerName", ObjectUtils.isNotEmpty(customerDTO) ? customerDTO.getAccountName() : StringUtils.EMPTY);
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
        styleWidthRow.put("stt", 5D);
        styleWidthRow.put("customerName", 40D);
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
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Báo cáo tổng hợp công nợ phải thu").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(reportRequest.getFromDate()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(reportRequest.getToDate()));
        listDataFieldsTemplate.put("address", address);

        return ExcelUtils.processExportDataV2(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

}
