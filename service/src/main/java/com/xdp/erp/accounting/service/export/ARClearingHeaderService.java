package com.xdp.erp.accounting.service.export;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.dto.ClearingDocDTO;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.request.export.ARClearingHeaderRequest;
import com.xdp.erp.accounting.service.ClearingHeaderService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderConverter;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderDTO;
import com.xdp.erp.md.share.dto.AccountDTO;
import com.xdp.erp.md.share.dto.CurrencyDTO;
import com.xdp.erp.md.share.dto.CustomerDTO;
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
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@Log4j2
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ARClearingHeaderService {

    static Logger LOGGER = LoggerFactory.getLogger(ARClearingHeaderService.class);

    ClearingHeaderService clearingHeaderService;
    ErpMdModuleService erpMdModuleService;

    public ResponseEntity<?> exportDataCustomers(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        ARClearingHeaderRequest request = convertJsonToRequest(jsonData);

        List<ClearingDocDTO> reportDTOs = clearingHeaderService.searchByCustomers(cid, uid, request);

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        Set<Long> currencyIds = CommonUtils.extractSetValues(reportDTOs, ClearingDocDTO::getFromCurrencyId);

        // Lay du lieu Tai khoan Map theo ID
        Map<Long, AccountDTO> accountDTOByMap = getAccountDTOByMap(cid);

        // Lay du lieu Khach hang Map theo ID
        Map<Long, CustomerDTO> customerDTOMap = getCustomerDTOByMap(cid, uid);

        // Lay du lieu Loai tien te tu currencyIds va Map theo ID
        Map<Long, CurrencyDTO> currencyDTOByMap = getCurrencyDTOByMap(cid, uid, currencyIds);

        AtomicReference<Double> totalBaseAmount = new AtomicReference<>(0D);
        AtomicReference<Double> totalLocalAmount = new AtomicReference<>(0D);
        List<Map<String, Object>> listResult = reportDTOs
                .stream()
                .map(item -> {
                    AccountDTO accountDTO = accountDTOByMap.getOrDefault(item.getAccountId(), new AccountDTO());
                    CustomerDTO customerDTO = customerDTOMap.getOrDefault(item.getCustomerId(), new CustomerDTO());
                    CurrencyDTO currencyDTO = currencyDTOByMap.getOrDefault(item.getFromCurrencyId(), new CurrencyDTO());

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("clearingStatus", getClearingStatusName(item.getClearingStatus()));
                    rowData.put("documentNumber", item.getDocumentNumber());
                    rowData.put("postingDate", getDateString(item.getPostingDate()));
                    rowData.put("recordType", getRecordTypeName(item.getRecordType()));
                    rowData.put("accountCode", accountDTO.getAccountCode());
                    rowData.put("documentNumberHeader", item.getDocumentNumberHeader());
                    rowData.put("customer", customerDTO.getCustomerCode() + " - " + customerDTO.getCustomerName());
                    rowData.put("dueDate", getDateString(item.getDueDate()));
                    rowData.put("description", item.getDescription());
                    rowData.put("currency", currencyDTO.getCurrencyCode());
                    rowData.put("debitStatus", item.getClearingStatus() == 0 ? StringUtils.EMPTY : getDebitStatusName(item.getDebitStatus()));

                    BigDecimal baseAmount = item.getBaseAmount();
                    ExcelHeaderConverter.putAmountToRowData(rowData, "baseAmount", baseAmount);

                    BigDecimal localAmount = item.getLocalAmount();
                    ExcelHeaderConverter.putAmountToRowData(rowData, "localAmount", localAmount);

                    totalBaseAmount.updateAndGet(v -> v + baseAmount.doubleValue());
                    totalLocalAmount.updateAndGet(v -> v + localAmount.doubleValue());

                    return rowData;
                })
                .collect(Collectors.toList());

        Map<String, Object> sumRow = new LinkedHashMap<>();
        sumRow.put("clearingStatus", "Tổng cộng");
        sumRow.put("mergeColumn", 8);

        ExcelHeaderConverter.putAmountToRowData(sumRow, "baseAmount", totalBaseAmount.get());
        ExcelHeaderConverter.putAmountToRowData(sumRow, "localAmount", totalLocalAmount.get());

        listResult.add(sumRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return processExportData(file, listDataFieldsTemplate, listResult, request.getExportType());
    }

    private ResponseEntity<?> processExportData(MultipartFile file,
                                                Map<String, Object> listDataFieldsTemplate,
                                                List<Map<String, Object>> result,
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
        styleExcelSheet.put("paperSetup", paperSetup);
        excelSheet.setStyle(styleExcelSheet);

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        // Tao cac cot
        // Cai nay tu tao kieu gi ra List<ExcelColumn> tuong ung voi cac cot trong file excel
        List<ExcelHeader> listHeader = renderExcelHeader();
        excelSheet.setHeaders(listHeader);
        ExcelHeaderConverter.setupExcelSheet(
                excelSheet, listHeader, listResult,
                styleAlignLeft, "clearingStatus"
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

        renderHeaderExcel.put("clearingStatus", new ExcelHeaderDTO("Trạng thái cấn trừ", styleAlignLeft));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày hạch toán", styleAlignLeft));
        renderHeaderExcel.put("recordType", new ExcelHeaderDTO("Hạch toán", styleAlignLeft));
        renderHeaderExcel.put("accountCode", new ExcelHeaderDTO("Tài khoản hạch toán", styleAlignLeft));
        renderHeaderExcel.put("documentNumberHeader", new ExcelHeaderDTO("Số chứng từ gốc", styleAlignLeft));
        renderHeaderExcel.put("customer", new ExcelHeaderDTO("Khách hàng", styleAlignLeft));
        renderHeaderExcel.put("dueDate", new ExcelHeaderDTO("Ngày đến hạn", styleAlignLeft));
        renderHeaderExcel.put("baseAmount", new ExcelHeaderDTO("Số tiền nguyên tệ", styleAlignLeft));
        renderHeaderExcel.put("localAmount", new ExcelHeaderDTO("Số tiền quy đổi", styleAlignLeft));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("currency", new ExcelHeaderDTO("Loại tiền tệ", styleAlignLeft));
        renderHeaderExcel.put("debitStatus", new ExcelHeaderDTO("Tình trạng nợ", styleAlignLeft));

        return ExcelHeaderConverter.convertToHeaders(renderHeaderExcel);
    }

    private ARClearingHeaderRequest convertJsonToRequest(String jsonData) {
        ARClearingHeaderRequest request;
        try {
            ObjectMapper objectMapper = new ObjectMapper();
            jsonData = jsonData.replace("\n", StringUtils.EMPTY).replace(" ", StringUtils.EMPTY);
            request = objectMapper.readValue(jsonData, ARClearingHeaderRequest.class);
        } catch (Exception e) {
            LOGGER.error(e.getMessage());
            throw new BusinessException("Error Convert Json");
        }

        if (ObjectUtils.isEmpty(request.getExportType()) || request.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException("common.export.not_found.file");
        }

        return request;
    }

    private String getClearingStatusName(Integer value) {
        // Trang thai can tru (-1: Tat ca; 0: Dong; 1: Mo)
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case 0:
                name = "Đóng";
                break;
            case 1:
                name = "Mở";
                break;
        }
        return name;
    }

    private String getRecordTypeName(Integer value) {
        // Hach toan (1: No; 2: Co)
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case 1:
                name = "Nợ";
                break;
            case 2:
                name = "Có";
                break;
        }
        return name;
    }

    private String getDebitStatusName(Integer value) {
        // Tinh trang no (1: No truoc han; 2: No den han; 3: No qua han)
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case 1:
                name = "Nợ trước hạn";
                break;
            case 2:
                name = "Nợ đến hạn";
                break;
            case 3:
                name = "Nợ quá hạn";
                break;
        }
        return name;
    }

    private String getDateString(Date date) {
        return ObjectUtils.isNotEmpty(date)
                ? DateTimeUtils.formatDate(date, DateTimeUtils.FORMAT_4)
                : null;
    }

    private Map<Long, AccountDTO> getAccountDTOByMap(Long cid) {
        List<AccountDTO> accountDTOs = erpMdModuleService.getAllAccountByCid(cid);
        return CommonUtils.collectToMap(
                accountDTOs,
                AccountDTO::getId,
                Function.identity(),
                Comparator.comparing(AccountDTO::getCreateDate).reversed()
        );
    }

    private Map<Long, CustomerDTO> getCustomerDTOByMap(Long cid, String uid) {
        List<CustomerDTO> customerDTOs = erpMdModuleService.getAllCustomerByCid(cid, uid);
        return CommonUtils.collectToMap(
                customerDTOs,
                CustomerDTO::getId,
                Function.identity(),
                Comparator.comparing(CustomerDTO::getCreateDate).reversed()
        );
    }

    private Map<Long, CurrencyDTO> getCurrencyDTOByMap(Long cid, String uid, Set<Long> ids) {
        List<CurrencyDTO> currencyDTOs = erpMdModuleService.getListCurrencyDTOByIds(cid, uid, List.copyOf(ids));
        return CommonUtils.collectToMap(
                currencyDTOs,
                CurrencyDTO::getId,
                Function.identity(),
                Comparator.comparing(CurrencyDTO::getCreateDate).reversed()
        );
    }

}
