package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.ClearingPaymentRefDTO;

import com.xdp.erp.accounting.dto.audit.GlSignFixCandidateDTO;
import com.xdp.erp.accounting.dto.trialBalance.ApSignedAmountDTO;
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

    /**
     * Tổng số đã cấn trừ (trị tuyệt đối) của các dòng gốc, tính từ các dòng ArTransDetails tham chiếu tới chúng.
     * Chỉ tính dòng còn hiệu lực thuộc chứng từ đã duyệt (hoặc includeHeaderId đang được duyệt) và không bị huỷ;
     * excludeHeaderId dùng khi từ chối/huỷ chứng từ để bỏ chứng từ đó ra.
     */
    @Query("select d.referenceItemId as rootId, coalesce(sum(abs(d.baseAmount)), 0) as baseAmount, coalesce(sum(abs(d.localAmount)), 0) as localAmount " +
            "from ArTransDetails d join ArTransHeader h on h.id = d.arTransHeaderId " +
            "where d.companyId = :companyId and d.status = 1 and h.status = 1 " +
            "and d.referenceItemId in :rootIds and d.id <> d.referenceItemId " +
            "and (h.transStage = 3 or h.id = :includeHeaderId) " +
            "and coalesce(h.cancelStatus, 0) = 0 " +
            "and (:excludeHeaderId is null or h.id <> :excludeHeaderId) " +
            "group by d.referenceItemId")
    List<Map<String, Object>> sumClearedByRootIds(@Param("companyId") Long companyId,
                                                 @Param("rootIds") Collection<Long> rootIds,
                                                 @Param("includeHeaderId") Long includeHeaderId,
                                                 @Param("excludeHeaderId") Long excludeHeaderId);

    // ===== Công nợ theo hoá đơn (HeaderClearingService) =====

    /**
     * Dòng công nợ của các chứng từ: dòng hiệu lực, tài khoản thuộc accountIds (TK công nợ), không tham chiếu
     * chứng từ khác (referenceItemId null hoặc tự tham chiếu). Lọc đối tượng = đối tượng header ở service.
     */
    @Query("select d from ArTransDetails d " +
            "where d.companyId = :cid and d.arTransHeaderId in :headerIds and d.status = 1 " +
            "and d.accountId in :accountIds " +
            "and (d.referenceItemId is null or d.referenceItemId = d.id " +
            // referenceItemId trỏ ra ngoài AP/AR (vd. dòng phiếu xuất kho SCM) vẫn là công nợ của chính chứng từ
            "  or (not exists (select 1 from ApTransDetails r where r.id = d.referenceItemId) " +
            "      and not exists (select 1 from ArTransDetails r2 where r2.id = d.referenceItemId)))")
    List<ArTransDetails> findPayableLines(@Param("cid") Long cid,
                                          @Param("headerIds") Collection<Long> headerIds,
                                          @Param("accountIds") Collection<Long> accountIds);

    /**
     * Dòng gốc (trong rootIds) đang bị khoá: có dòng AR hiệu lực tham chiếu tới, thuộc chứng từ thường (không phải
     * chứng từ huỷ / bị huỷ) đang nháp hoặc chờ duyệt.
     */
    @Query("select distinct d.referenceItemId from ArTransDetails d join ArTransHeader h on h.id = d.arTransHeaderId " +
            "where d.companyId = :cid and d.status = 1 and h.status = 1 " +
            "and d.referenceItemId in :rootIds and d.referenceItemId <> d.id " +
            "and coalesce(h.cancelStatus, 0) = 0 " +
            "and (h.transStage is null or h.transStage in (1, 2)) " +
            "and (:excludeHeaderId is null or h.id <> :excludeHeaderId)")
    List<Long> findPendingReferenceIds(@Param("cid") Long cid, @Param("rootIds") Collection<Long> rootIds,
                                       @Param("excludeHeaderId") Long excludeHeaderId);

    /** Các dòng gốc (dòng của chứng từ khác) mà chứng từ headerId đang tham chiếu tới. */
    @Query("select distinct d.referenceItemId from ArTransDetails d " +
            "where d.companyId = :cid and d.arTransHeaderId = :headerId " +
            "and d.referenceItemId is not null and d.referenceItemId <> d.id")
    List<Long> findReferencedItemIds(@Param("cid") Long cid, @Param("headerId") Long headerId);

    /** Các dòng gốc (dòng của chứng từ khác) mà các chứng từ headerIds đang tham chiếu tới. */
    @Query("select distinct d.referenceItemId from ArTransDetails d " +
            "where d.companyId = :cid and d.arTransHeaderId in :headerIds " +
            "and d.referenceItemId is not null and d.referenceItemId <> d.id")
    List<Long> findReferencedItemIdsByHeaderIds(@Param("cid") Long cid, @Param("headerIds") Collection<Long> headerIds);

    /** Header AR của các dòng (ids có thể lẫn id dòng AP - tự bị loại). */
    @Query("select distinct d.arTransHeaderId from ArTransDetails d where d.companyId = :cid and d.id in :ids")
    List<Long> findHeaderIdsByItemIds(@Param("cid") Long cid, @Param("ids") Collection<Long> ids);

    /** [id dòng, id header AR] của các dòng (ids có thể lẫn id dòng AP - tự bị loại). */
    @Query("select d.id, d.arTransHeaderId from ArTransDetails d where d.companyId = :cid and d.id in :ids")
    List<Object[]> findItemHeaderPairs(@Param("cid") Long cid, @Param("ids") Collection<Long> ids);

    /**
     * Khoá ghi (SELECT ... FOR UPDATE, theo thứ tự id) các dòng của chứng từ - chống 2 phiếu cùng lúc trả 1 hoá đơn.
     * Khoá DÒNG (không khoá header) để cùng thứ tự với các luồng duyệt: chúng cập nhật dòng gốc trước rồi mới tới header.
     */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from ArTransDetails d where d.companyId = :cid and d.arTransHeaderId in :headerIds order by d.id")
    List<ArTransDetails> lockByHeaderIds(@Param("cid") Long cid, @Param("headerIds") Collection<Long> headerIds);


    // Mirror của ApTransDetailsRepo#findGlSignFixCandidates — xem giải thích ở đó.
    @Query("select new com.xdp.erp.accounting.dto.audit.GlSignFixCandidateDTO(" +
            "'AR', d.id, d.localAmount, " +
            "gh.id, gh.documentNumber, gh.postingDate, g.id, g.recordType, g.localAmount, g.transactionAmount) " +
            "from ArTransDetails d inner join ArTransHeader h on h.id = d.arTransHeaderId " +
            "inner join GlTransHeader gh on gh.documentNumber = h.documentNumber and gh.periodId = h.periodId " +
            "  and gh.companyId = h.companyId and gh.status = 1 and gh.cancelStatus = 0 " +
            "inner join GlTransDetails g on g.glTransHeaderId = gh.id and g.status = 1 " +
            "  and g.accountId = d.accountId and g.recordType = d.recordType " +
            "where d.companyId = :cid and d.status = 1 and h.status = 1 and h.cancelStatus = 0 " +
            "and h.transStage in (2, 3) " +
            "and (cast(:fromDate as timestamp) is null or h.postingDate >= :fromDate) " +
            "and (cast(:toDate as timestamp) is null or h.postingDate < :toDate) " +
            "and d.localAmount is not null and g.localAmount is not null " +
            "and abs(d.localAmount) = abs(g.localAmount) " +
            "and ((d.localAmount < 0 and g.localAmount > 0) or (d.localAmount > 0 and g.localAmount < 0)) " +
            "order by gh.postingDate desc")
    List<GlSignFixCandidateDTO> findGlSignFixCandidates(
            @Param("cid") Long cid,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );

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

    // Ids (can belong to ArTransDetails or ApTransDetails) that are still actively "cleared" against:
    // referenced (referenceItemId) by an active AR detail row whose header is active, approved (transStage
    // = 3) and not itself reversed by a cancel document (cancelStatus <> CANCEL_STATUS_CANCEL / 2).
    // referenceItemId <> d.id excludes self-reference: several create paths (e.g. createByDo,
    // ArTransHeaderService line ~955) default referenceItemId to the row's own id when the caller doesn't
    // pass one, which is a placeholder, not a real link to another row — it must not count as clearing.
    // Used by ClearingStatusReconcileService to re-derive the correct clearingStatus of a detail row.
    @Query("select distinct d.referenceItemId from ArTransDetails d " +
            " inner join ArTransHeader h on h.id = d.arTransHeaderId " +
            " where d.companyId = :cid and d.status = 1 and d.referenceItemId is not null " +
            " and d.referenceItemId <> d.id " +
            " and h.companyId = :cid and h.status = 1 and h.transStage = 3 and h.cancelStatus <> 2"
    )
    List<Long> findActiveClearingReferenceIds(@Param("cid") Long cid);

    // Ids (can belong to ArTransDetails or ApTransDetails) that are still actively "blocked" against:
    // referenced (referenceItemId, excluding self-reference — see above) by an active AR detail row whose
    // header is active, a normal (non-cancel) document (cancelStatus = CANCEL_STATUS_NORMAL / 0) and not
    // rejected (transStage <> reject / 4) — i.e. still a live draft/waiting/approved reference. Unlike
    // clearingStatus, a cancel-document header (cancelStatus = 1) never counts here: approving a cancel
    // document always reopens (blockStatus = OPEN) everything it touches, never closes it.
    // Used by ClearingStatusReconcileService to re-derive the correct blockStatus of a detail row.
    @Query("select distinct d.referenceItemId from ArTransDetails d " +
            " inner join ArTransHeader h on h.id = d.arTransHeaderId " +
            " where d.companyId = :cid and d.status = 1 and d.referenceItemId is not null " +
            " and d.referenceItemId <> d.id " +
            " and h.companyId = :cid and h.status = 1 and h.cancelStatus = 0 and h.transStage <> 4"
    )
    List<Long> findActiveBlockingReferenceIds(@Param("cid") Long cid);

    // Same rule as findActiveBlockingReferenceIds, scoped to referenceIds and ignoring rows of excludeHeaderId:
    // > 0 means some live AR document still references (clears/pays) one of these detail rows.
    @Query("select count(d) from ArTransDetails d " +
            " inner join ArTransHeader h on h.id = d.arTransHeaderId " +
            " where d.companyId = :cid and d.status = 1 and d.referenceItemId in :referenceIds " +
            " and d.referenceItemId <> d.id and d.arTransHeaderId <> :excludeHeaderId " +
            " and h.companyId = :cid and h.status = 1 and h.cancelStatus = 0 and h.transStage <> 4"
    )
    long countActiveBlockingReferences(@Param("cid") Long cid,
                                       @Param("referenceIds") Collection<Long> referenceIds,
                                       @Param("excludeHeaderId") Long excludeHeaderId);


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
            "ah.transStage = 3 and ah.docDate in :docDate and " +
            "ap.accountId in :accountIds")
    List<ArTransDetails> getByReport(
            @Param("cid") Long cid,
            @Param("accountIds") List<Long> accountIds,
            @Param("docDate") List<Instant> docDate);

    // Mirror của ApTransDetailsRepo#getSignedAmountsByReport — xem giải thích ở đó. Dùng chung
    // ApSignedAmountDTO (documentNumber/accountId/recordType/localAmount đều generic, không có gì
    // đặc thù AP) để tránh tạo thêm 1 class trùng lặp chỉ khác tên.
    @Query("select new com.xdp.erp.accounting.dto.trialBalance.ApSignedAmountDTO(" +
            "ah.documentNumber, ar.accountId, ar.recordType, ar.localAmount) " +
            "from ArTransDetails ar inner join ArTransHeader ah on ar.arTransHeaderId = ah.id " +
            "where ar.companyId = :cid and ah.status = 1 and ar.status = 1 and " +
            "ah.transStage = 3 and ah.docDate in :docDate and " +
            "ar.accountId in :accountIds")
    List<ApSignedAmountDTO> getSignedAmountsByReport(
            @Param("cid") Long cid,
            @Param("accountIds") List<Long> accountIds,
            @Param("docDate") List<Instant> docDate);

    /**
     * Gộp 2 query getByReport + getSignedAmountsByReport thành 1 query nhẹ theo đúng danh sách
     * arTransHeaderId đã phát sinh (thay vì quét toàn bộ chứng từ theo docDate), trả về đúng
     * các cột scalar cần cho Biên bản đối chiếu công nợ khách hàng:
     * [0]=id, [1]=customerId, [2]=documentNumber, [3]=accountId, [4]=recordType, [5]=localAmount, [6]=status.
     */
    @Query("select ap.id, ap.customerId, ah.documentNumber, ap.accountId, ap.recordType, ap.localAmount, ap.status " +
            "from ArTransDetails ap inner join ArTransHeader ah on ap.arTransHeaderId = ah.id " +
            "where ap.companyId = :cid and ah.status = 1 and ah.transStage = 3 " +
            "and ah.id in :headerIds and ap.accountId in :accountIds")
    List<Object[]> getReconciliationDetailsByHeaderIds(
            @Param("cid") Long cid,
            @Param("accountIds") Collection<Long> accountIds,
            @Param("headerIds") Collection<Long> headerIds);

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

    @Query("SELECT d.referenceItemId, SUM(COALESCE(d.localAmount, 0)) " +
           "FROM ArTransDetails d INNER JOIN ArTransHeader h ON h.id = d.arTransHeaderId " +
           "WHERE d.companyId = :cid AND d.status = 1 " +
           "AND (h.cancelStatus IS NULL OR h.cancelStatus = 0) " +
           "AND h.transStage = 3 AND h.status = 1 " +
           "AND d.referenceItemId IN :referenceItemIds AND d.referenceItemId <> d.id " +
           "GROUP BY d.referenceItemId")
    List<Object[]> sumPaidAmountByReferenceItemIds(
            @Param("cid") Long cid,
            @Param("referenceItemIds") Collection<Long> referenceItemIds
    );

    List<ArTransDetails> findByCompanyIdAndArTransHeaderIdInAndStatus(Long companyId, Collection<Long> arTransHeaderIds, Integer status);
    List<ArTransDetails> findByCompanyIdAndArTransHeaderIdIn(Long companyId, Collection<Long> arTransHeaderIds);

    // Chứng từ AR đã cấn trừ (thanh toán) các dòng công nợ ids - cùng điều kiện findActiveClearingReferenceIds.
    // Dùng cho báo cáo tuổi nợ: lấy ngày thanh toán để xác định dòng đã thanh toán trễ hạn.
    @Query("select d.referenceItemId as referenceItemId, h.docDate as docDate, h.postingDate as postingDate, " +
            " h.documentNumber as documentNumber " +
            " from ArTransDetails d inner join ArTransHeader h on h.id = d.arTransHeaderId " +
            " where d.companyId = :cid and d.status = 1 and d.referenceItemId in :ids " +
            " and d.referenceItemId <> d.id " +
            " and h.companyId = :cid and h.status = 1 and h.transStage = 3 and h.cancelStatus <> 2")
    List<ClearingPaymentRefDTO> findClearingPaymentRefs(@Param("cid") Long cid, @Param("ids") Collection<Long> ids);

    void deleteByArTransHeaderId(Long arTransHeaderId);
}
