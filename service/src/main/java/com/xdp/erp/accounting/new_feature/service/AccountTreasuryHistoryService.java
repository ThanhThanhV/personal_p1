package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.dto.HistoryReconcileChangeDTO;
import com.xdp.erp.accounting.dto.HistoryReconcileResultDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryUpdateAccountHistoryDTO;
import com.xdp.erp.accounting.new_feature.model.AccountTreasuryHistory;
import com.xdp.erp.accounting.new_feature.model.TreasuryProfile;
import com.xdp.erp.accounting.new_feature.repo.AccountTreasuryHistoryRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryHeaderRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryProfileRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Duy trì số dư Nợ/Có theo kỳ kế toán của từng hồ sơ vay/tiền gửi (TreasuryProfile) trên tài khoản
 * tiền (accountType = 4), để báo cáo "Chi tiết thanh toán vay/tiền gửi" lấy Số dư đầu kỳ/cuối kỳ trực
 * tiếp từ đây thay vì cộng dồn lại toàn bộ treasury_header/treasury_details mỗi lần chạy — cùng pattern
 * với {@code AccountHistoryService}/{@code AccountVendorHistoryService} cho GL/AP.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AccountTreasuryHistoryService {

    private final AccountTreasuryHistoryRepo repo;
    private final TreasuryProfileRepo treasuryProfileRepo;
    private final TreasuryHeaderRepo treasuryHeaderRepo;
    private final ErpMdModuleService erpMdModuleService;

    /** vendorId/customerId đối tượng vay tương ứng - chỉ một trong hai khác null, không bao giờ cả hai. */
    public record PartnerRef(Long vendorId, Long customerId) {
    }

    /**
     * Xác định đối tượng vay của một hồ sơ vay/tiền gửi:
     * treasuryType = 0 (đi vay) -> đối tượng là bên cho vay (lenderId), là vendor;
     * treasuryType = 1 (cho vay) -> đối tượng là bên đi vay (borrowerId), là customer.
     * Mirror đúng logic đang dùng ở TreasuryForecastService khi set customerId/vendorId cho TreasuryTransaction.
     */
    public static PartnerRef resolvePartner(TreasuryProfile profile) {
        if (profile.getTreasuryType() != null && profile.getTreasuryType() == 1) {
            // cho vay -> đối tượng là bên đi vay (customer)
            return new PartnerRef(null, profile.getBorrowerId());
        }
        // đi vay (mặc định/treasuryType = 0) -> đối tượng là bên cho vay (vendor)
        return new PartnerRef(profile.getLenderId(), null);
    }

    private long lockKey(Long cid, Long treasuryProfileId, Long accountId) {
        return Objects.hash("account_treasury_history", cid, treasuryProfileId, accountId);
    }

    // =========================== Cập nhật tăng dần khi chứng từ được duyệt ===========================

    /**
     * Cộng dồn phát sinh của một tài khoản tiền vào kỳ chứa {@code postingDate}, rồi lan truyền số dư
     * sang các kỳ sau đã có sẵn dòng history (giống {@code AccountHistoryService.create()}). Gọi từ
     * {@code TreasuryHeaderService.finishRequest()} khi chứng từ được duyệt.
     *
     * @param debitDelta  phát sinh Nợ thêm vào kỳ này (>= 0)
     * @param creditDelta phát sinh Có thêm vào kỳ này (>= 0, KHÔNG âm - hàm tự quy ước dấu khi lưu)
     */
    public AccountTreasuryHistory upsert(Long cid, String uid, Long treasuryProfileId, Long accountId,
                                          Instant postingDate, BigDecimal debitDelta, BigDecimal creditDelta) {
        if (debitDelta == null) debitDelta = BigDecimal.ZERO;
        if (creditDelta == null) creditDelta = BigDecimal.ZERO;

        TreasuryProfile profile = treasuryProfileRepo.findByCompanyIdAndId(cid, treasuryProfileId)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_not_found));
        PartnerRef partner = resolvePartner(profile);

        PeriodDTO period = erpMdModuleService.getPeriodByDate(cid, uid, postingDate);
        if (period == null) {
            throw new BusinessException(Constants.ValidationCode.period_default_not_found);
        }

        // Serialize các upsert cùng (cid, treasuryProfileId, accountId) để tránh race tạo trùng dòng active
        // và tránh việc chain số dư các kỳ sau bị tính sai do chạy song song.
        repo.acquireLock(lockKey(cid, treasuryProfileId, accountId));

        AccountTreasuryHistory current = repo
                .findByCompanyIdAndTreasuryProfileIdAndAccountIdAndPeriodIdAndStatus(
                        cid, treasuryProfileId, accountId, period.getId(), Constants.ENTITY_ACTIVE)
                .orElse(null);

        if (current == null) {
            current = AccountTreasuryHistory.builder()
                    .companyId(cid)
                    .createBy(uid)
                    .updateBy(uid)
                    .status(Constants.ENTITY_ACTIVE)
                    .treasuryProfileId(treasuryProfileId)
                    .vendorId(partner.vendorId())
                    .customerId(partner.customerId())
                    .accountId(accountId)
                    .periodId(period.getId())
                    .build();

            AccountTreasuryHistory lastBefore = findNearestPriorRow(cid, uid, treasuryProfileId, accountId, period.getId());
            if (lastBefore == null) {
                current.setOpenDebitBalance(BigDecimal.ZERO);
                current.setOpenCreditBalance(BigDecimal.ZERO);
            } else if (lastBefore.getEndBalance().compareTo(BigDecimal.ZERO) > 0) {
                current.setOpenDebitBalance(lastBefore.getEndBalance());
                current.setOpenCreditBalance(BigDecimal.ZERO);
            } else if (lastBefore.getEndBalance().compareTo(BigDecimal.ZERO) < 0) {
                current.setOpenDebitBalance(BigDecimal.ZERO);
                current.setOpenCreditBalance(lastBefore.getEndBalance());
            } else {
                current.setOpenDebitBalance(BigDecimal.ZERO);
                current.setOpenCreditBalance(BigDecimal.ZERO);
            }
            current.setDebitAmount(debitDelta);
            current.setCreditAmount(creditDelta.negate());
        } else {
            current.setUpdateBy(uid);
            current.setDebitAmount(current.getDebitAmount().add(debitDelta));
            current.setCreditAmount(current.getCreditAmount().subtract(creditDelta));
            // đối tượng vay có thể đã được cập nhật trên hồ sơ sau khi dòng history đầu tiên được tạo
            current.setVendorId(partner.vendorId());
            current.setCustomerId(partner.customerId());
        }
        current.setEndBalance(current.getOpenDebitBalance().add(current.getOpenCreditBalance())
                .add(current.getDebitAmount()).add(current.getCreditAmount()));
        current = repo.save(current);

        cascadeForward(cid, uid, treasuryProfileId, accountId, period.getId(), current.getEndBalance());

        return current;
    }

    /** Dòng history gần nhất TRƯỚC periodId hiện tại (theo thứ tự kỳ thực tế, không phải theo id). */
    private AccountTreasuryHistory findNearestPriorRow(Long cid, String uid, Long treasuryProfileId, Long accountId, Long periodId) {
        Map<Long, Integer> periodOrder = buildPeriodOrder(erpMdModuleService.getAllPeriodDTO(cid, uid));
        Integer currentOrder = periodOrder.get(periodId);
        if (currentOrder == null) {
            return null;
        }
        List<AccountTreasuryHistory> all = repo.listByProfileAccountPeriod(
                cid, List.of(treasuryProfileId), List.of(accountId), List.of(0L));

        AccountTreasuryHistory nearest = null;
        int nearestOrder = -1;
        for (var row : all) {
            Integer order = periodOrder.get(row.getPeriodId());
            if (order == null || order >= currentOrder) continue;
            if (order > nearestOrder) {
                nearestOrder = order;
                nearest = row;
            }
        }
        return nearest;
    }

    /** Lan truyền endBalance vừa đổi sang các kỳ SAU đã có dòng history (dịch openDebit/openCreditBalance rồi cộng dồn lại). */
    private void cascadeForward(Long cid, String uid, Long treasuryProfileId, Long accountId, Long fromPeriodId, BigDecimal newEndBalance) {
        Map<Long, Integer> periodOrder = buildPeriodOrder(erpMdModuleService.getAllPeriodDTO(cid, uid));
        Integer fromOrder = periodOrder.get(fromPeriodId);
        if (fromOrder == null) return;

        List<AccountTreasuryHistory> laterRows = repo
                .listByProfileAccountPeriod(cid, List.of(treasuryProfileId), List.of(accountId), List.of(0L))
                .stream()
                .filter(r -> !r.getPeriodId().equals(fromPeriodId))
                .filter(r -> {
                    Integer order = periodOrder.get(r.getPeriodId());
                    return order != null && order > fromOrder;
                })
                .sorted(Comparator.comparing(r -> periodOrder.get(r.getPeriodId())))
                .collect(Collectors.toList());

        BigDecimal prevEndBalance = newEndBalance;
        for (var row : laterRows) {
            if (prevEndBalance.compareTo(BigDecimal.ZERO) > 0) {
                row.setOpenDebitBalance(prevEndBalance);
                row.setOpenCreditBalance(BigDecimal.ZERO);
            } else if (prevEndBalance.compareTo(BigDecimal.ZERO) < 0) {
                row.setOpenDebitBalance(BigDecimal.ZERO);
                row.setOpenCreditBalance(prevEndBalance);
            } else {
                row.setOpenDebitBalance(BigDecimal.ZERO);
                row.setOpenCreditBalance(BigDecimal.ZERO);
            }
            row.setEndBalance(row.getOpenDebitBalance().add(row.getOpenCreditBalance())
                    .add(row.getDebitAmount()).add(row.getCreditAmount()));
            row.setUpdateBy(uid);
            repo.save(row);
            prevEndBalance = row.getEndBalance();
        }
    }

    /**
     * Số dư đầu kỳ (đầu kỳ chứa {@code fromDate}) của một hồ sơ vay trên một tài khoản tiền, dùng cho
     * dòng "Số dư đầu kỳ" của báo cáo chi tiết thanh toán vay/tiền gửi.
     * <p>
     * Nếu kỳ chứa {@code fromDate} CHƯA có dòng history (kỳ đó không phát sinh giao dịch nào cho
     * (treasuryProfileId, accountId) này nên {@link #upsert} chưa từng chạy đúng kỳ đó), số dư không đổi
     * qua các kỳ trống -> lấy endBalance của dòng history GẦN NHẤT TRƯỚC ĐÓ (xem
     * {@link #findNearestPriorRow}) làm số dư đầu kỳ, thay vì trả về 0 sai. Mirror cách
     * ArTransHeaderService#trialBalanceDetailReportV2 fallback qua lineFromAccountCustomerOthersMap khi
     * không có đúng dòng AccountCustomerHistory tại kỳ báo cáo.
     *
     * @return {openDebitBalance, openCreditBalance} - (0, 0) nếu chưa từng có dòng history nào trước đó
     * (hồ sơ/TK này chưa từng phát sinh).
     */
    public BigDecimal[] getOpeningBalance(Long cid, String uid, Long treasuryProfileId, Long accountId, Instant fromDate) {
        PeriodDTO period = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);
        if (period == null) {
            return new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO};
        }

        AccountTreasuryHistory exact = repo.findByCompanyIdAndTreasuryProfileIdAndAccountIdAndPeriodIdAndStatus(
                        cid, treasuryProfileId, accountId, period.getId(), Constants.ENTITY_ACTIVE)
                .orElse(null);
        if (exact != null) {
            return new BigDecimal[]{exact.getOpenDebitBalance(), exact.getOpenCreditBalance()};
        }

        AccountTreasuryHistory nearestBefore = findNearestPriorRow(cid, uid, treasuryProfileId, accountId, period.getId());
        if (nearestBefore == null) {
            return new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO};
        }
        BigDecimal endBalance = nearestBefore.getEndBalance();
        if (endBalance.signum() > 0) {
            return new BigDecimal[]{endBalance, BigDecimal.ZERO};
        } else if (endBalance.signum() < 0) {
            return new BigDecimal[]{BigDecimal.ZERO, endBalance};
        }
        return new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO};
    }

    /**
     * Danh sách treasuryProfileId có ÍT NHẤT 1 dòng AccountTreasuryHistory (từng phát sinh số dư trên
     * các TK tiền cho trước) tính đến hết kỳ chứa {@code toDate}. Dùng để báo cáo chi tiết thanh toán
     * vay/tiền gửi vẫn hiển thị đúng Số dư đầu kỳ/cuối kỳ mang sang cho những hồ sơ KHÔNG có chứng từ nào
     * phát sinh trong kỳ báo cáo (kỳ "im lặng") khi không lọc treasuryProfileIds tường minh - nếu chỉ lấy
     * profileId từ các chứng từ trong kỳ (như TreasuryHeaderService#listPaymentDetailLines) thì các hồ sơ
     * này bị rơi rụng hoàn toàn khỏi báo cáo dù số dư của chúng vẫn khác 0. Mirror cách
     * ArTransHeaderService#trialBalanceDetailReportV2 dùng listAccCusHistoryBefore (accountCustomerHistoryRepo
     * .listTrialBalance với các kỳ trước/đến toDate) để xác định listCustomerIdsTemp.
     */
    public Set<Long> listProfileIdsWithHistoryUpTo(Long cid, String uid, List<Long> accountIds, Instant toDate) {
        PeriodDTO toPeriod = erpMdModuleService.getPeriodByDate(cid, uid, toDate);
        if (toPeriod == null) {
            return Collections.emptySet();
        }

        List<Long> periodIds = new ArrayList<>();
        periodIds.add(toPeriod.getId());
        for (PeriodDTO p : erpMdModuleService.getBeforePeriodByDate(cid, uid, toDate)) {
            periodIds.add(p.getId());
        }

        return repo.listByProfileAccountPeriod(cid, List.of(0L), accountIds, periodIds)
                .stream()
                .map(AccountTreasuryHistory::getTreasuryProfileId)
                .collect(Collectors.toSet());
    }

    private static Map<Long, Integer> buildPeriodOrder(List<PeriodDTO> periods) {
        List<PeriodDTO> sorted = new ArrayList<>(periods);
        sorted.sort(Comparator.comparing(PeriodDTO::getStartDate));
        Map<Long, Integer> order = new HashMap<>();
        for (int i = 0; i < sorted.size(); i++) {
            order.put(sorted.get(i).getId(), i);
        }
        return order;
    }

    // =========================================== Rebuild/reconcile ===========================================

    /**
     * Đối chiếu toàn diện AccountTreasuryHistory với treasury_header/treasury_details hiện tại (chỉ
     * chứng từ đã duyệt - transactionStage = approved). Quét TOÀN BỘ kỳ trong scope accountIds/
     * treasuryProfileIds (không chỉ các kỳ còn dòng nguồn tương ứng), nên phát hiện và dọn được cả các
     * dòng "mồ côi" còn sót lại do periodId cũ bị sai. Mirror
     * {@code AccountVendorHistoryService.rebuildAccountVendorHistory}.
     *
     * @param accountIds        empty/null = tất cả TK loại tiền (accountType = 4)
     * @param treasuryProfileIds empty/null = tất cả hồ sơ vay/tiền gửi
     * @param dryRun             true (mặc định) chỉ trả về preview, không ghi DB
     */
    public HistoryReconcileResultDTO rebuild(Long cid, String uid, List<Long> accountIds, List<Long> treasuryProfileIds, Boolean dryRun) {

        boolean isDryRun = dryRun == null || dryRun;

        List<Long> scopeAccountIds = orWildcard(accountIds);
        List<Long> scopeTreasuryProfileIds = orWildcard(treasuryProfileIds);

        List<ErpAccountDTO> cashAccounts = erpMdModuleService.listAccountIds(cid, uid, String.valueOf(Constants.ACCOUNT_TYPE_CASH));
        if (scopeAccountIds.get(0) == 0L) {
            scopeAccountIds = new ArrayList<>(cashAccounts.stream().map(ErpAccountDTO::getId).collect(Collectors.toList()));
            if (scopeAccountIds.isEmpty()) {
                scopeAccountIds.add(0L);
            }
        } else {
            Set<Long> cashIds = cashAccounts.stream().map(ErpAccountDTO::getId).collect(Collectors.toSet());
            scopeAccountIds.removeIf(id -> !cashIds.contains(id));
        }

        List<TreasuryUpdateAccountHistoryDTO> rawItems = treasuryHeaderRepo.listByTreasuryUpdateHistory(
                cid, scopeTreasuryProfileIds, Collections.singletonList(0L), scopeAccountIds);

        Map<TreasuryKey, BigDecimal[]> correctMap = new HashMap<>();
        for (TreasuryUpdateAccountHistoryDTO item : rawItems) {
            TreasuryKey key = new TreasuryKey(item.getAccountId(), item.getTreasuryProfileId(), item.getPeriodId());
            BigDecimal[] amounts = correctMap.computeIfAbsent(key, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            BigDecimal amount = item.getLocalAmount() == null ? BigDecimal.ZERO : item.getLocalAmount().abs();
            if (Constants.TRANSACTION_RECORD_TYPE_DEBIT.equals(item.getRecordType())) {
                amounts[0] = amounts[0].add(amount);
            } else {
                amounts[1] = amounts[1].add(amount);
            }
        }

        List<AccountTreasuryHistory> existingRows = repo.findAllForReconcile(cid, scopeAccountIds, scopeTreasuryProfileIds, Constants.ENTITY_ACTIVE);
        Map<TreasuryKey, AccountTreasuryHistory> existingMap = new HashMap<>();
        for (AccountTreasuryHistory row : existingRows) {
            existingMap.put(new TreasuryKey(row.getAccountId(), row.getTreasuryProfileId(), row.getPeriodId()), row);
        }

        Set<TreasuryKey> allKeys = new HashSet<>();
        allKeys.addAll(correctMap.keySet());
        allKeys.addAll(existingMap.keySet());

        // Nạp trước đối tượng vay (vendorId/customerId) cho mọi treasuryProfileId liên quan, để không
        // phải query lại từng dòng trong vòng lặp bên dưới.
        Set<Long> profileIds = allKeys.stream().map(TreasuryKey::treasuryProfileId).collect(Collectors.toSet());
        Map<Long, PartnerRef> partnerByProfileId = new HashMap<>();
        if (!profileIds.isEmpty()) {
            for (TreasuryProfile profile : treasuryProfileRepo.findAllById(profileIds)) {
                if (cid.equals(profile.getCompanyId())) {
                    partnerByProfileId.put(profile.getId(), resolvePartner(profile));
                }
            }
        }

        List<HistoryReconcileChangeDTO> changes = new ArrayList<>();
        List<AccountTreasuryHistory> toDelete = new ArrayList<>();
        Map<TreasuryAccountProfileKey, List<TreasuryChainRow>> survivorsByAccountProfile = new HashMap<>();
        int created = 0, updated = 0, deleted = 0, unchanged = 0;

        for (TreasuryKey key : allKeys) {
            BigDecimal[] correctAmounts = correctMap.get(key);
            AccountTreasuryHistory existing = existingMap.get(key);

            if (correctAmounts == null) {
                deleted++;
                changes.add(HistoryReconcileChangeDTO.builder()
                        .action("DELETE")
                        .accountId(key.accountId())
                        .subKeyId(key.treasuryProfileId())
                        .periodId(key.periodId())
                        .before(balanceMap(existing.getDebitAmount(), existing.getCreditAmount()))
                        .build());
                toDelete.add(existing);
                continue;
            }

            TreasuryChainRow row = new TreasuryChainRow();
            row.accountId = key.accountId();
            row.treasuryProfileId = key.treasuryProfileId();
            row.periodId = key.periodId();
            row.debit = correctAmounts[0];
            row.credit = correctAmounts[1].negate();
            row.entity = existing;

            if (existing == null) {
                created++;
                changes.add(HistoryReconcileChangeDTO.builder()
                        .action("CREATE")
                        .accountId(key.accountId())
                        .subKeyId(key.treasuryProfileId())
                        .periodId(key.periodId())
                        .after(balanceMap(row.debit, row.credit))
                        .build());
            } else if (existing.getDebitAmount().compareTo(row.debit) != 0 || existing.getCreditAmount().compareTo(row.credit) != 0) {
                updated++;
                changes.add(HistoryReconcileChangeDTO.builder()
                        .action("UPDATE")
                        .accountId(key.accountId())
                        .subKeyId(key.treasuryProfileId())
                        .periodId(key.periodId())
                        .before(balanceMap(existing.getDebitAmount(), existing.getCreditAmount()))
                        .after(balanceMap(row.debit, row.credit))
                        .build());
            } else {
                unchanged++;
            }

            survivorsByAccountProfile.computeIfAbsent(new TreasuryAccountProfileKey(key.accountId(), key.treasuryProfileId()), k -> new ArrayList<>()).add(row);
        }

        if (!survivorsByAccountProfile.isEmpty()) {
            Map<Long, Integer> periodOrder = buildPeriodOrder(erpMdModuleService.getAllPeriodDTO(cid, uid));
            for (List<TreasuryChainRow> rows : survivorsByAccountProfile.values()) {
                rows.sort(Comparator.comparing(r -> periodOrder.getOrDefault(r.periodId, Integer.MAX_VALUE)));
                TreasuryChainRow prev = null;
                for (TreasuryChainRow row : rows) {
                    if (prev == null || prev.endBalance.compareTo(BigDecimal.ZERO) == 0) {
                        row.openDebit = BigDecimal.ZERO;
                        row.openCredit = BigDecimal.ZERO;
                    } else if (prev.endBalance.compareTo(BigDecimal.ZERO) > 0) {
                        row.openDebit = prev.endBalance;
                        row.openCredit = BigDecimal.ZERO;
                    } else {
                        row.openCredit = prev.endBalance;
                        row.openDebit = BigDecimal.ZERO;
                    }
                    row.endBalance = row.openDebit.add(row.openCredit).add(row.debit).add(row.credit);
                    prev = row;
                }
            }
        }

        if (!isDryRun) {
            // Serialize against concurrent upsert()/rebuild() calls trên cùng (accountId, treasuryProfileId)
            // theo thứ tự cố định (tăng dần) để không deadlock với 1 rebuild/upsert khác chạy song song.
            survivorsByAccountProfile.keySet().stream()
                    .sorted(Comparator.comparing(TreasuryAccountProfileKey::accountId, Comparator.nullsFirst(Comparator.naturalOrder()))
                            .thenComparing(TreasuryAccountProfileKey::treasuryProfileId, Comparator.nullsFirst(Comparator.naturalOrder())))
                    .forEach(k -> repo.acquireLock(lockKey(cid, k.treasuryProfileId(), k.accountId())));
            toDelete.forEach(d -> repo.acquireLock(lockKey(cid, d.getTreasuryProfileId(), d.getAccountId())));

            for (AccountTreasuryHistory del : toDelete) {
                del.setStatus(Constants.ENTITY_INACTIVE);
                del.setUpdateBy(uid);
            }
            if (!toDelete.isEmpty()) repo.saveAll(toDelete);

            List<AccountTreasuryHistory> toSave = new ArrayList<>();
            for (List<TreasuryChainRow> rows : survivorsByAccountProfile.values()) {
                for (TreasuryChainRow row : rows) {
                    AccountTreasuryHistory entity = row.entity;
                    PartnerRef partner = partnerByProfileId.get(row.treasuryProfileId);
                    if (entity == null) {
                        entity = new AccountTreasuryHistory();
                        entity.setCompanyId(cid);
                        entity.setCreateBy(uid);
                        entity.setAccountId(row.accountId);
                        entity.setTreasuryProfileId(row.treasuryProfileId);
                        entity.setPeriodId(row.periodId);
                        entity.setStatus(Constants.ENTITY_ACTIVE);
                    }
                    entity.setDebitAmount(row.debit);
                    entity.setCreditAmount(row.credit);
                    entity.setOpenDebitBalance(row.openDebit);
                    entity.setOpenCreditBalance(row.openCredit);
                    entity.setEndBalance(row.endBalance);
                    entity.setUpdateBy(uid);
                    if (partner != null) {
                        entity.setVendorId(partner.vendorId());
                        entity.setCustomerId(partner.customerId());
                    }
                    toSave.add(entity);
                }
            }
            if (!toSave.isEmpty()) repo.saveAll(toSave);
        }

        return HistoryReconcileResultDTO.builder()
                .companyId(cid)
                .dryRun(isDryRun)
                .groupsScanned(allKeys.size())
                .created(created)
                .updated(updated)
                .deleted(deleted)
                .unchanged(unchanged)
                .changes(changes)
                .build();
    }

    /** Null-safe composite key — never parsed back from a string, so a null id can't blow up. */
    private record TreasuryKey(Long accountId, Long treasuryProfileId, Long periodId) {
    }

    private record TreasuryAccountProfileKey(Long accountId, Long treasuryProfileId) {
    }

    private static class TreasuryChainRow {
        Long accountId;
        Long treasuryProfileId;
        Long periodId;
        BigDecimal debit;
        BigDecimal credit;
        BigDecimal openDebit = BigDecimal.ZERO;
        BigDecimal openCredit = BigDecimal.ZERO;
        BigDecimal endBalance = BigDecimal.ZERO;
        AccountTreasuryHistory entity;
    }

    private static Map<String, BigDecimal> balanceMap(BigDecimal debit, BigDecimal credit) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        m.put("debitAmount", debit);
        m.put("creditAmount", credit);
        return m;
    }

    private static List<Long> orWildcard(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.singletonList(0L);
        }
        return ids;
    }
}
