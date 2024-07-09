package com.xdp.erp.accounting.service.export;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.PaperSizeType;
import com.aspose.cells.SaveFormat;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.dto.balanceSheet.BalanceSheetDTO;
import com.xdp.erp.accounting.dto.statementOfIncome.StatementIncomeDTO;
import com.xdp.erp.accounting.dto.trialBalance.AccountTrialBalanceDTO;
import com.xdp.erp.accounting.dto.trialBalance.TrialBalanceDTO;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.request.export.GLReportRequest;
import com.xdp.erp.accounting.service.BalanceSheetReportService;
import com.xdp.erp.accounting.service.StatementIncomeReportService;
import com.xdp.erp.accounting.service.TrialBalanceService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderConverter;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderDTO;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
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
public class GLTrialBalanceService {

    static Logger LOGGER = LoggerFactory.getLogger(GLTrialBalanceService.class);

    TrialBalanceService trialBalanceService;
    BalanceSheetReportService balanceSheetReportService;
    StatementIncomeReportService statementIncomeReportService;

    public ResponseEntity<?> exportDataTrialBalance(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        GLReportRequest reportRequest = convertJsonToRequest(jsonData);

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

        return processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    public ResponseEntity<?> exportDataBalanceSheet(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        GLReportRequest reportRequest = convertJsonToRequest(jsonData);

        Map<String, Object> dataMap = balanceSheetReportService.reportBalanceSheet(
                cid, uid,
                reportRequest.getFiscalYearId(),
                reportRequest.getFromPeriod(),
                reportRequest.getToPeriod(),
                reportRequest.getReportId()
        );

        List<?> mapList = ObjectUtils.isNotEmpty(dataMap.get("list")) ? (List<?>) dataMap.get("list") : Collections.emptyList();

        List<BalanceSheetDTO> reportDTOs = MapperUtils.map(mapList, BalanceSheetDTO.class);

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        List<BalanceSheetDTO> newReportDTOs = new ArrayList<>();
        for (BalanceSheetDTO dto : reportDTOs) {
            flatDataBalanceSheetDTO(dto, newReportDTOs);
        }

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        AtomicReference<Double> lengthOpenBalance = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthEndBalance = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = newReportDTOs
                .stream()
                .map(dto -> {
                    ExcelRow excelRow = new ExcelRow();

                    BigDecimal openBalance = ObjectUtils.isNotEmpty(dto.getOpenBalance())
                            ? dto.getOpenBalance().abs()
                            : BigDecimal.ZERO;
                    String valueOpenBalance = CommonUtils.formatAmount(openBalance);
                    lengthOpenBalance.updateAndGet(v -> Math.max(v, valueOpenBalance.length()));

                    BigDecimal endBalance = ObjectUtils.isNotEmpty(dto.getEndBalance())
                            ? dto.getEndBalance().abs()
                            : BigDecimal.ZERO;
                    String valueEndBalance = CommonUtils.formatAmount(endBalance);
                    lengthEndBalance.updateAndGet(v -> Math.max(v, valueEndBalance.length()));

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("criteriaCode", dto.getCriteriaCode());
                    rowData.put("criteriaName", dto.getCriteriaName());
                    rowData.put("criteriaDisclosure", dto.getCriteriaDisclosure());

                    if (openBalance.compareTo(BigDecimal.ZERO) != 0) {
                        rowData.put("openBalance", "(" + CommonUtils.formatAmount(openBalance.abs()) + ")");
                    } else {
                        rowData.put("openBalance", 0);
                    }
                    rowData.put("endBalance", CommonUtils.formatAmount(endBalance.abs()));

                    excelRow.setStyle(styleAlignLeft);
                    excelRow.setData(rowData);
                    return excelRow;
                })
                .collect(Collectors.toList());

        // Style Width Header
        Map<String, Object> styleWithRow = new LinkedHashMap<>();
        styleWithRow.put("criteriaName", 45D);
        styleWithRow.put("openBalance", lengthOpenBalance.get());
        styleWithRow.put("endBalance", lengthEndBalance.get());

        List<ExcelHeader> excelHeaders = renderExcelHeaderBalanceSheet(styleWithRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    public ResponseEntity<?> exportDataStatementIncome(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        GLReportRequest reportRequest = convertJsonToRequest(jsonData);

        List<StatementIncomeDTO> reportDTOs = statementIncomeReportService.reportStatementIncome(
                cid, uid, reportRequest.getReportId(),
                reportRequest.getThisFiscalYearId(),
                reportRequest.getFromPeriodThisYear(),
                reportRequest.getToPeriodThisYear(),
                reportRequest.getPrevFiscalYearId(),
                reportRequest.getFromPeriodPrevYear(),
                reportRequest.getToPeriodPrevYear()
        );

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        List<StatementIncomeDTO> newReportDTOs = new ArrayList<>();
        for (StatementIncomeDTO dto : reportDTOs) {
            flatDataStatementIncomeDTO(dto, newReportDTOs);
        }

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        AtomicReference<Double> lengthTotalThisYear = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthTotalPreviousYear = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = newReportDTOs
                .stream()
                .map(dto -> {
                    ExcelRow excelRow = new ExcelRow();

                    BigDecimal totalThisYear = dto.getTotalThisYear();
                    String valueTotalThisYear = StringUtils.EMPTY;

                    BigDecimal totalPreviousYear = dto.getTotalPreviousYear();
                    String valueTotalPreviousYear = StringUtils.EMPTY;

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("criteriaCode", dto.getCriteriaCode());
                    rowData.put("criteriaName", dto.getCriteriaName());
                    rowData.put("criteriaDisclosure", dto.getCriteriaDisclosure());

                    switch (dto.getPnlType()) {
                        case 1: // Doanh thu
                            valueTotalThisYear = formatAmountWithParentheses1(totalThisYear);
                            rowData.put("totalThisYear", valueTotalThisYear);

                            valueTotalPreviousYear = formatAmountWithParentheses1(totalPreviousYear);
                            rowData.put("totalPreviousYear", valueTotalPreviousYear);
                            break;

                        case 2: // Chi phi
                            // Neu la loai Chi phi thi so am chuyen thanh duong, so duong chuyen thanh am
                            valueTotalThisYear = formatAmountWithParentheses2(totalThisYear);
                            rowData.put("totalThisYear", valueTotalThisYear);

                            valueTotalPreviousYear = formatAmountWithParentheses2(totalPreviousYear);
                            rowData.put("totalPreviousYear", valueTotalPreviousYear);
                            break;
                    }

                    String finalValueTotalThisYear = valueTotalThisYear;
                    lengthTotalThisYear.updateAndGet(v -> Math.max(v, finalValueTotalThisYear.length()));
                    String finalValueTotalPreviousYear = valueTotalPreviousYear;
                    lengthTotalPreviousYear.updateAndGet(v -> Math.max(v, finalValueTotalPreviousYear.length()));

                    excelRow.setStyle(styleAlignLeft);
                    excelRow.setData(rowData);
                    return excelRow;
                })
                .collect(Collectors.toList());

        // Style Width Header
        Map<String, Object> styleWithRow = new LinkedHashMap<>();
        styleWithRow.put("criteriaName", 45D);
        styleWithRow.put("totalThisYear", lengthTotalThisYear.get());
        styleWithRow.put("totalPreviousYear", lengthTotalPreviousYear.get());

        List<ExcelHeader> excelHeaders = renderExcelHeaderStatementIncome(styleWithRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    private ResponseEntity<?> processExportData(MultipartFile file, Map<String, Object> listDataFieldsTemplate,
                                                List<ExcelHeader> excelHeaders, List<ExcelRow> excelRows,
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
        excelSheet.setHeaders(excelHeaders);
        excelSheet.setBody(excelRows);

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

        return ExcelHeaderConverter.convertToHeaders(renderHeaderExcel);
    }

    private List<ExcelHeader> renderExcelHeaderBalanceSheet(Map<String, Object> styleWithRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        // Custom style align trai
        Map<String, Object> styleWithAlignLeft = new HashMap<>();
        styleWithAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);
        styleWithAlignLeft.put("widthRow", styleWithRow);

        // Custom style align phai
        Map<String, Object> styleWithAlignRight = new HashMap<>();
        styleWithAlignRight.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleWithAlignRight.put("widthRow", styleWithRow);

        renderHeaderExcel.put("criteriaName", new ExcelHeaderDTO("Chỉ tiêu",
                List.of(new ExcelHeaderChildDTO("criteriaName", "1", styleWithAlignLeft)),
                styleAlignLeft
        ));

        renderHeaderExcel.put("criteriaCode", new ExcelHeaderDTO("Mã số",
                List.of(new ExcelHeaderChildDTO("criteriaCode", "2", styleAlignLeft)),
                styleAlignLeft
        ));

        renderHeaderExcel.put("criteriaDisclosure", new ExcelHeaderDTO("Thuyết minh",
                List.of(new ExcelHeaderChildDTO("criteriaDisclosure", "3", styleAlignLeft)),
                styleAlignLeft
        ));

        renderHeaderExcel.put("openBalance", new ExcelHeaderDTO("Số đầu năm",
                List.of(new ExcelHeaderChildDTO("openBalance", "4", styleWithAlignRight)),
                styleAlignLeft
        ));

        renderHeaderExcel.put("endBalance", new ExcelHeaderDTO("Số cuối năm",
                List.of(new ExcelHeaderChildDTO("endBalance", "5", styleWithAlignRight)),
                styleAlignLeft
        ));

        return ExcelHeaderConverter.convertToHeaders(renderHeaderExcel);
    }

    private List<ExcelHeader> renderExcelHeaderStatementIncome(Map<String, Object> styleWithRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        // Custom style align trai
        Map<String, Object> styleWithAlignLeft = new HashMap<>();
        styleWithAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);
        styleWithAlignLeft.put("widthRow", styleWithRow);

        // Custom style align phai
        Map<String, Object> styleWithAlignRight = new HashMap<>();
        styleWithAlignRight.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleWithAlignRight.put("widthRow", styleWithRow);

        renderHeaderExcel.put("criteriaName", new ExcelHeaderDTO("Chỉ tiêu",
                List.of(new ExcelHeaderChildDTO("criteriaName", "1", styleWithAlignLeft)),
                styleAlignLeft
        ));

        renderHeaderExcel.put("criteriaCode", new ExcelHeaderDTO("Mã số",
                List.of(new ExcelHeaderChildDTO("criteriaCode", "2", styleAlignLeft)),
                styleAlignLeft
        ));

        renderHeaderExcel.put("criteriaDisclosure", new ExcelHeaderDTO("Thuyết minh",
                List.of(new ExcelHeaderChildDTO("criteriaDisclosure", "3", styleAlignLeft)),
                styleAlignLeft
        ));

        renderHeaderExcel.put("totalThisYear", new ExcelHeaderDTO("Kỳ này",
                List.of(new ExcelHeaderChildDTO("totalThisYear", "4", styleWithAlignRight)),
                styleAlignLeft
        ));

        renderHeaderExcel.put("totalPreviousYear", new ExcelHeaderDTO("Kỳ trước",
                List.of(new ExcelHeaderChildDTO("totalPreviousYear", "5", styleWithAlignRight)),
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

    private String formatAmountWithParentheses1(BigDecimal amount) {
        // So am moi co ngoac
        if (amount.compareTo(BigDecimal.ZERO) > 0) {
            return CommonUtils.formatAmount(amount);
        } else if (amount.compareTo(BigDecimal.ZERO) < 0) {
            return "(" + CommonUtils.formatAmount(amount.abs()) + ")";
        } else {
            return "0";
        }
    }

    private String formatAmountWithParentheses2(BigDecimal amount) {
        // So am moi co ngoac
        if (amount.compareTo(BigDecimal.ZERO) > 0) {
            return "(" + CommonUtils.formatAmount(amount) + ")";
        } else if (amount.compareTo(BigDecimal.ZERO) < 0) {
            return CommonUtils.formatAmount(amount.abs());
        } else {
            return "0";
        }
    }

    private static void flatDataBalanceSheetDTO(BalanceSheetDTO dto, List<BalanceSheetDTO> DTOs) {
        DTOs.add(dto);
        if (ObjectUtils.isNotEmpty(dto.getChildBalanceSheetDTO())) {
            for (BalanceSheetDTO child : dto.getChildBalanceSheetDTO()) {
                flatDataBalanceSheetDTO(child, DTOs);
            }
        }
    }

    private static void flatDataStatementIncomeDTO(StatementIncomeDTO dto, List<StatementIncomeDTO> DTOs) {
        DTOs.add(dto);
        if (ObjectUtils.isNotEmpty(dto.getChildStatementIncomeDTO())) {
            for (StatementIncomeDTO child : dto.getChildStatementIncomeDTO()) {
                flatDataStatementIncomeDTO(child, DTOs);
            }
        }
    }

}
