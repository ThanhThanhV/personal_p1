package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public interface TreasuryPaymentRepo extends BaseRepo<TreasuryPayment, Long> {

    @Query("SELECT th.id as id, " +
            "th.documentNumber as documentNumber, " +
            "th.currencyId as currencyId, " +
            "th.paymentAccountNumber as paymentAccountNumber, " +
            "th.senderName as senderName, " +
            "th.paymentBankName as paymentBankName, " +
            "th.receiveAccountNumber as receiveAccountNumber, " +
            "th.receiveBankName as receiveBankName, " +
            "th.receiverName as receiverName, " +
            "th.treasuryProfileId as treasuryProfileId, " +
            "th.referenceNumber as referenceNumber, " +
            "th.localAmount as localAmount, " +
            "th.transactionAmount as transactionAmount, " +
            "th.description as description, " +
            "th.status as status, " +
            "th.createDate as createDate, " +
            "th.docDate as docDate, " +
            "th.postingDate as postingDate, " +
            "th.treasuryType as treasuryType, " +
            "th.paymentMethod as paymentMethod, " +
            "th.modifiedDate as modifiedDate, " +
            "th.transactionStage as transactionStage, " +
            "th.referenceTransactionId as referenceTransactionId, " +
            "th.referenceTransaction as referenceTransaction, " +
            "th.customerId as customerId, " +
            "th.vendorId as vendorId, " +
            "th.typeCreate as typeCreate, " +
            "COALESCE(th.cancelStatus, 0) as cancelStatus, " +
            "th.cancelFromId as cancelFromId, " +
            "th.rootDocumentNumber as rootDocumentNumber " +
            "FROM TreasuryPayment th " +
            "WHERE th.companyId = :companyId " +
            "AND (:status = -1 OR th.status = :status) " +
            "AND (CAST(:search AS string) IS NULL OR :search = '' OR :search = '#' OR " +
            "LOWER(th.documentNumber) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
            "LOWER(th.description) LIKE LOWER(CONCAT('%', :search, '%')))" +
            "AND (-1 in :typeCreates OR th.typeCreate IN :typeCreates) " +
            "AND (:treasuryType = -1 OR th.treasuryType = :treasuryType) " +
            "AND (0L in :currencyIds OR th.currencyId IN :currencyIds) " +
            "              AND (:statusWork = -1" +
            "                    OR (:statusWork = 0 AND th.createBy = :uid)" +
            "                    OR (:statusWork IN (1, 2)" +
            "                        AND (EXISTS (SELECT 1 FROM WorkflowTask wt" +
            "                            JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId" +
            "                            WHERE  wt.rootId = th.id " +
            "                            AND wi.involveType = 'user'" +
            "                            AND wi.role = 'responsible'" +
            "                                AND wi.involveId = :uid" +
            "                                AND ((:statusWork = 1 AND wt.status = 0) " +
            "                                    OR (:statusWork = 2 AND wt.status IN (1, 3)))))" +
            "                              OR exists (select 1 from WorkflowTask wt" +
            "                            inner join WorkflowTaskInvolve wi on wt.id = wi.taskId" +
            "                            inner join WorkflowGroup wg on wi.involveId = wg.code and wg.companyId = :companyId" +
            "                                       where wt.rootId = th.id" +
            "                                         and wi.involveType = 'group'" +
            "                                         and wi.role = 'responsible'" +
            "                                         and function('array_position', wg.involveIds, :uid) is not null" +
            "                                         and ((:statusWork = 1 AND wt.status = 0) " +
            "                                             OR (:statusWork = 2 AND wt.status IN (1, 3))))   )) " +
            "ORDER BY th.docDate DESC")
    Page<Map<String, Object>> search(@Param("companyId") Long companyId, @Param("uid") String uid, @Param("search") String search, @Param("transactionTypeIds") List<Long> transactionTypeIds, @Param("currencyIds") List<Long> currencyIds, @Param("statusWork") Integer statusWork, @Param("typeCreates") List<Integer> typeCreates, @Param("treasuryType") Integer treasuryType, @Param("status") Integer status, Pageable pageable);

    @Query("SELECT th.id as id, " +
            "th.documentNumber as documentNumber, " +
            "th.currencyId as currencyId, " +
            "th.paymentAccountNumber as paymentAccountNumber, " +
            "th.senderName as senderName, " +
            "th.paymentBankName as paymentBankName, " +
            "th.receiveAccountNumber as receiveAccountNumber, " +
            "th.receiveBankName as receiveBankName, " +
            "th.receiverName as receiverName, " +
            "th.treasuryProfileId as treasuryProfileId, " +
            "th.referenceNumber as referenceNumber, "  +
            "th.localAmount as localAmount, " +
            "th.transactionAmount as transactionAmount, " +
            "th.description as description, " +
            "th.status as status, " +
            "th.createDate as createDate, " +
            "th.docDate as docDate, " +
            "th.treasuryType as treasuryType, " +
            "th.paymentMethod as paymentMethod, " +
            "th.modifiedDate as modifiedDate " +
            "FROM TreasuryPayment th " +
            "WHERE th.companyId = :companyId " +
            "AND (:status = -1 OR th.status = :status) " +
            "AND (CAST(:search AS string) IS NULL OR :search = '' OR :search = '#' OR " +
            "LOWER(th.documentNumber) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
            "LOWER(th.description) LIKE LOWER(CONCAT('%', :search, '%')))" +
            "AND (0L in :currencyIds OR th.currencyId IN :currencyIds) ")
    Page<Map<String, Object>> searchAll(@Param("companyId") Long companyId, @Param("uid") String uid, @Param("search") String search, @Param("transactionTypeIds") List<Long> transactionTypeIds, @Param("currencyIds") List<Long> currencyIds, @Param("status") Integer status, Pageable pageable);


    Optional<TreasuryPayment> findByCompanyIdAndId(Long cid, Long id);
    //Optional<TreasuryPayment> findByCompanyIdAndReferenceTransactionId(Long companyId, Long referenceTransactionId);

    List<TreasuryPayment> findByCompanyIdAndReferenceTransactionIdIn(Long companyId, java.util.Collection<Long> referenceTransactionIds);

    Optional<TreasuryPayment> findByCompanyIdAndReferenceTransactionAndReferenceTransactionId(
            Long companyId, String referenceTransaction, Long referenceTransactionId);

    List<TreasuryPayment> findByCompanyIdAndStatus(Long companyId, Integer status);

    Optional<TreasuryPayment> findFirstByCompanyIdAndSourceTypeAndSourceId(Long companyId, String sourceType, Long sourceId);

    @Query("SELECT tp FROM TreasuryPayment tp WHERE tp.companyId = :companyId " +
           "AND tp.transactionStage = 3 " +
           "AND (tp.cancelStatus IS NULL OR tp.cancelStatus NOT IN (1, 2)) " +
           "AND (tp.state IS NULL OR UPPER(tp.state) NOT IN ('CANCELLED', 'REJECTED')) " +
           "AND (cast(:fromDate as timestamp) IS NULL OR COALESCE(tp.postingDate, tp.docDate, tp.createDate) >= :fromDate) " +
           "AND (cast(:toDate as timestamp) IS NULL OR COALESCE(tp.postingDate, tp.docDate, tp.createDate) <= :toDate) " +
           "ORDER BY COALESCE(tp.docDate, tp.postingDate, tp.createDate) ASC")
    List<TreasuryPayment> findApprovedPaymentsForForecast(
            @Param("companyId") Long companyId,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );

    @Query("SELECT tp FROM TreasuryPayment tp WHERE tp.companyId = :companyId " +
           "AND (cast(:fromDate as timestamp) IS NULL OR COALESCE(tp.postingDate, tp.docDate, tp.createDate) >= :fromDate) " +
           "AND (cast(:toDate as timestamp) IS NULL OR COALESCE(tp.postingDate, tp.docDate, tp.createDate) <= :toDate) " +
           "ORDER BY COALESCE(tp.postingDate, tp.docDate, tp.createDate) ASC, tp.id ASC")
    List<TreasuryPayment> findPaymentsForCashBankReport(
            @Param("companyId") Long companyId,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );

//    @Query("select p " +
//            " from TreasuryPayment p" +
//            " where p.companyId = :companyId" +
//            " and (p.processInstanceId = :processInstanceId or (:processInstanceId = 0L and p.id = :id) ) " +
//            " and (p.id  = :id or (:id = 0 and p.processInstanceId = :processInstanceId)) ")
//    Optional<TreasuryPayment> findByCompanyIdAndIdOrProcessInstanceId(@Param("companyId") Long companyId, @Param("id") Long id, @Param("processInstanceId") Long processInstanceId);

//    Optional<TreasuryPayment> findByCompanyIdAndProcessInstanceId(Long companyId, Long id);

    @Query("""
                SELECT
                    COUNT(prd.id) AS countAll,
                    SUM(
                        CASE WHEN EXISTS (
                            SELECT 1
                            FROM WorkflowTask wt
                            INNER JOIN WorkflowTaskInvolve  wi ON wt.id = wi.taskId
                            WHERE wt.rootId = prd.id
                                        AND wi.involveType = 'user'
                                        AND wi.role = 'responsible'
                                        AND wi.involveId = :uid
                                        AND wt.status = 0
                        ) OR EXISTS (
                            SELECT 1
                            FROM WorkflowTask wt
                            INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                            INNER JOIN WorkflowGroup wg ON wi.involveId = wg.code AND wg.companyId = :cid
                            WHERE wt.rootId = prd.id
                                        AND wi.involveType = 'group'
                                        AND wi.role = 'responsible'
                                        AND function('array_position', wg.involveIds, :uid) IS NOT NULL
                                        AND wt.status = 0
                        ) THEN 1 ELSE 0 END
                    ) AS countPending,
                    SUM(
                            CASE
                                WHEN EXISTS (
                                    SELECT 1
                                    FROM WorkflowTask wt
                                    INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                                    WHERE wt.rootId = prd.id
                                        AND wi.involveType = 'user'
                                        AND wi.role = 'responsible'
                                        AND wi.involveId = :uid
                                        AND wt.status IN (1, 3)
                                ) OR EXISTS (
                                    SELECT 1
                                    FROM WorkflowTask wt
                                    INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                                    INNER JOIN WorkflowGroup wg ON wi.involveId = wg.code AND wg.companyId = :cid
                                    WHERE wt.rootId = prd.id
                                        AND wi.involveType = 'group'
                                        AND wi.role = 'responsible'
                                        AND function('array_position', wg.involveIds, :uid) IS NOT NULL
                                        AND wt.status IN (1, 3)
                                )
                                THEN 1 ELSE 0
                            END
                        ) AS countApproved,
                    SUM(
                        CASE WHEN prd.createBy = :uid THEN 1 ELSE 0 END
                    ) AS countRequest

                FROM TreasuryPayment prd
                WHERE prd.companyId = :cid and prd.status = 1
            """)
    TaskCountResponse countTaskSummary(@Param("cid") Long cid, @Param("uid") String uid);

    List<TreasuryPayment> findByCompanyIdAndDocumentNumberInAndStatus(Long companyId, java.util.Collection<String> documentNumbers, Integer status);

    @Query("SELECT p FROM TreasuryPayment p WHERE p.companyId = :companyId AND p.status = 1 " +
           "AND p.transactionStage = 3 AND p.cashflowTypeId IS NOT NULL " +
           "AND (p.cancelStatus IS NULL OR p.cancelStatus NOT IN (1, 2)) " +
           "AND (cast(:fromDate as timestamp) IS NULL OR COALESCE(p.postingDate, p.docDate, p.createDate) >= :fromDate) " +
           "AND (cast(:toDate as timestamp) IS NULL OR COALESCE(p.postingDate, p.docDate, p.createDate) <= :toDate)")
    List<TreasuryPayment> findApprovedPaymentsInDateRange(
            @Param("companyId") Long companyId,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );

    boolean existsByCompanyIdAndStatusAndCancelFromIdAndCancelStatusAndTransactionStageNot(
            Long companyId, Integer status, Long cancelFromId, Integer cancelStatus, Integer transactionStage);

    @Query("SELECT tp FROM TreasuryPayment tp " +
           "WHERE tp.companyId = :companyId AND tp.status = 1 " +
           "AND (:treasuryType = -1 OR tp.treasuryType = :treasuryType) " +
           "AND tp.transactionStage = 3 " +
           "AND COALESCE(tp.cancelStatus, 0) = 0 " +
           "AND tp.referenceTransaction IS NOT NULL AND tp.referenceTransactionId IS NOT NULL " +
           "AND (cast(:fromDate as timestamp) IS NULL OR COALESCE(tp.postingDate, tp.docDate) >= :fromDate) " +
           "AND (cast(:toDate as timestamp) IS NULL OR COALESCE(tp.postingDate, tp.docDate) < :toDate) " +
           "AND NOT EXISTS (SELECT 1 FROM TreasuryPayment c " +
           "    WHERE c.companyId = tp.companyId AND c.status = 1 " +
           "    AND c.cancelFromId = tp.id AND c.cancelStatus = 1 " +
           "    AND c.transactionStage <> 4) " +
           "AND (tp.referenceTransaction <> 'AP' OR EXISTS (SELECT 1 FROM ApTransHeader ap " +
           "    WHERE ap.id = tp.referenceTransactionId AND ap.companyId = tp.companyId AND ap.status = 1 " +
           "    AND ap.transStage = 3 AND COALESCE(ap.cancelStatus, 0) = 0 " +
           "    AND NOT EXISTS (SELECT 1 FROM ApTransHeader ac WHERE ac.companyId = ap.companyId AND ac.status = 1 " +
           "        AND ac.rootDocumentNumber = ap.documentNumber AND ac.periodId = ap.periodId " +
           "        AND ac.cancelStatus = 1 AND ac.transStage <> 4) " +
           "    AND NOT EXISTS (SELECT 1 FROM ApTransDetails ad, ApTransDetails ax, ApTransHeader ahx " +
           "        WHERE ad.companyId = ap.companyId AND ad.status = 1 AND ad.apTransHeaderId = ap.id " +
           "        AND ax.companyId = ap.companyId AND ax.status = 1 AND ax.referenceItemId = ad.id " +
           "        AND ax.referenceItemId <> ax.id AND ax.apTransHeaderId <> ap.id " +
           "        AND ahx.id = ax.apTransHeaderId AND ahx.companyId = ap.companyId AND ahx.status = 1 " +
           "        AND ahx.cancelStatus = 0 AND ahx.transStage <> 4) " +
           "    AND NOT EXISTS (SELECT 1 FROM ApTransDetails ad2, ArTransDetails rx, ArTransHeader rhx " +
           "        WHERE ad2.companyId = ap.companyId AND ad2.status = 1 AND ad2.apTransHeaderId = ap.id " +
           "        AND rx.companyId = ap.companyId AND rx.status = 1 AND rx.referenceItemId = ad2.id " +
           "        AND rx.referenceItemId <> rx.id AND rx.arTransHeaderId <> ap.id " +
           "        AND rhx.id = rx.arTransHeaderId AND rhx.companyId = ap.companyId AND rhx.status = 1 " +
           "        AND rhx.cancelStatus = 0 AND rhx.transStage <> 4))) " +
           "AND (tp.referenceTransaction <> 'AR' OR EXISTS (SELECT 1 FROM ArTransHeader ar " +
           "    WHERE ar.id = tp.referenceTransactionId AND ar.companyId = tp.companyId AND ar.status = 1 " +
           "    AND ar.transStage = 3 AND COALESCE(ar.cancelStatus, 0) = 0 " +
           "    AND NOT EXISTS (SELECT 1 FROM ArTransHeader rc WHERE rc.companyId = ar.companyId AND rc.status = 1 " +
           "        AND rc.rootDocumentNumber = ar.documentNumber AND rc.periodId = ar.periodId " +
           "        AND rc.cancelStatus = 1 AND rc.transStage <> 4) " +
           "    AND NOT EXISTS (SELECT 1 FROM ArTransDetails rd, ArTransDetails rx2, ArTransHeader rhx2 " +
           "        WHERE rd.companyId = ar.companyId AND rd.status = 1 AND rd.arTransHeaderId = ar.id " +
           "        AND rx2.companyId = ar.companyId AND rx2.status = 1 AND rx2.referenceItemId = rd.id " +
           "        AND rx2.referenceItemId <> rx2.id AND rx2.arTransHeaderId <> ar.id " +
           "        AND rhx2.id = rx2.arTransHeaderId AND rhx2.companyId = ar.companyId AND rhx2.status = 1 " +
           "        AND rhx2.cancelStatus = 0 AND rhx2.transStage <> 4) " +
           "    AND NOT EXISTS (SELECT 1 FROM ArTransDetails rd2, ApTransDetails ax2, ApTransHeader ahx2 " +
           "        WHERE rd2.companyId = ar.companyId AND rd2.status = 1 AND rd2.arTransHeaderId = ar.id " +
           "        AND ax2.companyId = ar.companyId AND ax2.status = 1 AND ax2.referenceItemId = rd2.id " +
           "        AND ax2.referenceItemId <> ax2.id AND ax2.apTransHeaderId <> ar.id " +
           "        AND ahx2.id = ax2.apTransHeaderId AND ahx2.companyId = ar.companyId AND ahx2.status = 1 " +
           "        AND ahx2.cancelStatus = 0 AND ahx2.transStage <> 4))) " +
           "AND (tp.referenceTransaction <> 'GL' OR EXISTS (SELECT 1 FROM GlTransHeader gl " +
           "    WHERE gl.id = tp.referenceTransactionId AND gl.companyId = tp.companyId AND gl.status = 1 " +
           "    AND gl.transactionStage = 3 AND COALESCE(gl.cancelStatus, 0) = 0 " +
           "    AND NOT EXISTS (SELECT 1 FROM GlTransHeader gc WHERE gc.companyId = gl.companyId AND gc.status = 1 " +
           "        AND gc.cancelFromId = gl.id AND gc.transactionStage <> 4) " +
           "    AND NOT EXISTS (SELECT 1 FROM GlTransHeader ga WHERE ga.companyId = gl.companyId AND ga.status = 1 " +
           "        AND ga.editFromId = gl.id AND ga.transactionStage <> 4 " +
           "        AND COALESCE(ga.cancelStatus, 0) <> 2))) " +
           "AND (tp.referenceTransaction <> 'TREASURY_HEADER' OR EXISTS (SELECT 1 FROM TreasuryHeader th " +
           "    WHERE th.id = tp.referenceTransactionId AND th.companyId = tp.companyId AND th.status = 1 " +
           "    AND th.transactionStage = 3 AND COALESCE(th.cancelStatus, 0) = 0 " +
           "    AND NOT EXISTS (SELECT 1 FROM TreasuryHeader thc WHERE thc.companyId = th.companyId AND thc.status = 1 " +
           "        AND thc.cancelFromId = th.id AND thc.transactionStage <> 4))) " +
           "ORDER BY COALESCE(tp.postingDate, tp.docDate) DESC, tp.id DESC")
    Page<TreasuryPayment> listCancelableDocuments(
            @Param("companyId") Long companyId,
            @Param("treasuryType") Integer treasuryType,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            Pageable pageable
    );

    void deleteById(Long id);
}
