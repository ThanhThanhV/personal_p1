package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.Report.FinancialNoteSyntheticLineDTO;
import com.xdp.erp.accounting.dto.Report.FinancialNoteTabResponseDTO;
import com.xdp.erp.accounting.dto.Report.FinancialNoteTabRowDTO;
import com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO;
import com.xdp.erp.accounting.dto.request.SaveFinancialNoteRowRequest;
import com.xdp.erp.accounting.dto.request.SaveFinancialNoteTabRequest;
import com.xdp.erp.accounting.dto.trialBalance.AccountTrialBalanceDTO;
import com.xdp.erp.accounting.model.FinancialNoteValue;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.model.OffsettingAccountHistory;
import com.xdp.erp.accounting.model.TaxReportFormula;
import com.xdp.erp.accounting.model.TaxReportFormulaLine;
import com.xdp.erp.accounting.model.TaxReportItem;
import com.xdp.erp.accounting.repo.FinancialNoteValueRepo;
import com.xdp.erp.accounting.repo.FinancialStatementQueryRepo;
import com.xdp.erp.accounting.repo.OffsettingAccountHistoryRepo;
import com.xdp.erp.accounting.repo.TaxReportFormulaLineRepo;
import com.xdp.erp.accounting.repo.TaxReportFormulaRepo;
import com.xdp.erp.accounting.repo.TaxReportItemRepo;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.ENumberUtils;
import com.xdp.erp.accounting.utils.FormulaSymbol;
import com.xdp.erp.accounting.utils.GlSignedAmountResolver;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.CollectionUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FinancialNoteReportService {

    public static final String REPORT_CODE = "TMBCTC";
    private static final String TONG_HOP = "TONGHOP";
    private static final String CHI_TIET = "CHITIET";
    private static final String COL_CONTENT = "content";

    private record TabSchema(List<String> numericColumns, List<String> textColumns) {}

    private static final Map<String, TabSchema> TAB_SCHEMAS = Map.of(
            "ThongTinChung", new TabSchema(
                    List.of(),
                    List.of(COL_CONTENT)
            ),
            "ThongTinBoSung", new TabSchema(
                    List.of("END_BALANCE", "BEGIN_BALANCE"),
                    List.of(COL_CONTENT)
            ),
            "DauTuTaiChinh", new TabSchema(
                    List.of(
                            "END_ORIGINAL_COST", "END_FAIR_VALUE", "END_PROVISION",
                            "BEGIN_ORIGINAL_COST", "BEGIN_FAIR_VALUE", "BEGIN_PROVISION"
                    ),
                    List.of(COL_CONTENT)
            ),
            "PhaiThuKhac", new TabSchema(
                    List.of(
                            "END_BOOK_VALUE", "END_PROVISION",
                            "BEGIN_BOOK_VALUE", "BEGIN_PROVISION"
                    ),
                    List.of(COL_CONTENT)
            ),
            "NoXau", new TabSchema(
                    List.of(
                            "END_DEBT_ORIGINAL", "END_RECOVERABLE",
                            "BEGIN_DEBT_ORIGINAL", "BEGIN_RECOVERABLE"
                    ),
                    List.of("END_DEBTOR", "BEGIN_DEBTOR", COL_CONTENT)
            )
    );

    private static final TabSchema DEFAULT_TAB_SCHEMA = new TabSchema(
            List.of("COMMON"),
            List.of(COL_CONTENT)
    );

    private final TaxReportItemRepo taxReportItemRepo;
    private final TaxReportFormulaRepo taxReportFormulaRepo;
    private final TaxReportFormulaLineRepo taxReportFormulaLineRepo;
    private final FinancialNoteValueRepo financialNoteValueRepo;
    private final OffsettingAccountHistoryRepo historyRepo;
    private final FinancialStatementQueryRepo financialStatementQueryRepo;
    private final ErpMdModuleService erpMdModuleService;

    public FinancialNoteTabResponseDTO getTabReport(
            Long cid, String uid,
            Long fiscalYearId, Long sobId,
            String tabCode, boolean reloadFromConfig) {

        validateScope(fiscalYearId, sobId, tabCode);
        String trimmedTab = tabCode.trim();
        TabSchema schema = resolveSchema(trimmedTab);

        List<TaxReportItem> items = taxReportItemRepo
                .findByReportCodeAndCompanyIdAndTabCodeOrderBySortOrderAsc(REPORT_CODE, cid, trimmedTab);

        if (CollectionUtils.isEmpty(items)) {
            return FinancialNoteTabResponseDTO.builder()
                    .reportCode(REPORT_CODE)
                    .fiscalYearId(fiscalYearId)
                    .sobId(sobId)
                    .tabCode(trimmedTab)
                    .hasSavedData(false)
                    .rows(Collections.emptyList())
                    .build();
        }

        Set<Long> tabItemIds = items.stream()
                .map(TaxReportItem::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<TaxReportFormula> tabFormulas = taxReportFormulaRepo
                .findByReportCodeAndCompanyId(REPORT_CODE, cid).stream()
                .filter(f -> tabItemIds.contains(f.getItemId()))
                .toList();

        Set<Long> tabFormulaIds = tabFormulas.stream()
                .map(TaxReportFormula::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<TaxReportFormulaLine> tabLines = tabFormulaIds.isEmpty()
                ? Collections.emptyList()
                : taxReportFormulaLineRepo
                        .findByReportCodeAndCompanyIdOrderBySortOrderAsc(REPORT_CODE, cid).stream()
                        .filter(l -> tabFormulaIds.contains(l.getFormulaId()))
                        .toList();

        Map<Long, Map<String, TaxReportFormula>> formulaByItemAndCol = new HashMap<>();
        for (TaxReportFormula f : tabFormulas) {
            if (f.getItemId() == null || f.getColumnType() == null) continue;
            formulaByItemAndCol
                    .computeIfAbsent(f.getItemId(), k -> new HashMap<>())
                    .put(f.getColumnType().trim(), f);
        }

        Map<Long, List<TaxReportFormulaLine>> linesByFormulaId = tabLines.stream()
                .collect(Collectors.groupingBy(TaxReportFormulaLine::getFormulaId));

        // Chỉ truy vấn dữ liệu kế toán khi tab thực sự có dòng công thức chi tiết gắn tài khoản
        boolean hasDetailAccountFormulas = !schema.numericColumns().isEmpty() && tabLines.stream()
                .anyMatch(l -> !CollectionUtils.isEmpty(l.getAccountCodes()));

        YearFormulaContext yearCtx = hasDetailAccountFormulas
                ? loadYearFormulaContext(cid, uid, fiscalYearId, sobId, tabLines)
                : YearFormulaContext.empty();

        List<FinancialNoteValue> savedValues = financialNoteValueRepo
                .findByCompanyIdAndReportCodeAndFiscalYearIdAndSobIdAndTabCode(
                        cid, REPORT_CODE, fiscalYearId, sobId, trimmedTab);

        boolean hasSavedData = !CollectionUtils.isEmpty(savedValues);
        Map<String, Map<String, FinancialNoteValue>> savedByItemAndCol = new HashMap<>();
        if (!reloadFromConfig && hasSavedData) {
            for (FinancialNoteValue v : savedValues) {
                if (v.getItemKey() == null || v.getColumnKey() == null) continue;
                savedByItemAndCol
                        .computeIfAbsent(v.getItemKey(), k -> new HashMap<>())
                        .put(v.getColumnKey(), v);
            }
        }

        List<String> resolvedKeys = resolveItemKeys(items);
        Map<String, FinancialNoteTabRowDTO> rowByItemCode = new LinkedHashMap<>();
        Map<Long, FinancialNoteTabRowDTO> rowByItemId = new HashMap<>();
        List<FinancialNoteTabRowDTO> rows = new ArrayList<>(items.size());

        // Pass 1: Build rows & populate CHITIET values (DB priority unless reloadFromConfig = true)
        for (int i = 0; i < items.size(); i++) {
            TaxReportItem item = items.get(i);
            String itemKey = resolvedKeys.get(i);
            boolean isTongHop = TONG_HOP.equals(item.getItemType());

            Map<String, BigDecimal> values = new LinkedHashMap<>();
            for (String col : schema.numericColumns()) {
                values.put(col, BigDecimal.ZERO);
            }

            Map<String, String> texts = new LinkedHashMap<>();
            for (String col : schema.textColumns()) {
                if (COL_CONTENT.equals(col)) {
                    texts.put(col, item.getContent() != null ? item.getContent() : "");
                } else {
                    texts.put(col, "");
                }
            }

            Map<String, TaxReportFormula> itemFormulas =
                    formulaByItemAndCol.getOrDefault(item.getId(), Collections.emptyMap());
            Map<String, List<FinancialNoteSyntheticLineDTO>> syntheticFormulas = new LinkedHashMap<>();

            if (isTongHop) {
                for (String col : schema.numericColumns()) {
                    TaxReportFormula formula = itemFormulas.get(col);
                    List<FinancialNoteSyntheticLineDTO> synLines = formula == null
                            ? Collections.emptyList()
                            : linesByFormulaId.getOrDefault(formula.getId(), Collections.emptyList()).stream()
                                    .filter(l -> l.getRefItemCode() != null && !l.getRefItemCode().isBlank())
                                    .map(l -> FinancialNoteSyntheticLineDTO.builder()
                                            .operation(isPlusOperation(l.getOperation()) ? "+" : "-")
                                            .refItemCode(l.getRefItemCode().trim())
                                            .build())
                                    .toList();
                    syntheticFormulas.put(col, synLines);
                }
            } else {
                Map<String, FinancialNoteValue> savedCols =
                        savedByItemAndCol.getOrDefault(itemKey, Collections.emptyMap());

                for (String col : schema.numericColumns()) {
                    FinancialNoteValue saved = savedCols.get(col);
                    if (!reloadFromConfig && saved != null && saved.getNumericValue() != null) {
                        values.put(col, saved.getNumericValue());
                    } else {
                        TaxReportFormula formula = itemFormulas.get(col);
                        BigDecimal computed = evalDetailFormula(formula, linesByFormulaId, yearCtx);
                        values.put(col, computed);
                    }
                }

                for (String col : schema.textColumns()) {
                    FinancialNoteValue saved = savedCols.get(col);
                    if (!reloadFromConfig && saved != null && saved.getTextValue() != null) {
                        texts.put(col, saved.getTextValue());
                    }
                }
            }

            FinancialNoteTabRowDTO row = FinancialNoteTabRowDTO.builder()
                    .itemKey(itemKey)
                    .itemCode(item.getItemCode())
                    .itemName(item.getItemName())
                    .itemType(item.getItemType())
                    .sortOrder(item.getSortOrder())
                    .bold(Boolean.TRUE.equals(item.getBold()))
                    .italic(Boolean.TRUE.equals(item.getItalic()))
                    .hidden(Boolean.TRUE.equals(item.getHidden()))
                    .tabCode(item.getTabCode())
                    .values(values)
                    .texts(texts)
                    .syntheticFormulas(syntheticFormulas)
                    .build();

            rows.add(row);
            if (item.getId() != null) {
                rowByItemId.put(item.getId(), row);
            }
            if (item.getItemCode() != null && !item.getItemCode().isBlank()) {
                rowByItemCode.put(item.getItemCode().trim(), row);
            }
        }

        // Pass 2: Evaluate TONGHOP rows per numeric column in topological order
        for (String col : schema.numericColumns()) {
            List<TaxReportItem> orderedTongHop = topoSortTongHopForColumn(
                    items, formulaByItemAndCol, linesByFormulaId, col);
            for (TaxReportItem item : orderedTongHop) {
                FinancialNoteTabRowDTO row = item.getId() != null
                        ? rowByItemId.get(item.getId())
                        : (item.getItemCode() != null ? rowByItemCode.get(item.getItemCode().trim()) : null);
                if (row == null) continue;
                TaxReportFormula formula = formulaByItemAndCol
                        .getOrDefault(item.getId(), Collections.emptyMap())
                        .get(col);
                BigDecimal sum = sumRefItems(formula, linesByFormulaId, rowByItemCode, col);
                row.getValues().put(col, sum);
            }
        }

        return FinancialNoteTabResponseDTO.builder()
                .reportCode(REPORT_CODE)
                .fiscalYearId(fiscalYearId)
                .sobId(sobId)
                .tabCode(trimmedTab)
                .hasSavedData(hasSavedData)
                .rows(rows)
                .build();
    }

    @Transactional
    public FinancialNoteTabResponseDTO saveTabReport(
            Long cid, String uid, SaveFinancialNoteTabRequest request) {

        if (request == null) {
            throw new BusinessException("Request cannot be null");
        }
        validateScope(request.getFiscalYearId(), request.getSobId(), request.getTabCode());

        String trimmedTab = request.getTabCode().trim();
        TabSchema schema = resolveSchema(trimmedTab);
        Set<String> allowedNumericCols = new LinkedHashSet<>(schema.numericColumns());
        Set<String> allowedTextCols = new LinkedHashSet<>(schema.textColumns());

        // Xác định các itemKey thuộc loại TONGHOP trong cấu hình hiện tại để không cho phép ghi đè tay
        List<TaxReportItem> configItems = taxReportItemRepo
                .findByReportCodeAndCompanyIdAndTabCodeOrderBySortOrderAsc(REPORT_CODE, cid, trimmedTab);
        List<String> configKeys = resolveItemKeys(configItems);
        Set<String> tongHopKeys = new HashSet<>();
        for (int i = 0; i < configItems.size(); i++) {
            if (TONG_HOP.equals(configItems.get(i).getItemType())) {
                tongHopKeys.add(configKeys.get(i));
            }
        }

        financialNoteValueRepo.deleteByScope(
                cid, REPORT_CODE, request.getFiscalYearId(), request.getSobId(), trimmedTab);

        if (!CollectionUtils.isEmpty(request.getRows())) {
            Map<String, FinancialNoteValue> deduped = new LinkedHashMap<>();

            for (SaveFinancialNoteRowRequest rowReq : request.getRows()) {
                if (rowReq == null) continue;
                String itemKey = resolveRequestItemKey(rowReq);
                if (itemKey == null || itemKey.isBlank() || tongHopKeys.contains(itemKey)) {
                    continue;
                }

                if (rowReq.getValues() != null) {
                    for (Map.Entry<String, BigDecimal> entry : rowReq.getValues().entrySet()) {
                        String colKey = entry.getKey();
                        if (colKey == null || !allowedNumericCols.contains(colKey)) continue;
                        BigDecimal numVal = entry.getValue() != null ? entry.getValue() : BigDecimal.ZERO;
                        String mapKey = itemKey + "\u0000" + colKey;
                        deduped.put(mapKey, FinancialNoteValue.builder()
                                .companyId(cid)
                                .createBy(uid)
                                .updateBy(uid)
                                .reportCode(REPORT_CODE)
                                .fiscalYearId(request.getFiscalYearId())
                                .sobId(request.getSobId())
                                .tabCode(trimmedTab)
                                .itemKey(itemKey)
                                .columnKey(colKey)
                                .numericValue(numVal)
                                .textValue(null)
                                .build());
                    }
                }

                if (rowReq.getTexts() != null) {
                    for (Map.Entry<String, String> entry : rowReq.getTexts().entrySet()) {
                        String colKey = entry.getKey();
                        if (colKey == null || !allowedTextCols.contains(colKey)) continue;
                        String textVal = entry.getValue() != null ? entry.getValue() : "";
                        String mapKey = itemKey + "\u0000" + colKey;
                        deduped.put(mapKey, FinancialNoteValue.builder()
                                .companyId(cid)
                                .createBy(uid)
                                .updateBy(uid)
                                .reportCode(REPORT_CODE)
                                .fiscalYearId(request.getFiscalYearId())
                                .sobId(request.getSobId())
                                .tabCode(trimmedTab)
                                .itemKey(itemKey)
                                .columnKey(colKey)
                                .numericValue(null)
                                .textValue(textVal)
                                .build());
                    }
                }
            }

            if (!deduped.isEmpty()) {
                financialNoteValueRepo.saveAll(new ArrayList<>(deduped.values()));
            }
        }

        return getTabReport(cid, uid, request.getFiscalYearId(), request.getSobId(), trimmedTab, false);
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private void validateScope(Long fiscalYearId, Long sobId, String tabCode) {
        if (fiscalYearId == null) {
            throw new BusinessException("fiscalYearId is required");
        }
        if (sobId == null) {
            throw new BusinessException("sobId is required");
        }
        if (tabCode == null || tabCode.isBlank()) {
            throw new BusinessException("tabCode is required");
        }
    }

    private TabSchema resolveSchema(String tabCode) {
        return TAB_SCHEMAS.getOrDefault(tabCode, DEFAULT_TAB_SCHEMA);
    }

    /**
     * Sinh itemKey ổn định không phụ thuộc vào TaxReportItem.id (vì saveConfig xóa và insert lại id mới).
     * Ưu tiên itemCode; nếu itemCode trống thì dùng itemName (có gắn hậu tố #2, #3 nếu trùng tên trong cùng tab).
     */
    static List<String> resolveItemKeys(List<TaxReportItem> items) {
        Map<String, Integer> blankCodeNameCount = new HashMap<>();
        List<String> keys = new ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i++) {
            TaxReportItem item = items.get(i);
            if (item.getItemCode() != null && !item.getItemCode().isBlank()) {
                keys.add(truncateKey(item.getItemCode().trim()));
            } else {
                String base = (item.getItemName() != null && !item.getItemName().isBlank())
                        ? item.getItemName().trim()
                        : "__ROW_" + (item.getSortOrder() != null ? item.getSortOrder() : (i + 1));
                int count = blankCodeNameCount.merge(base, 1, Integer::sum);
                String key = count == 1 ? base : (base + "#" + count);
                keys.add(truncateKey(key));
            }
        }
        return keys;
    }

    private String resolveRequestItemKey(SaveFinancialNoteRowRequest rowReq) {
        if (rowReq.getItemKey() != null && !rowReq.getItemKey().isBlank()) {
            return truncateKey(rowReq.getItemKey().trim());
        }
        if (rowReq.getItemCode() != null && !rowReq.getItemCode().isBlank()) {
            return truncateKey(rowReq.getItemCode().trim());
        }
        if (rowReq.getItemName() != null && !rowReq.getItemName().isBlank()) {
            return truncateKey(rowReq.getItemName().trim());
        }
        return null;
    }

    private static String truncateKey(String key) {
        return key.length() <= 500 ? key : key.substring(0, 500);
    }

    // =========================================================================
    // Formula Engine (đồng bộ quy tắc SDDK / SDCK / PSNO / PSCO với BCTHTC)
    // =========================================================================

    private record YearFormulaContext(
            Map<String, Long> codeToIdMap,
            Map<Long, BigDecimal> openingMap,
            Map<Long, BigDecimal> closingMap,
            ReportDetailsIndex details) {
        private static YearFormulaContext empty() {
            return new YearFormulaContext(
                    Collections.emptyMap(),
                    Collections.emptyMap(),
                    Collections.emptyMap(),
                    new ReportDetailsIndex(Collections.emptyList()));
        }
    }

    private YearFormulaContext loadYearFormulaContext(
            Long cid, String uid, Long fiscalYearId, Long sobId, List<TaxReportFormulaLine> lines) {

        List<ErpAccountDTO> allAccounts = erpMdModuleService.listAccountBySobId(cid, uid, sobId);
        if (CollectionUtils.isEmpty(allAccounts)) {
            return YearFormulaContext.empty();
        }

        Map<String, Long> codeToIdMap = allAccounts.stream()
                .filter(a -> a.getAccountCode() != null)
                .collect(Collectors.toMap(a -> a.getAccountCode().trim(), ErpAccountDTO::getId, (a, b) -> a));
        Map<Long, String> idToCodeMap = allAccounts.stream()
                .filter(a -> a.getId() != null && a.getAccountCode() != null)
                .collect(Collectors.toMap(ErpAccountDTO::getId, a -> a.getAccountCode().trim(), (a, b) -> a));

        Set<Long> accountIdSet = new LinkedHashSet<>();
        for (TaxReportFormulaLine l : lines) {
            if (!CollectionUtils.isEmpty(l.getAccountCodes())) {
                for (String code : l.getAccountCodes()) {
                    if (code != null && codeToIdMap.containsKey(code.trim())) {
                        accountIdSet.add(codeToIdMap.get(code.trim()));
                    }
                }
            }
        }
        if (accountIdSet.isEmpty()) {
            return new YearFormulaContext(codeToIdMap, Collections.emptyMap(), Collections.emptyMap(),
                    new ReportDetailsIndex(Collections.emptyList()));
        }

        List<PeriodDTO> allPeriods = erpMdModuleService.getAllPeriodDTO(cid, uid);
        if (CollectionUtils.isEmpty(allPeriods)) {
            return new YearFormulaContext(codeToIdMap, Collections.emptyMap(), Collections.emptyMap(),
                    new ReportDetailsIndex(Collections.emptyList()));
        }

        List<PeriodDTO> yearPeriods = allPeriods.stream()
                .filter(p -> fiscalYearId.equals(p.getFiscalYearId())
                        && p.getStartDate() != null && p.getEndDate() != null)
                .sorted(Comparator.comparing(PeriodDTO::getStartDate))
                .toList();

        if (yearPeriods.isEmpty()) {
            return new YearFormulaContext(codeToIdMap, Collections.emptyMap(), Collections.emptyMap(),
                    new ReportDetailsIndex(Collections.emptyList()));
        }

        PeriodDTO fromPeriod = yearPeriods.get(0);
        PeriodDTO toPeriod = yearPeriods.get(yearPeriods.size() - 1);
        List<Long> accountIds = new ArrayList<>(accountIdSet);

        PeriodData periodData = loadPeriodData(cid, fromPeriod, toPeriod, accountIds);
        Map<Long, AccountTrialBalanceDTO> balances = computeBalances(
                cid, fromPeriod, accountIds, periodData, allPeriods);

        Map<Long, BigDecimal> openingMap = new HashMap<>();
        Map<Long, BigDecimal> closingMap = new HashMap<>();
        for (Long accountId : accountIds) {
            AccountTrialBalanceDTO dto = balances.get(accountId);
            if (dto != null) {
                char nature = resolveNature(accountId, idToCodeMap);
                openingMap.put(accountId, displayBalance(nature, dto.getPtdDebitAmount(), dto.getPtdCreditAmount().abs()));
                closingMap.put(accountId, displayBalance(nature, dto.getEndDebitAmount(), dto.getEndCreditAmount().abs()));
            }
        }

        return new YearFormulaContext(
                codeToIdMap,
                openingMap,
                closingMap,
                new ReportDetailsIndex(periodData.formulaDetails()));
    }

    private record PeriodData(
            List<DetailAccountDTO> details,
            List<DetailAccountDTO> formulaDetails,
            Set<Long> validHeaderIds) {
        private static PeriodData empty() {
            return new PeriodData(Collections.emptyList(), Collections.emptyList(), Collections.emptySet());
        }
    }

    private PeriodData loadPeriodData(
            Long cid, PeriodDTO fromPeriod, PeriodDTO toPeriod, List<Long> accountIds) {
        if (accountIds.isEmpty()) return PeriodData.empty();
        List<FinancialStatementQueryRepo.Posting> postings = financialStatementQueryRepo.findPostings(
                cid, fromPeriod.getStartDate(), DateTimeUtils.getEndOfDate(toPeriod.getEndDate()), accountIds);
        if (CollectionUtils.isEmpty(postings)) return PeriodData.empty();

        List<DetailAccountDTO> details = new ArrayList<>(postings.size());
        List<DetailAccountDTO> formulaDetails = new ArrayList<>(postings.size());
        Set<Long> validHeaderIds = new HashSet<>();
        for (FinancialStatementQueryRepo.Posting posting : postings) {
            DetailAccountDTO detail = new DetailAccountDTO();
            detail.setTransHeaderId(posting.getTransHeaderId());
            detail.setLocalAmount(posting.getLocalAmount());
            detail.setCreditAccountId(posting.getCreditAccountId());
            detail.setDebitAccountId(posting.getDebitAccountId());
            detail.setPostingType(posting.getPostingType());
            detail.setReferenceCreditId(posting.getReferenceCreditId());
            detail.setReferenceDebitId(posting.getReferenceDebitId());
            detail.setFuncId(posting.getFuncId());
            details.add(detail);

            boolean active = Constants.STATUS_ACTIVE.equals(posting.getHeaderStatus());
            Integer cancelStatus = posting.getCancelStatus();
            if (active && (Constants.CANCEL_STATUS_NORMAL.equals(cancelStatus)
                    || Constants.CANCEL_STATUS_ADJUSTED.equals(cancelStatus))) {
                validHeaderIds.add(posting.getTransHeaderId());
            }
            if (!(active && (Constants.CANCEL_STATUS_OPEN.equals(cancelStatus)
                    || Constants.CANCEL_STATUS_CANCEL.equals(cancelStatus)))) {
                formulaDetails.add(detail);
            }
        }
        return new PeriodData(details, formulaDetails, validHeaderIds);
    }

    private Map<Long, AccountTrialBalanceDTO> computeBalances(
            Long cid, PeriodDTO fromPeriod,
            List<Long> accountIds, PeriodData periodData, List<PeriodDTO> allPeriods) {

        if (accountIds.isEmpty()) return Collections.emptyMap();

        List<OffsettingAccountHistory> openingHistory = historyRepo
                .findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
                        cid, accountIds, List.of(fromPeriod.getId()), Constants.ENTITY_ACTIVE);
        Map<Long, OffsettingAccountHistory> openingByAccount = openingHistory.stream()
                .collect(Collectors.toMap(OffsettingAccountHistory::getAccountId, h -> h, (a, b) -> a));

        List<Long> missingOpeningIds = accountIds.stream()
                .filter(id -> !openingByAccount.containsKey(id))
                .toList();
        Map<Long, Instant> pastPeriodDates = missingOpeningIds.isEmpty()
                ? Collections.emptyMap()
                : allPeriods.stream()
                        .filter(p -> p.getId() != null && p.getStartDate() != null
                                && p.getStartDate().isBefore(fromPeriod.getStartDate()))
                        .collect(Collectors.toMap(PeriodDTO::getId, PeriodDTO::getStartDate, (a, b) -> a));

        Map<Long, OffsettingAccountHistory> nearestPast = new HashMap<>();
        if (!pastPeriodDates.isEmpty()) {
            List<OffsettingAccountHistory> pastHistory = historyRepo
                    .findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
                            cid, missingOpeningIds, new ArrayList<>(pastPeriodDates.keySet()), Constants.ENTITY_ACTIVE);
            for (OffsettingAccountHistory history : pastHistory) {
                if (!pastPeriodDates.containsKey(history.getPeriodId())) continue;
                OffsettingAccountHistory previous = nearestPast.get(history.getAccountId());
                if (previous == null || pastPeriodDates.get(history.getPeriodId())
                        .isAfter(pastPeriodDates.get(previous.getPeriodId()))) {
                    nearestPast.put(history.getAccountId(), history);
                }
            }
        }

        List<DetailAccountDTO> details = periodData.details();
        Map<Long, BigDecimal> debitByAccount = new HashMap<>();
        Map<Long, BigDecimal> creditByAccount = new HashMap<>();
        if (!details.isEmpty()) {
            List<Long> headerIds = details.stream().map(DetailAccountDTO::getTransHeaderId)
                    .filter(Objects::nonNull).distinct().toList();
            Set<Long> validHeaderIds = periodData.validHeaderIds();
            List<Long> funcIds = details.stream().map(DetailAccountDTO::getFuncId)
                    .filter(Objects::nonNull).distinct().toList();
            Map<Long, FinancialStatementQueryRepo.HeaderState> arHeaders = funcIds.isEmpty()
                    ? Collections.emptyMap()
                    : financialStatementQueryRepo.findArStates(cid, Constants.ENTITY_ACTIVE, funcIds).stream()
                            .collect(Collectors.toMap(FinancialStatementQueryRepo.HeaderState::getId, h -> h, (a, b) -> a));
            Map<Long, FinancialStatementQueryRepo.HeaderState> apHeaders = funcIds.isEmpty()
                    ? Collections.emptyMap()
                    : financialStatementQueryRepo.findApStates(cid, Constants.ENTITY_ACTIVE, funcIds).stream()
                            .collect(Collectors.toMap(FinancialStatementQueryRepo.HeaderState::getId, h -> h, (a, b) -> a));

            Set<Long> referenceIds = new LinkedHashSet<>();
            for (DetailAccountDTO detail : details) {
                if (detail.getReferenceDebitId() != null) referenceIds.add(detail.getReferenceDebitId());
                if (detail.getReferenceCreditId() != null) referenceIds.add(detail.getReferenceCreditId());
            }
            List<GlTransDetails> sourceDetails = new ArrayList<>();
            if (!referenceIds.isEmpty() && !headerIds.isEmpty()) {
                for (FinancialStatementQueryRepo.SourceDetail source : financialStatementQueryRepo.findSourceDetails(
                        cid, Constants.STATUS_ACTIVE, headerIds, new ArrayList<>(referenceIds))) {
                    GlTransDetails d = new GlTransDetails();
                    d.setId(source.getId());
                    d.setReferenceItemId(source.getReferenceItemId());
                    d.setRecordType(source.getRecordType());
                    d.setLocalAmount(source.getLocalAmount());
                    sourceDetails.add(d);
                }
            }
            Map<Long, Map<Integer, GlTransDetails>> referenceMap =
                    GlSignedAmountResolver.buildRefItemIdRecordTypeMap(sourceDetails);
            Map<Long, GlTransDetails> sourceById = GlSignedAmountResolver.buildGlDetailsByIdMap(sourceDetails);

            for (DetailAccountDTO detail : details) {
                if (!validHeaderIds.contains(detail.getTransHeaderId())) continue;
                Long funcId = detail.getFuncId();
                if (arHeaders.containsKey(funcId)) {
                    if (!Constants.CANCEL_STATUS_NORMAL.equals(arHeaders.get(funcId).getCancelStatus())) continue;
                } else if (apHeaders.containsKey(funcId)) {
                    if (!Constants.CANCEL_STATUS_NORMAL.equals(apHeaders.get(funcId).getCancelStatus())) continue;
                }
                BigDecimal amount = signedAmount(detail, referenceMap, sourceById);
                if (detail.getDebitAccountId() != null) {
                    debitByAccount.merge(detail.getDebitAccountId(), amount, BigDecimal::add);
                }
                if (detail.getCreditAccountId() != null) {
                    creditByAccount.merge(detail.getCreditAccountId(), amount, BigDecimal::add);
                }
            }
        }

        Map<Long, AccountTrialBalanceDTO> result = new HashMap<>();
        for (Long accountId : accountIds) {
            OffsettingAccountHistory openingRow = openingByAccount.get(accountId);
            OffsettingAccountHistory pastRow = nearestPast.get(accountId);
            BigDecimal opening = openingRow != null
                    ? nullSafe(openingRow.getOpeningDebitBalance()).subtract(nullSafe(openingRow.getOpeningCreditBalance()))
                    : pastRow != null
                            ? nullSafe(pastRow.getClosingDebitBalance()).subtract(nullSafe(pastRow.getClosingCreditBalance()))
                            : BigDecimal.ZERO;
            BigDecimal debit = debitByAccount.getOrDefault(accountId, BigDecimal.ZERO);
            BigDecimal credit = creditByAccount.getOrDefault(accountId, BigDecimal.ZERO);
            BigDecimal closing = opening.add(debit).add(credit.signum() > 0 ? credit.negate() : credit);

            AccountTrialBalanceDTO dto = new AccountTrialBalanceDTO();
            dto.setAccountId(accountId);
            dto.setPtdDebitAmount(ENumberUtils.roundUp(0, opening.max(BigDecimal.ZERO)));
            dto.setPtdCreditAmount(ENumberUtils.roundUp(0, opening.min(BigDecimal.ZERO)));
            dto.setEndDebitAmount(ENumberUtils.roundUp(0, closing.max(BigDecimal.ZERO)));
            dto.setEndCreditAmount(ENumberUtils.roundUp(0, closing.min(BigDecimal.ZERO)));
            result.put(accountId, dto);
        }
        return result;
    }

    private BigDecimal evalDetailFormula(
            TaxReportFormula formula,
            Map<Long, List<TaxReportFormulaLine>> linesByFormulaId,
            YearFormulaContext ctx) {

        if (formula == null) return BigDecimal.ZERO;
        List<TaxReportFormulaLine> fLines = linesByFormulaId.getOrDefault(formula.getId(), Collections.emptyList());
        if (CollectionUtils.isEmpty(fLines)) return BigDecimal.ZERO;

        BigDecimal total = BigDecimal.ZERO;
        for (TaxReportFormulaLine fl : fLines) {
            if (CollectionUtils.isEmpty(fl.getAccountCodes())) continue;

            List<Long> offsetAccountIds = CollectionUtils.isEmpty(fl.getOffsetAccountCodes())
                    ? Collections.emptyList()
                    : fl.getOffsetAccountCodes().stream()
                            .filter(Objects::nonNull)
                            .map(c -> ctx.codeToIdMap().get(c.trim()))
                            .filter(Objects::nonNull)
                            .toList();

            BigDecimal lineValue = BigDecimal.ZERO;
            for (String code : fl.getAccountCodes()) {
                if (code == null) continue;
                Long accountId = ctx.codeToIdMap().get(code.trim());
                if (accountId == null) continue;
                lineValue = lineValue.add(computeSymbol(
                        fl.getFormulaSymbol(), accountId,
                        offsetAccountIds, fl.getTransactionTypeIds(),
                        ctx.openingMap(), ctx.closingMap(), ctx.details()));
            }
            total = isPlusOperation(fl.getOperation()) ? total.add(lineValue) : total.subtract(lineValue);
        }
        return total;
    }

    private BigDecimal computeSymbol(
            String symbol, Long accountId,
            List<Long> offsetAccountIds, List<Long> transactionTypeIds,
            Map<Long, BigDecimal> openingMap,
            Map<Long, BigDecimal> closingMap,
            ReportDetailsIndex details) {

        String sym = symbol != null ? symbol.trim() : "";
        if (FormulaSymbol.SDDK.getCode().equals(sym)) {
            return openingMap.getOrDefault(accountId, BigDecimal.ZERO);
        }
        if (FormulaSymbol.SDCK.getCode().equals(sym)) {
            return closingMap.getOrDefault(accountId, BigDecimal.ZERO);
        }
        if (FormulaSymbol.PSNO.getCode().equals(sym)) {
            return details.sum(accountId, offsetAccountIds, transactionTypeIds, true);
        }
        if (FormulaSymbol.PSCO.getCode().equals(sym)) {
            return details.sum(accountId, offsetAccountIds, transactionTypeIds, false);
        }
        return BigDecimal.ZERO;
    }

    private List<TaxReportItem> topoSortTongHopForColumn(
            List<TaxReportItem> items,
            Map<Long, Map<String, TaxReportFormula>> formulaByItemAndCol,
            Map<Long, List<TaxReportFormulaLine>> linesByFormulaId,
            String colKey) {

        Map<String, TaxReportItem> itemByCode = new LinkedHashMap<>();
        List<TaxReportItem> withoutCode = new ArrayList<>();
        for (TaxReportItem item : items) {
            if (!TONG_HOP.equals(item.getItemType())) continue;
            if (item.getItemCode() != null && !item.getItemCode().isBlank()) {
                itemByCode.put(item.getItemCode().trim(), item);
            } else {
                withoutCode.add(item);
            }
        }

        Set<String> tongHopCodes = itemByCode.keySet();
        Map<String, List<String>> dependents = new HashMap<>();
        Map<String, Integer> inDegree = new HashMap<>();
        for (String code : tongHopCodes) {
            dependents.put(code, new ArrayList<>());
            inDegree.put(code, 0);
        }

        for (Map.Entry<String, TaxReportItem> entry : itemByCode.entrySet()) {
            String code = entry.getKey();
            TaxReportFormula formula = formulaByItemAndCol
                    .getOrDefault(entry.getValue().getId(), Collections.emptyMap())
                    .get(colKey);
            if (formula == null) continue;
            for (TaxReportFormulaLine fl : linesByFormulaId.getOrDefault(formula.getId(), Collections.emptyList())) {
                String dep = fl.getRefItemCode() != null ? fl.getRefItemCode().trim() : null;
                if (dep != null && !dep.equals(code) && tongHopCodes.contains(dep)) {
                    dependents.get(dep).add(code);
                    inDegree.merge(code, 1, Integer::sum);
                }
            }
        }

        Queue<String> queue = new ArrayDeque<>();
        inDegree.forEach((code, deg) -> {
            if (deg == 0) queue.offer(code);
        });

        List<TaxReportItem> sorted = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        while (!queue.isEmpty()) {
            String code = queue.poll();
            if (!visited.add(code)) continue;
            sorted.add(itemByCode.get(code));
            for (String dep : dependents.get(code)) {
                if (inDegree.merge(dep, -1, Integer::sum) == 0) {
                    queue.offer(dep);
                }
            }
        }

        // Nếu có vòng lặp tham chiếu (cycle), vẫn đảm bảo trả về phần còn lại không treo
        for (Map.Entry<String, TaxReportItem> entry : itemByCode.entrySet()) {
            if (!visited.contains(entry.getKey())) {
                sorted.add(entry.getValue());
            }
        }
        sorted.addAll(withoutCode);
        return sorted;
    }

    private BigDecimal sumRefItems(
            TaxReportFormula formula,
            Map<Long, List<TaxReportFormulaLine>> linesByFormulaId,
            Map<String, FinancialNoteTabRowDTO> rowByItemCode,
            String colKey) {

        if (formula == null) return BigDecimal.ZERO;
        List<TaxReportFormulaLine> fLines = linesByFormulaId.getOrDefault(formula.getId(), Collections.emptyList());
        if (CollectionUtils.isEmpty(fLines)) return BigDecimal.ZERO;

        BigDecimal total = BigDecimal.ZERO;
        for (TaxReportFormulaLine fl : fLines) {
            if (fl.getRefItemCode() == null || fl.getRefItemCode().isBlank()) continue;
            FinancialNoteTabRowDTO refRow = rowByItemCode.get(fl.getRefItemCode().trim());
            if (refRow == null) continue;
            BigDecimal val = refRow.getValues() != null
                    ? refRow.getValues().getOrDefault(colKey, BigDecimal.ZERO)
                    : BigDecimal.ZERO;
            if (val == null) val = BigDecimal.ZERO;
            total = isPlusOperation(fl.getOperation()) ? total.add(val) : total.subtract(val);
        }
        return total;
    }

    private BigDecimal signedAmount(
            DetailAccountDTO detail,
            Map<Long, Map<Integer, GlTransDetails>> referenceMap,
            Map<Long, GlTransDetails> sourceById) {
        Integer postingType = detail.getPostingType();
        boolean negative = Constants.TRANSACTION_POSTING_TYPE.negative.v().equals(postingType);
        if (!negative
                && !Constants.TRANSACTION_POSTING_TYPE.common.v().equals(postingType)
                && !Constants.TRANSACTION_POSTING_TYPE.invert.v().equals(postingType)) {
            return BigDecimal.ZERO;
        }
        boolean reversed = GlSignedAmountResolver.resolvePair(
                referenceMap, sourceById,
                detail.getReferenceDebitId(), detail.getReferenceCreditId(),
                detail.getLocalAmount(), negative).reversed();
        BigDecimal magnitude = nullSafe(detail.getLocalAmount()).abs();
        return reversed ? magnitude.negate() : magnitude;
    }

    private static BigDecimal sumDetails(
            List<DetailAccountDTO> details,
            Long accountId, List<Long> offsetAccountIds, List<Long> transactionTypeIds,
            boolean isDebitSide) {

        BigDecimal sum = BigDecimal.ZERO;
        for (DetailAccountDTO d : details) {
            boolean match = isDebitSide
                    ? accountId.equals(d.getDebitAccountId())
                    : accountId.equals(d.getCreditAccountId());
            if (!match) continue;

            if (!CollectionUtils.isEmpty(offsetAccountIds)) {
                Long otherSide = isDebitSide ? d.getCreditAccountId() : d.getDebitAccountId();
                if (!offsetAccountIds.contains(otherSide)) continue;
            }

            if (!CollectionUtils.isEmpty(transactionTypeIds)
                    && !transactionTypeIds.contains(d.getTransactionTypeId())) continue;

            BigDecimal amount = d.getLocalAmount() != null ? d.getLocalAmount().abs() : BigDecimal.ZERO;
            if (Constants.TRANSACTION_POSTING_TYPE.negative.v().equals(d.getPostingType())) {
                amount = amount.negate();
            }
            sum = sum.add(amount);
        }
        return sum;
    }

    private static final class ReportDetailsIndex {
        private final Map<Long, List<DetailAccountDTO>> debit = new HashMap<>();
        private final Map<Long, List<DetailAccountDTO>> credit = new HashMap<>();
        private final Map<DetailSumKey, BigDecimal> sums = new HashMap<>();

        private ReportDetailsIndex(List<DetailAccountDTO> details) {
            for (DetailAccountDTO detail : details) {
                if (detail.getDebitAccountId() != null) {
                    debit.computeIfAbsent(detail.getDebitAccountId(), id -> new ArrayList<>()).add(detail);
                }
                if (detail.getCreditAccountId() != null) {
                    credit.computeIfAbsent(detail.getCreditAccountId(), id -> new ArrayList<>()).add(detail);
                }
            }
        }

        private BigDecimal sum(Long accountId, List<Long> offsets, List<Long> types, boolean debitSide) {
            DetailSumKey key = new DetailSumKey(accountId, copyFilter(offsets), copyFilter(types), debitSide);
            return sums.computeIfAbsent(key, k -> sumDetails(
                    (debitSide ? debit : credit).getOrDefault(accountId, Collections.emptyList()),
                    accountId, k.offsets(), k.types(), debitSide));
        }

        private List<Long> copyFilter(List<Long> values) {
            return CollectionUtils.isEmpty(values)
                    ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(values));
        }
    }

    private record DetailSumKey(Long accountId, List<Long> offsets, List<Long> types, boolean debitSide) {}

    private boolean isPlusOperation(String operation) {
        if (operation == null) return true;
        return !"-".equals(operation.trim());
    }

    private BigDecimal nullSafe(BigDecimal amount) {
        return amount != null ? amount : BigDecimal.ZERO;
    }

    private BigDecimal displayBalance(char nature, BigDecimal debit, BigDecimal credit) {
        BigDecimal d = debit != null ? debit : BigDecimal.ZERO;
        BigDecimal c = credit != null ? credit : BigDecimal.ZERO;
        return switch (nature) {
            case '1', '2', '6', '8' -> d.subtract(c);
            default -> c.subtract(d);
        };
    }

    private char resolveNature(Long accountId, Map<Long, String> idToCodeMap) {
        String code = idToCodeMap.get(accountId);
        return (code != null && !code.isEmpty()) ? code.charAt(0) : '3';
    }
}
