package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.repo.AccountVendorHistoryRepo;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Objects;
import java.util.TreeSet;

@Service
public class AccountHistoryLockService {

    // pg_advisory_xact_lock is not tied to any particular table, so reusing this repo's
    // native query is fine for both vendor and customer keys.
    private final AccountVendorHistoryRepo repo;

    public AccountHistoryLockService(AccountVendorHistoryRepo repo) {
        this.repo = repo;
    }

    public long vendorKey(Long cid, Long accountId, Long vendorId) {
        return Objects.hash("account_vendor_history", cid, accountId, vendorId);
    }

    public long customerKey(Long cid, Long accountId, Long customerId) {
        return Objects.hash("account_customer_history", cid, accountId, customerId);
    }

    public long partnerCurrencyKey(Long cid, Integer partnerType, Long accountId, Long partnerId) {
        return Objects.hash("account_partner_currency_history", cid, partnerType, accountId, partnerId);
    }

    public long glKey(Long cid, Long accountId) {
        return Objects.hash("account_history", cid, accountId);
    }

    public long offsettingKey(Long cid, Long accountId) {
        return Objects.hash("offsetting_account_history", cid, accountId);
    }

    public void acquire(long key) {
        repo.acquireLock(key);
    }

    public void acquireAll(Collection<Long> keys) {
        new TreeSet<>(keys).forEach(repo::acquireLock);
    }
}
