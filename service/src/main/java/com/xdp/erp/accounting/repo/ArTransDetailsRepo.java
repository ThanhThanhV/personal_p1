package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface ArTransDetailsRepo extends BaseRepo<ArTransDetails, Long> {

    Optional<ArTransDetails> findByCompanyIdAndId(long cid, Long id);
    List<ArTransDetails> findByCompanyIdAndIdIn(long cid, Set<Long> ids);
    List<ArTransDetails> findByCompanyIdAndAccountIdInAndClearingStatus(long cid, List<Long> accountIds, Integer clearingStatus);
    List<ArTransDetails> findByCompanyIdAndAccountIdAndArTransHeaderIdAndClearingStatus(long cid, Long accountId, Long arTransHeaderId, Integer clearingStatus);
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdAndStatus(Long cid, Long arTransHeaderId, Integer status);
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdAndAccountIdInAndStatus(Long cid, Long arTransId, List<Long> accountIds, Integer status);
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdAndAccountIdInAndStatusAndClearingStatus(Long cid, Long arTransId, List<Long> accountIds, Integer status, Integer clearingStatus);
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdAndAccountIdInAndStatusAndBlockStatus(Long cid, Long arTransId, List<Long> accountIds, Integer status, Integer blockStatus);
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdAndAccountIdInAndStatusAndBlockStatusAndClearingStatus(Long cid, Long arTransId, List<Long> accountIds, Integer status,Integer blockStatus, Integer clearingStatus);


    @Query(value = "select a " +
            " from ArTransDetails a " +
            " where (a.companyId = :companyId) " +
            " and (a.status = :status or -1 = :status) "
    )
    List<ArTransDetails> getAll(
            @Param("companyId") Long cid
            ,@Param("status") Integer status);

    @Query(value = "select a " +
            " from ArTransDetails a " +
            " where (a.companyId = :companyId) " +
            " and (a.clearingStatus = :clearingStatus or -1 = :clearingStatus) "
    )
    List<ArTransDetails> listByClearingStatus(
            @Param("companyId") Long cid
            ,@Param("clearingStatus") Integer clearingStatus);

    @Query(value = "select a " +
            " from ArTransDetails a " +
            " where a.status = 1 and a.companyId = :cid " +
            " and a.customerId = :customerId")
    List<ArTransDetails> findAllByCidAndCustomerId(Long cid, Long customerId);
}