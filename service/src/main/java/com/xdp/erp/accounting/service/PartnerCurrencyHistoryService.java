package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.HistoryReconcileResultDTO;
import com.xdp.erp.accounting.dto.PartnerCurrencyAmountDTO;
import com.xdp.erp.accounting.model.AccountPartnerCurrencyHistory;
import com.xdp.erp.accounting.repo.AccountPartnerCurrencyHistoryRepo;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.model.AccountPartnerCurrencyHistory.PARTNER_TYPE_VENDOR;

/**
 * Tính và đọc account_partner_currency_history (số dư công nợ theo kỳ + loại tiền).
 * <p>
 * Không cộng dồn từng chứng từ như AccountVendorHistoryService#create mà luôn TÍNH LẠI TỪ NGUỒN cho phạm vi
 * (tài khoản, đối tượng) bị ảnh hưởng — nên không bị "đứt chuỗi" số dư khi chứng từ kỳ trước được duyệt/hủy sau.
 * Được gọi:
 * <ul>
 *     <li>tự động sau khi transaction ghi history commit (PartnerCurrencyHistoryScheduler);</li>
 *     <li>khi chạy rebuild account_vendor_history/account_customer_history;</li>
 *     <li>thủ công qua API rebuild-currency-history (khởi tạo dữ liệu lần đầu).</li>
 * </ul>
 */
@Service
@Transactional
public class PartnerCurrencyHistoryService {

    static Logger LOGGER = LoggerFactory.getLogger(PartnerCurrencyHistoryService.class);

    private final AccountPartnerCurrencyHistoryRepo repo;
    private final ErpMdModuleService erpMdModuleService;
    private final AccountHistoryLockService accountHistoryLockService;

    public PartnerCurrencyHistoryService(AccountPartnerCurrencyHistoryRepo repo, ErpMdModuleService erpMdModuleService, AccountHistoryLockService accountHistoryLockService) {
        this.repo = repo;
        this.erpMdModuleService = erpMdModuleService;
        this.accountHistoryLockService = accountHistoryLockService;
    }

    /** Khóa số dư theo loại tiền: (đối tượng, tài khoản, loại tiền). currencyId có thể null. */
    public record BalanceKey(Long partnerId, Long accountId, Long currencyId) {
    }

    private record RowKey(Long accountId, Long partnerId, Long currencyId, Long periodId) {
    }

    private record ChainKey(Long accountId, Long partnerId, Long currencyId) {
    }

    /**
     * Rebuild toàn bộ (mọi kỳ) cho phạm vi tài khoản/đối tượng. accountIds rỗng = mọi tài khoản công nợ của loại
     * đối tượng; partnerIds rỗng = mọi đối tượng. dryRun = true chỉ đếm, không ghi DB.
     */
    public HistoryReconcileResultDTO rebuild(Long cid, String uid, Integer partnerType, List<Long> accountIds, List<Long> partnerIds, Boolean dryRun) {
        Integer reconType = partnerType == PARTNER_TYPE_VENDOR
                ? Constants.RECON_ACCOUNT_TYPE.vendor.v()
                : Constants.RECON_ACCOUNT_TYPE.customer.v();
        Set<Long> reconAccountIds = erpMdModuleService.listByReconAccountType(cid, uid, reconType)
                .stream().map(ErpAccountDTO::getId).collect(Collectors.toSet());
        List<Long> scopeAccountIds = (accountIds == null || accountIds.isEmpty())
                ? new ArrayList<>(reconAccountIds)
                : accountIds.stream().filter(reconAccountIds::contains).collect(Collectors.toList());
        return recompute(cid, uid, partnerType, scopeAccountIds, partnerIds, dryRun == null || dryRun);
    }

    /** Tính lại sau khi chứng từ thay đổi — chạy trong transaction MỚI (gọi từ afterCommit). */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void refresh(Long cid, String uid, Integer partnerType, Collection<Long> accountIds, Collection<Long> partnerIds) {
        recompute(cid, uid, partnerType, new ArrayList<>(accountIds), new ArrayList<>(partnerIds), false);
    }

    private HistoryReconcileResultDTO recompute(Long cid, String uid, Integer partnerType, List<Long> scopeAccountIds, List<Long> partnerIds, boolean dryRun) {
        HistoryReconcileResultDTO.HistoryReconcileResultDTOBuilder<?, ?> result = HistoryReconcileResultDTO.builder()
                .companyId(cid)
                .dryRun(dryRun)
                .changes(new ArrayList<>());
        if (scopeAccountIds.isEmpty()) {
            return result.groupsScanned(0).created(0).updated(0).deleted(0).unchanged(0).build();
        }
        List<Long> scopePartnerIds = (partnerIds == null || partnerIds.isEmpty()) ? List.of(0L) : partnerIds;

        if (!dryRun) {
            // Khóa theo tài khoản TRƯỚC khi đọc nguồn — 2 lần tính lại song song cùng tài khoản sẽ chạy tuần tự,
            // lần sau đọc được dữ liệu lần trước đã ghi. acquireAll sắp xếp key để tránh deadlock.
            accountHistoryLockService.acquireAll(scopeAccountIds.stream()
                    .map(accountId -> accountHistoryLockService.partnerCurrencyKey(cid, partnerType, accountId, 0L))
                    .collect(Collectors.toList()));
        }

        List<PartnerCurrencyAmountDTO> source = partnerType == PARTNER_TYPE_VENDOR
                ? repo.sumApByCurrency(cid, scopeAccountIds, scopePartnerIds)
                : repo.sumArByCurrency(cid, scopeAccountIds, scopePartnerIds);

        // [Nợ quy đổi, Có quy đổi, Nợ nguyên tệ, Có nguyên tệ] theo (tài khoản, đối tượng, loại tiền, kỳ)
        Map<RowKey, BigDecimal[]> amountMap = new HashMap<>();
        for (PartnerCurrencyAmountDTO item : source) {
            if (item.getPartnerId() == null || item.getPeriodId() == null) continue;
            RowKey key = new RowKey(item.getAccountId(), item.getPartnerId(), item.getCurrencyId(), item.getPeriodId());
            BigDecimal[] amounts = amountMap.computeIfAbsent(key, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            BigDecimal local = Optional.ofNullable(item.getLocalAmount()).orElse(BigDecimal.ZERO);
            BigDecimal transaction = Optional.ofNullable(item.getTransactionAmount()).orElse(BigDecimal.ZERO);
            if (Constants.TRANSACTION_RECORD_TYPE_DEBIT.equals(item.getRecordType())) {
                amounts[0] = amounts[0].add(local);
                amounts[2] = amounts[2].add(transaction);
            } else {
                amounts[1] = amounts[1].add(local);
                amounts[3] = amounts[3].add(transaction);
            }
        }

        Map<RowKey, AccountPartnerCurrencyHistory> existingMap = new HashMap<>();
        List<AccountPartnerCurrencyHistory> toDelete = new ArrayList<>();
        for (AccountPartnerCurrencyHistory row : repo.findAllForRebuild(cid, partnerType, scopeAccountIds, scopePartnerIds)) {
            RowKey key = new RowKey(row.getAccountId(), row.getPartnerId(), row.getCurrencyId(), row.getPeriodId());
            // Trùng khóa (không nên xảy ra) -> giữ 1 bản ghi, bỏ các bản còn lại
            if (existingMap.putIfAbsent(key, row) != null) toDelete.add(row);
        }

        Map<Long, Integer> periodOrder = buildPeriodOrder(erpMdModuleService.getAllPeriodDTO(cid, uid));
        Map<ChainKey, List<RowKey>> chains = amountMap.keySet().stream()
                .collect(Collectors.groupingBy(k -> new ChainKey(k.accountId(), k.partnerId(), k.currencyId())));

        List<AccountPartnerCurrencyHistory> toSave = new ArrayList<>();
        int created = 0, updated = 0, unchanged = 0;
        for (List<RowKey> keys : chains.values()) {
            keys.sort(Comparator.comparing(k -> periodOrder.getOrDefault(k.periodId(), Integer.MAX_VALUE)));
            BigDecimal open = BigDecimal.ZERO;
            BigDecimal openTransaction = BigDecimal.ZERO;
            for (RowKey key : keys) {
                BigDecimal[] amounts = amountMap.get(key);
                BigDecimal end = open.add(amounts[0]).add(amounts[1]);
                BigDecimal endTransaction = openTransaction.add(amounts[2]).add(amounts[3]);

                AccountPartnerCurrencyHistory entity = existingMap.remove(key);
                if (entity == null) {
                    created++;
                    entity = new AccountPartnerCurrencyHistory();
                    entity.setCompanyId(cid);
                    entity.setCreateBy(uid);
                    entity.setStatus(Constants.ENTITY_ACTIVE);
                    entity.setPartnerType(partnerType);
                    entity.setPartnerId(key.partnerId());
                    entity.setAccountId(key.accountId());
                    entity.setCurrencyId(key.currencyId());
                    entity.setPeriodId(key.periodId());
                } else if (sameAmounts(entity, open, amounts, end, openTransaction, endTransaction)) {
                    unchanged++;
                    open = end;
                    openTransaction = endTransaction;
                    continue;
                } else {
                    updated++;
                }
                entity.setOpenBalance(open);
                entity.setDebitAmount(amounts[0]);
                entity.setCreditAmount(amounts[1]);
                entity.setEndBalance(end);
                entity.setOpenTransactionBalance(openTransaction);
                entity.setTransactionDebitAmount(amounts[2]);
                entity.setTransactionCreditAmount(amounts[3]);
                entity.setEndTransactionBalance(endTransaction);
                entity.setUpdateBy(uid);
                toSave.add(entity);

                open = end;
                openTransaction = endTransaction;
            }
        }
        // Bản ghi không còn chứng từ nguồn (chứng từ bị hủy/xóa/đổi kỳ) -> soft-delete
        toDelete.addAll(existingMap.values());

        if (!dryRun) {
            for (AccountPartnerCurrencyHistory del : toDelete) {
                del.setStatus(Constants.ENTITY_INACTIVE);
                del.setUpdateBy(uid);
            }
            if (!toDelete.isEmpty()) repo.saveAll(toDelete);
            if (!toSave.isEmpty()) repo.saveAll(toSave);
        }

        return result
                .groupsScanned(amountMap.size() + toDelete.size())
                .created(created)
                .updated(updated)
                .deleted(toDelete.size())
                .unchanged(unchanged)
                .build();
    }

    /**
     * Số dư NET (Nợ dương, Có âm) tại ĐẦU kỳ chứa fromDate, theo (đối tượng, tài khoản, loại tiền):
     * [quy đổi, nguyên tệ]. Cùng cách chọn bản ghi với báo cáo gốc: có bản ghi của kỳ fromDate thì lấy số dư
     * đầu kỳ của nó, không thì lấy số dư cuối của kỳ gần nhất trước đó.
     * <p>
     * Chứng từ từ đầu kỳ tới trước fromDate (khi fromDate không phải ngày đầu kỳ) KHÔNG nằm trong số này — bên
     * gọi tự cộng thêm (xem getOpeningPeriodStart).
     */
    @Transactional(readOnly = true)
    public Map<BalanceKey, BigDecimal[]> getOpeningBalances(Long cid, String uid, Integer partnerType, Collection<Long> accountIds,
                                                           Collection<Long> partnerIds, Long currencyId, Instant fromDate) {
        Map<BalanceKey, BigDecimal[]> result = new HashMap<>();
        PeriodDTO fromPeriod = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);
        List<PeriodDTO> periods = new ArrayList<>(erpMdModuleService.getBeforePeriodByDate(cid, uid, fromDate));
        if (fromPeriod != null && fromPeriod.getId() != null && periods.stream().noneMatch(p -> p.getId().equals(fromPeriod.getId()))) {
            periods.add(fromPeriod);
        }
        if (periods.isEmpty() || accountIds.isEmpty()) return result;

        Map<Long, Integer> periodOrder = buildPeriodOrder(periods);
        Long fromPeriodId = fromPeriod != null ? fromPeriod.getId() : null;

        List<AccountPartnerCurrencyHistory> rows = repo.findForOpening(cid, partnerType, periodOrder.keySet(), accountIds,
                (partnerIds == null || partnerIds.isEmpty()) ? List.of(0L) : partnerIds, currencyId);

        Map<BalanceKey, AccountPartnerCurrencyHistory> chosen = new HashMap<>();
        for (AccountPartnerCurrencyHistory row : rows) {
            BalanceKey key = new BalanceKey(row.getPartnerId(), row.getAccountId(), row.getCurrencyId());
            AccountPartnerCurrencyHistory current = chosen.get(key);
            if (current == null || isBetterOpeningRow(row, current, fromPeriodId, periodOrder)) {
                chosen.put(key, row);
            }
        }
        chosen.forEach((key, row) -> {
            boolean isFromPeriod = row.getPeriodId().equals(fromPeriodId);
            BigDecimal local = isFromPeriod ? row.getOpenBalance() : row.getEndBalance();
            BigDecimal transaction = isFromPeriod ? row.getOpenTransactionBalance() : row.getEndTransactionBalance();
            result.put(key, new BigDecimal[]{
                    Optional.ofNullable(local).orElse(BigDecimal.ZERO),
                    Optional.ofNullable(transaction).orElse(BigDecimal.ZERO)});
        });
        return result;
    }

    /**
     * Ngày bắt đầu của kỳ chứa fromDate — số dư lấy từ getOpeningBalances tính tới thời điểm này; chứng từ trong
     * [kết quả, fromDate) cần cộng thêm. null = không có kỳ (không cần cộng thêm).
     */
    @Transactional(readOnly = true)
    public Instant getOpeningPeriodStart(Long cid, String uid, Instant fromDate) {
        PeriodDTO fromPeriod = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);
        if (fromPeriod == null || fromPeriod.getId() == null || fromPeriod.getStartDate() == null) return null;
        Instant start = fromPeriod.getStartDate();
        return start.isBefore(fromDate) ? start : null;
    }

    private static boolean isBetterOpeningRow(AccountPartnerCurrencyHistory candidate, AccountPartnerCurrencyHistory current,
                                              Long fromPeriodId, Map<Long, Integer> periodOrder) {
        if (candidate.getPeriodId().equals(fromPeriodId)) return true;
        if (current.getPeriodId().equals(fromPeriodId)) return false;
        return periodOrder.getOrDefault(candidate.getPeriodId(), -1) > periodOrder.getOrDefault(current.getPeriodId(), -1);
    }

    private static boolean sameAmounts(AccountPartnerCurrencyHistory e, BigDecimal open, BigDecimal[] amounts, BigDecimal end,
                                       BigDecimal openTransaction, BigDecimal endTransaction) {
        return eq(e.getOpenBalance(), open) && eq(e.getDebitAmount(), amounts[0]) && eq(e.getCreditAmount(), amounts[1])
                && eq(e.getEndBalance(), end) && eq(e.getOpenTransactionBalance(), openTransaction)
                && eq(e.getTransactionDebitAmount(), amounts[2]) && eq(e.getTransactionCreditAmount(), amounts[3])
                && eq(e.getEndTransactionBalance(), endTransaction);
    }

    private static boolean eq(BigDecimal a, BigDecimal b) {
        return a != null && b != null && a.compareTo(b) == 0;
    }

    private static Map<Long, Integer> buildPeriodOrder(List<PeriodDTO> periods) {
        List<PeriodDTO> sorted = new ArrayList<>(periods);
        sorted.sort(Comparator.comparing(PeriodDTO::getStartDate, Comparator.nullsFirst(Comparator.naturalOrder())));
        Map<Long, Integer> order = new HashMap<>();
        for (int i = 0; i < sorted.size(); i++) {
            order.put(sorted.get(i).getId(), i);
        }
        return order;
    }
}
