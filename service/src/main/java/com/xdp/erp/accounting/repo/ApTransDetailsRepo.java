package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.ClearingPaymentRefDTO;

import com.xdp.erp.accounting.dto.audit.ApOutgoingPaymentSignFixCandidateDTO;
import com.xdp.erp.accounting.dto.audit.GlSignFixCandidateDTO;
import com.xdp.erp.accounting.dto.trialBalance.ApSignedAmountDTO;
import com.xdp.erp.accounting.model.ApTransDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.*;
import java.time.*;
import java.util.*;
public interface ApTransDetailsRepo extends BaseRepo<ApTransDetails, Long> {

    /**
     * Tổng số đã cấn trừ (trị tuyệt đối) của các dòng gốc, tính từ các dòng ApTransDetails tham chiếu tới chúng.
     * Chỉ tính dòng còn hiệu lực thuộc chứng từ đã duyệt (hoặc includeHeaderId đang được duyệt) và không bị huỷ;
     * excludeHeaderId dùng khi từ chối/huỷ chứng từ để bỏ chứng từ đó ra.
     */
    @Query("select d.referenceItemId as rootId, coalesce(sum(abs(d.baseAmount)), 0) as baseAmount, coalesce(sum(abs(d.localAmount)), 0) as localAmount " +
            "from ApTransDetails d join ApTransHeader h on h.id = d.apTransHeaderId " +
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
    @Query("select d from ApTransDetails d " +
            "where d.companyId = :cid and d.apTransHeaderId in :headerIds and d.status = 1 " +
            "and d.accountId in :accountIds " +
            "and (d.referenceItemId is null or d.referenceItemId = d.id " +
            // referenceItemId trỏ ra ngoài AP/AR (vd. dòng phiếu nhập kho SCM) vẫn là công nợ của chính chứng từ
            "  or (not exists (select 1 from ApTransDetails r where r.id = d.referenceItemId) " +
            "      and not exists (select 1 from ArTransDetails r2 where r2.id = d.referenceItemId)))")
    List<ApTransDetails> findPayableLines(@Param("cid") Long cid,
                                          @Param("headerIds") Collection<Long> headerIds,
                                          @Param("accountIds") Collection<Long> accountIds);

    /**
     * Dòng gốc (trong rootIds) đang bị khoá: có dòng AP hiệu lực tham chiếu tới, thuộc chứng từ thường (không phải
     * chứng từ huỷ / bị huỷ) đang nháp hoặc chờ duyệt.
     */
    @Query("select distinct d.referenceItemId from ApTransDetails d join ApTransHeader h on h.id = d.apTransHeaderId " +
            "where d.companyId = :cid and d.status = 1 and h.status = 1 " +
            "and d.referenceItemId in :rootIds and d.referenceItemId <> d.id " +
            "and coalesce(h.cancelStatus, 0) = 0 " +
            "and (h.transStage is null or h.transStage in (1, 2)) " +
            "and (:excludeHeaderId is null or h.id <> :excludeHeaderId)")
    List<Long> findPendingReferenceIds(@Param("cid") Long cid, @Param("rootIds") Collection<Long> rootIds,
                                       @Param("excludeHeaderId") Long excludeHeaderId);

    /** Các dòng gốc (dòng của chứng từ khác) mà chứng từ headerId đang tham chiếu tới. */
    @Query("select distinct d.referenceItemId from ApTransDetails d " +
            "where d.companyId = :cid and d.apTransHeaderId = :headerId " +
            "and d.referenceItemId is not null and d.referenceItemId <> d.id")
    List<Long> findReferencedItemIds(@Param("cid") Long cid, @Param("headerId") Long headerId);

    /** Các dòng gốc (dòng của chứng từ khác) mà các chứng từ headerIds đang tham chiếu tới. */
    @Query("select distinct d.referenceItemId from ApTransDetails d " +
            "where d.companyId = :cid and d.apTransHeaderId in :headerIds " +
            "and d.referenceItemId is not null and d.referenceItemId <> d.id")
    List<Long> findReferencedItemIdsByHeaderIds(@Param("cid") Long cid, @Param("headerIds") Collection<Long> headerIds);

    /** Header AP của các dòng (ids có thể lẫn id dòng AR - tự bị loại). */
    @Query("select distinct d.apTransHeaderId from ApTransDetails d where d.companyId = :cid and d.id in :ids")
    List<Long> findHeaderIdsByItemIds(@Param("cid") Long cid, @Param("ids") Collection<Long> ids);

    /** [id dòng, id header AP] của các dòng (ids có thể lẫn id dòng AR - tự bị loại). */
    @Query("select d.id, d.apTransHeaderId from ApTransDetails d where d.companyId = :cid and d.id in :ids")
    List<Object[]> findItemHeaderPairs(@Param("cid") Long cid, @Param("ids") Collection<Long> ids);

    /**
     * Khoá ghi (SELECT ... FOR UPDATE, theo thứ tự id) các dòng của chứng từ - chống 2 phiếu cùng lúc trả 1 hoá đơn.
     * Khoá DÒNG (không khoá header) để cùng thứ tự với các luồng duyệt: chúng cập nhật dòng gốc trước rồi mới tới header.
     */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from ApTransDetails d where d.companyId = :cid and d.apTransHeaderId in :headerIds order by d.id")
    List<ApTransDetails> lockByHeaderIds(@Param("cid") Long cid, @Param("headerIds") Collection<Long> headerIds);


    // Tìm các dòng GlTransDetails LỆCH DẤU THUẦN TÚY so với dòng ApTransDetails nguồn (cùng
    // account+recordType, cùng header document_number+period): abs(gl) = abs(ap) nhưng trái dấu.
    // Đây là tập AN TOÀN để đảo dấu lại — KHÔNG bao gồm các dòng lệch cả số tiền (magnitude khác
    // nhau), vì đó có thể là vấn đề khác không nên tự động sửa. Nguồn AP được coi là chuẩn (không
    // qua màn hình sửa GL bị lỗi FE).
    @Query("select new com.xdp.erp.accounting.dto.audit.GlSignFixCandidateDTO(" +
            "'AP', d.id, d.localAmount, " +
            "gh.id, gh.documentNumber, gh.postingDate, g.id, g.recordType, g.localAmount, g.transactionAmount) " +
            "from ApTransDetails d inner join ApTransHeader h on h.id = d.apTransHeaderId " +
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

    // Chứng từ thanh toán NCC (apDocType=3), hạch toán bình thường (postingType=1) đang SAI DẤU CẢ
    // CHỨNG TỪ: dòng Nợ (recordType=1) đang âm (phải >=0), và/hoặc dòng Có (recordType=2) trong
    // CÙNG chứng từ đang dương (phải <=0). KHÔNG phải lỗi import (nguồn Excel sạch) — dữ liệu này
    // bị sai dấu ngay tại bảng ap_trans_details. Subquery chỉ lấy các chứng từ có ít nhất 1 dòng Nợ
    // sai dấu, để không đụng tới dòng Có dương ở chứng từ khác vì lý do khác chưa rõ.
    @Query("select new com.xdp.erp.accounting.dto.audit.ApOutgoingPaymentSignFixCandidateDTO(" +
            "d.id, h.id, h.documentNumber, h.periodId, h.transStage, d.recordType, d.localAmount, d.baseAmount) " +
            "from ApTransDetails d inner join ApTransHeader h on h.id = d.apTransHeaderId " +
            "where d.companyId = :cid and h.companyId = :cid " +
            "and d.status = 1 and h.status = 1 and h.cancelStatus = 0 " +
            "and h.apDocType = 3 and h.postingType = 1 " +
            "and h.id in (" +
            "  select d2.apTransHeaderId from ApTransDetails d2 " +
            "  where d2.companyId = :cid and d2.status = 1 and d2.recordType = 1 " +
            "  and d2.localAmount < 0 and d2.baseAmount < 0" +
            ") " +
            "and ((d.recordType = 1 and d.localAmount < 0 and d.baseAmount < 0) " +
            "  or (d.recordType = 2 and d.localAmount > 0 and d.baseAmount > 0)) " +
            "order by h.documentNumber, d.recordType")
    List<ApOutgoingPaymentSignFixCandidateDTO> findOutgoingPaymentSignFixCandidates(@Param("cid") Long cid);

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

    // Same rule as findActiveBlockingReferenceIds, scoped to referenceIds and ignoring rows of excludeHeaderId:
    // > 0 means some live AP document still references (clears/pays) one of these detail rows.
    @Query("select count(d) from ApTransDetails d " +
            " inner join ApTransHeader h on h.id = d.apTransHeaderId " +
            " where d.companyId = :cid and d.status = 1 and d.referenceItemId in :referenceIds " +
            " and d.referenceItemId <> d.id and d.apTransHeaderId <> :excludeHeaderId " +
            " and h.companyId = :cid and h.status = 1 and h.cancelStatus = 0 and h.transStage <> 4"
    )
    long countActiveBlockingReferences(@Param("cid") Long cid,
                                       @Param("referenceIds") Collection<Long> referenceIds,
                                       @Param("excludeHeaderId") Long excludeHeaderId);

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
            "ah.transStage = 3 and ah.docDate in :docDate and " +
            "ap.accountId in :accountIds")
    List<ApTransDetails> getByReport(
            @Param("cid") Long cid,
            @Param("accountIds") List<Long> accountIds,
            @Param("docDate") List<Instant> docDate);

    // Mirror của getByReport ở trên, nhưng trả về số tiền CÓ DẤU gắn với documentNumber của header
    // (qua JOIN, không dùng field denormalize documentNumberHeader) — dùng để hiển thị đúng dấu
    // (kể cả "hạch toán âm") trên report accounts-payable-payments-ver2, thay vì abs() từ offsetting.
    @Query("select new com.xdp.erp.accounting.dto.trialBalance.ApSignedAmountDTO(" +
            "ah.documentNumber, ap.accountId, ap.recordType, ap.localAmount) " +
            "from ApTransDetails ap inner join ApTransHeader ah on ap.apTransHeaderId = ah.id " +
            "where ap.companyId = :cid and ah.status = 1 and ap.status = 1 and " +
            "ah.transStage = 3 and ah.docDate in :docDate and " +
            "ap.accountId in :accountIds")
    List<ApSignedAmountDTO> getSignedAmountsByReport(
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

    @Query("SELECT d.referenceItemId, SUM(COALESCE(d.localAmount, 0)) " +
           "FROM ApTransDetails d INNER JOIN ApTransHeader h ON h.id = d.apTransHeaderId " +
           "WHERE d.companyId = :cid AND d.status = 1 " +
           "AND (h.cancelStatus IS NULL OR h.cancelStatus = 0) " +
           "AND h.transStage = 3 AND h.status = 1 " +
           "AND d.referenceItemId IN :referenceItemIds AND d.referenceItemId <> d.id " +
           "GROUP BY d.referenceItemId")
    List<Object[]> sumPaidAmountByReferenceItemIds(
            @Param("cid") Long cid,
            @Param("referenceItemIds") Collection<Long> referenceItemIds
    );

    List<ApTransDetails> findByCompanyIdAndApTransHeaderIdInAndStatus(Long companyId, Collection<Long> apTransHeaderIds, Integer status);
    List<ApTransDetails> findByCompanyIdAndApTransHeaderIdIn(Long companyId, Collection<Long> apTransHeaderIds);

    // Chứng từ AP đã cấn trừ các dòng công nợ ids (bù trừ công nợ AR - AP) - cùng điều kiện
    // findActiveClearingReferenceIds. Dùng cho báo cáo tuổi nợ phải thu: ngày thanh toán của dòng đã đóng.
    @Query("select d.referenceItemId as referenceItemId, h.docDate as docDate, h.postingDate as postingDate, " +
            " h.documentNumber as documentNumber " +
            " from ApTransDetails d inner join ApTransHeader h on h.id = d.apTransHeaderId " +
            " where d.companyId = :cid and d.status = 1 and d.referenceItemId in :ids " +
            " and d.referenceItemId <> d.id " +
            " and h.companyId = :cid and h.status = 1 and h.transStage = 3 and h.cancelStatus <> 2")
    List<ClearingPaymentRefDTO> findClearingPaymentRefs(@Param("cid") Long cid, @Param("ids") Collection<Long> ids);

    void deleteByApTransHeaderId(Long referenceTransactionId);
}
