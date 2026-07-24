package com.xdp.erp.accounting.job.service;

import com.xdp.erp.accounting.model.OahJobLog;
import com.xdp.erp.accounting.model.OffsettingAccountHistory;
import com.xdp.erp.accounting.model.OffsettingAccountItem;
import com.xdp.erp.accounting.repo.OffsettingAccountHistoryRepo;
import com.xdp.erp.accounting.repo.OffsettingItemRepo;
import com.xdp.erp.accounting.service.AccountHistoryLockService;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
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
    private final OahJobLogService jobLogService;
    private final AccountHistoryLockService accountHistoryLockService;

    public OffsettingAccountHistoryJobService(OffsettingItemRepo offsettingItemRepo,
                                              OffsettingAccountHistoryRepo historyRepo,
                                              ErpMdModuleService erpMdModuleService,
                                              OahJobLogService jobLogService,
                                              AccountHistoryLockService accountHistoryLockService) {
        this.offsettingItemRepo = offsettingItemRepo;
        this.historyRepo = historyRepo;
        this.erpMdModuleService = erpMdModuleService;
        this.jobLogService = jobLogService;
        this.accountHistoryLockService = accountHistoryLockService;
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
        OahJobLog jobLog = jobLogService.startLog(cid, uid, OahJobLog.ACTION_COMPUTE, periodId, fiscalYearId, null);
        try {
            doCompute(cid, uid, periodId, fiscalYearId);
            jobLogService.markSuccess(jobLog.getId(), uid);
            log.info("[OffsettingHistory] Done  – cid={}, periodId={}, fiscalYearId={}", cid, periodId, fiscalYearId);
        } catch (Exception e) {
            log.error("[OffsettingHistory] Error – cid={}, periodId={}, fiscalYearId={}: {}",
                    cid, periodId, fiscalYearId, e.getMessage(), e);
            jobLogService.markFailed(jobLog.getId(), uid, e.getMessage());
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
            if (item.getDebitAcct().equals(653089055403265L)) {
                log.info("debug account");
            }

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

        // Advisory xact lock theo account, acquire theo thứ tự tăng dần trước khi đọc/ghi
        // bất kỳ row OffsettingAccountHistory nào (kể cả các kỳ tương lai trong propagateForward).
        // Tránh race read-modify-write giữa các finishRequest chạy song song trên cùng account/kỳ
        // (nguyên nhân StaleObjectStateException khi update version-checked row).
        lockAccounts(cid, accountIds);

        // ── Bước 2: Load tất cả kỳ 1 lần, tách thành quá khứ / tương lai ─────
        List<PeriodDTO> allPeriodsSorted = loadAllPeriodsSorted(cid, uid);
        List<Long> pastPeriodIds   = new ArrayList<>();
        List<Long> futurePeriodIds = new ArrayList<>();
        splitPeriods(allPeriodsSorted, periodId, pastPeriodIds, futurePeriodIds);

        // ── Bước 3: Kéo (Pull) số dư Đầu kỳ — batch 1 query cho tất cả account
        Map<Long, OffsettingAccountHistory> nearestPastByAccount =
                loadNearestPastHistories(cid, new ArrayList<>(accountIds), pastPeriodIds);

        // Load account metadata để xác định nhóm tính chất Nợ/Có
        Map<Long, ErpAccountDTO> accountMap = loadAccountMap(cid, uid);

        List<OffsettingAccountHistory> toSave = new ArrayList<>();

        for (Long accountId : accountIds) {
            BigDecimal periodDebit = periodDebitMap.getOrDefault(accountId, BigDecimal.ZERO);
            BigDecimal periodCredit = periodCreditMap.getOrDefault(accountId, BigDecimal.ZERO);

            // Lấy hoặc tạo bản ghi history cho kỳ hiện tại (upsert)
            OffsettingAccountHistory current = historyRepo
                    .findByCompanyIdAndAccountIdAndPeriodIdAndFiscalYearIdAndStatus(
                            cid, accountId, periodId, fiscalYearId, Constants.ENTITY_ACTIVE)
                    .orElseGet(() -> buildNewHistory(cid, uid, accountId, periodId, fiscalYearId));

            // Áp số dư Đầu kỳ từ Cuối kỳ của bản ghi quá khứ gần nhất
            OffsettingAccountHistory past = nearestPastByAccount.get(accountId);
            if (past != null) {
                current.setOpeningDebitBalance(nullSafe(past.getClosingDebitBalance()));
                current.setOpeningCreditBalance(nullSafe(past.getClosingCreditBalance()));
            } else {
                current.setOpeningDebitBalance(BigDecimal.ZERO);
                current.setOpeningCreditBalance(BigDecimal.ZERO);
            }

            BigDecimal openingDebit  = nullSafe(current.getOpeningDebitBalance());
            BigDecimal openingCredit = nullSafe(current.getOpeningCreditBalance());

            current.setPeriodDebitAmount(periodDebit);
            current.setPeriodCreditAmount(periodCredit);
            current.setUpdateBy(uid);

            // ── Bước 4: Tính Số dư Cuối kỳ ───────────────────────────────────
            char accountNature = resolveAccountNature(accountId, accountMap);
            applyClosingBalance(current, accountNature, openingDebit, openingCredit, periodDebit, periodCredit);

            toSave.add(current);
        }

        historyRepo.saveAll(toSave);
        log.info("[OffsettingHistory] Saved {} record(s) for cid={} period={} FY={}",
                toSave.size(), cid, periodId, fiscalYearId);

        // ── Bước 5: Lan truyền về tương lai — cập nhật opening cho các kỳ tương lai
        // đã tồn tại trong DB, không tạo mới bản ghi cho kỳ trống.
        propagateForward(cid, uid, toSave, futurePeriodIds, accountMap);
    }

    // =========================================================================
    // Thuật toán tính số dư cuối kỳ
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
    // Lan truyền về tương lai (Forward Propagation)
    // =========================================================================

    /**
     * Cập nhật lan truyền số dư Đầu kỳ / Cuối kỳ cho tất cả các kỳ tương lai
     * ĐÃ TỒN TẠI bản ghi trong DB của các tài khoản bị ảnh hưởng.
     *
     * <p>Thuật toán:
     * <ol>
     *   <li>Query batch 1 lần: tất cả bản ghi tương lai của tất cả account.</li>
     *   <li>Duyệt tuần tự theo thứ tự startDate tăng dần (futurePeriodIds đã sort).</li>
     *   <li>Với mỗi kỳ tương lai có dữ liệu: gán opening = closing của kỳ liền trước
     *       (trong map {@code lastByAccount}), tính lại closing, cập nhật map.</li>
     *   <li>Lưu batch 1 lần sau khi xử lý xong tất cả.</li>
     * </ol>
     * Không tạo bản ghi mới cho kỳ trống. Không vòng lặp query (zero N+1).
     * </p>
     *
     * @param updatedRecords  các bản ghi vừa được tính/cập nhật ở kỳ hiện tại
     * @param futurePeriodIds danh sách periodId tương lai đã sắp xếp tăng dần theo startDate
     */
    private void propagateForward(Long cid, String uid,
                                  List<OffsettingAccountHistory> updatedRecords,
                                  List<Long> futurePeriodIds,
                                  Map<Long, ErpAccountDTO> accountMap) {
        if (futurePeriodIds.isEmpty() || updatedRecords.isEmpty()) return;

        // Map: accountId → bản ghi "closing mới nhất" (bắt đầu từ kỳ vừa tính)
        Map<Long, OffsettingAccountHistory> lastByAccount = new HashMap<>();
        for (OffsettingAccountHistory h : updatedRecords) {
            lastByAccount.put(h.getAccountId(), h);
        }

        List<Long> affectedAccountIds = new ArrayList<>(lastByAccount.keySet());

        // ONE batch query — tất cả bản ghi tương lai cho tất cả account
        List<OffsettingAccountHistory> allFutureRecords = historyRepo
                .findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
                        cid, affectedAccountIds, futurePeriodIds, Constants.ENTITY_ACTIVE);

        if (allFutureRecords.isEmpty()) return;

        // Group theo periodId để duyệt tuần tự
        Map<Long, List<OffsettingAccountHistory>> byPeriod = allFutureRecords.stream()
                .collect(Collectors.groupingBy(OffsettingAccountHistory::getPeriodId));

        List<OffsettingAccountHistory> toSave = new ArrayList<>();

        // Duyệt theo thứ tự startDate tăng dần (futurePeriodIds đã sort sẵn)
        for (Long futurePeriodId : futurePeriodIds) {
            List<OffsettingAccountHistory> periodRecords = byPeriod.get(futurePeriodId);
            if (periodRecords == null) continue; // kỳ trống — bỏ qua, KHÔNG tạo mới

            for (OffsettingAccountHistory futureRec : periodRecords) {
                Long accountId = futureRec.getAccountId();
                OffsettingAccountHistory prev = lastByAccount.get(accountId);
                if (prev == null) continue; // account này không bị ảnh hưởng

                // Gán opening = closing của kỳ ngay trước đó
                futureRec.setOpeningDebitBalance(nullSafe(prev.getClosingDebitBalance()));
                futureRec.setOpeningCreditBalance(nullSafe(prev.getClosingCreditBalance()));
                futureRec.setUpdateBy(uid);

                // Tính lại closing dựa trên opening mới + phát sinh sẵn có của kỳ đó
                char nature = resolveAccountNature(accountId, accountMap);
                applyClosingBalance(futureRec, nature,
                        nullSafe(futureRec.getOpeningDebitBalance()),
                        nullSafe(futureRec.getOpeningCreditBalance()),
                        nullSafe(futureRec.getPeriodDebitAmount()),
                        nullSafe(futureRec.getPeriodCreditAmount()));

                // Cập nhật map để kỳ tiếp theo dùng closing mới này làm mốc
                lastByAccount.put(accountId, futureRec);
                toSave.add(futureRec);
            }
        }

        if (toSave.isEmpty()) return;

        historyRepo.saveAll(toSave);
        log.info("[OffsettingHistory] Forward-propagated {} future record(s) for cid={}", toSave.size(), cid);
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
        OahJobLog jobLog = jobLogService.startLog(cid, uid, OahJobLog.ACTION_ROLLBACK, null, null, transHeaderId);
        try {
            doRollback(cid, uid, transHeaderId);
            jobLogService.markSuccess(jobLog.getId(), uid);
            log.info("[OffsettingHistory] Rollback done  – cid={}, transHeaderId={}", cid, transHeaderId);
        } catch (Exception e) {
            log.error("[OffsettingHistory] Rollback error – cid={}, transHeaderId={}: {}",
                    cid, transHeaderId, e.getMessage(), e);
            jobLogService.markFailed(jobLog.getId(), uid, e.getMessage());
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

        // Load shared data 1 lần cho tất cả kỳ trong cùng transHeader
        Map<Long, ErpAccountDTO> accountMap     = loadAccountMap(cid, uid);
        List<PeriodDTO>          allPeriodsSorted = loadAllPeriodsSorted(cid, uid);

        for (Map.Entry<String, List<OffsettingAccountItem>> entry : grouped.entrySet()) {
            String[] parts    = entry.getKey().split("_");
            Long periodId     = Long.parseLong(parts[0]);
            Long fiscalYearId = Long.parseLong(parts[1]);
            doRollbackForPeriod(cid, uid, periodId, fiscalYearId, entry.getValue(), accountMap, allPeriodsSorted);
        }
    }

    private void doRollbackForPeriod(Long cid, String uid,
                                     Long periodId, Long fiscalYearId,
                                     List<OffsettingAccountItem> items,
                                     Map<Long, ErpAccountDTO> accountMap,
                                     List<PeriodDTO> allPeriodsSorted) {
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

        // Same advisory lock as doCompute — serializes rollback against any concurrent
        // computeAndSaveHistory/rollback touching the same accounts.
        lockAccounts(cid, accountIds);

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

            // Tính lại số dư Cuối kỳ (opening không đổi — được Pull từ quá khứ lúc doCompute chạy)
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

        // Lan truyền về tương lai: cập nhật opening cho các kỳ sau đã có dữ liệu
        List<Long> futurePeriodIds = new ArrayList<>();
        splitPeriods(allPeriodsSorted, periodId, new ArrayList<>(), futurePeriodIds);
        propagateForward(cid, uid, toSave, futurePeriodIds, accountMap);
    }

    // =========================================================================
    // Helpers – Period
    // =========================================================================

    /**
     * Gọi API lấy tất cả kỳ của company, sắp xếp tăng dần theo startDate.
     * Kết quả dùng chung cho cả Pull (quá khứ) lẫn Forward Propagation (tương lai).
     */
    private List<PeriodDTO> loadAllPeriodsSorted(Long cid, String uid) {
        try {
            List<PeriodDTO> all = erpMdModuleService.getAllPeriodDTO(cid, uid);
            if (ObjectUtils.isEmpty(all)) return Collections.emptyList();
            all.sort(Comparator.comparing(PeriodDTO::getStartDate,
                    Comparator.nullsLast(Comparator.naturalOrder())));
            return all;
        } catch (Exception e) {
            log.warn("[OffsettingHistory] Could not load all periods for cid={}: {}", cid, e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * Tách danh sách kỳ đã sort thành 2 nhóm so với kỳ hiện tại.
     * Kỳ hiện tại không được đưa vào nhóm nào.
     *
     * @param outPast   nhận danh sách periodId TRƯỚC kỳ hiện tại (tăng dần theo startDate)
     * @param outFuture nhận danh sách periodId SAU kỳ hiện tại (tăng dần theo startDate)
     */
    private void splitPeriods(List<PeriodDTO> allSorted, Long currentPeriodId,
                              List<Long> outPast, List<Long> outFuture) {
        boolean foundCurrent = false;
        for (PeriodDTO p : allSorted) {
            if (p.getId() == null) continue;
            if (currentPeriodId.equals(p.getId())) {
                foundCurrent = true;
                continue;
            }
            if (!foundCurrent) {
                outPast.add(p.getId());
            } else {
                outFuture.add(p.getId());
            }
        }
    }

    // =========================================================================
    // Helpers – History
    // =========================================================================

    /**
     * Query batch 1 lần tất cả bản ghi quá khứ cho tất cả account,
     * rồi tìm bản ghi gần nhất (vị trí cao nhất trong pastPeriodIds) cho từng account trong memory.
     *
     * @param pastPeriodIds danh sách periodId quá khứ đã sắp xếp tăng dần theo startDate
     * @return map: accountId → bản ghi history gần nhất trong quá khứ
     */
    private Map<Long, OffsettingAccountHistory> loadNearestPastHistories(
            Long cid, List<Long> accountIds, List<Long> pastPeriodIds) {
        if (pastPeriodIds.isEmpty() || accountIds.isEmpty()) return Collections.emptyMap();

        List<OffsettingAccountHistory> records = historyRepo
                .findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
                        cid, accountIds, pastPeriodIds, Constants.ENTITY_ACTIVE);

        if (records.isEmpty()) return Collections.emptyMap();

        // Index thứ tự theo startDate: vị trí càng cao = càng gần kỳ hiện tại
        Map<Long, Integer> periodOrder = new HashMap<>();
        for (int i = 0; i < pastPeriodIds.size(); i++) {
            periodOrder.put(pastPeriodIds.get(i), i);
        }

        // Với mỗi account, giữ lại bản ghi có vị trí cao nhất (gần nhất)
        Map<Long, OffsettingAccountHistory> nearest = new HashMap<>();
        for (OffsettingAccountHistory h : records) {
            Long accountId = h.getAccountId();
            OffsettingAccountHistory cur = nearest.get(accountId);
            if (cur == null) {
                nearest.put(accountId, h);
            } else {
                int newPos = periodOrder.getOrDefault(h.getPeriodId(), -1);
                int curPos = periodOrder.getOrDefault(cur.getPeriodId(), -1);
                if (newPos > curPos) {
                    nearest.put(accountId, h);
                }
            }
        }
        return nearest;
    }

    private char resolveAccountNature(Long accountId, Map<Long, ErpAccountDTO> accountMap) {
        ErpAccountDTO dto = accountMap.get(accountId);
        if (dto != null && !ObjectUtils.isEmpty(dto.getAccountCode())) {
            return dto.getAccountCode().charAt(0);
        }
        return '1'; // fallback: treat as debit nature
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

    private Long toLong(Object val) {
        return val != null ? ((Number) val).longValue() : null;
    }

    /**
     * Acquire pg_advisory_xact_lock cho mỗi account theo thứ tự key tăng dần (tránh deadlock
     * giữa 2 transaction lock chéo thứ tự nhau). Lock tự giải phóng khi transaction kết thúc.
     */
    private void lockAccounts(Long cid, Set<Long> accountIds) {
        if (accountIds.isEmpty()) return;
        new TreeSet<>(accountIds).forEach(accountId ->
                accountHistoryLockService.acquire(accountHistoryLockService.offsettingKey(cid, accountId)));
    }
}
