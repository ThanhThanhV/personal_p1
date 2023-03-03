package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AccountHistoryRepo extends BaseRepo<AccountHistory, Long> {
    Optional<AccountHistory> findByCompanyIdAndId(long cid, Long id);

    Optional<AccountHistory> findByCompanyIdAndAccountIdAndOrganizationIdAndPeriodIdAndStatus(Long cid, Long accountId, Long organizationId, Long periodId, Integer status);

    List<AccountHistory> findByCompanyIdAndOrganizationIdAndPeriodIdAndStatus(Long cid, Long organizationId, Long periodId, Integer status);

    List<AccountHistory> findByCompanyIdAndAccountIdInAndOrganizationIdAndPeriodIdAndStatus(Long cid, List<Long> accountIds, Long organizationId, Long periodId, Integer status);

    @Query(value = "select max(ah.createDate) " +
            "from AccountHistory ah " +
            "where ah.companyId =:companyId " +
            "and ah.organizationId = :organizationId " +
            "and ah.accountId = :accountId " +
            "and ah.status = 1")
    Optional<AccountHistory> getAccountHistoryByCreateDate(@Param("companyId") Long cid,
                                                           @Param("organizationId") Long organizationId,
                                                           @Param("accountId") Long accountId);

    @Query(value = "select ah " +
            "from AccountHistory ah " +
            "where ah.companyId =:companyId " +
            "and ah.organizationId = :organizationId " +
            "and ah.periodId = :periodId " +
            "and (ah.accountId in :accountIds or 0 in :accountIds) " +
            "and ah.status = 1")
    List<AccountHistory> listAccountHistoryByPeriod(@Param("companyId") Long cid,
                                                       @Param("organizationId") Long organizationId,
                                                       @Param("periodId") Long periodId,
                                                       @Param("accountIds") List<Long> accountIds);
}

