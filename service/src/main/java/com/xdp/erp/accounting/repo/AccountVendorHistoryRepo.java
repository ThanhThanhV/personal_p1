package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AccountCustomerHistory;
import com.xdp.erp.accounting.model.AccountVendorHistory;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
public interface AccountVendorHistoryRepo extends BaseRepo<AccountVendorHistory, Long> {
    Optional<AccountVendorHistory> findByCompanyIdAndId(long cid, Long id);
    Optional<AccountVendorHistory> findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(Long cid, Long accountId, Long periodId, Long vendorId, Integer status);

    // Postgres transaction-scoped advisory lock: serializes concurrent create() calls for the same (cid, accountId, vendorId)
    // key, preventing the find-then-insert race that can create duplicate active history rows.
    @Query(value = "select pg_advisory_xact_lock(:lockKey)", nativeQuery = true)
    void acquireLock(@Param("lockKey") long lockKey);

    @Query(value = "select ah " +
            "from AccountVendorHistory ah " +
            "where ah.companyId =:companyId " +
            "and (ah.periodId in :periodIds or 0 in :periodIds) " +
            "and (ah.accountId in :accountIds or 0 in :accountIds) " +
            "and (ah.vendorId in :vendorIds or 0 in :vendorIds) " +
            "and ah.status = 1")
    List<AccountVendorHistory> listTrialBalance(@Param("companyId") Long cid
            ,@Param("periodIds") List<Long> periodIds
            ,@Param("accountIds") List<Long> accountIds
            ,@Param("vendorIds") List<Long> vendorIds
    );

    List<AccountVendorHistory> findByCompanyIdAndAccountIdInAndPeriodIdAndVendorIdInAndStatus(Long cid, List<Long> accountId, Long periodId, List<Long> vendorIds, Integer status);
    List<AccountVendorHistory> findByCompanyIdAndAccountIdInAndPeriodIdInAndVendorIdInAndStatus(Long cid, List<Long> accountId, List<Long> periodIds, List<Long> vendorIds, Integer status);

    // Used by rebuild/reconcile: fetches ALL active rows across ALL periods for the given account/vendor
    // scope (0 = wildcard/"all"), so orphaned rows left over from a corrected periodId are still found.
    @Query(value = "select ah from AccountVendorHistory ah " +
            "where ah.status = :status and ah.companyId = :cid " +
            "and (ah.accountId in :accountIds or 0 in :accountIds) " +
            "and (ah.vendorId in :vendorIds or 0 in :vendorIds)")
    List<AccountVendorHistory> findAllForReconcile(
            @Param("cid") Long cid,
            @Param("accountIds") List<Long> accountIds,
            @Param("vendorIds") List<Long> vendorIds,
            @Param("status") Integer status
    );
}
