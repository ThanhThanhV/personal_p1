package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AccountCustomerHistory;
import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface AccountHistoryRepo extends BaseRepo<AccountHistory, Long> {
    Optional<AccountHistory> findByCompanyIdAndId(long cid, Long id);

    Optional<AccountHistory> findByCompanyIdAndAccountIdAndPeriodIdAndStatus(Long cid, Long accountId, Long periodId, Integer status);

    List<AccountHistory> findByCompanyIdAndAccountIdInAndPeriodIdAndStatus(Long cid, List<Long> accountIds, Long periodId, Integer status);

    @Query(value = "select ah from AccountHistory ah " +
            "where ah.status = 1 and ah.companyId = :cid and ah.periodId in (:periodIds) " +
            "and ah.accountId in (:accountIds)")
    List<AccountHistory> getAccountHistoryInRangeIdsAndPeriodIds(
            @Param("cid") Long cid,
            @Param("accountIds") List<Long> accountIds,
            @Param("periodIds")  List<Long> periodIds
    );

    @Query(value = "select ah from AccountHistory ah " +
            "where ah.status = 1 and ah.companyId = :cid and ah.periodId = :periodId " +
            "and ah.accountId = :accountId")
    AccountHistory getAccountHistoryByIdAndPeriodId(
            @Param("cid")  Long cid,
            @Param("accountId")  Long accountId,
            @Param("periodId")  Long periodId
    );

    @Query(value = "SELECT ah " +
            "   FROM AccountHistory ah " +
            "   WHERE ah.status = 1 " +
            "       AND ah.companyId = :cid " +
            "       AND ah.periodId = :periodId " +
            "       AND (ah.accountId IN (:accountIds)) ")
    Optional<List<AccountHistory>> getDataByIdsAndPeriodId(
            @Param("cid") Long cid,
            @Param("accountIds") Set<Long> accountIds,
            @Param("periodId") Long periodId
    );

    Optional<List<AccountHistory>> findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
            Long cid, Set<Long> accountIds, Set<Long> periodIds, Integer status
    );

    List<AccountHistory> findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(Long cid, List<Long> accountId, List<Long> periodIds, Integer status);

    List<AccountHistory> findByCompanyIdAndAccountIdAndPeriodIdInAndStatus(Long cid, Long accountId, List<Long> periodIds, Integer status);
}

