package com.xdp.erp.accounting.service.export;

import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.dto.DocumentOffsettingDTO;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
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
import com.xdp.erp.md.share.dto.*;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapUtils;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class GLTransHeaderService {

    GlTransHeaderRepo repo;
    GlTransHeaderService glTransHeaderService;
    ErpMdModuleService erpMdModuleService;
    DecimalFormat formatter = new DecimalFormat("#,###.##");

    /**
     * Sổ nhật ký chung
     */
    public ResponseEntity<?> exportDataReportGeneralLedger(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        GLGeneralLedgerReq reportRequest = convertJsonToRequest(jsonData);

        List<Map<String, Object>> reportDTOs = glTransHeaderService.GLGeneralLedger(cid, uid, reportRequest);

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        AtomicReference<Double> lengthAmountOwed = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthAmountOwned = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = reportDTOs
                .stream()
                .map(item -> {
                    Map<String, Object> rowData = new LinkedHashMap<>(item);
                    rowData.put("stt", rowIndex.getAndIncrement());

                    BigDecimal amountOwed  = (BigDecimal) item.get("amountOwed");
                    String valueAmountOwed = getAmountInRowData(rowData, "amountOwed", false);
                    rowData.put("amountOwed", ObjectUtils.isNotEmpty(amountOwed) && !ExcelUtils.shouldDisplayBlank(amountOwed) ? formatter.format(amountOwed.abs().stripTrailingZeros()) : null);

                    BigDecimal amountOwned  = (BigDecimal) item.get("amountOwned");
                    String valueAmountOwned = getAmountInRowData(rowData, "amountOwned", false);
                    rowData.put("amountOwned", ObjectUtils.isNotEmpty(amountOwned) && !ExcelUtils.shouldDisplayBlank(amountOwned) ? formatter.format(amountOwned.abs().stripTrailingZeros()) : null);

                    lengthAmountOwed.updateAndGet(v -> Math.max(v, valueAmountOwed.length()));
                    lengthAmountOwned.updateAndGet(v -> Math.max(v, valueAmountOwned.length()));

                    ExcelRow excelRow = new ExcelRow();
                    excelRow.setStyle(styleAlignLeft);
                    excelRow.setData(rowData);

                    return excelRow;
                })
                .collect(Collectors.toList());

        // Style Width Header
        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("generalDescription", 40D);
        styleWidthRow.put("amountOwed", lengthAmountOwed.get());
        styleWidthRow.put("amountOwned", lengthAmountOwned.get());

        List<ExcelHeader> excelHeaders = renderExcelHeaderReportGeneralLedger(styleWidthRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        String companyName = "", companyAddress = "", currencyName = "";

        Map<String, Object> companyCodeDTO = erpMdModuleService.getCompanyById(cid, uid);

        if(companyCodeDTO != null) {
            CurrencyDTO currencyDTO = erpMdModuleService.findCurrencyDTOById(cid, uid, (Long) companyCodeDTO.get("localCurrencyId"));
            companyName = (companyCodeDTO.get("companyName") == null) ? "" : (String) companyCodeDTO.get("companyName");
            companyAddress = (companyCodeDTO.get("address") == null) ? "" : (String) companyCodeDTO.get("address");
            currencyName = currencyDTO.getCurrencyName();

        }

        listDataFieldsTemplate.put("companyName", companyName);
        listDataFieldsTemplate.put("companyAddress", companyAddress);
        listDataFieldsTemplate.put("localCurrency", currencyName);
        listDataFieldsTemplate.put("reportName", ConstantsAccounting.getLocalisedText("public-diary"));
        listDataFieldsTemplate.put("createDate", DateTimeUtils.getDateTimeNow());
        listDataFieldsTemplate.put("fromDate", DateTimeUtils.convertDateToString(reportRequest.getFromDate(), DateTimeUtils.FORMAT_4));
        listDataFieldsTemplate.put("toDate", DateTimeUtils.convertDateToString(reportRequest.getToDate(), DateTimeUtils.FORMAT_4));

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    /**
     * Quản lý giao dịch kế toán tổng hợp ---> Danh sách giao dịch
     */
    public ResponseEntity<?> exportDataTransactionHeader(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        GLReportRequest reportRequest = convertJsonToDTO(jsonData);

        List<Map<String, Object>> reportDTOs = repo.exportTransHeaderGL(cid, reportRequest.getGlTransHeaderIds());

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        // Sap xep theo thu tu So truoc Chu sau, theo dinh dang giam dan
        // CommonUtils.sortListByField(reportDTOs, item -> MapUtils.getString(item, "printFormatNumber", StringUtils.EMPTY), false);

        // Lay du lieu Loai giao dich Map theo ID
        Map<Long, TransactionTypeDTO> transactionTypeDTOByMap = CommonDataUtils.getTransactionTypeDTOByMap(cid, uid);

        // Lay du lieu Loai tien Map theo ID
        Map<Long, CurrencyDTO> currencyDTOByMap = CommonDataUtils.getCurrencyDTOByMap(cid, uid);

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
                    CurrencyDTO currencyDTO = currencyDTOByMap.getOrDefault(currencyId, null);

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
                            ? currencyDTO.getCurrencyCode()
                            : StringUtils.EMPTY);

                    String valueTotalLocalAmount = getAmountInRowData(rowData, "totalLocalAmount", true);
                    rowData.put("totalLocalAmount", valueTotalLocalAmount);

                    lengthTotalLocalAmount.updateAndGet(v -> Math.max(v, valueTotalLocalAmount.length()));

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
            throw new BusinessException("not-input");
        }

        GLReportRequest reportRequest = convertJsonToDTO(jsonData);
        String sortField = reportRequest.getSortField() != null ? reportRequest.getSortField() : "postingDate";
        boolean sortOrder = reportRequest.getSortOrder().equals("asc");

        List<Map<String, Object>> reportDTOs = repo.exportTransHeaderGL(cid, reportRequest.getGlTransHeaderIds());

        if(reportRequest.getSortField() != null && reportRequest.getSortOrder() != null) {
            CommonUtils.sortListByField(reportDTOs, item -> MapUtils.getString(item, sortField, StringUtils.EMPTY), sortOrder);
        }

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        // Sap xep theo thu tu So truoc Chu sau, theo dinh dang giam dan
        // CommonUtils.sortListByField(reportDTOs, item -> MapUtils.getString(item, "printFormatNumber", StringUtils.EMPTY), false);

        // Lay du lieu Loai giao dich Map theo ID
        Map<Long, TransactionTypeDTO> transactionTypeDTOByMap = CommonDataUtils.getTransactionTypeDTOByMap(cid, uid);

        // Lay du lieu Loai tien Map theo ID
        Map<Long, CurrencyDTO> currencyDTOByMap = CommonDataUtils.getCurrencyDTOByMap(cid, uid);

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
                    CurrencyDTO currencyDTO = currencyDTOByMap.getOrDefault(currencyId, null);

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
                            ? currencyDTO.getCurrencyCode()
                            : StringUtils.EMPTY);

                    String valueTotalLocalAmount = getAmountInRowData(rowData, "totalLocalAmount", true);
                    rowData.put("totalLocalAmount", valueTotalLocalAmount);

                    lengthTotalLocalAmount.updateAndGet(v -> Math.max(v, valueTotalLocalAmount.length()));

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
            throw new BusinessException("not-input");
        }

        GLReportRequest reportRequest = convertJsonToDTO(jsonData);

        List<DocumentOffsettingDTO> listDTOs = repo.findAllByCompanyIdAndIds(cid, reportRequest.getGlTransHeaderIds())
                .orElse(Collections.emptyList());

        if (ObjectUtils.isEmpty(listDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        // Lay du lieu Loai tien Map theo ID
        Map<Long, CurrencyDTO> currencyDTOByMap = CommonDataUtils.getCurrencyDTOByMap(cid, uid);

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
                    CurrencyDTO currencyDTO = currencyDTOByMap.getOrDefault(item.getCurrencyId(), new CurrencyDTO());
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
                    rowData.put("currencyName", currencyDTO.getCurrencyCode());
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
        renderHeaderExcel.put("managementEntity", new ExcelHeaderDTO("Đối tượng quản trị", styleAlignLeft));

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
        renderHeaderExcel.put("printFormatNumber", new ExcelHeaderDTO("Số chứng từ in", styleAlignLeft));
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

    private String getAmountInRowData(Map<String, Object> rowData, String key, boolean isAbs) {
        String value = MapUtils.getString(rowData, key, StringUtils.EMPTY);
        if (ObjectUtils.isNotEmpty(value)) {
            BigDecimal amount = new BigDecimal(value);
            value = CommonUtils.formatAmount(isAbs ? amount.abs() : amount);
        }
        return value;
    }

    private GLGeneralLedgerReq convertJsonToRequest(String jsonData) {
        GLGeneralLedgerReq reportRequest = ExcelUtils.convertJsonToDTO(jsonData, GLGeneralLedgerReq.class);

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException("common.export.not_found.file");
        }

        return reportRequest;
    }

    private GLReportRequest convertJsonToDTO(String jsonData) {
        GLReportRequest reportRequest = ExcelUtils.convertJsonToDTO(jsonData, GLReportRequest.class);

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException("common.export.not_found.file");
        }

        return reportRequest;
    }

}
