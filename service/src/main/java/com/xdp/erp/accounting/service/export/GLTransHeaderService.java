package com.xdp.erp.accounting.service.export;

import com.aspose.cells.*;
import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.dto.DocumentOffsettingDTO;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
import com.xdp.erp.accounting.request.GLGeneralLedgerReq;
import com.xdp.erp.accounting.request.export.GLReportRequest;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.service.GlTransHeaderService;
import com.xdp.erp.accounting.utils.CommonDataUtils;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;

import com.xdp.md.sdk.dto.UnitDTO;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapUtils;
import com.xdp.md.sdk.dto.erp.*;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.*; 
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.excel_helper.ExcelUtils.createReportFooter;
import static com.xdp.erp.accounting.utils.excel_helper.ExcelUtils.createReportHeaderAspose;

@Service
@RequiredArgsConstructor
@Transactional
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class GLTransHeaderService {

    GlTransHeaderRepo repo;
    GlTransHeaderService glTransHeaderService;
    ErpMdModuleService erpMdModuleService;
    static Logger LOGGER = LoggerFactory.getLogger(GLAccountBalanceService.class);
    static final String TYPE_REPORT_1 = "gl_report";

    /**
     * Sổ nhật ký chung
     */
    public ResponseEntity<?> exportDataReportGeneralLedger(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }
        List<SegmentDTO> listSegment = erpMdModuleService.getSegmentByControlling(cid, uid);
        Map<Long, String> mapSegment = listSegment.stream()
                .collect(Collectors.toMap(SegmentDTO::getId, SegmentDTO::getSegmentName, (a, b) -> a));

        GLGeneralLedgerReq reportRequest = convertJsonToRequest(jsonData);

        List<Map<String, Object>> reportDTOs = glTransHeaderService.GLGeneralLedger(cid, uid, reportRequest);

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        // Danh sách dữ liệu đầu ra
        List<Map<String, Object>> listResult = new ArrayList<>();

        AtomicInteger rowIndex = new AtomicInteger(1);
        BigDecimal totalAmountOwed = BigDecimal.ZERO;
        BigDecimal totalAmountOwned = BigDecimal.ZERO;

        for (Map<String, Object> item : reportDTOs) {
            // Bỏ qua dòng tổng cộng mà GLGeneralLedger() đã tự append sẵn (không có key "accountingDate"),
            // vì bên dưới sẽ tự tính và thêm dòng tổng cộng riêng cho báo cáo export
            if (!item.containsKey("accountingDate")) {
                continue;
            }

            // Giữ nguyên tất cả key từ item
            Map<String, Object> rowData = new LinkedHashMap<>(item);
            rowData.put("stt", rowIndex.getAndIncrement());

            // Xử lý cột amountOwed
            // Giữ nguyên dấu: GLGeneralLedger() trả amount âm cho bút toán đỏ (hạch toán âm/reversed)
            // - không được abs() ở đây vì sẽ làm mất thông tin bút toán đỏ khi xuất Excel.
            BigDecimal amountOwed = (BigDecimal) item.get("amountOwed");
            if (ObjectUtils.isNotEmpty(amountOwed) && !ExcelUtils.shouldDisplayBlank(amountOwed)) {
                rowData.put("amountOwed", amountOwed);
                totalAmountOwed = totalAmountOwed.add(amountOwed);
            } else {
                rowData.put("amountOwed", null);
            }

            // Xử lý cột amountOwned (giữ nguyên dấu, tương tự amountOwed ở trên)
            BigDecimal amountOwned = (BigDecimal) item.get("amountOwned");
            if (ObjectUtils.isNotEmpty(amountOwned) && !ExcelUtils.shouldDisplayBlank(amountOwned)) {
                rowData.put("amountOwned", amountOwned);
                totalAmountOwned = totalAmountOwned.add(amountOwned);
            } else {
                rowData.put("amountOwned", null);
            }

            listResult.add(rowData);
        }

        // Thêm dòng tổng cộng
        Map<String, Object> totalRow = new LinkedHashMap<>();
        totalRow.put("stt", "");
        totalRow.put("generalDescription", "Tổng cộng");
        totalRow.put("amountOwed", totalAmountOwed);
        totalRow.put("amountOwned", totalAmountOwned);
        // Các cột khác tự động là null -> xuất trống
        listResult.add(totalRow);

        // Lấy thông tin công ty, địa chỉ, tiền tệ
        String companyName = "", companyAddress = "", currencyName = "";

        Map<String, Object> companyCodeDTO = erpMdModuleService.getCompanyById(cid, uid);
        if (companyCodeDTO != null) {
            UnitDTO unitDTO = erpMdModuleService.getUnitById(cid, uid, (Long) companyCodeDTO.get("localCurrencyId"));
            companyName = (companyCodeDTO.get("companyName") == null) ? "" : (String) companyCodeDTO.get("companyName");
            companyAddress = (companyCodeDTO.get("address") == null) ? "" : (String) companyCodeDTO.get("address");
            currencyName = unitDTO.getName();
        }

        // Chuẩn bị các trường dữ liệu cho template
        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Sổ nhật ký chung").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName);
        listDataFieldsTemplate.put("address", companyAddress);
        listDataFieldsTemplate.put("localCurrency", currencyName);
        listDataFieldsTemplate.put("reportName", ConstantsAccounting.getLocalisedText("public-diary"));
        listDataFieldsTemplate.put("createDate", DateTimeUtils.getDateTimeNow());
        listDataFieldsTemplate.put("fromDate", DateTimeUtils.convertDateToString(reportRequest.getFromDate(), DateTimeUtils.FORMAT_4));
        listDataFieldsTemplate.put("toDate", DateTimeUtils.convertDateToString(reportRequest.getToDate(), DateTimeUtils.FORMAT_4));

        // Gọi method export chung với type report phù hợp

        return processExportDataV2(mapSegment, file, listDataFieldsTemplate, listResult, reportRequest.getExportType(), TYPE_REPORT_1);
    }

    /**
     * Quản lý giao dịch kế toán tổng hợp ---> Danh sách giao dịch
     */
    public ResponseEntity<?> exportDataTransactionHeader(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        GLReportRequest reportRequest = convertJsonToDTO(jsonData);

        List<Map<String, Object>> reportDTOs = repo.exportTransHeaderGL(cid, reportRequest.getGlTransHeaderIds());

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        // Sap xep theo thu tu So truoc Chu sau, theo dinh dang giam dan
        // CommonUtils.sortListByField(reportDTOs, item -> MapUtils.getString(item, "printFormatNumber", StringUtils.EMPTY), false);

        // Lay du lieu Loai giao dich Map theo ID
        Map<Long, TransactionTypeDTO> transactionTypeDTOByMap = CommonDataUtils.getTransactionTypeDTOByMap(cid, uid);

        // Lay du lieu Loai tien Map theo ID
        Map<Long, UnitDTO> currencyDTOByMap = CommonDataUtils.getCurrencyDTOByMap(cid, uid);

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        AtomicReference<Double> lengthTotalLocalAmount = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = reportDTOs
                .stream()
                .map(item -> {
                    Long transactionTypeId = MapUtils.getLong(item, "transactionTypeId", 0L);
                    TransactionTypeDTO transactionTypeDTO = transactionTypeDTOByMap.getOrDefault(transactionTypeId, null);

                    Long currencyId = MapUtils.getLong(item, "currencyId", 0L);
                    UnitDTO currencyDTO = currencyDTOByMap.getOrDefault(currencyId, null);

                    Integer cancelStatus = MapUtils.getInteger(item, "cancelStatus", null);
                    Long editFromId = MapUtils.getLong(item, "editFromId", null);
                    String cancelFromDocNumber = MapUtils.getString(item, "cancelFromDocNumber", null);
                    String editFromDocNumber = MapUtils.getString(item, "editFromDocNumber", null);

                    Map<String, Object> rowData = new LinkedHashMap<>(item);
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("cancelFromDocNumber", ObjectUtils.isNotEmpty(cancelFromDocNumber) ? cancelFromDocNumber : editFromDocNumber);
                    rowData.put("transactionStageName", ExcelUtils.getStateName(MapUtils.getInteger(rowData, "transactionStage", null)));
                    rowData.put("cancelStatusName", ExcelUtils.getStatusCancel(cancelStatus, editFromId));
                    rowData.put("transactionType", ObjectUtils.isNotEmpty(transactionTypeDTO)
                            ? (transactionTypeDTO.getTransactionTypeCode() + " - " + transactionTypeDTO.getTransactionTypeName())
                            : StringUtils.EMPTY);
                    rowData.put("currencyCode", ObjectUtils.isNotEmpty(currencyDTO)
                            ? currencyDTO.getCode()
                            : StringUtils.EMPTY);

                    BigDecimal valueTotalLocalAmount = getAmountInRowData(rowData, "totalLocalAmount", true);
                    rowData.put("totalLocalAmount", valueTotalLocalAmount);

                    lengthTotalLocalAmount.updateAndGet(v -> Math.max(v, amountDisplayLength(valueTotalLocalAmount)));

                    ExcelRow excelRow = new ExcelRow();
                    excelRow.setStyle(styleAlignLeft);
                    excelRow.setData(rowData);

                    return excelRow;
                })
                .collect(Collectors.toList());

        // Style Width Header
        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("description", 40D);
        styleWidthRow.put("totalLocalAmount", lengthTotalLocalAmount.get());

        List<ExcelHeader> excelHeaders = renderExcelHeaderTransactionHeader(styleWidthRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    /**
     * Quản lý giao dịch kế toán tổng hợp ---> Danh sách giao dịch bản V2
     */
    public ResponseEntity<?> exportDataTransactionHeaderV2(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        GLReportRequest reportRequest = convertJsonToDTO(jsonData);
        String sortField = reportRequest.getSortField() != null ? reportRequest.getSortField() : "postingDate";
        boolean sortOrder = reportRequest.getSortOrder().equals("asc");

        List<Map<String, Object>> reportDTOs = repo.exportTransHeaderGL(cid, reportRequest.getGlTransHeaderIds());

        if(reportRequest.getSortField() != null && reportRequest.getSortOrder() != null) {
            CommonUtils.sortListByField(reportDTOs, item -> MapUtils.getString(item, sortField, StringUtils.EMPTY), sortOrder);
        }

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        // Sap xep theo thu tu So truoc Chu sau, theo dinh dang giam dan
        // CommonUtils.sortListByField(reportDTOs, item -> MapUtils.getString(item, "printFormatNumber", StringUtils.EMPTY), false);

        // Lay du lieu Loai giao dich Map theo ID
        Map<Long, TransactionTypeDTO> transactionTypeDTOByMap = CommonDataUtils.getTransactionTypeDTOByMap(cid, uid);

        // Lay du lieu Loai tien Map theo ID
        Map<Long, UnitDTO> currencyDTOByMap = CommonDataUtils.getCurrencyDTOByMap(cid, uid);

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        AtomicReference<Double> lengthTotalLocalAmount = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = reportDTOs
                .stream()
                .map(item -> {
                    Long transactionTypeId = MapUtils.getLong(item, "transactionTypeId", 0L);
                    TransactionTypeDTO transactionTypeDTO = transactionTypeDTOByMap.getOrDefault(transactionTypeId, null);

                    Long currencyId = MapUtils.getLong(item, "currencyId", 0L);
                    UnitDTO currencyDTO = currencyDTOByMap.getOrDefault(currencyId, null);

                    Integer cancelStatus = MapUtils.getInteger(item, "cancelStatus", null);
                    Long editFromId = MapUtils.getLong(item, "editFromId", null);
                    String cancelFromDocNumber = MapUtils.getString(item, "cancelFromDocNumber", null);
                    String editFromDocNumber = MapUtils.getString(item, "editFromDocNumber", null);

                    Map<String, Object> rowData = new LinkedHashMap<>(item);
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("cancelFromDocNumber", ObjectUtils.isNotEmpty(cancelFromDocNumber) ? cancelFromDocNumber : editFromDocNumber);
                    rowData.put("transactionStageName", ExcelUtils.getStateName(MapUtils.getInteger(rowData, "transactionStage", null)));
                    rowData.put("cancelStatusName", ExcelUtils.getStatusCancel(cancelStatus, editFromId));
                    rowData.put("transactionType", ObjectUtils.isNotEmpty(transactionTypeDTO)
                            ? (transactionTypeDTO.getTransactionTypeCode() + " - " + transactionTypeDTO.getTransactionTypeName())
                            : StringUtils.EMPTY);
                    rowData.put("currencyCode", ObjectUtils.isNotEmpty(currencyDTO)
                            ? currencyDTO.getCode()
                            : StringUtils.EMPTY);

                    BigDecimal valueTotalLocalAmount = getAmountInRowData(rowData, "totalLocalAmount", true);
                    rowData.put("totalLocalAmount", valueTotalLocalAmount);

                    lengthTotalLocalAmount.updateAndGet(v -> Math.max(v, amountDisplayLength(valueTotalLocalAmount)));

                    ExcelRow excelRow = new ExcelRow();
                    excelRow.setStyle(styleAlignLeft);
                    excelRow.setData(rowData);

                    return excelRow;
                })
                .collect(Collectors.toList());

        // Style Width Header
        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("description", 40D);
        styleWidthRow.put("totalLocalAmount", lengthTotalLocalAmount.get());

        List<ExcelHeader> excelHeaders = renderExcelHeaderTransactionHeader(styleWidthRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    /**
     * Quản lý giao dịch kế toán tổng hợp ---> Tách đối ứng
     */
    public ResponseEntity<?> exportDataDocumentOffsetting(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.not_input);
        }

        GLReportRequest reportRequest = convertJsonToDTO(jsonData);

        List<DocumentOffsettingDTO> listDTOs = repo.findAllByCompanyIdAndIds(cid, reportRequest.getGlTransHeaderIds())
                .orElse(Collections.emptyList());

        if (ObjectUtils.isEmpty(listDTOs)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_data);
        }

        // Lay du lieu Loai tien Map theo ID
        Map<Long, UnitDTO> currencyDTOByMap = CommonDataUtils.getCurrencyDTOByMap(cid, uid);

        // Lay du lieu Ky hach toan Map theo ID
        Map<Long, PeriodDTO> periodDTOByMap = CommonDataUtils.getPeriodDTOByMap(cid, uid);

        // Lay du lieu Loai tai lieu Map theo ID
        Map<Long, DocumentTypeDTO> documentTypeDTOByMap = CommonDataUtils.getDocumentTypeDTOByMap(cid, uid);

        // Lay du lieu nam tai chinh Map theo ID
        Map<Long, FiscalYearDTO> fiscalYearDTOByMap = CommonDataUtils.getFiscalYearDTOByMap(cid, uid);

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = listDTOs
                .stream()
                .map(item -> {
                    UnitDTO currencyDTO = currencyDTOByMap.getOrDefault(item.getCurrencyId(), new UnitDTO());
                    PeriodDTO periodDTO = periodDTOByMap.getOrDefault(item.getPeriodId(), new PeriodDTO());
                    DocumentTypeDTO documentTypeDTO = documentTypeDTOByMap.getOrDefault(item.getDocumentTypeId(), new DocumentTypeDTO());
                    FiscalYearDTO fiscalYearDTO = fiscalYearDTOByMap.getOrDefault(item.getFiscalYearId(), new FiscalYearDTO());

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("documentNumber", item.getDocumentNumber());
                    rowData.put("fiscalYear", fiscalYearDTO.getFiscalYear());
                    rowData.put("periodName", periodDTO.getPeriodName());
                    rowData.put("postingDate", ExcelUtils.getDateString(item.getPostingDate()));
                    rowData.put("documentTypeName", documentTypeDTO.getTypeName());
                    rowData.put("description", item.getDescription());
                    rowData.put("currencyName", currencyDTO.getCode());
                    rowData.put("statusOffsettingName", ExcelUtils.getStatusOffsettingName(item.getStatusOffsetting()));

                    ExcelRow excelRow = new ExcelRow();
                    excelRow.setStyle(styleAlignLeft);
                    excelRow.setData(rowData);

                    return excelRow;
                })
                .collect(Collectors.toList());

        // Style Width Header
        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("description", 50D);

        List<ExcelHeader> excelHeaders = renderExcelHeaderDocumentOffsetting(styleWidthRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    private List<ExcelHeader> renderExcelHeaderReportGeneralLedger(Map<String, Object> styleWidthRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        // Custom style align trai
        Map<String, Object> styleWithAlignLeft = new HashMap<>();
        styleWithAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);
        styleWithAlignLeft.put("widthRow", styleWidthRow);

        // Custom style align phai
        Map<String, Object> styleWidthAlignRight = new HashMap<>();
        styleWidthAlignRight.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleWidthAlignRight.put("widthRow", styleWidthRow);

        renderHeaderExcel.put("accountingDate", new ExcelHeaderDTO("Ngày hạch toán", styleAlignLeft));
        renderHeaderExcel.put("documentDate", new ExcelHeaderDTO("Ngày chứng từ", styleAlignLeft));
        renderHeaderExcel.put("documentType", new ExcelHeaderDTO("Loại chứng từ", styleAlignLeft));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
        renderHeaderExcel.put("generalDescription", new ExcelHeaderDTO("Diễn giải", styleWithAlignLeft));
        renderHeaderExcel.put("account", new ExcelHeaderDTO("Tài khoản", styleAlignLeft));
        renderHeaderExcel.put("offsetAccount", new ExcelHeaderDTO("Tài khoản đối ứng", styleAlignLeft));
        renderHeaderExcel.put("amountOwed", new ExcelHeaderDTO("Số tiền nợ", styleWidthAlignRight));
        renderHeaderExcel.put("amountOwned", new ExcelHeaderDTO("Số tiền có", styleWidthAlignRight));
        renderHeaderExcel.put("referenceDocument", new ExcelHeaderDTO("Tham chiếu", styleAlignLeft));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    private List<ExcelHeader> renderExcelHeaderTransactionHeader(Map<String, Object> styleWidthRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        // Custom style align phai
        Map<String, Object> styleWidthAlignRight = new HashMap<>();
        styleWidthAlignRight.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleWidthAlignRight.put("widthRow", styleWidthRow);

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("index", styleAlignLeft));
        renderHeaderExcel.put("transactionStageName", new ExcelHeaderDTO("Trạng thái", styleAlignLeft));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
//        renderHeaderExcel.put("printFormatNumber", new ExcelHeaderDTO("Số chứng từ in", styleAlignLeft));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày hạch toán", styleAlignLeft));
        renderHeaderExcel.put("transactionType", new ExcelHeaderDTO("Loại giao dịch", styleAlignLeft));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("totalLocalAmount", new ExcelHeaderDTO("Tổng phát sinh", styleWidthAlignRight));
        renderHeaderExcel.put("currencyCode", new ExcelHeaderDTO("Loại tiền", styleAlignLeft));
        renderHeaderExcel.put("cancelFromDocNumber", new ExcelHeaderDTO("Số chứng từ bị hủy/điều chỉnh", styleAlignLeft));
        renderHeaderExcel.put("cancelStatusName", new ExcelHeaderDTO("Trạng thái chứng từ", styleAlignLeft));
        renderHeaderExcel.put("referenceDocument", new ExcelHeaderDTO("Tham chiếu", styleAlignLeft));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }


    private List<ExcelHeader> renderExcelHeaderDocumentOffsetting(Map<String, Object> styleWidthRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        // Custom style align trai
        Map<String, Object> styleWithAlignLeft = new HashMap<>();
        styleWithAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);
        styleWithAlignLeft.put("widthRow", styleWidthRow);

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("index", styleAlignLeft));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
        renderHeaderExcel.put("fiscalYear", new ExcelHeaderDTO("Năm tài chính", styleAlignLeft));
        renderHeaderExcel.put("periodName", new ExcelHeaderDTO("Kỳ hạch toán", styleAlignLeft));
        renderHeaderExcel.put("postingDate", new ExcelHeaderDTO("Ngày hạch toán", styleAlignLeft));
        renderHeaderExcel.put("documentTypeName", new ExcelHeaderDTO("Loại chứng từ", styleAlignLeft));
        renderHeaderExcel.put("description", new ExcelHeaderDTO("Diễn giải", styleWithAlignLeft));
        renderHeaderExcel.put("currencyName", new ExcelHeaderDTO("Loại tiền", styleAlignLeft));
        renderHeaderExcel.put("statusOffsettingName", new ExcelHeaderDTO("Trạng thái", styleAlignLeft));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    private BigDecimal getAmountInRowData(Map<String, Object> rowData, String key, boolean isAbs) {
        String value = MapUtils.getString(rowData, key, StringUtils.EMPTY);
        if (ObjectUtils.isNotEmpty(value)) {
            BigDecimal amount = new BigDecimal(value);
            return isAbs ? amount.abs() : amount;
        }
        return null;
    }

    private static int amountDisplayLength(BigDecimal amount) {
        String formatted = amount != null ? CommonUtils.formatAmount(amount) : null;
        return formatted != null ? formatted.length() : 0;
    }

    private GLGeneralLedgerReq convertJsonToRequest(String jsonData) {
        GLGeneralLedgerReq reportRequest = ExcelUtils.convertJsonToDTO(jsonData, GLGeneralLedgerReq.class);

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_file);
        }

        return reportRequest;
    }

    private GLReportRequest convertJsonToDTO(String jsonData) {
        GLReportRequest reportRequest = ExcelUtils.convertJsonToDTO(jsonData, GLReportRequest.class);

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.common_export_not_found_file);
        }

        return reportRequest;
    }
    private ResponseEntity<?> processExportDataV2(Map<Long, String> mapSegment, MultipartFile file,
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

        // NẾU KHÔNG CÓ FILE TEMPLATE -> TẠO MỚI BẰNG ASPOSE
        if (inputStream == null) {
            com.aspose.cells.Workbook asposeWorkbook = new com.aspose.cells.Workbook();

            // TẠO HEADER REPORT bằng Aspose
            createReportHeaderAspose(asposeWorkbook, listDataFieldsTemplate);

            // Ghi ra ByteArrayOutputStream
            ByteArrayOutputStream tempOutputStream = new ByteArrayOutputStream();
            asposeWorkbook.save(tempOutputStream, com.aspose.cells.SaveFormat.XLSX);
            asposeWorkbook.dispose();

            // Chuyển thành InputStream
            inputStream = new ByteArrayInputStream(tempOutputStream.toByteArray());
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
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);
        // Tao cac cot
        // Cai nay tu tao kieu gi ra List<ExcelColumn> tuong ung voi cac cot trong file excel
        List<ExcelHeader> listHeader;
        switch (typeReport) {
            case TYPE_REPORT_1:
                listHeader = renderExcelHeaderGeneralLedger(mapSegment);
                excelSheet.setHeaders(listHeader);
                ExcelUtils.setupExcelSheet(
                        excelSheet, listHeader, listResult,
                        styleAlignLeft, "stt"
                );
                break;
            default:
                throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.report_not_found);
        }
        List<ExcelSheet> excelSheets = List.of(excelSheet);
        // Goi ham xu ly export
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream tempDataOutputStream = new ByteArrayOutputStream();
        // Export data vào Excel trước (luôn là XLSX)
        processor.createTemplate(inputStream, excelSheets, tempDataOutputStream, SaveFormat.XLSX);
        // ===== THÊM FOOTER VÀO WORKBOOK =====
        com.aspose.cells.Workbook finalWorkbook = null;
        try {
            // Load workbook đã có data
            finalWorkbook = new com.aspose.cells.Workbook(
                    new ByteArrayInputStream(tempDataOutputStream.toByteArray())
            );
            // Tính startRow cho footer
            com.aspose.cells.Worksheet sheet = finalWorkbook.getWorksheets().get(0);
            int lastDataRow = sheet.getCells().getMaxDataRow();

            // Thêm footer
            createReportFooter(finalWorkbook, listDataFieldsTemplate, lastDataRow + 1);

        } catch (Exception e) {
            LOGGER.error("Error adding footer: " + e.getMessage());
            throw e;
        }

        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);

        switch (type) {
            case "pdf":
                PdfSaveOptions pdfOptions = new PdfSaveOptions();
                pdfOptions.setAllColumnsInOnePagePerSheet(true);
                for (int i = 0; i < finalWorkbook.getWorksheets().getCount(); i++) {
                    Worksheet ws = finalWorkbook.getWorksheets().get(i);
                    ws.autoFitRows(); // căn dòng theo text
                    ws.getPageSetup().setFitToPagesWide(1);
                    ws.getPageSetup().setFitToPagesTall(0);
                }
                finalWorkbook.save(byteArrayOutputStream, pdfOptions);
                headers.setContentDispositionFormData("attachment", "example.pdf");
                break;
            case "excel":
                finalWorkbook.save(byteArrayOutputStream, com.aspose.cells.SaveFormat.XLSX);
                headers.setContentDispositionFormData("attachment", "example.xlsx");
                break;
            default:
                throw new BusinessException(com.xdp.erp.accounting.utils.Constants.ValidationCode.type_not_found);
        }
        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }
    private List<ExcelHeader> renderExcelHeaderGeneralLedger(Map<Long, String> mapSegment) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        Map<String, Object> styleAlignLeft = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY
        );

        Map<String, Object> styleAlignRightNumber = Map.of(
                Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY,
                "isWrapText", false,
                "format", "#,##0",
                "width", 20d
        );

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("STT", styleAlignLeft));
        renderHeaderExcel.put("accountingDate", new ExcelHeaderDTO("Ngày hạch toán", styleAlignLeft));
        renderHeaderExcel.put("documentDate", new ExcelHeaderDTO("Ngày chứng từ", styleAlignLeft));
        renderHeaderExcel.put("documentType", new ExcelHeaderDTO("Loại chứng từ", styleAlignLeft));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
        renderHeaderExcel.put("generalDescription", new ExcelHeaderDTO("Diễn giải", styleAlignLeft));
        renderHeaderExcel.put("objectType", new ExcelHeaderDTO("Loại đối tượng", styleAlignLeft));
        renderHeaderExcel.put("objectCode", new ExcelHeaderDTO("Mã đối tượng", styleAlignLeft));
        renderHeaderExcel.put("objectName", new ExcelHeaderDTO("Tên đối tượng", styleAlignLeft));
        renderHeaderExcel.put("invoiceNumber", new ExcelHeaderDTO("Số hoá đơn", styleAlignLeft));
        renderHeaderExcel.put("account", new ExcelHeaderDTO("Tài khoản", styleAlignLeft));
        renderHeaderExcel.put("offsetAccount", new ExcelHeaderDTO("Tài khoản đối ứng", styleAlignLeft));
        renderHeaderExcel.put("amountOwed", new ExcelHeaderDTO("Số tiền nợ", styleAlignRightNumber));
        renderHeaderExcel.put("amountOwned", new ExcelHeaderDTO("Số tiền có", styleAlignRightNumber));
        renderHeaderExcel.put("referenceDocument", new ExcelHeaderDTO("Tham chiếu", styleAlignLeft));
        if (mapSegment != null && !mapSegment.isEmpty()) {
        mapSegment.forEach((key, value) -> {
            renderHeaderExcel.put(key.toString() , new ExcelHeaderDTO(value, styleAlignLeft));
        });
        }
        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }
}
