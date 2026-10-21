package com.xdp.erp.accounting.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.*;

/**
 * Gom các (tài khoản, đối tượng) bị ảnh hưởng trong transaction hiện tại — mỗi lần AccountVendorHistoryService/
 * AccountCustomerHistoryService ghi history — rồi tính lại account_partner_currency_history SAU KHI transaction
 * commit (lúc đó trạng thái chứng từ đã chốt: duyệt/hủy/điều chỉnh).
 * <p>
 * Lỗi khi tính lại chỉ ghi log, không làm hỏng nghiệp vụ duyệt chứng từ; dữ liệu luôn sửa được bằng API
 * rebuild-currency-history.
 */
@Component
public class PartnerCurrencyHistoryScheduler {

    static Logger LOGGER = LoggerFactory.getLogger(PartnerCurrencyHistoryScheduler.class);

    private static final Object RESOURCE_KEY = PartnerCurrencyHistoryScheduler.class.getName() + ".pending";

    private final PartnerCurrencyHistoryService partnerCurrencyHistoryService;

    public PartnerCurrencyHistoryScheduler(PartnerCurrencyHistoryService partnerCurrencyHistoryService) {
        this.partnerCurrencyHistoryService = partnerCurrencyHistoryService;
    }

    private record PendingKey(Long cid, Integer partnerType) {
    }

    private static class Pending {
        String uid;
        final Map<PendingKey, Set<Long>> accountIds = new LinkedHashMap<>();
        final Map<PendingKey, Set<Long>> partnerIds = new LinkedHashMap<>();
    }

    public void scheduleRefresh(Long cid, String uid, Integer partnerType, Long accountId, Long partnerId) {
        if (cid == null || accountId == null || partnerId == null) return;

        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            safeRefresh(cid, uid, partnerType, Set.of(accountId), Set.of(partnerId));
            return;
        }

        Pending pending = (Pending) TransactionSynchronizationManager.getResource(RESOURCE_KEY);
        if (pending == null) {
            Pending created = new Pending();
            created.uid = uid;
            TransactionSynchronizationManager.bindResource(RESOURCE_KEY, created);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    created.accountIds.forEach((key, accounts) ->
                            safeRefresh(key.cid(), created.uid, key.partnerType(), accounts, created.partnerIds.get(key)));
                }

                @Override
                public void afterCompletion(int status) {
                    TransactionSynchronizationManager.unbindResourceIfPossible(RESOURCE_KEY);
                }
            });
            pending = created;
        }
        PendingKey key = new PendingKey(cid, partnerType);
        pending.accountIds.computeIfAbsent(key, k -> new LinkedHashSet<>()).add(accountId);
        pending.partnerIds.computeIfAbsent(key, k -> new LinkedHashSet<>()).add(partnerId);
    }

    private void safeRefresh(Long cid, String uid, Integer partnerType, Collection<Long> accountIds, Collection<Long> partnerIds) {
        try {
            partnerCurrencyHistoryService.refresh(cid, uid, partnerType, accountIds, partnerIds);
        } catch (Exception e) {
            LOGGER.error("Refresh account_partner_currency_history failed cid={} partnerType={} accountIds={} partnerIds={}: {}",
                    cid, partnerType, accountIds, partnerIds, e.getMessage(), e);
        }
    }
}
