package com.xdp.erp.accounting.service.export;

import com.xdp.document.utils.Constants;
import com.xdp.erp.accounting.model.PrePayment;
import com.xdp.erp.accounting.model.PrePaymentHis;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.repo.PrePaymentHisRepo;
import com.xdp.erp.accounting.repo.PrePaymentRepo;
import com.xdp.erp.accounting.request.PrepaidExpenseAllocationReportRequest;
import com.xdp.erp.accounting.request.export.GLReportRequest;
import com.xdp.erp.accounting.service.PrePaymentService;
import com.xdp.erp.accounting.utils.CommonDataUtils;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.SortUtils;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderChildDTO;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;
import com.xdp.erp.md.share.dto.CurrencyDTO;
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

import static com.xdp.erp.accounting.utils.FormatMoney.formatValue;

@Service
@RequiredArgsConstructor
@Transactional
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class GLPrePaymentService {

    PrePaymentRepo repo;
    PrePaymentHisRepo prePaymentHisRepo;
    PrePaymentService prePaymentService;

    /**
     * Báo cáo phân bổ chi phí trả trước, doanh thu chưa thực hiện
     */
    public ResponseEntity<?> exportDataReportPrepaidAllocation(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        PrepaidExpenseAllocationReportRequest reportRequest = convertJsonToRequest(jsonData);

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
        AtomicReference<Double> lengthEndValue = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthResidualValue = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthTotalValueMonths = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = reportDTOs
                .stream()
                .map(item -> {
                    mergeData(item, months);

                    Map<String, Object> rowData = new LinkedHashMap<>(item);
                    rowData.put("stt", rowIndex.getAndIncrement());

                    String xPrepaymentSum = getAmountInRowData(rowData, "prepaymentSum");
                    rowData.put("prepaymentSum", xPrepaymentSum);

                    String xPreValue = getAmountInRowData(rowData, "preValue");
                    rowData.put("preValue", xPreValue);

                    String xValueEachMonth = getAmountInRowData(rowData, "valueEachMonth");
                    rowData.put("valueEachMonth", xValueEachMonth);

                    String xEndValue = getAmountInRowData(rowData, "endValue");
                    rowData.put("endValue", xEndValue);

                    String xResidualValue = getAmountInRowData(rowData, "residualValue");
                    rowData.put("residualValue", xResidualValue);

                    String xTotalValueMonths = MapUtils.getString(rowData, "totalValueMonths", StringUtils.EMPTY);

                    lengthPrepaymentSum.updateAndGet(v -> Math.max(v, xPrepaymentSum.length()));
                    lengthPreValue.updateAndGet(v -> Math.max(v, xPreValue.length()));
                    lengthValueEachMonth.updateAndGet(v -> Math.max(v, xValueEachMonth.length()));
                    lengthEndValue.updateAndGet(v -> Math.max(v, xEndValue.length()));
                    lengthResidualValue.updateAndGet(v -> Math.max(v, xResidualValue.length()));
                    lengthTotalValueMonths.updateAndGet(v -> Math.max(v, xTotalValueMonths.length()));

                    String total = MapUtils.getString(rowData, "total", StringUtils.EMPTY);
                    Map<String, Object> mapStyle = new LinkedHashMap<>();
                    if (ObjectUtils.isNotEmpty(total)) {
                        Map<String, Object> customStyle = Map.of(
                                "mergeColumn", 3,
                                Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY,
                                Constants.FONT_STYLE_KEY, List.of("B") // B, U, I
                        );
                        mapStyle.put("code", customStyle);
                        rowData.put("code", total);
                    }

                    Map<String, Object> customStyle = Map.of(
                            Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY,
                            Constants.FONT_STYLE_KEY, List.of("B") // B, U, I
                    );
                    mapStyle.put("endValue", customStyle);

                    ExcelRow excelRow = new ExcelRow();
                    excelRow.setStyle(mapStyle);
                    excelRow.setData(rowData);

                    return excelRow;
                })
                .collect(Collectors.toList());

        // Style Width Header
        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("generalDescription", 40D);
        styleWidthRow.put("prepaymentSum", lengthPrepaymentSum.get());
        styleWidthRow.put("preValue", lengthPreValue.get());
        styleWidthRow.put("valueEachMonth", lengthValueEachMonth.get());
        styleWidthRow.put("endValue", lengthEndValue.get());
        styleWidthRow.put("residualValue", lengthResidualValue.get());
        styleWidthRow.put("totalMonth", lengthTotalValueMonths.get());

        List<ExcelHeader> excelHeaders = renderExcelHeaderReportPrepaidAllocation(styleWidthRow, months);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    /**
     * Quản lý giao dịch kế toán tổng hợp ---> Phân bổ
     */
    public ResponseEntity<?> exportDataPrepaidAllocation(Long cid, String uid, MultipartFile file, String jsonData) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        GLReportRequest reportRequest = convertJsonToDTO(jsonData);

        List<PrePayment> listEntities = repo.findAllByCompanyIdAndIds(cid, reportRequest.getGlPrePaymentIds())
                .orElse(Collections.emptyList());

        if (ObjectUtils.isEmpty(listEntities)) {
            throw new BusinessException("common.export.not_found.data");
        }

        // Sap xep du lieu tang dan theo ma Code
        // listEntities.sort(Comparator.comparing(PrePayment::getPrepaymentCode, Comparator.nullsLast(String::compareTo)));

        // Lay du lieu Lich su thanh toan Map theo ID
        Map<Long, List<PrePaymentHis>> prePaymentHisByMap = getPrePaymentHisByMap(cid, reportRequest.getGlPrePaymentIds());

        // Lay du lieu So ke toan Map theo ID
        Map<Long, CurrencyDTO> currencyDTOByMap = CommonDataUtils.getCurrencyDTOByMap(cid, uid);

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        AtomicReference<Double> lengthPrepaymentSum = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthAllocationAmt = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);
        AtomicReference<Double> lengthAllocationRemain = new AtomicReference<>(Constants.DEFAULT_COLUMN_WIDTH);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = listEntities
                .stream()
                .map(item -> {
                    CurrencyDTO currencyDTO = currencyDTOByMap.getOrDefault(item.getCurrencyId(), null);

                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("statusName", ExcelUtils.getStatusName(item.getAllowStatus()));
                    rowData.put("prepaymentCode", item.getPrepaymentCode());
                    rowData.put("prepaymentName", item.getPrepaymentName());
                    rowData.put("numPeriodAllo", item.getNumPeriodAllo());
                    rowData.put("startDate", ExcelUtils.getDateString(item.getStartDate()));
                    rowData.put("endDate", ExcelUtils.getDateString(item.getEndDate()));
                    rowData.put("currencyCode", ObjectUtils.isNotEmpty(currencyDTO)
                            ? currencyDTO.getCurrencyCode()
                            : StringUtils.EMPTY);

                    BigDecimal prepaymentSum = item.getPrepaymentSum().abs();
                    String xPrepaymentSum = CommonUtils.formatAmount(prepaymentSum);
                    rowData.put("prepaymentSum", xPrepaymentSum);

                    // So tien da phan bo
                    List<PrePaymentHis> prePaymentHis = prePaymentHisByMap.getOrDefault(item.getId(), new ArrayList<>());

                    BigDecimal allocationAmt = BigDecimal.ZERO;
                    allocationAmt = prePaymentHis.stream().map(PrePaymentHis::getAllowcationAmt).reduce(allocationAmt, BigDecimal::add);
                    String xAllocationAmt = CommonUtils.formatAmount(allocationAmt.abs());
                    rowData.put("allocationAmt", xAllocationAmt);

                    // So tien con lai
                    BigDecimal allocationRemain = prepaymentSum.subtract(allocationAmt);
                    String xAllocationRemain = CommonUtils.formatAmount(allocationRemain.abs());
                    rowData.put("allocationRemain", xAllocationRemain);

                    lengthPrepaymentSum.updateAndGet(v -> Math.max(v, xPrepaymentSum.length()));
                    lengthAllocationAmt.updateAndGet(v -> Math.max(v, xAllocationAmt.length()));
                    lengthAllocationRemain.updateAndGet(v -> Math.max(v, xAllocationRemain.length()));

                    ExcelRow excelRow = new ExcelRow();
                    excelRow.setStyle(styleAlignLeft);
                    excelRow.setData(rowData);

                    return excelRow;
                })
                .collect(Collectors.toList());

        // Style Width Header
        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("prepaymentName", 30D);
        styleWidthRow.put("prepaymentSum", lengthPrepaymentSum.get());
        styleWidthRow.put("allocationAmt", lengthAllocationAmt.get());
        styleWidthRow.put("allocationRemain", lengthAllocationRemain.get());

        List<ExcelHeader> excelHeaders = renderExcelHeaderPrepaidAllocation(styleWidthRow);

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    private List<ExcelHeader> renderExcelHeaderReportPrepaidAllocation(Map<String, Object> styleWidthRow, Set<String> months) {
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

        // Sắp xếp mảng dates và đẩy các chuỗi không phải ngày tháng xuống cuối
        List<String> newMonths = new ArrayList<>(months);
        SortUtils.sortAndMoveNonDates(newMonths);

        List<ExcelHeaderChildDTO> excelHeaderChildDTOs = newMonths
                .stream()
                .map(x -> new ExcelHeaderChildDTO(x, x.equalsIgnoreCase("totalMonth") ? "Tổng cộng" : x, styleWidthAlignRight))
                .collect(Collectors.toList());
        renderHeaderExcel.put("allocatedValueEachMonth", new ExcelHeaderDTO("Giá trị phân bổ từng tháng", excelHeaderChildDTOs, styleAlignLeft));

        renderHeaderExcel.put("endValue", new ExcelHeaderDTO("Tổng giá trị đã phân bổ cuối kỳ", styleWidthAlignRight));
        renderHeaderExcel.put("residualValue", new ExcelHeaderDTO("Giá trị còn lại", styleWidthAlignRight));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    private List<ExcelHeader> renderExcelHeaderPrepaidAllocation(Map<String, Object> styleWidthRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_LEFT_KEY);

        // Custom style align phai
        Map<String, Object> styleWidthAlignLeft = new HashMap<>();
        styleWidthAlignLeft.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleWidthAlignLeft.put("widthRow", styleWidthRow);

        // Custom style align phai
        Map<String, Object> styleWidthAlignRight = new HashMap<>();
        styleWidthAlignRight.put(Constants.ALIGN_KEY, Constants.ALIGN_RIGHT_KEY);
        styleWidthAlignRight.put("widthRow", styleWidthRow);

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("index", styleAlignLeft));
        renderHeaderExcel.put("statusName", new ExcelHeaderDTO("Trạng thái", styleAlignLeft));
        renderHeaderExcel.put("prepaymentCode", new ExcelHeaderDTO("Mã CTPB", styleAlignLeft));
        renderHeaderExcel.put("prepaymentName", new ExcelHeaderDTO("Tên công thức phân bổ", styleWidthAlignLeft));
        renderHeaderExcel.put("numPeriodAllo", new ExcelHeaderDTO("Số kỳ phân bổ", styleAlignLeft));
        renderHeaderExcel.put("startDate", new ExcelHeaderDTO("Ngày bắt đầu", styleAlignLeft));
        renderHeaderExcel.put("endDate", new ExcelHeaderDTO("Ngày kết thúc", styleAlignLeft));
        renderHeaderExcel.put("currencyCode", new ExcelHeaderDTO("Loại tiền", styleAlignLeft));
        renderHeaderExcel.put("prepaymentSum", new ExcelHeaderDTO("Tổng giá trị phân bổ", styleWidthAlignRight));
        renderHeaderExcel.put("allocationAmt", new ExcelHeaderDTO("Giá trị đã phân bổ", styleWidthAlignRight));
        renderHeaderExcel.put("allocationRemain", new ExcelHeaderDTO("Giá trị còn lại", styleWidthAlignRight));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    private String getAmountInRowData(Map<String, Object> rowData, String key) {
        String value = MapUtils.getString(rowData, key, StringUtils.EMPTY);
        if (ObjectUtils.isNotEmpty(value)) {
            BigDecimal amount = new BigDecimal(value);
            value = formatValue(amount.abs()) != null ? String.valueOf(formatValue(amount.abs())) : "";
        }
        return value;
    }

    private void mergeData(Map<String, Object> item, Set<String> months) {
        Object monthsObject = item.get("months");

        AtomicReference<Double> totalAmount = new AtomicReference<>(0D);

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
                            BigDecimal amount = new BigDecimal(value.toString()).abs();
                            newValue = CommonUtils.formatAmount(amount);

                            totalAmount.updateAndGet(v -> v + amount.doubleValue());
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
                BigDecimal amount = new BigDecimal(value.toString()).abs();
                newValue = CommonUtils.formatAmount(amount);

                totalAmount.updateAndGet(v -> v + amount.doubleValue());
            }

            item.put(fieldName, newValue);
            months.add(fieldName);
        }

        String totalValue = CommonUtils.formatAmount(BigDecimal.valueOf(totalAmount.get()));
        item.put("totalMonth", totalValue);
        months.add("totalMonth");
    }

    private Map<Long, List<PrePaymentHis>> getPrePaymentHisByMap(Long cid, Set<Long> ids) {
        List<PrePaymentHis> listPrePaymentHis = prePaymentHisRepo.findByCompanyIdAndIds(cid, ids).orElse(Collections.emptyList());
        return CommonUtils.groupingBy(listPrePaymentHis, PrePaymentHis::getPrepaymentId);
    }

    private PrepaidExpenseAllocationReportRequest convertJsonToRequest(String jsonData) {
        PrepaidExpenseAllocationReportRequest reportRequest = ExcelUtils.convertJsonToDTO(jsonData, PrepaidExpenseAllocationReportRequest.class);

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
