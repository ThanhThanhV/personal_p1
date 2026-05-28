package com.xdp.erp.accounting.job.service;

import com.xdp.erp.accounting.model.OffsettingAccountHistory;
import com.xdp.erp.accounting.model.OffsettingAccountItem;
import com.xdp.erp.accounting.repo.OffsettingAccountHistoryRepo;
import com.xdp.erp.accounting.repo.OffsettingItemRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.ExtendPeriodDTO;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service tổng hợp số dư theo kỳ kế toán vào bảng offsetting_account_history.
 * Hoàn toàn độc lập — không thay đổi bất kỳ logic xử lý cũ nào.
 */
@Slf4j
@Service
public class OffsettingAccountHistoryJobService {

    private static final String SYSTEM_UID = "system";

    private final OffsettingItemRepo offsettingItemRepo;
    private final OffsettingAccountHistoryRepo historyRepo;
    private final ErpMdModuleService erpMdModuleService;

    public OffsettingAccountHistoryJobService(OffsettingItemRepo offsettingItemRepo,
                                              OffsettingAccountHistoryRepo historyRepo,
                                              ErpMdModuleService erpMdModuleService) {
        this.offsettingItemRepo = offsettingItemRepo;
        this.historyRepo = historyRepo;
        this.erpMdModuleService = erpMdModuleService;
    }

    // =========================================================================
    // Entry point được gọi từ Scheduled Job hoặc API trigger thủ công
    // =========================================================================

    /**
     * Chạy tổng hợp cho một kỳ cụ thể của một công ty.
     */
    @Transactional
    public void computeAndSaveHistory(Long cid, String uid, Long periodId, Long fiscalYearId) {
        log.info("[OffsettingHistory] Start – cid={}, periodId={}, fiscalYearId={}", cid, periodId, fiscalYearId);
        try {
            doCompute(cid, uid, periodId, fiscalYearId);
            log.info("[OffsettingHistory] Done  – cid={}, periodId={}, fiscalYearId={}", cid, periodId, fiscalYearId);
        } catch (Exception e) {
            log.error("[OffsettingHistory] Error – cid={}, periodId={}, fiscalYearId={}: {}",
                    cid, periodId, fiscalYearId, e.getMessage(), e);
        }
    }

    /**
     * Chỉ xử lý tháng trước tính từ thời điểm Job chạy.
     *
     * <ul>
     *   <li>Job chạy ngày 1/2 → xử lý tháng 1 (startDate = 1/1, endDate = 1/2 exclusive)</li>
     *   <li>Job chạy cuối tháng 1 → xử lý tháng 12 năm trước</li>
     * </ul>
     *
     * <p>Cơ chế upsert: mỗi bản ghi trong {@code offsetting_account_history} được tính lại
     * từ đầu (SET, không cộng dồn) → chạy lại nhiều lần vẫn ra cùng một kết quả.</p>
     */
    public void computePreviousMonthForAllCompanies() {
        Date[] range = buildPreviousMonthRange();
        log.info("[OffsettingHistory] Previous-month window: {} → {} (exclusive)", range[0], range[1]);

        List<Object[]> groups = offsettingItemRepo.findDistinctGroupsByPostingDateRange(
                Constants.ENTITY_ACTIVE, range[0], range[1]);

        if (groups.isEmpty()) {
            log.info("[OffsettingHistory] No offsetting items found in previous-month window.");
            return;
        }

        log.info("[OffsettingHistory] Found {} (cid, period, FY) group(s) to process.", groups.size());
        for (Object[] row : groups) {
            Long cid          = toLong(row[0]);
            Long fiscalYearId = toLong(row[1]);
            Long periodId     = toLong(row[2]);
            if (cid != null && fiscalYearId != null && periodId != null) {
                computeAndSaveHistory(cid, SYSTEM_UID, periodId, fiscalYearId);
            }
        }
    }

    /**
     * Tìm tất cả (companyId, fiscalYearId, periodId) còn dữ liệu và chạy tổng hợp.
     * Dùng cho trigger thủ công hoặc backfill toàn bộ dữ liệu cũ.
     */
    public void computeAllPendingPeriods() {
        List<Long> companyIds = offsettingItemRepo.findDistinctCompanyIds(Constants.ENTITY_ACTIVE);
        for (Long cid : companyIds) {
            List<Object[]> pairs = offsettingItemRepo.findDistinctFiscalYearAndPeriodByCompanyId(cid, Constants.ENTITY_ACTIVE);
            for (Object[] row : pairs) {
                Long fiscalYearId = toLong(row[0]);
                Long periodId     = toLong(row[1]);
                if (fiscalYearId != null && periodId != null) {
                    computeAndSaveHistory(cid, SYSTEM_UID, periodId, fiscalYearId);
                }
            }
        }
    }

    /**
     * Backfill tất cả các kỳ có postingDate trước tháng hiện tại (từ đầu đến hết tháng trước).
     *
     * <p>Dùng thay cho {@link #computeAllPendingPeriods()} khi muốn giới hạn phạm vi:
     * chỉ xử lý dữ liệu đã khép lại (tháng trước trở về trước), không động vào dữ liệu
     * của tháng hiện tại đang còn phát sinh.</p>
     *
     * <ul>
     *   <li>startDate = 1/1/1970 (epoch) — lấy tất cả từ đầu</li>
     *   <li>endDate   = ngày 1 tháng hiện tại 00:00:00 (exclusive)</li>
     * </ul>
     */
    public void computeAllUpToPreviousMonth() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        Date endDate = cal.getTime();   // exclusive: đầu tháng hiện tại
        Date startDate = new Date(0L);  // epoch: lấy tất cả từ đầu

        log.info("[OffsettingHistory] Backfill up-to-previous-month: epoch → {} (exclusive)", endDate);

        List<Object[]> groups = offsettingItemRepo.findDistinctGroupsByPostingDateRange(
                Constants.ENTITY_ACTIVE, startDate, endDate);

        if (groups.isEmpty()) {
            log.info("[OffsettingHistory] No groups found before current month.");
            return;
        }

        log.info("[OffsettingHistory] Found {} (cid, period, FY) group(s) to backfill.", groups.size());
        for (Object[] row : groups) {
            Long cid          = toLong(row[0]);
            Long fiscalYearId = toLong(row[1]);
            Long periodId     = toLong(row[2]);
            if (cid != null && fiscalYearId != null && periodId != null) {
                computeAndSaveHistory(cid, SYSTEM_UID, periodId, fiscalYearId);
            }
        }
    }

    // =========================================================================
    // Core logic
    // =========================================================================

    private void doCompute(Long cid, String uid, Long periodId, Long fiscalYearId) {

        // ── Bước 1: Gom nhóm phát sinh theo tài khoản ────────────────────────
        // Chỉ lấy item có offsetStatus = 1 (đã tách đối ứng) và cancelStatus = 0 (chứng từ bình thường).
        // Bỏ qua: gỡ tách đối ứng (offsetStatus = 0), hủy (cancelStatus = 1), bị hủy (cancelStatus = 2).
        List<OffsettingAccountItem> items = offsettingItemRepo
                .findValidItemsForHistory(cid, periodId, fiscalYearId, Constants.ENTITY_ACTIVE);

        if (items.isEmpty()) {
            log.info("[OffsettingHistory] No valid items found for cid={} period={} FY={}", cid, periodId, fiscalYearId);
            return;
        }

        Map<Long, BigDecimal> periodDebitMap = new HashMap<>();
        Map<Long, BigDecimal> periodCreditMap = new HashMap<>();

        for (OffsettingAccountItem item : items) {
            BigDecimal amount = item.getLocalAmount() != null
                    ? item.getLocalAmount().abs()
                    : BigDecimal.ZERO;

            if (item.getDebitAcct() != null) {
                periodDebitMap.merge(item.getDebitAcct(), amount, BigDecimal::add);
            }
            if (item.getCreditAcct() != null) {
                periodCreditMap.merge(item.getCreditAcct(), amount, BigDecimal::add);
            }
        }

        Set<Long> accountIds = new HashSet<>();
        accountIds.addAll(periodDebitMap.keySet());
        accountIds.addAll(periodCreditMap.keySet());

        // Load account metadata để xác định nhóm tính chất Nợ/Có
        Map<Long, ErpAccountDTO> accountMap = loadAccountMap(cid, uid);

        // Xác định kỳ tiếp theo (cho Bước 3)
        NextPeriod nextPeriod = resolveNextPeriod(cid, uid, periodId, fiscalYearId);

        List<OffsettingAccountHistory> currentPeriodRecords = new ArrayList<>();
        List<OffsettingAccountHistory> nextPeriodRecords = new ArrayList<>();

        for (Long accountId : accountIds) {
            BigDecimal periodDebit = periodDebitMap.getOrDefault(accountId, BigDecimal.ZERO);
            BigDecimal periodCredit = periodCreditMap.getOrDefault(accountId, BigDecimal.ZERO);

            // Lấy hoặc tạo bản ghi history cho kỳ hiện tại (upsert)
            OffsettingAccountHistory current = historyRepo
                    .findByCompanyIdAndAccountIdAndPeriodIdAndFiscalYearIdAndStatus(
                            cid, accountId, periodId, fiscalYearId, Constants.ENTITY_ACTIVE)
                    .orElseGet(() -> buildNewHistory(cid, uid, accountId, periodId, fiscalYearId));

            BigDecimal openingDebit = nullSafe(current.getOpeningDebitBalance());
            BigDecimal openingCredit = nullSafe(current.getOpeningCreditBalance());

            current.setPeriodDebitAmount(periodDebit);
            current.setPeriodCreditAmount(periodCredit);
            current.setUpdateBy(uid);

            // ── Bước 2: Tính Số dư Cuối kỳ ───────────────────────────────────
            char accountNature = resolveAccountNature(accountId, accountMap);
            applyClosingBalance(current, accountNature, openingDebit, openingCredit, periodDebit, periodCredit);

            currentPeriodRecords.add(current);

            // ── Bước 3: Chuyển giao kỳ tiếp theo ─────────────────────────────
            if (nextPeriod != null) {
                OffsettingAccountHistory nextRec = historyRepo
                        .findByCompanyIdAndAccountIdAndPeriodIdAndFiscalYearIdAndStatus(
                                cid, accountId, nextPeriod.periodId(), nextPeriod.fiscalYearId(), Constants.ENTITY_ACTIVE)
                        .orElseGet(() -> buildNewHistory(cid, uid, accountId, nextPeriod.periodId(), nextPeriod.fiscalYearId()));

                // Opening của kỳ sau = Closing của kỳ hiện tại
                nextRec.setOpeningDebitBalance(current.getClosingDebitBalance());
                nextRec.setOpeningCreditBalance(current.getClosingCreditBalance());
                nextRec.setUpdateBy(uid);

                // Tái tính Closing của kỳ sau dựa trên Opening mới + phát sinh hiện có
                BigDecimal nextPeriodDebit = nullSafe(nextRec.getPeriodDebitAmount());
                BigDecimal nextPeriodCredit = nullSafe(nextRec.getPeriodCreditAmount());
                applyClosingBalance(nextRec, accountNature,
                        nextRec.getOpeningDebitBalance(), nextRec.getOpeningCreditBalance(),
                        nextPeriodDebit, nextPeriodCredit);

                nextPeriodRecords.add(nextRec);
            }
        }

        historyRepo.saveAll(currentPeriodRecords);
        if (!nextPeriodRecords.isEmpty()) {
            historyRepo.saveAll(nextPeriodRecords);
        }

        log.info("[OffsettingHistory] Saved {} current + {} next-period records for cid={} period={}",
                currentPeriodRecords.size(), nextPeriodRecords.size(), cid, periodId);
    }

    // =========================================================================
    // Bước 2 – Thuật toán tính số dư cuối kỳ
    // =========================================================================

    /**
     * Ghi closingDebit/closingCredit vào bản ghi history theo quy tắc tính chất tài khoản.
     */
    private void applyClosingBalance(OffsettingAccountHistory h, char nature,
                                     BigDecimal openingDebit, BigDecimal openingCredit,
                                     BigDecimal periodDebit, BigDecimal periodCredit) {
        switch (nature) {
            // Nhóm tính chất NỢ: 1, 2, 6, 8
            case '1', '2', '6', '8' -> {
                BigDecimal temp = openingDebit.add(periodDebit).subtract(periodCredit);
                if (temp.compareTo(BigDecimal.ZERO) >= 0) {
                    h.setClosingDebitBalance(temp);
                    h.setClosingCreditBalance(BigDecimal.ZERO);
                } else {
                    // Lưỡng tính (vd: 131 âm) – tự đảo vế
                    h.setClosingDebitBalance(BigDecimal.ZERO);
                    h.setClosingCreditBalance(temp.abs());
                }
            }
            // Nhóm tính chất CÓ: 3, 4, 5, 7
            case '3', '4', '5', '7' -> {
                BigDecimal temp = openingCredit.add(periodCredit).subtract(periodDebit);
                if (temp.compareTo(BigDecimal.ZERO) >= 0) {
                    h.setClosingCreditBalance(temp);
                    h.setClosingDebitBalance(BigDecimal.ZERO);
                } else {
                    // Lưỡng tính (vd: 331 âm) – tự đảo vế
                    h.setClosingCreditBalance(BigDecimal.ZERO);
                    h.setClosingDebitBalance(temp.abs());
                }
            }
            default -> {
                // Không xác định được nhóm → mặc định xử lý như tài khoản Nợ
                BigDecimal temp = openingDebit.add(periodDebit).subtract(periodCredit);
                if (temp.compareTo(BigDecimal.ZERO) >= 0) {
                    h.setClosingDebitBalance(temp);
                    h.setClosingCreditBalance(BigDecimal.ZERO);
                } else {
                    h.setClosingDebitBalance(BigDecimal.ZERO);
                    h.setClosingCreditBalance(temp.abs());
                }
            }
        }
    }

    // =========================================================================
    // Rollback: trừ ngược khi chứng từ bị Hủy hoặc Gỡ đối ứng (realtime)
    // =========================================================================

    /**
     * Trừ ngược số liệu OffsettingAccountHistory cho toàn bộ items
     * của một transHeader vừa bị Hủy (cancelStatus → 1/2)
     * hoặc Gỡ đối ứng (offsetStatus → 0).
     *
     * <p>An toàn: lỗi được bắt bên trong — KHÔNG làm rollback luồng chính.</p>
     */
    public void rollbackHistoryForTransHeader(Long cid, String uid, Long transHeaderId) {
        log.info("[OffsettingHistory] Rollback start – cid={}, transHeaderId={}", cid, transHeaderId);
        try {
            doRollback(cid, uid, transHeaderId);
            log.info("[OffsettingHistory] Rollback done  – cid={}, transHeaderId={}", cid, transHeaderId);
        } catch (Exception e) {
            log.error("[OffsettingHistory] Rollback error – cid={}, transHeaderId={}: {}",
                    cid, transHeaderId, e.getMessage(), e);
        }
    }

    private void doRollback(Long cid, String uid, Long transHeaderId) {
        // Bước 1: Lấy tất cả items của transHeader (bất kể offsetStatus hiện tại)
        List<OffsettingAccountItem> items = offsettingItemRepo
                .findAllByTransHeaderIdAndCompanyIdAndStatus(transHeaderId, cid, Constants.ENTITY_ACTIVE);

        if (items.isEmpty()) {
            log.info("[OffsettingHistory] Rollback – no items found for transHeaderId={}", transHeaderId);
            return;
        }

        // Bước 2: Group theo (periodId, fiscalYearId) — bỏ qua item chưa map kỳ
        Map<String, List<OffsettingAccountItem>> grouped = items.stream()
                .filter(i -> i.getPeriodId() != null && i.getFiscalYearId() != null)
                .collect(Collectors.groupingBy(i -> i.getPeriodId() + "_" + i.getFiscalYearId()));

        if (grouped.isEmpty()) {
            log.info("[OffsettingHistory] Rollback – items missing periodId/fiscalYearId for transHeaderId={}", transHeaderId);
            return;
        }

        Map<Long, ErpAccountDTO> accountMap = loadAccountMap(cid, uid);

        for (Map.Entry<String, List<OffsettingAccountItem>> entry : grouped.entrySet()) {
            String[] parts     = entry.getKey().split("_");
            Long periodId     = Long.parseLong(parts[0]);
            Long fiscalYearId = Long.parseLong(parts[1]);
            doRollbackForPeriod(cid, uid, periodId, fiscalYearId, entry.getValue(), accountMap);
        }
    }

    private void doRollbackForPeriod(Long cid, String uid,
                                     Long periodId, Long fiscalYearId,
                                     List<OffsettingAccountItem> items,
                                     Map<Long, ErpAccountDTO> accountMap) {
        // Tính số tiền cần trừ theo từng account
        Map<Long, BigDecimal> debitToSubtract  = new HashMap<>();
        Map<Long, BigDecimal> creditToSubtract = new HashMap<>();

        for (OffsettingAccountItem item : items) {
            BigDecimal amount = item.getLocalAmount() != null
                    ? item.getLocalAmount().abs() : BigDecimal.ZERO;
            if (item.getDebitAcct() != null) {
                debitToSubtract.merge(item.getDebitAcct(), amount, BigDecimal::add);
            }
            if (item.getCreditAcct() != null) {
                creditToSubtract.merge(item.getCreditAcct(), amount, BigDecimal::add);
            }
        }

        Set<Long> accountIds = new HashSet<>();
        accountIds.addAll(debitToSubtract.keySet());
        accountIds.addAll(creditToSubtract.keySet());

        List<OffsettingAccountHistory> toSave = new ArrayList<>();

        for (Long accountId : accountIds) {
            Optional<OffsettingAccountHistory> histOpt = historyRepo
                    .findByCompanyIdAndAccountIdAndPeriodIdAndFiscalYearIdAndStatus(
                            cid, accountId, periodId, fiscalYearId, Constants.ENTITY_ACTIVE);

            if (histOpt.isEmpty()) {
                log.warn("[OffsettingHistory] Rollback – no history for cid={} account={} period={} FY={}",
                        cid, accountId, periodId, fiscalYearId);
                continue;
            }

            OffsettingAccountHistory h = histOpt.get();

            // Trừ ngược phát sinh Nợ / Có
            BigDecimal newDebit  = nullSafe(h.getPeriodDebitAmount())
                    .subtract(debitToSubtract.getOrDefault(accountId, BigDecimal.ZERO));
            BigDecimal newCredit = nullSafe(h.getPeriodCreditAmount())
                    .subtract(creditToSubtract.getOrDefault(accountId, BigDecimal.ZERO));

            h.setPeriodDebitAmount(newDebit);
            h.setPeriodCreditAmount(newCredit);
            h.setUpdateBy(uid);

            // Tính lại số dư Cuối kỳ
            char nature = resolveAccountNature(accountId, accountMap);
            applyClosingBalance(h, nature,
                    nullSafe(h.getOpeningDebitBalance()),
                    nullSafe(h.getOpeningCreditBalance()),
                    nullSafe(h.getPeriodDebitAmount()),
                    nullSafe(h.getPeriodCreditAmount()));

            toSave.add(h);
        }

        if (toSave.isEmpty()) return;

        historyRepo.saveAll(toSave);
        log.info("[OffsettingHistory] Rollback saved {} record(s) for cid={} period={} FY={}",
                toSave.size(), cid, periodId, fiscalYearId);

        // ── Bước 3 (giống doCompute): Cập nhật opening kỳ T+1 = closing kỳ T ──
        NextPeriod nextPeriod = resolveNextPeriod(cid, uid, periodId, fiscalYearId);
        if (nextPeriod == null) return;

        List<OffsettingAccountHistory> nextPeriodRecords = new ArrayList<>();
        for (OffsettingAccountHistory current : toSave) {
            historyRepo.findByCompanyIdAndAccountIdAndPeriodIdAndFiscalYearIdAndStatus(
                            cid, current.getAccountId(),
                            nextPeriod.periodId(), nextPeriod.fiscalYearId(),
                            Constants.ENTITY_ACTIVE)
                    .ifPresent(nextRec -> {
                        nextRec.setOpeningDebitBalance(current.getClosingDebitBalance());
                        nextRec.setOpeningCreditBalance(current.getClosingCreditBalance());
                        nextRec.setUpdateBy(uid);
                        char nature = resolveAccountNature(current.getAccountId(), accountMap);
                        applyClosingBalance(nextRec, nature,
                                nextRec.getOpeningDebitBalance(),
                                nextRec.getOpeningCreditBalance(),
                                nullSafe(nextRec.getPeriodDebitAmount()),
                                nullSafe(nextRec.getPeriodCreditAmount()));
                        nextPeriodRecords.add(nextRec);
                    });
        }

        if (!nextPeriodRecords.isEmpty()) {
            historyRepo.saveAll(nextPeriodRecords);
            log.info("[OffsettingHistory] Rollback propagated {} next-period record(s) for cid={} period={} FY={}",
                    nextPeriodRecords.size(), cid, nextPeriod.periodId(), nextPeriod.fiscalYearId());
        }
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private char resolveAccountNature(Long accountId, Map<Long, ErpAccountDTO> accountMap) {
        ErpAccountDTO dto = accountMap.get(accountId);
        if (dto != null && !ObjectUtils.isEmpty(dto.getAccountCode())) {
            return dto.getAccountCode().charAt(0);
        }
        return '1'; // fallback: treat as debit nature
    }

    /**
     * Xác định kỳ kế toán tiếp theo.
     * Ưu tiên tìm trong cùng năm tài chính; nếu là kỳ cuối năm thì dùng getAfterPeriod.
     */
    private NextPeriod resolveNextPeriod(Long cid, String uid, Long periodId, Long fiscalYearId) {
        try {
            // Lấy toàn bộ kỳ trong năm tài chính hiện tại, sort theo startDate
            List<ExtendPeriodDTO> periodsInFY = erpMdModuleService.getPeriodByFiscalYearId(cid, uid, fiscalYearId);
            if (!ObjectUtils.isEmpty(periodsInFY)) {
                periodsInFY.sort(Comparator.comparing(ExtendPeriodDTO::getStartDate));
                for (int i = 0; i < periodsInFY.size() - 1; i++) {
                    if (periodsInFY.get(i).getId().equals(periodId)) {
                        // Kỳ tiếp theo nằm trong cùng năm tài chính
                        return new NextPeriod(periodsInFY.get(i + 1).getId(), fiscalYearId);
                    }
                }
            }

            // Đây là kỳ cuối cùng trong năm tài chính → tìm qua getAfterPeriod
            List<PeriodDTO> afterPeriods = erpMdModuleService.getAfterPeriod(cid, uid, periodId);
            if (!ObjectUtils.isEmpty(afterPeriods)) {
                PeriodDTO next = afterPeriods.stream()
                        .filter(p -> p.getStartDate() != null)
                        .min(Comparator.comparing(PeriodDTO::getStartDate))
                        .orElse(null);
                if (next != null) {
                    // Kỳ tiếp theo thuộc năm tài chính mới – fiscalYearId sẽ được xác định
                    // từ dữ liệu thực tế khi Job của kỳ đó chạy; tạm thời dùng null.
                    // TODO: gọi thêm API để lấy fiscalYearId của kỳ thuộc năm tài chính khác
                    Long nextFiscalYearId = resolveNextFiscalYearId(cid, uid, fiscalYearId);
                    return new NextPeriod(next.getId(), nextFiscalYearId);
                }
            }
        } catch (Exception e) {
            log.warn("[OffsettingHistory] Could not resolve next period for cid={} period={}: {}", cid, periodId, e.getMessage());
        }
        return null;
    }

    /**
     * Tìm fiscalYearId của năm tài chính kế tiếp (dùng khi kỳ hiện tại là kỳ cuối năm).
     * SnowflakeId là time-ordered nên sort tăng dần theo id tương đương sort theo thứ tự tạo.
     */
    private Long resolveNextFiscalYearId(Long cid, String uid, Long currentFiscalYearId) {
        try {
            var fiscalYears = erpMdModuleService.getFiscalYearDTOs(cid, uid);
            if (ObjectUtils.isEmpty(fiscalYears)) return null;
            fiscalYears.sort(Comparator.comparing(fy -> fy.getId() != null ? fy.getId() : 0L));
            for (int i = 0; i < fiscalYears.size() - 1; i++) {
                if (fiscalYears.get(i).getId().equals(currentFiscalYearId)) {
                    return fiscalYears.get(i + 1).getId();
                }
            }
        } catch (Exception e) {
            log.warn("[OffsettingHistory] Could not resolve next fiscal year for cid={} FY={}: {}", cid, currentFiscalYearId, e.getMessage());
        }
        return null;
    }

    private Map<Long, ErpAccountDTO> loadAccountMap(Long cid, String uid) {
        try {
            List<ErpAccountDTO> accounts = erpMdModuleService.getAllAccountByCid(cid, uid);
            if (accounts == null) return Collections.emptyMap();
            return accounts.stream()
                    .filter(a -> a.getId() != null)
                    .collect(Collectors.toMap(ErpAccountDTO::getId, a -> a, (a, b) -> a));
        } catch (Exception e) {
            log.warn("[OffsettingHistory] Could not load accounts for cid={}: {}", cid, e.getMessage());
            return Collections.emptyMap();
        }
    }

    private OffsettingAccountHistory buildNewHistory(Long cid, String uid,
                                                     Long accountId, Long periodId, Long fiscalYearId) {
        OffsettingAccountHistory h = new OffsettingAccountHistory();
        h.setCompanyId(cid);
        h.setCreateBy(uid);
        h.setUpdateBy(uid);
        h.setAccountId(accountId);
        h.setPeriodId(periodId);
        h.setFiscalYearId(fiscalYearId);
        h.setOpeningDebitBalance(BigDecimal.ZERO);
        h.setOpeningCreditBalance(BigDecimal.ZERO);
        h.setPeriodDebitAmount(BigDecimal.ZERO);
        h.setPeriodCreditAmount(BigDecimal.ZERO);
        h.setClosingDebitBalance(BigDecimal.ZERO);
        h.setClosingCreditBalance(BigDecimal.ZERO);
        return h;
    }

    private BigDecimal nullSafe(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    /**
     * Trả về [startDate, endDate) của THÁNG TRƯỚC tính từ thời điểm gọi.
     * endDate = ngày 1 tháng hiện tại 00:00:00 (exclusive upper bound).
     *
     * Ví dụ (Job chạy ngày 1/2/2025):
     *   startDate = 1/1/2025 00:00:00
     *   endDate   = 1/2/2025 00:00:00  (exclusive)
     * → quét toàn bộ postingDate trong tháng 1
     */
    private Date[] buildPreviousMonthRange() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        Date endDate = cal.getTime();   // exclusive: đầu tháng hiện tại

        cal.add(Calendar.MONTH, -1);
        Date startDate = cal.getTime(); // inclusive: đầu tháng trước

        return new Date[]{startDate, endDate};
    }

    private Long toLong(Object val) {
        return val != null ? ((Number) val).longValue() : null;
    }

    /**
     * Immutable holder cho kỳ kế tiếp
     */
    private record NextPeriod(Long periodId, Long fiscalYearId) {
    }
}
