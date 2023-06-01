package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ArTransHeaderRepo extends BaseRepo<ArTransHeader, Long> {

    Optional<ArTransHeader> findByCompanyIdAndId(long cid, Long id);

    Optional<ArTransHeader> findByCompanyIdAndClearingHeaderId(long cid, Long id);

    List<ArTransHeader> findByTransStage(Integer stage);

    Long countByCompanyIdAndIdLessThanEqual(long cid, Long id);

    Long countByCompanyIdAndSalePersonIdInAndStatus(Long cid, List<Long> salePersonIds, Integer status);

    Long countByCompanyIdAndExchangeRateIdInAndStatus(Long cid, List<Long> exchangeRateIds, Integer status);

    @Query(value = "select ath " +
            " from ArTransHeader ath " +
            " where ath.companyId = :companyId " +
            " and ath.customerId = :customerId " +
            " and (ath.transStage in :transStage or 0 in :transStage)" +
            " and ((COALESCE(:fromDate, '#') = '#') or (ath.postingDate >= :fromDate))" +
            " and ((COALESCE(:toDate, '#') = '#') or (ath.postingDate < :toDate))" +
            " and (lower(coalesce(ath.documentNumber, ''))" +
            " like lower((concat('%',:search,'%'))) " +
            " or coalesce(:search, '#') = '#') " +
            " and ath.status = 1 " +
            " order by ath.createDate desc ")
    List<ArTransHeader> listByCompanyIdAndCustomerId(
            @Param("companyId") Long cid
            , @Param("customerId") Long customerId
            , @Param("fromDate") Date fromDate
            , @Param("toDate") Date toDate
            , @Param("search") String search
            , @Param("transStage") List<Integer> transStage
    );

    @Query(value = "select ath " +
            " from ArTransHeader ath " +
            " where ath.companyId = :companyId " +
            " and (ath.customerId in :customerIds or 0 in :customerIds) " +
            " and ath.arDocType in :types " +
            " and ath.transStage = 3" +
            " and ath.status = 1" +
            " and (ath.fromCurrencyId = :currencyId or 0 = :currencyId) " +
            " and ((COALESCE(:toDate, '#') = '#') or (ath.postingDate < :toDate))"
    )
    List<ArTransHeader> listByCustomerId(
            @Param("companyId") Long cid
            , @Param("customerIds") List<Long> customerIds
            , @Param("types") List<Integer> types
            , @Param("currencyId") Long currencyId
            , @Param("toDate") Date toDate
    );

    @Query(value = " select ath.id as id " +
            ", ath.customerId as customerId " +
            ", ath.termId as termId  " +
            ", ath.transactionTypeId as transactionTypeId  " +
            ", ath.documentTypeId as documentTypeId  " +
            ", ath.exchangeRateId as exchangeRateId  " +
            ", ath.exchangeRate as exchangeRate  " +
            ", ath.postingType as postingType  " +
            ", ath.documentNumber as documentNumber  " +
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
            ", i.invoiceNumber as invoiceNo " +
            ", i.invoiceFormat as invoiceFormat " +
            ", i.invoiceSign as invoiceSign " +
            ", ath.taxCal as taxCal " +
            ", ath.salePersonId as salePersonId " +
            ", ath.internalTransaction as internalTransaction " +
            ", ath.internalUnit as internalUnit " +
            ", ath.approvedBy as approvedBy " +
            ", ath.approvedDate as approvedDate " +
            ", ath.taxId as taxId " +
            " from ArTransHeader ath " +
            " left join Invoice i on i.transHeaderId = ath.id and i.status = 1 " +
            " where ath.status = 1 " +
            " and ath.companyId = :companyId" +
            " and (ath.transactionTypeId in (:transactionTypeIdsToQuery) or 0 in (:transactionTypeIdsToQuery)) " +
            " and (ath.exchangeRateId in (:exchangeRateIdsToQuery) or 0 in (:exchangeRateIdsToQuery)) " +
            " and (ath.transStage in (:transactionStagesToQuery) or 0 in (:transactionStagesToQuery)) " +
            " and ((COALESCE(:fromDate, '#') = '#') or (ath.postingDate >= :fromDate))" +
            " and ((COALESCE(:toDate, '#') = '#') or (ath.postingDate < :toDate))" +
            " and (lower(coalesce(ath.documentNumber, ''))" +
            " like lower((concat('%',:search,'%'))) " +
            " or coalesce(:search, '#') = '#') "
    )
    Page<Map<String, Object>> search(
            @Param("companyId") Long cid
            , @Param("search") String search
            , @Param("transactionTypeIdsToQuery") List<Long> transactionTypeIdsToQuery
            , @Param("exchangeRateIdsToQuery") List<Long> exchangeRateIdsToQuery
            , @Param("transactionStagesToQuery") List<Integer> transactionStagesToQuery
            , @Param("fromDate") Date fromDate
            , @Param("toDate") Date toDate
            , Pageable pageable
    );

    @Query(value = " select ath.id as id " +
            ", ath.customerId as customerId " +
            ", ath.termId as termId  " +
            ", ath.transactionTypeId as transactionTypeId  " +
            ", ath.documentTypeId as documentTypeId  " +
            ", ath.exchangeRateId as exchangeRateId  " +
            ", ath.exchangeRate as exchangeRate  " +
            ", ath.postingType as postingType  " +
            ", ath.documentNumber as documentNumber  " +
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
            ", i.invoiceNumber as invoiceNo " +
            ", i.invoiceFormat as invoiceFormat " +
            ", i.invoiceSign as invoiceSign " +
            ", ath.taxCal as taxCal " +
            ", ath.salePersonId as salePersonId " +
            ", ath.internalTransaction as internalTransaction " +
            ", ath.internalUnit as internalUnit " +
            ", ath.approvedBy as approvedBy " +
            ", ath.approvedDate as approvedDate " +
            ", ath.taxId as taxId " +
            ", ath.arDocType as arDocType " +
            ", ath.status as status " +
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
            " and ath.status = 1"
    )
    Optional<Map<String, Object>> findDoctypeFromItem(
            @Param("companyId") Long cid
            , @Param("documentNumber") String documentNumber
            , @Param("customerId") Long customerId
    );

//    @Query(value = " select th.id as id " +
//            ", th.transactionTypeId as transactionTypeId " +
//            ", th.postingDate as postingDate  " +
//            ", th.documentNumber as documentNumber  " +
//            ", th.documentHeaderText as documentHeaderText  " +
//            ", th.exchangeRateId as exchangeRateId  " +
//            ", th.transactionStage as transactionStage  " +
//            ", th.createBy as createBy  " +
//            ", th.createDate as createDate  " +
//            ", th.updateBy as updateBy  " +
//            ", th.modifiedDate as modifiedDate " +
//            ", th.salePersonId as salePersonId " +
//            ", th.editFromId as editFromId " +
//            ", thp.documentNumber as editfromDocNumber " +
//            ", th.sobId as sobId " +
//            ", th.documentTypeId as documentTypeId " +
//            ", th.referenceDocument as referenceDocument " +
//            ", th.docDate as docDate " +
//            ", th.exchangeRate as exchangeRate " +
//            ", th.postingType as postingType " +
//            ", th.saleApproveUid as saleApproveUid " +
//            ", th.approveDate as approveDate " +
//            ",  sum(abs(ti.transactionAmount)) as totalTransactionAmount " +
//            " from TransactionHeader th " +
//            " left join TransactionHeader thp on thp.id = th.editFromId and thp.status = 1" +
//            " left join TransactionItem ti on ti.transactionHeaderId = th.id and ti.status = 1 and ti.recordType = 1 " +
//            " where th.status = 1 " +
//            " and th.companyId = :companyId" +
//            " and ((th.transType = :transType) or (0 = :transType))" +
//            " and (th.transactionTypeId in (:transactionTypeIdsToQuery) or 0 in (:transactionTypeIdsToQuery)) " +
//            " and (th.exchangeRateId in (:exchangeRateIdsToQuery) or 0 in (:exchangeRateIdsToQuery)) " +
//            " and (th.transactionStage in (:transactionStagesToQuery) or 0 in (:transactionStagesToQuery)) " +
//            " and ((COALESCE(:fromDate, '#') = '#') or (th.postingDate >= :fromDate))" +
//            " and ((COALESCE(:toDate, '#') = '#') or (th.postingDate < :toDate))" +
//            " and (lower(nspace.public.vietnamese_unaccent(concat(coalesce(th.documentNumber, ''), coalesce(thp.documentNumber, '')) ))" +
//            " like  lower(nspace.public.vietnamese_unaccent((concat('%',:search,'%')))) " +
//            " or coalesce(:search, '#') = '#') "
//            + " group by th.id, th.transactionTypeId, th.postingDate, th.documentNumber, th.documentHeaderText, th.exchangeRateId, th.transactionStage, th.createBy, th.createDate, th.updateBy, th.modifiedDate, th.salePersonId, th.editFromId, thp.documentNumber, th.sobId, th.documentTypeId, th.referenceDocument, th.docDate, th.exchangeRate, th.postingType "
//    )
//    Page<Map<String, Object>> searchByType(
//            @Param("companyId" ) Long cid
//            , @Param("search" ) String search
//            , @Param("transactionTypeIdsToQuery" ) List<Long> transactionTypeIdsToQuery
//            , @Param("exchangeRateIdsToQuery" ) List<Long> exchangeRateIdsToQuery
//            , @Param("transactionStagesToQuery" ) List<Integer> transactionStagesToQuery
//            , @Param("fromDate" ) Date fromDate
//            , @Param("toDate" ) Date toDate
//            , @Param("transType" ) Integer transType
//            , Pageable pageable
//    );

}