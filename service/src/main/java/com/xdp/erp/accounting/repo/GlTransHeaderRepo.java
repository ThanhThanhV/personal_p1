package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.GlUpdateAccountHistoryDTO;
import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.GlTransHeader;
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
            ",  sum(abs(ti.transactionAmount)) as totalTransactionAmount " +
            ",  sum(abs(ti.localAmount)) as totalLocalAmount " +
            " from GlTransHeader th " +
            " left join Invoice i on i.transHeaderId = th.id and i.status = 1 " +
            " left join GlTransHeader thp on thp.id = th.editFromId and thp.status = 1" +
            " left join GlTransDetails ti on ti.glTransHeaderId = th.id and ti.status = 1 and ti.recordType = 1 " +
            " where th.status = 1 " +
            " and th.companyId = :companyId" +
            " and (th.transactionTypeId in (:transactionTypeIdsToQuery) or 0 in (:transactionTypeIdsToQuery)) " +
            " and (th.currencyId in (:currencyIdsToQuery) or 0 in (:currencyIdsToQuery)) " +
            " and (th.transactionStage in (:transactionStagesToQuery) or 0 in (:transactionStagesToQuery)) " +
            " and ((COALESCE(:fromDate, '#') = '#') or (th.postingDate >= :fromDate))" +
            " and ((COALESCE(:toDate, '#') = '#') or (th.postingDate < :toDate))" +
            " and (lower(concat(coalesce(th.documentNumber, ''),coalesce(th.printFormatNumber,'') , coalesce(th.description, '')))" +
            " like lower(concat('%',:search,'%')) or (coalesce(:search, '#') = '#') )" +
            " group by th.id, th.transactionTypeId, th.postingDate, th.documentNumber, th.description, th.exchangeRateId," +
            " th.transactionStage, th.createBy, th.createDate, th.updateBy, th.modifiedDate, th.salePersonId, th.editFromId," +
            " thp.documentNumber, th.sobId, th.documentTypeId, th.referenceDocument, th.docDate, th.exchangeRate, th.postingType, i.invoiceFormat, i.invoiceNumber, i.invoiceSign, i.partnerIssueId, i.taxCategory, i.transHeaderId "
    )
    Page<Map<String, Object>> search(
            @Param("companyId") Long cid
            , @Param("search") String search
            , @Param("transactionTypeIdsToQuery") List<Long> transactionTypeIdsToQuery
            , @Param("currencyIdsToQuery") List<Long> currencyIdsToQuery
            , @Param("transactionStagesToQuery") List<Integer> transactionStagesToQuery
            , @Param("fromDate") Date fromDate
            , @Param("toDate") Date toDate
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
            " and (lower(concat(coalesce(th.documentNumber, ''), coalesce(thp.documentNumber, '')))" +
            " like lower(concat('%',:search,'%'))) " +
            " or (coalesce(:search, '#') = '#') "
            + " group by th.id, th.transactionTypeId, th.postingDate, th.documentNumber, th.description, th.exchangeRateId, th.transactionStage, th.createBy, th.createDate, th.updateBy, th.modifiedDate, th.salePersonId, th.editFromId, thp.documentNumber, th.sobId, th.documentTypeId, th.referenceDocument, th.docDate, th.exchangeRate, th.postingType "
    )
    Page<Map<String, Object>> searchByType(
            @Param("companyId") Long cid
            , @Param("search") String search
            , @Param("transactionTypeIdsToQuery") List<Long> transactionTypeIdsToQuery
            , @Param("exchangeRateIdsToQuery") List<Long> exchangeRateIdsToQuery
            , @Param("transactionStagesToQuery") List<Integer> transactionStagesToQuery
            , @Param("fromDate") Date fromDate
            , @Param("toDate") Date toDate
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
            "and (aph.cancelStatus in :listCancelStatus " +
            "or arh.cancelStatus in :listCancelStatus or g.moduleId not in (2,5)) " +
            "and g.sobId = :sobId " +
            "and g.postingDate >= :fromDate " +
            "and g.postingDate <= :toDate ")
    List<GlTransHeader> getForGLGeneralLedger(@Param("cid") Long cid,
                                              @Param("listCancelStatus") List<Integer> listCancelStatus,
                                              @Param("sobId") Long sobId,
                                              @Param("fromDate") Date fromDate,
                                              @Param("toDate") Date toDate);

}