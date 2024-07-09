package com.xdp.erp.accounting.service.export;

import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.request.PrepaidExpenseAllocationReportRequest;
import com.xdp.erp.accounting.service.PrePaymentService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapUtils;
import io.vertx.core.json.JsonObject;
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
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@Log4j2
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class GLPrePaymentService {

    PrePaymentService prePaymentService;

    /**
     * Báo cáo phân bổ chi phí trả trước, doanh thu chưa thực hiện
     */
    public ResponseEntity<?> exportDataPrepaidAllocation(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        PrepaidExpenseAllocationReportRequest reportRequest = convertJsonToDTO(jsonData);

        List<Map<String, Object>> reportDTOs = prePaymentService.prepaidExpenseAllocationReport(cid, uid, reportRequest);

        if (ObjectUtils.isEmpty(reportDTOs)) {
            throw new BusinessException("common.export.not_found.data");
        }

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        Set<String> months = new HashSet<>();

        AtomicReference<Double> lengthPrepaymentSum = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthPreValue = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthValueEachMonth = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthTotalValueMonths = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthResidualValue = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = reportDTOs
                .stream()
                .map(item -> {
                    mergeData(item, months);

                    ExcelRow excelRow = new ExcelRow();

                    Map<String, Object> rowData = new LinkedHashMap<>(item);
                    rowData.put("stt", rowIndex.getAndIncrement());

                    String xPrepaymentSum = getAmountInRowData(rowData, "prepaymentSum");
                    rowData.put("prepaymentSum", xPrepaymentSum);

                    String xPreValue = getAmountInRowData(rowData, "preValue");
                    rowData.put("preValue", xPreValue);

                    String xValueEachMonth = getAmountInRowData(rowData, "valueEachMonth");
                    rowData.put("valueEachMonth", xValueEachMonth);

                    String xTotalValueMonths = getAmountInRowData(rowData, "totalValueMonths");
                    rowData.put("totalValueMonths", xTotalValueMonths);

                    String xResidualValue = getAmountInRowData(rowData, "residualValue");
                    rowData.put("residualValue", xResidualValue);

                    lengthPrepaymentSum.updateAndGet(v -> Math.max(v, xPrepaymentSum.length()));
                    lengthPreValue.updateAndGet(v -> Math.max(v, xPreValue.length()));
                    lengthValueEachMonth.updateAndGet(v -> Math.max(v, xValueEachMonth.length()));
                    lengthTotalValueMonths.updateAndGet(v -> Math.max(v, xTotalValueMonths.length()));
                    lengthResidualValue.updateAndGet(v -> Math.max(v, xResidualValue.length()));

                    excelRow.setStyle(styleAlignLeft);

                    String total = MapUtils.getString(rowData, "total", StringUtils.EMPTY);
                    if (ObjectUtils.isNotEmpty(total)) {
                        Map<String, Object> customStyle = Map.of(
                                "mergeColumn", 3,
                                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY,
                                Constants.FONT_STYLE_KEY, List.of("") // B, U, I
                        );
                        excelRow.setStyle(Map.of("code", customStyle));

                        rowData.put("code", total);
                    }

                    excelRow.setData(rowData);
                    return excelRow;
                })
                .collect(Collectors.toList());

        // Style Width Header
        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("generalDescription", 45D);
        styleWidthRow.put("prepaymentSum", lengthPrepaymentSum.get());
        styleWidthRow.put("preValue", lengthPreValue.get());
        styleWidthRow.put("valueEachMonth", lengthValueEachMonth.get());
        styleWidthRow.put("totalValueMonths", lengthTotalValueMonths.get());
        styleWidthRow.put("residualValue", lengthResidualValue.get());

        List<ExcelHeader> excelHeaders = renderExcelHeaderPrepaidAllocation(styleWidthRow, months);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    private List<ExcelHeader> renderExcelHeaderPrepaidAllocation(Map<String, Object> styleWidthRow, Set<String> months) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        // Custom style align phai
        Map<String, Object> styleWidthAlignRight = new HashMap<>();
        styleWidthAlignRight.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleWidthAlignRight.put("widthRow", styleWidthRow);

        renderHeaderExcel.put("code", new ExcelHeaderDTO("Mã CTPB", styleAlignLeft));
        renderHeaderExcel.put("name", new ExcelHeaderDTO("Tên CTPB", styleAlignLeft));
        renderHeaderExcel.put("unitName", new ExcelHeaderDTO("Loại tiền", styleAlignLeft));
        renderHeaderExcel.put("prepaymentSum", new ExcelHeaderDTO("Tổng giá trị PB", styleWidthAlignRight));
        renderHeaderExcel.put("startDate", new ExcelHeaderDTO("Ngày bắt đầu phân bổ", styleAlignLeft));
        renderHeaderExcel.put("endDate", new ExcelHeaderDTO("Ngày Kết thúc phân bổ", styleAlignLeft));
        renderHeaderExcel.put("numPeriod", new ExcelHeaderDTO("Số kỳ phân bổ", styleAlignLeft));
        renderHeaderExcel.put("preValue", new ExcelHeaderDTO("Giá trị đã phân bổ đầu kỳ", styleWidthAlignRight));
        renderHeaderExcel.put("valueEachMonth", new ExcelHeaderDTO("Giá trị phân bổ hàng tháng", styleWidthAlignRight));

        List<ExcelHeaderChildDTO> excelHeaderChildDTOs = months
                .stream()
                .sorted()
                .map(x -> new ExcelHeaderChildDTO(x, x, styleWidthAlignRight))
                .collect(Collectors.toList());
        renderHeaderExcel.put("allocatedValueEachMonth", new ExcelHeaderDTO("Giá trị phân bổ từng tháng", excelHeaderChildDTOs, styleAlignLeft));

        renderHeaderExcel.put("totalValueMonths", new ExcelHeaderDTO("Tổng giá trị đã phân bổ cuối kỳ", styleWidthAlignRight));
        renderHeaderExcel.put("residualValue", new ExcelHeaderDTO("Giá trị còn lại", styleWidthAlignRight));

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

    private void mergeData(Map<String, Object> item, Set<String> months) {
        Object monthsObject = item.get("months");

        if (monthsObject instanceof List<?>) {
            List<?> listMonth = (List<?>) monthsObject;

            listMonth.stream()
                    .map(month -> {
                        if (month instanceof Map<?, ?>) {
                            return JsonObject.mapFrom(month).getMap();
                        } else {
                            return Collections.emptyMap();
                        }
                    })
                    .forEach(monthMap -> {
                        String fieldName = MapUtils.getString(monthMap, "name", StringUtils.EMPTY);
                        Object value = monthMap.get("value");

                        String newValue = StringUtils.EMPTY;
                        if (ObjectUtils.isNotEmpty(value)) {
                            BigDecimal amount = new BigDecimal(value.toString());
                            newValue = CommonUtils.formatAmount(amount.abs());
                        }

                        item.put(fieldName, newValue);
                        months.add(fieldName);
                    });
        } else if (monthsObject instanceof Map<?, ?>) {
            Map<String, Object> monthMap = JsonObject.mapFrom(monthsObject).getMap();
            String fieldName = MapUtils.getString(monthMap, "name", StringUtils.EMPTY);
            Object value = monthMap.get("value");

            String newValue = StringUtils.EMPTY;
            if (ObjectUtils.isNotEmpty(value)) {
                BigDecimal amount = new BigDecimal(value.toString());
                newValue = CommonUtils.formatAmount(amount.abs());
            }

            item.put(fieldName, newValue);
            months.add(fieldName);
        }
    }

    private PrepaidExpenseAllocationReportRequest convertJsonToDTO(String jsonData) {
        PrepaidExpenseAllocationReportRequest reportRequest = ExcelUtils.convertJsonToDTO(jsonData, PrepaidExpenseAllocationReportRequest.class);

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException("common.export.not_found.file");
        }

        return reportRequest;
    }

}
