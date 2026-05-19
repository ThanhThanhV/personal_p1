package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.Report.TaxObligationRowDTO;
import com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.FormulaSymbol;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.crm.AccountDTO;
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
    private final AccountHistoryRepo accountHistoryRepo;
    private final OffsettingItemRepo offsettingItemRepo;
    private final GlTransHeaderRepo glTransHeaderRepo;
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

        // ── 2. Accounts — build map code → id ────────────────────────────────
        List<ErpAccountDTO> allAccounts = erpMdModuleService.listAccountBySobId(cid, uid, sobId);
        Map<String, Long> codeToIdMap = allAccounts.stream()
                .filter(a -> a.getAccountCode() != null)
                .collect(Collectors.toMap(ErpAccountDTO::getAccountCode, ErpAccountDTO::getId, (a, b) -> a));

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
        if (fromPeriod == null) throw new BusinessException("Không tìm thấy kỳ kế toán cho fromDate");

        // YTD start = ngày đầu của kỳ đầu tiên trong năm tài chính chứa fromDate
        Date ytdStart = getYtdStartDate(cid, uid, fromPeriod.getFiscalYearId());

        // ── 4. Opening balance (AccountHistory của kỳ fromDate) ───────────────
        List<AccountHistory> openingHistories = accountHistoryRepo
                .findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
                        cid, accountIdList,
                        Collections.singletonList(fromPeriod.getId()),
                        Constants.ENTITY_ACTIVE);

        // Nếu chưa có history kỳ hiện tại, lấy endBalance kỳ gần nhất trước đó
        Map<Long, BigDecimal> openingMap = openingHistories.stream()
                .collect(Collectors.toMap(
                        AccountHistory::getAccountId,
                        h -> safeAdd(h.getPtdDebitBalance(), h.getPtdCreditBalance()),
                        (a, b) -> a));

        List<Long> missingIds = accountIdList.stream()
                .filter(id -> !openingMap.containsKey(id))
                .toList();
        if (!missingIds.isEmpty()) {
            List<PeriodDTO> beforePeriods = erpMdModuleService
                    .getBeforePeriod(cid, uid, fromPeriod.getId());
            List<Long> beforePeriodIds = beforePeriods.stream()
                    .map(PeriodDTO::getId).toList();
            if (!beforePeriodIds.isEmpty()) {
                List<AccountHistory> prevHistories = accountHistoryRepo
                        .findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
                                cid, missingIds, beforePeriodIds, Constants.ENTITY_ACTIVE);
                // lấy kỳ gần nhất (endBalance của kỳ có startDate lớn nhất)
                Map<Long, AccountHistory> latestPrev = new HashMap<>();
                for (AccountHistory h : prevHistories) {
                    latestPrev.merge(h.getAccountId(), h, (existing, candidate) ->
                            candidate.getPeriodId().compareTo(existing.getPeriodId()) > 0 ? candidate : existing);
                }
                latestPrev.forEach((accId, h) ->
                        openingMap.put(accId, h.getEndBalance() != null ? h.getEndBalance() : BigDecimal.ZERO));
            }
            missingIds.forEach(id -> openingMap.putIfAbsent(id, BigDecimal.ZERO));
        }

        // ── 5. Transaction details ────────────────────────────────────────────
        List<DetailAccountDTO> currentDetails = filterValidHeaders(cid,
                offsettingItemRepo.findForReportDetailInAccount(cid, fromDate, toDate, accountIdList));

        List<DetailAccountDTO> ytdDetails = filterValidHeaders(cid,
                offsettingItemRepo.findForReportDetailInAccount(cid, ytdStart, toDate, accountIdList));

        // ── 6. Compute rows ───────────────────────────────────────────────────
        // itemCode → row (dùng LinkedHashMap để giữ thứ tự sortOrder)
        Map<Integer, TaxObligationRowDTO> resultMap = new LinkedHashMap<>();

        // Pass 1: tính CHI_TIET trước
        for (TaxReportItem item : items) {
            TaxObligationRowDTO row = TaxObligationRowDTO.builder()
                    .itemCode(item.getItemCode())
                    .itemName(item.getItemName())
                    .bold(Boolean.TRUE.equals(item.getBold()))
                    .beginningPayable(BigDecimal.ZERO)
                    .incurredPayable(BigDecimal.ZERO)
                    .incurredPaid(BigDecimal.ZERO)
                    .ytdPayable(BigDecimal.ZERO)
                    .ytdPaid(BigDecimal.ZERO)
                    .endingPayable(BigDecimal.ZERO)
                    .build();

            if (CHI_TIET.equals(item.getItemType())) {
                Map<String, TaxReportFormula> colMap = formulaByItemCol.getOrDefault(item.getId(), Collections.emptyMap());

                BigDecimal beginning = evalFormula(colMap.get(COL_BEGINNING), linesByFormulaId, openingMap, currentDetails, codeToIdMap);
                BigDecimal payable   = evalFormula(colMap.get(COL_PAYABLE),   linesByFormulaId, openingMap, currentDetails, codeToIdMap);
                BigDecimal paid      = evalFormula(colMap.get(COL_PAID),      linesByFormulaId, openingMap, currentDetails, codeToIdMap);
                BigDecimal ytdPay    = evalFormula(colMap.get(COL_PAYABLE),   linesByFormulaId, openingMap, ytdDetails,     codeToIdMap);
                BigDecimal ytdPaid   = evalFormula(colMap.get(COL_PAID),      linesByFormulaId, openingMap, ytdDetails,     codeToIdMap);

                row.setBeginningPayable(beginning);
                row.setIncurredPayable(payable);
                row.setIncurredPaid(paid);
                row.setYtdPayable(ytdPay);
                row.setYtdPaid(ytdPaid);
                row.setEndingPayable(beginning.add(payable).subtract(paid));
            }

            resultMap.put(item.getItemCode(), row);
        }

        // Pass 2: tính TONG_HOP (theo thứ tự sortOrder, đảm bảo child đã tính xong)
        for (TaxReportItem item : items) {
            if (!TONG_HOP.equals(item.getItemType())) continue;

            Map<String, TaxReportFormula> colMap = formulaByItemCol.getOrDefault(item.getId(), Collections.emptyMap());
            TaxObligationRowDTO row = resultMap.get(item.getItemCode());

            row.setBeginningPayable(sumRefItems(colMap.get(COL_BEGINNING), linesByFormulaId, resultMap, r -> r.getBeginningPayable()));
            row.setIncurredPayable(sumRefItems(colMap.get(COL_PAYABLE),    linesByFormulaId, resultMap, r -> r.getIncurredPayable()));
            row.setIncurredPaid(sumRefItems(colMap.get(COL_PAID),         linesByFormulaId, resultMap, r -> r.getIncurredPaid()));
            row.setYtdPayable(sumRefItems(colMap.get(COL_PAYABLE),         linesByFormulaId, resultMap, r -> r.getYtdPayable()));
            row.setYtdPaid(sumRefItems(colMap.get(COL_PAID),              linesByFormulaId, resultMap, r -> r.getYtdPaid()));
            row.setEndingPayable(row.getBeginningPayable().add(row.getIncurredPayable()).subtract(row.getIncurredPaid()));
        }

        return new ArrayList<>(resultMap.values());
    }

    // ── Tính giá trị 1 cột từ formula CHI_TIET ───────────────────────────────
    private BigDecimal evalFormula(
            TaxReportFormula formula,
            Map<Long, List<TaxReportFormulaLine>> linesByFormulaId,
            Map<Long, BigDecimal> openingMap,
            List<DetailAccountDTO> details,
            Map<String, Long> codeToIdMap) {

        if (formula == null) return BigDecimal.ZERO;
        List<TaxReportFormulaLine> fLines = linesByFormulaId.getOrDefault(formula.getId(), Collections.emptyList());
        if (CollectionUtils.isEmpty(fLines)) return BigDecimal.ZERO;

        BigDecimal total = BigDecimal.ZERO;
        for (TaxReportFormulaLine fl : fLines) {
            if (CollectionUtils.isEmpty(fl.getAccountCodes())) continue;

            // Resolve offsetAccountCode → ID một lần cho cả dòng
            Long offsetAccountId = fl.getOffsetAccountCode() != null
                    ? codeToIdMap.get(fl.getOffsetAccountCode()) : null;

            BigDecimal lineValue = BigDecimal.ZERO;
            for (String code : fl.getAccountCodes()) {
                Long accountId = codeToIdMap.get(code);
                if (accountId == null) continue;
                BigDecimal val = computeSymbol(
                        fl.getFormulaSymbol(), accountId,
                        offsetAccountId, fl.getTransactionTypeIds(),
                        openingMap, details);
                lineValue = lineValue.add(val);
            }

            total = "+".equals(fl.getOperation())
                    ? total.add(lineValue)
                    : total.subtract(lineValue);
        }
        return total;
    }

    // ── Tính giá trị theo ký hiệu công thức ──────────────────────────────────
    private BigDecimal computeSymbol(
            String symbol, Long accountId,
            Long offsetAccountId, List<Long> transactionTypeIds,
            Map<Long, BigDecimal> openingMap,
            List<DetailAccountDTO> details) {

        if (FormulaSymbol.SDDK.getCode().equals(symbol)) {
            return openingMap.getOrDefault(accountId, BigDecimal.ZERO);
        }

        if (FormulaSymbol.SDCK.getCode().equals(symbol)) {
            BigDecimal opening = openingMap.getOrDefault(accountId, BigDecimal.ZERO);
            BigDecimal psno = sumDetails(details, accountId, offsetAccountId, transactionTypeIds, true);
            BigDecimal psco = sumDetails(details, accountId, offsetAccountId, transactionTypeIds, false);
            return opening.add(psno).subtract(psco);
        }

        if (FormulaSymbol.PSNO.getCode().equals(symbol)) {
            return sumDetails(details, accountId, offsetAccountId, transactionTypeIds, true);
        }

        if (FormulaSymbol.PSCO.getCode().equals(symbol)) {
            return sumDetails(details, accountId, offsetAccountId, transactionTypeIds, false);
        }

        return BigDecimal.ZERO;
    }

    // ── Cộng phát sinh từ danh sách detail ───────────────────────────────────
    private BigDecimal sumDetails(
            List<DetailAccountDTO> details,
            Long accountId, Long offsetAccountId, List<Long> transactionTypeIds,
            boolean isDebitSide) {

        BigDecimal sum = BigDecimal.ZERO;
        for (DetailAccountDTO d : details) {
            boolean match = isDebitSide
                    ? accountId.equals(d.getDebitAccountId())
                    : accountId.equals(d.getCreditAccountId());
            if (!match) continue;

            if (offsetAccountId != null) {
                Long otherSide = isDebitSide ? d.getCreditAccountId() : d.getDebitAccountId();
                if (!offsetAccountId.equals(otherSide)) continue;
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

    // ── Tổng hợp: cộng giá trị các dòng refItemCode ──────────────────────────
    private BigDecimal sumRefItems(
            TaxReportFormula formula,
            Map<Long, List<TaxReportFormulaLine>> linesByFormulaId,
            Map<Integer, TaxObligationRowDTO> resultMap,
            java.util.function.Function<TaxObligationRowDTO, BigDecimal> getter) {

        if (formula == null) return BigDecimal.ZERO;
        List<TaxReportFormulaLine> fLines = linesByFormulaId.getOrDefault(formula.getId(), Collections.emptyList());

        BigDecimal total = BigDecimal.ZERO;
        for (TaxReportFormulaLine fl : fLines) {
            if (fl.getRefItemCode() == null) continue;
            try {
                Integer refCode = Integer.valueOf(fl.getRefItemCode());
                TaxObligationRowDTO refRow = resultMap.get(refCode);
                if (refRow == null) continue;
                BigDecimal val = getter.apply(refRow);
                if (val == null) val = BigDecimal.ZERO;
                total = "+".equals(fl.getOperation()) ? total.add(val) : total.subtract(val);
            } catch (NumberFormatException ignored) { }
        }
        return total;
    }

    // ── Helper: lấy ngày đầu năm tài chính ───────────────────────────────────
    private Date getYtdStartDate(Long cid, String uid, Long fiscalYearId) {
        List<ExtendPeriodDTO> fiscalPeriods = erpMdModuleService.getPeriodByFiscalYearId(cid, uid, fiscalYearId);
        if (CollectionUtils.isEmpty(fiscalPeriods)) throw new BusinessException("Không tìm thấy kỳ trong năm tài chính");
        return fiscalPeriods.stream()
                .min(Comparator.comparing(ExtendPeriodDTO::getStartDate))
                .map(ExtendPeriodDTO::getStartDate)
                .orElseThrow(() -> new BusinessException("Không tìm thấy kỳ đầu năm tài chính"));
    }

    // ── Helper: tìm period chứa date ─────────────────────────────────────────
    private ExtendPeriodDTO findPeriodByDate(Long cid, String uid, Date date) {
        return erpMdModuleService.getAllPeriod(cid, uid).stream()
                .filter(p -> p.getStartDate() != null && p.getEndDate() != null
                        && !date.before(p.getStartDate()) && !date.after(p.getEndDate()))
                .findFirst()
                .orElse(null);
    }

    // ── Helper: filter bỏ chứng từ đã hủy ───────────────────────────────────
    private List<DetailAccountDTO> filterValidHeaders(Long cid, List<DetailAccountDTO> details) {
        if (CollectionUtils.isEmpty(details)) return Collections.emptyList();
        List<Long> headerIds = details.stream()
                .map(DetailAccountDTO::getTransHeaderId)
                .distinct().toList();
        Set<Long> validIds = glTransHeaderRepo
                .findByIdInAndCancelStatusInAndStatus(
                        headerIds,
                        List.of(Constants.CANCEL_STATUS_NORMAL, Constants.CANCEL_STATUS_ADJUSTED),
                        Constants.STATUS_ACTIVE)
                .stream().map(GlTransHeader::getId)
                .collect(Collectors.toSet());
        return details.stream().filter(d -> validIds.contains(d.getTransHeaderId())).toList();
    }

    private BigDecimal safeAdd(BigDecimal a, BigDecimal b) {
        return (a != null ? a : BigDecimal.ZERO).add(b != null ? b : BigDecimal.ZERO);
    }
}
