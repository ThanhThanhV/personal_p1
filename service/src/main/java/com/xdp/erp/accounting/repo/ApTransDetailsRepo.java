package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.*; 
import java.time.*;
import java.util.*; 
public interface ApTransDetailsRepo extends BaseRepo<ApTransDetails, Long> {

    Optional<ApTransDetails> findByCompanyIdAndId(long cid, Long id);
    Optional<ApTransDetails> findByCompanyIdAndIdAndReferenceItemIdNot(long cid, Long id, long referenceItemId);
    Optional<ApTransDetails> findByCompanyIdAndApTransHeaderIdAndIndexItemAndStatus(Long cid, Long id, Integer index, Integer status);
    List<ApTransDetails> findByCompanyIdAndIdIn(long cid, Set<Long> ids);
    List<ApTransDetails> findByCompanyIdAndAccountIdInAndClearingStatus(long cid, List<Long> accountIds, Integer clearingStatus);
    List<ApTransDetails> findByCompanyIdAndAccountIdAndApTransHeaderIdAndClearingStatus(long cid, Long accountId, Long apTransHeaderId, Integer clearingStatus);
    List<ApTransDetails> findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(Long cid, Long apTransHeaderId, Integer status);
    List<ApTransDetails> findAllByCompanyIdAndApTransHeaderIdAndAccountIdInAndStatus(Long cid, Long apTransId,
                                                                                        List<Long> accountIds, Integer status);
    List<ApTransDetails> findAllByCompanyIdAndApTransHeaderIdInAndAccountIdInAndStatus(Long cid, List<Long> apTransIds,
                                                                                     List<Long> accountIds, Integer status);
    List<ApTransDetails> findAllByCompanyIdAndVendorIdInAndAccountIdInAndStatus(
            Long cid, HashSet<Long> vendorIds, HashSet<Long> accountIds, Integer status);
    List<ApTransDetails> findAllByCompanyIdAndApTransHeaderId(Long cid, Long apTransHeaderId);
    List<ApTransDetails> findAllByCompanyIdAndApTransHeaderIdAndStatus(Long cid, Long apTransHeaderId, Integer status);

    List<ApTransDetails> findAllByCompanyIdAndApTransHeaderIdAndAccountIdInAndStatusAndBlockStatusAndClearingStatusAndVendorId
            (Long cid
            , Long apTransId
            , List<Long> accountIds
            , Integer status
            , Integer blockStatus
            , Integer clearingStatus
            , Long vendorId
            );

    @Query(value = "select a " +
            " from ApTransDetails a " +
            " where (a.companyId = :companyId) " +
            " and (a.status = :status or -1 = :status) "
    )
    List<ApTransDetails> getAll(
            @Param("companyId") Long cid
            , @Param("status") Integer status
    );

    @Query(value = "select a " +
            " from ApTransDetails a " +
            " where (a.companyId = :companyId) " +
            " and (a.clearingStatus = :clearingStatus or -1 = :clearingStatus) "
    )
    List<ApTransDetails> listByClearingStatus(
            @Param("companyId") Long cid
            ,@Param("clearingStatus") Integer clearingStatus);

    @Query(value = "select t1" +
            " from ApTransDetails t1 " +
            " where (t1.companyId = :companyId)" +
            " and t1.status = 1 " +
            " and t1.apTransHeaderId = :apTransHeaderId " +
            " and t1.id not in :inactiveIds "
    )
    List<ApTransDetails> getInactiveApdetails(
            @Param("companyId") Long companyId,
            @Param("apTransHeaderId") Long apTransHeaderId,
            @Param("inactiveIds") ArrayList<Long> inactiveIds
    );

    @Query(value = "select atd from ApTransDetails atd where atd.companyId = :cid and atd.status = 1 and atd.id in :referenceItemIds")
    List<ApTransDetails> findApTransDetailByIds(
            @Param("cid") Long cid,
            @Param("referenceItemIds") Set<Long> referenceItemIds
    );

    List<ApTransDetails> findAllByCompanyIdAndApTransHeaderIdInAndStatus(Long cid, List<Long> apTransHeaderId, Integer status);

    List<ApTransDetails> findAllByCompanyIdAndStatusAndTaxId(Long cid, Integer status, Long taxId);

    @Query(value = "select count(*) " +
            "from ApTransDetails t1 " +
            "where t1.companyId = :cid " +
            "and t1.accountId = :accountId"
    )
    Long countByAccountId(@Param("cid")Long cid, @Param("accountId")Long accountId);

    @Query("select ap from ApTransDetails ap " +
            "inner join ApTransHeader ah on " +
            "ap.apTransHeaderId = ah.id where " +
            "ap.companyId = :cid and " +
            "ah.status = :status and " +
            "ah.transactionTypeId = :transactionId and " +
            "ap.accountId in :accountIds")
    List<ApTransDetails> getByAccountIdAndTransactionId(
            @Param("cid") Long cid,
            @Param("status") Integer status,
            @Param("accountIds") List<Long> accountIds,
            @Param("transactionId") Long transactionId);

    List<ApTransDetails> findAllByCompanyIdAndVendorIdInAndAccountIdInAndStatusAndApTransHeaderIdIn(
            Long cid, HashSet<Long> vendorIds, HashSet<Long> accountIds, Integer status, List<Long> apTransHeaderId);

    List<ApTransDetails> findAllByCompanyIdAndIdInAndStatus(Long cid, List<Long> ids, Integer status);


    @Query("select ap from ApTransDetails ap " +
            "inner join ApTransHeader ah on " +
            "ap.apTransHeaderId = ah.id where " +
            "ap.companyId = :cid and " +
            "ah.status = 1 and " +
            "ah.transStage = 3 and function('date', ah.docDate) in :docDate and " +
            "ap.accountId in :accountIds")
    List<ApTransDetails> getByReport(
            @Param("cid") Long cid,
            @Param("accountIds") List<Long> accountIds,
            @Param("docDate") List<Instant> docDate);


    @Query("select ad from ApTransDetails ad inner join ApTransHeader a on " +
            "a.id = ad.apTransHeaderId where a.companyId = :cid and " +
            "ad.companyId = :cid and " +
            "ad.status = 1 and a.status = 1 and " +
            "ad.clearingStatus = :clearingStatus and " +
            "ad.accountId in :accountIds and " +
            "ad.apTransHeaderId in :transHeaderIds and " +
            "a.transStage = 3 and " +
            "a.cancelStatus = 0")
    List<ApTransDetails> getDetailApAgedTrial(
            @Param("cid") long cid,
            @Param("accountIds") List<Long> accountIds,
            @Param("clearingStatus") Integer clearingStatus,
            @Param("transHeaderIds") List<Long> transHeaderIds
    );
}
