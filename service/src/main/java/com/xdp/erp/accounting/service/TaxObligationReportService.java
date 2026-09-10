package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.OffsettingAccountBalanceSummaryDTO;
import com.xdp.erp.accounting.dto.Report.TaxObligationRowDTO;
import com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.FormulaSymbol;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.ExtendPeriodDTO;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections.CollectionUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TaxObligationReportService {

    private static final String TONG_HOP = "TONGHOP";
    private static final String CHI_TIET = "CHITIET";

    private static final String COL_BEGINNING = "BEGINNING_BALANCE";
    private static final String COL_PAYABLE   = "INCURRED_PAYABLE";
    private static final String COL_PAID      = "INCURRED_PAID";

    private final TaxReportItemRepo taxReportItemRepo;
    private final TaxReportFormulaRepo taxReportFormulaRepo;
    private final TaxReportFormulaLineRepo taxReportFormulaLineRepo;
    private final OffsettingHistoryQueryService historyQueryService;
    private final OffsettingItemRepo offsettingItemRepo;
    private final GlTransHeaderRepo glTransHeaderRepo;
    private final ArTransHeaderRepo arTransHeaderRepo;
    private final ApTransHeaderRepo apTransHeaderRepo;
    private final ErpMdModuleService erpMdModuleService;

    public List<TaxObligationRowDTO> getReport(
            Long cid, String uid,
            String reportCode,
            Instant fromDate, Instant toDate,
            Long sobId) {

        // ── 1. Load config ────────────────────────────────────────────────────
        List<TaxReportItem> items = taxReportItemRepo
                .findByReportCodeAndCompanyIdOrderBySortOrderAsc(reportCode, cid);
        if (CollectionUtils.isEmpty(items)) return Collections.emptyList();

        List<TaxReportFormula> formulas = taxReportFormulaRepo
                .findByReportCodeAndCompanyId(reportCode, cid);
        List<TaxReportFormulaLine> lines = taxReportFormulaLineRepo
                .findByReportCodeAndCompanyIdOrderBySortOrderAsc(reportCode, cid);

        // formulaId → lines
        Map<Long, List<TaxReportFormulaLine>> linesByFormulaId = lines.stream()
                .collect(Collectors.groupingBy(TaxReportFormulaLine::getFormulaId));

        // itemId → (columnType → formula)
        Map<Long, Map<String, TaxReportFormula>> formulaByItemCol = new HashMap<>();
        for (TaxReportFormula f : formulas) {
            formulaByItemCol
                    .computeIfAbsent(f.getItemId(), k -> new HashMap<>())
                    .put(f.getColumnType(), f);
        }

        // ── 2. Accounts — build map code → id và id → code ───────────────────
        List<ErpAccountDTO> allAccounts = erpMdModuleService.listAccountBySobId(cid, uid, sobId);
        Map<String, Long> codeToIdMap = allAccounts.stream()
                .filter(a -> a.getAccountCode() != null)
                .collect(Collectors.toMap(ErpAccountDTO::getAccountCode, ErpAccountDTO::getId, (a, b) -> a));
        // id → accountCode: dùng để xác định tính chất tài khoản khi hiển thị số dư
        Map<Long, String> idToCodeMap = allAccounts.stream()
                .filter(a -> a.getId() != null && a.getAccountCode() != null)
                .collect(Collectors.toMap(ErpAccountDTO::getId, ErpAccountDTO::getAccountCode, (a, b) -> a));

        // Collect all account codes từ CHI_TIET formula lines → convert sang ID
        Set<String> allAccountCodes = lines.stream()
                .filter(l -> !CollectionUtils.isEmpty(l.getAccountCodes()))
                .flatMap(l -> l.getAccountCodes().stream())
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Set<Long> allAccountIds = allAccountCodes.stream()
                .map(codeToIdMap::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (allAccountIds.isEmpty()) return Collections.emptyList();
        List<Long> accountIdList = new ArrayList<>(allAccountIds);

        // ── 3. Period info ────────────────────────────────────────────────────
        ExtendPeriodDTO fromPeriod = findPeriodByDate(cid, uid, fromDate);
        if (fromPeriod == null) throw new BusinessException(Constants.ValidationCode.period_not_found_for_from_date);

        ExtendPeriodDTO toPeriod = findPeriodByDate(cid, uid, toDate);
        if (toPeriod == null) throw new BusinessException(Constants.ValidationCode.period_not_found_for_to_date);

        // YTD start = ngày đầu của kỳ đầu tiên trong năm tài chính chứa fromDate
        Instant ytdStart = getYtdStartDate(cid, uid, fromPeriod.getFiscalYearId());

        // ── 4 + 5. Opening + Closing balance từ OffsettingAccountHistory ────────
        // getBalanceByPeriodRange trả về opening của kỳ đầu và closing của kỳ cuối
        // trong danh sách periodIds nằm giữa [fromDate, toDate]. Không có fallback —
        // nếu chưa có dữ liệu trong history thì mặc định = 0.
        List<Long> periodIds = erpMdModuleService.getBetweenPeriod(cid, uid, fromDate, toDate).stream()
                .sorted(Comparator.comparing(PeriodDTO::getStartDate))
                .map(PeriodDTO::getId)
                .collect(Collectors.toList());
        List<OffsettingAccountBalanceSummaryDTO> balanceSummaries = historyQueryService
                .getBalanceByPeriodRange(cid, uid, accountIdList, periodIds);

        // Hiển thị số dư theo tính chất tài khoản (đồng nhất với computeClosing() ở job):
        //   đầu '1','2','6','8' (Nợ) → debit - credit;  đầu '3','4','5','7' (Có) → credit - debit
        Map<Long, BigDecimal> openingMap = balanceSummaries.stream()
                .collect(Collectors.toMap(
                        OffsettingAccountBalanceSummaryDTO::getAccountId,
                        b -> displayBalance(
                                resolveNature(b.getAccountId(), idToCodeMap),
                                b.getOpeningDebitBalance(), b.getOpeningCreditBalance()),
                        (a, b) -> a));

        Map<Long, BigDecimal> closingMap = balanceSummaries.stream()
                .collect(Collectors.toMap(
                        OffsettingAccountBalanceSummaryDTO::getAccountId,
                        b -> displayBalance(
                                resolveNature(b.getAccountId(), idToCodeMap),
                                b.getClosingDebitBalance(), b.getClosingCreditBalance()),
                        (a, b) -> a));

        // ── 6. Transaction details ────────────────────────────────────────────
        List<DetailAccountDTO> currentDetails = filterValidHeaders(cid,
                offsettingItemRepo.findForReportDetailInAccount(cid, fromDate, toDate, accountIdList));

        List<DetailAccountDTO> ytdDetails = filterValidHeaders(cid,
                offsettingItemRepo.findForReportDetailInAccount(cid, ytdStart, toDate, accountIdList));

        // ── 6. Compute rows ───────────────────────────────────────────────────
        // itemCode → row (dùng LinkedHashMap để giữ thứ tự sortOrder)
        Map<String, TaxObligationRowDTO> resultMap = new LinkedHashMap<>();

        // Pass 1: tính CHI_TIET trước
        for (TaxReportItem item : items) {
            TaxObligationRowDTO row = TaxObligationRowDTO.builder()
                    .itemCode(item.getItemCode())
                    .itemName(item.getItemName())
                    .bold(Boolean.TRUE.equals(item.getBold()))
                    .hidden(item.getHidden())
                    .italic(item.getItalic())
                    .beginningPayable(BigDecimal.ZERO)
                    .incurredPayable(BigDecimal.ZERO)
                    .incurredPaid(BigDecimal.ZERO)
                    .ytdPayable(BigDecimal.ZERO)
                    .ytdPaid(BigDecimal.ZERO)
                    .endingPayable(BigDecimal.ZERO)
                    .build();

            if (CHI_TIET.equals(item.getItemType())) {
                Map<String, TaxReportFormula> colMap = formulaByItemCol.getOrDefault(item.getId(), Collections.emptyMap());

                BigDecimal beginning = evalFormula(colMap.get(COL_BEGINNING), linesByFormulaId, openingMap, closingMap, currentDetails, codeToIdMap);
                BigDecimal payable   = evalFormula(colMap.get(COL_PAYABLE),   linesByFormulaId, openingMap, closingMap, currentDetails, codeToIdMap);
                BigDecimal paid      = evalFormula(colMap.get(COL_PAID),      linesByFormulaId, openingMap, closingMap, currentDetails, codeToIdMap);
                BigDecimal ytdPay    = evalFormula(colMap.get(COL_PAYABLE),   linesByFormulaId, openingMap, closingMap, ytdDetails,     codeToIdMap);
                BigDecimal ytdPaid   = evalFormula(colMap.get(COL_PAID),      linesByFormulaId, openingMap, closingMap, ytdDetails,     codeToIdMap);

                row.setBeginningPayable(beginning);
                row.setIncurredPayable(payable);
                row.setIncurredPaid(paid);
                row.setYtdPayable(ytdPay);
                row.setYtdPaid(ytdPaid);
                row.setEndingPayable(beginning.add(payable).subtract(paid));
            }

            resultMap.put(rowKey(item), row);
        }

        // Pass 2: TONG_HOP — topological sort để xử lý đúng thứ tự phụ thuộc
        for (TaxReportItem item : topoSortTonghop(items, formulaByItemCol, linesByFormulaId)) {
            Map<String, TaxReportFormula> colMap = formulaByItemCol.getOrDefault(item.getId(), Collections.emptyMap());
            TaxObligationRowDTO row = resultMap.get(rowKey(item));
            if (row == null) continue;

            row.setBeginningPayable(sumRefItems(colMap.get(COL_BEGINNING), linesByFormulaId, resultMap, r -> r.getBeginningPayable()));
            row.setIncurredPayable(sumRefItems(colMap.get(COL_PAYABLE),    linesByFormulaId, resultMap, r -> r.getIncurredPayable()));
            row.setIncurredPaid(sumRefItems(colMap.get(COL_PAID),          linesByFormulaId, resultMap, r -> r.getIncurredPaid()));
            row.setYtdPayable(sumRefItems(colMap.get(COL_PAYABLE),         linesByFormulaId, resultMap, r -> r.getYtdPayable()));
            row.setYtdPaid(sumRefItems(colMap.get(COL_PAID),               linesByFormulaId, resultMap, r -> r.getYtdPaid()));
            row.setEndingPayable(row.getBeginningPayable().add(row.getIncurredPayable()).subtract(row.getIncurredPaid()));
        }

        return new ArrayList<>(resultMap.values());
    }

    // ── Tính giá trị 1 cột từ formula CHI_TIET ───────────────────────────────
    private BigDecimal evalFormula(
            TaxReportFormula formula,
            Map<Long, List<TaxReportFormulaLine>> linesByFormulaId,
            Map<Long, BigDecimal> openingMap,
            Map<Long, BigDecimal> closingMap,
            List<DetailAccountDTO> details,
            Map<String, Long> codeToIdMap) {

        if (formula == null) return BigDecimal.ZERO;
        List<TaxReportFormulaLine> fLines = linesByFormulaId.getOrDefault(formula.getId(), Collections.emptyList());
        if (CollectionUtils.isEmpty(fLines)) return BigDecimal.ZERO;

        BigDecimal total = BigDecimal.ZERO;
        for (TaxReportFormulaLine fl : fLines) {
            if (CollectionUtils.isEmpty(fl.getAccountCodes())) continue;

            List<Long> offsetAccountIds = CollectionUtils.isEmpty(fl.getOffsetAccountCodes())
                    ? Collections.emptyList()
                    : fl.getOffsetAccountCodes().stream()
                    .map(codeToIdMap::get)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());

            BigDecimal lineValue = BigDecimal.ZERO;
            for (String code : fl.getAccountCodes()) {
                Long accountId = codeToIdMap.get(code);
                if (accountId == null) continue;
                BigDecimal val = computeSymbol(
                        fl.getFormulaSymbol(), accountId,
                        offsetAccountIds, fl.getTransactionTypeIds(),
                        openingMap, closingMap, details);
                lineValue = lineValue.add(val);
            }

            total = "+".equals(fl.getOperation())
                    ? total.add(lineValue)
                    : total.subtract(lineValue);
        }
        return total;
    }

    // ── Tính giá trị theo ký hiệu công thức ──────────────────────────────────
    // SDCK: đọc AccountHistory.endBalance trực tiếp (giống BalanceSheetReportService)
    private BigDecimal computeSymbol(
            String symbol, Long accountId,
            List<Long> offsetAccountIds, List<Long> transactionTypeIds,
            Map<Long, BigDecimal> openingMap,
            Map<Long, BigDecimal> closingMap,
            List<DetailAccountDTO> details) {

        if (FormulaSymbol.SDDK.getCode().equals(symbol)) {
            return openingMap.getOrDefault(accountId, BigDecimal.ZERO);
        }

        if (FormulaSymbol.SDCK.getCode().equals(symbol)) {
            // Đọc endBalance từ AccountHistory — giống BalanceSheetReportService
            return closingMap.getOrDefault(accountId, BigDecimal.ZERO);
        }

        if (FormulaSymbol.PSNO.getCode().equals(symbol)) {
            return sumDetails(details, accountId, offsetAccountIds, transactionTypeIds, true);
        }

        if (FormulaSymbol.PSCO.getCode().equals(symbol)) {
            return sumDetails(details, accountId, offsetAccountIds, transactionTypeIds, false);
        }

        return BigDecimal.ZERO;
    }

    // ── Cộng phát sinh từ danh sách detail ───────────────────────────────────
    private BigDecimal sumDetails(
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

            if (!CollectionUtils.isEmpty(transactionTypeIds)) {
                if (!transactionTypeIds.contains(d.getTransactionTypeId())) continue;
            }

            BigDecimal amount = d.getLocalAmount() != null ? d.getLocalAmount().abs() : BigDecimal.ZERO;
            if (Constants.TRANSACTION_POSTING_TYPE.negative.v().equals(d.getPostingType())) {
                amount = amount.negate();
            }
            sum = sum.add(amount);
        }
        return sum;
    }

    // ── Key dùng cho resultMap: String.valueOf(itemCode) hoặc "__NULL__<id>" ──
    private String rowKey(TaxReportItem item) {
        return item.getItemCode() != null
                ? item.getItemCode()
                : "__NULL__" + item.getId();
    }

    // ── Topological sort TONG_HOP để tính đúng thứ tự phụ thuộc ─────────────
    private List<TaxReportItem> topoSortTonghop(
            List<TaxReportItem> items,
            Map<Long, Map<String, TaxReportFormula>> formulaByItemCol,
            Map<Long, List<TaxReportFormulaLine>> linesByFormulaId) {

        Map<String, TaxReportItem> itemByCode = new LinkedHashMap<>();
        for (TaxReportItem item : items) {
            // TONG_HOP không nên có itemCode null (không có refItemCode nào trỏ tới)
            if (TONG_HOP.equals(item.getItemType()) && item.getItemCode() != null)
                itemByCode.put(String.valueOf(item.getItemCode()), item);
        }
        Set<String> tonghopCodes = itemByCode.keySet();

        Map<String, List<String>> dependents = new HashMap<>();
        Map<String, Integer> inDegree = new HashMap<>();
        for (String code : tonghopCodes) {
            dependents.put(code, new ArrayList<>());
            inDegree.put(code, 0);
        }

        for (Map.Entry<String, TaxReportItem> entry : itemByCode.entrySet()) {
            String code = entry.getKey();
            Map<String, TaxReportFormula> colMap = formulaByItemCol.getOrDefault(entry.getValue().getId(), Collections.emptyMap());
            Set<String> deps = new HashSet<>();
            for (TaxReportFormula formula : colMap.values()) {
                for (TaxReportFormulaLine fl : linesByFormulaId.getOrDefault(formula.getId(), Collections.emptyList())) {
                    if (fl.getRefItemCode() != null && tonghopCodes.contains(fl.getRefItemCode())) {
                        deps.add(fl.getRefItemCode());
                    }
                }
            }
            for (String dep : deps) {
                dependents.get(dep).add(code);
                inDegree.merge(code, 1, Integer::sum);
            }
        }

        Queue<String> queue = new ArrayDeque<>();
        inDegree.forEach((code, deg) -> { if (deg == 0) queue.offer(code); });

        List<TaxReportItem> sorted = new ArrayList<>();
        while (!queue.isEmpty()) {
            String code = queue.poll();
            sorted.add(itemByCode.get(code));
            dependents.get(code).forEach(dep -> {
                if (inDegree.merge(dep, -1, Integer::sum) == 0) queue.offer(dep);
            });
        }
        return sorted;
    }

    // ── Tổng hợp: cộng giá trị các dòng refItemCode ──────────────────────────
    private BigDecimal sumRefItems(
            TaxReportFormula formula,
            Map<Long, List<TaxReportFormulaLine>> linesByFormulaId,
            Map<String, TaxObligationRowDTO> resultMap,
            java.util.function.Function<TaxObligationRowDTO, BigDecimal> getter) {

        if (formula == null) return BigDecimal.ZERO;
        List<TaxReportFormulaLine> fLines = linesByFormulaId.getOrDefault(formula.getId(), Collections.emptyList());

        BigDecimal total = BigDecimal.ZERO;
        for (TaxReportFormulaLine fl : fLines) {
            if (fl.getRefItemCode() == null) continue;
            try {
                String refCode = fl.getRefItemCode();
                TaxObligationRowDTO refRow = resultMap.get(refCode);
                if (refRow == null) continue;
                BigDecimal val = getter.apply(refRow);
                if (val == null) val = BigDecimal.ZERO;
                total = "+".equals(fl.getOperation()) ? total.add(val) : total.subtract(val);
            } catch (NumberFormatException ignored) { }
        }
        return total;
    }

    // ── Xây dựng closing map: OffsettingAccountHistory.closing tại toPeriod ──
    // ── Helper: lấy ngày đầu năm tài chính ───────────────────────────────────
    private Instant getYtdStartDate(Long cid, String uid, Long fiscalYearId) {
        List<ExtendPeriodDTO> fiscalPeriods = erpMdModuleService.getPeriodByFiscalYearId(cid, uid, fiscalYearId);
        if (CollectionUtils.isEmpty(fiscalPeriods)) throw new BusinessException(Constants.ValidationCode.not_found_period_in_fiscal_year);
        return fiscalPeriods.stream()
                .min(Comparator.comparing(ExtendPeriodDTO::getStartDate))
                .map(ExtendPeriodDTO::getStartDate)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.first_period_of_fiscal_year_not_found));
    }

    // ── Helper: tìm period chứa date ─────────────────────────────────────────
    private ExtendPeriodDTO findPeriodByDate(Long cid, String uid, Instant date) {
        return erpMdModuleService.getAllPeriod(cid, uid).stream()
                .filter(p -> p.getStartDate() != null
                        && p.getEndDate() != null
                        && !date.isBefore(p.getStartDate())
                        && !date.isAfter(p.getEndDate()))
                .findFirst()
                .orElse(null);
    }

    // ── Helper: filter bỏ chứng từ đã hủy ───────────────────────────────────
    private List<DetailAccountDTO> filterValidHeaders(Long cid, List<DetailAccountDTO> details) {
        if (CollectionUtils.isEmpty(details)) return Collections.emptyList();

        // 1. Lọc GL header
        List<Long> headerIds = details.stream()
                .map(DetailAccountDTO::getTransHeaderId)
                .distinct().toList();
        Set<Long> canCancelIds = glTransHeaderRepo
                .findByIdInAndCancelStatusInAndStatus(
                        headerIds,
                        List.of(Constants.CANCEL_STATUS_OPEN,Constants.CANCEL_STATUS_CANCEL),
                        Constants.STATUS_ACTIVE)
                .stream().map(GlTransHeader::getId)
                .collect(Collectors.toSet());
        return details.stream()
                .filter(d -> !canCancelIds.contains(d.getTransHeaderId()))
                .toList();
    }


    /**
     * Tính số dư hiển thị theo tính chất gốc của tài khoản — đồng nhất với computeClosing() ở job.
     * Nhóm Nợ (1,2,6,8): debit - credit  → dương = số dư Nợ, âm = số dư Có.
     * Nhóm Có (3,4,5,7): credit - debit  → dương = số dư Có, âm = số dư Nợ.
     */
    private BigDecimal displayBalance(char nature, BigDecimal debit, BigDecimal credit) {
        BigDecimal d = debit  != null ? debit  : BigDecimal.ZERO;
        BigDecimal c = credit != null ? credit : BigDecimal.ZERO;
        return switch (nature) {
            case '1', '2', '6', '8' -> d.subtract(c);
            default                  -> c.subtract(d);   // 3,4,5,7 và fallback
        };
    }

    /** Lấy ký tự đầu của số hiệu tài khoản để xác định tính chất gốc. */
    private char resolveNature(Long accountId, Map<Long, String> idToCodeMap) {
        String code = idToCodeMap.get(accountId);
        return (code != null && !code.isEmpty()) ? code.charAt(0) : '3'; // fallback: Có
    }
}
