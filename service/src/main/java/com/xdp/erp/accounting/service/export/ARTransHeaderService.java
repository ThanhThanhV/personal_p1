package com.xdp.erp.accounting.service.export;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.dto.ArCustomerDTO;
import com.xdp.erp.accounting.dto.ArDocumentDTO;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.request.export.ARReportRequest;
import com.xdp.erp.accounting.request.ArTransHeaderFilterReq;
import com.xdp.erp.accounting.service.ArTransHeaderService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderConverter;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderDTO;
import com.xdp.erp.md.share.dto.CustomerDTO;
import com.xdp.erp.md.share.dto.TermDTO;
import com.xdp.erp.md.share.dto.TransactionTypeDTO;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@Log4j2
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ARTransHeaderService {

    static Logger LOGGER = LoggerFactory.getLogger(ARTransHeaderService.class);

    static final String TYPE_REPORT_5 = "custom_report";
    static final String TYPE_REPORT_6 = "custom_detail_report";
    static final String TYPE_REPORT_7 = "document_report";

    ArTransHeaderService arTransHeaderService;
    ErpMdModuleService erpMdModuleService;

    /**
     * TYPE_REPORT_5
     * Danh sách khách hàng
     */
    public ResponseEntity<?> exportDataCustomers(Long cid, String uid, MultipartFile file, String jsonData,
                                                 String search, Pageable pageable) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        ARReportRequest reportRequest = convertJsonToRequest(jsonData);

        String customerIds = CommonUtils.arrayToString(reportRequest.getCustomerIds().toArray(), ",");

        Page<ArCustomerDTO> customerDTOPage = arTransHeaderService.searchArCustomer(
                cid, uid,
                customerIds,
                search, pageable
        );

        List<ArCustomerDTO> reportDTOs = customerDTOPage.getContent();

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        // Lay du lieu Khach hang Map theo ID
        Map<Long, CustomerDTO> customerDTOByMap = getCustomerDTOByMap(cid, uid);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<Map<String, Object>> listResult = reportDTOs
                .stream()
                .map(item -> {
                    Map<String, Object> rowData = new LinkedHashMap<>();

                    CustomerDTO customerDTO = customerDTOByMap.getOrDefault(item.getCustomerId(), new CustomerDTO());

                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("taxCode", item.getTaxCode());
                    rowData.put("customerCode", customerDTO.getCustomerCode());
                    rowData.put("customerName", customerDTO.getCustomerName());
                    rowData.put("address1", item.getAddress1());
                    rowData.put("contactName", item.getContactName());
                    rowData.put("contactPhone", item.getContactPhone());
                    rowData.put("contactEmail", item.getContactEmail());

                    ExcelHeaderConverter.putAmountToRowData(rowData, "downPayment", item.getDownPayment());
                    ExcelHeaderConverter.putAmountToRowData(rowData, "dept", item.getDept());
                    ExcelHeaderConverter.putAmountToRowData(rowData, "deptRemain", item.getDeptRemain());

                    return rowData;
                })
                .collect(Collectors.toList());

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return processExportData(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_5);
    }

    /**
     * TYPE_REPORT_6
     * Danh sách nhà cung cấp chi tiết
     */
    public ResponseEntity<?> exportDataCustomerDetail(Long cid, String uid, MultipartFile file, String jsonData,
                                                      String search, Pageable pageable) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        ARReportRequest reportRequest = convertJsonToRequest(jsonData);

        reportRequest.setCustomerId(Optional.ofNullable(reportRequest.getCustomerId()).orElse(-1L));

        if (ObjectUtils.isEmpty(reportRequest.getTransStageIds())) {
            reportRequest.setTransStageIds(Set.of(0));
        }
        String transStageIds = CommonUtils.arrayToString(reportRequest.getTransStageIds().toArray(), ",");

        if (ObjectUtils.isEmpty(reportRequest.getArTranHeaderIds())) {
            reportRequest.setArTranHeaderIds(new HashSet<>());
        }

        Page<ArDocumentDTO> documentDTOPage = arTransHeaderService.searchAllDocument(
                cid, uid,
                reportRequest.getCustomerId(),
                reportRequest.getFromDate(),
                reportRequest.getToDate(),
                search, transStageIds,
                pageable
        );

        List<ArDocumentDTO> reportDTOs = documentDTOPage.getContent();

        if (ObjectUtils.isNotEmpty(reportDTOs) && ObjectUtils.isNotEmpty(reportRequest.getArTranHeaderIds())) {
            reportDTOs = CommonUtils.filterBy(reportDTOs, item -> reportRequest.getArTranHeaderIds().contains(item.getId()));
        }

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        // Lay du lieu Khach hang Map theo ID
        Map<Long, CustomerDTO> customerDTOMap = getCustomerDTOByMap(cid, uid);

        // Lay du lieu Loai giao dich Map theo ID
        Map<Long, TransactionTypeDTO> transactionTypeDTOByMap = getTransactionTypeDTOByMap(cid, uid);

        // Lay du lieu Dieu khoan thanh toan Map theo ID
        Map<Long, TermDTO> termDTOByMap = getTermDTOByMap(cid, uid, StringUtils.EMPTY);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<Map<String, Object>> listResult = reportDTOs
                .stream()
                .map(item -> {
                    Map<String, Object> rowData = new LinkedHashMap<>();

                    CustomerDTO customerDTO = customerDTOMap.getOrDefault(item.getCustomerId(), new CustomerDTO());
                    TransactionTypeDTO transactionTypeDTO = transactionTypeDTOByMap
                            .getOrDefault(item.getTransactionTypeId(), new TransactionTypeDTO());
                    TermDTO termDTO = termDTOByMap.getOrDefault(item.getTermId(), new TermDTO());

                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("customerId", item.getCustomerId());
                    rowData.put("customerCode", customerDTO.getCustomerCode());
                    rowData.put("customerName", customerDTO.getCustomerName());
                    rowData.put("transStageName", getStatusTransStage(item.getTransStage()));
                    rowData.put("transactionType",
                            transactionTypeDTO.getTransactionTypeCode() + " - " + transactionTypeDTO.getTransactionTypeName()
                    );
                    rowData.put("documentNumber", item.getDocumentNumber());
                    rowData.put("printFormatNumber", item.getPrintFormatNumber());
                    rowData.put("cancelStatus", getStatusCancel(item.getCancelStatus()));
                    rowData.put("rootDocumentNumber", item.getRootDocumentNumber());
                    rowData.put("docDate", getDateString(item.getDocDate()));
                    rowData.put("postingDate", getDateString(item.getPostingDate()));
                    rowData.put("invoiceNumber", item.getInvoiceNumber());
                    rowData.put("description", item.getDescription());
                    rowData.put("termName", termDTO.getTermName());

                    ExcelHeaderConverter.putAmountToRowData(rowData, "totalPaymentAmount", item.getTotalPaymentAmount());
                    ExcelHeaderConverter.putAmountToRowData(rowData, "prepaidAmount", item.getPrepaidAmount());

                    return rowData;
                })
                .collect(Collectors.toList());

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return processExportData(file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_6);
    }

    /**
     * TYPE_REPORT_7
     * Quản lý giao dịch
     */
    public ResponseEntity<?> exportDataDocument(Long cid, String uid, MultipartFile file, String jsonData, Pageable pageable)
            throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        ArTransHeaderFilterReq request = convertJsonToRequest2(jsonData);

        Page<ArDocumentDTO> documentDTOPage = arTransHeaderService.filterDocument(cid, uid, request, pageable);

        List<ArDocumentDTO> reportDTOs = documentDTOPage.getContent();

        if (ObjectUtils.isNotEmpty(reportDTOs) && ObjectUtils.isNotEmpty(request.getArTranHeaderIds())) {
            reportDTOs = CommonUtils.filterBy(reportDTOs, item -> request.getArTranHeaderIds().contains(item.getId()));
        }

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        // Lay du lieu Khach hang Map theo ID
        Map<Long, CustomerDTO> customerDTOByMap = getCustomerDTOByMap(cid, uid);

        // Lay du lieu Loai giao dich Map theo ID
        Map<Long, TransactionTypeDTO> transactionTypeDTOByMap = getTransactionTypeDTOByMap(cid, uid);

        // Lay du lieu Dieu khoan thanh toan Map theo ID
        Map<Long, TermDTO> termDTOByMap = getTermDTOByMap(cid, uid, StringUtils.EMPTY);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<Map<String, Object>> listResult = reportDTOs
                .stream()
                .map(item -> {
                    Map<String, Object> rowData = new LinkedHashMap<>();

                    CustomerDTO customerDTO = customerDTOByMap.getOrDefault(item.getCustomerId(), new CustomerDTO());
                    TransactionTypeDTO transactionTypeDTO = transactionTypeDTOByMap
                            .getOrDefault(item.getTransactionTypeId(), new TransactionTypeDTO());
                    TermDTO termDTO = termDTOByMap.getOrDefault(item.getTermId(), new TermDTO());

                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("customerId", item.getCustomerId());
                    rowData.put("customerCode", customerDTO.getCustomerCode());
                    rowData.put("customerName", customerDTO.getCustomerName());
                    rowData.put("transStageName", getStatusTransStage(item.getTransStage()));
                    rowData.put("transactionType",
                            transactionTypeDTO.getTransactionTypeCode() + " - " + transactionTypeDTO.getTransactionTypeName()
                    );
                    rowData.put("documentNumber", item.getDocumentNumber());
                    rowData.put("printFormatNumber", item.getPrintFormatNumber());
                    rowData.put("cancelStatus", getStatusCancel(item.getCancelStatus()));
                    rowData.put("rootDocumentNumber", item.getRootDocumentNumber());
                    rowData.put("docDate", getDateString(item.getDocDate()));
                    rowData.put("postingDate", getDateString(item.getPostingDate()));
                    rowData.put("invoiceNumber", item.getInvoiceNumber());
                    rowData.put("description", item.getDescription());
                    rowData.put("termName", termDTO.getTermName());

                    ExcelHeaderConverter.putAmountToRowData(rowData, "totalPaymentAmount", item.getTotalPaymentAmount());
                    ExcelHeaderConverter.putAmountToRowData(rowData, "prepaidAmount", item.getPrepaidAmount());

                    return rowData;
                })
                .collect(Collectors.toList());

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return processExportData(file, listDataFieldsTemplate, listResult, request.getExportType(), TYPE_REPORT_7);
    }

    private ResponseEntity<?> processExportData(MultipartFile file,
                                                Map<String, Object> listDataFieldsTemplate,
                                                List<Map<String, Object>> result,
                                                String type, String typeReport) throws Exception {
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
        List<ExcelHeader> listHeader;
        switch (typeReport) {
            case TYPE_REPORT_5:
                listHeader = renderExcelHeaderCustomers();
                excelSheet.setHeaders(listHeader);
                ExcelHeaderConverter.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_6:
                listHeader = renderExcelHeaderCustomerDetail();
                excelSheet.setHeaders(listHeader);
                ExcelHeaderConverter.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            case TYPE_REPORT_7:
                listHeader = renderExcelHeaderDocument();
                excelSheet.setHeaders(listHeader);
                ExcelHeaderConverter.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            default:
                throw new BusinessException("Not Found Report");
        }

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

    /**
     * TYPE_REPORT_5
     * Danh sách khách hàng
     */
    private List<ExcelHeader> renderExcelHeaderCustomers() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("index", styleAlignLeft));
        renderHeaderExcel.put("customerCode", new ExcelHeaderDTO("Mã khách hàng", styleAlignLeft));
        renderHeaderExcel.put("taxCode", new ExcelHeaderDTO("Mã số thuế", styleAlignLeft));
        renderHeaderExcel.put("customerName", new ExcelHeaderDTO("Tên khách hàng", styleAlignLeft));
        renderHeaderExcel.put("address1", new ExcelHeaderDTO("Địa chỉ", styleAlignLeft));
        renderHeaderExcel.put("contactName", new ExcelHeaderDTO("Người liên hệ", styleAlignLeft));
        renderHeaderExcel.put("contactPhone", new ExcelHeaderDTO("Điện thoại", styleAlignLeft));
        renderHeaderExcel.put("downPayment", new ExcelHeaderDTO("Khách hàng trả trước", styleAlignLeft));
        renderHeaderExcel.put("dept", new ExcelHeaderDTO("Công nợ phải thu", styleAlignLeft));
        renderHeaderExcel.put("deptRemain", new ExcelHeaderDTO("Công nợ còn lại", styleAlignLeft));

        return ExcelHeaderConverter.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_6
     * Danh sách khách hàng chi tiết
     */
    private List<ExcelHeader> renderExcelHeaderCustomerDetail() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        renderHeaderExcel.put("stt", new ExcelHeaderDTO(StringUtils.EMPTY, styleAlignLeft));
        renderHeaderExcel.put("transStageName", new ExcelHeaderDTO("Trạng thái", styleAlignLeft));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
        renderHeaderExcel.put("transactionType", new ExcelHeaderDTO("Loại giao dịch", styleAlignLeft));
        renderHeaderExcel.put("printFormatNumber", new ExcelHeaderDTO("Số chứng từ in", styleAlignLeft));
        renderHeaderExcel.put("cancelStatus", new ExcelHeaderDTO("Trạng thái hủy", styleAlignLeft));
        renderHeaderExcel.put("rootDocumentNumber", new ExcelHeaderDTO("Chứng từ hủy", styleAlignLeft));
        renderHeaderExcel.put("docDate", new ExcelHeaderDTO("Ngày chứng từ", styleAlignLeft));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày hạch toán", styleAlignLeft));
        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Số hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("prepaidAmount", new ExcelHeaderDTO("Khách hàng trả trước", styleAlignLeft));
        renderHeaderExcel.put("totalPaymentAmount", new ExcelHeaderDTO("Công nợ phải thu", styleAlignLeft));
        renderHeaderExcel.put("termName", new ExcelHeaderDTO("Điều khoản thanh toán", styleAlignLeft));

        return ExcelHeaderConverter.convertToHeaders(renderHeaderExcel);
    }

    /**
     * TYPE_REPORT_7
     * Quản lý giao dịch
     */
    private List<ExcelHeader> renderExcelHeaderDocument() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        renderHeaderExcel.put("stt", new ExcelHeaderDTO(StringUtils.EMPTY, styleAlignLeft));
        renderHeaderExcel.put("transStageName", new ExcelHeaderDTO("Trạng thái", styleAlignLeft));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
        renderHeaderExcel.put("transactionType", new ExcelHeaderDTO("Loại giao dịch", styleAlignLeft));
        renderHeaderExcel.put("printFormatNumber", new ExcelHeaderDTO("Số chứng từ in", styleAlignLeft));
        renderHeaderExcel.put("cancelStatus", new ExcelHeaderDTO("Trạng thái hủy", styleAlignLeft));
        renderHeaderExcel.put("rootDocumentNumber", new ExcelHeaderDTO("Chứng từ hủy", styleAlignLeft));
        renderHeaderExcel.put("docDate", new ExcelHeaderDTO("Ngày chứng từ", styleAlignLeft));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày hạch toán", styleAlignLeft));
        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Số hóa đơn", styleAlignLeft));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("prepaidAmount", new ExcelHeaderDTO("Khách hàng trả trước", styleAlignLeft));
        renderHeaderExcel.put("totalPaymentAmount", new ExcelHeaderDTO("Công nợ phải thu", styleAlignLeft));
        renderHeaderExcel.put("termName", new ExcelHeaderDTO("Điều khoản thanh toán", styleAlignLeft));

        return ExcelHeaderConverter.convertToHeaders(renderHeaderExcel);
    }

    private ARReportRequest convertJsonToRequest(String jsonData) {
        ARReportRequest reportRequest;
        try {
            ObjectMapper objectMapper = new ObjectMapper();
            jsonData = jsonData.replace("\n", StringUtils.EMPTY).replace(" ", StringUtils.EMPTY);
            reportRequest = objectMapper.readValue(jsonData, ARReportRequest.class);
        } catch (Exception e) {
            LOGGER.error(e.getMessage());
            throw new BusinessException("Error Convert Json");
        }

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException("common.export.not_found.file");
        }

        return reportRequest;
    }

    private ArTransHeaderFilterReq convertJsonToRequest2(String jsonData) {
        ArTransHeaderFilterReq request;
        try {
            ObjectMapper objectMapper = new ObjectMapper();
            jsonData = jsonData.replace("\n", StringUtils.EMPTY).replace(" ", StringUtils.EMPTY);
            request = objectMapper.readValue(jsonData, ArTransHeaderFilterReq.class);
        } catch (Exception e) {
            LOGGER.error(e.getMessage());
            throw new BusinessException("Error Convert Json");
        }

        if (ObjectUtils.isEmpty(request.getExportType()) || request.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException("common.export.not_found.file");
        }

        return request;
    }

    private String getStatusTransStage(Integer value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case 1:
                name = "Nháp";
                break;
            case 2:
                name = "Chờ phê duyệt";
                break;
            case 3:
                name = "Duyệt";
                break;
            case 4:
                name = "Từ chối";
                break;
            default:
                break;
        }
        return name;
    }

    private String getStatusCancel(Integer value) {
        String name = StringUtils.EMPTY;
        if (ObjectUtils.isEmpty(value)) {
            return name;
        }
        switch (value) {
            case 0:
                name = "Chứng từ bình thường";
                break;
            case 1:
                name = "Chứng từ hủy";
                break;
            case 2:
                name = "Chứng từ bị hủy";
                break;
            default:
                break;
        }
        return name;
    }

    private String getDateString(Date date) {
        return ObjectUtils.isNotEmpty(date)
                ? DateTimeUtils.formatDate(date, DateTimeUtils.FORMAT_4)
                : null;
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

    private Map<Long, TransactionTypeDTO> getTransactionTypeDTOByMap(Long cid, String uid) {
        List<TransactionTypeDTO> transactionTypeDTOs = erpMdModuleService.getTransactionTypeDTOs(cid, uid);
        return CommonUtils.collectToMap(
                transactionTypeDTOs,
                TransactionTypeDTO::getId,
                Function.identity(),
                Comparator.comparing(TransactionTypeDTO::getCreateDate).reversed()
        );
    }

    private Map<Long, TermDTO> getTermDTOByMap(Long cid, String uid, String search) {
        List<TermDTO> termDTOs = erpMdModuleService.getTermDTOs(cid, uid, search);
        return CommonUtils.collectToMap(
                termDTOs,
                TermDTO::getId,
                Function.identity(),
                Comparator.comparing(TermDTO::getCreateDate).reversed()
        );
    }

}
