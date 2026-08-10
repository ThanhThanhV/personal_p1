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

    // Ids (can belong to ArTransDetails or ApTransDetails) that are still actively "cleared" against:
    // referenced (referenceItemId) by an active AP detail row whose header is active, approved (transStage
    // = 3) and not itself reversed by a cancel document (cancelStatus <> CANCEL_STATUS_CANCEL / 2).
    // referenceItemId <> d.id excludes self-reference: several create paths (e.g. ApTransHeaderService
    // line ~1519, ~7288) default referenceItemId to the row's own id when the caller doesn't pass one,
    // which is a placeholder, not a real link to another row — it must not count as clearing.
    // Used by ClearingStatusReconcileService to re-derive the correct clearingStatus of a detail row.
    @Query("select distinct d.referenceItemId from ApTransDetails d " +
            " inner join ApTransHeader h on h.id = d.apTransHeaderId " +
            " where d.companyId = :cid and d.status = 1 and d.referenceItemId is not null " +
            " and d.referenceItemId <> d.id " +
            " and h.companyId = :cid and h.status = 1 and h.transStage = 3 and h.cancelStatus <> 2"
    )
    List<Long> findActiveClearingReferenceIds(@Param("cid") Long cid);

    // Ids (can belong to ArTransDetails or ApTransDetails) that are still actively "blocked" against:
    // referenced (referenceItemId, excluding self-reference — see above) by an active AP detail row whose
    // header is active, a normal (non-cancel) document (cancelStatus = CANCEL_STATUS_NORMAL / 0) and not
    // rejected (transStage <> reject / 4) — i.e. still a live draft/waiting/approved reference. Unlike
    // clearingStatus, a cancel-document header (cancelStatus = 1) never counts here: approving a cancel
    // document always reopens (blockStatus = OPEN) everything it touches, never closes it.
    // Used by ClearingStatusReconcileService to re-derive the correct blockStatus of a detail row.
    @Query("select distinct d.referenceItemId from ApTransDetails d " +
            " inner join ApTransHeader h on h.id = d.apTransHeaderId " +
            " where d.companyId = :cid and d.status = 1 and d.referenceItemId is not null " +
            " and d.referenceItemId <> d.id " +
            " and h.companyId = :cid and h.status = 1 and h.cancelStatus = 0 and h.transStage <> 4"
    )
    List<Long> findActiveBlockingReferenceIds(@Param("cid") Long cid);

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
