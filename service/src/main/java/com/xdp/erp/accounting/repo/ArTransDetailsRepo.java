package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface ArTransDetailsRepo extends BaseRepo<ArTransDetails, Long> {

    Optional<ArTransDetails> findByCompanyIdAndId(long cid, Long id);
    Optional<ArTransDetails> findByCompanyIdAndArTransHeaderIdAndIndexItemAndStatus(Long cid, Long id, Integer index, Integer status);
    List<ArTransDetails> findByCompanyIdAndIdIn(long cid, Set<Long> ids);
    List<ArTransDetails> findByCompanyIdAndAccountIdInAndClearingStatus(long cid, List<Long> accountIds, Integer clearingStatus);
    List<ArTransDetails> findByCompanyIdAndAccountIdAndArTransHeaderIdAndClearingStatus(long cid, Long accountId, Long arTransHeaderId, Integer clearingStatus);
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdAndStatus(Long cid, Long arTransHeaderId, Integer status);
    List<ArTransDetails> findAllByCompanyIdAndCustomerIdInAndAccountIdInAndStatus(
            Long cid, HashSet<Long> customerIds, HashSet<Long> accountIds, Integer status);
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdAndAccountIdInAndStatus(Long cid, Long arTransId, List<Long> accountIds, Integer status);
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdInAndAccountIdInAndStatus(Long cid, List<Long> arTransId, List<Long> accountIds, Integer status);
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdAndAccountIdInAndStatusAndClearingStatus(Long cid, Long arTransId, List<Long> accountIds, Integer status, Integer clearingStatus);
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdAndAccountIdInAndStatusAndBlockStatus(Long cid, Long arTransId, List<Long> accountIds, Integer status, Integer blockStatus);
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdAndAccountIdInAndStatusAndBlockStatusAndClearingStatusAndCustomerId
            (Long cid
            , Long arTransId
            , List<Long> accountIds
            , Integer status
            ,Integer blockStatus
            , Integer clearingStatus
            , Long customerId
            );

    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdAndCustomerId
            (Long cid
            , Long arTransId
            , Long customerId
            );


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

    @Query(value = "select t1" +
            " from ArTransDetails t1 " +
            " where (t1.companyId = :companyId)" +
            " and t1.status = 1 " +
            " and t1.arTransHeaderId = :arTransHeaderId " +
            " and t1.id not in :inactiveIds "
    )
    List<ArTransDetails> getInactiveArdetails(
            @Param("companyId") Long companyId,
            @Param("arTransHeaderId") Long arTransHeaderId,
            @Param("inactiveIds") ArrayList<Long> inactiveIds
    );

    @Query(value = "select atd from ArTransDetails atd where atd.companyId = :cid and atd.status = 1 and atd.id in :referenceItemIds")
    List<ArTransDetails> findArTransDetailByIds(Long cid, Set<Long> referenceItemIds);
}