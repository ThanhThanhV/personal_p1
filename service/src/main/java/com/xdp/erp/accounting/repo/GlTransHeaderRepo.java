package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.DocumentOffsettingDTO;
import com.xdp.erp.accounting.dto.GlUpdateAccountHistoryDTO;
import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import java.util.*;


public interface GlTransHeaderRepo extends BaseRepo<GlTransHeader, Long> {

//    Optional<GlTransHeader> findByCompanyIdAndProcessInstanceId(Long companyId, Long id);

    List<GlTransHeader> findAllByCompanyId(Long cid);

    List<GlTransHeader> findByCompanyIdAndFuncIdAndCancelStatusIsNot(Long companyId, Long funcId, Integer cancelStatus);

    List<GlTransHeader> findByTransactionStage(Integer stage);
    List<GlTransHeader> findByIdInAndCancelStatusInAndStatus(List<Long> ids, List<Integer> cancelstatus, Integer status);
    Optional<GlTransHeader> findByCompanyIdAndDocumentNumberAndStatus(Long cid, String documentNumber, Integer status);
    Optional<GlTransHeader> findByCompanyIdAndDocumentNumberAndPeriodIdAndStatus(Long cid, String documentNumber, Long periodId, Integer status);

    Optional<GlTransHeader> findByCompanyIdAndId(Long cid, Long id);

    List<GlTransHeader> findByCompanyIdAndFuncIdAndFuncTypeAndStatus(Long cid, Long referenceId, Integer transType, Integer status);

    List<GlTransHeader> findByCompanyIdAndExchangeRateIdAndIdInAndStatus(Long cid, Long exchangeRateId, List<Long> transHeaderIds, Integer status);

    Long countByCompanyIdAndIdLessThanEqual(long cid, Long id);

    Long countByCompanyIdAndSalePersonIdInAndStatus(Long cid, List<Long> salePersonIds, Integer status);

    Long countByCompanyIdAndExchangeRateIdInAndStatus(Long cid, List<Long> exchangeRateIds, Integer status);

    Optional<GlTransHeader> findByCompanyIdAndStatusAndFuncId(Long cid, Integer status, Long funcId);

    boolean existsByCompanyIdAndFuncIdAndStatus(Long cid, Long funcId, Integer status);

    @Query(value = "select th " +
            " from GlTransHeader th " +
            " where (th.companyId = :companyId) " +
            " and (th.status = :status or -1 = :status) "
    )
    List<GlTransHeader> getAll(
            @Param("companyId") Long cid
            , @Param("status") Integer status);


    @Query(value = " select th.id as id " +
            ", th.transactionTypeId as transactionTypeId " +
            ", th.postingDate as postingDate  " +
            ", th.documentNumber as documentNumber  " +
            ", th.description as description  " +
            ", th.currencyId as currencyId  " +
            ", th.transactionStage as transactionStage  " +
            ", th.createBy as createBy  " +
            ", th.createDate as createDate  " +
            ", th.updateBy as updateBy  " +
            ", th.modifiedDate as modifiedDate " +
            ", th.salePersonId as salePersonId " +
            ", th.editFromId as editFromId " +
            ", thp.documentNumber as editfromDocNumber " +
            ", thc.documentNumber as cancelFromDocNumber" +
            ", th.sobId as sobId " +
            ", th.documentTypeId as documentTypeId " +
            ", th.referenceDocument as referenceDocument " +
            ", th.docDate as docDate " +
            ", th.exchangeRate as exchangeRate " +
            ", th.postingType as postingType " +
            ", th.approvedBy as approvedBy " +
            ", th.approvedDate as approvedDate " +
            ", th.periodId as periodId " +
            ", th.moduleId as moduleId" +
            ", th.paymentMethod as paymentMethod" +
            ", th.funcType as funcType " +
            ", th.printFormatId as printFormatId " +
            ", th.printFormatNumber as printFormatNumber " +
            ", th.taxId as taxId " +
            ", th.taxCal as taxCal " +
            ", i.invoiceNumber as invoiceNumber " +
            ", i.invoiceFormat as invoiceFormat " +
            ", i.invoiceSign as invoiceSign " +
            ", i.taxCategory as taxCategory " +
            ", i.partnerIssueId as partnerIssueId " +
            ", th.namePartner as namePartner " +
            ", th.address as address " +
            ", th.cashflowTypeId as cashflowTypeId " +
            ", th.cancelStatus as cancelStatus" +
            ",  sum(abs(ti.transactionAmount)) as totalTransactionAmount " +
            ",  sum(abs(ti.localAmount)) as totalLocalAmount " +
            " from GlTransHeader th " +
            " left join Invoice i on i.transHeaderId = th.id and i.status = 1 " +
            " left join GlTransHeader thp on thp.id = th.editFromId and thp.status = 1" +
            " left join GlTransHeader thc on thc.id = th.cancelFromId and thc.status = 1" +
            " left join GlTransDetails ti on ti.glTransHeaderId = th.id and ti.status = 1 and ti.recordType = 1 " +
            " where th.status = 1 " +
            " and th.companyId = :companyId" +
            " and (th.transactionTypeId in (:transactionTypeIdsToQuery) or 0 in (:transactionTypeIdsToQuery)) " +
            " and (th.currencyId in (:currencyIdsToQuery) or 0 in (:currencyIdsToQuery)) " +
            " and (th.transactionStage in (:transactionStagesToQuery) or 0 in (:transactionStagesToQuery)) " +
            " and (th.postingType in (:postingTypesToQuery) or 0 in (:postingTypesToQuery)) " +
//            " and (th.cancelStatus in (:cancelStatus) or 4 in (:cancelStatus)) " +
            " and (th.cancelStatus in (:cancelStatus)) " +
            " and (:moduleId is null or th.moduleId = :moduleId) " +
            " and (cast(:fromDate as timestamp) is null or th.postingDate >= :fromDate)" +
            " and (cast(:toDate as timestamp) is null or th.postingDate < :toDate)" +
            " and (lower(concat(coalesce(th.documentNumber, ''), coalesce(th.printFormatNumber,''), coalesce(th.description, ''), coalesce(th.referenceDocument, '')))" +
            " like lower(concat('%',:search,'%')) or (coalesce(:search, '#') = '#') )" +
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
            "                                             OR (:statusWork = 2 AND wt.status IN (1, 3))))   ))" +
            " group by th.id, th.transactionTypeId, th.postingDate, th.documentNumber, th.description, th.exchangeRateId," +
            " th.transactionStage, th.createBy, th.createDate, th.updateBy, th.modifiedDate, th.salePersonId, th.editFromId," +
            " thp.documentNumber, th.sobId, th.documentTypeId, th.referenceDocument, th.docDate, th.exchangeRate, th.postingType, th.cashflowTypeId, i.invoiceFormat, i.invoiceNumber, i.invoiceSign, i.partnerIssueId, i.taxCategory, i.transHeaderId , thc.documentNumber " +
            " having (:fromAmount is null or sum(abs(ti.localAmount)) >= :fromAmount)" +
            " and (:toAmount is null or sum(abs(ti.localAmount)) <= :toAmount)" +
            " order by th.postingDate desc "
    )
    Page<Map<String, Object>> search(
            @Param("companyId") Long cid
            , @Param("search") String search
            , @Param("transactionTypeIdsToQuery") List<Long> transactionTypeIdsToQuery
            , @Param("currencyIdsToQuery") List<Long> currencyIdsToQuery
            , @Param("transactionStagesToQuery") List<Integer> transactionStagesToQuery
            , @Param("cancelStatus") List<Integer> cancelStatusToQuery
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
            , @Param("statusWork") Integer statusWork
            , @Param("uid") String uid
            , @Param("fromAmount") BigDecimal fromAmount
            , @Param("toAmount") BigDecimal toAmount
            , @Param("moduleId") Long moduleId
            , @Param("postingTypesToQuery") List<Integer> postingTypesToQuery
            , Pageable pageable
    );

    // Chứng từ đủ điều kiện huỷ hàng loạt: tương đương GlTransHeaderService.checkCancelMulti,
    // 2 NOT EXISTS cuối tương đương getCancelBlockReason
    @Query(value = " select th from GlTransHeader th " +
            " where th.status = 1 " +
            " and th.companyId = :companyId " +
            " and th.moduleId in (:moduleIds) " +
            " and th.transactionStage = :approvedStage " +
            " and (th.cancelStatus is null or th.cancelStatus = :cancelStatusNormal) " +
            " and th.funcType in (:funcTypes) " +
            " and (cast(:fromDate as timestamp) is null or th.postingDate >= :fromDate)" +
            " and (cast(:toDate as timestamp) is null or th.postingDate < :toDate)" +
            // đã có chứng từ huỷ chưa bị từ chối
            " and not exists (select 1 from GlTransHeader c " +
            "       where c.companyId = th.companyId and c.status = 1 " +
            "       and c.cancelFromId = th.id and c.transactionStage <> :rejectStage) " +
            // còn chứng từ điều chỉnh chưa bị từ chối / chưa bị huỷ
            " and not exists (select 1 from GlTransHeader a " +
            "       where a.companyId = th.companyId and a.status = 1 " +
            "       and a.editFromId = th.id and a.transactionStage <> :rejectStage " +
            "       and (a.cancelStatus is null or a.cancelStatus <> :cancelStatusCanceled)) " +
            " order by th.postingDate desc, th.id desc ")
    Page<GlTransHeader> listCancelableDocuments(
            @Param("companyId") Long cid
            , @Param("moduleIds") List<Long> moduleIds
            , @Param("approvedStage") Integer approvedStage
            , @Param("rejectStage") Integer rejectStage
            , @Param("cancelStatusNormal") Integer cancelStatusNormal
            , @Param("cancelStatusCanceled") Integer cancelStatusCanceled
            , @Param("funcTypes") List<Integer> funcTypes
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
            , Pageable pageable
    );

    @Query(value = " select th.id as id " +
            ", th.transactionTypeId as transactionTypeId " +
            ", th.postingDate as postingDate  " +
            ", th.documentNumber as documentNumber  " +
            ", th.description as description  " +
            ", th.currencyId as currencyId  " +
            ", th.transactionStage as transactionStage  " +
            ", th.createBy as createBy  " +
            ", th.createDate as createDate  " +
            ", th.updateBy as updateBy  " +
            ", th.modifiedDate as modifiedDate " +
            ", th.salePersonId as salePersonId " +
            ", th.editFromId as editFromId " +
            ", th.sobId as sobId " +
            ", th.documentTypeId as documentTypeId " +
            ", th.referenceDocument as referenceDocument " +
            ", th.docDate as docDate " +
            ", th.exchangeRate as exchangeRate " +
            ", th.postingType as postingType " +
            ", th.approvedBy as approvedBy " +
            ", th.approvedDate as approvedDate " +
            ", th.periodId as periodId " +
            ", th.moduleId as moduleId" +
            ", th.paymentMethod as paymentMethod" +
            ", th.funcType as funcType " +
            ", th.printFormatId as printFormatId " +
            ", th.printFormatNumber as printFormatNumber " +
            ", th.taxId as taxId " +
            ", th.taxCal as taxCal " +
            ", th.namePartner as namePartner " +
            ", th.address as address " +
            ", th.cashflowTypeId as cashflowTypeId " +
            ", th.cancelStatus as cancelStatus" +
            ",  sum(abs(ti.transactionAmount)) as totalTransactionAmount " +
            ",  sum(abs(ti.localAmount)) as totalLocalAmount " +
            " from GlTransHeader th " +
            " join GlTransDetails ti on ti.glTransHeaderId = th.id and ti.status = 1 and ti.recordType = :recordType and ti.accountId = :accountId " +
            " where th.status = 1 " +
            " and th.companyId = :companyId" +
            " and (lower(concat(coalesce(th.documentNumber, ''), coalesce(th.printFormatNumber,''), coalesce(th.description, ''), coalesce(th.referenceDocument, '')))" +
            " like lower(concat('%',:search,'%')) or (coalesce(:search, '#') = '#') )" +
            " group by th.id, th.transactionTypeId, th.postingDate, th.documentNumber, th.description, th.exchangeRateId," +
            " th.transactionStage, th.createBy, th.createDate, th.updateBy, th.modifiedDate, th.salePersonId, th.editFromId," +
            " th.sobId, th.documentTypeId, th.referenceDocument, th.docDate, th.exchangeRate, th.postingType, th.cashflowTypeId "
    )
    List<Map<String, Object>> searchByTransDetail(
            @Param("companyId") Long cid
            , @Param("recordType") Integer recordType
            , @Param("accountId") Long accountId
            , @Param("search") String search
    );

    @Query(value = " select th.id as id " +
            ", th.transactionTypeId as transactionTypeId " +
            ", th.postingDate as postingDate  " +
            ", th.documentNumber as documentNumber  " +
            ", th.description as description  " +
            ", th.exchangeRateId as exchangeRateId  " +
            ", th.transactionStage as transactionStage  " +
            ", th.createBy as createBy  " +
            ", th.createDate as createDate  " +
            ", th.updateBy as updateBy  " +
            ", th.modifiedDate as modifiedDate " +
            ", th.salePersonId as salePersonId " +
            ", th.editFromId as editFromId " +
            ", thp.documentNumber as editfromDocNumber " +
            ", th.sobId as sobId " +
            ", th.documentTypeId as documentTypeId " +
            ", th.referenceDocument as referenceDocument " +
            ", th.docDate as docDate " +
            ", th.exchangeRate as exchangeRate " +
            ", th.postingType as postingType " +
            ", th.cashflowTypeId as cashflowTypeId " +
            ", th.approvedBy as approvedBy " +
            ", th.approvedDate as approvedDate " +
            ",  sum(abs(ti.transactionAmount)) as totalTransactionAmount " +
            ",  sum(abs(ti.localAmount)) as totalLocalAmount " +
            " from GlTransHeader th " +
            " left join GlTransHeader thp on thp.id = th.editFromId and thp.status = 1" +
            " left join GlTransDetails ti on ti.glTransHeaderId = th.id and ti.status = 1 and ti.recordType = 1 " +
            " where th.status = 1 " +
            " and th.companyId = :companyId" +
            " and ((th.funcType = :funcType) or (0 = :funcType))" +
            " and (th.transactionTypeId in (:transactionTypeIdsToQuery) or 0 in (:transactionTypeIdsToQuery)) " +
            " and (th.exchangeRateId in (:exchangeRateIdsToQuery) or 0 in (:exchangeRateIdsToQuery)) " +
            " and (th.transactionStage in (:transactionStagesToQuery) or 0 in (:transactionStagesToQuery)) " +
            " and (cast(:fromDate as timestamp) is null or th.postingDate >= :fromDate)" +
            " and (cast(:toDate as timestamp) is null or th.postingDate < :toDate)" +
            " and (lower(concat(coalesce(th.documentNumber, ''), coalesce(thp.documentNumber, '')))" +
            " like lower(concat('%',:search,'%'))) " +
            " or (coalesce(:search, '#') = '#') "
            + " group by th.id, th.transactionTypeId, th.postingDate, th.documentNumber, th.description, th.exchangeRateId, th.transactionStage, th.createBy, th.createDate, th.updateBy, th.modifiedDate, th.salePersonId, th.editFromId, thp.documentNumber, th.sobId, th.documentTypeId, th.referenceDocument, th.docDate, th.exchangeRate, th.postingType, th.cashflowTypeId "
    )
    Page<Map<String, Object>> searchByType(
            @Param("companyId") Long cid
            , @Param("search") String search
            , @Param("transactionTypeIdsToQuery") List<Long> transactionTypeIdsToQuery
            , @Param("exchangeRateIdsToQuery") List<Long> exchangeRateIdsToQuery
            , @Param("transactionStagesToQuery") List<Integer> transactionStagesToQuery
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
            , @Param("funcType") Integer funcType
            , Pageable pageable
    );

    @Query(value = "select new com.xdp.erp.accounting.dto.GlUpdateAccountHistoryDTO(" +
            "ath.id" +
            ", ath.companyId" +
            ", ath.createBy" +
            ", ath.postingDate" +
            ", ath.documentNumber" +
            ", ath.currencyId" +
            ", ath.periodId" +
            ", atd.id" +
            ", atd.recordType" +
            ", atd.accountId" +
            ", atd.transactionAmount" +
            ", atd.localAmount)" +
            " from GlTransHeader ath " +
            " inner join GlTransDetails atd on atd.glTransHeaderId = ath.id and atd.status = 1 " +
            " where (ath.companyId = :companyId or 0 = :companyId) " +
            " and (ath.periodId in :periodIds or 0 in :periodIds) " +
            " and (atd.accountId in :accountIds or 0 in :accountIds) " +
            " and ath.status = 1" +
            " and ath.transactionStage = 3" +
            " and ath.cancelStatus = 0"
    )
    List<GlUpdateAccountHistoryDTO> listByGlUpdateHistory(
            @Param("companyId") Long companyId
            , @Param("periodIds") List<Long> periodIds
            , @Param("accountIds") List<Long> accountIds
    );


    @Query(value = "select th from GlTransHeader th where th.companyId = :cid and th.status = :status " +
            "and th.transactionStage = :transactionStage")
    List<GlTransHeader> getForPrepayment(
            @Param("cid") Long cid,
            @Param("transactionStage") int transactionStage,
            @Param("status") int status);

    @Query(value = "select th from GlTransHeader th where th.status = 1 and th.id in :createdGlIds")
    List<GlTransHeader> getByListId(
            @Param("createdGlIds") Set<Long> createdGlIds
    );

    @Query(value = "select th from GlTransHeader th where th.companyId = :cid and th.status = :status " +
            "and th.transactionStage = 3 " +
            "and th.id not in (select oah.transHeaderId from OffsettingAccountHeader oah where oah.offsetStatus = 1) " +
            "and (th.id in :glTransIds)")
    List<GlTransHeader> getForAutoOffset(
            @Param("cid") Long cid,
            @Param("glTransIds") List<Long> glTransIds,
            @Param("status") int status);

    List<GlTransHeader> findAllByCompanyIdAndDocumentNumberInAndStatus(Long cid, Set<String> documentNumber, Integer status);

    List<GlTransHeader> findAllByCompanyIdAndDocumentNumberAndStatus(Long cid, String documentNumber, Integer status);

    List<GlTransHeader> findAllByCompanyIdAndStatusAndIdIn(Long cid, Integer status, List<Long> ids);
    List<GlTransHeader> findAllByCompanyIdAndStatusAndIdInAndCancelStatus(Long cid, Integer status, List<Long> ids, Integer cancelStatus);

    @Query(value = "select case when count(th) > 0 then true else false end from GlTransHeader th " +
            "where th.companyId = :cid and th.sobId = :sobId and th.status = :status")
    Boolean existsByCoaId(
            @Param("cid") Long cid,
            @Param("sobId") Long sobId,
            @Param("status") Integer status);


    @Query(value = "select g " +
            "from GlTransHeader g " +
            "left join ApTransHeader aph on aph.id = g.funcId and g.moduleId = 5 " +
            "left join ArTransHeader arh on arh.id = g.funcId and g.moduleId = 2 " +
            "where g.companyId = :cid and g.transactionStage = 3 and g.status = 1 " +
            "and (g.cancelStatus in :listCancelStatus " +
            "or aph.cancelStatus in :listCancelStatus " +
            "or arh.cancelStatus in :listCancelStatus ) " +  //ba Khanh y/c sua
            "and g.sobId = :sobId " +
            "and (lower(concat(coalesce(g.documentNumber, ''), ' ', coalesce(g.description, ''), ' ')) " +
            "like lower(concat('%', :search, '%')) " +
            // search theo cả số hoá đơn (bảng invoice, join theo trans_header_id = g.id) - dùng EXISTS
            // (không phải join trực tiếp vào g) để không nhân bản dòng g nếu 1 trans_header_id có nhiều
            // hơn 1 invoice active; record không có invoice vẫn không bị loại vì đây chỉ là điều kiện
            // OR bổ sung cho search, không phải điều kiện bắt buộc.
            "or exists (select 1 from Invoice inv where inv.transHeaderId = g.id and inv.status = 1 " +
            "and lower(coalesce(inv.invoiceNumber, '')) like lower(concat('%', :search, '%'))) " +
            "or COALESCE(:search, '#') = '#') " +
            "and g.postingDate >= :fromDate " +
            "and g.postingDate <= :toDate " +
            "      and ( -1 in :valid or (0 in :valid and 1 in :valid) " +
            "         or ( 1 in :valid " +
            "            and 0 not in :valid " +
            "            and (g.valid = 1 or g.valid is null)) " +
            "         or ( 0 in :valid " +
            "            and 1 not in :valid " +
            "            and g.valid = 0 ))" +
            "order by g.postingDate asc ")
    List<GlTransHeader> getForGLGeneralLedger(@Param("cid") Long cid,
                                              @Param("listCancelStatus") List<Integer> listCancelStatus,
                                              @Param("sobId") Long sobId,
                                              @Param("fromDate") Instant fromDate,
                                              @Param("toDate") Instant toDate,
                                              @Param("valid") List<Integer> valid,
                                              @Param("search") String search);

    @Query(value = "SELECT gth.id AS id, gth.description AS description, " +
            "gth.currency_id AS currency_id, " +
            "gth.print_format_number AS print_format_number, " +
            "gth.document_number AS document_number, " +
            "gth.posting_date AS posting_date, " +
            "CASE " +
            "    WHEN gth.module_id = 2 THEN " +
            "        (SELECT c.account_name " +
            "         FROM md_service.crm_customer c " +
            "         LEFT JOIN {h-schema}ar_trans_header ath ON c.id = ath.customer_id " +
            "         WHERE gth.func_id = ath.id) " +
            "    WHEN gth.module_id = 5 THEN " +
            "        (SELECT v.name_vi_pri " +
            "         FROM md_service.vendor v " +
            "         LEFT JOIN {h-schema}ap_trans_header ap ON v.id = ap.vendor_id " +
            "         WHERE gth.func_id = ap.id) " +
            "    WHEN gth.module_id IN (1, 3) THEN " +
            "         (SELECT gth2.name_partner " +
            "         FROM {h-schema}gl_trans_header gth2   " +
            "         WHERE gth2.id = :id) " +
            "    ELSE NULL " +
            "END AS payer_name, " +
            "CASE " +
            "    WHEN gth.module_id = 2 THEN " +
            "        (SELECT c.account_address " +
            "         FROM md_service.crm_customer c " +
            "         LEFT JOIN {h-schema}ar_trans_header ath ON c.id = ath.customer_id " +
            "         WHERE gth.func_id = ath.id) " +
            "    WHEN gth.module_id = 5 THEN " +
            "        (SELECT v.address1 " +
            "         FROM md_service.vendor v " +
            "         LEFT JOIN {h-schema}ap_trans_header ap ON v.id = ap.vendor_id " +
            "         WHERE gth.func_id = ap.id) " +
            "    WHEN gth.module_id IN (1, 3) THEN " +
            "         (SELECT gth2.address " +
            "         FROM {h-schema}gl_trans_header gth2   " +
            "         WHERE gth2.id = :id) " +
            "    ELSE NULL " +
            "END AS payer_address, " +
            "(" +
            "    SELECT MAX(a.account_code) AS account_code " +
            "    FROM md_service.erp_account a " +
            "    INNER JOIN {h-schema}gl_trans_details gtd ON gtd.account_id = a.id " +
            "    WHERE gtd.gl_trans_header_id = gth.id AND a.account_type = 4 AND house_bank_id IS NOT NULL " +
            ") " +
            "FROM {h-schema}gl_trans_header gth " +
            "WHERE gth.id = :id " +
            "AND gth.company_id = :cid", nativeQuery = true)
    Map<String,Object> findPrintDebit(@Param("cid") Long cid, @Param("id") Long id);

    @Query(value = "   select hb.bank_account  from md_service.erp_account a " +
            "left join md_service.erp_house_bank hb on a.house_bank_id = hb.id  " +
            "where  a.account_code = :accountCode  and hb.company_id=:cid",nativeQuery = true)
    Long findBankAccountIdByAccountCode(@Param("accountCode") String accountCode,@Param("cid") Long cid);

    @Query(value =  "  select b.bank_name  from md_service.erp_account a left join" +
            "  md_service.erp_house_bank hb on a.house_bank_id =hb.id left join" +
            " md_service.bank b   on b.id  = hb.bank_id  where a.account_code=:accountCode and b.company_id=:cid",nativeQuery = true)
    String findBankNameByAccountCode(@Param("accountCode") String accountCode,@Param("cid") Long cid);

    @Query(value = "  select  cc.local_currency_id  from md_service.erp_company_code cc " +
            "left join {h-schema}gl_trans_header gth  on cc.company_id =gth.company_id " +
            " where gth.id =:id and cc.company_id=:cid and cc.status=1",nativeQuery = true)
    Long findLocalCurrencyIdByGlTransHeaderId(@Param("id") Long id,@Param("cid") Long cid);

    GlTransHeader findByCompanyIdAndStatusAndCancelFromIdAndTransactionStageEquals(Long cid, Integer status, Long cancelFromId , Integer transactionStage);

    @Query(value = "select g " +
            "from GlTransHeader g " +
            "where g.companyId = :cid and g.transactionStage != :transactionStage and g.status = :status and g.cancelFromId = :cancelFromId"
    )
    GlTransHeader getByCancelFromIdAndTransactionStage(@Param("cid") Long cid,
                                                       @Param("status") Integer status,
                                                       @Param("cancelFromId") Long cancelFromId,
                                                       @Param("transactionStage") Integer transactionStage);
    List<GlTransHeader> findAllByCompanyIdAndStatusAndEditFromId(Long cid, Integer status, Long editFromId);

    @Query(value = "select c.name from md_service.unit c where c.id = :id and c.company_id = :cid", nativeQuery = true)
    String findCurrencyByIdAndCompanyId(@Param("id") Long currencyId, @Param("cid") Long cid);

    @Query(value = "select  * from md_service.erp_account a  where a.company_id =:cid and a.status=1",nativeQuery = true)
    List<Map<String,Object>> findAllAccountByCompanyId(@Param("cid") Long cid);


    @Query(value = " select th.id as id " +
            ", th.transactionTypeId as transactionTypeId " +
            ", th.postingDate as postingDate  " +
            ", th.documentNumber as documentNumber  " +
            ", th.printFormatNumber as printFormatNumber " +
            ", th.description as description  " +
            ", th.currencyId as currencyId  " +
            ", th.exchangeRateId as exchangeRateId  " +
            ", th.transactionStage as transactionStage  " +
            ", th.cancelStatus as cancelStatus" +
            ", th.createBy as createBy  " +
            ", th.createDate as createDate  " +
            ", th.updateBy as updateBy  " +
            ", th.modifiedDate as modifiedDate " +
            ", thc.documentNumber as cancelFromDocNumber " +
            ", th.sobId as sobId " +
            ", th.documentTypeId as documentTypeId " +
            ", th.referenceDocument as referenceDocument " +
            ", th.docDate as docDate " +
            ", th.exchangeRate as exchangeRate " +
            ", th.postingType as postingType " +
            ", th.approvedBy as approvedBy " +
            ", th.approvedDate as approvedDate " +
            ",  sum(abs(ti.transactionAmount)) as totalTransactionAmount " +
            ",  sum(abs(ti.localAmount)) as totalLocalAmount " +
            " from GlTransHeader th " +
            " left join GlTransHeader thc on thc.id = th.cancelFromId and thc.status = 1" +
            " left join GlTransHeader thp on thp.id = th.editFromId and thp.status = 1" +
            " left join GlTransDetails ti on ti.glTransHeaderId = th.id and ti.status = 1 and ti.recordType = 1 " +
            " where th.status = 1 " +
            " and th.companyId = :companyId and  th.id in :ids" +
            " group by th.id, th.transactionTypeId, th.postingDate, th.documentNumber, th.description, th.exchangeRateId, th.transactionStage, th.createBy, th.createDate, th.updateBy, th.modifiedDate, th.salePersonId, th.editFromId, thp.documentNumber, th.sobId, th.documentTypeId, th.referenceDocument, th.docDate, th.exchangeRate, th.postingType ,th.currencyId,thc.documentNumber" +
            " order by th.printFormatNumber desc "
    )
    List<Map<String, Object>> exportListGL(
            @Param("companyId") Long cid,
            @Param("ids") List<Long> ids
    );

    @Query(value = "SELECT  th.id AS id, " +
            "               th.transactionTypeId AS transactionTypeId, " +
            "               th.postingDate AS postingDate, " +
            "               th.documentNumber AS documentNumber, " +
            "               th.printFormatNumber AS printFormatNumber, " +
            "               th.description AS description, " +
            "               th.currencyId AS currencyId, " +
            "               th.transactionStage AS transactionStage, " +
            "               th.cancelStatus AS cancelStatus, " +
            "               thp.documentNumber as editFromDocNumber, " +
            "               thc.documentNumber as cancelFromDocNumber, " +
            "               th.referenceDocument AS referenceDocument, " +
            "               th.docDate AS docDate, " +
            "               th.exchangeRate AS exchangeRate, " +
            "               th.postingType AS postingType, " +
            "               th.editFromId AS editFromId, " +
            "               SUM(ABS(ti.transactionAmount)) AS totalTransactionAmount, " +
            "               SUM(ABS(ti.localAmount)) AS totalLocalAmount " +
            "   FROM GlTransHeader th " +
            "       LEFT JOIN GlTransHeader thc ON thc.id = th.cancelFromId AND thc.status = 1 " +
            "       LEFT JOIN GlTransHeader thp ON thp.id = th.editFromId AND thp.status = 1 " +
            "       LEFT JOIN GlTransDetails ti ON ti.glTransHeaderId = th.id AND ti.status = 1 AND ti.recordType = 1 " +
            "   WHERE th.status = 1 " +
            "       AND th.companyId = :cid " +
            "       AND th.id IN :ids " +
            "   GROUP BY th.id, th.transactionTypeId, th.postingDate, th.documentNumber, th.printFormatNumber, th.description, " +
            "           th.currencyId, th.transactionStage, th.cancelStatus, thp.documentNumber, thc.documentNumber, " +
            "           th.referenceDocument, th.docDate, th.exchangeRate, th.postingType " +
            "   ORDER BY th.createDate DESC ")
    List<Map<String, Object>> exportTransHeaderGL(@Param("cid") Long cid, @Param("ids") Set<Long> ids);


//    @Query(value = "select  * from erp_md_service.transaction_type tt  where tt.company_id=:cid ",nativeQuery = true)
//    List<Map<String,Object>> findAllTransactionTypeByCompanyId(@Param("cid") Long cid);


//    @Query(value = "select  * from erp_md_service.currency tt  where tt.company_id=:cid ",nativeQuery = true)
//    List<Map<String,Object>> findAllCurrencyByCompanyId(@Param("cid") Long cid);

    @Query(value = "SELECT DISTINCT NEW com.xdp.erp.accounting.dto.DocumentOffsettingDTO(" +
            "           th.id, th.documentNumber, th.fiscalYearId, th.documentTypeId, th.postingDate, th.periodId, " +
            "           th.description, th.currencyId, th.currencyId, th.updateBy, th.modifiedDate, th.createBy, " +
            "           th.createDate, CASE WHEN COUNT(oah) > 0 THEN 1 ELSE 0 END) " +
            "   FROM GlTransHeader th LEFT JOIN OffsettingAccountHeader oah ON oah.transHeaderId = th.id AND oah.offsetStatus = 1 " +
            "   WHERE th.companyId = :cid " +
            "       AND th.status = 1 " +
            "       AND th.id IN (:ids) " +
            "   GROUP BY th.id, th.documentNumber, th.fiscalYearId, th.documentTypeId, th.postingDate, th.periodId, " +
            "            th.description, th.currencyId, th.updateBy, th.modifiedDate, th.createBy, th.createDate " +
            "   ORDER BY th.createDate DESC ")
    Optional<List<DocumentOffsettingDTO>> findAllByCompanyIdAndIds(@Param("cid") Long cid, @Param("ids") Set<Long> ids);

    Optional<GlTransHeader> findByCompanyIdAndReferenceDocument(Long cid, String result);

//    @Query("select p " +
//            " from GlTransHeader p" +
//            " where p.companyId = :companyId" +
//            " and (p.processInstanceId = :processInstanceId or (:processInstanceId = 0L and p.id = :id) ) " +
//            " and (p.id  = :id or (:id = 0 and p.processInstanceId = :processInstanceId)) ")
//    Optional<GlTransHeader> findByCompanyIdAndIdOrProcessInstanceId(@Param("companyId") Long companyId,
//                                                                   @Param("id") Long id,
//                                                                   @Param("processInstanceId") Long processInstanceId);

    @Query(value = """
    SELECT * FROM (
        SELECT ard.id, arh.period_id
        FROM {h-schema}ar_trans_header arh 
        JOIN {h-schema}ar_trans_details ard 
            ON arh.id = ard.ar_trans_header_id
        WHERE arh.trans_stage = :transStage 
          AND ard.id IN (:detailIds)
          AND arh.period_id IN (:periodIds)

        UNION ALL

        SELECT apd.id, aph.period_id 
        FROM {h-schema}ap_trans_header aph 
        JOIN {h-schema}ap_trans_details apd 
            ON aph.id = apd.ap_trans_header_id 
        WHERE aph.trans_stage = :transStage
          AND apd.id IN (:detailIds)
          AND aph.period_id IN (:periodIds)

        UNION ALL

        SELECT gld.id, glh.period_id 
        FROM {h-schema}gl_trans_header glh 
        JOIN {h-schema}gl_trans_details gld 
            ON glh.id = gld.gl_trans_header_id
        WHERE glh.transaction_stage = :transStage
          AND gld.id IN (:detailIds)
          AND glh.period_id IN (:periodIds)
    ) AS combined
    """, nativeQuery = true)
    List<Map<String, Object>> findApprovedTransactionHeader(
            @Param("transStage") Integer transStage,
            @Param("detailIds") List<Long> detailIds,
            @Param("periodIds") List<Long> periodIds
    );

    Optional<GlTransHeader> findByCompanyIdAndModuleIdAndFuncTypeAndFuncIdAndPeriodIdAndDocumentNumberAndTransactionTypeIdAndReferenceDocument(
            Long companyId,
            Long moduleId,
            Integer funcType,
            Long funcId,
            Long periodId,
            String documentNumber,
            Long transactionTypeId,
            String referenceDocument
    );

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

                FROM GlTransHeader prd
                WHERE prd.companyId = :cid and prd.status = 1
            """)
    TaskCountResponse countTaskSummary(
            @Param("cid") Long cid,
            @Param("uid") String uid
    );

    @Query("SELECT gl FROM GlTransHeader gl WHERE gl.companyId = :companyId " +
           "AND gl.status = 1 " +
           "AND gl.transactionStage = 3 " +
           "AND (gl.cancelStatus IS NULL OR gl.cancelStatus = 0) " +
           "AND (cast(:fromDate as timestamp) IS NULL OR COALESCE(gl.postingDate, gl.docDate, gl.createDate) >= :fromDate) " +
           "AND (cast(:toDate as timestamp) IS NULL OR COALESCE(gl.postingDate, gl.docDate, gl.createDate) <= :toDate) " +
           "ORDER BY COALESCE(gl.postingDate, gl.docDate, gl.createDate) ASC, gl.id ASC")
    List<GlTransHeader> findApprovedGlTransactionsForForecast(
            @Param("companyId") Long companyId,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );
}