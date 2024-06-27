package com.xdp.erp.accounting.service.export;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.dto.APTrialBalanceReportDTO;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.request.ReportRequest;
import com.xdp.erp.accounting.service.AccountVendorHistoryService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderConverter;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderDTO;
import com.xdp.erp.md.share.dto.AccountDTO;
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
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@Log4j2
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class APAccountVendorHistoryService {

    static Logger LOGGER = LoggerFactory.getLogger(APAccountVendorHistoryService.class);

    AccountVendorHistoryService accountVendorHistoryService;
    ErpMdModuleService erpMdModuleService;

    public ResponseEntity<?> exportDataTrialBalance(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && file == null) {
            throw new BusinessException("not-input");
        }

        ReportRequest reportRequest;
        try {
            ObjectMapper objectMapper = new ObjectMapper();
            jsonData = jsonData.replace("\n", StringUtils.EMPTY).replace(" ", StringUtils.EMPTY);
            reportRequest = objectMapper.readValue(jsonData, ReportRequest.class);
        } catch (Exception e) {
            LOGGER.error(e.getMessage());
            throw new BusinessException("Error Convert Json");
        }

        if (ObjectUtils.isEmpty(reportRequest.getVendorIds()) || reportRequest.getVendorIds().equals("")) {
            reportRequest.setVendorIds("0");
        }

        List<APTrialBalanceReportDTO> reportDTOs = accountVendorHistoryService.listTrialBalanceV2(
                cid, uid,
                reportRequest.getVendorIds(),
                reportRequest.getAccountIds(),
                reportRequest.getFromDate(),
                reportRequest.getToDate()
        );

        List<AccountDTO> accountDTOs = erpMdModuleService.getAllAccountByCid(cid);

        Map<Long, AccountDTO> accountDTOByMap = CommonUtils.collectToMap(
                accountDTOs,
                AccountDTO::getId,
                Function.identity(),
                Comparator.comparing(AccountDTO::getCreateDate).reversed()
        );

        List<VendorDTO> vendorDTOs = erpMdModuleService.getAllVendorByCid(cid, uid);

        Map<Long, VendorDTO> vendorDTOByMap = CommonUtils.collectToMap(
                vendorDTOs,
                VendorDTO::getId,
                Function.identity(),
                Comparator.comparing(VendorDTO::getCreateDate).reversed()
        );

        List<Map<String, Object>> mappedResult = reportDTOs
                .stream()
                .map(dto -> {
                    AccountDTO accountDTO = accountDTOByMap.getOrDefault(dto.getAccountId(), new AccountDTO());
                    VendorDTO vendorDTO = vendorDTOByMap.getOrDefault(dto.getVendorId(), new VendorDTO());

                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("level", dto.getLevel());
                    map.put("accountId", dto.getAccountId());
                    map.put("accountCode", accountDTO.getAccountCode());
                    map.put("accountName", accountDTO.getAccountName());
                    map.put("vendorId", dto.getVendorId());
                    map.put("vendorCode", vendorDTO.getVendorCode());
                    map.put("vendorName", vendorDTO.getVendorName());
                    map.put("openDebitAmount", dto.getOpenDebitAmount());
                    map.put("openCreditAmount", dto.getOpenCreditAmount());
                    map.put("debitAmount", dto.getDebitAmount());
                    map.put("creditAmount", dto.getCreditAmount());
                    map.put("closeDebitAmount", dto.getCloseDebitAmount());
                    map.put("closeCreditAmount", dto.getCloseCreditAmount());

                    return map;
                }).collect(Collectors.toList());

        List<Map<String, Object>> listResult = processCalculateData(mappedResult);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return processExportData(file, listDataFieldsTemplate, listResult, reportRequest.getType());
    }

    private List<Map<String, Object>> processCalculateData(List<Map<String, Object>> listResult) {
        Map<String, List<Map<String, Object>>> groupedData = listResult.stream()
                .collect(Collectors.groupingBy(item -> item.get("accountCode") + " - " + item.get("accountName")));

        List<Map<String, Object>> finalData = new ArrayList<>();

        double totalOpenDebitAmount = 0;
        double totalOpenCreditAmount = 0;
        double totalDebitAmount = 0;
        double totalCreditAmount = 0;
        double totalCloseDebitAmount = 0;
        double totalCloseCreditAmount = 0;

        for (Map.Entry<String, List<Map<String, Object>>> entry : groupedData.entrySet()) {
            String account = entry.getKey();
            List<Map<String, Object>> group = entry.getValue();

            // Tao dong Tai khoan
            Map<String, Object> accountRow = new LinkedHashMap<>();
            accountRow.put("stt", "Tài khoản: " + account);
            accountRow.put("mergeColumn", 9);
            finalData.add(accountRow);

            double openDebitAmount = 0;
            double openCreditAmount = 0;
            double debitAmount = 0;
            double creditAmount = 0;
            double closeDebitAmount = 0;
            double closeCreditAmount = 0;

            int rowIndex = 1;
            for (Map<String, Object> item : group) {
                Map<String, Object> rowData = new LinkedHashMap<>(item);
                rowData.put("stt", rowIndex++);

                double currentOpenDebitAmount = MapUtils.getDouble(rowData, "openDebitAmount", 0D);
                openDebitAmount += currentOpenDebitAmount;

                double currentOpenCreditAmount = MapUtils.getDouble(rowData, "openCreditAmount", 0D);
                currentOpenCreditAmount = Math.abs(currentOpenCreditAmount);
                openCreditAmount += currentOpenCreditAmount;

                double currentDebitAmount = MapUtils.getDouble(rowData, "debitAmount", 0D);
                debitAmount += currentDebitAmount;

                double currentCreditAmount = MapUtils.getDouble(rowData, "creditAmount", 0D);
                currentCreditAmount = Math.abs(currentCreditAmount);
                creditAmount += currentCreditAmount;

                double currentCloseDebitAmount = MapUtils.getDouble(rowData, "closeDebitAmount", 0D);
                closeDebitAmount += currentCloseDebitAmount;

                double currentCloseCreditAmount = MapUtils.getDouble(rowData, "closeCreditAmount", 0D);
                currentCloseCreditAmount = Math.abs(currentCloseCreditAmount);
                closeCreditAmount += currentCloseCreditAmount;

                ExcelHeaderConverter.putAmountToRowData(rowData, "openDebitAmount", currentOpenDebitAmount);
                ExcelHeaderConverter.putAmountToRowData(rowData, "openCreditAmount", currentOpenCreditAmount);
                ExcelHeaderConverter.putAmountToRowData(rowData, "debitAmount", currentDebitAmount);
                ExcelHeaderConverter.putAmountToRowData(rowData, "creditAmount", currentCreditAmount);
                ExcelHeaderConverter.putAmountToRowData(rowData, "closeDebitAmount", currentCloseDebitAmount);
                ExcelHeaderConverter.putAmountToRowData(rowData, "closeCreditAmount", currentCloseCreditAmount);

                finalData.add(rowData);
            }

            totalOpenDebitAmount += openDebitAmount;
            totalOpenCreditAmount += openCreditAmount;
            totalDebitAmount += debitAmount;
            totalCreditAmount += creditAmount;
            totalCloseDebitAmount += closeDebitAmount;
            totalCloseCreditAmount += closeCreditAmount;

            // Tính tổng cộng
            Map<String, Object> sumRow = new LinkedHashMap<>();
            sumRow.put("stt", "Tổng cộng ");
            sumRow.put("mergeColumn", 3);

            ExcelHeaderConverter.putAmountToRowData(sumRow, "openDebitAmount", openDebitAmount);
            ExcelHeaderConverter.putAmountToRowData(sumRow, "openCreditAmount", openCreditAmount);
            ExcelHeaderConverter.putAmountToRowData(sumRow, "debitAmount", debitAmount);
            ExcelHeaderConverter.putAmountToRowData(sumRow, "creditAmount", creditAmount);
            ExcelHeaderConverter.putAmountToRowData(sumRow, "closeDebitAmount", closeDebitAmount);
            ExcelHeaderConverter.putAmountToRowData(sumRow, "closeCreditAmount", closeCreditAmount);

            finalData.add(sumRow);
        }

        Map<String, Object> sumRow = new LinkedHashMap<>();
        sumRow.put("stt", "Tổng cộng ");
        sumRow.put("mergeColumn", 3);

        ExcelHeaderConverter.putAmountToRowData(sumRow, "openDebitAmount", totalOpenDebitAmount);
        ExcelHeaderConverter.putAmountToRowData(sumRow, "openCreditAmount", totalOpenCreditAmount);
        ExcelHeaderConverter.putAmountToRowData(sumRow, "debitAmount", totalDebitAmount);
        ExcelHeaderConverter.putAmountToRowData(sumRow, "creditAmount", totalCreditAmount);
        ExcelHeaderConverter.putAmountToRowData(sumRow, "closeDebitAmount", totalCloseDebitAmount);
        ExcelHeaderConverter.putAmountToRowData(sumRow, "closeCreditAmount", totalCloseCreditAmount);

        finalData.add(sumRow);

        return finalData;
    }

    private ResponseEntity<?> processExportData(MultipartFile file,
                                                Map<String, Object> listDataFieldsTemplate,
                                                List<Map<String, Object>> result,
                                                String type) throws Exception {
        InputStream inputStream = null;
        if (file != null) {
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
        List<ExcelHeader> listHeader = renderExcelHeader();
        excelSheet.setHeaders(listHeader);
        excelSheet.setBody(
                listResult.stream().map(item -> {
                    ExcelRow row = new ExcelRow();
                    row.setStyle(Map.of("stt", Map.of(
                            "mergeColumn", MapUtils.getInteger(item, "mergeColumn", 1),
                            "align", styleAlignLeft
                            // "fontStyle", List.of("B") // B, U, I
                    )));
                    row.setData(item);
                    return row;
                }).collect(Collectors.toList())
        );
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

    private List<ExcelHeader> renderExcelHeader() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("index", null, styleAlignLeft));
        renderHeaderExcel.put("accountCode", new ExcelHeaderDTO("account-code", null, styleAlignLeft));
        renderHeaderExcel.put("vendorName", new ExcelHeaderDTO("vendor-name", null, styleAlignLeft));

        renderHeaderExcel.put("openingBalance", new ExcelHeaderDTO("opening-balance",
                List.of(
                        new ExcelHeaderChildDTO("openDebitAmount", "debit", styleAlignLeft),
                        new ExcelHeaderChildDTO("openCreditAmount", "credit", styleAlignLeft)
                ),
                styleAlignLeft
        ));

        renderHeaderExcel.put("inBalance", new ExcelHeaderDTO("in-balance",
                List.of(
                        new ExcelHeaderChildDTO("debitAmount", "debit", styleAlignLeft),
                        new ExcelHeaderChildDTO("creditAmount", "credit", styleAlignLeft)
                ),
                styleAlignLeft
        ));

        renderHeaderExcel.put("closingBalance", new ExcelHeaderDTO("closing-balance",
                List.of(
                        new ExcelHeaderChildDTO("closeDebitAmount", "debit", styleAlignLeft),
                        new ExcelHeaderChildDTO("closeCreditAmount", "credit", styleAlignLeft)
                ),
                styleAlignLeft
        ));

        return ExcelHeaderConverter.convertToHeaders(renderHeaderExcel);
    }

}
