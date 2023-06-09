//package com.xdp.erp.accounting.repo;
//
//import com.xdp.erp.accounting.model.AccountHistory;
//import com.xdp.erp.accounting.model.AccountHistoryBackdate;
//import com.xdp.lib.repo.BaseRepo;
//import org.springframework.data.jpa.repository.Query;
//import org.springframework.data.repository.query.Param;
//
//import java.util.List;
//import java.util.Optional;
//
//public interface AccountHistoryBackdateRepo extends BaseRepo<AccountHistoryBackdate, Long> {
//
//    Optional<AccountHistoryBackdate> findByCompanyIdAndId(long cid, Long id);
//
//    List<AccountHistoryBackdate> findByStatus(Integer status);
//
//    List<AccountHistoryBackdate> findByCompanyIdAndAccountIdInAndStatus(Long cid, List<Long> accountIds, Integer status);
//
//    List<AccountHistoryBackdate> findByCompanyIdAndPeriodIdAndAccountIdInAndStatus(Long cid, Long periodId, List<Long> accountIds, Integer status);
//
//    Optional<AccountHistoryBackdate> findByCompanyIdAndAccountIdAndPeriodIdAndStatus(Long cid, Long accountId, Long periodId, Integer status);
//
//}
