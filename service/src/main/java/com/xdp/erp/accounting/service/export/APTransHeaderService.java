package com.xdp.erp.accounting.service.export;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.dto.ApTrialBalanceDetailReportDTO;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.request.ReportRequest;
import com.xdp.erp.accounting.service.ApTransHeaderService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderConverter;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderDTO;
import com.xdp.erp.md.share.dto.AccountDTO;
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
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@Log4j2
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class APTransHeaderService {

    static Logger LOGGER = LoggerFactory.getLogger(APTransHeaderService.class);

    ApTransHeaderService apTransHeaderService;
    ErpMdModuleService erpMdModuleService;

    public ResponseEntity<?> exportDataTrialBalanceDetail(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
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

        reportRequest.setVendorId(Optional.ofNullable(reportRequest.getVendorId()).orElse(0L));

        if (ObjectUtils.isEmpty(reportRequest.getVendorIds()) || reportRequest.getVendorIds().equals("")) {
            reportRequest.setVendorIds("0");
        }

        List<ApTrialBalanceDetailReportDTO> reportDTOs = apTransHeaderService.trialBalanceReport(
                cid, uid,
                reportRequest.getVendorIds(),
                reportRequest.getVendorId(),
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

        List<Map<String, Object>> mappedResult = reportDTOs
                .stream()
                .map(dto -> {
                    AccountDTO accountDTO = accountDTOByMap.getOrDefault(dto.getAccountId(), new AccountDTO());
                    AccountDTO offsetAccountDTO = accountDTOByMap.getOrDefault(dto.getOffsetAccountId(), new AccountDTO());

                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("documentNumber", dto.getDocumentNumber());
                    map.put("postingDate", ObjectUtils.isNotEmpty(dto.getPostingDate())
                            ? DateTimeUtils.formatDate(dto.getPostingDate(), DateTimeUtils.FORMAT_4)
                            : null);
                    map.put("invoiceNumber", dto.getInvoiceNumber());
                    map.put("description", dto.getDescription());
                    map.put("explain", dto.getDescription());
                    map.put("accountId", dto.getAccountId());
                    map.put("accountCode", accountDTO.getAccountCode());
                    map.put("accountName", accountDTO.getAccountName());
                    map.put("offsetAccountId", dto.getOffsetAccountId());
                    map.put("offsetAccountCode", offsetAccountDTO.getAccountCode());
                    map.put("offsetAccountName", offsetAccountDTO.getAccountName());
                    map.put("debitAmount", dto.getDebitAmount());
                    map.put("creditAmount", dto.getCreditAmount());
                    map.put("mote", StringUtils.EMPTY);

                    return map;
                }).collect(Collectors.toList());

        List<Map<String, Object>> listResult = processCalculateData(mappedResult);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return processExportDataTrialBalance(file, listDataFieldsTemplate, listResult, reportRequest.getType());
    }

    private List<Map<String, Object>> processCalculateData(List<Map<String, Object>> listResult) {
        Map<String, List<Map<String, Object>>> groupedData = listResult.stream()
                .collect(Collectors.groupingBy(item -> item.get("accountCode") + " - " + item.get("accountName")));

        List<Map<String, Object>> finalData = new ArrayList<>();

        for (Map.Entry<String, List<Map<String, Object>>> entry : groupedData.entrySet()) {
            String account = entry.getKey();
            List<Map<String, Object>> group = entry.getValue();

            // Tao dong Tai khoan
            Map<String, Object> accountRow = new LinkedHashMap<>();
            accountRow.put("documentNumber", "Tài khoản: " + account);
            accountRow.put("mergeColumn", 8);
            finalData.add(accountRow);

            int rowIndex = 1;
            for (Map<String, Object> item : group) {
                Map<String, Object> rowData = new LinkedHashMap<>(item);
                rowData.put("stt", rowIndex++);

                String explain = MapUtils.getString(item, "description", StringUtils.EMPTY);
                switch (explain) {
                    case "1":
                        explain = "Số dư đầu tháng";
                        break;
                    case "2":
                        explain = "Tổng số phát sinh";
                        break;
                    case "3":
                        explain = "Số dư cuối tháng";
                        break;
                    default:
                        break;
                }
                rowData.put("explain", explain);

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

    private ResponseEntity<?> processExportDataTrialBalance(MultipartFile file,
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
                    row.setStyle(Map.of("documentNumber", Map.of(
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

        renderHeaderExcel.put("document", new ExcelHeaderDTO("Chứng từ",
                List.of(
                        new ExcelHeaderChildDTO("documentNumber", "Số hiệu", styleAlignLeft),
                        new ExcelHeaderChildDTO("postingDate", "Ngày tháng", styleAlignLeft)
                ),
                styleAlignLeft
        ));

        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Hóa đơn", null, styleAlignLeft));
        renderHeaderExcel.put("explain", new ExcelHeaderDTO("Diễn giải", null, styleAlignLeft));
        renderHeaderExcel.put("offsetAccountCode", new ExcelHeaderDTO("Số hiệu TK đối ứng", null, styleAlignLeft));

        renderHeaderExcel.put("amount", new ExcelHeaderDTO("Số tiền",
                List.of(
                        new ExcelHeaderChildDTO("debitAmount", "debit", styleAlignLeft),
                        new ExcelHeaderChildDTO("creditAmount", "credit", styleAlignLeft)
                ),
                styleAlignLeft
        ));

        renderHeaderExcel.put("note", new ExcelHeaderDTO("Ghi chú", null, styleAlignLeft));

        return ExcelHeaderConverter.convertToHeaders(renderHeaderExcel);
    }

}
