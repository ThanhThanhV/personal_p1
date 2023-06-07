package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.trialBalance.AccountTrialBalanceDTO;
import com.xdp.erp.accounting.dto.trialBalance.TrialBalanceDTO;
import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface AccountHistoryRepo extends BaseRepo<AccountHistory, Long> {
    Optional<AccountHistory> findByCompanyIdAndId(long cid, Long id);

    List<AccountHistory> findByCompanyIdAndIdIn(Long cid, List<Long> ids);

    Integer countByCompanyIdAndAccountIdAndStatusLessThanEqual(Long cid, Long accountId, Integer status);

    Optional<AccountHistory> findByCompanyIdAndAccountIdAndPeriodIdAndStatus(Long cid, Long accountId, Long periodId, Integer status);

    List<AccountHistory> findByCompanyIdAndPeriodIdAndStatus(Long cid, Long periodId, Integer status);

    List<AccountHistory> findByCompanyIdAndAccountIdInAndPeriodIdAndStatus(Long cid, List<Long> accountIds, Long periodId, Integer status);

    @Query(value = "select ah " +
            "from AccountHistory ah " +
            "where ah.companyId =:companyId " +
            "and ah.accountId = :accountId " +
            "and ah.sequence = " +
            "(select max(t1.sequence) from AccountHistory t1 where t1.accountId = : accountId ) " +
            "and ah.status = 1")
    Optional<AccountHistory> getAccountHistoryBySequence(@Param("companyId") Long cid,
                                                           @Param("accountId") Long accountId);


    @Query(value = "select ah " +
            "from AccountHistory ah " +
            "where ah.companyId =:companyId " +
            "and ah.periodId = :periodId " +
            "and (ah.accountId in :accountIds or 0 in :accountIds) " +
            "and ah.status = 1")
    List<AccountHistory> listAccountHistoryByPeriod(@Param("companyId") Long cid,
                                                       @Param("periodId") Long periodId,
                                                       @Param("accountIds") List<Long> accountIds);
    @Query(value = "select new com.xdp.erp.accounting.dto.trialBalance.AccountTrialBalanceDTO(ah.accountId, ah.debitAmount, " +
            "ah.creditAmount, ah.ptdDebitBalance, ah.ptdCreditBalance, ah.endBalance) from AccountHistory ah " +
            "where coalesce(:periodIds, null) is null or ah.periodId in (:periodIds) " +
            "and coalesce(:accountIds, null) is null or ah.accountId in (:accountIds) ")
    List<AccountTrialBalanceDTO> reportTrialBalance(List<Long> accountIds, List<Long> periodIds);

    @Query(value = "select ah from AccountHistory ah " +
            "where ah.periodId = :periodId " +
            "and (coalesce(:accountIds, null) is null or ah.accountId in (:accountIds))")
    List<AccountHistory> getAccountHistoryInRangeIdsAndPeriod(List<Long> accountIds, Long periodId);

    @Query(value = "select ah from AccountHistory ah " +
            "where (coalesce(:periodIds, null) is null or ah.periodId in (:periodIds)) " +
            "and (coalesce(:accountIds, null) is null or ah.accountId in (:accountIds))")
    List<AccountHistory> getAccountHistoryInRangeIdsAndPeriodIds(List<Long> accountIds, List<Long> periodIds);
}

