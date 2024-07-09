package com.xdp.erp.accounting.service.export;

import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
import com.xdp.erp.accounting.request.GLGeneralLedgerReq;
import com.xdp.erp.accounting.request.export.GLReportRequest;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.service.GlTransHeaderService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;
import com.xdp.erp.md.share.dto.CurrencyDTO;
import com.xdp.erp.md.share.dto.TransactionTypeDTO;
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
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@Log4j2
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class GLTransHeaderService {

    GlTransHeaderRepo repo;
    GlTransHeaderService glTransHeaderService;
    ErpMdModuleService erpMdModuleService;

    /**
     * Sổ nhật ký chung
     */
    public ResponseEntity<?> exportDataGeneralLedger(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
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
                    ExcelRow excelRow = new ExcelRow();

                    Map<String, Object> rowData = new LinkedHashMap<>(item);
                    rowData.put("stt", rowIndex.getAndIncrement());

                    String valueAmountOwed = getAmountInRowData(rowData, "amountOwed");
                    rowData.put("amountOwed", valueAmountOwed);

                    String valueAmountOwned = getAmountInRowData(rowData, "amountOwned");
                    rowData.put("amountOwned", valueAmountOwned);

                    lengthAmountOwed.updateAndGet(v -> Math.max(v, valueAmountOwed.length()));
                    lengthAmountOwned.updateAndGet(v -> Math.max(v, valueAmountOwned.length()));

                    excelRow.setStyle(styleAlignLeft);
                    excelRow.setData(rowData);
                    return excelRow;
                })
                .collect(Collectors.toList());

        // Style Width Header
        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("generalDescription", 45D);
        styleWidthRow.put("amountOwed", lengthAmountOwed.get());
        styleWidthRow.put("amountOwned", lengthAmountOwned.get());

        List<ExcelHeader> excelHeaders = renderExcelHeaderGeneralLedger(styleWidthRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    /**
     * Danh sách giao dịch kế toán tổng hợp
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

        // Lay du lieu Loai giao dich Map theo ID
        Map<Long, TransactionTypeDTO> transactionTypeDTOByMap = getTransactionTypeDTOByMap(cid, uid);

        // Lay du lieu Loai tien Map theo ID
        Map<Long, CurrencyDTO> currencyDTOByMap = getCurrencyDTOByMap(cid, uid);

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        AtomicReference<Double> lengthTotalLocalAmount = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = reportDTOs
                .stream()
                .map(item -> {
                    Long transactionTypeId = MapUtils.getLong(item, "transactionTypeId", 0L);
                    TransactionTypeDTO transactionTypeDTO = transactionTypeDTOByMap
                            .getOrDefault(transactionTypeId, new TransactionTypeDTO());

                    Long currencyId = MapUtils.getLong(item, "currencyId", 0L);
                    CurrencyDTO currencyDTO = currencyDTOByMap
                            .getOrDefault(currencyId, new CurrencyDTO());

                    ExcelRow excelRow = new ExcelRow();

                    Map<String, Object> rowData = new LinkedHashMap<>(item);
                    rowData.put("stt", rowIndex.getAndIncrement());

                    rowData.put("transactionStageName", getStatusTransStage(MapUtils.getInteger(rowData, "transactionStage", null)));
                    rowData.put("cancelStatusName", getStatusCancel(MapUtils.getInteger(rowData, "cancelStatus", null)));
                    rowData.put("transactionType",
                            transactionTypeDTO.getTransactionTypeCode() + " - " + transactionTypeDTO.getTransactionTypeName()
                    );
                    rowData.put("currencyCode", currencyDTO.getCurrencyCode());

                    String valueTotalLocalAmount = getAmountInRowData(rowData, "totalLocalAmount");
                    rowData.put("totalLocalAmount", valueTotalLocalAmount);

                    lengthTotalLocalAmount.updateAndGet(v -> Math.max(v, valueTotalLocalAmount.length()));

                    excelRow.setStyle(styleAlignLeft);
                    excelRow.setData(rowData);
                    return excelRow;
                })
                .collect(Collectors.toList());

        // Style Width Header
        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("description", 45D);
        styleWidthRow.put("totalLocalAmount", lengthTotalLocalAmount.get());

        List<ExcelHeader> excelHeaders = renderExcelHeaderTransactionHeader(styleWidthRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    private List<ExcelHeader> renderExcelHeaderGeneralLedger(Map<String, Object> styleWidthRow) {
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

    private String getAmountInRowData(Map<String, Object> rowData, String key) {
        String value = MapUtils.getString(rowData, key, StringUtils.EMPTY);
        if (ObjectUtils.isNotEmpty(value)) {
            BigDecimal amount = new BigDecimal(value);
            value = CommonUtils.formatAmount(amount.abs());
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

    private Map<Long, TransactionTypeDTO> getTransactionTypeDTOByMap(Long cid, String uid) {
        List<TransactionTypeDTO> transactionTypeDTOs = erpMdModuleService.getTransactionTypeDTOs(cid, uid);
        return CommonUtils.collectToMap(
                transactionTypeDTOs,
                TransactionTypeDTO::getId,
                Function.identity(),
                Comparator.comparing(TransactionTypeDTO::getCreateDate).reversed()
        );
    }

    private Map<Long, CurrencyDTO> getCurrencyDTOByMap(Long cid, String uid) {
        List<CurrencyDTO> currencyDTOs = erpMdModuleService.getAllCurrencyByCid(cid, uid);
        return CommonUtils.collectToMap(
                currencyDTOs,
                CurrencyDTO::getId,
                Function.identity(),
                Comparator.comparing(CurrencyDTO::getCreateDate).reversed()
        );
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

}
