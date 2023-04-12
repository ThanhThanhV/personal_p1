package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.TransactionHeader;
import com.xdp.lib.repo.BaseRepo;
import org.camunda.feel.syntaxtree.In;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface TransactionHeaderRepo extends BaseRepo<TransactionHeader, Long> {

    List<TransactionHeader> findByTransactionStage(Integer stage);

    Optional<TransactionHeader> findByCompanyIdAndId(long cid, Long id);

    List<TransactionHeader> findByCompanyIdAndReferenceIdAndTransTypeAndStatus(Long cid, Long referenceId, Integer transType, Integer status);

    List<TransactionHeader> findByCompanyIdAndExchangeRateIdAndIdInAndStatus(Long cid, Long exchangeRateId, List<Long> transHeaderIds, Integer status);

    Long countByCompanyIdAndIdLessThanEqual(long cid, Long id);

    Long countByCompanyIdAndSalePersonIdInAndStatus(Long cid, List<Long> salePersonIds, Integer status);
    Long countByCompanyIdAndExchangeRateIdInAndStatus(Long cid, List<Long> exchangeRateIds, Integer status);

    @Query(value = "select th " +
            " from TransactionHeader th " +
            " where (th.companyId = :companyId) " +
            " and (th.status = :status or -1 = :status) "
    )
    List<TransactionHeader> getAll(
            @Param("companyId") Long cid
            ,@Param("status") Integer status);


    @Query(value = " select th.id as id " +
            ", th.transactionTypeId as transactionTypeId " +
            ", th.postingDate as postingDate  " +
            ", th.documentNumber as documentNumber  " +
            ", th.documentHeaderText as documentHeaderText  " +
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
            ", th.saleApproveId as saleApproveId " +
            ", th.approveDate as approveDate " +
            ", th.periodId as periodId " +
            ",  sum(abs(ti.transactionAmount)) as totalTransactionAmount " +
            " from TransactionHeader th " +
            " left join TransactionHeader thp on thp.id = th.editFromId and thp.status = 1" +
            " left join TransactionItem ti on ti.transactionHeaderId = th.id and ti.status = 1 and ti.recordType = 1 " +
            " where th.status = 1 " +
            " and th.companyId = :companyId" +
            " and (th.transactionTypeId in (:transactionTypeIdsToQuery) or 0 in (:transactionTypeIdsToQuery)) " +
            " and (th.exchangeRateId in (:exchangeRateIdsToQuery) or 0 in (:exchangeRateIdsToQuery)) " +
            " and (th.transactionStage in (:transactionStagesToQuery) or 0 in (:transactionStagesToQuery)) " +
            " and ((COALESCE(:fromDate, '#') = '#') or (th.postingDate >= :fromDate))" +
            " and ((COALESCE(:toDate, '#') = '#') or (th.postingDate < :toDate))" +
            " and (lower(nspace.public.vietnamese_unaccent(concat(coalesce(th.documentNumber, ''), coalesce(thp.documentNumber, '')) ))" +
            " like  lower(nspace.public.vietnamese_unaccent((concat('%',:search,'%')))) " +
            " or coalesce(:search, '#') = '#') "
            + " group by th.id, th.transactionTypeId, th.postingDate, th.documentNumber, th.documentHeaderText, th.exchangeRateId, th.transactionStage, th.createBy, th.createDate, th.updateBy, th.modifiedDate, th.salePersonId, th.editFromId, thp.documentNumber, th.sobId, th.documentTypeId, th.referenceDocument, th.docDate, th.exchangeRate, th.postingType "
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
            ", th.documentHeaderText as documentHeaderText  " +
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
            ", th.saleApproveId as saleApproveId " +
            ", th.approveDate as approveDate " +
            ",  sum(abs(ti.transactionAmount)) as totalTransactionAmount " +
            " from TransactionHeader th " +
            " left join TransactionHeader thp on thp.id = th.editFromId and thp.status = 1" +
            " left join TransactionItem ti on ti.transactionHeaderId = th.id and ti.status = 1 and ti.recordType = 1 " +
            " where th.status = 1 " +
            " and th.companyId = :companyId" +
            " and ((th.transType = :transType) or (0 = :transType))" +
            " and (th.transactionTypeId in (:transactionTypeIdsToQuery) or 0 in (:transactionTypeIdsToQuery)) " +
            " and (th.exchangeRateId in (:exchangeRateIdsToQuery) or 0 in (:exchangeRateIdsToQuery)) " +
            " and (th.transactionStage in (:transactionStagesToQuery) or 0 in (:transactionStagesToQuery)) " +
            " and ((COALESCE(:fromDate, '#') = '#') or (th.postingDate >= :fromDate))" +
            " and ((COALESCE(:toDate, '#') = '#') or (th.postingDate < :toDate))" +
            " and (lower(nspace.public.vietnamese_unaccent(concat(coalesce(th.documentNumber, ''), coalesce(thp.documentNumber, '')) ))" +
            " like  lower(nspace.public.vietnamese_unaccent((concat('%',:search,'%')))) " +
            " or coalesce(:search, '#') = '#') "
            + " group by th.id, th.transactionTypeId, th.postingDate, th.documentNumber, th.documentHeaderText, th.exchangeRateId, th.transactionStage, th.createBy, th.createDate, th.updateBy, th.modifiedDate, th.salePersonId, th.editFromId, thp.documentNumber, th.sobId, th.documentTypeId, th.referenceDocument, th.docDate, th.exchangeRate, th.postingType "
    )
    Page<Map<String, Object>> searchByType(
            @Param("companyId" ) Long cid
            , @Param("search" ) String search
            , @Param("transactionTypeIdsToQuery" ) List<Long> transactionTypeIdsToQuery
            , @Param("exchangeRateIdsToQuery" ) List<Long> exchangeRateIdsToQuery
            , @Param("transactionStagesToQuery" ) List<Integer> transactionStagesToQuery
            , @Param("fromDate" ) Date fromDate
            , @Param("toDate" ) Date toDate
            , @Param("transType" ) Integer transType
            , Pageable pageable
    );

}