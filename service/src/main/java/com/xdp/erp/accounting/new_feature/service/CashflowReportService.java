package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.new_feature.dto.request.CashflowReportFilterReq;
import com.xdp.erp.accounting.new_feature.dto.response.*;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastDetailRepo;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHeaderRepo;
import com.xdp.erp.accounting.new_feature.utils.CashflowCommonUtils;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.SetOfBookDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import com.xdp.erp.accounting.new_feature.helper.CashflowBalanceResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CashflowReportService {

    private final CashflowForecastHeaderRepo headerRepo;
    private final CashflowForecastDetailRepo detailRepo;
    private final ErpMdModuleService erpMdModuleService;
    private final GlTransDetailsRepo glTransDetailsRepo;
    private final CashflowActualAmountService actualAmountService;
    private final OperationExpressionEvaluator operationEvaluator;

    @Autowired(required = false)
    private CashflowBalanceResolver cashflowBalanceResolver;

    private CashflowBalanceResolver getCashflowBalanceResolver() {
        if (this.cashflowBalanceResolver != null) {
            return this.cashflowBalanceResolver;
        }
        return new CashflowBalanceResolver(this.erpMdModuleService, this.glTransDetailsRepo);
    }

    private static final ZoneId VN_ZONE = CashflowCommonUtils.VN_ZONE;

    public CashflowReportMatrixResponse generateReport(Long cid, String uid, CashflowReportFilterReq req) {
        int reportYear = (req != null && req.getYear() != null) ? req.getYear() : LocalDate.now(VN_ZONE).getYear();
        String displayType = (req != null && StringUtils.hasText(req.getDisplayType())) ? req.getDisplayType().trim().toUpperCase() : "ALL";
        if (!Arrays.asList("ALL", "FORECAST", "ACTUAL").contains(displayType)) {
            displayType = "ALL";
        }

        // 1. Phân giải dải thời gian từ fromDate / toDate hoặc mặc định cả năm tài chính
        YearMonth parsedFrom = req != null ? DateTimeUtils.parseYearMonth(req.getFromDate()) : null;
        YearMonth parsedTo = req != null ? DateTimeUtils.parseYearMonth(req.getToDate()) : null;
        boolean hasCustomDateRange = (parsedFrom != null || parsedTo != null);

        YearMonth startYm;
        YearMonth endYm;
        if (hasCustomDateRange) {
            startYm = parsedFrom != null ? parsedFrom : YearMonth.of(reportYear, 1);
            endYm = parsedTo != null ? parsedTo : YearMonth.of(startYm.getYear(), 12);
            if (startYm.isAfter(endYm)) {
                YearMonth temp = startYm;
                startYm = endYm;
                endYm = temp;
            }
            reportYear = startYm.getYear();
        } else {
            startYm = YearMonth.of(reportYear, 1);
            endYm = YearMonth.of(reportYear, 12);
        }

        int currentMonth = 6;
        if (req != null && req.getCurrentMonth() != null && req.getCurrentMonth() >= 1 && req.getCurrentMonth() <= 12) {
            currentMonth = req.getCurrentMonth();
        } else {
            LocalDate today = LocalDate.now(VN_ZONE);
            if (today.getYear() == reportYear) {
                currentMonth = today.getMonthValue();
            }
        }

        // 2. Tạo danh sách các Cột Kỳ (Periods)
        List<CashflowReportPeriodDTO> periods = buildPeriods(startYm, endYm, hasCustomDateRange, currentMonth, reportYear);

        // Danh sách các kỳ tháng (loại trừ các cột lũy kế / tổng cộng)
        List<CashflowReportPeriodDTO> monthPeriods = periods.stream()
                .filter(p -> !Boolean.TRUE.equals(p.getIsCumulative()))
                .collect(Collectors.toList());

        // 3. Lấy cấu hình Danh mục Loại dòng tiền từ Master Data
        List<CashflowTypeDTO> allCashflowTypes = fetchCashflowTypes(cid, uid);

        // 4. Tải dữ liệu Dự báo cho dải thời gian báo cáo
        Instant rangeStart = startYm.atDay(1).atStartOfDay(VN_ZONE).toInstant();
        Instant rangeEnd = endYm.atEndOfMonth().atTime(23, 59, 59, 999999999).atZone(VN_ZONE).toInstant();

        List<CashflowForecastHeader> rangeHeaders;
        if (!hasCustomDateRange) {
            rangeHeaders = headerRepo.findHeadersInDateRangeAsc(cid, rangeStart, rangeEnd, "%/" + reportYear);
        } else {
            List<CashflowForecastHeader> fetched = headerRepo.findHeadersInDateRange(cid, rangeStart, rangeEnd);
            rangeHeaders = fetched != null ? new ArrayList<>(fetched) : new ArrayList<>();
            rangeHeaders.sort(Comparator.comparing(CashflowForecastHeader::getStartDate, Comparator.nullsLast(Comparator.naturalOrder())));
        }

        Map<YearMonth, List<CashflowForecastHeader>> headersByYm = new HashMap<>();
        for (CashflowForecastHeader h : rangeHeaders) {
            YearMonth hYm = CashflowCommonUtils.resolveYearMonthFromHeader(h);
            if (hYm != null && !hYm.isBefore(startYm) && !hYm.isAfter(endYm)) {
                headersByYm.computeIfAbsent(hYm, k -> new ArrayList<>()).add(h);
            }
        }

        // 5. Lấy toàn bộ Detail của các header trong dải
        List<Long> headerIds = rangeHeaders.stream().map(CashflowForecastHeader::getId).filter(Objects::nonNull).collect(Collectors.toList());
        List<CashflowForecastDetail> allDetails = !headerIds.isEmpty()
                ? detailRepo.findByForecastHeaderIdInAndStatusOrderBySortAsc(headerIds, 1)
                : Collections.emptyList();

        Map<Long, List<CashflowForecastDetail>> detailsByHeaderId = allDetails.stream()
                .filter(d -> d.getForecastHeaderId() != null)
                .collect(Collectors.groupingBy(CashflowForecastDetail::getForecastHeaderId));

        // 6. Tính toán Số Thực tế:
        // - Kỳ quá khứ đã đóng: Ưu tiên dùng d.getActualAmount() (Snapshot History) đã được chốt và lưu sẵn.
        // - Kỳ hiện tại đang mở hoặc chi tiết chưa có actualAmount (legacy data): gọi actualAmountService tính toán thời gian thực.
        YearMonth currentYm = YearMonth.now(VN_ZONE);
        Map<Long, CashflowForecastHeader> headersById = rangeHeaders.stream()
                .filter(h -> h.getId() != null)
                .collect(Collectors.toMap(CashflowForecastHeader::getId, h -> h, (a, b) -> a));

        List<CashflowForecastDetail> detailsToCalculate = new ArrayList<>();
        for (CashflowForecastDetail d : allDetails) {
            CashflowForecastHeader h = headersById.get(d.getForecastHeaderId());
            YearMonth hYm = h != null ? CashflowCommonUtils.resolveYearMonthFromHeader(h) : null;
            boolean isOpenPeriod = (hYm == null || !hYm.isBefore(currentYm));
            if (d.getActualAmount() == null) {
                detailsToCalculate.add(d);
            } else if (isOpenPeriod && StringUtils.hasText(d.getSource()) && !"[]".equals(d.getSource().trim())) {
                detailsToCalculate.add(d);
            }
        }

        Map<Long, BigDecimal> computedActuals = !detailsToCalculate.isEmpty()
                ? actualAmountService.calculateActualAmountsForDetails(cid, detailsToCalculate)
                : Collections.emptyMap();

        Map<Long, BigDecimal> actualAmountByDetailId = new HashMap<>();
        for (CashflowForecastDetail d : allDetails) {
            if (computedActuals.containsKey(d.getId())) {
                actualAmountByDetailId.put(d.getId(), computedActuals.get(d.getId()));
            } else if (d.getActualAmount() != null) {
                actualAmountByDetailId.put(d.getId(), d.getActualAmount());
            } else {
                actualAmountByDetailId.put(d.getId(), BigDecimal.ZERO);
            }
        }

        // 7. Tổng hợp số liệu theo từng Tháng cho từng CashflowType
        // Map<periodKey, Map<cashflowTypeCode, CashflowPeriodAmountDTO>>
        Map<String, Map<String, CashflowPeriodAmountDTO>> monthlyDataByTypeCode = new HashMap<>();
        // Map<periodKey, Map<cashflowTypeId, CashflowPeriodAmountDTO>>
        Map<String, Map<Long, CashflowPeriodAmountDTO>> monthlyDataByTypeId = new HashMap<>();

        Map<Long, CashflowTypeDTO> cashflowTypeById = !CollectionUtils.isEmpty(allCashflowTypes)
                ? allCashflowTypes.stream().filter(t -> t.getId() != null).collect(Collectors.toMap(CashflowTypeDTO::getId, t -> t, (a, b) -> a))
                : Collections.emptyMap();

        for (CashflowReportPeriodDTO mp : monthPeriods) {
            String pKey = mp.getPeriodKey();
            YearMonth ym = YearMonth.of(mp.getYear(), mp.getMonth());

            Map<String, CashflowPeriodAmountDTO> typeCodeMap = new HashMap<>();
            Map<Long, CashflowPeriodAmountDTO> typeIdMap = new HashMap<>();
            List<CashflowForecastHeader> mHeaders = headersByYm.getOrDefault(ym, Collections.emptyList());

            for (CashflowForecastHeader h : mHeaders) {
                List<CashflowForecastDetail> mDetails = detailsByHeaderId.getOrDefault(h.getId(), Collections.emptyList());
                for (CashflowForecastDetail d : mDetails) {
                    accumulateDetail(d, actualAmountByDetailId.getOrDefault(d.getId(), BigDecimal.ZERO), typeCodeMap, typeIdMap);
                }
            }

            // Bổ sung số liệu Thực tế trực tiếp từ chứng từ (AP, AR, GL, Treasury) phát sinh trong tháng:
            // 1. Những tháng không có ForecastHeader vẫn hiển thị đầy đủ số tiền thực tế
            // 2. Những chứng từ thanh toán thực tế không nằm trong dự báo (hoặc dự báo chưa đồng bộ loại dòng tiền mới) vẫn được tính
            Instant mStart = ym.atDay(1).atStartOfDay(VN_ZONE).toInstant();
            Instant mEnd = ym.atEndOfMonth().atTime(23, 59, 59, 999999999).atZone(VN_ZONE).toInstant();
            Map<Long, BigDecimal> directActuals = actualAmountService.calculateDirectActualAmounts(cid, mStart, mEnd);
            if (directActuals != null && !directActuals.isEmpty()) {
                mergeDirectActuals(directActuals, cashflowTypeById, typeCodeMap, typeIdMap);
            }

            // Chuẩn hóa: Đảm bảo số Dự báo không nhỏ hơn Thực tế trên toàn bộ các chỉ tiêu lá của tháng
            normalizeForecastNotLessThanActual(typeCodeMap, typeIdMap, allCashflowTypes);

            // Xử lý các dòng công thức SpEL (Summary indicators) nếu có
            evaluateFormulasForMonth(allCashflowTypes, typeCodeMap, typeIdMap);

            monthlyDataByTypeCode.put(pKey, typeCodeMap);
            monthlyDataByTypeId.put(pKey, typeIdMap);
        }

        // 8. Xây dựng cấu trúc các hàng chỉ tiêu (Rows)
        List<CashflowReportMatrixRow> matrixRows = buildMatrixRows(allCashflowTypes);

        // 9. Điền dữ liệu cho các Tháng vào các dòng chỉ tiêu chi tiết
        fillMonthlyLeafValues(matrixRows, monthPeriods, monthlyDataByTypeCode, monthlyDataByTypeId);

        // 10. Tính tổng hợp các cấp cha (DÒNG TIỀN THU, DÒNG TIỀN CHI, Nhóm chi) cho từng tháng
        aggregateMonthlyGroupValues(matrixRows, monthPeriods);

        // 11. Luân chuyển số dư liên tục qua các Tháng (Opening Balance, Net Cashflow, Closing Balance)
        BigDecimal initialForecastOpening = resolveInitialForecastOpeningBalance(cid, uid, rangeHeaders, rangeStart, startYm);
        BigDecimal initialActualOpening = resolveInitialActualOpeningBalance(cid, uid, rangeStart);
        if (initialActualOpening == null || (initialActualOpening.compareTo(BigDecimal.ZERO) == 0 && initialForecastOpening.compareTo(BigDecimal.ZERO) != 0)) {
            initialActualOpening = initialForecastOpening;
        }

        Map<String, CashflowPeriodAmountDTO> openingBalanceMap = new LinkedHashMap<>();
        Map<String, CashflowPeriodAmountDTO> netCashflowMap = new LinkedHashMap<>();
        Map<String, CashflowPeriodAmountDTO> closingBalanceMap = new LinkedHashMap<>();

        BigDecimal currentForecastOpening = initialForecastOpening;
        BigDecimal currentActualOpening = initialActualOpening;

        for (CashflowReportPeriodDTO mp : monthPeriods) {
            String pKey = mp.getPeriodKey();

            CashflowPeriodAmountDTO inflowVal = getRowValues(matrixRows, "INFLOW_TOTAL", pKey);
            CashflowPeriodAmountDTO outflowVal = getRowValues(matrixRows, "OUTFLOW_TOTAL", pKey);

            BigDecimal netF = inflowVal.getForecastAmount().subtract(outflowVal.getForecastAmount());
            BigDecimal netA = inflowVal.getActualAmount().subtract(outflowVal.getActualAmount());
            netCashflowMap.put(pKey, CashflowPeriodAmountDTO.of(netF, netA));

            openingBalanceMap.put(pKey, CashflowPeriodAmountDTO.of(currentForecastOpening, currentActualOpening));

            BigDecimal closeF = currentForecastOpening.add(netF);
            BigDecimal closeA = currentActualOpening.add(netA);
            closingBalanceMap.put(pKey, CashflowPeriodAmountDTO.of(closeF, closeA));

            // Chuyển số dư cuối kỳ tháng này làm đầu kỳ tháng sau
            currentForecastOpening = closeF;
            currentActualOpening = closeA;
        }

        // 12. Tính các Cột Lũy kế: Lũy kế trước kỳ bắt đầu, CURRENT_YTD (nếu có), TOTAL (Tổng cộng)
        fillCumulativeColumns(cid, uid, startYm, endYm, hasCustomDateRange, reportYear, currentMonth,
                monthPeriods, matrixRows, allCashflowTypes,
                openingBalanceMap, netCashflowMap, closingBalanceMap,
                initialForecastOpening, initialActualOpening, rangeStart);

        // 13. Gắn kết quả các hàng Số dư vào danh sách matrixRows
        assignBalanceRows(matrixRows, openingBalanceMap, netCashflowMap, closingBalanceMap);

        return CashflowReportMatrixResponse.builder()
                .year(reportYear)
                .displayType(displayType)
                .currentMonth(currentMonth)
                .periods(periods)
                .rows(matrixRows)
                .build();
    }

    private List<CashflowReportPeriodDTO> buildPeriods(YearMonth startYm, YearMonth endYm, boolean hasCustomDateRange, int currentMonth, int reportYear) {
        List<CashflowReportPeriodDTO> list = new ArrayList<>();

        // 1. Cột Lũy kế đến (đến tháng trước đó của fromDate)
        YearMonth prevYm = startYm.minusMonths(1);
        int lastDayPrev = prevYm.lengthOfMonth();
        String prevPeriodKey = hasCustomDateRange ? "PREV_PERIOD" : "PREV_YEAR";
        String prevPeriodName = String.format("Lũy kế đến %02d/%02d/%d", lastDayPrev, prevYm.getMonthValue(), prevYm.getYear());

        list.add(CashflowReportPeriodDTO.builder()
                .periodKey(prevPeriodKey)
                .periodName(prevPeriodName)
                .month(prevYm.getMonthValue())
                .year(prevYm.getYear())
                .isCumulative(true)
                .build());

        // 2. Danh sách các Tháng từ startYm đến endYm
        YearMonth cur = startYm;
        while (!cur.isAfter(endYm)) {
            String pKey;
            String pName;
            if (!hasCustomDateRange) {
                pKey = String.format("M%02d", cur.getMonthValue());
                pName = "Tháng " + cur.getMonthValue();
            } else {
                pKey = String.format("M_%02d_%d", cur.getMonthValue(), cur.getYear());
                pName = String.format("Tháng %02d/%d", cur.getMonthValue(), cur.getYear());
            }

            list.add(CashflowReportPeriodDTO.builder()
                    .periodKey(pKey)
                    .periodName(pName)
                    .month(cur.getMonthValue())
                    .year(cur.getYear())
                    .isCumulative(false)
                    .build());

            cur = cur.plusMonths(1);
        }

        // 4. Cột Tổng cộng (thay thế cho cột Năm tài chính)
        list.add(CashflowReportPeriodDTO.builder()
                .periodKey("TOTAL")
                .periodName("Tổng cộng")
                .month(null)
                .year(null)
                .isCumulative(true)
                .build());

        return list;
    }

    private List<CashflowTypeDTO> fetchCashflowTypes(Long cid, String uid) {
        try {
            List<CashflowTypeDTO> list = erpMdModuleService.getAllCashflowTypes(cid, uid);
            if (!CollectionUtils.isEmpty(list)) {
                List<CashflowTypeDTO> sorted = new ArrayList<>(list);
                sorted.sort(Comparator.comparing(c -> c.getSort() != null ? c.getSort() : 999));
                return sorted;
            }
        } catch (Exception ex) {
            log.warn("Fetch cashflow types from md error: {}", ex.getMessage());
        }
        return Collections.emptyList();
    }

    private void accumulateDetail(CashflowForecastDetail d, BigDecimal actualAmount,
                                  Map<String, CashflowPeriodAmountDTO> typeCodeMap,
                                  Map<Long, CashflowPeriodAmountDTO> typeIdMap) {
        BigDecimal fAmt = d.getForecastAmount() != null ? d.getForecastAmount() : BigDecimal.ZERO;
        BigDecimal aAmt = actualAmount != null ? actualAmount : BigDecimal.ZERO;

        if (StringUtils.hasText(d.getCashflowTypeCode())) {
            String code = d.getCashflowTypeCode().toUpperCase();
            CashflowPeriodAmountDTO existing = typeCodeMap.getOrDefault(code, CashflowPeriodAmountDTO.of(BigDecimal.ZERO, BigDecimal.ZERO));
            typeCodeMap.put(code, CashflowPeriodAmountDTO.of(existing.getForecastAmount().add(fAmt), existing.getActualAmount().add(aAmt)));
        }

        if (d.getCashflowTypeId() != null) {
            CashflowPeriodAmountDTO existing = typeIdMap.getOrDefault(d.getCashflowTypeId(), CashflowPeriodAmountDTO.of(BigDecimal.ZERO, BigDecimal.ZERO));
            typeIdMap.put(d.getCashflowTypeId(), CashflowPeriodAmountDTO.of(existing.getForecastAmount().add(fAmt), existing.getActualAmount().add(aAmt)));
        }
    }

    private void mergeDirectActuals(Map<Long, BigDecimal> directActuals,
                                    Map<Long, CashflowTypeDTO> cashflowTypeById,
                                    Map<String, CashflowPeriodAmountDTO> typeCodeMap,
                                    Map<Long, CashflowPeriodAmountDTO> typeIdMap) {
        if (directActuals == null || directActuals.isEmpty()) {
            return;
        }
        for (Map.Entry<Long, BigDecimal> entry : directActuals.entrySet()) {
            Long cfId = entry.getKey();
            BigDecimal directAmt = entry.getValue() != null ? entry.getValue() : BigDecimal.ZERO;
            if (directAmt.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            CashflowTypeDTO cfType = cashflowTypeById.get(cfId);
            String cfCode = cfType != null && StringUtils.hasText(cfType.getCashflowTypeCode())
                    ? cfType.getCashflowTypeCode().toUpperCase()
                    : null;

            CashflowPeriodAmountDTO existing = typeIdMap.get(cfId);
            if (existing == null && cfCode != null) {
                existing = typeCodeMap.get(cfCode);
            }

            BigDecimal fAmt = existing != null && existing.getForecastAmount() != null
                    ? existing.getForecastAmount()
                    : BigDecimal.ZERO;
            BigDecimal aAmt = existing != null && existing.getActualAmount() != null
                    ? existing.getActualAmount().max(directAmt)
                    : directAmt;

            // Đảm bảo số Dự báo không nhỏ hơn Thực tế để tránh hiểu lầm chi/thu thực tế vượt dự báo
            if (fAmt.compareTo(aAmt) < 0) {
                fAmt = aAmt;
            }

            CashflowPeriodAmountDTO updated = CashflowPeriodAmountDTO.of(fAmt, aAmt);
            typeIdMap.put(cfId, updated);
            if (cfCode != null) {
                typeCodeMap.put(cfCode, updated);
            }
        }
    }

    private CashflowReportMatrixRow buildRowFromCashflowType(CashflowTypeDTO c, int level) {
        return CashflowReportMatrixRow.builder()
                .rowKey("CF_" + c.getCashflowTypeCode())
                .displayName(c.getCashflowTypeName())
                .cashflowTypeId(c.getId())
                .cashflowTypeCode(c.getCashflowTypeCode())
                .nature(c.getNature() != null ? c.getNature().toLowerCase() : null)
                .cashflowTypeGroup(c.getCashflowTypeGroup())
                .cashflowTypeGroupName(c.getCashflowTypeGroupName())
                .level(level)
                .isBold(Integer.valueOf(1).equals(c.getIsBold()))
                .isGroup(false)
                .operation(c.getOperation())
                .type(c.getType())
                .build();
    }

    private void normalizeForecastNotLessThanActual(Map<String, CashflowPeriodAmountDTO> typeCodeMap,
                                                   Map<Long, CashflowPeriodAmountDTO> typeIdMap,
                                                   List<CashflowTypeDTO> allCashflowTypes) {
        if (CollectionUtils.isEmpty(allCashflowTypes)) {
            return;
        }

        Set<String> formulaCodes = allCashflowTypes.stream()
                .filter(c -> StringUtils.hasText(c.getOperation()))
                .map(CashflowTypeDTO::getCashflowTypeCode)
                .filter(StringUtils::hasText)
                .map(String::toUpperCase)
                .collect(Collectors.toSet());

        Set<Long> formulaIds = allCashflowTypes.stream()
                .filter(c -> StringUtils.hasText(c.getOperation()))
                .map(CashflowTypeDTO::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        for (Map.Entry<Long, CashflowPeriodAmountDTO> entry : typeIdMap.entrySet()) {
            if (formulaIds.contains(entry.getKey())) {
                continue;
            }
            CashflowPeriodAmountDTO dto = entry.getValue();
            if (dto != null && dto.getForecastAmount() != null && dto.getActualAmount() != null) {
                if (dto.getForecastAmount().compareTo(dto.getActualAmount()) < 0) {
                    entry.setValue(CashflowPeriodAmountDTO.of(dto.getActualAmount(), dto.getActualAmount()));
                }
            }
        }

        for (Map.Entry<String, CashflowPeriodAmountDTO> entry : typeCodeMap.entrySet()) {
            if (formulaCodes.contains(entry.getKey())) {
                continue;
            }
            CashflowPeriodAmountDTO dto = entry.getValue();
            if (dto != null && dto.getForecastAmount() != null && dto.getActualAmount() != null) {
                if (dto.getForecastAmount().compareTo(dto.getActualAmount()) < 0) {
                    entry.setValue(CashflowPeriodAmountDTO.of(dto.getActualAmount(), dto.getActualAmount()));
                }
            }
        }
    }

    private void evaluateFormulasForMonth(List<CashflowTypeDTO> allTypes,
                                          Map<String, CashflowPeriodAmountDTO> typeCodeMap,
                                          Map<Long, CashflowPeriodAmountDTO> typeIdMap) {
        Map<String, BigDecimal> forecastVals = new HashMap<>();
        Map<String, BigDecimal> actualVals = new HashMap<>();

        for (Map.Entry<String, CashflowPeriodAmountDTO> entry : typeCodeMap.entrySet()) {
            forecastVals.put(entry.getKey(), entry.getValue().getForecastAmount());
            actualVals.put(entry.getKey(), entry.getValue().getActualAmount());
        }

        for (CashflowTypeDTO cf : allTypes) {
            if (StringUtils.hasText(cf.getOperation()) && StringUtils.hasText(cf.getCashflowTypeCode())) {
                String code = cf.getCashflowTypeCode().toUpperCase();
                BigDecimal computedF = operationEvaluator.evaluate(cf.getOperation(), forecastVals);
                BigDecimal computedA = operationEvaluator.evaluate(cf.getOperation(), actualVals);
                CashflowPeriodAmountDTO computedDTO = CashflowPeriodAmountDTO.of(computedF, computedA);
                typeCodeMap.put(code, computedDTO);
                if (cf.getId() != null) {
                    typeIdMap.put(cf.getId(), computedDTO);
                }
                forecastVals.put(code, computedF);
                actualVals.put(code, computedA);
            }
        }
    }

    private List<CashflowReportMatrixRow> buildMatrixRows(List<CashflowTypeDTO> allCashflowTypes) {
        List<CashflowReportMatrixRow> rows = new ArrayList<>();

        // 1. SỐ DƯ TIỀN ĐẦU KỲ
        rows.add(CashflowReportMatrixRow.builder()
                .rowKey("OPENING_BALANCE")
                .displayName("SỐ DƯ TIỀN ĐẦU KỲ")
                .nature("opening_balance")
                .level(1)
                .isBold(true)
                .isGroup(false)
                .build());

        // 2. DÒNG TIỀN THU (Parent row)
        CashflowReportMatrixRow inflowTotalRow = CashflowReportMatrixRow.builder()
                .rowKey("INFLOW_TOTAL")
                .displayName("DÒNG TIỀN THU")
                .nature("inflow")
                .level(1)
                .isBold(true)
                .isGroup(true)
                .build();
        rows.add(inflowTotalRow);

        // Các chỉ tiêu DÒNG TIỀN THU
        List<CashflowTypeDTO> inflowTypes = allCashflowTypes.stream()
                .filter(c -> "inflow".equalsIgnoreCase(c.getNature()))
                .collect(Collectors.toList());

        for (CashflowTypeDTO c : inflowTypes) {
            rows.add(buildRowFromCashflowType(c, 2));
        }

        // 3. DÒNG TIỀN CHI (Parent row)
        CashflowReportMatrixRow outflowTotalRow = CashflowReportMatrixRow.builder()
                .rowKey("OUTFLOW_TOTAL")
                .displayName("DÒNG TIỀN CHI")
                .nature("outflow")
                .level(1)
                .isBold(true)
                .isGroup(true)
                .build();
        rows.add(outflowTotalRow);

        // Các chỉ tiêu DÒNG TIỀN CHI (gom nhóm theo cashflowTypeGroup hoặc hiển thị phẳng)
        List<CashflowTypeDTO> outflowTypes = allCashflowTypes.stream()
                .filter(c -> "outflow".equalsIgnoreCase(c.getNature()))
                .collect(Collectors.toList());

        Map<String, List<CashflowTypeDTO>> groupedOutflow = new LinkedHashMap<>();
        for (CashflowTypeDTO c : outflowTypes) {
            String groupKey = StringUtils.hasText(c.getCashflowTypeGroupName())
                    ? c.getCashflowTypeGroupName().trim()
                    : (StringUtils.hasText(c.getCashflowTypeGroup()) ? c.getCashflowTypeGroup().trim() : "Khác");
            groupedOutflow.computeIfAbsent(groupKey, k -> new ArrayList<>()).add(c);
        }

        for (Map.Entry<String, List<CashflowTypeDTO>> entry : groupedOutflow.entrySet()) {
            String groupName = entry.getKey();
            List<CashflowTypeDTO> subList = entry.getValue();

            // Nếu chỉ có 1 nhóm duy nhất và không đặt tên thì không tạo nhóm con
            boolean createSubGroup = !("Khác".equals(groupName) && groupedOutflow.size() == 1);
            if (createSubGroup) {
                String groupKey = "GRP_" + groupName.replaceAll("[^a-zA-Z0-9_]", "_").toUpperCase();
                rows.add(CashflowReportMatrixRow.builder()
                        .rowKey(groupKey)
                        .displayName(groupName)
                        .nature("outflow")
                        .level(2)
                        .isBold(true)
                        .isGroup(true)
                        .cashflowTypeGroupName(groupName)
                        .build());
            }

            for (CashflowTypeDTO c : subList) {
                rows.add(buildRowFromCashflowType(c, createSubGroup ? 3 : 2));
            }
        }

        // 4. DÒNG TIỀN TRONG KỲ (Net Cashflow)
        rows.add(CashflowReportMatrixRow.builder()
                .rowKey("NET_CASHFLOW")
                .displayName("DÒNG TIỀN TRONG KỲ")
                .nature("net_cashflow")
                .level(1)
                .isBold(true)
                .isGroup(false)
                .build());

        // 5. SỐ DƯ CUỐI KỲ (Hàng tổng kết cuối bảng)
        rows.add(CashflowReportMatrixRow.builder()
                .rowKey("CLOSING_BALANCE")
                .displayName("SỐ DƯ CUỐI KỲ")
                .nature("closing_balance")
                .level(1)
                .isBold(true)
                .isGroup(false)
                .build());

        return rows;
    }

    private void fillMonthlyLeafValues(List<CashflowReportMatrixRow> rows,
                                       List<CashflowReportPeriodDTO> monthPeriods,
                                       Map<String, Map<String, CashflowPeriodAmountDTO>> monthlyDataByTypeCode,
                                       Map<String, Map<Long, CashflowPeriodAmountDTO>> monthlyDataByTypeId) {
        for (CashflowReportMatrixRow row : rows) {
            if (row.getCashflowTypeId() == null && !StringUtils.hasText(row.getCashflowTypeCode())) {
                continue;
            }

            for (CashflowReportPeriodDTO mp : monthPeriods) {
                String pKey = mp.getPeriodKey();
                CashflowPeriodAmountDTO val = null;

                if (row.getCashflowTypeId() != null && monthlyDataByTypeId.containsKey(pKey)) {
                    val = monthlyDataByTypeId.get(pKey).get(row.getCashflowTypeId());
                }
                if (val == null && StringUtils.hasText(row.getCashflowTypeCode()) && monthlyDataByTypeCode.containsKey(pKey)) {
                    val = monthlyDataByTypeCode.get(pKey).get(row.getCashflowTypeCode().toUpperCase());
                }

                if (val == null) {
                    val = CashflowPeriodAmountDTO.of(BigDecimal.ZERO, BigDecimal.ZERO);
                }
                row.getValues().put(pKey, val);
            }
        }
    }

    private void aggregateMonthlyGroupValues(List<CashflowReportMatrixRow> rows, List<CashflowReportPeriodDTO> monthPeriods) {
        for (CashflowReportPeriodDTO mp : monthPeriods) {
            aggregateGroupValuesForPeriod(rows, mp.getPeriodKey());
        }
    }

    private void aggregateGroupValuesForPeriod(List<CashflowReportMatrixRow> rows, String pKey) {
        BigDecimal totalInflowF = BigDecimal.ZERO;
        BigDecimal totalInflowA = BigDecimal.ZERO;

        BigDecimal totalOutflowF = BigDecimal.ZERO;
        BigDecimal totalOutflowA = BigDecimal.ZERO;

        // Gom theo các nhóm con của outflow
        Map<String, BigDecimal> subGroupF = new HashMap<>();
        Map<String, BigDecimal> subGroupA = new HashMap<>();

        for (CashflowReportMatrixRow row : rows) {
            if (Boolean.TRUE.equals(row.getIsGroup()) || row.getNature() == null) {
                continue;
            }

            // Không cộng dồn các chỉ tiêu tổng hợp / công thức SpEL vào tổng Dòng tiền thu / chi để tránh tính trùng (double counting)
            boolean isSummaryItem = StringUtils.hasText(row.getOperation()) || "summary".equalsIgnoreCase(row.getType());
            if (isSummaryItem) {
                continue;
            }

            CashflowPeriodAmountDTO val = row.getValues().getOrDefault(pKey, CashflowPeriodAmountDTO.of(BigDecimal.ZERO, BigDecimal.ZERO));

            if ("inflow".equalsIgnoreCase(row.getNature())) {
                totalInflowF = totalInflowF.add(val.getForecastAmount());
                totalInflowA = totalInflowA.add(val.getActualAmount());
            } else if ("outflow".equalsIgnoreCase(row.getNature())) {
                totalOutflowF = totalOutflowF.add(val.getForecastAmount());
                totalOutflowA = totalOutflowA.add(val.getActualAmount());

                if (StringUtils.hasText(row.getCashflowTypeGroupName())) {
                    String gName = row.getCashflowTypeGroupName().trim();
                    subGroupF.put(gName, subGroupF.getOrDefault(gName, BigDecimal.ZERO).add(val.getForecastAmount()));
                    subGroupA.put(gName, subGroupA.getOrDefault(gName, BigDecimal.ZERO).add(val.getActualAmount()));
                }
            }
        }

        // Điền vào DÒNG TIỀN THU
        CashflowReportMatrixRow inflowRow = findRow(rows, "INFLOW_TOTAL");
        if (inflowRow != null) {
            inflowRow.getValues().put(pKey, CashflowPeriodAmountDTO.of(totalInflowF, totalInflowA));
        }

        // Điền vào DÒNG TIỀN CHI
        CashflowReportMatrixRow outflowRow = findRow(rows, "OUTFLOW_TOTAL");
        if (outflowRow != null) {
            outflowRow.getValues().put(pKey, CashflowPeriodAmountDTO.of(totalOutflowF, totalOutflowA));
        }

        // Điền vào các nhóm con
        for (CashflowReportMatrixRow row : rows) {
            if (Boolean.TRUE.equals(row.getIsGroup()) && "outflow".equalsIgnoreCase(row.getNature())
                    && !"OUTFLOW_TOTAL".equals(row.getRowKey()) && StringUtils.hasText(row.getDisplayName())) {
                BigDecimal f = subGroupF.getOrDefault(row.getDisplayName().trim(), BigDecimal.ZERO);
                BigDecimal a = subGroupA.getOrDefault(row.getDisplayName().trim(), BigDecimal.ZERO);
                row.getValues().put(pKey, CashflowPeriodAmountDTO.of(f, a));
            }
        }
    }

    private BigDecimal resolveInitialForecastOpeningBalance(Long cid, String uid, List<CashflowForecastHeader> headers, Instant rangeStart, YearMonth startYm) {
        if (!CollectionUtils.isEmpty(headers)) {
            CashflowForecastHeader startHeader = headers.stream()
                    .filter(h -> {
                        YearMonth hYm = CashflowCommonUtils.resolveYearMonthFromHeader(h);
                        return hYm != null && hYm.equals(startYm);
                    })
                    .findFirst()
                    .orElse(headers.get(0));

            if (startHeader.getOpeningBalance() != null && startHeader.getOpeningBalance().compareTo(BigDecimal.ZERO) != 0) {
                return startHeader.getOpeningBalance();
            }
        }
        return resolveInitialActualOpeningBalance(cid, uid, rangeStart);
    }

    private BigDecimal resolveInitialActualOpeningBalance(Long cid, String uid, Instant asOfDate) {
        return getCashflowBalanceResolver().resolveActualCashBalance(cid, uid, asOfDate);
    }

    private void computeCumulativeColumn(List<CashflowReportMatrixRow> rows, List<String> sourcePeriodKeys, String targetPeriodKey) {
        for (CashflowReportMatrixRow row : rows) {
            if (CashflowCommonUtils.isBalanceRow(row.getRowKey())) {
                continue;
            }
            BigDecimal totalF = BigDecimal.ZERO;
            BigDecimal totalA = BigDecimal.ZERO;
            for (String pKey : sourcePeriodKeys) {
                CashflowPeriodAmountDTO val = row.getValues().get(pKey);
                if (val != null) {
                    if (val.getForecastAmount() != null) {
                        totalF = totalF.add(val.getForecastAmount());
                    }
                    if (val.getActualAmount() != null) {
                        totalA = totalA.add(val.getActualAmount());
                    }
                }
            }
            row.getValues().put(targetPeriodKey, CashflowPeriodAmountDTO.of(totalF, totalA));
        }
    }

    private void fillCumulativeColumns(Long cid, String uid, YearMonth startYm, YearMonth endYm, boolean hasCustomDateRange,
                                       int reportYear, int currentMonth,
                                       List<CashflowReportPeriodDTO> monthPeriods,
                                       List<CashflowReportMatrixRow> matrixRows,
                                       List<CashflowTypeDTO> allCashflowTypes,
                                       Map<String, CashflowPeriodAmountDTO> openingBalanceMap,
                                       Map<String, CashflowPeriodAmountDTO> netCashflowMap,
                                       Map<String, CashflowPeriodAmountDTO> closingBalanceMap,
                                       BigDecimal initialForecastOpening,
                                       BigDecimal initialActualOpening,
                                       Instant rangeStart) {

        String prevPeriodKey = hasCustomDateRange ? "PREV_PERIOD" : "PREV_YEAR";

        // 1. TÍNH CỘT LŨY KẾ ĐẾN TRƯỚC KỲ BẮT ĐẦU (prevPeriodKey)
        List<CashflowForecastHeader> pastHeaders;
        Instant pastStart;
        Instant pastEnd;
        if (hasCustomDateRange) {
            pastStart = YearMonth.of(reportYear, 1).atDay(1).atStartOfDay(VN_ZONE).toInstant();
            pastEnd = rangeStart.minusMillis(1);
            if (rangeStart.isAfter(pastStart)) {
                List<CashflowForecastHeader> fetched = headerRepo.findHeadersInDateRange(cid, pastStart, pastEnd);
                pastHeaders = fetched != null ? new ArrayList<>(fetched) : new ArrayList<>();
            } else {
                pastHeaders = Collections.emptyList();
            }
        } else {
            pastStart = YearMonth.of(reportYear - 1, 1).atDay(1).atStartOfDay(VN_ZONE).toInstant();
            pastEnd = YearMonth.of(reportYear - 1, 12).atEndOfMonth().atTime(23, 59, 59, 999999999).atZone(VN_ZONE).toInstant();
            pastHeaders = headerRepo.findAllBeforeStartDate(cid, rangeStart);
            if (pastHeaders == null) {
                pastHeaders = Collections.emptyList();
            }
        }

        BigDecimal pastForecastOpening = BigDecimal.ZERO;
        BigDecimal pastActualOpening = BigDecimal.ZERO;

        Map<String, CashflowPeriodAmountDTO> pastDataByTypeCode = new HashMap<>();
        Map<Long, CashflowPeriodAmountDTO> pastDataByTypeId = new HashMap<>();

        if (!pastHeaders.isEmpty()) {
            List<CashflowForecastHeader> sortedPast = new ArrayList<>(pastHeaders);
            sortedPast.sort(Comparator.comparing(CashflowForecastHeader::getStartDate, Comparator.nullsLast(Comparator.naturalOrder())));

            if (sortedPast.get(0).getOpeningBalance() != null) {
                pastForecastOpening = sortedPast.get(0).getOpeningBalance();
            }
            if (sortedPast.get(0).getStartDate() != null) {
                pastActualOpening = resolveInitialActualOpeningBalance(cid, uid, sortedPast.get(0).getStartDate());
            }

            List<Long> pastHeaderIds = sortedPast.stream().map(CashflowForecastHeader::getId).filter(Objects::nonNull).collect(Collectors.toList());
            List<CashflowForecastDetail> pastDetails = !pastHeaderIds.isEmpty()
                    ? detailRepo.findByForecastHeaderIdInAndStatusOrderBySortAsc(pastHeaderIds, 1)
                    : Collections.emptyList();

            List<CashflowForecastDetail> uncalculatedPast = pastDetails.stream()
                    .filter(d -> d.getActualAmount() == null)
                    .collect(Collectors.toList());
            Map<Long, BigDecimal> lazyPastActuals = !uncalculatedPast.isEmpty()
                    ? actualAmountService.calculateActualAmountsForDetails(cid, uncalculatedPast)
                    : Collections.emptyMap();

            for (CashflowForecastDetail d : pastDetails) {
                BigDecimal actAmt = d.getActualAmount() != null
                        ? d.getActualAmount()
                        : lazyPastActuals.getOrDefault(d.getId(), BigDecimal.ZERO);
                accumulateDetail(d, actAmt, pastDataByTypeCode, pastDataByTypeId);
            }
        } else {
            pastForecastOpening = BigDecimal.ZERO;
            if (pastStart != null && pastEnd != null && !pastStart.isAfter(pastEnd)) {
                pastActualOpening = resolveInitialActualOpeningBalance(cid, uid, pastStart);
            } else {
                pastActualOpening = BigDecimal.ZERO;
            }
        }

        // Bổ sung số thực tế trực tiếp từ chứng từ phát sinh trong giai đoạn trước kỳ bắt đầu
        if (pastStart != null && pastEnd != null && !pastStart.isAfter(pastEnd)) {
            Map<Long, BigDecimal> directPastActuals = actualAmountService.calculateDirectActualAmounts(cid, pastStart, pastEnd);
            if (directPastActuals != null && !directPastActuals.isEmpty()) {
                Map<Long, CashflowTypeDTO> cashflowTypeById = !CollectionUtils.isEmpty(allCashflowTypes)
                        ? allCashflowTypes.stream().filter(t -> t.getId() != null).collect(Collectors.toMap(CashflowTypeDTO::getId, t -> t, (a, b) -> a))
                        : Collections.emptyMap();
                mergeDirectActuals(directPastActuals, cashflowTypeById, pastDataByTypeCode, pastDataByTypeId);
            }
        }

        evaluateFormulasForMonth(allCashflowTypes, pastDataByTypeCode, pastDataByTypeId);

        // Điền giá trị cho từng hàng chỉ tiêu lá của cột lũy kế trước
        for (CashflowReportMatrixRow row : matrixRows) {
            if (CashflowCommonUtils.isBalanceRow(row.getRowKey())) {
                continue;
            }

            CashflowPeriodAmountDTO pastVal = null;
            if (row.getCashflowTypeId() != null && pastDataByTypeId.containsKey(row.getCashflowTypeId())) {
                pastVal = pastDataByTypeId.get(row.getCashflowTypeId());
            }
            if (pastVal == null && StringUtils.hasText(row.getCashflowTypeCode()) && pastDataByTypeCode.containsKey(row.getCashflowTypeCode().toUpperCase())) {
                pastVal = pastDataByTypeCode.get(row.getCashflowTypeCode().toUpperCase());
            }
            if (pastVal == null) {
                pastVal = CashflowPeriodAmountDTO.of(BigDecimal.ZERO, BigDecimal.ZERO);
            }
            row.getValues().put(prevPeriodKey, pastVal);
            if (!hasCustomDateRange && !"PREV_YEAR".equals(prevPeriodKey)) {
                row.getValues().put("PREV_YEAR", pastVal);
            }
        }

        // Tổng hợp cấp cha cho cột Lũy kế trước
        aggregateGroupValuesForPeriod(matrixRows, prevPeriodKey);
        if (!hasCustomDateRange && !"PREV_YEAR".equals(prevPeriodKey)) {
            aggregateGroupValuesForPeriod(matrixRows, "PREV_YEAR");
        }

        // Luân chuyển số dư cho Cột Lũy kế trước:
        // Số dư cuối kỳ = Số dư đầu kỳ của tháng đầu tiên trong dải lọc
        openingBalanceMap.put(prevPeriodKey, CashflowPeriodAmountDTO.of(pastForecastOpening, pastActualOpening));
        closingBalanceMap.put(prevPeriodKey, CashflowPeriodAmountDTO.of(initialForecastOpening, initialActualOpening));
        BigDecimal prevNetF = initialForecastOpening.subtract(pastForecastOpening);
        BigDecimal prevNetA = initialActualOpening.subtract(pastActualOpening);
        netCashflowMap.put(prevPeriodKey, CashflowPeriodAmountDTO.of(prevNetF, prevNetA));
        if (!hasCustomDateRange) {
            openingBalanceMap.put("PREV_YEAR", CashflowPeriodAmountDTO.of(pastForecastOpening, pastActualOpening));
            closingBalanceMap.put("PREV_YEAR", CashflowPeriodAmountDTO.of(initialForecastOpening, initialActualOpening));
            netCashflowMap.put("PREV_YEAR", CashflowPeriodAmountDTO.of(prevNetF, prevNetA));
        }

        // 2. TÍNH CỘT TỔNG CỘNG (TOTAL) - Tổng hợp tất cả các tháng từ startYm đến endYm
        List<String> totalKeys = monthPeriods.stream().map(CashflowReportPeriodDTO::getPeriodKey).collect(Collectors.toList());
        computeCumulativeColumn(matrixRows, totalKeys, "TOTAL");
        for (CashflowReportMatrixRow row : matrixRows) {
            if (!CashflowCommonUtils.isBalanceRow(row.getRowKey())) {
                row.getValues().put("FULL_YEAR", row.getValues().get("TOTAL"));
            }
        }

        CashflowPeriodAmountDTO totalInflow = getRowValues(matrixRows, "INFLOW_TOTAL", "TOTAL");
        CashflowPeriodAmountDTO totalOutflow = getRowValues(matrixRows, "OUTFLOW_TOTAL", "TOTAL");
        BigDecimal totalNetF = totalInflow.getForecastAmount().subtract(totalOutflow.getForecastAmount());
        BigDecimal totalNetA = totalInflow.getActualAmount().subtract(totalOutflow.getActualAmount());
        netCashflowMap.put("TOTAL", CashflowPeriodAmountDTO.of(totalNetF, totalNetA));
        netCashflowMap.put("FULL_YEAR", CashflowPeriodAmountDTO.of(totalNetF, totalNetA));

        openingBalanceMap.put("TOTAL", CashflowPeriodAmountDTO.of(initialForecastOpening, initialActualOpening));
        openingBalanceMap.put("FULL_YEAR", CashflowPeriodAmountDTO.of(initialForecastOpening, initialActualOpening));

        String lastMonthKey = !monthPeriods.isEmpty() ? monthPeriods.get(monthPeriods.size() - 1).getPeriodKey() : "M12";
        CashflowPeriodAmountDTO lastMonthClose = closingBalanceMap.getOrDefault(lastMonthKey, CashflowPeriodAmountDTO.of(initialForecastOpening, initialActualOpening));
        closingBalanceMap.put("TOTAL", lastMonthClose);
        closingBalanceMap.put("FULL_YEAR", lastMonthClose);
    }

    private void assignBalanceRows(List<CashflowReportMatrixRow> rows,
                                   Map<String, CashflowPeriodAmountDTO> openingBalanceMap,
                                   Map<String, CashflowPeriodAmountDTO> netCashflowMap,
                                   Map<String, CashflowPeriodAmountDTO> closingBalanceMap) {
        CashflowReportMatrixRow openRow = findRow(rows, "OPENING_BALANCE");
        if (openRow != null) {
            openRow.setValues(new LinkedHashMap<>(openingBalanceMap));
        }

        CashflowReportMatrixRow netRow = findRow(rows, "NET_CASHFLOW");
        if (netRow != null) {
            netRow.setValues(new LinkedHashMap<>(netCashflowMap));
        }

        CashflowReportMatrixRow closeRow = findRow(rows, "CLOSING_BALANCE");
        if (closeRow != null) {
            closeRow.setValues(new LinkedHashMap<>(closingBalanceMap));
        }
    }

    private CashflowReportMatrixRow findRow(List<CashflowReportMatrixRow> rows, String rowKey) {
        for (CashflowReportMatrixRow r : rows) {
            if (rowKey.equals(r.getRowKey())) return r;
        }
        return null;
    }

    private CashflowPeriodAmountDTO getRowValues(List<CashflowReportMatrixRow> rows, String rowKey, String periodKey) {
        CashflowReportMatrixRow r = findRow(rows, rowKey);
        if (r != null && r.getValues() != null && r.getValues().containsKey(periodKey)) {
            return r.getValues().get(periodKey);
        }
        return CashflowPeriodAmountDTO.of(BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
