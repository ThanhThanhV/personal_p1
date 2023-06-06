package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AccountCustomerHistory;
import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
public interface AccountCustomerHistoryRepo extends BaseRepo<AccountCustomerHistory, Long>{
    Optional<AccountCustomerHistory> findByCompanyIdAndId(long cid, Long id);

    List<AccountCustomerHistory> findByCompanyIdAndIdIn(Long cid, List<Long> ids);

    Integer countByCompanyIdAndAccountIdAndStatusLessThanEqual(Long cid, Long accountId, Integer status);

    Optional<AccountCustomerHistory> findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(Long cid, Long accountId, Long periodId, Long customerId, Integer status);

    List<AccountCustomerHistory> findByCompanyIdAndPeriodIdAndStatus(Long cid, Long periodId, Integer status);

    List<AccountCustomerHistory> findByCompanyIdAndAccountIdInAndPeriodIdAndStatus(Long cid, List<Long> accountIds, Long periodId, Integer status);

    @Query(value = "select ah " +
            "from AccountCustomerHistory ah " +
            "where ah.companyId =:companyId " +
            "and ah.periodId = :periodId " +
            "and (ah.accountId in :accountIds or 0 in :accountIds) " +
            "and ah.status = 1")
    List<AccountHistory> listAccountCustomerHistoryByPeriod(@Param("companyId") Long cid,
                                                            @Param("periodId") Long periodId,
                                                            @Param("accountIds") List<Long> accountIds);
}
