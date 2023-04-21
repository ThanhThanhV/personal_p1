package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AccountHistoryRepo extends BaseRepo<AccountHistory, Long> {
    Optional<AccountHistory> findByCompanyIdAndId(long cid, Long id);

    List<AccountHistory> findByCompanyIdAndIdIn(Long cid, List<Long> ids);

    Integer countByCompanyIdAndAccountIdAndCompanyCodeIdAndStatusLessThanEqual(Long cid, Long accountId, Long companyCodeId, Integer status);

    Optional<AccountHistory> findByCompanyIdAndAccountIdAndCompanyCodeIdAndPeriodIdAndStatus(Long cid, Long accountId, Long companyCodeId, Long periodId, Integer status);

    List<AccountHistory> findByCompanyIdAndCompanyCodeIdAndPeriodIdAndStatus(Long cid, Long companyCodeId, Long periodId, Integer status);

    List<AccountHistory> findByCompanyIdAndAccountIdInAndCompanyCodeIdAndPeriodIdAndStatus(Long cid, List<Long> accountIds, Long companyCodeId, Long periodId, Integer status);

    @Query(value = "select ah " +
            "from AccountHistory ah " +
            "where ah.companyId =:companyId " +
            "and ah.companyCodeId = :companyCodeId " +
            "and ah.accountId = :accountId " +
            "and ah.sequence = " +
            "(select max(t1.sequence) from AccountHistory t1 where t1.companyId = : companyCodeId and t1.accountId = : accountId ) " +
            "and ah.status = 1")
    Optional<AccountHistory> getAccountHistoryBySequence(@Param("companyId") Long cid,
                                                           @Param("companyCodeId") Long companyCodeId,
                                                           @Param("accountId") Long accountId);


    @Query(value = "select ah " +
            "from AccountHistory ah " +
            "where ah.companyId =:companyId " +
            "and ah.companyCodeId = :companyCodeId " +
            "and ah.periodId = :periodId " +
            "and (ah.accountId in :accountIds or 0 in :accountIds) " +
            "and ah.status = 1")
    List<AccountHistory> listAccountHistoryByPeriod(@Param("companyId") Long cid,
                                                       @Param("companyCodeId") Long companyCodeId,
                                                       @Param("periodId") Long periodId,
                                                       @Param("accountIds") List<Long> accountIds);
}

