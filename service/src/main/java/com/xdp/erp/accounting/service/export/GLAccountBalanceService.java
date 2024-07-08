package com.xdp.erp.accounting.service.export;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.PaperSizeType;
import com.aspose.cells.SaveFormat;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.dto.AccountBalanceDTO;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.request.export.GLReportRequest;
import com.xdp.erp.accounting.service.AccountBalanceService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderConverter;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderDTO;
import com.xdp.lib.exceptions.BusinessException;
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

    public ResponseEntity<?> exportDataAccountBalance(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        GLReportRequest reportRequest = convertJsonToRequest(jsonData);

        List<AccountBalanceDTO> reportDTOs = accountBalanceService.getDataAccountBalance(
                cid, uid,
                reportRequest.getFromDate(),
                reportRequest.getToDate(),
                reportRequest.getSobId()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        reportDTOs.sort(Comparator.comparing(AccountBalanceDTO::getAccountCode));

        AtomicReference<Double> lengthAccountName = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthTransactionDrAmount = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthTransactionCrAmount = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthOpeningBalanceCredit = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthOpeningBalanceDebit = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthClosingBalanceDebit = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthClosingBalanceCredit = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<Map<String, Object>> listResult = reportDTOs
                .stream()
                .map(dto -> {

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("accountCode", dto.getAccountCode());
                    rowData.put("accountName", dto.getAccountName());
                    lengthAccountName.updateAndGet(v -> Math.max(v, dto.getAccountName().length()));

                    BigDecimal transactionDrAmount = ObjectUtils.isNotEmpty(dto.getTransactionDrAmount())
                            ? dto.getTransactionDrAmount().abs()
                            : BigDecimal.ZERO;
                    String valueTransactionDrAmount = CommonUtils.formatAmount(transactionDrAmount);
                    lengthTransactionDrAmount.updateAndGet(v -> Math.max(v, valueTransactionDrAmount.length()));

                    BigDecimal transactionCrAmount = ObjectUtils.isNotEmpty(dto.getTransactionCrAmount())
                            ? dto.getTransactionCrAmount().abs()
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


                    switch (dto.getObType()) {
                        case 0:
                            rowData.put("openingBalanceDebit", 0);
                            rowData.put("openingBalanceCredit", 0);
                            break;
                        case 1:
                            rowData.put("openingBalanceDebit", valueOpeningBalance);
                            rowData.put("openingBalanceCredit", 0);
                            lengthOpeningBalanceDebit.updateAndGet(v -> Math.max(v, valueOpeningBalance.length()));
                            break;
                        case 2:
                            rowData.put("openingBalanceDebit", 0);
                            rowData.put("openingBalanceCredit", valueOpeningBalance);
                            lengthOpeningBalanceCredit.updateAndGet(v -> Math.max(v, valueOpeningBalance.length()));
                            break;
                        default:
                            break;
                    }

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

                    return rowData;
                })
                .collect(Collectors.toList());

        Map<String, Object> styleWithRow = new LinkedHashMap<>();
        styleWithRow.put("accountName", lengthAccountName.get());
        styleWithRow.put("transactionDrAmount", lengthTransactionDrAmount.get());
        styleWithRow.put("transactionCrAmount", lengthTransactionCrAmount.get());
        styleWithRow.put("openingBalanceCredit", lengthOpeningBalanceCredit.get());
        styleWithRow.put("openingBalanceDebit", lengthOpeningBalanceDebit.get());
        styleWithRow.put("closingBalanceDebit", lengthClosingBalanceDebit.get());
        styleWithRow.put("closingBalanceCredit", lengthClosingBalanceCredit.get());

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return processExportData(file, listDataFieldsTemplate, listResult, styleWithRow, reportRequest.getExportType());
    }

    private ResponseEntity<?> processExportData(MultipartFile file,
                                                Map<String, Object> listDataFieldsTemplate,
                                                List<Map<String, Object>> result,
                                                Map<String, Object> styleWithRow,
                                                String type) throws Exception {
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
        paperSetup.put("paperSize", PaperSizeType.PAPER_A_4);
        styleExcelSheet.put("paperSetup", paperSetup);
        excelSheet.setStyle(styleExcelSheet);

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        // Tao cac cot
        // Cai nay tu tao kieu gi ra List<ExcelColumn> tuong ung voi cac cot trong file excel
        List<ExcelHeader> listHeader = renderExcelHeader(styleWithRow);
        excelSheet.setHeaders(listHeader);
        ExcelHeaderConverter.setupExcelSheet(
                excelSheet, listHeader, listResult,
                styleAlignLeft, ""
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

    private List<ExcelHeader> renderExcelHeader(Map<String, Object> styleWithRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        // Custom style align trai
        Map<String, Object> styleWithAlignLeft = new HashMap<>();
        styleWithAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);
        styleWithAlignLeft.put("widthRow", styleWithRow);

        renderHeaderExcel.put("accountCode", new ExcelHeaderDTO("Tài khoản", styleAlignLeft));
        renderHeaderExcel.put("accountName", new ExcelHeaderDTO("Tên tài khoản", styleAlignLeft));

        renderHeaderExcel.put("openingBalance", new ExcelHeaderDTO("Số dư đầu kỳ",
                List.of(
                        new ExcelHeaderChildDTO("openingBalanceDebit", "debit", styleWithAlignLeft),
                        new ExcelHeaderChildDTO("openingBalanceCredit", "credit", styleWithAlignLeft)
                ),
                styleAlignLeft
        ));

        renderHeaderExcel.put("inBalance", new ExcelHeaderDTO("Số phát sinh trong kỳ",
                List.of(
                        new ExcelHeaderChildDTO("transactionDrAmount", "debit", styleWithAlignLeft),
                        new ExcelHeaderChildDTO("transactionCrAmount", "credit", styleWithAlignLeft)
                ),
                styleAlignLeft
        ));

        renderHeaderExcel.put("closingBalance", new ExcelHeaderDTO("Số dư cuối kỳ",
                List.of(
                        new ExcelHeaderChildDTO("closingBalanceDebit", "debit", styleWithAlignLeft),
                        new ExcelHeaderChildDTO("closingBalanceCredit", "credit", styleWithAlignLeft)
                ),
                styleAlignLeft
        ));

        return ExcelHeaderConverter.convertToHeaders(renderHeaderExcel);
    }

    private GLReportRequest convertJsonToRequest(String jsonData) {
        GLReportRequest reportRequest;
        try {
            ObjectMapper objectMapper = new ObjectMapper();
            jsonData = jsonData.replace("\n", StringUtils.EMPTY).replace(" ", StringUtils.EMPTY);
            reportRequest = objectMapper.readValue(jsonData, GLReportRequest.class);
        } catch (Exception e) {
            LOGGER.error(e.getMessage());
            throw new BusinessException("Error Convert Json");
        }

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException("common.export.not_found.file");
        }

        return reportRequest;
    }

}
