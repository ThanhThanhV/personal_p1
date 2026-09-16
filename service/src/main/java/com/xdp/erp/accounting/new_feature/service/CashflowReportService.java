package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastItemDTO;
import com.xdp.erp.accounting.new_feature.dto.request.CashflowReportFilterReq;
import com.xdp.erp.accounting.new_feature.dto.response.*;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastDetailRepo;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHeaderRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.SetOfBookDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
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
    private final ArTransHeaderRepo arTransHeaderRepo;
    private final ApTransHeaderRepo apTransHeaderRepo;
    private final GlTransHeaderRepo glTransHeaderRepo;
    private final TreasuryPaymentRepo treasuryPaymentRepo;
    private final OperationExpressionEvaluator operationEvaluator;
    private final ObjectMapper objectMapper;

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    public CashflowReportMatrixResponse generateReport(Long cid, String uid, CashflowReportFilterReq req) {
        int reportYear = (req != null && req.getYear() != null) ? req.getYear() : LocalDate.now(VN_ZONE).getYear();
        String displayType = (req != null && StringUtils.hasText(req.getDisplayType())) ? req.getDisplayType().trim().toUpperCase() : "ALL";
        if (!Arrays.asList("ALL", "FORECAST", "ACTUAL").contains(displayType)) {
            displayType = "ALL";
        }

        // 1. Phân giải dải thời gian từ fromDate / toDate hoặc mặc định cả năm tài chính
        YearMonth parsedFrom = req != null ? parseYearMonth(req.getFromDate()) : null;
        YearMonth parsedTo = req != null ? parseYearMonth(req.getToDate()) : null;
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
            YearMonth hYm = resolveYearMonthFromHeader(h);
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

        // 6. Tính toán Số Thực tế từ chứng từ trong trường source của các Detail
        Map<Long, BigDecimal> actualAmountByDetailId = calculateActualAmountsForDetails(cid, allDetails);

        // 7. Tổng hợp số liệu theo từng Tháng cho từng CashflowType
        // Map<periodKey, Map<cashflowTypeCode, CashflowPeriodAmountDTO>>
        Map<String, Map<String, CashflowPeriodAmountDTO>> monthlyDataByTypeCode = new HashMap<>();
        // Map<periodKey, Map<cashflowTypeId, CashflowPeriodAmountDTO>>
        Map<String, Map<Long, CashflowPeriodAmountDTO>> monthlyDataByTypeId = new HashMap<>();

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

        // 2. Cột Lũy kế giữa kỳ CURRENT_YTD (chỉ hiển thị khi chạy mặc định theo năm)
        if (!hasCustomDateRange) {
            YearMonth curYm = YearMonth.of(reportYear, currentMonth);
            int lastDayCur = curYm.lengthOfMonth();
            String currentYtdName = String.format("Lũy kế đến %02d/%02d/%d", lastDayCur, currentMonth, reportYear);
            list.add(CashflowReportPeriodDTO.builder()
                    .periodKey("CURRENT_YTD")
                    .periodName(currentYtdName)
                    .month(currentMonth)
                    .year(reportYear)
                    .isCumulative(true)
                    .build());
        }

        // 3. Danh sách các Tháng từ startYm đến endYm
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

    private YearMonth parseYearMonth(String str) {
        if (!StringUtils.hasText(str)) return null;
        String[] parts = str.trim().split("/");
        if (parts.length == 2) {
            try {
                int m = Integer.parseInt(parts[0].replaceAll("[^0-9]", ""));
                int y = Integer.parseInt(parts[1].replaceAll("[^0-9]", ""));
                if (m >= 1 && m <= 12 && y >= 1900 && y <= 3000) {
                    return YearMonth.of(y, m);
                }
            } catch (Exception ignored) {}
        }
        return null;
    }

    private YearMonth resolveYearMonthFromHeader(CashflowForecastHeader h) {
        if (StringUtils.hasText(h.getForecastPeriod())) {
            String p = h.getForecastPeriod().trim();
            String[] parts = p.split("/");
            if (parts.length == 2) {
                try {
                    int m = Integer.parseInt(parts[0].replaceAll("[^0-9]", ""));
                    int y = Integer.parseInt(parts[1].replaceAll("[^0-9]", ""));
                    if (m >= 1 && m <= 12 && y >= 1900 && y <= 3000) {
                        return YearMonth.of(y, m);
                    }
                } catch (Exception ignored) {}
            }
        }
        if (h.getStartDate() != null) {
            LocalDate d = h.getStartDate().atZone(VN_ZONE).toLocalDate();
            return YearMonth.of(d.getYear(), d.getMonthValue());
        }
        return null;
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

    private boolean isBalanceRow(String rowKey) {
        return "OPENING_BALANCE".equals(rowKey) || "NET_CASHFLOW".equals(rowKey)
                || "CLOSING_BALANCE".equals(rowKey) || "CLOSING_BALANCE_TOP".equals(rowKey);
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

    /**
     * Tính toán Số Thực tế từ chứng từ trong trường source của từng detail:
     * - AR: paymentAmount của ArTransHeader đã phê duyệt (transStage = 3)
     * - AP: paymentAmount của ApTransHeader đã phê duyệt (transStage = 3)
     * - GL: amount của GlTransHeader đã phê duyệt (transactionStage = 3)
     * - LOAN / TREASURY: localAmount/transactionAmount của TreasuryPayment đã phê duyệt (transactionStage = 3)
     */
    private Map<Long, BigDecimal> calculateActualAmountsForDetails(Long cid, List<CashflowForecastDetail> details) {
        Map<Long, BigDecimal> resultMap = new HashMap<>();
        if (CollectionUtils.isEmpty(details)) {
            return resultMap;
        }

        Set<Long> arIds = new HashSet<>();
        Set<String> arDocNos = new HashSet<>();
        Set<Long> apIds = new HashSet<>();
        Set<String> apDocNos = new HashSet<>();
        Set<Long> glIds = new HashSet<>();
        Set<String> glDocNos = new HashSet<>();
        Set<Long> treasuryIds = new HashSet<>();
        Set<String> treasuryDocNos = new HashSet<>();

        Map<Long, List<CashflowForecastItemDTO>> itemsByDetailId = new HashMap<>();

        for (CashflowForecastDetail d : details) {
            List<CashflowForecastItemDTO> items = parseItemsJson(d.getSource());
            itemsByDetailId.put(d.getId(), items);

            for (CashflowForecastItemDTO item : items) {
                String src = item.getSource() != null ? item.getSource().trim().toUpperCase() : "";
                String docNo = item.getDocumentNo();
                String refId = item.getRefDocumentId();
                Long numId = parseNumericId(refId);

                if ("AR".equals(src)) {
                    if (numId != null) arIds.add(numId);
                    if (StringUtils.hasText(docNo)) arDocNos.add(docNo.trim());
                } else if ("AP".equals(src)) {
                    if (numId != null) apIds.add(numId);
                    if (StringUtils.hasText(docNo)) apDocNos.add(docNo.trim());
                } else if ("GL".equals(src)) {
                    if (numId != null) glIds.add(numId);
                    if (StringUtils.hasText(docNo)) glDocNos.add(docNo.trim());
                } else if ("LOAN".equals(src) || "LENDING".equals(src) || "TREASURY".equals(src)
                        || "LOAN_SCHEDULE".equals(src) || "LENDING_SCHEDULE".equals(src)) {
                    if (numId != null) treasuryIds.add(numId);
                    if (StringUtils.hasText(docNo)) treasuryDocNos.add(docNo.trim());
                }
            }
        }

        // Batch Query AR
        Map<Long, ArTransHeader> arById = new HashMap<>();
        Map<String, ArTransHeader> arByDocNo = new HashMap<>();
        if (!arIds.isEmpty()) {
            List<ArTransHeader> list = arTransHeaderRepo.findAllById(arIds);
            for (ArTransHeader a : list) {
                if (isApprovedAr(a)) {
                    arById.put(a.getId(), a);
                    if (StringUtils.hasText(a.getDocumentNumber())) arByDocNo.put(a.getDocumentNumber().trim().toLowerCase(), a);
                }
            }
        }
        if (!arDocNos.isEmpty()) {
            List<ArTransHeader> list = arTransHeaderRepo.findByCompanyIdAndDocumentNumberIn(cid, arDocNos);
            for (ArTransHeader a : list) {
                if (isApprovedAr(a)) {
                    if (a.getId() != null) arById.put(a.getId(), a);
                    if (StringUtils.hasText(a.getDocumentNumber())) arByDocNo.put(a.getDocumentNumber().trim().toLowerCase(), a);
                }
            }
        }

        // Batch Query AP
        Map<Long, ApTransHeader> apById = new HashMap<>();
        Map<String, ApTransHeader> apByDocNo = new HashMap<>();
        if (!apIds.isEmpty()) {
            List<ApTransHeader> list = apTransHeaderRepo.findAllById(apIds);
            for (ApTransHeader a : list) {
                if (isApprovedAp(a)) {
                    apById.put(a.getId(), a);
                    if (StringUtils.hasText(a.getDocumentNumber())) apByDocNo.put(a.getDocumentNumber().trim().toLowerCase(), a);
                }
            }
        }
        if (!apDocNos.isEmpty()) {
            List<ApTransHeader> list = apTransHeaderRepo.findByCompanyIdAndDocumentNumberIn(cid, apDocNos);
            for (ApTransHeader a : list) {
                if (isApprovedAp(a)) {
                    if (a.getId() != null) apById.put(a.getId(), a);
                    if (StringUtils.hasText(a.getDocumentNumber())) apByDocNo.put(a.getDocumentNumber().trim().toLowerCase(), a);
                }
            }
        }

        // Batch Query GL
        Map<Long, GlTransHeader> glById = new HashMap<>();
        Map<String, GlTransHeader> glByDocNo = new HashMap<>();
        if (!glIds.isEmpty()) {
            List<GlTransHeader> list = glTransHeaderRepo.findAllById(glIds);
            for (GlTransHeader g : list) {
                if (isApprovedGl(g)) {
                    glById.put(g.getId(), g);
                    if (StringUtils.hasText(g.getDocumentNumber())) glByDocNo.put(g.getDocumentNumber().trim().toLowerCase(), g);
                }
            }
        }
        if (!glDocNos.isEmpty()) {
            List<GlTransHeader> list = glTransHeaderRepo.findAllByCompanyIdAndDocumentNumberInAndStatus(cid, glDocNos, 1);
            for (GlTransHeader g : list) {
                if (isApprovedGl(g)) {
                    if (g.getId() != null) glById.put(g.getId(), g);
                    if (StringUtils.hasText(g.getDocumentNumber())) glByDocNo.put(g.getDocumentNumber().trim().toLowerCase(), g);
                }
            }
        }

        // Batch Query Treasury
        Map<Long, TreasuryPayment> treasuryById = new HashMap<>();
        Map<String, TreasuryPayment> treasuryByDocNo = new HashMap<>();
        if (!treasuryIds.isEmpty()) {
            List<TreasuryPayment> list = treasuryPaymentRepo.findAllById(treasuryIds);
            for (TreasuryPayment t : list) {
                if (isApprovedTreasury(t)) {
                    treasuryById.put(t.getId(), t);
                    if (StringUtils.hasText(t.getDocumentNumber())) treasuryByDocNo.put(t.getDocumentNumber().trim().toLowerCase(), t);
                }
            }
        }
        if (!treasuryDocNos.isEmpty()) {
            List<TreasuryPayment> list = treasuryPaymentRepo.findByCompanyIdAndDocumentNumberInAndStatus(cid, treasuryDocNos, 1);
            for (TreasuryPayment t : list) {
                if (isApprovedTreasury(t)) {
                    if (t.getId() != null) treasuryById.put(t.getId(), t);
                    if (StringUtils.hasText(t.getDocumentNumber())) treasuryByDocNo.put(t.getDocumentNumber().trim().toLowerCase(), t);
                }
            }
        }

        // Tính tổng số thực tế cho từng CashflowForecastDetail
        for (CashflowForecastDetail d : details) {
            List<CashflowForecastItemDTO> items = itemsByDetailId.getOrDefault(d.getId(), Collections.emptyList());
            BigDecimal totalActual = BigDecimal.ZERO;

            for (CashflowForecastItemDTO item : items) {
                BigDecimal itemActual = resolveItemActualAmount(item, arById, arByDocNo, apById, apByDocNo, glById, glByDocNo, treasuryById, treasuryByDocNo);
                if (itemActual.compareTo(BigDecimal.ZERO) > 0) {
                    totalActual = totalActual.add(itemActual);
                }
            }

            resultMap.put(d.getId(), totalActual);
        }

        return resultMap;
    }

    private BigDecimal resolveItemActualAmount(CashflowForecastItemDTO item,
                                               Map<Long, ArTransHeader> arById, Map<String, ArTransHeader> arByDocNo,
                                               Map<Long, ApTransHeader> apById, Map<String, ApTransHeader> apByDocNo,
                                               Map<Long, GlTransHeader> glById, Map<String, GlTransHeader> glByDocNo,
                                               Map<Long, TreasuryPayment> treasuryById, Map<String, TreasuryPayment> treasuryByDocNo) {
        String src = item.getSource() != null ? item.getSource().trim().toUpperCase() : "";
        String docNo = item.getDocumentNo();
        String docNoNorm = docNo != null ? docNo.trim().toLowerCase() : null;
        Long numId = parseNumericId(item.getRefDocumentId());

        if ("AR".equals(src)) {
            ArTransHeader ar = numId != null ? arById.get(numId) : null;
            if (ar == null && docNoNorm != null) ar = arByDocNo.get(docNoNorm);
            if (ar != null && ar.getPaymentAmount() != null) {
                return ar.getPaymentAmount();
            }
        } else if ("AP".equals(src)) {
            ApTransHeader ap = numId != null ? apById.get(numId) : null;
            if (ap == null && docNoNorm != null) ap = apByDocNo.get(docNoNorm);
            if (ap != null && ap.getPaymentAmount() != null) {
                return ap.getPaymentAmount();
            }
        } else if ("GL".equals(src)) {
            GlTransHeader gl = numId != null ? glById.get(numId) : null;
            if (gl == null && docNoNorm != null) gl = glByDocNo.get(docNoNorm);
            if (gl != null) {
                return item.getAmount() != null ? item.getAmount() : BigDecimal.ZERO;
            }
        } else if ("LOAN".equals(src) || "LENDING".equals(src) || "TREASURY".equals(src)
                || "LOAN_SCHEDULE".equals(src) || "LENDING_SCHEDULE".equals(src)) {
            TreasuryPayment tp = numId != null ? treasuryById.get(numId) : null;
            if (tp == null && docNoNorm != null) tp = treasuryByDocNo.get(docNoNorm);
            if (tp != null) {
                return tp.getLocalAmount() != null ? tp.getLocalAmount()
                        : (tp.getTransactionAmount() != null ? tp.getTransactionAmount() : BigDecimal.ZERO);
            }
        }
        return BigDecimal.ZERO;
    }

    private boolean isApprovedAr(ArTransHeader a) {
        return a != null && Integer.valueOf(3).equals(a.getTransStage())
                && (a.getCancelStatus() == null || Integer.valueOf(0).equals(a.getCancelStatus()));
    }

    private boolean isApprovedAp(ApTransHeader a) {
        return a != null && Integer.valueOf(3).equals(a.getTransStage())
                && (a.getCancelStatus() == null || Integer.valueOf(0).equals(a.getCancelStatus()));
    }

    private boolean isApprovedGl(GlTransHeader g) {
        return g != null && Integer.valueOf(3).equals(g.getTransactionStage())
                && (g.getCancelStatus() == null || Integer.valueOf(0).equals(g.getCancelStatus()));
    }

    private boolean isApprovedTreasury(TreasuryPayment t) {
        return t != null && Integer.valueOf(3).equals(t.getTransactionStage());
    }

    private Long parseNumericId(String refId) {
        if (!StringUtils.hasText(refId)) return null;
        try {
            return Long.parseLong(refId.trim());
        } catch (Exception ignored) {
            return null;
        }
    }

    private List<CashflowForecastItemDTO> parseItemsJson(String json) {
        if (!StringUtils.hasText(json)) return new ArrayList<>();
        try {
            return objectMapper.readValue(json, new TypeReference<List<CashflowForecastItemDTO>>() {});
        } catch (Exception ex) {
            log.debug("Parse items json error: {}", ex.getMessage());
            return new ArrayList<>();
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

        // 1. SỐ DƯ CUỐI KỲ (Hàng tóm tắt ở đầu bảng theo mockup)
        rows.add(CashflowReportMatrixRow.builder()
                .rowKey("CLOSING_BALANCE_TOP")
                .displayName("SỐ DƯ CUỐI KỲ")
                .nature("closing_balance")
                .level(1)
                .isBold(true)
                .isGroup(false)
                .build());

        // 2. SỐ DƯ TIỀN ĐẦU KỲ
        rows.add(CashflowReportMatrixRow.builder()
                .rowKey("OPENING_BALANCE")
                .displayName("SỐ DƯ TIỀN ĐẦU KỲ")
                .nature("opening_balance")
                .level(1)
                .isBold(true)
                .isGroup(false)
                .build());

        // 3. DÒNG TIỀN THU (Parent row)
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

        // 4. DÒNG TIỀN CHI (Parent row)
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

        // 5. DÒNG TIỀN TRONG KỲ (Net Cashflow)
        rows.add(CashflowReportMatrixRow.builder()
                .rowKey("NET_CASHFLOW")
                .displayName("DÒNG TIỀN TRONG KỲ")
                .nature("net_cashflow")
                .level(1)
                .isBold(true)
                .isGroup(false)
                .build());

        // 6. SỐ DƯ CUỐI KỲ (Hàng tổng kết cuối bảng)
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
                        YearMonth hYm = resolveYearMonthFromHeader(h);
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
        try {
            List<SetOfBookDTO> sobs = erpMdModuleService.getSetOfBookDTOs(cid, uid);
            Long sobId = !CollectionUtils.isEmpty(sobs) ? sobs.get(0).getId() : null;
            if (sobId != null) {
                List<ErpAccountDTO> accounts = erpMdModuleService.listAccountBySobId(cid, uid, sobId);
                if (!CollectionUtils.isEmpty(accounts)) {
                    List<Long> cashAccountIds = accounts.stream()
                            .filter(a -> a.getId() != null && (
                                    Integer.valueOf(1).equals(a.getAccountType())
                                    || (a.getAccountCode() != null && (
                                            a.getAccountCode().startsWith("111")
                                            || a.getAccountCode().startsWith("112")
                                            || a.getAccountCode().startsWith("128")
                                    ))
                            ))
                            .map(ErpAccountDTO::getId)
                            .collect(Collectors.toList());

                    if (!CollectionUtils.isEmpty(cashAccountIds)) {
                        BigDecimal actualBalance = glTransDetailsRepo.calculateActualCashBalance(cid, cashAccountIds, asOfDate);
                        if (actualBalance != null && actualBalance.compareTo(BigDecimal.ZERO) != 0) {
                            return actualBalance;
                        }
                    }
                }
            }
        } catch (Exception ex) {
            log.debug("Get actual cash balance error: {}", ex.getMessage());
        }
        return BigDecimal.ZERO;
    }

    private void computeCumulativeColumn(List<CashflowReportMatrixRow> rows, List<String> sourcePeriodKeys, String targetPeriodKey) {
        for (CashflowReportMatrixRow row : rows) {
            if (isBalanceRow(row.getRowKey())) {
                continue;
            }
            BigDecimal totalF = BigDecimal.ZERO;
            BigDecimal totalA = BigDecimal.ZERO;
            for (String pKey : sourcePeriodKeys) {
                CashflowPeriodAmountDTO val = row.getValues().get(pKey);
                if (val != null) {
                    totalF = totalF.add(val.getForecastAmount());
                    totalA = totalA.add(val.getActualAmount());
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
        List<CashflowForecastHeader> pastHeaders = headerRepo.findAllBeforeStartDate(cid, rangeStart);
        if (pastHeaders == null) {
            pastHeaders = Collections.emptyList();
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
            Map<Long, BigDecimal> pastActualAmounts = calculateActualAmountsForDetails(cid, pastDetails);

            for (CashflowForecastDetail d : pastDetails) {
                accumulateDetail(d, pastActualAmounts.getOrDefault(d.getId(), BigDecimal.ZERO), pastDataByTypeCode, pastDataByTypeId);
            }

            evaluateFormulasForMonth(allCashflowTypes, pastDataByTypeCode, pastDataByTypeId);
        } else {
            pastForecastOpening = initialForecastOpening;
            pastActualOpening = initialActualOpening;
        }

        // Điền giá trị cho từng hàng chỉ tiêu lá của cột lũy kế trước
        for (CashflowReportMatrixRow row : matrixRows) {
            if (isBalanceRow(row.getRowKey())) {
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

        // 2. TÍNH CỘT CURRENT_YTD (chỉ khi !hasCustomDateRange)
        if (!hasCustomDateRange) {
            List<String> ytdKeys = new ArrayList<>();
            for (int m = 1; m <= currentMonth; m++) {
                ytdKeys.add(String.format("M%02d", m));
            }
            computeCumulativeColumn(matrixRows, ytdKeys, "CURRENT_YTD");

            CashflowPeriodAmountDTO ytdInflow = getRowValues(matrixRows, "INFLOW_TOTAL", "CURRENT_YTD");
            CashflowPeriodAmountDTO ytdOutflow = getRowValues(matrixRows, "OUTFLOW_TOTAL", "CURRENT_YTD");
            BigDecimal ytdNetF = ytdInflow.getForecastAmount().subtract(ytdOutflow.getForecastAmount());
            BigDecimal ytdNetA = ytdInflow.getActualAmount().subtract(ytdOutflow.getActualAmount());
            netCashflowMap.put("CURRENT_YTD", CashflowPeriodAmountDTO.of(ytdNetF, ytdNetA));
            openingBalanceMap.put("CURRENT_YTD", CashflowPeriodAmountDTO.of(initialForecastOpening, initialActualOpening));

            String curMonthKey = String.format("M%02d", currentMonth);
            CashflowPeriodAmountDTO curMonthClose = closingBalanceMap.getOrDefault(curMonthKey, CashflowPeriodAmountDTO.of(initialForecastOpening, initialActualOpening));
            closingBalanceMap.put("CURRENT_YTD", curMonthClose);
        }

        // 3. TÍNH CỘT TỔNG CỘNG (TOTAL) - Tổng hợp tất cả các tháng từ startYm đến endYm
        List<String> totalKeys = monthPeriods.stream().map(CashflowReportPeriodDTO::getPeriodKey).collect(Collectors.toList());
        computeCumulativeColumn(matrixRows, totalKeys, "TOTAL");
        for (CashflowReportMatrixRow row : matrixRows) {
            if (!isBalanceRow(row.getRowKey())) {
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

        CashflowReportMatrixRow closeTopRow = findRow(rows, "CLOSING_BALANCE_TOP");
        if (closeTopRow != null) {
            closeTopRow.setValues(new LinkedHashMap<>(closingBalanceMap));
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
