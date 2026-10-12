//package com.xdp.erp.accounting.new_feature.service;
//
//import com.xdp.erp.accounting.new_feature.dto.request.CashflowReportFilterReq;
//import com.xdp.erp.accounting.new_feature.dto.response.CashflowPeriodAmountDTO;
//import com.xdp.erp.accounting.new_feature.dto.response.CashflowReportMatrixResponse;
//import com.xdp.erp.accounting.new_feature.dto.response.CashflowReportMatrixRow;
//import com.xdp.erp.accounting.new_feature.dto.response.CashflowReportPeriodDTO;
//import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
//import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
//import com.xdp.erp.accounting.new_feature.repo.CashflowForecastDetailRepo;
//import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHeaderRepo;
//import com.xdp.erp.accounting.new_feature.utils.CashflowCommonUtils;
//import com.xdp.erp.accounting.service.ErpMdModuleService;
//import com.xdp.erp.accounting.utils.DateTimeUtils;
//import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
//import lombok.RequiredArgsConstructor;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.stereotype.Service;
//import org.springframework.util.CollectionUtils;
//import org.springframework.util.StringUtils;
//
//import java.math.BigDecimal;
//import java.time.Instant;
//import java.time.LocalDate;
//import java.time.YearMonth;
//import java.time.ZoneId;
//import java.util.*;
//import java.util.regex.Matcher;
//import java.util.regex.Pattern;
//import java.util.stream.Collectors;
//
///**
// * Báo cáo KẾ HOẠCH dòng tiền (chỉ số dự báo, không có thực tế) theo cây Loại dòng tiền (parentId).
// *
// * <p>Kiểu hàng suy ra từ cây danh mục:
// * <ul>
// *   <li>BALANCE      : số dư đầu tháng — tháng đầu = tổng các BALANCE_ITEM nhập tay (fallback
// *                      header.openingBalance), các tháng sau = số dư cuối tháng trước.</li>
// *   <li>BALANCE_ITEM : con của BALANCE (Tiền mặt, TGNH, Kỳ phiếu...) — chỉ hiển thị ở tháng đầu.</li>
// *   <li>FORMULA      : có operation (vd "[A] + [B] - [C]"), tính qua OperationExpressionEvaluator.</li>
// *   <li>GROUP        : có con — tổng các con.</li>
// *   <li>ITEM         : lá — forecastAmount của CashflowForecastDetail trong tháng.</li>
// * </ul>
// * Số dư cuối tháng = dòng có nature = closing_balance; nếu không có thì = đầu kỳ + thu - chi (theo nature).
// * Cột Quý / Năm: dòng dòng tiền cộng các tháng, dòng số dư lấy tháng đầu kỳ, dòng công thức tính lại trên
// * số đã gộp (nên Thặng dư cuối quý = số dư cuối tháng cuối quý).
// */
//@Service
//@RequiredArgsConstructor
//@Slf4j
//public class CashflowPlanReportService {
//
//    private static final ZoneId VN_ZONE = CashflowCommonUtils.VN_ZONE;
//    private static final Pattern CODE_PATTERN = Pattern.compile("\\[([a-zA-Z0-9_]+)\\]");
//
//    private static final String KIND_BALANCE = "BALANCE";
//    private static final String KIND_BALANCE_ITEM = "BALANCE_ITEM";
//    private static final String KIND_FORMULA = "FORMULA";
//    private static final String KIND_GROUP = "GROUP";
//    private static final String KIND_ITEM = "ITEM";
//
//    private static final String NATURE_OPENING = "opening_balance";
//    private static final String NATURE_CLOSING = "closing_balance";
//    private static final String NATURE_INFLOW = "inflow";
//    private static final String NATURE_OUTFLOW = "outflow";
//
//    private final CashflowForecastHeaderRepo headerRepo;
//    private final CashflowForecastDetailRepo detailRepo;
//    private final ErpMdModuleService erpMdModuleService;
//    private final OperationExpressionEvaluator operationEvaluator;
//
//    public CashflowReportMatrixResponse generatePlanReport(Long cid, String uid, CashflowReportFilterReq req) {
//        // 1. Dải tháng báo cáo (mặc định cả năm)
//        int reportYear = (req != null && req.getYear() != null) ? req.getYear() : LocalDate.now(VN_ZONE).getYear();
//        YearMonth parsedFrom = req != null ? DateTimeUtils.parseYearMonth(req.getFromDate()) : null;
//        YearMonth parsedTo = req != null ? DateTimeUtils.parseYearMonth(req.getToDate()) : null;
//        boolean hasCustomDateRange = parsedFrom != null || parsedTo != null;
//
//        YearMonth startYm = YearMonth.of(reportYear, 1);
//        YearMonth endYm = YearMonth.of(reportYear, 12);
//        if (hasCustomDateRange) {
//            startYm = parsedFrom != null ? parsedFrom : YearMonth.of(reportYear, 1);
//            endYm = parsedTo != null ? parsedTo : YearMonth.of(startYm.getYear(), 12);
//            if (startYm.isAfter(endYm)) {
//                YearMonth temp = startYm;
//                startYm = endYm;
//                endYm = temp;
//            }
//            reportYear = startYm.getYear();
//        }
//
//        List<YearMonth> months = new ArrayList<>();
//        for (YearMonth ym = startYm; !ym.isAfter(endYm); ym = ym.plusMonths(1)) {
//            months.add(ym);
//        }
//
//        // 2. Cây Loại dòng tiền
//        List<Node> roots = buildTree(fetchCashflowTypes(cid, uid));
//        List<Node> allNodes = new ArrayList<>();
//        flatten(roots, allNodes);
//        Map<String, Node> nodeByCode = new HashMap<>();
//        for (Node n : allNodes) {
//            if (StringUtils.hasText(n.type.getCashflowTypeCode())) {
//                nodeByCode.putIfAbsent(n.type.getCashflowTypeCode().toUpperCase(), n);
//            }
//        }
//        Node closingNode = allNodes.stream()
//                .filter(n -> NATURE_CLOSING.equalsIgnoreCase(n.type.getNature()))
//                .findFirst()
//                .orElse(null);
//
//        // 3. Số kế hoạch theo tháng (forecastAmount của detail, gom theo cashflowTypeId / code)
//        Map<YearMonth, Map<Long, BigDecimal>> amountByMonthAndTypeId = new HashMap<>();
//        Map<YearMonth, Map<String, BigDecimal>> amountByMonthAndCode = new HashMap<>();
//        Map<YearMonth, BigDecimal> headerOpeningByMonth = new HashMap<>();
//        loadForecastAmounts(cid, startYm, endYm, amountByMonthAndTypeId, amountByMonthAndCode, headerOpeningByMonth);
//
//        // 4. Tính từng tháng — số dư cuối tháng trước làm đầu kỳ tháng sau
//        List<Map<Long, BigDecimal>> monthValues = new ArrayList<>();
//        BigDecimal previousClosing = null;
//        for (int i = 0; i < months.size(); i++) {
//            YearMonth ym = months.get(i);
//            boolean firstMonth = i == 0;
//            Map<Long, BigDecimal> typeIdAmounts = amountByMonthAndTypeId.getOrDefault(ym, Collections.emptyMap());
//            Map<String, BigDecimal> codeAmounts = amountByMonthAndCode.getOrDefault(ym, Collections.emptyMap());
//
//            BigDecimal openingFromPrevious = previousClosing;
//            BigDecimal headerOpening = headerOpeningByMonth.get(ym);
//            Calculator calc = new Calculator(nodeByCode, new ValueSource() {
//                @Override
//                public BigDecimal leaf(Node n) {
//                    BigDecimal v = typeIdAmounts.get(n.type.getId());
//                    if (v == null && StringUtils.hasText(n.type.getCashflowTypeCode())) {
//                        v = codeAmounts.get(n.type.getCashflowTypeCode().toUpperCase());
//                    }
//                    return v != null ? v : BigDecimal.ZERO;
//                }
//
//                @Override
//                public BigDecimal balanceItem(Node n) {
//                    return firstMonth ? leaf(n) : null;
//                }
//
//                @Override
//                public BigDecimal balance(Node n, Calculator c) {
//                    if (!firstMonth) {
//                        return nz(openingFromPrevious);
//                    }
//                    BigDecimal sum = null;
//                    for (Node child : n.children) {
//                        BigDecimal v = c.value(child);
//                        if (v != null) {
//                            sum = nz(sum).add(v);
//                        }
//                    }
//                    if ((sum == null || sum.signum() == 0) && headerOpening != null) {
//                        return headerOpening;
//                    }
//                    return nz(sum);
//                }
//            });
//
//            Map<Long, BigDecimal> values = calc.computeAll(allNodes);
//            monthValues.add(values);
//            previousClosing = resolveClosing(calc, closingNode, roots);
//        }
//
//        // 5. Cột kỳ: các tháng + Quý + Năm (theo từng năm trong dải)
//        List<CashflowReportPeriodDTO> periods = new ArrayList<>();
//        Map<String, Map<Long, BigDecimal>> valuesByPeriodKey = new LinkedHashMap<>();
//        for (int i = 0; i < months.size(); i++) {
//            YearMonth ym = months.get(i);
//            String key = hasCustomDateRange
//                    ? String.format("M_%02d_%d", ym.getMonthValue(), ym.getYear())
//                    : String.format("M%02d", ym.getMonthValue());
//            String name = hasCustomDateRange
//                    ? String.format("Tháng %02d/%d", ym.getMonthValue(), ym.getYear())
//                    : "Tháng " + ym.getMonthValue();
//            periods.add(CashflowReportPeriodDTO.builder()
//                    .periodKey(key).periodName(name)
//                    .month(ym.getMonthValue()).year(ym.getYear())
//                    .isCumulative(false)
//                    .build());
//            valuesByPeriodKey.put(key, monthValues.get(i));
//        }
//
//        Map<Integer, List<Integer>> monthIndexesByYear = new LinkedHashMap<>();
//        for (int i = 0; i < months.size(); i++) {
//            monthIndexesByYear.computeIfAbsent(months.get(i).getYear(), k -> new ArrayList<>()).add(i);
//        }
//        boolean multiYear = monthIndexesByYear.size() > 1;
//        for (Map.Entry<Integer, List<Integer>> yearEntry : monthIndexesByYear.entrySet()) {
//            int year = yearEntry.getKey();
//            String suffix = multiYear || hasCustomDateRange ? "_" + year : "";
//
//            Map<Integer, List<Integer>> indexesByQuarter = new TreeMap<>();
//            for (Integer idx : yearEntry.getValue()) {
//                int quarter = (months.get(idx).getMonthValue() - 1) / 3 + 1;
//                indexesByQuarter.computeIfAbsent(quarter, k -> new ArrayList<>()).add(idx);
//            }
//            for (Map.Entry<Integer, List<Integer>> q : indexesByQuarter.entrySet()) {
//                String key = "Q" + q.getKey() + suffix;
//                periods.add(CashflowReportPeriodDTO.builder()
//                        .periodKey(key).periodName("Q" + q.getKey() + "." + year)
//                        .year(year)
//                        .isCumulative(true)
//                        .build());
//                valuesByPeriodKey.put(key, aggregate(q.getValue(), monthValues, months, amountByMonthAndTypeId,
//                        amountByMonthAndCode, nodeByCode, allNodes));
//            }
//
//            String yearKey = "YEAR" + suffix;
//            periods.add(CashflowReportPeriodDTO.builder()
//                    .periodKey(yearKey).periodName("Năm " + year)
//                    .year(year)
//                    .isCumulative(true)
//                    .build());
//            valuesByPeriodKey.put(yearKey, aggregate(yearEntry.getValue(), monthValues, months, amountByMonthAndTypeId,
//                    amountByMonthAndCode, nodeByCode, allNodes));
//        }
//
//        // 6. Hàng báo cáo (danh sách phẳng theo thứ tự cây, có level)
//        List<CashflowReportMatrixRow> rows = new ArrayList<>();
//        for (Node n : allNodes) {
//            CashflowReportMatrixRow row = buildRow(n);
//            for (Map.Entry<String, Map<Long, BigDecimal>> e : valuesByPeriodKey.entrySet()) {
//                BigDecimal v = e.getValue().get(n.type.getId());
//                if (v != null) {
//                    row.getValues().put(e.getKey(), forecastOnly(v));
//                }
//            }
//            rows.add(row);
//        }
//
//        return CashflowReportMatrixResponse.builder()
//                .year(reportYear)
//                .displayType("FORECAST")
//                .periods(periods)
//                .rows(rows)
//                .build();
//    }
//
//    /**
//     * Gộp nhiều tháng (Quý / Năm): lá = tổng các tháng, số dư = tháng đầu kỳ, công thức tính lại trên số đã gộp.
//     */
//    private Map<Long, BigDecimal> aggregate(List<Integer> monthIndexes,
//                                            List<Map<Long, BigDecimal>> monthValues,
//                                            List<YearMonth> months,
//                                            Map<YearMonth, Map<Long, BigDecimal>> amountByMonthAndTypeId,
//                                            Map<YearMonth, Map<String, BigDecimal>> amountByMonthAndCode,
//                                            Map<String, Node> nodeByCode,
//                                            List<Node> allNodes) {
//        Map<Long, BigDecimal> firstMonthValues = monthValues.get(monthIndexes.get(0));
//        Calculator calc = new Calculator(nodeByCode, new ValueSource() {
//            @Override
//            public BigDecimal leaf(Node n) {
//                BigDecimal sum = BigDecimal.ZERO;
//                for (Integer idx : monthIndexes) {
//                    YearMonth ym = months.get(idx);
//                    BigDecimal v = amountByMonthAndTypeId.getOrDefault(ym, Collections.emptyMap()).get(n.type.getId());
//                    if (v == null && StringUtils.hasText(n.type.getCashflowTypeCode())) {
//                        v = amountByMonthAndCode.getOrDefault(ym, Collections.emptyMap())
//                                .get(n.type.getCashflowTypeCode().toUpperCase());
//                    }
//                    sum = sum.add(nz(v));
//                }
//                return sum;
//            }
//
//            @Override
//            public BigDecimal balanceItem(Node n) {
//                return firstMonthValues.get(n.type.getId());
//            }
//
//            @Override
//            public BigDecimal balance(Node n, Calculator c) {
//                return nz(firstMonthValues.get(n.type.getId()));
//            }
//        });
//        return calc.computeAll(allNodes);
//    }
//
//    private BigDecimal resolveClosing(Calculator calc, Node closingNode, List<Node> roots) {
//        if (closingNode != null) {
//            return nz(calc.value(closingNode));
//        }
//        // Không cấu hình dòng closing_balance: đầu kỳ + thu - chi (các nút gốc theo nature)
//        BigDecimal closing = BigDecimal.ZERO;
//        for (Node root : roots) {
//            String nature = root.type.getNature();
//            if (KIND_BALANCE.equals(root.kind)) {
//                closing = closing.add(nz(calc.value(root)));
//            } else if (KIND_FORMULA.equals(root.kind)) {
//                continue;
//            } else if (NATURE_INFLOW.equalsIgnoreCase(nature)) {
//                closing = closing.add(nz(calc.value(root)));
//            } else if (NATURE_OUTFLOW.equalsIgnoreCase(nature)) {
//                closing = closing.subtract(nz(calc.value(root)));
//            }
//        }
//        return closing;
//    }
//
//    private void loadForecastAmounts(Long cid, YearMonth startYm, YearMonth endYm,
//                                     Map<YearMonth, Map<Long, BigDecimal>> amountByMonthAndTypeId,
//                                     Map<YearMonth, Map<String, BigDecimal>> amountByMonthAndCode,
//                                     Map<YearMonth, BigDecimal> headerOpeningByMonth) {
//        Instant rangeStart = startYm.atDay(1).atStartOfDay(VN_ZONE).toInstant();
//        Instant rangeEnd = endYm.atEndOfMonth().atTime(23, 59, 59, 999999999).atZone(VN_ZONE).toInstant();
//        List<CashflowForecastHeader> headers = headerRepo.findHeadersInDateRange(cid, rangeStart, rangeEnd);
//        if (CollectionUtils.isEmpty(headers)) {
//            return;
//        }
//
//        Map<Long, YearMonth> monthByHeaderId = new HashMap<>();
//        for (CashflowForecastHeader h : headers) {
//            YearMonth ym = CashflowCommonUtils.resolveYearMonthFromHeader(h);
//            if (h.getId() == null || ym == null || ym.isBefore(startYm) || ym.isAfter(endYm)) {
//                continue;
//            }
//            monthByHeaderId.put(h.getId(), ym);
//            if (h.getOpeningBalance() != null) {
//                headerOpeningByMonth.merge(ym, h.getOpeningBalance(), BigDecimal::add);
//            }
//        }
//        if (monthByHeaderId.isEmpty()) {
//            return;
//        }
//
//        List<CashflowForecastDetail> details = detailRepo.findByForecastHeaderIdInAndStatusOrderBySortAsc(
//                new ArrayList<>(monthByHeaderId.keySet()), 1);
//        for (CashflowForecastDetail d : details) {
//            YearMonth ym = monthByHeaderId.get(d.getForecastHeaderId());
//            if (ym == null) {
//                continue;
//            }
//            BigDecimal amount = nz(d.getForecastAmount());
//            if (d.getCashflowTypeId() != null) {
//                amountByMonthAndTypeId.computeIfAbsent(ym, k -> new HashMap<>())
//                        .merge(d.getCashflowTypeId(), amount, BigDecimal::add);
//            } else if (StringUtils.hasText(d.getCashflowTypeCode())) {
//                amountByMonthAndCode.computeIfAbsent(ym, k -> new HashMap<>())
//                        .merge(d.getCashflowTypeCode().toUpperCase(), amount, BigDecimal::add);
//            }
//        }
//    }
//
//    private List<CashflowTypeDTO> fetchCashflowTypes(Long cid, String uid) {
//        try {
//            List<CashflowTypeDTO> list = erpMdModuleService.getAllCashflowTypes(cid, uid);
//            return list != null ? list : Collections.emptyList();
//        } catch (Exception ex) {
//            log.warn("Fetch cashflow types from md error: {}", ex.getMessage());
//            return Collections.emptyList();
//        }
//    }
//
//    // =========================================================================
//    // Cây Loại dòng tiền
//    // =========================================================================
//
//    private List<Node> buildTree(List<CashflowTypeDTO> types) {
//        Map<Long, Node> byId = new LinkedHashMap<>();
//        for (CashflowTypeDTO t : types) {
//            if (t.getId() != null) {
//                byId.putIfAbsent(t.getId(), new Node(t));
//            }
//        }
//        List<Node> roots = new ArrayList<>();
//        for (Node n : byId.values()) {
//            Node parent = n.type.getParentId() != null ? byId.get(n.type.getParentId()) : null;
//            if (parent != null && parent != n) {
//                parent.children.add(n);
//                n.parent = parent;
//            } else {
//                roots.add(n);
//            }
//        }
//        Comparator<Node> bySort = Comparator.comparing(n -> n.type.getSort() != null ? n.type.getSort() : 999);
//        sortRecursive(roots, bySort);
//        assignKindAndLevel(roots, 1);
//        return roots;
//    }
//
//    private void sortRecursive(List<Node> nodes, Comparator<Node> comparator) {
//        nodes.sort(comparator);
//        for (Node n : nodes) {
//            sortRecursive(n.children, comparator);
//        }
//    }
//
//    private void assignKindAndLevel(List<Node> nodes, int level) {
//        for (Node n : nodes) {
//            n.level = level;
//            n.kind = resolveKind(n);
//            assignKindAndLevel(n.children, level + 1);
//        }
//    }
//
//    private String resolveKind(Node n) {
//        String type = n.type.getType() != null ? n.type.getType().trim().toUpperCase() : "";
//        if (List.of(KIND_BALANCE, KIND_BALANCE_ITEM, KIND_FORMULA, KIND_GROUP, KIND_ITEM).contains(type)) {
//            return type;
//        }
//        if (n.parent != null && KIND_BALANCE.equals(n.parent.kind)) {
//            return KIND_BALANCE_ITEM;
//        }
//        if (NATURE_OPENING.equalsIgnoreCase(n.type.getNature())) {
//            return KIND_BALANCE;
//        }
//        if (StringUtils.hasText(n.type.getOperation())) {
//            return KIND_FORMULA;
//        }
//        return n.children.isEmpty() ? KIND_ITEM : KIND_GROUP;
//    }
//
//    private void flatten(List<Node> nodes, List<Node> out) {
//        for (Node n : nodes) {
//            out.add(n);
//            flatten(n.children, out);
//        }
//    }
//
//    private CashflowReportMatrixRow buildRow(Node n) {
//        CashflowTypeDTO t = n.type;
//        boolean isGroup = KIND_GROUP.equals(n.kind) || KIND_BALANCE.equals(n.kind);
//        return CashflowReportMatrixRow.builder()
//                .rowKey(StringUtils.hasText(t.getCashflowTypeCode()) ? t.getCashflowTypeCode() : String.valueOf(t.getId()))
//                .displayName(t.getCashflowTypeName())
//                .cashflowTypeId(t.getId())
//                .cashflowTypeCode(t.getCashflowTypeCode())
//                .nature(t.getNature() != null ? t.getNature().toLowerCase() : null)
//                .cashflowTypeGroup(t.getCashflowTypeGroup())
//                .cashflowTypeGroupName(t.getCashflowTypeGroupName())
//                .level(n.level)
//                .isBold(Integer.valueOf(1).equals(t.getIsBold()) || n.level == 1)
//                .isGroup(isGroup)
//                .operation(t.getOperation())
//                .type(n.kind)
//                .build();
//    }
//
//    private static CashflowPeriodAmountDTO forecastOnly(BigDecimal value) {
//        return CashflowPeriodAmountDTO.builder()
//                .forecastAmount(value)
//                .actualAmount(BigDecimal.ZERO)
//                .variance(BigDecimal.ZERO)
//                .build();
//    }
//
//    private static BigDecimal nz(BigDecimal v) {
//        return v != null ? v : BigDecimal.ZERO;
//    }
//
//    private static final class Node {
//        final CashflowTypeDTO type;
//        final List<Node> children = new ArrayList<>();
//        Node parent;
//        int level;
//        String kind;
//
//        Node(CashflowTypeDTO type) {
//            this.type = type;
//        }
//    }
//
//    /** Nguồn số liệu cho một cột (1 tháng hoặc gộp Quý/Năm). */
//    private interface ValueSource {
//        BigDecimal leaf(Node n);
//
//        /** null = không hiển thị (vd dòng con số dư ở các tháng sau tháng đầu). */
//        BigDecimal balanceItem(Node n);
//
//        BigDecimal balance(Node n, Calculator calc);
//    }
//
//    /** Tính giá trị từng nút của một cột, có memo và chống vòng lặp công thức. */
//    private final class Calculator {
//        private final Map<String, Node> nodeByCode;
//        private final ValueSource source;
//        private final Map<Long, BigDecimal> memo = new HashMap<>();
//        private final Set<Long> computed = new HashSet<>();
//        private final Set<Long> inProgress = new HashSet<>();
//
//        Calculator(Map<String, Node> nodeByCode, ValueSource source) {
//            this.nodeByCode = nodeByCode;
//            this.source = source;
//        }
//
//        Map<Long, BigDecimal> computeAll(List<Node> nodes) {
//            for (Node n : nodes) {
//                value(n);
//            }
//            return memo;
//        }
//
//        BigDecimal value(Node n) {
//            Long id = n.type.getId();
//            if (computed.contains(id)) {
//                return memo.get(id);
//            }
//            if (!inProgress.add(id)) {
//                log.warn("Cashflow plan: vòng lặp công thức tại {}", n.type.getCashflowTypeCode());
//                return BigDecimal.ZERO;
//            }
//            BigDecimal v = switch (n.kind) {
//                case KIND_BALANCE -> source.balance(n, this);
//                case KIND_BALANCE_ITEM -> source.balanceItem(n);
//                case KIND_FORMULA -> evaluateFormula(n);
//                case KIND_GROUP -> sumChildren(n);
//                default -> source.leaf(n);
//            };
//            inProgress.remove(id);
//            computed.add(id);
//            if (v != null) {
//                memo.put(id, v);
//            }
//            return v;
//        }
//
//        private BigDecimal sumChildren(Node n) {
//            BigDecimal sum = BigDecimal.ZERO;
//            for (Node child : n.children) {
//                sum = sum.add(nz(value(child)));
//            }
//            return sum;
//        }
//
//        private BigDecimal evaluateFormula(Node n) {
//            Map<String, BigDecimal> refs = new HashMap<>();
//            Matcher m = CODE_PATTERN.matcher(n.type.getOperation());
//            while (m.find()) {
//                String code = m.group(1);
//                Node ref = nodeByCode.get(code.toUpperCase());
//                refs.put(code, ref != null ? nz(value(ref)) : BigDecimal.ZERO);
//            }
//            return operationEvaluator.evaluate(n.type.getOperation(), refs);
//        }
//    }
//}
