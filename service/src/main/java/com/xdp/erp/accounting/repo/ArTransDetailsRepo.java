package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.*; 
import java.time.*;
import java.util.*;

public interface ArTransDetailsRepo extends BaseRepo<ArTransDetails, Long> {
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdAndStatus(Long cid, Long apTransHeaderId, Integer status);
    Optional<ArTransDetails> findByCompanyIdAndId(long cid, Long id);
    Optional<ArTransDetails> findByCompanyIdAndIdAndReferenceItemIdNot(long cid, Long id, Long referenceItemIdNot);
    Optional<ArTransDetails> findByCompanyIdAndArTransHeaderIdAndIndexItemAndStatus(Long cid, Long id, Integer index, Integer status);
    List<ArTransDetails> findByCompanyIdAndIdIn(long cid, Set<Long> ids);
    List<ArTransDetails> findByCompanyIdAndAccountIdInAndClearingStatus(long cid, List<Long> accountIds, Integer clearingStatus);
    List<ArTransDetails> findByCompanyIdAndAccountIdAndArTransHeaderIdAndClearingStatus(long cid, Long accountId, Long arTransHeaderId, Integer clearingStatus);
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(Long cid, Long arTransHeaderId, Integer status);
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdOrderByDescriptionAscRecordTypeAsc(Long cid, Long arTransHeaderId);
    List<ArTransDetails> findAllByCompanyIdAndCustomerIdInAndAccountIdInAndStatus(
            Long cid, HashSet<Long> customerIds, HashSet<Long> accountIds, Integer status);
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdAndAccountIdInAndStatus(Long cid, Long arTransId, List<Long> accountIds, Integer status);
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdInAndAccountIdInAndStatus(Long cid, List<Long> arTransId, List<Long> accountIds, Integer status);
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdAndAccountIdInAndStatusAndBlockStatusAndClearingStatusAndCustomerId
            (Long cid
            , Long arTransId
            , List<Long> accountIds
            , Integer status
            , Integer blockStatus
            , Integer clearingStatus
            , Long customerId
            );

    // Batched variant of findAllByCompanyIdAndArTransHeaderIdAndAccountIdInAndStatusAndBlockStatusAndClearingStatusAndCustomerId:
    // fetches details for many headers in a single query instead of one query per header.
    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdInAndAccountIdInAndStatusAndBlockStatusAndClearingStatus
            (Long cid
            , List<Long> arTransHeaderIds
            , List<Long> accountIds
            , Integer status
            , Integer blockStatus
            , Integer clearingStatus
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
    List<ArTransDetails> findArTransDetailByIds(
            @Param("cid") Long cid,
            @Param("referenceItemIds") Set<Long> referenceItemIds
    );

    List<ArTransDetails> findAllByCompanyIdAndArTransHeaderIdInAndStatus(Long cid, List<Long> transHeaderId, Integer status);

    List<ArTransDetails> findAllByCompanyIdAndStatusAndTaxId(Long cid, Integer status, Long taxId);

    @Query(value = "select count(*) " +
            "from ArTransDetails t1 " +
            "where t1.companyId = :cid " +
            "and t1.accountId = :accountId"
    )
    Long countByAccountId(@Param("cid")Long cid, @Param("accountId")Long accountId);

    @Query("select ad from ArTransDetails ad " +
            "inner join ArTransHeader ar on " +
            "ad.arTransHeaderId = ar.id where " +
            "ar.companyId = :cid and " +
            "ar.status = :status and " +
            "ar.transactionTypeId = :transactionId and " +
            "ad.accountId in :accountIds")
    List<ArTransDetails> getByAccountIdAndTransactionId(
            @Param("cid") Long cid,
            @Param("status") Integer status,
            @Param("accountIds") List<Long> accountIds,
            @Param("transactionId") Long transactionId);

    List<ArTransDetails> findAllByCompanyIdAndIdInAndStatus(Long cid, List<Long> ids, Integer status);


    @Query("select ap from ArTransDetails ap " +
            "inner join ArTransHeader ah on " +
            "ap.arTransHeaderId = ah.id where " +
            "ap.companyId = :cid and " +
            "ah.status = 1 and " +
            "ah.transStage = 3 and function('date', ah.docDate) in :docDate and " +
            "ap.accountId in :accountIds")
    List<ArTransDetails> getByReport(
            @Param("cid") Long cid,
            @Param("accountIds") List<Long> accountIds,
            @Param("docDate") List<Instant> docDate);
    @Query("select ad from ArTransDetails ad inner join ArTransHeader a on " +
            "a.id = ad.arTransHeaderId where a.companyId = :cid and " +
            "ad.companyId = :cid and " +
            "ad.status = 1 and a.status = 1 and " +
            "ad.clearingStatus = :clearingStatus and " +
            "ad.accountId in :accountIds and " +
            "ad.arTransHeaderId in :transHeaderIds and " +
            "ad.customerId = a.customerId and " +
            "a.transStage = 3 and " +
            "a.cancelStatus = 0")
    List<ArTransDetails> getDetailArAgedTrial(
            @Param("cid") long cid,
            @Param("accountIds") List<Long> accountIds,
            @Param("clearingStatus") Integer clearingStatus,
            @Param("transHeaderIds") List<Long> transHeaderIds
    );
}