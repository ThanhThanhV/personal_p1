package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.model.FaTransHeader;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface FaTransHeaderRepo extends BaseRepo<FaTransHeader, Long> {

    Optional<FaTransHeader> findByCompanyIdAndId(long cid, Long id);

//    Optional<FaTransHeader> findByCompanyIdAndProcessInstanceId(Long companyId, Long id);

    List<FaTransHeader> findByCompanyIdAndDocumentNumber(Long cid, String documentNumber);

    Optional<FaTransHeader> findByCompanyIdAndDocumentNumberAndStatus(Long cid, String documentNumber, Integer status);

    List<FaTransHeader> findByTransactionStage(Integer stage);

    List<FaTransHeader> findByCompanyIdAndAssetIdAndFuncTypeAndTransactionStageAndStatus(
            Long cid, Long assetId, Integer funcType, Integer transactionStage, Integer status
    );

    List<FaTransHeader> findByCompanyIdAndAssetIdAndStatus(
            Long cid, Long assetId, Integer status
    );

    List<FaTransHeader> findByCompanyIdAndAssetIdAndFuncTypeAndStatus(
            Long cid, Long assetId, Integer functype, Integer status
    );

    @Query(value = "SELECT * FROM {h-schema}fa_trans_header " +
            "WHERE company_id = :companyId " +
            "AND asset_id = :assetId " +
            "AND func_type = :funcType " +
            "AND date_trunc('day', CAST(create_date AS TIMESTAMP)) = date_trunc('day', CAST(:createDate AS TIMESTAMP)) " +
            "AND status = :status", nativeQuery = true)
    List<FaTransHeader> findByCompanyIdAndAssetIdAndFuncTypeAndCreateDateAndStatus(
            @Param("companyId") Long companyId,
            @Param("assetId") Long assetId,
            @Param("funcType") Integer funcType,
            @Param("createDate") Instant createDate,
            @Param("status") Integer status
    );

    @Query(value = "SELECT f FROM FaTransHeader f " +
            "WHERE f.companyId = :companyId " +
            "AND f.assetId = :assetId " +
            "AND (f.funcType IN (:funcTypes) or -1 in (:funcTypes) )" +
            "AND f.status = :status and f.transactionStage = 3 " +
            "order by f.postingDate asc, f.documentNumber asc")
    List<FaTransHeader> findByCompanyIdAndAssetIdAndInFuncTypesAndStatus(
            @Param("companyId") Long companyId,
            @Param("assetId") Long assetId,
            @Param("funcTypes") List<Integer> funcTypes,
            @Param("status") Integer status
    );


    //get list of FaTransHeader by companyId, assetId, createDate without time and status
    @Query(value = "select ath from FaTransHeader ath " +
            "where ath.companyId = :companyId " +
            "and ath.assetId = :assetId " +
            "and ath.createDate = :createDate " +
            "and ath.status = :status")
    List<FaTransHeader> findByCompanyIdAndAssetIdAndCreateDateAndStatus(
            @Param("companyId") Long cid
            , @Param("assetId") Long assetId
            , @Param("createDate") Instant createDate
            , @Param("status") Integer status
    );

    @Query(value = " select ath.id as id " +
            ", ath.status as status  " +
            ", ath.createBy as createBy  " +
            ", ath.updateBy as updateBy  " +
            ", ath.modifiedDate as modifiedDate  " +
            ", ath.createDate as createDate  " +
            ", ath.periodId as periodId  " +
            ", ath.currencyId as currencyId  " +
            ", ath.exchangeRate as exchangeRate  " +
            ", ath.transactionStage as transactionStage  " +
            ", ath.moduleId as moduleId  " +
            ", ath.description as description  " +
            ", ath.documentNumber as documentNumber  " +
            ", ath.referenceDocument as referenceDocument  " +
            ", athc.documentNumber as cancelFromDocNumber" +
            ", ath.postingType as postingType  " +
            ", ath.editFromId as editFromId  " +
            ", ath.docDate as docDate  " +
            ", ath.postingDate as postingDate  " +
            ", ath.sobId as sobId  " +
            ", ath.transactionTypeId as transactionTypeId  " +
            ", ath.funcType as funcType  " +
            ", ath.documentTypeId as documentTypeId  " +
            ", ath.assetId as assetId  " +
            ", ath.assetGroupId as assetGroupId  " +
            ", ath.newAssetGroupId as newAssetGroupId  " +
            ", ath.salePersonId as salePersonId  " +
            ", ath.approvedBy as approvedBy  " +
            ", ath.approvedDate as approvedDate  " +
            ", ath.fiscalYearId as fiscalYearId  " +
            ", ath.cancelStatus as cancelStatus  " +
            ", ath.startDeprDate as startDeprDate  " +
            ", ath.transactionAmount as transactionAmount  " +
            ", adh.id as assetDeprHeaderId  " +
            " from FaTransHeader ath " +
            " left join AssetDeprHeader adh on ath.documentNumber = adh.documentNumber and ath.funcType = :toolAllocationFuncType " +
            " left join FaTransHeader athc on athc.id = ath.cancelFromId and athc.status = 1" +
            " where ath.status = 1 " +
            " and ath.companyId = :companyId" +
            " and (ath.transactionTypeId in (:transactionTypeIdsToQuery) or 0 in (:transactionTypeIdsToQuery)) " +
            " and (ath.transactionStage in (:transactionStagesToQuery) or 0 in (:transactionStagesToQuery)) " +
            " and (cast(:fromDocDate as timestamp) is null or ath.docDate >= :fromDocDate)" +
            " and (cast(:toDocDate as timestamp) is null or ath.docDate < :toDocDate)" +
            " and (cast(:fromPostingDate as timestamp) is null or ath.postingDate >= :fromPostingDate)" +
            " and (cast(:toPostingDate as timestamp) is null or ath.postingDate < :toPostingDate)" +
            " and (:fromAmount is null or ath.transactionAmount >= :fromAmount)" +
            " and (:toAmount is null or ath.transactionAmount <= :toAmount)" +
            " and (lower(concat(coalesce(ath.documentNumber,''), coalesce(ath.printFormatNumber,'') , coalesce(ath.description,''), coalesce(ath.referenceDocument, '')))" +
            " like lower(concat('%',:search,'%')) or coalesce(:search, '#') = '#')" +
            "              AND (:statusWork = -1" +
            "                    OR (:statusWork = 0 AND ath.createBy = :uid)" +
            "                    OR (:statusWork IN (1, 2)" +
            "                        AND (EXISTS (SELECT 1 FROM WorkflowTask wt" +
            "                            JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId" +
            "                            WHERE  wt.rootId = ath.id AND ath.status = 1 " +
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
            " order by ath.documentNumber desc"
    )
    Page<Map<String, Object>> search(
            @Param("companyId") Long cid
            , @Param("search") String search
            , @Param("transactionTypeIdsToQuery") List<Long> transactionTypeIdsToQuery
            , @Param("transactionStagesToQuery") List<Integer> transactionStagesToQuery
            , @Param("fromDocDate") Instant fromDocDate
            , @Param("toDocDate") Instant toDocDate
            , @Param("fromPostingDate") Instant fromPostingDate
            , @Param("toPostingDate") Instant toPostingDate
            , @Param("toolAllocationFuncType") Integer toolAllocationFuncType
            , @Param("statusWork") Integer statusWork
            , @Param("uid") String uid
            , @Param("fromAmount") BigDecimal fromAmount
            , @Param("toAmount") BigDecimal toAmount
            , Pageable pageable
    );

    @Query(value = " select ath.id as id " +
            ", ath.status as status  " +
            ", ath.createBy as createBy  " +
            ", ath.updateBy as updateBy  " +
            ", ath.modifiedDate as modifiedDate  " +
            ", ath.createDate as createDate  " +
            ", ath.periodId as periodId  " +
            ", ath.currencyId as currencyId  " +
            ", ath.exchangeRate as exchangeRate  " +
            ", ath.transactionStage as transactionStage  " +
            ", ath.moduleId as moduleId  " +
            ", ath.description as description  " +
            ", ath.documentNumber as documentNumber  " +
            ", ath.referenceDocument as referenceDocument  " +
            ", ath.postingType as postingType  " +
            ", ath.editFromId as editFromId  " +
            ", ath.docDate as docDate  " +
            ", ath.postingDate as postingDate  " +
            ", ath.sobId as sobId  " +
            ", ath.transactionTypeId as transactionTypeId  " +
            ", ath.funcType as funcType  " +
            ", ath.documentTypeId as documentTypeId  " +
            ", ath.assetId as assetId  " +
            ", ath.assetGroupId as assetGroupId  " +
            ", ath.newAssetGroupId as newAssetGroupId  " +
            ", ath.salePersonId as salePersonId  " +
            ", ath.approvedBy as approvedBy  " +
            ", ath.approvedDate as approvedDate  " +
            ", ath.fiscalYearId as fiscalYearId  " +
            ", ath.cancelStatus as cancelStatus  " +
            ", ath.startDeprDate as startDeprDate  " +
            " from FaTransHeader ath " +
            " where ath.status = 1 " +
            " and ath.companyId = :companyId"

    )
    List<Map<String, Object>> list(
            @Param("companyId") Long cid
    );

    @Query(
            value = """
        select
            ath.*,
            athc.document_number as cancel_from_doc_number
        from {h-schema}fa_trans_header ath
        left join {h-schema}fa_trans_header athc
            on athc.id = ath.cancel_from_id
           and athc.status = 1
        where ath.status = 1
          and ath.asset_id in (:assetIds) OR 0 in (:assetIds)
          and ath.company_id = :companyId
          and (ath.transaction_type_id in (:transactionTypeIdsToQuery)
               or 0 in (:transactionTypeIdsToQuery))
          and (ath.transaction_stage in (:transactionStagesToQuery)
               or 0 in (:transactionStagesToQuery))
          and (cast(:fromDocDate as date) is null
               or ath.doc_date >= cast(:fromDocDate as date))
          and (cast(:toDocDate as date) is null
               or ath.doc_date < cast(:toDocDate as date))
          and (cast(:fromPostingDate as date) is null
               or ath.posting_date >= cast(:fromPostingDate as date))
          and (cast(:toPostingDate as date) is null
               or ath.posting_date < cast(:toPostingDate as date))
          and (cast(:fromAmount as numeric) is null
               or ath.transaction_amount >= cast(:fromAmount as numeric))
          and (cast(:toAmount as numeric) is null
               or ath.transaction_amount <= cast(:toAmount as numeric))
          and (
                cast(:search as text) = '#'
                or lower(
                    concat(
                        coalesce(ath.document_number,''),
                        coalesce(ath.print_format_number,''),
                        coalesce(ath.description,'')
                    )
                ) like lower(concat('%', cast(:search as text), '%'))
              )
           and ath.status = 1     
               AND (:statusWork = -1
                    OR (:statusWork = 0 AND ath.create_by = :uid)
                       OR (+
                          :statusWork IN (1, 2)
                        AND EXISTS (SELECT 1
                        FROM  {h-schema}workflow_task wt
                        JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                        WHERE wt.root_id = ath.id
                        AND wi.involve_type = 'user'
                        AND wi.role = 'responsible'
                        AND wi.involve_id = :uid
                        AND ((:statusWork = 1 AND wt.status = 0)
                        OR (:statusWork = 2 AND wt.status IN (1, 3))
                     )
                    )
                )
            )
        order by ath.create_date desc
        """,
            nativeQuery = true
    )
    List<FaTransHeader> listByCompanyId(
            @Param("companyId") Long companyId,
            @Param("search") String search,
            @Param("transactionTypeIdsToQuery") List<Long> transactionTypeIdsToQuery,
            @Param("transactionStagesToQuery") List<Integer> transactionStagesToQuery,
            @Param("fromDocDate") Instant fromDocDate,
            @Param("toDocDate") Instant toDocDate,
            @Param("fromPostingDate") Instant fromPostingDate,
            @Param("toPostingDate") Instant toPostingDate,
            @Param("assetIds") List<Long> assetIds,
            @Param("statusWork") Integer statusWork,
            @Param("uid") String uid,
            @Param("fromAmount") BigDecimal fromAmount,
            @Param("toAmount") BigDecimal toAmount
            );

    List<FaTransHeader> findAllByCompanyIdAndStatusAndIdIn(Long cid, Integer status, List<Long> ids);


    @Query(value = "select f.id as id,f.assetId as assetId, f.documentNumber as printFormatNumber, f.docDate as docDate, f.postingDate as postingDate, f.funcType as funcType, f.positive as positive, f.description as description " +
            "from FaTransHeader f " +
            "where f.companyId = :cid " +
            "and f.cancelStatus not in (1, 2) " +
            "and f.assetId in :assetIds " +
            "and f.transactionStage = :transactionStage " +
            "and f.funcType in :funcType " +
            "and f.status = 1 " +
            "order by f.funcType asc,f.docDate asc")
    List<Map<String, Object>> findByAssetIdsAndTransactionStage(@Param("cid") Long cid,
                                                                @Param("assetIds") List<Long> assetIds,
                                                                @Param("funcType") List<Integer> funcType,
                                                                @Param("transactionStage") Integer transactionStage);

    @Query(value = "select f " +
            "from FaTransHeader f " +
            "where f.companyId = :cid and f.transactionStage != :transactionStage and f.status = :status and f.cancelFromId = :cancelFromId"
    )
    FaTransHeader getByCancelFromIdAndTransactionStage(@Param("cid") Long cid,
                                                       @Param("status") Integer status,
                                                       @Param("cancelFromId") Long cancelFromId,
                                                       @Param("transactionStage") Integer transactionStage);

    // Chứng từ đủ điều kiện huỷ hàng loạt: tương đương FaTransHeaderService.checkCancelMulti,
    // các điều kiện sau điều kiện ngày tương đương getCancelBlockReason
    @Query(value = " select th from FaTransHeader th " +
            " where th.status = 1 " +
            " and th.companyId = :companyId " +
            " and th.transactionStage = :approvedStage " +
            " and (th.cancelStatus is null or th.cancelStatus = :cancelStatusNormal) " +
            " and (cast(:fromDate as timestamp) is null or th.postingDate >= :fromDate)" +
            " and (cast(:toDate as timestamp) is null or th.postingDate < :toDate)" +
            // đã có chứng từ huỷ chưa bị từ chối
            " and not exists (select 1 from FaTransHeader c " +
            "       where c.companyId = th.companyId and c.status = 1 " +
            "       and c.cancelFromId = th.id and c.transactionStage <> :rejectStage) " +
            // tài sản còn chứng từ nháp / chờ duyệt
            " and not exists (select 1 from FaTransHeader p " +
            "       where p.companyId = th.companyId and p.status = 1 and p.assetId = th.assetId " +
            "       and p.transactionStage in (:pendingStages)) " +
            // chứng từ ghi tăng: tài sản đã có chứng từ điều chỉnh đã duyệt, chưa bị huỷ
            " and (th.funcType is null or th.funcType <> :funcAcquisition or not exists (select 1 from FaTransHeader r " +
            "       where r.companyId = th.companyId and r.status = 1 and r.assetId = th.assetId " +
            "       and r.funcType = :funcRevaluation and r.transactionStage = :approvedStage " +
            "       and r.cancelStatus = :cancelStatusNormal)) " +
            // tài sản đã trích khấu hao trong kỳ
            " and coalesce((select sum(h.deprAmount) from AssetDeprHistory h " +
            "       where h.companyId = th.companyId and h.status = 1 " +
            "       and h.periodId = th.periodId and h.assetId = th.assetId), 0) = 0 " +
            // không phải ghi giảm / thanh lý: tài sản phải tồn tại và chưa ghi giảm
            " and (th.funcType in (:funcRetireDisposal) or exists (select 1 from AssetAccounting aa " +
            "       where aa.companyId = th.companyId and aa.assetId = th.assetId " +
            "       and aa.assetStatus <> :assetRetired)) " +
            " order by th.postingDate desc, th.id desc ")
    Page<FaTransHeader> listCancelableDocuments(
            @Param("companyId") Long cid
            , @Param("approvedStage") Integer approvedStage
            , @Param("rejectStage") Integer rejectStage
            , @Param("pendingStages") List<Integer> pendingStages
            , @Param("cancelStatusNormal") Integer cancelStatusNormal
            , @Param("funcAcquisition") Integer funcAcquisition
            , @Param("funcRevaluation") Integer funcRevaluation
            , @Param("funcRetireDisposal") List<Integer> funcRetireDisposal
            , @Param("assetRetired") Integer assetRetired
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
            , Pageable pageable
    );


    Optional<FaTransHeader> findByCompanyIdAndStatusAndIdFrom(Long cid, Integer status, Long idFrom);


    @Query(value = "select sum(ftd.localAmount) from FaTransHeader fth join FaTransDetails ftd on fth.id = ftd.faTransHeaderId " +
            "where fth.assetId = :assetId and fth.funcType in :funcTypes")
    BigDecimal cost(@Param("assetId") Long assetId, @Param("funcTypes") List<Integer> funcTypes);

    @Query("SELECT i FROM FaTransHeader i WHERE i.companyId = :cid AND i.assetId IN :assetIds")
    List<FaTransHeader> getListByAssetIds(
            @Param("cid") Long cid,
            @Param("assetIds") List<Long> assetIds
    );

    List<FaTransHeader> findAllByCompanyIdAndStatusAndDocumentNumberIn(Long cid, Integer status, List<String> documentNumbers);

//    @Query("select p " +
//            " from FaTransHeader p" +
//            " where p.companyId = :companyId" +
//            " and (p.processInstanceId = :processInstanceId or (:processInstanceId = 0L and p.id = :id) ) " +
//            " and (p.id  = :id or (:id = 0 and p.processInstanceId = :processInstanceId)) ")
//    Optional<FaTransHeader> findByCompanyIdAndIdOrProcessInstanceId(@Param("companyId") Long companyId,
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

                FROM FaTransHeader prd
                WHERE prd.companyId = :cid and prd.status = 1
            """)
    TaskCountResponse countTaskSummary(
            @Param("cid") Long cid,
            @Param("uid") String uid
    );
}
