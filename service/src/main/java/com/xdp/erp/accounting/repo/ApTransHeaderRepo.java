package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.ApUpdateAccountHistoryDTO;
import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.lib.repo.BaseRepo;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.time.*;
import java.util.*;

public interface ApTransHeaderRepo extends BaseRepo<ApTransHeader, Long> {

    @Query(value = "select company_name, address from md_service.erp_company_code where company_id = :cid limit 1", nativeQuery = true)
    List<Object[]> getCompanyInfo(@Param("cid") Long cid);

    Optional<ApTransHeader> findByCompanyIdAndPrintFormatNumber(Long companyId, String printFormatNumber);

    Optional<ApTransHeader> findFirstByCompanyIdAndStatusAndReferenceDocument(Long cid, Integer status, String referenceDocument);

//    List<ApTransHeader> findAllByCompanyIdAndStatusAndProcessInstanceId(Long cid, Integer status, Long id);

    Optional<ApTransHeader> findByCompanyIdAndId(long cid, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from ApTransHeader h where h.companyId = :cid and h.id = :id")
    Optional<ApTransHeader> findByCompanyIdAndIdForUpdate(
            @Param("cid") Long cid,
            @Param("id") Long id
    );

    /** Id chứng từ hiệu lực theo lô (keyset theo id), dùng cho HeaderClearingService.recalcAll. */
    @Query("select h.id from ApTransHeader h where h.companyId = :cid and h.status = 1 and h.id > :afterId order by h.id")
    List<Long> findActiveIdsAfter(@Param("cid") Long cid, @Param("afterId") Long afterId, Pageable pageable);

    /** Chứng từ đã duyệt chưa được HeaderClearingService tính (payable_base_amount null), theo lô (keyset theo id). */
    @Query("select h.id from ApTransHeader h where h.companyId = :cid and h.status = 1 and h.transStage = 3 " +
            "and h.payableBaseAmount is null and h.id > :afterId order by h.id")
    List<Long> findUncalculatedIdsAfter(@Param("cid") Long cid, @Param("afterId") Long afterId, Pageable pageable);

    /**
     * Dòng phải trả (Có) của hoá đơn NCC đã duyệt, chưa huỷ, còn mở - nguồn cho màn "Danh sách hoá đơn cần thanh toán".
     * Số đã thanh toán tính riêng qua ClearingBalanceService.
     */
    @Query(
            value = """
                    SELECT
                        atd.id                 AS item_id,
                        ath.id                 AS ap_header_id,
                        ath.ap_doc_type        AS ap_doc_type,
                        ath.document_number    AS document_number,
                        inv.id                 AS invoice_id,
                        inv.invoice_number     AS invoice_number,
                        inv.invoice_date       AS invoice_date,
                        ath.doc_date           AS doc_date,
                        ath.posting_date       AS posting_date,
                        atd.due_date           AS due_date,
                        coalesce(atd.description, ath.description) AS description,
                        atd.vendor_id          AS vendor_id,
                        atd.account_id         AS account_id,
                        ath.from_currency_id   AS currency_id,
                        ath.exchange_rate_id   AS exchange_rate_id,
                        ath.exchange_rate      AS exchange_rate,
                        atd.base_amount        AS base_amount,
                        atd.local_amount       AS local_amount
                    FROM {h-schema}ap_trans_header ath
                    INNER JOIN {h-schema}ap_trans_details atd ON atd.ap_trans_header_id = ath.id
                    LEFT JOIN {h-schema}invoice inv ON inv.id = (
                        SELECT i.id FROM {h-schema}invoice i
                        WHERE i.trans_header_id = ath.id AND i.company_id = :cid AND i.status = 1
                        ORDER BY i.id LIMIT 1)
                    WHERE ath.company_id = :cid
                      AND ath.status = 1
                      AND ath.trans_stage = 3
                      AND coalesce(ath.cancel_status, 0) = 0
                      AND coalesce(ath.is_payment_block, false) = false
                      AND ath.ap_doc_type IN :types
                      AND atd.company_id = :cid
                      AND atd.status = 1
                      AND atd.record_type = 2
                      AND atd.clearing_status = 1
                      AND atd.block_status = 1
                      AND (atd.reference_item_id IS NULL OR atd.reference_item_id = atd.id
                           OR (NOT EXISTS (SELECT 1 FROM {h-schema}ap_trans_details r WHERE r.id = atd.reference_item_id)
                               AND NOT EXISTS (SELECT 1 FROM {h-schema}ar_trans_details r WHERE r.id = atd.reference_item_id)))
                      AND atd.account_id IN :accountIds
                      AND (0 IN :vendorIds OR atd.vendor_id IN :vendorIds)
                      AND (:currencyId = 0 OR ath.from_currency_id = :currencyId)
                      AND (CAST(:fromDate AS timestamptz) IS NULL OR ath.doc_date >= CAST(:fromDate AS timestamptz))
                      AND (CAST(:toDate AS timestamptz) IS NULL OR ath.doc_date < CAST(:toDate AS timestamptz))
                      AND (CAST(:dueFromDate AS timestamptz) IS NULL OR atd.due_date >= CAST(:dueFromDate AS timestamptz))
                      AND (CAST(:dueToDate AS timestamptz) IS NULL OR atd.due_date < CAST(:dueToDate AS timestamptz))
                      AND (CAST(:keyword AS text) IS NULL
                           OR lower(coalesce(ath.document_number, '')) LIKE lower('%' || CAST(:keyword AS text) || '%') ESCAPE '\\'
                           OR lower(coalesce(inv.invoice_number, '')) LIKE lower('%' || CAST(:keyword AS text) || '%') ESCAPE '\\'
                           OR lower(coalesce(atd.description, ath.description, '')) LIKE lower('%' || CAST(:keyword AS text) || '%') ESCAPE '\\')
                    ORDER BY coalesce(inv.invoice_date, ath.doc_date) DESC NULLS LAST, atd.id DESC
                    """,
            nativeQuery = true
    )
    List<Map<String, Object>> listInvoicesToPay(
            @Param("cid") Long cid
            , @Param("types") List<Integer> types
            , @Param("accountIds") List<Long> accountIds
            , @Param("vendorIds") List<Long> vendorIds
            , @Param("currencyId") Long currencyId
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
            , @Param("dueFromDate") Instant dueFromDate
            , @Param("dueToDate") Instant dueToDate
            , @Param("keyword") String keyword
    );

    // Chứng từ huỷ (cancelStatus = 1) chưa bị từ chối của chứng từ gốc rootDocumentNumber trong kỳ periodId
    boolean existsByCompanyIdAndStatusAndRootDocumentNumberAndPeriodIdAndCancelStatusAndTransStageNot(
            Long cid, Integer status, String rootDocumentNumber, Long periodId, Integer cancelStatus, Integer transStage);

    // Chứng từ đủ điều kiện huỷ hàng loạt: tương đương ApTransHeaderService.checkCancel
    @Query(value = " select th from ApTransHeader th " +
            " where th.status = 1 " +
            " and th.companyId = :companyId " +
            " and th.transStage = :approvedStage " +
            " and (th.cancelStatus is null or th.cancelStatus = :cancelStatusNormal) " +
            " and (cast(:fromDate as timestamp) is null or th.postingDate >= :fromDate)" +
            " and (cast(:toDate as timestamp) is null or th.postingDate < :toDate)" +
            // đã có chứng từ huỷ chưa bị từ chối
            " and not exists (select 1 from ApTransHeader c " +
            "       where c.companyId = th.companyId and c.status = 1 " +
            "       and c.rootDocumentNumber = th.documentNumber and c.periodId = th.periodId " +
            "       and c.cancelStatus = :cancelStatusOpen and c.transStage <> :rejectStage) " +
            // chứng từ đã được thanh toán/cấn trừ bởi chứng từ AP khác còn hiệu lực
            " and not exists (select 1 from ApTransDetails d, ApTransDetails x, ApTransHeader hx " +
            "       where d.companyId = th.companyId and d.status = 1 and d.apTransHeaderId = th.id " +
            "       and x.companyId = th.companyId and x.status = 1 and x.referenceItemId = d.id " +
            "       and x.referenceItemId <> x.id and x.apTransHeaderId <> th.id " +
            "       and hx.id = x.apTransHeaderId and hx.companyId = th.companyId and hx.status = 1 " +
            "       and hx.cancelStatus = :cancelStatusNormal and hx.transStage <> :rejectStage) " +
            // chứng từ đã được thanh toán/cấn trừ bởi chứng từ AR khác còn hiệu lực
            " and not exists (select 1 from ApTransDetails d, ArTransDetails x, ArTransHeader hx " +
            "       where d.companyId = th.companyId and d.status = 1 and d.apTransHeaderId = th.id " +
            "       and x.companyId = th.companyId and x.status = 1 and x.referenceItemId = d.id " +
            "       and x.referenceItemId <> x.id and x.arTransHeaderId <> th.id " +
            "       and hx.id = x.arTransHeaderId and hx.companyId = th.companyId and hx.status = 1 " +
            "       and hx.cancelStatus = :cancelStatusNormal and hx.transStage <> :rejectStage) " +
            " order by th.postingDate desc, th.id desc ")
    Page<ApTransHeader> listCancelableDocuments(
            @Param("companyId") Long cid
            , @Param("approvedStage") Integer approvedStage
            , @Param("rejectStage") Integer rejectStage
            , @Param("cancelStatusNormal") Integer cancelStatusNormal
            , @Param("cancelStatusOpen") Integer cancelStatusOpen
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
            , Pageable pageable
    );

    List<ApTransHeader> findByCompanyIdAndDocumentNumber(Long cid, String documentNumber);

//    Optional<ApTransHeader> findByCompanyIdAndProcessInstanceId(Long cid, Long id);

    List<ApTransHeader> findByCompanyIdAndDocumentNumberAndPeriodId(Long cid, String documentNumber, Long periodId);

    Optional<ApTransHeader> findByCompanyIdAndDocumentNumberAndStatus(Long cid, String documentNumber, Integer status);
    Optional<ApTransHeader> findByCompanyIdAndDocumentNumberAndPeriodIdAndStatus(Long cid, String documentNumber, Long periodId, Integer status);

    Optional<ApTransHeader> findByCompanyIdAndClearingHeaderId(Long cid, Long id);

    List<ApTransHeader> findByCompanyIdAndClearingHeaderIdAndIdIsNot(Long cid, Long clearingHeaderId, Long id);

    Optional<ApTransHeader> findByCompanyIdAndDocumentNumberAndIdIsNotAndStatus(Long cid, String documentNumber, Long id, Integer status);
    Optional<ApTransHeader> findByCompanyIdAndDocumentNumberAndPeriodIdAndIdIsNotAndStatus(Long cid, String documentNumber, Long periodId, Long id, Integer status);

    List<ApTransHeader> findByTransStage(Integer stage);

    List<ApTransHeader> findByCompanyIdAndVendorIdAndStatus(Long cid, Long vendorId, Integer status);

    List<ApTransHeader> findByCompanyIdAndVendorIdInAndStatus(Long cid, List<Long> vendorIds, Integer status);

    Long countByCompanyIdAndIdLessThanEqual(long cid, Long id);

    Long countByCompanyIdAndSalePersonIdInAndStatus(Long cid, List<Long> salePersonIds, Integer status);

    Long countByCompanyIdAndExchangeRateIdInAndStatus(Long cid, List<Long> exchangeRateIds, Integer status);

    @Query(
            value = "select ap " +
                    "from ApTransHeader ap " +
                    "where (ap.companyId = :companyId) " +
                    "and (ap.vendorId = :vendorId) " +
                    "and (ap.transStage in :transStage or 0 in :transStage) " +
                    " and (cast(:fromDate as timestamp) is null or ap.postingDate >= :fromDate)" +
                    " and (cast(:toDate as timestamp) is null or ap.postingDate < :toDate)" +
                    "and (lower(concat(coalesce(ap.documentNumber, ''), ' ', coalesce(ap.printFormatNumber, ''), ' ', coalesce(ap.description, ''))) " +
                    "like lower(concat('%', :search, '%')) " +
                    "or COALESCE(:search, '#') = '#') " +
                    "and ap.status = 1 " +
                    "order by ap.postingDate desc"
    )
    List<ApTransHeader> listByCompanyIdAndVendorId(
            @Param("companyId") Long cid,
            @Param("vendorId") Long vendorId,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("search") String search,
            @Param("transStage") List<Integer> transStage
    );

    @Query(
            value = "select ap " +
                    "from ApTransHeader ap " +
                    "join ApTransDetails atd on ap.id = atd.apTransHeaderId " +
                    "where (ap.companyId = :companyId) " +
                    "and atd.accountId in :accountIds " +
                    "and (ap.vendorId in :vendorIds or (COALESCE(:vendorIds, '1') = '1') ) " +
                    "and (ap.transStage in :transStage or (COALESCE(:transStage, '1') = '1') ) " +
                    "and (ap.transactionTypeId in :transactionTypeIds or (COALESCE(:transactionTypeIds, '1') = '1') ) " +
                    "and (:cancelStatusEmpty = true or ap.cancelStatus in :cancelStatus) " +
                    "and (:apDocType IS NULL OR ap.apDocType = :apDocType) " +
                    " and (cast(:fromDate as timestamp) is null or ap.postingDate >= :fromDate)" +
                    " and (cast(:toDate as timestamp) is null or ap.postingDate < :toDate)" +
                    "and ( lower(concat( " +
                    "       coalesce(ap.documentNumber, ''), " +
                    "       coalesce(ap.printFormatNumber,''), " +
                    "       coalesce(ap.description, ''), " +
                    "       coalesce(ap.referenceDocument, '') " +
                    "     )) like lower(concat('%',:search,'%')) " +
                    "     or exists (select 1 " +
                    "                from Invoice i " +
                    "                where i.transHeaderId = ap.id " +
                    "                   and i.status = 1 " +
                    "                   and lower(i.invoiceNumber) like lower(concat('%',:search,'%'))) " +
                    "     or (coalesce(:search, '#') = '#') ) " +
                    "and ap.status = 1 " +
                    "              AND (:statusWork = -1" +
                    "                    OR (:statusWork = 0 AND ap.createBy = :uid)" +
                    "                    OR (:statusWork IN (1, 2)" +
                    "                        AND (EXISTS (SELECT 1 FROM WorkflowTask wt" +
                    "                            JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId" +
                    "                            WHERE  wt.rootId = ap.id " +
                    "                            AND wi.involveType = 'user'" +
                    "                            AND wi.role = 'responsible'" +
                    "                                AND wi.involveId = :uid" +
                    "                                AND ((:statusWork = 1 AND wt.status = 0) " +
                    "                                    OR (:statusWork = 2 AND wt.status IN (1, 3)))))" +
                    "                              OR exists (select 1 from WorkflowTask wt" +
                    "                            inner join WorkflowTaskInvolve wi on wt.id = wi.taskId" +
                    "                            inner join WorkflowGroup wg on wi.involveId = wg.code and wg.companyId = :companyId" +
                    "                                       where wt.rootId = ap.id" +
                    "                                         and wi.involveType = 'group'" +
                    "                                         and wi.role = 'responsible'" +
                    "                                         and function('array_position', wg.involveIds, :uid) is not null" +
                    "                                         and ((:statusWork = 1 AND wt.status = 0) " +
                    "                                             OR (:statusWork = 2 AND wt.status IN (1, 3))))   ))" +
                    "order by ap.postingDate desc, ap.createDate desc"
    )
    List<ApTransHeader> listByCompanyIdAndVendorIds(
            @Param("companyId") Long cid,
            @Param("vendorIds") List<Long> vendorIds,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("transStage") List<Integer> transStage,
            @Param("transactionTypeIds") List<Long> transactionTypeIds,
            @Param("cancelStatus") List<Integer> cancelStatus,
            @Param("cancelStatusEmpty") boolean cancelStatusEmpty,
            @Param("search") String search,
            @Param("apDocType") Integer apDocType,
            @Param("statusWork") Integer statusWork,
            @Param("uid") String uid,
            @Param("accountIds") List<Long> accountIds

    );

    @Query(
            value = "select ap " +
                    "from ApTransHeader ap " +
                    "where (ap.companyId = :companyId) " +
                    "and (ap.vendorId in :vendorIds or (COALESCE(:vendorIds, '1') = '1') ) " +
                    "and (ap.transStage in :transStage or (COALESCE(:transStage, '1') = '1') ) " +
                    " and (cast(:fromDate as timestamp) is null or ap.postingDate >= :fromDate)" +
                    " and (cast(:toDate as timestamp) is null or ap.postingDate < :toDate)" +
                    "and (lower(concat(coalesce(ap.documentNumber, ''), ' ', coalesce(ap.printFormatNumber, ''), ' ', coalesce(ap.description, ''))) " +
                    "like lower(concat('%', :search, '%')) " +
                    "or COALESCE(:search, '#') = '#') " +
                    "and ap.status = 1 " +
                    "order by ap.postingDate desc"
    )
    Page<ApTransHeader> getPageByCompanyIdAndVendorIds(
            @Param("companyId") Long cid,
            @Param("vendorIds") List<Long> vendorIds,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("transStage") List<Integer> transStage,
            @Param("search") String search,
            Pageable pageable
    );


    @Query(value = "select a " +
            " from ApTransHeader a " +
            " where (a.companyId = :companyId) " +
            " and (a.status = 1) " +
            " and (a.vendorId in :vendorIds or 0 in :vendorIds) " +
            " and a.apDocType in :types " +
            " and a.transStage = 3" +
            " and a.isPaymentBlock = false" +
            " and (a.fromCurrencyId = :currencyId or 0 = :currencyId) " +
            " and (cast(:fromDate as timestamp) is null or a.postingDate >= :fromDate) " +
            " and (cast(:toDate as timestamp) is null or a.postingDate < :toDate)"    )
    List<ApTransHeader> listByVendorId(
            @Param("companyId") Long cid
            , @Param("vendorIds") List<Long> vendorId
            , @Param("types") List<Integer> types
            , @Param("currencyId") Long currencyId
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
    );

    // Bản gộp (header + details + invoice) của listByVendorId ở trên, dùng cho
    // ApTransHeaderService#listByVendorIdAndType: đẩy keyword/maxAmount xuống DB bằng 1 native
    // query thay vì load hết rồi filter trong Java.
    @Query(
            value = """
                    SELECT
                        ath.id                    AS ap_header_id,
                        ath.transaction_type_id   AS transaction_type_id,
                        ath.reference_document     AS reference_document,
                        ath.doc_date                AS doc_date,
                        ath.base_line_date          AS base_line_date,
                        ath.document_type_id         AS document_type_id,
                        atd.invoice_id                AS invoice_id,
                        inv.invoice_number             AS invoice_number,
                        ath.trans_stage                 AS trans_stage,
                        ath.document_number              AS document_number,
                        ath.posting_date                  AS posting_date,
                        atd.due_date                        AS due_date,
                        ath.vendor_id                        AS vendor_id,
                        ath.exchange_rate_id                  AS exchange_rate_id,
                        ath.exchange_rate                      AS exchange_rate,
                        ath.term_id                             AS term_id,
                        ath.sob_id                               AS sob_id,
                        atd.account_id                            AS account_id,
                        atd.base_amount                            AS base_amount,
                        atd.local_amount                            AS local_amount,
                        atd.description                              AS description,
                        ath.ap_doc_type                               AS ap_doc_type,
                        atd.clearing_status                           AS clearing_status,
                        ath.is_clearing                                AS is_clearing,
                        ath.from_currency_id                            AS from_currency_id,
                        atd.id                                           AS item_id,
                        ath.print_format_number                          AS print_format_number,
                        ath.print_format_id                               AS print_format_id
                    FROM {h-schema}ap_trans_header ath
                    INNER JOIN {h-schema}ap_trans_details atd ON atd.ap_trans_header_id = ath.id
                    LEFT JOIN {h-schema}invoice inv ON inv.trans_header_id = ath.id AND inv.company_id = :cid AND inv.status = :status
                    WHERE ath.company_id = :cid
                      AND ath.status = :status
                      AND ath.vendor_id IN :vendorIds
                      AND ath.ap_doc_type IN :types
                      AND ath.trans_stage = 3
                      AND ath.is_payment_block = false
                      AND (ath.from_currency_id = :currencyId OR :currencyId = 0)
                      AND (CAST(:fromDate AS timestamptz) IS NULL OR ath.posting_date >= CAST(:fromDate AS timestamptz))
                      AND (CAST(:toDate AS timestamptz) IS NULL OR ath.posting_date < CAST(:toDate AS timestamptz))
                      AND atd.company_id = :cid
                      AND atd.account_id IN :accountIds
                      AND atd.status = :status
                      AND atd.block_status = :blockStatus
                      AND atd.clearing_status = :clearingStatusOpen
                      AND atd.vendor_id = ath.vendor_id
                      AND (CAST(:keyword AS text) IS NULL OR CAST(:keyword AS text) = ''
                           OR lower(coalesce(ath.document_number, '')) LIKE lower('%' || CAST(:keyword AS text) || '%') ESCAPE '\\'
                           OR lower(coalesce(atd.description, '')) LIKE lower('%' || CAST(:keyword AS text) || '%') ESCAPE '\\'
                      )
                      AND (CAST(:maxAmount AS numeric) IS NULL OR atd.base_amount <= CAST(:maxAmount AS numeric))
                    ORDER BY ath.posting_date DESC, ath.id DESC, atd.id ASC
                    """,
            nativeQuery = true
    )
    List<Map<String, Object>> listByVendorIdAndType(
            @Param("cid") Long cid
            , @Param("vendorIds") List<Long> vendorIds
            , @Param("types") List<Integer> types
            , @Param("accountIds") List<Long> accountIds
            , @Param("currencyId") Long currencyId
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
            , @Param("status") Integer status
            , @Param("blockStatus") Integer blockStatus
            , @Param("clearingStatusOpen") Integer clearingStatusOpen
            , @Param("keyword") String keyword
            , @Param("maxAmount") BigDecimal maxAmount
    );

    /**
     * Thanh toán theo hoá đơn (docs/thanh-toan-theo-hoa-don.md): mỗi chứng từ còn công nợ mở 1 dòng, lọc theo trạng thái
     * ở header (clearing_status / block_status do HeaderClearingService tính). Dòng đại diện (rep) = dòng công nợ có id
     * nhỏ nhất của chứng từ - FE dùng item_id làm referenceItemId. signed_* = tổng có dấu các dòng công nợ (để giữ dấu
     * khi trả số còn lại); payable_* / cleared_* để tính số còn lại.
     */
    @Query(
            value = """
                    SELECT
                        ath.id                    AS ap_header_id,
                        ath.transaction_type_id   AS transaction_type_id,
                        ath.reference_document    AS reference_document,
                        ath.doc_date              AS doc_date,
                        ath.base_line_date        AS base_line_date,
                        ath.document_type_id      AS document_type_id,
                        coalesce(rep.invoice_id, inv.id) AS invoice_id,
                        inv.invoice_number        AS invoice_number,
                        ath.trans_stage           AS trans_stage,
                        ath.document_number       AS document_number,
                        ath.posting_date          AS posting_date,
                        rep.due_date              AS due_date,
                        ath.vendor_id             AS vendor_id,
                        ath.exchange_rate_id      AS exchange_rate_id,
                        ath.exchange_rate         AS exchange_rate,
                        ath.term_id               AS term_id,
                        ath.sob_id                AS sob_id,
                        coalesce(ath.payable_account_id, rep.account_id) AS account_id,
                        rep.signed_base           AS signed_base,
                        rep.signed_local          AS signed_local,
                        ath.payable_base_amount   AS payable_base_amount,
                        ath.payable_local_amount  AS payable_local_amount,
                        coalesce(ath.cleared_base_amount, 0)  AS cleared_base_amount,
                        coalesce(ath.cleared_local_amount, 0) AS cleared_local_amount,
                        coalesce(ath.description, rep.description) AS description,
                        ath.ap_doc_type           AS ap_doc_type,
                        ath.clearing_status       AS clearing_status,
                        ath.is_clearing           AS is_clearing,
                        ath.from_currency_id      AS from_currency_id,
                        rep.item_id               AS item_id,
                        ath.print_format_number   AS print_format_number,
                        ath.print_format_id       AS print_format_id
                    FROM {h-schema}ap_trans_header ath
                    JOIN LATERAL (
                        SELECT (array_agg(d.id ORDER BY d.id))[1]          AS item_id,
                               (array_agg(d.account_id ORDER BY d.id))[1]  AS account_id,
                               (array_agg(d.due_date ORDER BY d.id))[1]    AS due_date,
                               (array_agg(d.invoice_id ORDER BY d.id))[1]  AS invoice_id,
                               (array_agg(d.description ORDER BY d.id))[1] AS description,
                               sum(d.base_amount)  AS signed_base,
                               sum(d.local_amount) AS signed_local
                        FROM {h-schema}ap_trans_details d
                        WHERE d.ap_trans_header_id = ath.id
                          AND d.company_id = :cid
                          AND d.status = :status
                          AND d.account_id IN :accountIds
                          AND d.vendor_id = ath.vendor_id
                          AND (d.reference_item_id IS NULL OR d.reference_item_id = d.id
                               OR (NOT EXISTS (SELECT 1 FROM {h-schema}ap_trans_details r WHERE r.id = d.reference_item_id)
                                   AND NOT EXISTS (SELECT 1 FROM {h-schema}ar_trans_details r WHERE r.id = d.reference_item_id)))
                    ) rep ON rep.item_id IS NOT NULL
                    LEFT JOIN {h-schema}invoice inv ON inv.id = (
                        SELECT i.id FROM {h-schema}invoice i
                        WHERE i.trans_header_id = ath.id AND i.company_id = :cid AND i.status = :status
                        ORDER BY i.id LIMIT 1)
                    WHERE ath.company_id = :cid
                      AND ath.status = :status
                      AND ath.vendor_id IN :vendorIds
                      AND ath.ap_doc_type IN :types
                      AND ath.trans_stage = 3
                      AND ath.is_payment_block = false
                      AND ath.clearing_status = :clearingStatusOpen
                      AND ath.block_status = :blockStatus
                      -- Chứng từ có nhiều TK công nợ (dữ liệu cũ / phiếu chi) có payable_account_id null: vẫn hiện, dòng
                      -- đại diện thuộc accountIds (rep ở trên); số còn lại là của cả chứng từ
                      AND (ath.payable_account_id IN :accountIds OR ath.payable_account_id IS NULL)
                      AND coalesce(ath.cancel_status, 0) NOT IN (1, 2)
                      AND (ath.from_currency_id = :currencyId OR :currencyId = 0)
                      AND (CAST(:fromDate AS timestamptz) IS NULL OR ath.posting_date >= CAST(:fromDate AS timestamptz))
                      AND (CAST(:toDate AS timestamptz) IS NULL OR ath.posting_date < CAST(:toDate AS timestamptz))
                      AND (CAST(:keyword AS text) IS NULL OR CAST(:keyword AS text) = ''
                           OR lower(coalesce(ath.document_number, '')) LIKE lower('%' || CAST(:keyword AS text) || '%') ESCAPE '\\'
                           OR lower(coalesce(ath.description, '')) LIKE lower('%' || CAST(:keyword AS text) || '%') ESCAPE '\\'
                           OR lower(coalesce(rep.description, '')) LIKE lower('%' || CAST(:keyword AS text) || '%') ESCAPE '\\'
                           OR lower(coalesce(inv.invoice_number, '')) LIKE lower('%' || CAST(:keyword AS text) || '%') ESCAPE '\\'
                      )
                      AND (CAST(:maxAmount AS numeric) IS NULL
                           OR coalesce(ath.payable_base_amount, 0) - coalesce(ath.cleared_base_amount, 0) <= CAST(:maxAmount AS numeric))
                    ORDER BY ath.posting_date DESC, ath.id DESC
                    """,
            nativeQuery = true
    )
    List<Map<String, Object>> listOpenInvoicesByVendor(
            @Param("cid") Long cid
            , @Param("vendorIds") List<Long> vendorIds
            , @Param("types") List<Integer> types
            , @Param("accountIds") List<Long> accountIds
            , @Param("currencyId") Long currencyId
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
            , @Param("status") Integer status
            , @Param("blockStatus") Integer blockStatus
            , @Param("clearingStatusOpen") Integer clearingStatusOpen
            , @Param("keyword") String keyword
            , @Param("maxAmount") BigDecimal maxAmount
    );

    @Query(value = "select a.id as id " +
            " , a.vendorId as vendorId " +
            ", a.termId as termId  " +
            ", a.transactionTypeId as transactionTypeId  " +
            ", a.documentTypeId as documentTypeId  " +
            ", a.exchangeRateId as exchangeRateId  " +
            ", a.fromCurrencyId as fromCurrencyId  " +
            ", a.exchangeRate as exchangeRate  " +
            ", a.postingType as postingType  " +
            ", a.documentNumber as documentNumber  " +
            ", a.purchaseOrderIds as purchaseOrderIds " +
            ", a.referenceDocument as referenceDocument  " +
            ", a.cancelStatus as cancelStatus  " +
            ", a.rootDocumentNumber as rootDocumentNumber  " +
            ", a.docDate as docDate  " +
            ", a.postingDate as postingDate " +
            ", a.periodId as periodId " +
            ", a.description as description " +
            ", a.createDate as createDate " +
            ", a.baseLineDate as baseLineDate " +
            ", a.isClearing as isClearing " +
            ", a.clearingHeaderId as clearingHeaderId " +
            ", a.apDocType as apDocType " +
            ", a.createBy as createBy " +
            ", a.updateBy as updateBy " +
            ", a.modifiedDate as modifiedDate " +
            ", a.dueDate as dueDate " +
            ", a.sobId as sobId " +
            ", a.transStage as transStage " +
            ", a.debitAmount as debitAmount " +
            ", a.creditAmount as creditAmount " +
//            ", a.processInstanceId as processInstanceId " +
            ", a.processInstanceName as processInstanceName" +
            ", a.type as type " +
            ", a.locale as locale " +
            ", a.state as state " +
            ", i.invoiceNumber as invoiceNo " +
            ", i.invoiceFormat as invoiceFormat " +
            ", i.invoiceSign as invoiceSign " +
            ", a.salePersonId as salePersonId " +
            ", a.internalTransaction as internalTransaction " +
            ", a.internalUnit as internalUnit " +
            ", a.approveBy as approveBy " +
            ", a.approveDate as approveDate " +
            ", a.taxCal as taxCal " +
            ", a.citTaxId as citTaxId " +
            ", a.moduleId as moduleId " +
            ", a.companyId as companyId " +
            ", a.accountBank as accountBank " +
            ", a.isPaymentBlock as isPaymentBlock " +
            ", i.taxCategory as taxCategory " +
            ", i.partnerIssueId as partnerIssueId " +
            ", a.printFormatId as printFormatId " +
            ", a.printFormatNumber as printFormatNumber " +
            ", a.cashflowTypeId as cashflowTypeId " +
//            ", a.processInstanceId as processInstanceId" +
//            ", a.processInstanceName as processInstanceName" +
            " from ApTransHeader a " +
            " left join Invoice i on i.transHeaderId = a.id and i.status = 1 " +
            " where a.status = 1 " +
            " and a.companyId = :companyId" +
            " and (a.transactionTypeId in (:transactionTypeIdsToQuery) or 0 in (:transactionTypeIdsToQuery)) " +
            " and (a.fromCurrencyId in (:fromCurrencyIdsToQuery) or 0 in (:fromCurrencyIdsToQuery)) " +
            " and (a.transStage in (:transactionStagesToQuery) or 0 in (:transactionStagesToQuery)) " +
            " and (a.vendorId = :vendorId or 0 = :vendorId) " +
            " and (cast(:fromDate as timestamp) is null or a.postingDate >= :fromDate)" +
            " and (cast(:toDate as timestamp) is null or a.postingDate < :toDate)" +
            " and (lower(concat(coalesce(a.documentNumber,''), coalesce(a.printFormatNumber,''),coalesce(a.description,''), coalesce(a.referenceDocument, '') ))" +
            " like lower(concat('%',:search,'%')) or coalesce(:search, '#') = '#')"
    )
    Page<Map<String, Object>> search(
            @Param("companyId") Long cid
            , @Param("search") String search
            , @Param("transactionTypeIdsToQuery") List<Long> transactionTypeIdsToQuery
            , @Param("fromCurrencyIdsToQuery") List<Long> fromCurrencyIdsToQuery
            , @Param("transactionStagesToQuery") List<Integer> transactionStagesToQuery
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
            , @Param("vendorId") Long vendorId
            , Pageable pageable
    );

    @Query(value = " select a.id as id " +
            ", a.vendorId as vendorId " +
            ", a.vendorPoId as vendorPoId " +
            ", a.termId as termId  " +
            ", a.transactionTypeId as transactionTypeId  " +
            ", a.documentTypeId as documentTypeId  " +
            ", a.exchangeRateId as exchangeRateId  " +
            ", a.exchangeRateType as exchangeRateType  " +
            ", a.fromCurrencyId as fromCurrencyId  " +
            ", a.exchangeRate as exchangeRate " +
            ", a.postingType as postingType  " +
            ", a.documentNumber as documentNumber  " +
            ", a.purchaseOrderIds as purchaseOrderIds " +
            ", a.referenceDocument as referenceDocument  " +
            ", a.cancelStatus as cancelStatus  " +
            ", a.rootDocumentNumber as rootDocumentNumber  " +
            ", a.docDate as docDate  " +
            ", a.postingDate as postingDate " +
            ", a.periodId as periodId " +
            ", a.description as description " +
            ", a.createDate as createDate " +
            ", a.isClearing as isClearing " +
            ", a.clearingHeaderId as clearingHeaderId " +
            ", a.baseLineDate as baseLineDate " +
            ", a.createBy as createBy " +
            ", a.updateBy as updateBy " +
            ", a.modifiedDate as modifiedDate " +
            ", a.dueDate as dueDate " +
            ", a.sobId as sobId " +
            ", a.salePersonIdReceive as salePersonIdReceive " +
            ", a.houseBankId as houseBankId " +
            ", a.paymentMethod as paymentMethod " +
            ", a.discountAmount as discountAmount " +
            ", a.paymentAmount as paymentAmount " +
            ", a.transStage as transStage " +
            ", a.debitAmount as debitAmount " +
            ", a.creditAmount as creditAmount " +
            ", a.moduleId as moduleId " +
//            ", a.processInstanceId as processInstanceId " +
            ", a.processInstanceName as processInstanceName" +
            ", a.type as type " +
            ", a.locale as locale " +
            ", a.state as state " +
            ", i.invoiceNumber as invoiceNo " +
            ", i.invoiceFormat as invoiceFormat " +
            ", i.invoiceSign as invoiceSign " +
            ", i.invoiceDate as invoiceDate " +
            ", i.url as url " +
            ", a.taxCal as taxCal " +
            ", a.salePersonId as salePersonId " +
            ", a.internalTransaction as internalTransaction " +
            ", a.internalUnit as internalUnit " +
            ", a.approveBy as approveBy " +
            ", a.approveDate as approveDate " +
            ", a.apDocType as apDocType " +
            ", a.vatTaxId as vatTaxId " +
            ", a.citTaxId as citTaxId " +
            ", a.status as status " +
            ", a.accountBank as accountBank " +
            ", a.isPaymentBlock as isPaymentBlock " +
            ", i.taxCategory as taxCategory " +
            ", i.partnerIssueId as partnerIssueId " +
            ", a.isOrderCost as isOrderCost " +
            ", a.printFormatNumber as printFormatNumber " +
            ", a.poType as poType " +
            ", a.printFormatId as printFormatId " +
            ", a.valid as valid " +
            ", a.cashflowTypeId as cashflowTypeId " +
            " from ApTransHeader a " +
            " left join Invoice i on i.transHeaderId = a.id and i.status = 1 " +
            " where a.status = 1 " +
            " and a.companyId = :companyId" +
            " and (a.vendorId = :vendorId or 0 = :vendorId) "

    )
    List<Map<String, Object>> list(
            @Param("companyId") Long cid
            , @Param("vendorId") Long vendorId
    );

    @Query(value = "select ath.id as id " +
            ", ath.apDocType as apDocType " +
            ", ath.documentNumber as documentNumber " +
            " from ApTransHeader ath " +
            " where ath.documentNumber = :documentNumber " +
            " and ath.companyId = :companyId " +
            " and ath.vendorId = :vendorId " +
            " and ath.periodId = :periodId " +
            " and ath.status = 1"
    )
    Optional<Map<String, Object>> findDoctypeFromItem(
            @Param("companyId") Long cid
            , @Param("documentNumber") String documentNumber
            , @Param("vendorId") Long vendorId
            , @Param("periodId") Long periodId
    );

    @Query(value = "select ath.id as id " +
            ", ath.apDocType as apDocType " +
            ", ath.documentNumber as documentNumber " +
            ", ath.vendorId as vendorId" +
            ", ath.periodId as periodId " +
            " from ApTransHeader ath " +
            " where ath.documentNumber in :documentNumbers " +
            " and ath.companyId = :companyId " +
            " and ath.vendorId in :vendorIds " +
            " and ath.status = 1"
    )
    List<Map<String, Object>> listDoctypeFromItem(
            @Param("companyId") Long cid
            , @Param("documentNumbers") List<String> documentNumbers
            , @Param("vendorIds") List<Long> vendorIds
    );

    @Query(value = "select ath " +
            " from ApTransHeader ath " +
            " where ath.companyId = :companyId " +
            " and (ath.vendorId in :vendorIds or 0 in :vendorIds) " +
            " and ath.status = 1" +
            " and ath.transStage = 3" +
            " and ath.cancelStatus = 0" +
//            " and (ath.id in :ids or 0 in :ids) " +
            " and (cast(:toDate as timestamp) is null or ath.postingDate < :toDate)"
    )
    List<ApTransHeader> listByApReport(
            @Param("companyId") Long cid
            , @Param("vendorIds") List<Long> vendorIds
//            , @Param("ids") HashSet<Long> ids
            , @Param("toDate") Instant toDate
    );

    @Query(value = "select ath " +
            " from ApTransHeader ath " +
            " where ath.companyId = :companyId " +
            " and (ath.vendorId in :vendorIds or 0 in :vendorIds) " +
            " and (ath.fiscalYearId in :fiscalYearIds or 0 in :fiscalYearIds) " +
            " and ath.status = 1" +
            " and ath.transStage = 3" +
            " and ath.cancelStatus = 0" +
            " and (cast(:fromDate as timestamp) is null or ath.postingDate >= :fromDate)" +
            " and (cast(:toDate as timestamp) is null or ath.postingDate < :toDate)"
    )
    List<ApTransHeader> listByApHeaderReport(
            @Param("companyId") Long cid
            , @Param("vendorIds") HashSet<Long> vendorIds
            , @Param("fiscalYearIds") List<Long> fiscalYearIds
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
    );

    @Query(value = "select ath.id as apTransHeaderId " +
            ", ath.documentNumber as documentNumber " +
            ", ath.docDate as invoiceDate " +
            ", i.invoiceNumber as invoiceNumber " +
            ", i.taxCategory as taxCategoryId " +
            ", ath.vendorId as vendorId " +
            " from ApTransHeader ath " +
            " inner join Invoice i on i.transHeaderId = ath.id and i.status = 1 " +
            " where ath.companyId = :companyId " +
            " and ath.status = 1" +
            " and ath.transStage = 3" +
            " and ath.cancelStatus = 0" +
            " and ath.apDocType = 1" +
            " and (i.taxCategory in :listTaxCategory or 0 in :listTaxCategory) " +
            " and (cast(:fromDate as timestamp) is null or ath.postingDate >= :fromDate)" +
            " and (cast(:toDate as timestamp) is null or ath.postingDate < :toDate)"
    )

    List<Map<String, Object>> listByApListOfDocumentReport(
            @Param("companyId") Long cid
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
            , @Param("listTaxCategory") List<Integer> listTaxCategory
    );

    @Query(value = "select new com.xdp.erp.accounting.dto.ApUpdateAccountHistoryDTO(" +
            "ath.id" +
            ", ath.companyId" +
            ", ath.createBy" +
            ", ath.vendorId" +
            ", ath.postingDate" +
            ", ath.documentNumber" +
            ", ath.apDocType" +
            ", ath.fromCurrencyId" +
            ", ath.periodId" +
            ", atd.id" +
            ", atd.recordType" +
            ", atd.accountId" +
            ", atd.baseAmount" +
            ", atd.localAmount" +
            ", atd.vendorId) " +
            " from ApTransHeader ath " +
            " inner join ApTransDetails atd on atd.apTransHeaderId = ath.id and atd.status = 1 " +
            " where (ath.vendorId in :vendorIds or 0 in :vendorIds) " +
            " and (ath.periodId in :periodIds or 0 in :periodIds) " +
            " and (atd.accountId in :accountIds or 0 in :accountIds) " +
            " and ath.status = 1" +
            " and ath.transStage = 3" +
            " and ath.cancelStatus = 0"
    )
    List<ApUpdateAccountHistoryDTO> listByApUpdateHistory(
            @Param("vendorIds") List<Long> vendorIds
            , @Param("periodIds") List<Long> periodIds
            , @Param("accountIds") List<Long> accountIds
    );

    List<ApTransHeader> findAllByCompanyIdAndDocumentNumberAndStatus(Long cid, String documentNumber, Integer status);

    List<ApTransHeader> findAllByCompanyIdAndStatusAndIdIn(Long cid, Integer status, List<Long> ids);

    // Dùng cho Sổ quỹ (AccountBalanceService#getDataCashBook): tra chứng từ AP gốc theo TÀI KHOẢN tiền
    // đang báo cáo (join ApTransDetails.accountId) + PERIOD trong khoảng ngày báo cáo, thay vì tra theo
    // GlTransHeader.funcId (không tin cậy). Kết quả được match ngược lại theo documentNumber.
    @Query(value = "select distinct ath from ApTransHeader ath " +
            "inner join ApTransDetails atd on atd.apTransHeaderId = ath.id and atd.status = 1 " +
            "where ath.companyId = :cid " +
            "and ath.status = :status " +
            "and atd.accountId in :accountIds " +
            "and ath.periodId in :periodIds")
    List<ApTransHeader> findByCompanyIdAndAccountIdInAndPeriodIdIn(
            @Param("cid") Long cid,
            @Param("status") Integer status,
            @Param("accountIds") List<Long> accountIds,
            @Param("periodIds") List<Long> periodIds
    );
    List<ApTransHeader> findAllByCompanyIdAndStatusAndIdInAndCancelStatus(Long cid, Integer status, List<Long> ids, Integer cancelStatus);

    List<ApTransHeader> findByCompanyIdAndDocumentNumberInAndStatus(long cid, List<String> documentNumbers, Integer status);

    @Query(value = "select case when count(ath) > 0 then true else false end from ApTransHeader ath " +
            "where ath.companyId = :cid and ath.sobId = :sobId and ath.status = :status")
    Boolean existsByCoaId(
            @Param("cid") Long cid,
            @Param("sobId") Long sobId,
            @Param("status") Integer status);

    @Query(value = "SELECT a.id FROM md_service.erp_account a" +
            " WHERE a.recon_account_type = 3 AND a.id IN :accountIds", nativeQuery = true)
    List<Long> checkCreateAPByAccountId(@Param("accountIds") List<Long> accountIds);

    @Query(value = "select sob.id from md_service.erp_set_of_book sob where sob.is_default = 1 and sob.company_id = :cid",nativeQuery = true)
    Long findSobIdByCid(@Param("cid") Long cid);

    @Query(value = "select er.exchange_rate as exchangerate from md_service.erp_exchange_rate er " +
            "left join md_service.erp_currency c on er.from_currency =c.id " +
            "where  er.company_id  =:cid and er.status=:entityActive and er.from_currency =:fromCurrency",nativeQuery = true)
    Map<String,Object>  findExchangeRateByFromCurrency(@Param("fromCurrency") Long fromCurrency, @Param("cid") Long cid,@Param("entityActive") int entityActive);

//    @Query(value = "SELECT atd.account_id " +
//            "FROM {h-schema}ap_trans_details atd  " +
//            "LEFT JOIN {h-schema}ap_trans_header ath ON atd.ap_trans_header_id = ath.id  " +
//            "LEFT JOIN md_service.erp_transaction_type tt ON ath.transaction_type_id = tt.id " +
//            "LEFT JOIN d_service.erp_account a ON a.id = atd.account_id " +
//            "WHERE tt.id = :transactionTypeId " +
//            "  AND a.recon_account_type = 3 and atd.company_id=:cid and atd.status=1",nativeQuery = true)
//    List<Long> findAccountIdByTransIdAndCid(@Param("cid") Long cid,@Param("transactionTypeId") Long transactionTypeId);

    @Query(value = "SELECT a.id, tc.get_all_account as get_all " +
            "FROM md_service.erp_account a " +
            "LEFT JOIN {h-schema}ap_trans_details atd on a.id = atd.account_id " +
            "LEFT JOIN {h-schema}ap_trans_header ath ON atd.ap_trans_header_id = ath.id " +
            "LEFT JOIN md_service.erp_transaction_type tt ON ath.transaction_type_id = tt.id " +
            "LEFT JOIN md_service.erp_trans_coa tc ON ath.transaction_type_id = tc.transaction_type_id " +
            "WHERE tt.id = :transactionTypeId AND a.company_id = :cid AND a.status = 1 AND a.recon_account_type = 3",
            nativeQuery = true)
    List<Map<String, Object>> findAccountIdByTransIdAndCid(@Param("cid") Long cid, @Param("transactionTypeId") Long transactionTypeId);


        @Query(value = "    select  ar.ref_account_id  from  md_service.erp_transaction_type tt" +
                "left join md_service.erp_trans_coa tc on tt.id =tc.transaction_type_id " +
                "left join md_service.erp_account_ref ar on tc.id =ar.trans_coa_id " +
                "WHERE tt.id =:transactionTypeId " +
                "  and tc.get_all_account =0" +
                "  and ar.account_ref_type =2" +
                " and atd.company_id=:cid and " +
                "atd.status=1 limit 1" ,nativeQuery = true)
    Long findAccountIdByTransIdAndCidAndAccRefDebt(@Param("cid") Long cid,@Param("transactionTypeId") Long transactionTypeId);

    @Query(value = "    select  ar.ref_account_id  from  md_service.erp_transaction_type tt" +
            "left join md_service.erp_trans_coa tc on tt.id =tc.transaction_type_id " +
            "left join md_service.erp_account_ref ar on tc.id =ar.trans_coa_id " +
            "WHERE tt.id =:transactionTypeId " +
            "  and tc.get_all_account =0" +
            "  and ar.account_ref_type =1" +
            " and atd.company_id=:cid and " +
            "atd.status=1 limit 1" ,nativeQuery = true)
    Long findAccountIdByTransIdAndCidAndAccRefCredit(@Param("cid") Long cid,@Param("transactionTypeId") Long transactionTypeId);


    @Query(value = "select p.id from md_service.erp_period p where :postingDate between p.start_date and p.end_date and p.company_id = :cid and p.status = :status",nativeQuery = true)
    Long getPeriodByPostingDate(@Param("postingDate") Instant postingDate, @Param("cid") Long cid, @Param("status") int entityActive);

    @Query(value = "select d.invoice_format_id from md_service.erp_document_type d where d.id=:id",nativeQuery = true)
    Long findInvoiceFormatIdById(@Param("id") Long documentTypeId);

    @Query(value = "select c.id as id from md_service.erp_currency c where c.currency_code=:currencyCode and c.company_id = :cid  and c.status=:status",nativeQuery = true)
    Map<String,Object> getCurrencyIdByCode(@Param("currencyCode") String currencyCode, @Param("cid") Long cid,@Param("status") int entityActive);

//    @Query("select p " +
//            " from ApTransHeader p" +
//            " where p.companyId = :companyId" +
//            " and (p.processInstanceId = :processInstanceId or (:processInstanceId = 0L and p.id = :id) ) " +
//            " and (p.id  = :id or (:id = 0 and p.processInstanceId = :processInstanceId)) ")
//    Optional<ApTransHeader> findByCompanyIdAndIdOrProcessInstanceId(@Param("companyId") Long companyId,
//                                                                    @Param("id") Long id,
//                                                                    @Param("processInstanceId") Long processInstanceId);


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


                FROM ApTransHeader prd
                WHERE prd.companyId = :cid and prd.status = 1
            """)
    TaskCountResponse countTaskSummary(
            @Param("cid") Long cid,
            @Param("uid") String uid
    );

    List<ApTransHeader> findByCompanyIdAndDocumentNumberIn(Long companyId, Collection<String> documentNumbers);

    @Query("SELECT ap FROM ApTransHeader ap WHERE ap.companyId = :companyId " +
           "AND ap.status = 1 " +
           "AND ap.transStage = 3 " +
           "AND (ap.cancelStatus IS NULL OR ap.cancelStatus = 0) " +
           "AND (ap.apDocType IS NULL OR ap.apDocType IN (1, 5)) " +
           "AND (ap.isPaymentBlock IS NULL OR ap.isPaymentBlock = false) " +
           "AND (cast(:fromDate as timestamp) IS NULL OR COALESCE(ap.dueDate, ap.baseLineDate, ap.postingDate, ap.docDate) >= :fromDate) " +
           "AND (cast(:toDate as timestamp) IS NULL OR COALESCE(ap.dueDate, ap.baseLineDate, ap.postingDate, ap.docDate) <= :toDate) " +
           "ORDER BY COALESCE(ap.dueDate, ap.baseLineDate, ap.postingDate, ap.docDate, ap.createDate) ASC")
    List<ApTransHeader> findApprovedInvoicesForForecast(
            @Param("companyId") Long companyId,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );
}
