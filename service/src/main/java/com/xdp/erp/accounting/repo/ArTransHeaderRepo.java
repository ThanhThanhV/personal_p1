package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.ArUpdateAccountHistoryDTO;
import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.*;
import java.time.*;
import java.util.*;

public interface ArTransHeaderRepo extends BaseRepo<ArTransHeader, Long> {
    Optional<ArTransHeader> findByCompanyIdAndReferenceDocument(Long companyId, String referenceDocument);

    ArTransHeader findByCompanyIdAndReferenceDocumentAndBillId(Long companyId, String referenceDocument, String billId);

    Optional<ArTransHeader> findByCompanyIdAndId(long cid, Long id);

    /** Id chứng từ hiệu lực theo lô (keyset theo id), dùng cho HeaderClearingService.recalcAll. */
    @Query("select h.id from ArTransHeader h where h.companyId = :cid and h.status = 1 and h.id > :afterId order by h.id")
    List<Long> findActiveIdsAfter(@Param("cid") Long cid, @Param("afterId") Long afterId, Pageable pageable);

    /** Chứng từ đã duyệt chưa được HeaderClearingService tính (payable_base_amount null), theo lô (keyset theo id). */
    @Query("select h.id from ArTransHeader h where h.companyId = :cid and h.status = 1 and h.transStage = 3 " +
            "and h.payableBaseAmount is null and h.id > :afterId order by h.id")
    List<Long> findUncalculatedIdsAfter(@Param("cid") Long cid, @Param("afterId") Long afterId, Pageable pageable);

    // Chứng từ huỷ (cancelStatus = 1) chưa bị từ chối của chứng từ gốc rootDocumentNumber trong kỳ periodId
    boolean existsByCompanyIdAndStatusAndRootDocumentNumberAndPeriodIdAndCancelStatusAndTransStageNot(
            Long cid, Integer status, String rootDocumentNumber, Long periodId, Integer cancelStatus, Integer transStage);

    // Chứng từ đủ điều kiện huỷ hàng loạt: tương đương ArTransHeaderService.checkCancel
    @Query(value = " select th from ArTransHeader th " +
            " where th.status = 1 " +
            " and th.companyId = :companyId " +
            " and th.transStage = :approvedStage " +
            " and (th.cancelStatus is null or th.cancelStatus = :cancelStatusNormal) " +
            " and (cast(:fromDate as timestamp) is null or th.postingDate >= :fromDate)" +
            " and (cast(:toDate as timestamp) is null or th.postingDate < :toDate)" +
            // đã có chứng từ huỷ chưa bị từ chối
            " and not exists (select 1 from ArTransHeader c " +
            "       where c.companyId = th.companyId and c.status = 1 " +
            "       and c.rootDocumentNumber = th.documentNumber and c.periodId = th.periodId " +
            "       and c.cancelStatus = :cancelStatusOpen and c.transStage <> :rejectStage) " +
            // chứng từ đã được thu tiền/cấn trừ bởi chứng từ AR khác còn hiệu lực
            " and not exists (select 1 from ArTransDetails d, ArTransDetails x, ArTransHeader hx " +
            "       where d.companyId = th.companyId and d.status = 1 and d.arTransHeaderId = th.id " +
            "       and x.companyId = th.companyId and x.status = 1 and x.referenceItemId = d.id " +
            "       and x.referenceItemId <> x.id and x.arTransHeaderId <> th.id " +
            "       and hx.id = x.arTransHeaderId and hx.companyId = th.companyId and hx.status = 1 " +
            "       and hx.cancelStatus = :cancelStatusNormal and hx.transStage <> :rejectStage) " +
            // chứng từ đã được thu tiền/cấn trừ bởi chứng từ AP khác còn hiệu lực
            " and not exists (select 1 from ArTransDetails d, ApTransDetails x, ApTransHeader hx " +
            "       where d.companyId = th.companyId and d.status = 1 and d.arTransHeaderId = th.id " +
            "       and x.companyId = th.companyId and x.status = 1 and x.referenceItemId = d.id " +
            "       and x.referenceItemId <> x.id and x.apTransHeaderId <> th.id " +
            "       and hx.id = x.apTransHeaderId and hx.companyId = th.companyId and hx.status = 1 " +
            "       and hx.cancelStatus = :cancelStatusNormal and hx.transStage <> :rejectStage) " +
            " order by th.postingDate desc, th.id desc ")
    Page<ArTransHeader> listCancelableDocuments(
            @Param("companyId") Long cid
            , @Param("approvedStage") Integer approvedStage
            , @Param("rejectStage") Integer rejectStage
            , @Param("cancelStatusNormal") Integer cancelStatusNormal
            , @Param("cancelStatusOpen") Integer cancelStatusOpen
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
            , Pageable pageable
    );

    List<ArTransHeader> findByCompanyIdAndDocumentNumber(Long cid, String documentNumber);

    List<ArTransHeader> findByCompanyIdAndDocumentNumberAndPeriodId(Long cid, String documentNumber, Long periodId);

    Optional<ArTransHeader> findFirstByCompanyIdAndStatusAndReferenceDocument(Long cid, Integer status, String referenceDocument);

    Optional<ArTransHeader> findByCompanyIdAndDocumentNumberAndPeriodIdAndStatus(Long cid, String documentNumber, Long periodId, Integer status);

    Optional<ArTransHeader> findByCompanyIdAndDocumentNumberAndStatus(Long cid, String documentNumber, Integer status);

    List<ArTransHeader> findByCompanyIdAndClearingHeaderId(Long cid, Long id);
    Optional<ArTransHeader> findByCompanyIdAndClearingHeaderIdAndIdIsNot(Long cid, Long clearingHeaderId, Long id);

    Optional<ArTransHeader> findByCompanyIdAndDocumentNumberAndIdIsNotAndStatus(Long cid, String documentNumber, Long id, Integer status);
    Optional<ArTransHeader> findByCompanyIdAndDocumentNumberAndPeriodIdAndIdIsNotAndStatus(Long cid, String documentNumber, Long periodId, Long id, Integer status);


    List<ArTransHeader> findByCompanyIdAndCustomerIdInAndStatus(Long cid, List<Long> customerId, Integer status);

    List<ArTransHeader> findByTransStage(Integer stage);

    List<ArTransHeader> findAllByIdIn(Collection<Long> ids);

    List<ArTransHeader> findByCompanyIdAndDeliveryOrderIds(Long companyId, String deliveryOrderIds);

    List<ArTransHeader> findAllByCompanyIdAndBillId(Long companyId, String billId);

    List<ArTransHeader> findAllByCompanyIdAndBillIdAndArDocType(Long companyId, String billId, Integer arDocType);

    Long countByCompanyIdAndSalePersonIdInAndStatus(Long cid, List<Long> salePersonIds, Integer status);

    Long countByCompanyIdAndExchangeRateIdInAndStatus(Long cid, List<Long> exchangeRateIds, Integer status);

    @Query(value = "select ath " +
            "from ArTransHeader ath " +
            "where ath.companyId = :companyId " +
            "and ath.customerId = :customerId " +
            "and (ath.transStage in :transStage or 0 in :transStage) " +
            " and (cast(:fromDate as timestamp) is null or ath.postingDate >= :fromDate)" +
            " and (cast(:toDate as timestamp) is null or ath.postingDate < :toDate)" +
            "and (lower(concat(coalesce(ath.documentNumber, ''), ' ', coalesce(ath.printFormatNumber, ''), ' ', coalesce(ath.description, ''))) " +
            "like lower(concat('%', :search, '%')) " +
            "or COALESCE(:search, '#') = '#') " +
            "and ath.status = 1 " +
            "order by ath.postingDate desc")
    List<ArTransHeader> listByCompanyIdAndCustomerId(
            @Param("companyId") Long cid,
            @Param("customerId") Long customerId,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("search") String search,
            @Param("transStage") List<Integer> transStage
    );

    @Query(
            value = "select ath " +
                    "from ArTransHeader ath " +
                    "join ArTransDetails atd on ath.id = atd.arTransHeaderId " +
                    "where ath.companyId = :companyId " +
                    "and atd.accountId in :accountIds " +
                    "and (ath.customerId in :customerIds or (COALESCE(:customerIds, '1') = '1') ) " +
                    "and (ath.transStage in :transStage or (COALESCE(:transStage, '1') = '1') ) " +
                    "and (ath.transactionTypeId in :transactionTypeIds or (COALESCE(:transactionTypeIds, '1') = '1') ) " +
                    "and (:cancelStatusEmpty = true or ath.cancelStatus in :cancelStatus) " +
                    "and (:arDocType IS NULL OR ath.arDocType = :arDocType) " +
                    " and (cast(:fromDate as timestamp) is null or ath.postingDate >= :fromDate)" +
                    " and (cast(:toDate as timestamp) is null or ath.postingDate < :toDate)" +
                    "and ( lower(concat( " +
                    "       coalesce(ath.documentNumber, ''), " +
                    "       coalesce(ath.printFormatNumber,''), " +
                    "       coalesce(ath.description, ''), " +
                    "       coalesce(ath.referenceDocument, '') " +
                    "     )) like lower(concat('%',:search,'%')) " +
                    "     or (coalesce(:search, '#') = '#') ) " +
                    "and ath.status = 1 " +
                    "              AND (:statusWork = -1" +
                    "                    OR (:statusWork = 0 AND ath.createBy = :uid)" +
                    "                    OR (:statusWork IN (1, 2)" +
                    "                        AND (EXISTS (SELECT 1 FROM WorkflowTask wt" +
                    "                            JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId" +
                    "                            WHERE  wt.rootId = ath.id " +
                    "                            AND wi.involveType = 'user'" +
                    "                            AND wi.role = 'responsible'" +
                    "                                AND wi.involveId = :uid" +
                    "                                AND ((:statusWork = 1 AND wt.status = 0) " +
                    "                                    OR (:statusWork = 2 AND wt.status IN (1, 3)))))" +
                    "                              OR exists (select 1 from WorkflowTask wt" +
                    "                            inner join WorkflowTaskInvolve wi on wt.id = wi.taskId" +
                    "                            inner join WorkflowGroup wg on wi.involveId = wg.code and wg.companyId = :companyId" +
                    "                                       where wt.rootId = ath.id" +
                    "                                         and wi.involveType = 'group'" +
                    "                                         and wi.role = 'responsible'" +
                    "                                         and function('array_position', wg.involveIds, :uid) is not null" +
                    "                                         and ((:statusWork = 1 AND wt.status = 0) " +
                    "                                             OR (:statusWork = 2 AND wt.status IN (1, 3))))   ))" +
                    "order by ath.postingDate desc, ath.createDate desc"
    )
    List<ArTransHeader> listByCompanyIdAndCustomerIds(
            @Param("companyId") Long cid,
            @Param("customerIds") List<Long> customerIds,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("transStage") List<Integer> transStage,
            @Param("transactionTypeIds") List<Long> transactionTypeIds,
            @Param("cancelStatus") List<Integer> cancelStatus,
            @Param("cancelStatusEmpty") boolean cancelStatusEmpty,
            @Param("search") String search,
            @Param("arDocType") Integer arDocType,
            @Param("statusWork") Integer statusWork,
            @Param("uid") String uid,
            @Param("accountIds") List<Long> accountIds

    );

    @Query(value = "select ath " +
            "from ArTransHeader ath " +
            "where ath.companyId = :companyId " +
            "and (ath.customerId in :customerIds or (COALESCE(:customerIds, '1') = '1') ) " +
            "and (ath.transStage in :transStage or (COALESCE(:transStage, '1') = '1') ) " +
            " and (cast(:fromDate as timestamp) is null or ath.postingDate >= :fromDate)" +
            " and (cast(:toDate as timestamp) is null or ath.postingDate < :toDate)" +
            "and (lower(concat(coalesce(ath.documentNumber, ''), ' ', coalesce(ath.printFormatNumber, ''), ' ', coalesce(ath.description, ''))) " +
            "like lower(concat('%', :search, '%')) " +
            "or COALESCE(:search, '#') = '#') " +
            "and ath.status = 1 " +
            "order by ath.postingDate desc")
    Page<ArTransHeader> getPageByCompanyIdAndCustomerIds(
            @Param("companyId") Long cid,
            @Param("customerIds") List<Long> customerIds,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("transStage") List<Integer> transStage,
            @Param("search") String search
            , Pageable pageable
    );


    @Query(value = "select ath " +
            " from ArTransHeader ath " +
            " where ath.companyId = :companyId " +
            " and (ath.customerId in :customerIds or 0 in :customerIds) " +
            " and ath.arDocType in :types " +
            " and ath.transStage = 3" +
            " and ath.status = 1" +
            " and (ath.fromCurrencyId = :currencyId or 0 = :currencyId) " +
            " and (cast(:toDate as timestamp) is null or ath.postingDate < :toDate)"
    )
    List<ArTransHeader> listByCustomerId(
            @Param("companyId") Long cid
            , @Param("customerIds") List<Long> customerIds
            , @Param("types") List<Integer> types
            , @Param("currencyId") Long currencyId
            , @Param("toDate") Instant toDate
    );

    // Bản gộp (header + details + invoice) của listByCustomerId ở trên, dùng cho
    // ArTransHeaderService#listByCustomerIdAndType: đẩy lọc keyword/maxAmount xuống DB bằng
    // 1 native query duy nhất thay vì load hết header/detail rồi ghép trong Java.
    @Query(
            value = """
                    SELECT
                        ath.id                    AS ar_header_id,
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
                        ath.customer_id                      AS customer_id,
                        ath.exchange_rate_id                  AS exchange_rate_id,
                        ath.term_id                            AS term_id,
                        ath.sob_id                              AS sob_id,
                        atd.account_id                           AS account_id,
                        atd.base_amount                           AS base_amount,
                        atd.local_amount                           AS local_amount,
                        atd.description                             AS description,
                        ath.ar_doc_type                              AS ar_doc_type,
                        atd.clearing_status                          AS clearing_status,
                        ath.is_clearing                               AS is_clearing,
                        ath.from_currency_id                           AS from_currency_id,
                        atd.id                                          AS item_id,
                        ath.print_format_number                         AS print_format_number,
                        ath.print_format_id                              AS print_format_id
                    FROM {h-schema}ar_trans_header ath
                    INNER JOIN {h-schema}ar_trans_details atd ON atd.ar_trans_header_id = ath.id
                    LEFT JOIN {h-schema}invoice inv ON inv.trans_header_id = ath.id AND inv.company_id = :cid AND inv.status = :status
                    WHERE ath.company_id = :cid
                      AND ath.status = :status
                      AND ath.customer_id IN :customerIds
                      AND ath.ar_doc_type IN :types
                      AND ath.trans_stage = 3
                      AND (ath.from_currency_id = :currencyId OR :currencyId = 0)
                      AND (CAST(:fromDate AS timestamptz) IS NULL OR ath.posting_date >= CAST(:fromDate AS timestamptz))
                      AND (CAST(:toDate AS timestamptz) IS NULL OR ath.posting_date < CAST(:toDate AS timestamptz))
                      AND atd.company_id = :cid
                      AND atd.account_id IN :accountIds
                      AND atd.status = :status
                      AND atd.block_status = :blockStatus
                      AND atd.clearing_status = :clearingStatusOpen
                      AND atd.customer_id = ath.customer_id
                      AND (CAST(:keyword AS text) IS NULL OR CAST(:keyword AS text) = ''
                           OR lower(coalesce(ath.document_number, '')) LIKE lower('%' || CAST(:keyword AS text) || '%') ESCAPE '\\'
                           OR lower(coalesce(atd.description, '')) LIKE lower('%' || CAST(:keyword AS text) || '%') ESCAPE '\\'
                      )
                      AND (CAST(:maxAmount AS numeric) IS NULL OR atd.base_amount <= CAST(:maxAmount AS numeric))
                    ORDER BY ath.posting_date DESC, ath.id DESC, atd.id ASC
                    """,
            nativeQuery = true
    )
    List<Map<String, Object>> listByCustomerIdAndType(
            @Param("cid") Long cid
            , @Param("customerIds") List<Long> customerIds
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
     * Thu tiền theo hoá đơn (docs/thanh-toan-theo-hoa-don.md): mỗi chứng từ còn công nợ mở 1 dòng, lọc theo trạng thái ở
     * header (clearing_status / block_status do HeaderClearingService tính). Dòng đại diện (rep) = dòng công nợ có id
     * nhỏ nhất của chứng từ - FE dùng item_id làm referenceItemId. signed_* = tổng có dấu các dòng công nợ (để giữ dấu
     * khi trả số còn lại); payable_* / cleared_* để tính số còn lại.
     */
    @Query(
            value = """
                    SELECT
                        ath.id                    AS ar_header_id,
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
                        ath.customer_id           AS customer_id,
                        ath.exchange_rate_id      AS exchange_rate_id,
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
                        ath.ar_doc_type           AS ar_doc_type,
                        ath.clearing_status       AS clearing_status,
                        ath.is_clearing           AS is_clearing,
                        ath.from_currency_id      AS from_currency_id,
                        rep.item_id               AS item_id,
                        ath.print_format_number   AS print_format_number,
                        ath.print_format_id       AS print_format_id
                    FROM {h-schema}ar_trans_header ath
                    JOIN LATERAL (
                        SELECT (array_agg(d.id ORDER BY d.id))[1]          AS item_id,
                               (array_agg(d.account_id ORDER BY d.id))[1]  AS account_id,
                               (array_agg(d.due_date ORDER BY d.id))[1]    AS due_date,
                               (array_agg(d.invoice_id ORDER BY d.id))[1]  AS invoice_id,
                               (array_agg(d.description ORDER BY d.id))[1] AS description,
                               sum(d.base_amount)  AS signed_base,
                               sum(d.local_amount) AS signed_local
                        FROM {h-schema}ar_trans_details d
                        WHERE d.ar_trans_header_id = ath.id
                          AND d.company_id = :cid
                          AND d.status = :status
                          AND d.account_id IN :accountIds
                          AND d.customer_id = ath.customer_id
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
                      AND ath.customer_id IN :customerIds
                      AND ath.ar_doc_type IN :types
                      AND ath.trans_stage = 3
                      AND ath.clearing_status = :clearingStatusOpen
                      AND ath.block_status = :blockStatus
                      -- Chứng từ có nhiều TK công nợ (dữ liệu cũ / phiếu thu) có payable_account_id null: vẫn hiện, dòng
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
    List<Map<String, Object>> listOpenInvoicesByCustomer(
            @Param("cid") Long cid
            , @Param("customerIds") List<Long> customerIds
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

    @Query(value = " select ath.id as id " +
            ", ath.customerId as customerId " +
            ", ath.termId as termId  " +
            ", ath.transactionTypeId as transactionTypeId  " +
            ", ath.documentTypeId as documentTypeId  " +
            ", ath.exchangeRateId as exchangeRateId  " +
            ", ath.fromCurrencyId as fromCurrencyId  " +
            ", ath.exchangeRate as exchangeRate  " +
            ", ath.postingType as postingType  " +
            ", ath.documentNumber as documentNumber  " +
            ", ath.deliveryOrderIds as deliveryOrderIds  " +
            ", ath.referenceDocument as referenceDocument  " +
            ", ath.cancelStatus as cancelStatus  " +
            ", ath.rootDocumentNumber as rootDocumentNumber  " +
            ", ath.docDate as docDate  " +
            ", ath.postingDate as postingDate " +
            ", ath.periodId as periodId " +
            ", ath.description as description " +
            ", ath.createDate as createDate " +
            ", ath.isClearing as isClearing " +
            ", ath.clearingHeaderId as clearingHeaderId " +
            ", ath.baseLineDate as baseLineDate " +
            ", ath.createBy as createBy " +
            ", ath.updateBy as updateBy " +
            ", ath.modifiedDate as modifiedDate " +
            ", ath.dueDate as dueDate " +
            ", ath.sobId as sobId " +
            ", ath.transStage as transStage " +
            ", ath.debitAmount as debitAmount " +
            ", ath.creditAmount as creditAmount " +
            ", ath.organizationId as organizationId " +
            ", ath.moduleId as moduleId " +
//            ", ath.processInstanceId as processInstanceId " +
            ", ath.processInstanceName as processInstanceName" +
            ", ath.type as type " +
            ", ath.locale as locale " +
            ", ath.state as state " +
            ", i.invoiceNumber as invoiceNo " +
            ", i.invoiceFormat as invoiceFormat " +
            ", i.invoiceSign as invoiceSign " +
            ", i.partnerIssueId as partnerIssueId " +
            ", ath.taxCal as taxCal " +
            ", ath.salePersonId as salePersonId " +
            ", ath.internalTransaction as internalTransaction " +
            ", ath.internalUnit as internalUnit " +
            ", ath.approvedBy as approvedBy " +
            ", ath.approvedDate as approvedDate " +
            ", ath.taxId as taxId " +
            ", ath.cashflowTypeId as cashflowTypeId " +
            " from ArTransHeader ath " +
            " left join Invoice i on i.transHeaderId = ath.id and i.status = 1 " +
            " where ath.status = 1 " +
            " and ath.companyId = :companyId" +
            " and (ath.transactionTypeId in (:transactionTypeIdsToQuery) or 0 in (:transactionTypeIdsToQuery)) " +
            " and (ath.fromCurrencyId in (:fromCurrencyIdsToQuery) or 0 in (:fromCurrencyIdsToQuery)) " +
            " and (ath.transStage in (:transactionStagesToQuery) or 0 in (:transactionStagesToQuery)) " +
            " and (cast(:fromDate as timestamp) is null or ath.postingDate >= :fromDate)" +
            " and (cast(:toDate as timestamp) is null or ath.postingDate < :toDate)" +
            " and (lower(concat(coalesce(ath.documentNumber,''), coalesce(ath.printFormatNumber,''),coalesce(ath.description,''), coalesce(ath.referenceDocument, '')))" +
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
            , Pageable pageable
    );

    @Query(value = " select ath.id as id " +
            ", ath.customerId as customerId " +
            ", ath.termId as termId  " +
            ", ath.transactionTypeId as transactionTypeId  " +
            ", ath.documentTypeId as documentTypeId  " +
            ", ath.exchangeRateId as exchangeRateId  " +
            ", ath.fromCurrencyId as fromCurrencyId  " +
            ", ath.exchangeRate as exchangeRate  " +
            ", ath.postingType as postingType  " +
            ", ath.documentNumber as documentNumber  " +
            ", ath.deliveryOrderIds as deliveryOrderIds  " +
            ", ath.referenceDocument as referenceDocument  " +
            ", ath.cancelStatus as cancelStatus  " +
            ", ath.rootDocumentNumber as rootDocumentNumber  " +
            ", ath.docDate as docDate  " +
            ", ath.postingDate as postingDate " +
            ", ath.periodId as periodId " +
            ", ath.description as description " +
            ", ath.createDate as createDate " +
            ", ath.isClearing as isClearing " +
            ", ath.clearingHeaderId as clearingHeaderId " +
            ", ath.baseLineDate as baseLineDate " +
            ", ath.createBy as createBy " +
            ", ath.updateBy as updateBy " +
            ", ath.modifiedDate as modifiedDate " +
            ", ath.dueDate as dueDate " +
            ", ath.sobId as sobId " +
            ", ath.salePersonIdReceive as salePersonIdReceive " +
            ", ath.houseBankId as houseBankId " +
            ", ath.paymentMethod as paymentMethod " +
            ", ath.discountAmount as discountAmount " +
            ", ath.paymentAmount as paymentAmount " +
            ", ath.transStage as transStage " +
            ", ath.debitAmount as debitAmount " +
            ", ath.creditAmount as creditAmount " +
            ", ath.organizationId as organizationId " +
            ", ath.moduleId as moduleId " +
//            ", ath.processInstanceId as processInstanceId " +
            ", ath.processInstanceName as processInstanceName" +
            ", ath.type as type " +
            ", ath.locale as locale " +
            ", ath.state as state " +
            ", i.invoiceNumber as invoiceNo " +
            ", i.invoiceFormat as invoiceFormat " +
            ", i.invoiceSign as invoiceSign " +
            ", i.partnerIssueId as partnerIssueId " +
            ", ath.taxCal as taxCal " +
            ", ath.salePersonId as salePersonId " +
            ", ath.internalTransaction as internalTransaction " +
            ", ath.internalUnit as internalUnit " +
            ", ath.approvedBy as approvedBy " +
            ", ath.approvedDate as approvedDate " +
            ", ath.taxId as taxId " +
            ", ath.arDocType as arDocType " +
            ", ath.status as status " +
            ", ath.printFormatId as printFormatId " +
            ", ath.valid as valid " +
            ", ath.accountBank as accountBank " +
            ", ath.printFormatNumber as printFormatNumber " +
            ", ath.cashflowTypeId as cashflowTypeId " +
            " from ArTransHeader ath " +
            " left join Invoice i on i.transHeaderId = ath.id and i.status = 1 " +
            " where ath.status = 1 " +
            " and ath.companyId = :companyId" +
            " and (ath.customerId = :customerId or 0 = :customerId) "

    )
    List<Map<String, Object>> list(
            @Param("companyId") Long cid
            , @Param("customerId") Long customerId
    );

    @Query(value = "select ath.id as id " +
            ", ath.arDocType as arDocType " +
            ", ath.documentNumber as documentNumber " +
            " from ArTransHeader ath " +
            " where ath.documentNumber = :documentNumber " +
            " and ath.companyId = :companyId " +
            " and ath.customerId = :customerId " +
            " and ath.periodId = :periodId " +
            " and ath.status = 1"
    )
    Optional<Map<String, Object>> findDoctypeFromItem(
            @Param("companyId") Long cid
            , @Param("documentNumber") String documentNumber
            , @Param("customerId") Long customerId
            , @Param("periodId") Long periodId
    );

    @Query(value = "select ath.id as id " +
            ", ath.arDocType as arDocType " +
            ", ath.documentNumber as documentNumber " +
            ", ath.customerId as customerId " +
            ", ath.periodId as periodId " +
            " from ArTransHeader ath " +
            " where ath.documentNumber in :documentNumbers " +
            " and ath.companyId = :companyId " +
            " and ath.customerId in :customerIds " +
            " and ath.periodId in :periodIds " +
            " and ath.status = 1"
    )
    List<Map<String, Object>> listDoctypeFromItem(
            @Param("companyId") Long cid
            , @Param("documentNumbers") List<String> documentNumbers
            , @Param("customerIds") List<Long> customerIds
            , @Param("periodIds") List<Long> periodIds
    );

    @Query(value = "select ath " +
            " from ArTransHeader ath " +
            " where ath.companyId = :companyId " +
            " and (ath.customerId in :customerIds or 0 in :customerIds) " +
            " and ath.status = 1" +
            " and ath.transStage = 3" +
            " and ath.cancelStatus = 0" +
//            " and (ath.id in :ids or 0 in :ids) " +
            " and (cast(:toDate as timestamp) is null or ath.postingDate < :toDate)"
    )
    List<ArTransHeader> listByArReport(
            @Param("companyId") Long cid
            , @Param("customerIds") List<Long> customerIds
//            , @Param("ids") HashSet<Long> ids
//            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
    );

    @Query(value = "select ath " +
            " from ArTransHeader ath " +
            " where ath.companyId = :companyId " +
            " and (ath.customerId in :customerIds or 0 in :customerIds) " +
            " and (ath.fiscalYearId in :fiscalYearIds or 0 in :fiscalYearIds) " +
            " and ath.status = 1" +
            " and ath.transStage = 3" +
            " and ath.cancelStatus = 0" +
            " and (cast(:fromDate as timestamp) is null or ath.postingDate >= :fromDate)" +
            " and (cast(:toDate as timestamp) is null or ath.postingDate < :toDate)"
    )
    List<ArTransHeader> listByArHeaderReport(
            @Param("companyId") Long cid
            , @Param("customerIds") HashSet<Long> customerIds
            , @Param("fiscalYearIds") List<Long> fiscalYearIds
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
    );

    @Query(value = "select ath.id as arTransHeaderId " +
            ", ath.documentNumber as documentNumber " +
            ", ath.docDate as invoiceDate " +
            ", i.invoiceNumber as invoiceNumber " +
            ", i.invoiceFormat as invoiceFormat " +
            ", i.invoiceSign as invoiceSign " +
            ", i.partnerIssueId as partnerIssueId " +
            ", ath.customerId as customerId " +
            ", ath.taxId as taxId " +
            " from ArTransHeader ath " +
            " inner join Invoice i on i.transHeaderId = ath.id and i.status = 1 " +
            " where ath.companyId = :companyId " +
            " and ath.status = 1" +
            " and ath.transStage = 3" +
            " and ath.cancelStatus = 0" +
            " and ath.arDocType = 1" +
            " and (ath.taxId in :listTaxIds or 0 in :listTaxIds) " +
            " and (cast(:fromDate as timestamp) is null or ath.postingDate >= :fromDate)" +
            " and (cast(:toDate as timestamp) is null or ath.postingDate < :toDate)"
    )

    List<Map<String, Object>> SalesInvoiceListReport(
            @Param("companyId") Long cid
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
            , @Param("listTaxIds") List<Long> listTaxIds
    );

    @Query(value = "select new com.xdp.erp.accounting.dto.ArUpdateAccountHistoryDTO(" +
            "ath.id" +
            ", ath.companyId" +
            ", ath.createBy" +
            ", ath.customerId" +
            ", ath.postingDate" +
            ", ath.documentNumber" +
            ", ath.arDocType" +
            ", ath.fromCurrencyId" +
            ", ath.periodId" +
            ", atd.id" +
            ", atd.recordType" +
            ", atd.accountId" +
            ", atd.baseAmount" +
            ", atd.localAmount" +
            ", atd.customerId) " +
            " from ArTransHeader ath " +
            " inner join ArTransDetails atd on atd.arTransHeaderId = ath.id and atd.status = 1 " +
            " where (ath.customerId in :customerIds or 0 in :customerIds) " +
            " and (ath.periodId in :periodIds or 0 in :periodIds) " +
            " and (atd.accountId in :accountIds or 0 in :accountIds) " +
            " and ath.status = 1" +
            " and ath.transStage = 3" +
            " and ath.cancelStatus = 0"
    )
    List<ArUpdateAccountHistoryDTO> listByArUpdateHistory(
             @Param("customerIds") List<Long> customerIds
            , @Param("periodIds") List<Long> periodIds
            , @Param("accountIds") List<Long> accountIds
    );

    List<ArTransHeader> findAllByCompanyIdAndDocumentNumberAndStatus(Long cid, String documentNumber, Integer status);

    List<ArTransHeader> findAllByCompanyIdAndStatusAndIdIn(Long cid, Integer status, List<Long> ids);

    // Dùng cho Sổ quỹ (AccountBalanceService#getDataCashBook): tra chứng từ AR gốc theo TÀI KHOẢN tiền
    // đang báo cáo (join ArTransDetails.accountId) + PERIOD trong khoảng ngày báo cáo, thay vì tra theo
    // GlTransHeader.funcId (không tin cậy). Kết quả được match ngược lại theo documentNumber.
    @Query(value = "select distinct ath from ArTransHeader ath " +
            "inner join ArTransDetails atd on atd.arTransHeaderId = ath.id and atd.status = 1 " +
            "where ath.companyId = :cid " +
            "and ath.status = :status " +
            "and atd.accountId in :accountIds " +
            "and ath.periodId in :periodIds")
    List<ArTransHeader> findByCompanyIdAndAccountIdInAndPeriodIdIn(
            @Param("cid") Long cid,
            @Param("status") Integer status,
            @Param("accountIds") List<Long> accountIds,
            @Param("periodIds") List<Long> periodIds
    );

    List<ArTransHeader> findByCompanyIdAndDocumentNumberInAndStatus(long cid, List<String> documentNumbers, Integer status);

    @Query(value = "select case when count(ath) > 0 then true else false end from ArTransHeader ath " +
            "where ath.companyId = :cid and ath.sobId = :sobId and ath.status = :status")
    Boolean existsByCoaId(
            @Param("cid") Long cid,
            @Param("sobId") Long sobId,
            @Param("status") Integer status);

    @Query(value = "SELECT a.id FROM md_service.erp_account a" +
            " WHERE a.recon_account_type = 2 AND a.id IN :accountIds", nativeQuery = true)
    List<Long> checkCreateAPByAccountId(@Param("accountIds") List<Long> accountIds);

    @Query(value = "select  * from md_service.erp_account tt  where tt.company_id=:cid ",nativeQuery = true)
    List<Map<String,Object>> findAllAccountByCompanyId(@Param("cid") Long cid);

    @Query(value = "select  * from  md_service.epr_tax t  where t.company_id =:cid ",nativeQuery = true)
    List<Map<String,Object>> findAllTaxByCompanyId(@Param("cid") Long cid);


    @Query(value = "select  * from  md_service.crm_customer t  where t.company_id =:cid ",nativeQuery = true)
    List<Map<String,Object>> findAllCustomerByCompanyId(@Param("cid") Long cid);

    //list in customerIds and fromDate and toDate and transStage
    @Query(value = "select ath from ArTransHeader ath " +
            " left join EInvoice e on ath.id = e.refId " +
                " where e.id is null " +
            " and ath.companyId = :cid" +
            " and (ath.customerId in (:customerIds) or (COALESCE(:customerIds, '1') = '1') ) " +
            " and ath.transStage = 3 " +
            " and ath.arDocType in (1, 5) " +
            " and ath.status = 1 " +
            " and (cast(:fromDate as timestamp) is null or ath.postingDate >= :fromDate)" +
            " and (cast(:toDate as timestamp) is null or ath.postingDate < :toDate)" +
            " order by ath.createDate desc"
    )
    List<ArTransHeader> listApproveByCustomerIdsAndDateRange(@Param("cid") Long cid,
                                                             @Param("customerIds") List<Long> customerIds,
                                                             @Param("fromDate") Instant fromDate,
                                                             @Param("toDate") Instant toDate);

//    @Query("select p " +
//            " from ArTransHeader p" +
//            " where p.companyId = :companyId" +
//            " and (p.processInstanceId = :processInstanceId or (:processInstanceId = 0L and p.id = :id) ) " +
//            " and (p.id  = :id or (:id = 0 and p.processInstanceId = :processInstanceId)) ")
//    Optional<ArTransHeader> findByCompanyIdAndIdOrProcessInstanceId(@Param("companyId") Long companyId,
//                                                                    @Param("id") Long id,
//                                                                    @Param("processInstanceId") Long processInstanceId);



//    Optional<ArTransHeader> findByCompanyIdAndProcessInstanceId(Long cid, Long id);

    Optional<ArTransHeader> findByCompanyIdAndReferenceDocumentAndTransactionTypeIdAndCancelStatusAndCustomerIdAndPeriodId(
            Long cid, String referenceDocument, Long transactionTypeId, Integer cancelStatus, Long customerId, Long periodId);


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

                FROM ArTransHeader prd
                WHERE prd.companyId = :cid and prd.status = 1
            """)
    TaskCountResponse countTaskSummary(
            @Param("cid") Long cid,
            @Param("uid") String uid
    );

    List<ArTransHeader> findByCompanyIdAndDocumentNumberIn(Long companyId, Collection<String> documentNumbers);

    @Query("SELECT ar FROM ArTransHeader ar WHERE ar.companyId = :companyId " +
           "AND ar.status = 1 " +
           "AND ar.transStage = 3 " +
           "AND (ar.cancelStatus IS NULL OR ar.cancelStatus = 0) " +
           "AND (ar.arDocType IS NULL OR ar.arDocType IN (1, 5)) " +
           "AND (cast(:fromDate as timestamp) IS NULL OR COALESCE(ar.dueDate, ar.baseLineDate, ar.postingDate, ar.docDate) >= :fromDate) " +
           "AND (cast(:toDate as timestamp) IS NULL OR COALESCE(ar.dueDate, ar.baseLineDate, ar.postingDate, ar.docDate) <= :toDate) " +
           "ORDER BY COALESCE(ar.dueDate, ar.baseLineDate, ar.postingDate, ar.docDate, ar.createDate) ASC")
    List<ArTransHeader> findApprovedInvoicesForForecast(
            @Param("companyId") Long companyId,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );
}