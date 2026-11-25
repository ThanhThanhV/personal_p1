package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.*;
import java.time.*;
import java.util.*;

public interface GlTransDetailsRepo extends BaseRepo<GlTransDetails, Long> {

    List<GlTransDetails> findByCompanyId(Long companyId);

    Optional<GlTransDetails> findByCompanyIdAndId(long cid, Long id);

    List<GlTransDetails> findByCompanyIdAndGlTransHeaderIdAndStatus(long cid, Long transHeaderId, Integer status);

    List<GlTransDetails> findByCompanyIdAndGlTransHeaderIdInAndStatus(long cid, List<Long> ids, Integer status);

    Optional<GlTransDetails> findByCompanyIdAndReferenceItemIdAndStatus(Long cid, Long referenceItemId, Integer status);

    List<GlTransDetails> findAllByCompanyIdAndReferenceItemIdAndStatus(Long cid, Long referenceItemId, Integer status);

    List<GlTransDetails> findAllByCompanyIdAndGlTransHeaderIdAndStatusOrderByDescriptionAscRecordTypeAsc(Long cid, Long transactionHeaderId, Integer status);

    List<GlTransDetails> findAllByCompanyIdAndGlTransHeaderId(Long cid, Long transactionHeaderId);

    void deleteByGlTransHeaderId(Long glTransHeaderId);

    @Query(value = "select ti " +
            " from GlTransDetails ti " +
            " where (ti.companyId = :companyId) " +
            " and (ti.status = :status or -1 = :status) "
    )
    List<GlTransDetails> getAll(
            @Param("companyId") Long cid
            , @Param("status") Integer status);


    @Query(value = "select t1" +
            " from GlTransDetails t1 " +
            " where (t1.companyId = :companyId)" +
            " and t1.status = 1 " +
            " and t1.glTransHeaderId = :glTransHeaderId " +
            " and t1.id not in :inactiveIds "
    )
    List<GlTransDetails> getInactiveGldetails(
            @Param("companyId") Long companyId,
            @Param("glTransHeaderId") Long glTransHeaderId,
            @Param("inactiveIds") ArrayList<Long> inactiveIds
    );

    List<GlTransDetails> findAllByCompanyIdAndGlTransHeaderIdInAndStatus(Long cid, List<Long> transactionHeaderIds, Integer status);
    List<GlTransDetails> findAllByCompanyIdAndGlTransHeaderIdIn(Long cid, List<Long> transactionHeaderIds);

    List<GlTransDetails> findAllByCompanyIdAndStatusAndTaxId(Long cid, Integer status, Long taxId);

    @Query(value = "select count(*) " +
            "from GlTransDetails t1 " +
            "where t1.companyId = :cid " +
            "and t1.accountId = :accountId"
    )
    Long countByAccountId(@Param("cid") Long cid, @Param("accountId") Long accountId);

    @Query("select g from GlTransDetails g " +
            "inner join GlTransHeader gl on " +
            "g.glTransHeaderId = gl.id where " +
            "g.companyId = :cid and " +
            "gl.status = :status and " +
            "gl.transactionTypeId = :transactionId and " +
            "g.accountId in :accountIds")
    List<GlTransDetails> getByAccountIdAndTransactionId(
            @Param("cid") Long cid,
            @Param("status") Integer status,
            @Param("accountIds") List<Long> accountIds,
            @Param("transactionId") Long transactionId);

    List<GlTransDetails> findAllByCompanyIdAndStatusAndReferenceItemIdInOrIdIn(Long cid, Integer status, Set<Long> referenceIds, Set<Long> ids);

    List<GlTransDetails> findAllByCompanyIdAndIdInAndStatus(Long cid, List<Long> ids, Integer status);

    @Query("select g from GlTransDetails g " +
            "where g.companyId = :cid and " +
            "g.status = :status and " +
            "(g.id in (:ids) or (g.referenceItemId in (:referenceItemIds))) ")
    List<GlTransDetails> getByAccountIdByAccountIdAndReferenceItemIds (
            @Param("cid") Long cid,
            @Param("status") Integer status,
            @Param("ids") List<Long> accountIds,
            @Param("referenceItemIds") List<Long> referenceItemIds);

    @Query(value = "SELECT SUM(gtd.transaction_amount) FROM {h-schema}gl_trans_details gtd " +
            "LEFT JOIN md_service.erp_account a ON gtd.account_id = a.id " +
            "WHERE a.account_code = :accountCode AND gtd.gl_trans_header_id = :id AND gtd.company_id = :cid AND gtd.status = :status", nativeQuery = true)
    BigDecimal findAllTransactionAmountByGlTransHeaderIdAndStatus(
            @Param("id") Long id,
            @Param("accountCode") String accountCode,
            @Param("cid") Long cid,
            @Param("status") int entityActive);

//    @Query(value = "select  * from erp_md_service.account a  where a.company_id =:cid and a.status=1", nativeQuery = true)
//    List<Map<String, Object>> findAllAccountByCompanyId(@Param("cid") Long cid);

    Optional<List<GlTransDetails>> findAllByCompanyIdAndGlTransHeaderIdAndAccountIdAndStatus(
            @Param("companyId") Long companyId,
            @Param("glTransHeaderId") Long glTransHeaderId,
            @Param("accountId") Long accountId,
            @Param("status") int status
    );

    @Query("select g from GlTransDetails g " +
            "inner join GlTransHeader gl on " +
            "g.glTransHeaderId = gl.id where " +
            "g.companyId = :cid and " +
            "gl.postingType = 1 and " +
            "gl.status = 1 and " +
            "g.status = 1 and " +
            "gl.periodId = :periodId and " +
            "g.accountId in :accountIds and " +
            "gl.transactionStage = :transactionStage")
    List<GlTransDetails> getByPeriodIdAndAccountIdsAndTransactionStage(
            @Param("cid") Long cid,
            @Param("accountIds") List<Long> accountIds,
            @Param("periodId") Long periodId,
            @Param("transactionStage") Integer stage);

    @Query("""
SELECT DISTINCT d1
FROM GlTransDetails d1
JOIN GlTransDetails d2
   ON d2.glTransHeaderId = d1.glTransHeaderId
   AND d2.id <> d1.id

JOIN GlTransHeader h ON h.id = d1.glTransHeaderId

WHERE h.companyId = :cid
  AND h.periodId IN :periodIds
  AND d1.accountId IN :accountIds
  AND (:refAccountIds IS NULL OR d2.accountId IN :refAccountIds)
""")
    List<GlTransDetails> findByAccountAndCounter(
            @Param("cid") Long cid,
            @Param("periodIds") List<Long> periodIds,
            @Param("accountIds") List<Long> accountIds,
            @Param("refAccountIds") List<Long> refAccountIds
    );

    @Query("select COALESCE(SUM(CASE WHEN d.recordType = 1 THEN d.localAmount ELSE 0 END) - SUM(CASE WHEN d.recordType = 2 THEN d.localAmount ELSE 0 END), 0) " +
            "from GlTransDetails d " +
            "where d.companyId = :companyId " +
            "and d.status = 1 " +
            "and d.accountId in :accountIds " +
            "and exists (" +
            "   select h.id from GlTransHeader h " +
            "   where h.id = d.glTransHeaderId " +
            "   and h.companyId = :companyId " +
            "   and h.status = 1 " +
            "   and h.transactionStage = 3 " +
            "   and (h.cancelStatus is null or h.cancelStatus = 0) " +
            "   and h.postingDate < :date" +
            ")")
    BigDecimal calculateActualCashBalance(
            @Param("companyId") Long companyId,
            @Param("accountIds") List<Long> accountIds,
            @Param("date") Instant date
    );

    /**
     * B3.2 (mrp-service, gia thanh SX) - danh sach chung tu/but toan GL cac TK 621/622/627 DA DUYET
     * (transactionStage=3, xem Constants.STATE.approve) trong khoang [fromDate,toDate] - toDate tinh
     * CA bien vi mrp-service gui toDate = 23:59:59 ngay cuoi ky (CostingPeriodUtils.endOf), but toan
     * hach toan dung 23:59:59 cuoi thang (vd khau hao) khong duoc bi loai. accountCode
     * da resolve qua md_service.erp_account. recordType = Constants.TRANSACTION_RECORD_TYPE_DEBIT (1,
     * No) / TRANSACTION_RECORD_TYPE_CREDIT (2, Co). documentTypeId chua resolve ten o day (goi
     * ErpMdModuleService o tang Service, xem GlTransHeaderService#searchCostEntries) vi day la HTTP
     * call sang md-service, khong lam duoc trong native query. Chi tra du lieu tho (chung tu da
     * duyet) - KHONG gom/xu ly gi them; viec tong hop theo costCenter/CostPool la cua mrp-service
     * (dung costPool da khai bao ben do, xem SharedGlCostEntryApi).
     */
    @Query(value = """
        SELECT
            gtd.gl_trans_header_id AS glTransHeaderId,
            gtd.id AS glTransDetailId,
            gth.document_number AS documentNumber,
            gth.document_type_id AS documentTypeId,
            gtd.description AS description,
            a.account_code AS accountCode,
            gtd.local_amount AS amount,
            gtd.record_type AS recordType
        FROM {h-schema}gl_trans_details gtd
        JOIN {h-schema}gl_trans_header gth ON gth.id = gtd.gl_trans_header_id
        JOIN md_service.erp_account a ON a.id = gtd.account_id
        WHERE gtd.company_id = :cid
          AND gtd.status = 1
          AND gth.status = 1
          AND gth.transaction_stage = 3
          AND (gth.cancel_status IS NULL OR gth.cancel_status = 0)
          AND gth.posting_date >= :fromDate
          AND gth.posting_date <= :toDate
          AND (a.account_code LIKE '621%' OR a.account_code LIKE '622%' OR a.account_code LIKE '627%')
        ORDER BY gth.posting_date, gtd.id
        """, nativeQuery = true)
    List<GlCostEntryProjection> searchCostEntries(
            @Param("cid") Long cid,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate);

    @Query("SELECT COALESCE(SUM(d.localAmount), 0) FROM GlTransDetails d " +
           "WHERE d.companyId = :companyId AND d.status = 1 " +
           "AND EXISTS (" +
           "   SELECT h.id FROM GlTransHeader h " +
           "   WHERE h.id = d.glTransHeaderId AND h.companyId = :companyId " +
           "   AND h.status = 1 AND h.transactionStage = 3 " +
           "   AND (h.cancelStatus is null or h.cancelStatus = 0) " +
           "   AND (:cashflowTypeId IS NULL OR h.cashflowTypeId = :cashflowTypeId OR d.cashflowTypeId = :cashflowTypeId) " +
           "   AND h.postingDate >= :fromDate AND h.postingDate <= :toDate" +
           ")")
    BigDecimal sumActualAmountByCashflowType(
            @Param("companyId") Long companyId,
            @Param("cashflowTypeId") Long cashflowTypeId,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );
}

