package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AccountCustomerHistory;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Map;
import java.util.Optional;
public interface AccountCustomerHistoryRepo extends BaseRepo<AccountCustomerHistory, Long>{
    Optional<AccountCustomerHistory> findByCompanyIdAndId(long cid, Long id);
    Optional<AccountCustomerHistory> findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(Long cid, Long accountId, Long periodId, Long customerId, Integer status);

    // Postgres transaction-scoped advisory lock: serializes concurrent create() calls for the same (cid, accountId, customerId)
    // key, preventing the find-then-insert race that can create duplicate active history rows.
    @Query(value = "select pg_advisory_xact_lock(:lockKey)", nativeQuery = true)
    void acquireLock(@Param("lockKey") long lockKey);

    @Query(value = "select ah " +
            "from AccountCustomerHistory ah " +
            "where ah.companyId =:companyId " +
            "and (ah.periodId in :periodIds or 0 in :periodIds) " +
            "and (ah.accountId in :accountIds or 0 in :accountIds) " +
            "and (ah.customerId in :customerIds or 0 in :customerIds) " +
            "and ah.status = 1")
    List<AccountCustomerHistory> listTrialBalance(@Param("companyId") Long cid
                                         ,@Param("periodIds") List<Long> periodIds
                                         ,@Param("accountIds") List<Long> accountIds
                                         ,@Param("customerIds") List<Long> customerIds
    );

    /**
     * Projection nhẹ chỉ lấy 4 cột (accountId, customerId, periodId, endBalance) cho các kỳ trước fromPeriod,
     * tránh hydrate toàn bộ entity AccountCustomerHistory khi quét nhiều kỳ lịch sử.
     */
    @Query(value = "select ah.accountId, ah.customerId, ah.periodId, ah.endBalance " +
            "from AccountCustomerHistory ah " +
            "where ah.companyId = :companyId " +
            "and (ah.periodId in :periodIds or 0 in :periodIds) " +
            "and (ah.accountId in :accountIds or 0 in :accountIds) " +
            "and (ah.customerId in :customerIds or 0 in :customerIds) " +
            "and ah.status = 1")
    List<Object[]> listPastEndBalances(@Param("companyId") Long cid,
                                       @Param("periodIds") List<Long> periodIds,
                                       @Param("accountIds") List<Long> accountIds,
                                       @Param("customerIds") List<Long> customerIds);

    List<AccountCustomerHistory> findByCompanyIdAndAccountIdInAndPeriodIdAndCustomerIdInAndStatus(Long cid, List<Long> accountId, Long periodId, List<Long> customerIds, Integer status);
    List<AccountCustomerHistory> findByCompanyIdAndAccountIdInAndPeriodIdInAndCustomerIdInAndStatus(Long cid, List<Long> accountId, List<Long> periodIds, List<Long> customerIds, Integer status);

    // Used by rebuild/reconcile: fetches ALL active rows across ALL periods for the given account/customer
    // scope (0 = wildcard/"all"), so orphaned rows left over from a corrected periodId are still found.
    @Query(value = "select ah from AccountCustomerHistory ah " +
            "where ah.status = :status and ah.companyId = :cid " +
            "and (ah.accountId in :accountIds or 0 in :accountIds) " +
            "and (ah.customerId in :customerIds or 0 in :customerIds)")
    List<AccountCustomerHistory> findAllForReconcile(
            @Param("cid") Long cid,
            @Param("accountIds") List<Long> accountIds,
            @Param("customerIds") List<Long> customerIds,
            @Param("status") Integer status
    );

//    @Query(value = "select  * from erp_md_service.account tt  where tt.company_id=:cid ",nativeQuery = true)
//    List<Map<String,Object>> findAllAccountByCompanyId(@Param("cid") Long cid);

//    @Query(value = "select  * from erp_md_service.customer tt  where tt.company_id=:cid ",nativeQuery = true)
//    List<Map<String,Object>> findAllCustomerByCompanyId(@Param("cid") Long cid);
}
