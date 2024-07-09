package com.xdp.erp.accounting.service.export;

import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.request.GLGeneralLedgerReq;
import com.xdp.erp.accounting.service.GlTransHeaderService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;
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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@Log4j2
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class GLTransHeaderService {

    GlTransHeaderService glTransHeaderService;

    /**
     * Sổ nhật ký chung
     */
    public ResponseEntity<?> exportDataGeneralLedger(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        GLGeneralLedgerReq reportRequest = convertJsonToDTO(jsonData);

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
        Map<String, Object> styleWithRow = new LinkedHashMap<>();
        styleWithRow.put("generalDescription", 45D);
        styleWithRow.put("amountOwed", lengthAmountOwed.get());
        styleWithRow.put("amountOwned", lengthAmountOwned.get());

        List<ExcelHeader> excelHeaders = renderExcelHeaderStatementIncome(styleWithRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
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

        renderHeaderExcel.put("accountingDate", new ExcelHeaderDTO("Ngày hạch toán", styleAlignLeft));
        renderHeaderExcel.put("documentDate", new ExcelHeaderDTO("Ngày chứng từ", styleAlignLeft));
        renderHeaderExcel.put("documentType", new ExcelHeaderDTO("Loại chứng từ", styleAlignLeft));
        renderHeaderExcel.put("documentNumber", new ExcelHeaderDTO("Số chứng từ", styleAlignLeft));
        renderHeaderExcel.put("generalDescription", new ExcelHeaderDTO("Diễn giải", styleWithAlignLeft));
        renderHeaderExcel.put("account", new ExcelHeaderDTO("Tài khoản", styleAlignLeft));
        renderHeaderExcel.put("offsetAccount", new ExcelHeaderDTO("Tài khoản đối ứng", styleAlignLeft));
        renderHeaderExcel.put("amountOwed", new ExcelHeaderDTO("Số tiền nợ", styleWithAlignRight));
        renderHeaderExcel.put("amountOwned", new ExcelHeaderDTO("Số tiền có", styleWithAlignRight));
        renderHeaderExcel.put("managementEntity", new ExcelHeaderDTO("Đối tượng quản trị", styleAlignLeft));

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

    private GLGeneralLedgerReq convertJsonToDTO(String jsonData) {
        GLGeneralLedgerReq reportRequest = ExcelUtils.convertJsonToDTO(jsonData, GLGeneralLedgerReq.class);

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException("common.export.not_found.file");
        }

        return reportRequest;
    }

}
