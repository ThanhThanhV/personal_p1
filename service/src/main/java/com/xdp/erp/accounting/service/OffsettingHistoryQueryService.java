package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.OffsettingAccountBalanceSummaryDTO;
import com.xdp.erp.accounting.model.OffsettingAccountHistory;
import com.xdp.erp.accounting.model.OffsettingAccountItem;
import com.xdp.erp.accounting.repo.OffsettingAccountHistoryRepo;
import com.xdp.erp.accounting.repo.OffsettingItemRepo;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service truy vấn tổng hợp số dư tài khoản bù trừ (offsetting_account_history).
 * Cung cấp 2 phương thức dùng chung:
 *   1. Theo kỳ + khoảng ngày  → getBalanceByDateRange
 *   2. Theo khoảng kỳ kế toán → getBalanceByPeriodRange
 */
@Slf4j
@Service
public class OffsettingHistoryQueryService {

    private final OffsettingAccountHistoryRepo historyRepo;
    private final OffsettingItemRepo offsettingItemRepo;
    private final ErpMdModuleService erpMdModuleService;

    public OffsettingHistoryQueryService(OffsettingAccountHistoryRepo historyRepo,
                                         OffsettingItemRepo offsettingItemRepo,
                                         ErpMdModuleService erpMdModuleService) {
        this.historyRepo = historyRepo;
        this.offsettingItemRepo = offsettingItemRepo;
        this.erpMdModuleService = erpMdModuleService;
    }

    // =========================================================================
    // Method 1 — theo kỳ + khoảng ngày
    // =========================================================================

    /**
     * Trả về số dư đầu kỳ / phát sinh / cuối kỳ theo danh sách tài khoản,
     * kỳ kế toán và khoảng ngày trong kỳ đó.
     *
     * <ul>
     *   <li><b>Số dư đầu kỳ</b>: lấy từ {@code offsetting_account_history} của kỳ chỉ định.</li>
     *   <li><b>Phát sinh</b>: tổng hợp từ {@code offsetting_account_item}
     *       có {@code postingDate} trong {@code [fromDate, toDate]}.</li>
     *   <li><b>Số dư cuối kỳ</b>: tính lại theo tính chất tài khoản
     *       (nhóm Nợ: 1,2,6,8 — nhóm Có: 3,4,5,7).</li>
     * </ul>
     *
     * @param cid          công ty
     * @param uid          người dùng (dùng gọi MD service lấy tính chất tài khoản)
     * @param accountIds   danh sách accountId cần truy vấn
     * @param periodId     kỳ kế toán
     * @param fiscalYearId năm tài chính
     * @param fromDate     từ ngày (inclusive)
     * @param toDate       đến ngày (inclusive)
     */
    public List<OffsettingAccountBalanceSummaryDTO> getBalanceByDateRange(
            Long cid, String uid, List<Long> accountIds,
            Long periodId, Long fiscalYearId,
            Date fromDate, Date toDate) {

        // 1. Opening balance từ history
        List<OffsettingAccountHistory> historyList = historyRepo
                .findByCompanyIdAndPeriodIdAndFiscalYearIdAndAccountIdInAndStatus(
                        cid, periodId, fiscalYearId, accountIds, Constants.ENTITY_ACTIVE);
        Map<Long, OffsettingAccountHistory> historyMap = historyList.stream()
                .collect(Collectors.toMap(OffsettingAccountHistory::getAccountId, h -> h, (a, b) -> a));

        // 2. Phát sinh từ item, lọc theo khoảng ngày trong kỳ
        List<OffsettingAccountItem> items = offsettingItemRepo
                .findByCompanyIdAndPeriodIdAndAccountIdsInAndDateRange(
                        cid, periodId, accountIds, fromDate, toDate, Constants.ENTITY_ACTIVE);

        Map<Long, BigDecimal> periodDebitMap  = new HashMap<>();
        Map<Long, BigDecimal> periodCreditMap = new HashMap<>();
        for (OffsettingAccountItem item : items) {
            if (item.getDebitAcct() != null && accountIds.contains(item.getDebitAcct())) {
                periodDebitMap.merge(item.getDebitAcct(),
                        nullSafe(item.getLocalAmount()).abs(), BigDecimal::add);
            }
            if (item.getCreditAcct() != null && accountIds.contains(item.getCreditAcct())) {
                periodCreditMap.merge(item.getCreditAcct(),
                        nullSafe(item.getLocalAmount()).abs(), BigDecimal::add);
            }
        }

        // 3. Tính chất tài khoản (để tính số dư cuối kỳ)
        Map<Long, ErpAccountDTO> accountMap = loadAccountMap(cid, uid);

        // 4. Build result per accountId
        return accountIds.stream().distinct().map(accountId -> {
            OffsettingAccountHistory h = historyMap.get(accountId);
            BigDecimal openingDebit  = h != null ? nullSafe(h.getOpeningDebitBalance())  : BigDecimal.ZERO;
            BigDecimal openingCredit = h != null ? nullSafe(h.getOpeningCreditBalance()) : BigDecimal.ZERO;
            BigDecimal periodDebit   = periodDebitMap.getOrDefault(accountId, BigDecimal.ZERO);
            BigDecimal periodCredit  = periodCreditMap.getOrDefault(accountId, BigDecimal.ZERO);

            char nature = resolveNature(accountId, accountMap);
            BigDecimal[] closing = computeClosing(nature, openingDebit, openingCredit, periodDebit, periodCredit);

            return OffsettingAccountBalanceSummaryDTO.builder()
                    .accountId(accountId)
                    .openingDebitBalance(openingDebit)
                    .openingCreditBalance(openingCredit)
                    .periodDebitAmount(periodDebit)
                    .periodCreditAmount(periodCredit)
                    .closingDebitBalance(closing[0])
                    .closingCreditBalance(closing[1])
                    .build();
        }).collect(Collectors.toList());
    }

    // =========================================================================
    // Method 2 — theo khoảng kỳ kế toán
    // =========================================================================

    /**
     * Trả về số dư đầu kỳ / phát sinh tích lũy / cuối kỳ theo danh sách tài khoản
     * và danh sách kỳ kế toán {@code periodIds} (caller tự xác định các kỳ cần lấy).
     *
     * <ul>
     *   <li><b>Số dư đầu kỳ</b>: opening của kỳ sớm nhất trong {@code periodIds}.</li>
     *   <li><b>Phát sinh</b>: tổng cộng dồn {@code periodDebit/Credit} của tất cả kỳ trong danh sách.</li>
     *   <li><b>Số dư cuối kỳ</b>: closing của kỳ muộn nhất trong {@code periodIds} —
     *       đã được tính sẵn trong history, không cần tính lại.</li>
     * </ul>
     *
     * <p>Thứ tự kỳ đầu/cuối dựa theo vị trí của từng periodId trong {@code periodIds}
     * — caller phải truyền vào đúng thứ tự thời gian (vd: kết quả từ {@code getBetweenPeriod}).</p>
     *
     * @param cid        công ty
     * @param uid        người dùng
     * @param accountIds danh sách accountId cần truy vấn
     * @param periodIds  danh sách kỳ kế toán cần lấy, theo đúng thứ tự thời gian
     */
    public List<OffsettingAccountBalanceSummaryDTO> getBalanceByPeriodRange(
            Long cid, String uid, List<Long> accountIds,
            List<Long> periodIds) {

        List<OffsettingAccountHistory> allHistory = historyRepo
                .findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
                        cid, accountIds, periodIds, Constants.ENTITY_ACTIVE);

        Map<Long, List<OffsettingAccountHistory>> byAccount = allHistory.stream()
                .collect(Collectors.groupingBy(OffsettingAccountHistory::getAccountId));

        // Thứ tự kỳ đầu/cuối dựa theo vị trí trong periodIds (do caller truyền vào theo
        // đúng thứ tự thời gian, vd: từ getBetweenPeriod) — không suy luận từ giá trị periodId,
        // vì periodId là SnowflakeId nên độ lớn không đảm bảo phản ánh đúng thứ tự kỳ kế toán.
        Map<Long, Integer> periodOrderIndex = new HashMap<>();
        for (int i = 0; i < periodIds.size(); i++) {
            periodOrderIndex.putIfAbsent(periodIds.get(i), i);
        }

        return accountIds.stream().distinct().map(accountId -> {
            List<OffsettingAccountHistory> records = byAccount.getOrDefault(accountId, List.of());

            if (records.isEmpty()) {
                return OffsettingAccountBalanceSummaryDTO.builder()
                        .accountId(accountId)
                        .openingDebitBalance(BigDecimal.ZERO)
                        .openingCreditBalance(BigDecimal.ZERO)
                        .periodDebitAmount(BigDecimal.ZERO)
                        .periodCreditAmount(BigDecimal.ZERO)
                        .closingDebitBalance(BigDecimal.ZERO)
                        .closingCreditBalance(BigDecimal.ZERO)
                        .build();
            }

            // Sắp xếp theo vị trí trong periodIds (thứ tự thời gian thực do caller cung cấp)
            records.sort(Comparator.comparing(h -> periodOrderIndex.getOrDefault(h.getPeriodId(), Integer.MAX_VALUE)));
            OffsettingAccountHistory first = records.get(0);
            OffsettingAccountHistory last  = records.get(records.size() - 1);

            BigDecimal totalPeriodDebit  = records.stream()
                    .map(h -> nullSafe(h.getPeriodDebitAmount()))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalPeriodCredit = records.stream()
                    .map(h -> nullSafe(h.getPeriodCreditAmount()))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            return OffsettingAccountBalanceSummaryDTO.builder()
                    .accountId(accountId)
                    .openingDebitBalance(nullSafe(first.getOpeningDebitBalance()))
                    .openingCreditBalance(nullSafe(first.getOpeningCreditBalance()))
                    .periodDebitAmount(totalPeriodDebit)
                    .periodCreditAmount(totalPeriodCredit)
                    .closingDebitBalance(nullSafe(last.getClosingDebitBalance()))
                    .closingCreditBalance(nullSafe(last.getClosingCreditBalance()))
                    .build();
        }).collect(Collectors.toList());
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    /**
     * Tính số dư cuối kỳ.
     * Gộp cả 2 vế opening (thay vì chỉ đọc vế theo nature) rồi tính net = openingDebit -
     * openingCredit + periodDebit - periodCredit, sau đó đặt về đúng 1 cột theo dấu của net.
     * Nhờ đọc cả 2 vế opening, số dư đã đảo vế ở kỳ trước (tài khoản lưỡng tính) không bị mất
     * khi cộng dồn sang kỳ sau — khác với cách tính cũ chỉ đọc 1 vế theo nature.
     *
     * @return [closingDebit, closingCredit]
     */
    private BigDecimal[] computeClosing(char nature,
                                        BigDecimal openingDebit,
                                        BigDecimal openingCredit,
                                        BigDecimal periodDebit,
                                        BigDecimal periodCredit) {

        openingDebit = nullSafe(openingDebit);
        openingCredit = nullSafe(openingCredit);
        periodDebit = nullSafe(periodDebit);
        periodCredit = nullSafe(periodCredit);

        boolean debitNature = switch (nature) {
            case '1', '2', '6', '8' -> true;
            case '3', '4', '5', '7' -> false;
            default -> true;
        };

        // Tính số dư thuần
        BigDecimal balance = debitNature
                ? openingDebit.subtract(openingCredit)
                  .add(periodDebit)
                  .subtract(periodCredit)
                : openingCredit.subtract(openingDebit)
                  .add(periodCredit)
                  .subtract(periodDebit);

        BigDecimal closingDebit;
        BigDecimal closingCredit;

        if (balance.signum() >= 0) {
            if (debitNature) {
                // Nhóm Nợ -> dư Nợ
                closingDebit = balance;
                closingCredit = BigDecimal.ZERO;
            } else {
                // Nhóm Có -> dư Có
                closingDebit = BigDecimal.ZERO;
                closingCredit = balance;
            }
        } else {
            if (debitNature) {
                // Nhóm Nợ nhưng bị âm -> chuyển sang dư Có
                closingDebit = BigDecimal.ZERO;
                closingCredit = balance.abs();
            } else {
                // Nhóm Có nhưng bị âm -> chuyển sang dư Nợ
                closingDebit = balance.abs();
                closingCredit = BigDecimal.ZERO;
            }
        }

        return new BigDecimal[]{closingDebit, closingCredit};
    }

    private char resolveNature(Long accountId, Map<Long, ErpAccountDTO> accountMap) {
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
            log.warn("[OffsettingHistoryQuery] Could not load accounts for cid={}: {}", cid, e.getMessage());
            return Collections.emptyMap();
        }
    }

    private BigDecimal nullSafe(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }
}
