package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.new_feature.dto.CashBalanceBreakdownDTO;
import com.xdp.erp.accounting.new_feature.dto.SnapshotReportDataContainer;
import com.xdp.erp.accounting.new_feature.dto.request.CashflowReportFilterReq;
import com.xdp.erp.accounting.new_feature.dto.response.*;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHistory;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastDetailRepo;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHeaderRepo;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHistoryRepo;
import com.xdp.erp.accounting.new_feature.utils.CashflowCommonUtils;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.SetOfBookDTO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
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

    @Autowired(required = false)
    private CashflowForecastHistoryService historyService;

    @Autowired(required = false)
    private CashflowForecastHistoryRepo historyRepo;

    public CashflowForecastHistoryService getHistoryService() {
        if (this.historyService != null) {
            return this.historyService;
        }
        if (this.historyRepo != null) {
            this.historyService = new CashflowForecastHistoryService(this.historyRepo);
            return this.historyService;
        }
        return null;
    }

    @Autowired(required = false)
    public void setHistoryService(CashflowForecastHistoryService historyService) {
        this.historyService = historyService;
    }

    @Autowired(required = false)
    public void setHistoryRepo(CashflowForecastHistoryRepo historyRepo) {
        this.historyRepo = historyRepo;
        if (this.historyService == null && historyRepo != null) {
            this.historyService = new CashflowForecastHistoryService(historyRepo);
        }
    }

    private CashflowBalanceResolver getCashflowBalanceResolver() {
        if (this.cashflowBalanceResolver != null) {
            return this.cashflowBalanceResolver;
        }
        return new CashflowBalanceResolver(this.erpMdModuleService, this.glTransDetailsRepo);
    }

    private static final ZoneId VN_ZONE = CashflowCommonUtils.VN_ZONE;

    public CashflowReportMatrixResponse generateReport(Long cid, String uid, CashflowReportFilterReq req) {
        String displayType = CashflowCommonUtils.normalizeDisplayType(req != null ? req.getDisplayType() : null);

        // 1. Phân giải dải thời gian từ fromDate / toDate hoặc mặc định cả năm tài chính
        CashflowCommonUtils.ResolvedDateRange range = CashflowCommonUtils.resolveDateRange(
                req != null ? req.getFromDate() : null,
                req != null ? req.getToDate() : null,
                req != null ? req.getYear() : null);
        YearMonth startYm = range.startYm();
        YearMonth endYm = range.endYm();
        boolean hasCustomDateRange = range.hasCustomDateRange();
        int reportYear = range.reportYear();

        int currentMonth = CashflowCommonUtils.resolveCurrentMonth(req != null ? req.getCurrentMonth() : null, reportYear);

        // 2. Lấy cấu hình Danh mục Loại dòng tiền từ Master Data
        List<CashflowTypeDTO> allCashflowTypes = fetchCashflowTypes(cid, uid);

        // 3. Tải dữ liệu Dự báo cho dải thời gian báo cáo
        Instant rangeStart = CashflowCommonUtils.toMonthStartInstant(startYm);
        Instant rangeEnd = CashflowCommonUtils.toMonthEndInstant(endYm);

        List<CashflowForecastHeader> rangeHeaders;
        if (!hasCustomDateRange) {
            rangeHeaders = headerRepo.findHeadersInDateRangeAsc(cid, rangeStart, rangeEnd, "%/" + reportYear);
        } else {
            List<CashflowForecastHeader> fetched = headerRepo.findHeadersInDateRange(cid, rangeStart, rangeEnd);
            rangeHeaders = fetched != null ? new ArrayList<>(fetched) : new ArrayList<>();
            rangeHeaders.sort(Comparator.comparing(CashflowForecastHeader::getStartDate, Comparator.nullsLast(Comparator.naturalOrder())));
        }

        Map<YearMonth, List<CashflowForecastHeader>> headersByYm = new HashMap<>();
        if (rangeHeaders != null) {
            for (CashflowForecastHeader h : rangeHeaders) {
                YearMonth hYm = CashflowCommonUtils.resolveYearMonthFromHeader(h);
                if (hYm != null && !hYm.isBefore(startYm) && !hYm.isAfter(endYm)) {
                    headersByYm.computeIfAbsent(hYm, k -> new ArrayList<>()).add(h);
                }
            }
        }

        List<YearMonth> activeMonths = headersByYm.keySet().stream().sorted().collect(Collectors.toList());

        // Báo cáo dự báo dòng tiền ăn theo dự báo dòng tiền: có bao nhiêu dự báo thì mới lên từng đấy tháng, còn không thì để trống.
        if (activeMonths.isEmpty()) {
            List<CashflowReportMatrixRow> matrixRows = buildMatrixRows(allCashflowTypes);
            return CashflowReportMatrixResponse.builder()
                    .year(reportYear)
                    .displayType(displayType)
                    .currentMonth(currentMonth)
                    .periods(Collections.emptyList())
                    .rows(matrixRows)
                    .build();
        }

        // 4. Tạo danh sách các Cột Kỳ (Periods) dựa trên các tháng có dự báo dòng tiền
        List<CashflowReportPeriodDTO> periods = buildPeriodsForForecasts(activeMonths, startYm, hasCustomDateRange, reportYear);

        // Danh sách các kỳ tháng (loại trừ các cột lũy kế / tổng cộng)
        List<CashflowReportPeriodDTO> monthPeriods = periods.stream()
                .filter(p -> !Boolean.TRUE.equals(p.getIsCumulative()))
                .collect(Collectors.toList());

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
            Instant mStart = CashflowCommonUtils.toMonthStartInstant(ym);
            Instant mEnd = CashflowCommonUtils.toMonthEndInstant(ym);
            Map<Long, BigDecimal> directActuals = actualAmountService.calculateDirectActualAmounts(cid, mStart, mEnd);
            if (directActuals != null && !directActuals.isEmpty()) {
                mergeDirectActuals(directActuals, cashflowTypeById, typeCodeMap, typeIdMap);
            }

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
        YearMonth firstActiveYm = activeMonths.get(0);
        Instant firstMonthStart = CashflowCommonUtils.toMonthStartInstant(firstActiveYm);

        BigDecimal initialForecastOpening = resolveInitialForecastOpeningBalance(cid, uid, rangeHeaders, firstMonthStart, firstActiveYm);
        BigDecimal initialActualOpening = resolveInitialActualOpeningBalance(cid, uid, firstMonthStart);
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
        fillCumulativeColumns(cid, uid, firstActiveYm, endYm, hasCustomDateRange, reportYear, currentMonth,
                monthPeriods, matrixRows, allCashflowTypes,
                openingBalanceMap, netCashflowMap, closingBalanceMap,
                initialForecastOpening, initialActualOpening, firstMonthStart);

        // 13. Gắn kết quả các hàng Số dư vào danh sách matrixRows
        assignBalanceRows(matrixRows, openingBalanceMap, netCashflowMap, closingBalanceMap);

        // 14. Bổ sung số dư cho TOTAL / FULL_YEAR cho mọi loại tiền và tổng hợp
        fillTotalSnapshotData(matrixRows, monthPeriods);

        return CashflowReportMatrixResponse.builder()
                .year(reportYear)
                .displayType(displayType)
                .currentMonth(currentMonth)
                .periods(periods)
                .rows(matrixRows)
                .build();
    }

    private List<CashflowReportPeriodDTO> buildPeriodsForForecasts(List<YearMonth> activeMonths, YearMonth startYm, boolean hasCustomDateRange, int reportYear) {
        if (CollectionUtils.isEmpty(activeMonths)) {
            return Collections.emptyList();
        }
        List<CashflowReportPeriodDTO> list = new ArrayList<>();

        // 1. Cột Lũy kế đến
        YearMonth prevYm = hasCustomDateRange ? activeMonths.get(0).minusMonths(1) : YearMonth.of(reportYear - 1, 12);
        String prevPeriodKey = hasCustomDateRange ? "PREV_PERIOD" : "PREV_YEAR";
        String prevPeriodName = CashflowCommonUtils.formatCumulativePeriodName(prevYm);

        list.add(CashflowReportPeriodDTO.builder()
                .periodKey(prevPeriodKey)
                .periodName(prevPeriodName)
                .month(prevYm.getMonthValue())
                .year(prevYm.getYear())
                .isCumulative(true)
                .build());

        // 2. Danh sách các Tháng thực tế có dự báo dòng tiền
        for (YearMonth cur : activeMonths) {
            String pKey = CashflowCommonUtils.formatPeriodKey(cur.getMonthValue(), cur.getYear());
            String pName = CashflowCommonUtils.formatPeriodName(cur.getMonthValue(), cur.getYear());

            list.add(CashflowReportPeriodDTO.builder()
                    .periodKey(pKey)
                    .periodName(pName)
                    .month(cur.getMonthValue())
                    .year(cur.getYear())
                    .isCumulative(false)
                    .build());
        }

        // 3. Cột Tổng cộng
        list.add(CashflowReportPeriodDTO.builder()
                .periodKey("TOTAL")
                .periodName(CashflowCommonUtils.formatTotalPeriodName())
                .month(null)
                .year(null)
                .isCumulative(true)
                .build());

        return list;
    }

    private List<CashflowReportPeriodDTO> buildPeriods(YearMonth startYm, YearMonth endYm, boolean hasCustomDateRange, int currentMonth, int reportYear) {
        List<CashflowReportPeriodDTO> list = new ArrayList<>();

        // 1. Cột Lũy kế đến (đến tháng trước đó của fromDate)
        YearMonth prevYm = startYm.minusMonths(1);
        String prevPeriodKey = hasCustomDateRange ? "PREV_PERIOD" : "PREV_YEAR";
        String prevPeriodName = CashflowCommonUtils.formatCumulativePeriodName(prevYm);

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
            String pKey = CashflowCommonUtils.formatPeriodKey(cur.getMonthValue(), cur.getYear());
            String pName = CashflowCommonUtils.formatPeriodName(cur.getMonthValue(), cur.getYear());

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
                .periodName(CashflowCommonUtils.formatTotalPeriodName())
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
                .parentId(c.getParentId())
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

    private void evaluateFormulasForMonth(List<CashflowTypeDTO> allTypes,
                                          Map<String, CashflowPeriodAmountDTO> typeCodeMap,
                                          Map<Long, CashflowPeriodAmountDTO> typeIdMap) {
        if (CollectionUtils.isEmpty(allTypes)) {
            return;
        }

        Map<Long, BigDecimal> forecastById = new HashMap<>();
        Map<Long, BigDecimal> actualById = new HashMap<>();
        Map<String, BigDecimal> forecastByCode = new HashMap<>();
        Map<String, BigDecimal> actualByCode = new HashMap<>();

        typeIdMap.forEach((id, dto) -> {
            forecastById.put(id, dto.getForecastAmount() != null ? dto.getForecastAmount() : BigDecimal.ZERO);
            actualById.put(id, dto.getActualAmount() != null ? dto.getActualAmount() : BigDecimal.ZERO);
        });
        typeCodeMap.forEach((code, dto) -> {
            forecastByCode.put(code, dto.getForecastAmount() != null ? dto.getForecastAmount() : BigDecimal.ZERO);
            actualByCode.put(code, dto.getActualAmount() != null ? dto.getActualAmount() : BigDecimal.ZERO);
        });

        OperationExpressionEvaluator.evaluateTypeFormulas(allTypes, forecastById, forecastByCode, operationEvaluator);
        OperationExpressionEvaluator.evaluateTypeFormulas(allTypes, actualById, actualByCode, operationEvaluator);

        for (CashflowTypeDTO cf : allTypes) {
            String code = StringUtils.hasText(cf.getCashflowTypeCode()) ? cf.getCashflowTypeCode().trim().toUpperCase() : null;
            boolean isSummary = StringUtils.hasText(cf.getOperation())
                    || (cf.getId() != null && (forecastById.containsKey(cf.getId()) || actualById.containsKey(cf.getId())));
            if (!isSummary) {
                continue;
            }
            BigDecimal f = cf.getId() != null ? forecastById.get(cf.getId()) : (code != null ? forecastByCode.get(code) : null);
            BigDecimal a = cf.getId() != null ? actualById.get(cf.getId()) : (code != null ? actualByCode.get(code) : null);
            if (f != null || a != null) {
                CashflowPeriodAmountDTO dto = CashflowPeriodAmountDTO.of(
                        f != null ? f : BigDecimal.ZERO,
                        a != null ? a : BigDecimal.ZERO);
                if (code != null) {
                    typeCodeMap.put(code, dto);
                }
                if (cf.getId() != null) {
                    typeIdMap.put(cf.getId(), dto);
                }
            }
        }
    }

    private List<CashflowReportMatrixRow> buildMatrixRows(List<CashflowTypeDTO> allCashflowTypes) {
        return buildMatrixRows(allCashflowTypes, false);
    }

    private List<CashflowReportMatrixRow> buildMatrixRows(List<CashflowTypeDTO> allCashflowTypes, boolean withBreakdown) {
        List<CashflowReportMatrixRow> rows = new ArrayList<>();

        // 1. SỐ DƯ TIỀN ĐẦU KỲ
        rows.add(CashflowReportMatrixRow.builder()
                .rowKey("OPENING_BALANCE")
                .displayName(CashflowCommonUtils.localizedText("cashflow.report.row.opening-balance", "SỐ DƯ TIỀN ĐẦU KỲ"))
                .nature("opening_balance")
                .level(1)
                .isBold(true)
                .isGroup(withBreakdown)
                .build());
        if (withBreakdown) {
            rows.add(CashflowReportMatrixRow.builder().rowKey("OPENING_CASH").displayName("1.1. " + cashText()).nature("opening_balance").level(2).isBold(false).isGroup(false).build());
            rows.add(CashflowReportMatrixRow.builder().rowKey("OPENING_BANK").displayName("1.2. " + bankText()).nature("opening_balance").level(2).isBold(false).isGroup(false).build());
            rows.add(CashflowReportMatrixRow.builder().rowKey("OPENING_DEPOSIT").displayName("1.3. " + depositText()).nature("opening_balance").level(2).isBold(false).isGroup(false).build());
        }

        // 2. DÒNG TIỀN THU (Parent row)
        CashflowReportMatrixRow inflowTotalRow = CashflowReportMatrixRow.builder()
                .rowKey("INFLOW_TOTAL")
                .displayName(CashflowCommonUtils.localizedText("cashflow.report.row.inflow", "DÒNG TIỀN THU"))
                .nature("inflow")
                .level(1)
                .isBold(true)
                .isGroup(true)
                .build();
        rows.add(inflowTotalRow);

        // Các chỉ tiêu DÒNG TIỀN THU (gom nhóm theo cashflowTypeGroup hoặc hiển thị phẳng)
        List<CashflowTypeDTO> inflowTypes = allCashflowTypes.stream()
                .filter(c -> "inflow".equalsIgnoreCase(c.getNature()))
                .collect(Collectors.toList());
        appendNatureGroupedRows(rows, inflowTypes, "inflow", "GRP_INFLOW_");

        // 3. DÒNG TIỀN CHI (Parent row)
        CashflowReportMatrixRow outflowTotalRow = CashflowReportMatrixRow.builder()
                .rowKey("OUTFLOW_TOTAL")
                .displayName(CashflowCommonUtils.localizedText("cashflow.report.row.outflow", "DÒNG TIỀN CHI"))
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
        appendNatureGroupedRows(rows, outflowTypes, "outflow", "GRP_");

        // 4. DÒNG TIỀN TRONG KỲ (Net Cashflow)
        rows.add(CashflowReportMatrixRow.builder()
                .rowKey("NET_CASHFLOW")
                .displayName(CashflowCommonUtils.localizedText("cashflow.report.row.net-cashflow", "DÒNG TIỀN TRONG KỲ"))
                .nature("net_cashflow")
                .level(1)
                .isBold(true)
                .isGroup(false)
                .build());

        // 5. SỐ DƯ CUỐI KỲ (Hàng tổng kết cuối bảng)
        rows.add(CashflowReportMatrixRow.builder()
                .rowKey("CLOSING_BALANCE")
                .displayName(CashflowCommonUtils.localizedText("cashflow.report.row.closing-balance", "SỐ DƯ CUỐI KỲ"))
                .nature("closing_balance")
                .level(1)
                .isBold(true)
                .isGroup(withBreakdown)
                .build());
        if (withBreakdown) {
            rows.add(CashflowReportMatrixRow.builder().rowKey("CLOSING_CASH").displayName("5.1. " + cashText()).nature("closing_balance").level(2).isBold(false).isGroup(false).build());
            rows.add(CashflowReportMatrixRow.builder().rowKey("CLOSING_BANK").displayName("5.2. " + bankText()).nature("closing_balance").level(2).isBold(false).isGroup(false).build());
            rows.add(CashflowReportMatrixRow.builder().rowKey("CLOSING_DEPOSIT").displayName("5.3. " + depositText()).nature("closing_balance").level(2).isBold(false).isGroup(false).build());
        }

        return rows;
    }

    private static String cashText() {
        return CashflowCommonUtils.localizedText("cashflow.report.row.cash", "Tiền mặt");
    }

    private static String bankText() {
        return CashflowCommonUtils.localizedText("cashflow.report.row.bank", "Tiền gửi ngân hàng");
    }

    private static String depositText() {
        return CashflowCommonUtils.localizedText("cashflow.report.row.deposit", "Kỳ phiếu / TGTK dưới 1 tháng");
    }

    /** Khóa nhóm dùng để cộng tổng nhóm con: theo tên nhóm gốc, không theo displayName (đã dịch). */
    private static String groupLookupKey(CashflowReportMatrixRow row) {
        if (StringUtils.hasText(row.getCashflowTypeGroupName())) {
            return row.getCashflowTypeGroupName().trim();
        }
        return StringUtils.hasText(row.getDisplayName()) ? row.getDisplayName().trim() : null;
    }

    private void appendNatureGroupedRows(List<CashflowReportMatrixRow> rows,
                                         List<CashflowTypeDTO> typeList,
                                         String nature,
                                         String rowKeyPrefix) {
        Map<String, List<CashflowTypeDTO>> grouped = new LinkedHashMap<>();
        for (CashflowTypeDTO c : typeList) {
            String groupKey = StringUtils.hasText(c.getCashflowTypeGroupName())
                    ? c.getCashflowTypeGroupName().trim()
                    : (StringUtils.hasText(c.getCashflowTypeGroup()) ? c.getCashflowTypeGroup().trim() : "Khác");
            grouped.computeIfAbsent(groupKey, k -> new ArrayList<>()).add(c);
        }

        for (Map.Entry<String, List<CashflowTypeDTO>> entry : grouped.entrySet()) {
            String groupName = entry.getKey();
            List<CashflowTypeDTO> subList = entry.getValue();

            // Nếu chỉ có 1 nhóm duy nhất và không đặt tên thì không tạo nhóm con
            boolean createSubGroup = !("Khác".equals(groupName) && grouped.size() == 1);
            if (createSubGroup) {
                String groupKey = rowKeyPrefix + groupName.replaceAll("[^a-zA-Z0-9_]", "_").toUpperCase();
                rows.add(CashflowReportMatrixRow.builder()
                        .rowKey(groupKey)
                        .displayName("Khác".equals(groupName)
                                ? CashflowCommonUtils.localizedText("cashflow.report.row.other-group", "Khác")
                                : groupName)
                        .nature(nature)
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

        // Gom theo các nhóm con của inflow và outflow
        Map<String, BigDecimal> subGroupInflowF = new HashMap<>();
        Map<String, BigDecimal> subGroupInflowA = new HashMap<>();
        Map<String, BigDecimal> subGroupOutflowF = new HashMap<>();
        Map<String, BigDecimal> subGroupOutflowA = new HashMap<>();

        Set<Long> parentIds = rows.stream()
                .map(CashflowReportMatrixRow::getParentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        for (CashflowReportMatrixRow row : rows) {
            if (Boolean.TRUE.equals(row.getIsGroup()) || row.getNature() == null) {
                continue;
            }

            // Không cộng dồn các chỉ tiêu tổng hợp / công thức SpEL / cha có con vào tổng Dòng tiền thu / chi để tránh tính trùng (double counting)
            boolean isSummaryItem = StringUtils.hasText(row.getOperation())
                    || "summary".equalsIgnoreCase(row.getType())
                    || (row.getCashflowTypeId() != null && parentIds.contains(row.getCashflowTypeId()));
            if (isSummaryItem) {
                continue;
            }

            CashflowPeriodAmountDTO val = row.getValues().getOrDefault(pKey, CashflowPeriodAmountDTO.of(BigDecimal.ZERO, BigDecimal.ZERO));
            String gName = StringUtils.hasText(row.getCashflowTypeGroupName())
                    ? row.getCashflowTypeGroupName().trim()
                    : (StringUtils.hasText(row.getCashflowTypeGroup()) ? row.getCashflowTypeGroup().trim() : "Khác");

            if ("inflow".equalsIgnoreCase(row.getNature())) {
                totalInflowF = totalInflowF.add(val.getForecastAmount());
                totalInflowA = totalInflowA.add(val.getActualAmount());

                subGroupInflowF.put(gName, subGroupInflowF.getOrDefault(gName, BigDecimal.ZERO).add(val.getForecastAmount()));
                subGroupInflowA.put(gName, subGroupInflowA.getOrDefault(gName, BigDecimal.ZERO).add(val.getActualAmount()));
            } else if ("outflow".equalsIgnoreCase(row.getNature())) {
                totalOutflowF = totalOutflowF.add(val.getForecastAmount());
                totalOutflowA = totalOutflowA.add(val.getActualAmount());

                subGroupOutflowF.put(gName, subGroupOutflowF.getOrDefault(gName, BigDecimal.ZERO).add(val.getForecastAmount()));
                subGroupOutflowA.put(gName, subGroupOutflowA.getOrDefault(gName, BigDecimal.ZERO).add(val.getActualAmount()));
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

        // Điền vào các nhóm con của inflow
        for (CashflowReportMatrixRow row : rows) {
            if (Boolean.TRUE.equals(row.getIsGroup()) && "inflow".equalsIgnoreCase(row.getNature())
                    && !"INFLOW_TOTAL".equals(row.getRowKey()) && StringUtils.hasText(groupLookupKey(row))) {
                BigDecimal f = subGroupInflowF.getOrDefault(groupLookupKey(row), BigDecimal.ZERO);
                BigDecimal a = subGroupInflowA.getOrDefault(groupLookupKey(row), BigDecimal.ZERO);
                row.getValues().put(pKey, CashflowPeriodAmountDTO.of(f, a));
            }
        }

        // Điền vào các nhóm con của outflow
        for (CashflowReportMatrixRow row : rows) {
            if (Boolean.TRUE.equals(row.getIsGroup()) && "outflow".equalsIgnoreCase(row.getNature())
                    && !"OUTFLOW_TOTAL".equals(row.getRowKey()) && StringUtils.hasText(groupLookupKey(row))) {
                BigDecimal f = subGroupOutflowF.getOrDefault(groupLookupKey(row), BigDecimal.ZERO);
                BigDecimal a = subGroupOutflowA.getOrDefault(groupLookupKey(row), BigDecimal.ZERO);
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
                    .orElse(null);

            if (startHeader != null && startHeader.getOpeningBalance() != null && startHeader.getOpeningBalance().compareTo(BigDecimal.ZERO) != 0) {
                return startHeader.getOpeningBalance();
            }
        }

        // Kế thừa Tồn cuối kỳ của header kỳ trước liền kề nếu có
        if (headerRepo != null) {
            Optional<CashflowForecastHeader> prevPeriodOpt = headerRepo
                    .findFirstByCompanyIdAndStatusAndStartDateLessThanOrderByStartDateDesc(cid, 1, rangeStart);
            if (prevPeriodOpt.isPresent()) {
                CashflowForecastHeader prev = prevPeriodOpt.get();
                if (prev.getClosingBalance() != null && prev.getClosingBalance().compareTo(BigDecimal.ZERO) != 0) {
                    return prev.getClosingBalance();
                }
                if (prev.getOpeningBalance() != null && prev.getOpeningBalance().compareTo(BigDecimal.ZERO) != 0) {
                    return prev.getOpeningBalance();
                }
            }
        }

        return resolveInitialActualOpeningBalance(cid, uid, rangeStart);
    }

    private BigDecimal resolveInitialActualOpeningBalance(Long cid, String uid, Instant asOfDate) {
        return getCashflowBalanceResolver().resolveActualCashBalance(cid, uid, asOfDate);
    }

    private void computeCumulativeColumn(List<CashflowReportMatrixRow> rows, List<String> sourcePeriodKeys, String... targetPeriodKeys) {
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
            CashflowPeriodAmountDTO combined = CashflowPeriodAmountDTO.of(totalF, totalA);
            for (String targetKey : targetPeriodKeys) {
                row.getValues().put(targetKey, combined);
            }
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
            pastStart = CashflowCommonUtils.toMonthStartInstant(YearMonth.of(reportYear, 1));
            pastEnd = rangeStart.minusMillis(1);
            if (rangeStart.isAfter(pastStart)) {
                List<CashflowForecastHeader> fetched = headerRepo.findHeadersInDateRange(cid, pastStart, pastEnd);
                pastHeaders = fetched != null ? new ArrayList<>(fetched) : new ArrayList<>();
            } else {
                pastHeaders = Collections.emptyList();
            }
        } else {
            pastStart = CashflowCommonUtils.toMonthStartInstant(YearMonth.of(reportYear - 1, 1));
            pastEnd = CashflowCommonUtils.toMonthEndInstant(YearMonth.of(reportYear - 1, 12));
            pastHeaders = headerRepo.findAllBeforeStartDate(cid, rangeStart);
            if (pastHeaders == null) {
                pastHeaders = Collections.emptyList();
            }
        }

        BigDecimal pastForecastOpening = BigDecimal.ZERO;
        BigDecimal pastActualOpening = BigDecimal.ZERO;
        BigDecimal pastForecastClosing = null;
        BigDecimal pastActualClosing = null;

        Map<String, CashflowPeriodAmountDTO> pastDataByTypeCode = new HashMap<>();
        Map<Long, CashflowPeriodAmountDTO> pastDataByTypeId = new HashMap<>();

        // Ưu tiên 1: Đọc từ historyService nếu đã có snapshot lịch sử quá khứ
        YearMonth cumulativeTargetYm = hasCustomDateRange ? (startYm != null ? startYm.minusMonths(1) : YearMonth.of(reportYear, 1).minusMonths(1)) : YearMonth.of(reportYear - 1, 12);
        List<CashflowForecastHistory> pastHistories = Collections.emptyList();
        CashflowForecastHistoryService histSvc = getHistoryService();
        if (histSvc != null) {
            try {
                pastHistories = histSvc.getActiveHistoryUpToPeriod(cid, cumulativeTargetYm.getYear(), cumulativeTargetYm.getMonthValue());
            } catch (Exception ex) {
                log.warn("Query historyService for cumulative error: {}", ex.getMessage());
            }
        }

        if (!CollectionUtils.isEmpty(pastHistories)) {
            int targetYear = cumulativeTargetYm.getYear();
            List<CashflowForecastHistory> targetHistories = hasCustomDateRange
                    ? pastHistories.stream().filter(h -> h.getYear() != null && (h.getYear() < targetYear || (h.getYear() == targetYear && h.getMonth() != null && h.getMonth() <= cumulativeTargetYm.getMonthValue()))).collect(Collectors.toList())
                    : pastHistories.stream().filter(h -> h.getYear() != null && h.getYear() == targetYear).collect(Collectors.toList());

            if (targetHistories.isEmpty()) {
                targetHistories = pastHistories;
            }

            for (CashflowForecastHistory h : targetHistories) {
                if (StringUtils.hasText(h.getCashflowTypeCode())) {
                    String code = h.getCashflowTypeCode().trim().toUpperCase();
                    BigDecimal f = h.getForecastAmount() != null ? h.getForecastAmount() : BigDecimal.ZERO;
                    BigDecimal a = h.getActualAmount() != null ? h.getActualAmount() : BigDecimal.ZERO;
                    CashflowPeriodAmountDTO existing = pastDataByTypeCode.getOrDefault(code, CashflowPeriodAmountDTO.of(BigDecimal.ZERO, BigDecimal.ZERO));
                    pastDataByTypeCode.put(code, CashflowPeriodAmountDTO.of(existing.getForecastAmount().add(f), existing.getActualAmount().add(a)));
                }
                if (h.getCashflowTypeId() != null) {
                    Long cfId = h.getCashflowTypeId();
                    BigDecimal f = h.getForecastAmount() != null ? h.getForecastAmount() : BigDecimal.ZERO;
                    BigDecimal a = h.getActualAmount() != null ? h.getActualAmount() : BigDecimal.ZERO;
                    CashflowPeriodAmountDTO existing = pastDataByTypeId.getOrDefault(cfId, CashflowPeriodAmountDTO.of(BigDecimal.ZERO, BigDecimal.ZERO));
                    pastDataByTypeId.put(cfId, CashflowPeriodAmountDTO.of(existing.getForecastAmount().add(f), existing.getActualAmount().add(a)));
                }
            }

            List<CashflowForecastHistory> openList = targetHistories.stream()
                    .filter(h -> "OPENING_BALANCE".equalsIgnoreCase(h.getRowKey()))
                    .sorted(Comparator.comparing(CashflowForecastHistory::getYear).thenComparing(CashflowForecastHistory::getMonth))
                    .collect(Collectors.toList());
            if (!openList.isEmpty()) {
                CashflowForecastHistory firstOpen = openList.get(0);
                pastForecastOpening = firstOpen.getForecastAmount() != null ? firstOpen.getForecastAmount() : BigDecimal.ZERO;
                pastActualOpening = firstOpen.getActualAmount() != null ? firstOpen.getActualAmount() : BigDecimal.ZERO;
            }

            List<CashflowForecastHistory> closeList = targetHistories.stream()
                    .filter(h -> "CLOSING_BALANCE".equalsIgnoreCase(h.getRowKey()))
                    .sorted(Comparator.comparing(CashflowForecastHistory::getYear).thenComparing(CashflowForecastHistory::getMonth))
                    .collect(Collectors.toList());
            if (!closeList.isEmpty()) {
                CashflowForecastHistory lastClose = closeList.get(closeList.size() - 1);
                pastForecastClosing = lastClose.getForecastAmount() != null ? lastClose.getForecastAmount() : BigDecimal.ZERO;
                pastActualClosing = lastClose.getActualAmount() != null ? lastClose.getActualAmount() : BigDecimal.ZERO;
            }

            // Điền các hàng phân rã số dư nếu có
            Map<String, CashflowForecastHistory> latestByRowKey = targetHistories.stream()
                    .filter(h -> StringUtils.hasText(h.getRowKey()))
                    .collect(Collectors.toMap(h -> h.getRowKey().trim().toUpperCase(), h -> h, (a, b) -> b));
            fillBalanceRowValues(matrixRows, "CLOSING_CASH", prevPeriodKey, hasCustomDateRange, latestByRowKey, "CLOSING_CASH");
            fillBalanceRowValues(matrixRows, "CLOSING_BANK", prevPeriodKey, hasCustomDateRange, latestByRowKey, "CLOSING_BANK");
            fillBalanceRowValues(matrixRows, "CLOSING_DEPOSIT", prevPeriodKey, hasCustomDateRange, latestByRowKey, "CLOSING_DEPOSIT");

            Map<String, CashflowForecastHistory> earliestByRowKey = targetHistories.stream()
                    .filter(h -> StringUtils.hasText(h.getRowKey()))
                    .collect(Collectors.toMap(h -> h.getRowKey().trim().toUpperCase(), h -> h, (a, b) -> a));
            fillBalanceRowValues(matrixRows, "OPENING_CASH", prevPeriodKey, hasCustomDateRange, earliestByRowKey, "OPENING_CASH");
            fillBalanceRowValues(matrixRows, "OPENING_BANK", prevPeriodKey, hasCustomDateRange, earliestByRowKey, "OPENING_BANK");
            fillBalanceRowValues(matrixRows, "OPENING_DEPOSIT", prevPeriodKey, hasCustomDateRange, earliestByRowKey, "OPENING_DEPOSIT");
        } else if (!pastHeaders.isEmpty()) {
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

        // Bổ sung số thực tế trực tiếp từ chứng từ phát sinh nếu chưa có snapshot
        if (CollectionUtils.isEmpty(pastHistories) && pastStart != null && pastEnd != null && !pastStart.isAfter(pastEnd)) {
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
        openingBalanceMap.put(prevPeriodKey, CashflowPeriodAmountDTO.of(pastForecastOpening, pastActualOpening));
        BigDecimal finalCloseF = pastForecastClosing != null ? pastForecastClosing : initialForecastOpening;
        BigDecimal finalCloseA = pastActualClosing != null ? pastActualClosing : initialActualOpening;
        closingBalanceMap.put(prevPeriodKey, CashflowPeriodAmountDTO.of(finalCloseF, finalCloseA));
        BigDecimal prevNetF = finalCloseF.subtract(pastForecastOpening);
        BigDecimal prevNetA = finalCloseA.subtract(pastActualOpening);
        netCashflowMap.put(prevPeriodKey, CashflowPeriodAmountDTO.of(prevNetF, prevNetA));
        if (!hasCustomDateRange) {
            openingBalanceMap.put("PREV_YEAR", CashflowPeriodAmountDTO.of(pastForecastOpening, pastActualOpening));
            closingBalanceMap.put("PREV_YEAR", CashflowPeriodAmountDTO.of(finalCloseF, finalCloseA));
            netCashflowMap.put("PREV_YEAR", CashflowPeriodAmountDTO.of(prevNetF, prevNetA));
        }

        // 2. TÍNH CỘT TỔNG CỘNG (TOTAL & FULL_YEAR) - Tổng hợp tất cả các tháng từ startYm đến endYm
        List<String> totalKeys = monthPeriods.stream().map(CashflowReportPeriodDTO::getPeriodKey).collect(Collectors.toList());
        computeCumulativeColumn(matrixRows, totalKeys, "TOTAL", "FULL_YEAR");

        CashflowPeriodAmountDTO totalInflow = getRowValues(matrixRows, "INFLOW_TOTAL", "TOTAL");
        CashflowPeriodAmountDTO totalOutflow = getRowValues(matrixRows, "OUTFLOW_TOTAL", "TOTAL");
        BigDecimal totalNetF = totalInflow.getForecastAmount().subtract(totalOutflow.getForecastAmount());
        BigDecimal totalNetA = totalInflow.getActualAmount().subtract(totalOutflow.getActualAmount());
        CashflowPeriodAmountDTO netVal = CashflowPeriodAmountDTO.of(totalNetF, totalNetA);
        netCashflowMap.put("TOTAL", netVal);
        netCashflowMap.put("FULL_YEAR", netVal);

        CashflowPeriodAmountDTO openVal = CashflowPeriodAmountDTO.of(initialForecastOpening, initialActualOpening);
        openingBalanceMap.put("TOTAL", openVal);
        openingBalanceMap.put("FULL_YEAR", openVal);

        String lastMonthKey = !monthPeriods.isEmpty() ? monthPeriods.get(monthPeriods.size() - 1).getPeriodKey() : "M12";
        CashflowPeriodAmountDTO lastMonthClose = closingBalanceMap.getOrDefault(lastMonthKey, openVal);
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

    /**
     * Báo cáo dự báo Dòng tiền đọc trực tiếp từ Snapshot lịch sử (cashflow_forecast_history).
     * Tự động hiển thị phân rã 3 loại tiền: Tiền mặt (111), Tiền gửi NH (112), Kỳ phiếu / TGTK dưới 1 tháng (128).
     */
    public CashflowReportMatrixResponse generateReportFromSnapshot(Long cid, String uid, CashflowReportFilterReq req) {
        String displayType = CashflowCommonUtils.normalizeDisplayType(req != null ? req.getDisplayType() : null);

        CashflowCommonUtils.ResolvedDateRange range = CashflowCommonUtils.resolveDateRange(
                req != null ? req.getFromDate() : null,
                req != null ? req.getToDate() : null,
                req != null ? req.getYear() : null
        );
        YearMonth startYm = range.startYm();
        YearMonth endYm = range.endYm();
        boolean hasCustomDateRange = range.hasCustomDateRange();
        int reportYear = range.reportYear();

        int currentMonth = CashflowCommonUtils.resolveCurrentMonth(req != null ? req.getCurrentMonth() : null, reportYear);

        List<CashflowReportPeriodDTO> periods = buildPeriods(startYm, endYm, hasCustomDateRange, currentMonth, reportYear);
        List<CashflowReportPeriodDTO> monthPeriods = periods.stream()
                .filter(p -> !Boolean.TRUE.equals(p.getIsCumulative()))
                .collect(Collectors.toList());

        List<CashflowTypeDTO> allCashflowTypes = fetchCashflowTypes(cid, uid);

        // Xây dựng ma trận hàng có bao gồm 3 dòng phân rã: Tiền mặt, Tiền gửi NH, Kỳ phiếu / TGTK dưới 1 tháng
        List<CashflowReportMatrixRow> matrixRows = buildMatrixRows(allCashflowTypes, true);


        //Lấy toàn bộ data snapshot từ DB
        SnapshotReportDataContainer dataContainer = fetchSnapshotReportData(cid, startYm, endYm);
        //Put data vào các cột tháng trong kỳ báo cáo
        fillMonthlySnapshotData(matrixRows, monthPeriods, startYm, dataContainer);
        //Put data vào cột lũy kế đến trước kỳ
        String prevPeriodKey = hasCustomDateRange ? "PREV_PERIOD" : "PREV_YEAR";
        fillCumulativeSnapshotData(matrixRows, prevPeriodKey, hasCustomDateRange, dataContainer);
        //Put data vào cột tổng cộng
        fillTotalSnapshotData(matrixRows, monthPeriods);

        return CashflowReportMatrixResponse.builder()
                .year(reportYear)
                .displayType(displayType)
                .currentMonth(currentMonth)
                .periods(periods)
                .rows(matrixRows)
                .build();
    }

    /**
     * Truy vấn toàn bộ dữ liệu snapshot từ cashflow_forecast_history từ mốc chứng từ sớm nhất đến hết endYm,
     * phân loại dữ liệu thành:
     * 1. monthlyDataMap: Map dữ liệu theo từng tháng trong dải lọc [startYm, endYm]
     * 2. pastHistories: Danh sách tất cả snapshot trước startYm (từ hóa đơn đầu tiên đến ngày cuối cùng tháng trước startYm)
     * 3. prevMonthSnapshot: Snapshot của tháng liền trước startYm (startYm - 1 tháng)
     * 4. earliestMonthSnapshot: Snapshot của tháng đầu tiên trong lịch sử
     */
    public SnapshotReportDataContainer fetchSnapshotReportData(Long cid, YearMonth startYm, YearMonth endYm) {
        CashflowForecastHistoryService histSvc = getHistoryService();
        if (histSvc == null) {
            return SnapshotReportDataContainer.builder()
                    .monthlyDataMap(Collections.emptyMap())
                    .pastHistories(Collections.emptyList())
                    .prevMonthSnapshot(Collections.emptyMap())
                    .earliestMonthSnapshot(Collections.emptyMap())
                    .build();
        }

        List<CashflowForecastHistory> allHistories = histSvc.getActiveHistoryUpToPeriod(
                cid, endYm.getYear(), endYm.getMonthValue());
        if (CollectionUtils.isEmpty(allHistories)) {
            allHistories = histSvc.getActiveHistoryByYear(cid, startYm.getYear());
            if (CollectionUtils.isEmpty(allHistories)) {
                allHistories = Collections.emptyList();
            }
        }

        Map<YearMonth, Map<String, CashflowForecastHistory>> monthlyDataMap = new HashMap<>();
        List<CashflowForecastHistory> pastHistories = new ArrayList<>();
        Map<YearMonth, Map<String, CashflowForecastHistory>> pastByMonth = new HashMap<>();

        for (CashflowForecastHistory h : allHistories) {
            if (h.getYear() == null || h.getMonth() == null || !StringUtils.hasText(h.getRowKey())) {
                continue;
            }
            YearMonth ym = YearMonth.of(h.getYear(), h.getMonth());
            String rowKey = h.getRowKey().trim().toUpperCase();

            // Nếu nằm trong dải [startYm, endYm] -> đưa vào monthlyDataMap
            if (!ym.isBefore(startYm) && !ym.isAfter(endYm)) {
                monthlyDataMap.computeIfAbsent(ym, k -> new HashMap<>()).put(rowKey, h);
            }
            // Nếu trước startYm -> đưa vào pastHistories
            if (ym.isBefore(startYm)) {
                pastHistories.add(h);
                pastByMonth.computeIfAbsent(ym, k -> new HashMap<>()).put(rowKey, h);
            }
        }

        // Tháng liền trước startYm (startYm - 1 tháng)
        YearMonth targetPrevYm = startYm.minusMonths(1);
        Map<String, CashflowForecastHistory> prevMonthSnapshot = pastByMonth.get(targetPrevYm);
        if (prevMonthSnapshot == null && !pastByMonth.isEmpty()) {
            YearMonth latestPastYm = pastByMonth.keySet().stream().max(YearMonth::compareTo).orElse(null);
            if (latestPastYm != null) {
                prevMonthSnapshot = pastByMonth.get(latestPastYm);
            }
        }
        if (prevMonthSnapshot == null || prevMonthSnapshot.isEmpty()) {
            Instant endOfPrev = CashflowCommonUtils.toMonthEndInstant(targetPrevYm);
            CashBalanceBreakdownDTO glBreakdown = getCashflowBalanceResolver().resolveActualCashBalanceBreakdown(cid, null, endOfPrev);
            if (glBreakdown != null && glBreakdown.getTotalAmount() != null && glBreakdown.getTotalAmount().compareTo(BigDecimal.ZERO) != 0) {
                prevMonthSnapshot = new HashMap<>();
                prevMonthSnapshot.put("CLOSING_BALANCE", CashflowForecastHistory.builder()
                        .rowKey("CLOSING_BALANCE").forecastAmount(glBreakdown.getTotalAmount()).actualAmount(glBreakdown.getTotalAmount()).build());
                prevMonthSnapshot.put("CLOSING_CASH", CashflowForecastHistory.builder()
                        .rowKey("CLOSING_CASH").forecastAmount(glBreakdown.getCashAmount()).actualAmount(glBreakdown.getCashAmount()).build());
                prevMonthSnapshot.put("CLOSING_BANK", CashflowForecastHistory.builder()
                        .rowKey("CLOSING_BANK").forecastAmount(glBreakdown.getBankAmount()).actualAmount(glBreakdown.getBankAmount()).build());
                prevMonthSnapshot.put("CLOSING_DEPOSIT", CashflowForecastHistory.builder()
                        .rowKey("CLOSING_DEPOSIT").forecastAmount(glBreakdown.getDepositAmount()).actualAmount(glBreakdown.getDepositAmount()).build());
            } else {
                prevMonthSnapshot = Collections.emptyMap();
            }
        }

        // Tháng đầu tiên trong lịch sử (earliest month in past)
        Map<String, CashflowForecastHistory> earliestMonthSnapshot = Collections.emptyMap();
        if (!pastByMonth.isEmpty()) {
            YearMonth earliestYm = pastByMonth.keySet().stream().min(YearMonth::compareTo).orElse(null);
            if (earliestYm != null) {
                earliestMonthSnapshot = pastByMonth.get(earliestYm);
            }
        }
        if (earliestMonthSnapshot == null || earliestMonthSnapshot.isEmpty()) {
            if (!prevMonthSnapshot.isEmpty()) {
                earliestMonthSnapshot = prevMonthSnapshot;
            }
        }

        return SnapshotReportDataContainer.builder()
                .monthlyDataMap(monthlyDataMap)
                .pastHistories(pastHistories)
                .prevMonthSnapshot(prevMonthSnapshot)
                .earliestMonthSnapshot(earliestMonthSnapshot)
                .build();
    }

    /**
     * PUT DATA VÀO CÁC CỘT THÁNG (monthPeriods):
     * Điền đầy đủ giá trị dự báo / thực tế vào từng cột tháng từ monthlyDataMap.
     * Tự động kế thừa tồn cuối của tháng trước đó làm tồn đầu tháng đầu tiên nếu tháng đầu tiên chưa có tồn đầu.
     */
    public void fillMonthlySnapshotData(List<CashflowReportMatrixRow> matrixRows,
                                        List<CashflowReportPeriodDTO> monthPeriods,
                                        YearMonth startYm,
                                        SnapshotReportDataContainer dataContainer) {
        Map<YearMonth, Map<String, CashflowForecastHistory>> monthlyDataMap = dataContainer != null && dataContainer.getMonthlyDataMap() != null
                ? dataContainer.getMonthlyDataMap() : Collections.emptyMap();

        for (CashflowReportPeriodDTO mp : monthPeriods) {
            String pKey = mp.getPeriodKey();
            YearMonth ym = YearMonth.of(mp.getYear(), mp.getMonth());
            Map<String, CashflowForecastHistory> monthMap = monthlyDataMap.getOrDefault(ym, Collections.emptyMap());

            for (CashflowReportMatrixRow row : matrixRows) {
                String rKey = row.getRowKey() != null ? row.getRowKey().trim().toUpperCase() : "";
                CashflowForecastHistory h = monthMap.get(rKey);

                if (h != null) {
                    BigDecimal f = h.getForecastAmount() != null ? h.getForecastAmount() : BigDecimal.ZERO;
                    BigDecimal a = h.getActualAmount() != null ? h.getActualAmount() : BigDecimal.ZERO;
                    row.getValues().put(pKey, CashflowPeriodAmountDTO.of(f, a));
                } else {
                    row.getValues().put(pKey, CashflowPeriodAmountDTO.of(BigDecimal.ZERO, BigDecimal.ZERO));
                }
            }
        }

        // Luân chuyển số dư liên tục qua các tháng (Roll-forward)
        for (int i = 0; i < monthPeriods.size(); i++) {
            String mKey = monthPeriods.get(i).getPeriodKey();
            if (i == 0) {
                if (dataContainer != null && dataContainer.getPrevMonthSnapshot() != null && !dataContainer.getPrevMonthSnapshot().isEmpty()) {
                    applyInheritedOpeningBalancesIfMissing(matrixRows, mKey, dataContainer.getPrevMonthSnapshot());
                }
            } else {
                String prevKey = monthPeriods.get(i - 1).getPeriodKey();
                rollForwardMonthlyBalances(matrixRows, prevKey, mKey);
            }
        }
    }

    /**
     * PUT DATA VÀO CỘT LŨY KẾ ĐẾN (PREV_PERIOD / PREV_YEAR):
     * 1. Số tồn cuối: Lấy trực tiếp từ snapshot của THÁNG TRƯỚC ĐÓ (ngày cuối cùng tháng trước fromDate)
     *    cho cả 4 chỉ tiêu: CLOSING_BALANCE, CLOSING_CASH, CLOSING_BANK, CLOSING_DEPOSIT.
     * 2. Số tồn đầu: Lấy trực tiếp từ snapshot của THÁNG ĐẦU TIÊN (thời điểm hóa đơn đầu tiên phát sinh)
     *    cho cả 4 chỉ tiêu: OPENING_BALANCE, OPENING_CASH, OPENING_BANK, OPENING_DEPOSIT.
     * 3. Các chỉ tiêu Thu / Chi: Tổng cộng dồn số phát sinh của tất cả các tháng quá khứ.
     * 4. Dòng tiền trong kỳ (NET_CASHFLOW): INFLOW_TOTAL - OUTFLOW_TOTAL (= CLOSING_BALANCE - OPENING_BALANCE).
     */
    public void fillCumulativeSnapshotData(List<CashflowReportMatrixRow> matrixRows,
                                           String prevPeriodKey,
                                           boolean hasCustomDateRange,
                                           SnapshotReportDataContainer dataContainer) {
        Map<String, CashflowForecastHistory> prevMonth = dataContainer != null && dataContainer.getPrevMonthSnapshot() != null
                ? dataContainer.getPrevMonthSnapshot() : Collections.emptyMap();
        Map<String, CashflowForecastHistory> earliestMonth = dataContainer != null && dataContainer.getEarliestMonthSnapshot() != null
                ? dataContainer.getEarliestMonthSnapshot() : Collections.emptyMap();
        List<CashflowForecastHistory> pastHistories = dataContainer != null && dataContainer.getPastHistories() != null
                ? dataContainer.getPastHistories() : Collections.emptyList();

        // 1. CỘNG DỒN CÁC DÒNG PHÁT SINH THU / CHI VÀ NHÓM CHỈ TIÊU (Non-balance rows)
        Map<String, BigDecimal> pastActualSumByRowKey = new HashMap<>();
        Map<String, BigDecimal> pastForecastSumByRowKey = new HashMap<>();

        for (CashflowForecastHistory h : pastHistories) {
            String rKey = h.getRowKey() != null ? h.getRowKey().trim().toUpperCase() : "";
            if (StringUtils.hasText(rKey) && !CashflowCommonUtils.isBalanceRow(rKey)) {
                if (h.getForecastAmount() != null) {
                    pastForecastSumByRowKey.merge(rKey, h.getForecastAmount(), BigDecimal::add);
                }
                if (h.getActualAmount() != null) {
                    pastActualSumByRowKey.merge(rKey, h.getActualAmount(), BigDecimal::add);
                }
            }
        }

        for (CashflowReportMatrixRow row : matrixRows) {
            String rKey = row.getRowKey() != null ? row.getRowKey().trim().toUpperCase() : "";
            if (!CashflowCommonUtils.isBalanceRow(rKey)) {
                BigDecimal f = pastForecastSumByRowKey.getOrDefault(rKey, BigDecimal.ZERO);
                BigDecimal a = pastActualSumByRowKey.getOrDefault(rKey, BigDecimal.ZERO);
                row.getValues().put(prevPeriodKey, CashflowPeriodAmountDTO.of(f, a));
                if (!hasCustomDateRange && !"PREV_YEAR".equals(prevPeriodKey)) {
                    row.getValues().put("PREV_YEAR", CashflowPeriodAmountDTO.of(f, a));
                }
            }
        }

        // Tính lại tổng cấp cha cho các dòng nhóm Thu/Chi của cột lũy kế nếu có leaf
        BigDecimal directInflowF = pastForecastSumByRowKey.getOrDefault("INFLOW_TOTAL", BigDecimal.ZERO);
        BigDecimal directInflowA = pastActualSumByRowKey.getOrDefault("INFLOW_TOTAL", BigDecimal.ZERO);
        BigDecimal directOutflowF = pastForecastSumByRowKey.getOrDefault("OUTFLOW_TOTAL", BigDecimal.ZERO);
        BigDecimal directOutflowA = pastActualSumByRowKey.getOrDefault("OUTFLOW_TOTAL", BigDecimal.ZERO);

        aggregateGroupValuesForPeriod(matrixRows, prevPeriodKey);
        if (!hasCustomDateRange && !"PREV_YEAR".equals(prevPeriodKey)) {
            aggregateGroupValuesForPeriod(matrixRows, "PREV_YEAR");
        }

        CashflowReportMatrixRow inflowTotalRow = findRow(matrixRows, "INFLOW_TOTAL");
        if (inflowTotalRow != null) {
            CashflowPeriodAmountDTO cur = inflowTotalRow.getValues().get(prevPeriodKey);
            if (cur == null || (cur.getForecastAmount().compareTo(BigDecimal.ZERO) == 0 && cur.getActualAmount().compareTo(BigDecimal.ZERO) == 0)) {
                inflowTotalRow.getValues().put(prevPeriodKey, CashflowPeriodAmountDTO.of(directInflowF, directInflowA));
                if (!hasCustomDateRange && !"PREV_YEAR".equals(prevPeriodKey)) {
                    inflowTotalRow.getValues().put("PREV_YEAR", CashflowPeriodAmountDTO.of(directInflowF, directInflowA));
                }
            }
        }

        CashflowReportMatrixRow outflowTotalRow = findRow(matrixRows, "OUTFLOW_TOTAL");
        if (outflowTotalRow != null) {
            CashflowPeriodAmountDTO cur = outflowTotalRow.getValues().get(prevPeriodKey);
            if (cur == null || (cur.getForecastAmount().compareTo(BigDecimal.ZERO) == 0 && cur.getActualAmount().compareTo(BigDecimal.ZERO) == 0)) {
                outflowTotalRow.getValues().put(prevPeriodKey, CashflowPeriodAmountDTO.of(directOutflowF, directOutflowA));
                if (!hasCustomDateRange && !"PREV_YEAR".equals(prevPeriodKey)) {
                    outflowTotalRow.getValues().put("PREV_YEAR", CashflowPeriodAmountDTO.of(directOutflowF, directOutflowA));
                }
            }
        }

        // 2 & 3. FILL ĐẦY ĐỦ CÁC CHỈ TIÊU TỒN ĐẦU & TỒN CUỐI CỦA CỘT LŨY KẾ
        for (String suffix : Arrays.asList("BALANCE", "CASH", "BANK", "DEPOSIT")) {
            fillBalanceRowValues(matrixRows, "OPENING_" + suffix, prevPeriodKey, hasCustomDateRange, earliestMonth, "OPENING_" + suffix);
            fillBalanceRowValues(matrixRows, "CLOSING_" + suffix, prevPeriodKey, hasCustomDateRange, prevMonth, "CLOSING_" + suffix);
        }

        // 4. DÒNG TIỀN TRONG KỲ CỦA CỘT LŨY KẾ (NET_CASHFLOW)
        CashflowPeriodAmountDTO inflowVal = getRowValues(matrixRows, "INFLOW_TOTAL", prevPeriodKey);
        CashflowPeriodAmountDTO outflowVal = getRowValues(matrixRows, "OUTFLOW_TOTAL", prevPeriodKey);
        BigDecimal netF = inflowVal.getForecastAmount().subtract(outflowVal.getForecastAmount());
        BigDecimal netA = inflowVal.getActualAmount().subtract(outflowVal.getActualAmount());

        CashflowReportMatrixRow netRow = findRow(matrixRows, "NET_CASHFLOW");
        if (netRow != null) {
            netRow.getValues().put(prevPeriodKey, CashflowPeriodAmountDTO.of(netF, netA));
            if (!hasCustomDateRange && !"PREV_YEAR".equals(prevPeriodKey)) {
                netRow.getValues().put("PREV_YEAR", CashflowPeriodAmountDTO.of(netF, netA));
            }
        }

        // 5. CÂN ĐỐI TỒN ĐẦU KỲ NẾU TỒN ĐẦU ĐANG BẰNG 0: TỒN ĐẦU = TỒN CUỐI - DÒNG TIỀN THUẦN
        CashflowPeriodAmountDTO curOpen = getRowValues(matrixRows, "OPENING_BALANCE", prevPeriodKey);
        CashflowPeriodAmountDTO curClose = getRowValues(matrixRows, "CLOSING_BALANCE", prevPeriodKey);
        boolean isOpenZero = (curOpen.getForecastAmount().compareTo(BigDecimal.ZERO) == 0 && curOpen.getActualAmount().compareTo(BigDecimal.ZERO) == 0);
        boolean isCloseNonZero = (curClose.getForecastAmount().compareTo(BigDecimal.ZERO) != 0 || curClose.getActualAmount().compareTo(BigDecimal.ZERO) != 0);

        if (isOpenZero && isCloseNonZero) {
            BigDecimal deducedF = curClose.getForecastAmount().subtract(netF);
            BigDecimal deducedA = curClose.getActualAmount().subtract(netA);
            setBalanceRowValue(matrixRows, "OPENING_BALANCE", prevPeriodKey, hasCustomDateRange, deducedF, deducedA);

            CashflowPeriodAmountDTO curCash = getRowValues(matrixRows, "CLOSING_CASH", prevPeriodKey);
            CashflowPeriodAmountDTO curDeposit = getRowValues(matrixRows, "CLOSING_DEPOSIT", prevPeriodKey);
            setBalanceRowValue(matrixRows, "OPENING_CASH", prevPeriodKey, hasCustomDateRange, curCash.getForecastAmount(), curCash.getActualAmount());
            setBalanceRowValue(matrixRows, "OPENING_DEPOSIT", prevPeriodKey, hasCustomDateRange, curDeposit.getForecastAmount(), curDeposit.getActualAmount());

            BigDecimal bankF = deducedF.subtract(curCash.getForecastAmount()).subtract(curDeposit.getForecastAmount());
            BigDecimal bankA = deducedA.subtract(curCash.getActualAmount()).subtract(curDeposit.getActualAmount());
            setBalanceRowValue(matrixRows, "OPENING_BANK", prevPeriodKey, hasCustomDateRange, bankF, bankA);
        }
    }

    private void setBalanceRowValue(List<CashflowReportMatrixRow> matrixRows, String rowKey, String prevPeriodKey, boolean hasCustomDateRange, BigDecimal f, BigDecimal a) {
        CashflowReportMatrixRow row = findRow(matrixRows, rowKey);
        if (row != null) {
            row.getValues().put(prevPeriodKey, CashflowPeriodAmountDTO.of(f, a));
            if (!hasCustomDateRange && !"PREV_YEAR".equals(prevPeriodKey)) {
                row.getValues().put("PREV_YEAR", CashflowPeriodAmountDTO.of(f, a));
            }
        }
    }

    private void rollForwardMonthlyBalances(List<CashflowReportMatrixRow> matrixRows, String prevMonthKey, String currentMonthKey) {
        CashflowReportMatrixRow openTotalRow = findRow(matrixRows, "OPENING_BALANCE");
        CashflowReportMatrixRow prevCloseTotalRow = findRow(matrixRows, "CLOSING_BALANCE");
        if (openTotalRow == null || prevCloseTotalRow == null) return;

        CashflowPeriodAmountDTO curOpen = openTotalRow.getValues().get(currentMonthKey);
        boolean isZero = curOpen == null ||
                (curOpen.getForecastAmount().compareTo(BigDecimal.ZERO) == 0 && curOpen.getActualAmount().compareTo(BigDecimal.ZERO) == 0);

        if (isZero) {
            CashflowPeriodAmountDTO prevClose = prevCloseTotalRow.getValues().getOrDefault(prevMonthKey, CashflowPeriodAmountDTO.of(BigDecimal.ZERO, BigDecimal.ZERO));
            openTotalRow.getValues().put(currentMonthKey, prevClose);

            for (String k : Arrays.asList("CASH", "BANK", "DEPOSIT")) {
                CashflowReportMatrixRow closeSub = findRow(matrixRows, "CLOSING_" + k);
                CashflowReportMatrixRow openSub = findRow(matrixRows, "OPENING_" + k);
                if (closeSub != null && openSub != null) {
                    CashflowPeriodAmountDTO subVal = closeSub.getValues().getOrDefault(prevMonthKey, CashflowPeriodAmountDTO.of(BigDecimal.ZERO, BigDecimal.ZERO));
                    openSub.getValues().put(currentMonthKey, subVal);
                }
            }

            CashflowReportMatrixRow closeTotalRow = findRow(matrixRows, "CLOSING_BALANCE");
            CashflowReportMatrixRow netRow = findRow(matrixRows, "NET_CASHFLOW");
            if (closeTotalRow != null) {
                CashflowPeriodAmountDTO curClose = closeTotalRow.getValues().get(currentMonthKey);
                boolean isCloseZero = curClose == null ||
                        (curClose.getForecastAmount().compareTo(BigDecimal.ZERO) == 0 && curClose.getActualAmount().compareTo(BigDecimal.ZERO) == 0);
                if (isCloseZero) {
                    BigDecimal netF = netRow != null && netRow.getValues().containsKey(currentMonthKey) ? netRow.getValues().get(currentMonthKey).getForecastAmount() : BigDecimal.ZERO;
                    BigDecimal netA = netRow != null && netRow.getValues().containsKey(currentMonthKey) ? netRow.getValues().get(currentMonthKey).getActualAmount() : BigDecimal.ZERO;
                    closeTotalRow.getValues().put(currentMonthKey, CashflowPeriodAmountDTO.of(prevClose.getForecastAmount().add(netF), prevClose.getActualAmount().add(netA)));

                    for (String k : Arrays.asList("CASH", "DEPOSIT")) {
                        CashflowReportMatrixRow openSub = findRow(matrixRows, "OPENING_" + k);
                        CashflowReportMatrixRow closeSub = findRow(matrixRows, "CLOSING_" + k);
                        if (openSub != null && closeSub != null) {
                            closeSub.getValues().put(currentMonthKey, openSub.getValues().get(currentMonthKey));
                        }
                    }
                    CashflowReportMatrixRow openBank = findRow(matrixRows, "OPENING_BANK");
                    CashflowReportMatrixRow closeBank = findRow(matrixRows, "CLOSING_BANK");
                    if (openBank != null && closeBank != null) {
                        CashflowPeriodAmountDTO ob = openBank.getValues().getOrDefault(currentMonthKey, CashflowPeriodAmountDTO.of(BigDecimal.ZERO, BigDecimal.ZERO));
                        closeBank.getValues().put(currentMonthKey, CashflowPeriodAmountDTO.of(ob.getForecastAmount().add(netF), ob.getActualAmount().add(netA)));
                    }
                }
            }
        }
    }

    /**
     * PUT DATA VÀO CỘT TỔNG CỘNG (TOTAL / FULL_YEAR):
     * Tổng hợp cộng dồn phát sinh tất cả các tháng trong dải lọc.
     * Số dư đầu kỳ TOTAL = đầu kỳ của tháng đầu tiên trong dải lọc.
     * Số dư cuối kỳ TOTAL = cuối kỳ của tháng cuối cùng trong dải lọc.
     */
    public void fillTotalSnapshotData(List<CashflowReportMatrixRow> matrixRows,
                                       List<CashflowReportPeriodDTO> monthPeriods) {
        List<String> monthKeys = monthPeriods.stream().map(CashflowReportPeriodDTO::getPeriodKey).collect(Collectors.toList());

        // 1. Tổng hợp cột TOTAL & FULL_YEAR cho các hàng không phải số dư (leaf & group rows)
        computeCumulativeColumn(matrixRows, monthKeys, "TOTAL", "FULL_YEAR");

        // 2 & 3. Điền số dư đầu kỳ và cuối kỳ của TOTAL / FULL_YEAR từ tháng đầu và cuối
        if (!monthPeriods.isEmpty()) {
            String firstMonthKey = monthPeriods.get(0).getPeriodKey();
            String lastMonthKey = monthPeriods.get(monthPeriods.size() - 1).getPeriodKey();

            for (String suffix : Arrays.asList("BALANCE", "CASH", "BANK", "DEPOSIT")) {
                CashflowReportMatrixRow bRow = findRow(matrixRows, "OPENING_" + suffix);
                if (bRow != null) {
                    CashflowPeriodAmountDTO firstVal = bRow.getValues().getOrDefault(firstMonthKey, CashflowPeriodAmountDTO.of(BigDecimal.ZERO, BigDecimal.ZERO));
                    bRow.getValues().put("TOTAL", firstVal);
                    bRow.getValues().put("FULL_YEAR", firstVal);
                }
                CashflowReportMatrixRow cRow = findRow(matrixRows, "CLOSING_" + suffix);
                if (cRow != null) {
                    CashflowPeriodAmountDTO lastVal = cRow.getValues().getOrDefault(lastMonthKey, CashflowPeriodAmountDTO.of(BigDecimal.ZERO, BigDecimal.ZERO));
                    cRow.getValues().put("TOTAL", lastVal);
                    cRow.getValues().put("FULL_YEAR", lastVal);
                }
            }

            // 4. NET_CASHFLOW của TOTAL / FULL_YEAR
            CashflowPeriodAmountDTO totalInflow = getRowValues(matrixRows, "INFLOW_TOTAL", "TOTAL");
            CashflowPeriodAmountDTO totalOutflow = getRowValues(matrixRows, "OUTFLOW_TOTAL", "TOTAL");
            BigDecimal totalNetF = totalInflow.getForecastAmount().subtract(totalOutflow.getForecastAmount());
            BigDecimal totalNetA = totalInflow.getActualAmount().subtract(totalOutflow.getActualAmount());

            CashflowReportMatrixRow netRow = findRow(matrixRows, "NET_CASHFLOW");
            if (netRow != null) {
                CashflowPeriodAmountDTO netVal = CashflowPeriodAmountDTO.of(totalNetF, totalNetA);
                netRow.getValues().put("TOTAL", netVal);
                netRow.getValues().put("FULL_YEAR", netVal);
            }
        }
    }

    private void fillBalanceRowValues(List<CashflowReportMatrixRow> matrixRows,
                                      String rowKey,
                                      String prevPeriodKey,
                                      boolean hasCustomDateRange,
                                      Map<String, CashflowForecastHistory> snapshotMap,
                                      String sourceRowKey) {
        CashflowForecastHistory h = snapshotMap != null ? snapshotMap.get(sourceRowKey) : null;
        BigDecimal f = h != null ? CashflowCommonUtils.firstNonZero(h.getForecastAmount(), h.getOpenForecastBalance(), h.getCloseForecastBalance()) : BigDecimal.ZERO;
        BigDecimal a = h != null ? CashflowCommonUtils.firstNonZero(h.getActualAmount(), h.getOpenActualBalance(), h.getCloseActualBalance()) : BigDecimal.ZERO;
        setBalanceRowValue(matrixRows, rowKey, prevPeriodKey, hasCustomDateRange, f.signum() == 0 ? a : f, a);
    }

    private void applyInheritedOpeningBalancesIfMissing(List<CashflowReportMatrixRow> matrixRows,
                                                       String firstMonthKey,
                                                       Map<String, CashflowForecastHistory> prevMonth) {
        CashflowReportMatrixRow openTotalRow = findRow(matrixRows, "OPENING_BALANCE");
        if (openTotalRow == null || !prevMonth.containsKey("CLOSING_BALANCE")) {
            return;
        }

        CashflowPeriodAmountDTO currentOpen = openTotalRow.getValues().get(firstMonthKey);
        boolean isZero = currentOpen == null ||
                (currentOpen.getForecastAmount().compareTo(BigDecimal.ZERO) == 0 && currentOpen.getActualAmount().compareTo(BigDecimal.ZERO) == 0);
        if (!isZero) {
            return;
        }

        CashflowForecastHistory prevCloseTotal = prevMonth.get("CLOSING_BALANCE");
        BigDecimal f = prevCloseTotal.getForecastAmount() != null ? prevCloseTotal.getForecastAmount() : BigDecimal.ZERO;
        BigDecimal a = prevCloseTotal.getActualAmount() != null ? prevCloseTotal.getActualAmount() : BigDecimal.ZERO;
        openTotalRow.getValues().put(firstMonthKey, CashflowPeriodAmountDTO.of(f, a));

        // Phân rã 3 loại tiền
        applyInheritedBalanceRow(matrixRows, firstMonthKey, "OPENING_CASH", prevMonth, "CLOSING_CASH");
        applyInheritedBalanceRow(matrixRows, firstMonthKey, "OPENING_BANK", prevMonth, "CLOSING_BANK");
        applyInheritedBalanceRow(matrixRows, firstMonthKey, "OPENING_DEPOSIT", prevMonth, "CLOSING_DEPOSIT");

        // Cập nhật lại Closing nếu closing đang là 0
        CashflowReportMatrixRow closeTotalRow = findRow(matrixRows, "CLOSING_BALANCE");
        CashflowReportMatrixRow netRow = findRow(matrixRows, "NET_CASHFLOW");
        if (closeTotalRow != null) {
            CashflowPeriodAmountDTO currentClose = closeTotalRow.getValues().get(firstMonthKey);
            boolean isCloseZero = currentClose == null ||
                    (currentClose.getForecastAmount().compareTo(BigDecimal.ZERO) == 0 && currentClose.getActualAmount().compareTo(BigDecimal.ZERO) == 0);
            if (isCloseZero) {
                BigDecimal netF = netRow != null && netRow.getValues().containsKey(firstMonthKey) ? netRow.getValues().get(firstMonthKey).getForecastAmount() : BigDecimal.ZERO;
                BigDecimal netA = netRow != null && netRow.getValues().containsKey(firstMonthKey) ? netRow.getValues().get(firstMonthKey).getActualAmount() : BigDecimal.ZERO;
                closeTotalRow.getValues().put(firstMonthKey, CashflowPeriodAmountDTO.of(f.add(netF), a.add(netA)));

                applyInheritedBalanceRow(matrixRows, firstMonthKey, "CLOSING_CASH", prevMonth, "CLOSING_CASH");
                applyInheritedBalanceRow(matrixRows, firstMonthKey, "CLOSING_DEPOSIT", prevMonth, "CLOSING_DEPOSIT");
                CashflowReportMatrixRow closeBankRow = findRow(matrixRows, "CLOSING_BANK");
                if (closeBankRow != null) {
                    CashflowForecastHistory prevCloseBank = prevMonth.get("CLOSING_BANK");
                    BigDecimal bf = prevCloseBank != null && prevCloseBank.getForecastAmount() != null ? prevCloseBank.getForecastAmount() : BigDecimal.ZERO;
                    BigDecimal ba = prevCloseBank != null && prevCloseBank.getActualAmount() != null ? prevCloseBank.getActualAmount() : BigDecimal.ZERO;
                    closeBankRow.getValues().put(firstMonthKey, CashflowPeriodAmountDTO.of(bf.add(netF), ba.add(netA)));
                }
            }
        }
    }

    private void applyInheritedBalanceRow(List<CashflowReportMatrixRow> matrixRows,
                                         String monthKey,
                                         String targetRowKey,
                                         Map<String, CashflowForecastHistory> sourceMap,
                                         String sourceRowKey) {
        CashflowReportMatrixRow row = findRow(matrixRows, targetRowKey);
        if (row != null && sourceMap.containsKey(sourceRowKey)) {
            CashflowForecastHistory src = sourceMap.get(sourceRowKey);
            BigDecimal f = src.getForecastAmount() != null ? src.getForecastAmount() : BigDecimal.ZERO;
            BigDecimal a = src.getActualAmount() != null ? src.getActualAmount() : BigDecimal.ZERO;
            row.getValues().put(monthKey, CashflowPeriodAmountDTO.of(f, a));
        }
    }

}
