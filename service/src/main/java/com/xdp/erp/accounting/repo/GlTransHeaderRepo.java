package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.ArUpdateAccountHistoryDTO;
import com.xdp.erp.accounting.dto.GlUpdateAccountHistoryDTO;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface GlTransHeaderRepo extends BaseRepo<GlTransHeader, Long> {

    List<GlTransHeader> findByTransactionStage(Integer stage);

    Optional<GlTransHeader> findByCompanyIdAndDocumentNumberAndStatus(Long cid, String documentNumber, Integer status);

    Optional<GlTransHeader> findByCompanyIdAndId(Long cid, Long id);

    List<GlTransHeader> findByCompanyIdAndFuncIdAndFuncTypeAndStatus(Long cid, Long referenceId, Integer transType, Integer status);

    List<GlTransHeader> findByCompanyIdAndExchangeRateIdAndIdInAndStatus(Long cid, Long exchangeRateId, List<Long> transHeaderIds, Integer status);

    Long countByCompanyIdAndIdLessThanEqual(long cid, Long id);

    Long countByCompanyIdAndSalePersonIdInAndStatus(Long cid, List<Long> salePersonIds, Integer status);
    Long countByCompanyIdAndExchangeRateIdInAndStatus(Long cid, List<Long> exchangeRateIds, Integer status);

    @Query(value = "select th " +
            " from GlTransHeader th " +
            " where (th.companyId = :companyId) " +
            " and (th.status = :status or -1 = :status) "
    )
    List<GlTransHeader> getAll(
            @Param("companyId") Long cid
            ,@Param("status") Integer status);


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
            ", th.approvedBy as approvedBy " +
            ", th.approvedDate as approvedDate " +
            ", th.periodId as periodId " +
            ", th.moduleId as moduleId" +
            ", th.funcType as funcType " +
            ",  sum(abs(ti.transactionAmount)) as totalTransactionAmount " +
            ",  sum(abs(ti.localAmount)) as totalLocalAmount " +
            " from GlTransHeader th " +
            " left join GlTransHeader thp on thp.id = th.editFromId and thp.status = 1" +
            " left join GlTransDetails ti on ti.glTransHeaderId = th.id and ti.status = 1 and ti.recordType = 1 " +
            " where th.status = 1 " +
            " and th.companyId = :companyId" +
            " and (th.transactionTypeId in (:transactionTypeIdsToQuery) or 0 in (:transactionTypeIdsToQuery)) " +
            " and (coalesce(:exchangeRateIdsToQuery, null) is null or th.exchangeRateId in (:exchangeRateIdsToQuery)) " +
            " and (th.transactionStage in (:transactionStagesToQuery) or 0 in (:transactionStagesToQuery)) " +
            " and ((COALESCE(:fromDate, '#') = '#') or (th.postingDate >= :fromDate))" +
            " and ((COALESCE(:toDate, '#') = '#') or (th.postingDate < :toDate))" +
            " and (lower(nspace.public.vietnamese_unaccent(concat(coalesce(th.documentNumber, ''), coalesce(thp.documentNumber, '')) ))" +
            " like  lower(nspace.public.vietnamese_unaccent((concat('%',:search,'%')))) " +
            " or coalesce(:search, '#') = '#') "
            + " group by th.id, th.transactionTypeId, th.postingDate, th.documentNumber, th.description, th.exchangeRateId," +
            " th.transactionStage, th.createBy, th.createDate, th.updateBy, th.modifiedDate, th.salePersonId, th.editFromId," +
            " thp.documentNumber, th.sobId, th.documentTypeId, th.referenceDocument, th.docDate, th.exchangeRate, th.postingType "
    )
    Page<Map<String, Object>> search(
            @Param("companyId" ) Long cid
            , @Param("search" ) String search
            , @Param("transactionTypeIdsToQuery" ) List<Long> transactionTypeIdsToQuery
            , @Param("exchangeRateIdsToQuery" ) List<Long> exchangeRateIdsToQuery
            , @Param("transactionStagesToQuery" ) List<Integer> transactionStagesToQuery
            , @Param("fromDate" ) Date fromDate
            , @Param("toDate" ) Date toDate
            , Pageable pageable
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
            " and ((COALESCE(:fromDate, '#') = '#') or (th.postingDate >= :fromDate))" +
            " and ((COALESCE(:toDate, '#') = '#') or (th.postingDate < :toDate))" +
            " and (lower(nspace.public.vietnamese_unaccent(concat(coalesce(th.documentNumber, ''), coalesce(thp.documentNumber, '')) ))" +
            " like  lower(nspace.public.vietnamese_unaccent((concat('%',:search,'%')))) " +
            " or coalesce(:search, '#') = '#') "
            + " group by th.id, th.transactionTypeId, th.postingDate, th.documentNumber, th.description, th.exchangeRateId, th.transactionStage, th.createBy, th.createDate, th.updateBy, th.modifiedDate, th.salePersonId, th.editFromId, thp.documentNumber, th.sobId, th.documentTypeId, th.referenceDocument, th.docDate, th.exchangeRate, th.postingType "
    )
    Page<Map<String, Object>> searchByType(
            @Param("companyId" ) Long cid
            , @Param("search" ) String search
            , @Param("transactionTypeIdsToQuery" ) List<Long> transactionTypeIdsToQuery
            , @Param("exchangeRateIdsToQuery" ) List<Long> exchangeRateIdsToQuery
            , @Param("transactionStagesToQuery" ) List<Integer> transactionStagesToQuery
            , @Param("fromDate" ) Date fromDate
            , @Param("toDate" ) Date toDate
            , @Param("funcType" ) Integer funcType
            , Pageable pageable
    );

    @Query(value = "select new com.xdp.erp.accounting.dto.GlUpdateAccountHistoryDTO(" +
            "ath.id" +
            ", ath.companyId" +
            ", ath.createBy" +
            ", ath.postingDate" +
            ", ath.documentNumber" +
            ", ath.fromCurrencyId" +
            ", ath.periodId" +
            ", atd.id" +
            ", atd.recordType" +
            ", atd.accountId" +
            ", atd.transactionAmount" +
            ", atd.localAmount)" +
            " from GlTransHeader ath " +
            " inner join GlTransDetails atd on atd.glTransHeaderId = ath.id and atd.status = 1 " +
            " where (ath.periodId in :periodIds or 0 in :periodIds) " +
            " and (atd.accountId in :accountIds or 0 in :accountIds) " +
            " and ath.status = 1" +
            " and ath.transactionStage = 3"
    )
    List<GlUpdateAccountHistoryDTO> listByGlUpdateHistory(
            @Param("periodIds") List<Long> periodIds
            , @Param("accountIds") List<Long> accountIds
    );


    @Query(value = "select th from GlTransHeader th where th.companyId = :cid and th.status = :status " +
            "and th.transactionStage = :transactionStage")
    List<GlTransHeader> getForPrepayment(Long cid, int transactionStage, int status);

    @Query(value = "select th from GlTransHeader th where th.status = 1 and th.id in :createdGlIds")
    List<GlTransHeader> getByListId(Set<Long> createdGlIds);

    @Query(value = "select th from GlTransHeader th where th.companyId = :cid and th.status = :status " +
            "and th.transactionStage = 3 " +
            "and th.id not in (select oah.transHeaderId from OffsettingAccountHeader oah where oah.offsetStatus = 1) " +
            "and (th.postingDate >= :fromPostingDate) " +
            "and (coalesce(:toPostingDate, null) is null or th.postingDate <= :toPostingDate)" +
            "and (coalesce(:glTransIds, null) is null or th.id in :glTransIds)")
    List<GlTransHeader> getForAutoOffset(Long cid, List<Long> glTransIds,
                                         Date fromPostingDate, Date toPostingDate, int status);
}