package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.ArPaymentHeader;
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

public interface ArPaymentHeaderRepo extends BaseRepo<ArPaymentHeader, Long> {

    Optional<ArPaymentHeader> findByCompanyIdAndId(long cid, Long id);


    @Query(value = "select aph " +
            " from ArPaymentHeader aph " +
            " where aph.companyId = :companyId " +
            " and aph.customerId = :customerId " +
            " and (aph.transStage in :transStage or 0 in :transStage)" +
            " and ((COALESCE(:fromDate, '#') = '#') or (aph.postingDate >= :fromDate))" +
            " and ((COALESCE(:toDate, '#') = '#') or (aph.postingDate < :toDate))" +
            " and (lower(coalesce(aph.documentNumber, ''))" +
            " like lower((concat('%',:search,'%'))) " +
            " or coalesce(:search, '#') = '#') " +
            " and aph.status = 1 " +
            " order by aph.createDate desc " )
    List<ArPaymentHeader> listByCompanyIdAndCustomerId(
            @Param("companyId") Long cid
            , @Param("customerId") Long customerId
            , @Param("fromDate") Date fromDate
            , @Param("toDate") Date toDate
            , @Param("search") String search
            , @Param("transStage") List<Integer> transStage
    );

    @Query(value = "select aph " +
            " from ArPaymentHeader aph " +
            " where aph.companyId = :companyId " +
            " and aph.customerId = :customerId " +
            " and (aph.paymentType = :paymentType)" +
            " and aph.status = 1" )
    List<ArPaymentHeader> listDocumentByPaymentType(
            @Param("companyId") Long cid
            , @Param("customerId") Long customerId
            , @Param("paymentType") Integer paymentType

    );

    Long countByCompanyIdAndIdLessThanEqual(long cid, Long id);

    @Query(value = " select aph.id as id " +
            ", aph.customerId as customerId " +
            ", aph.transactionTypeId as transactionTypeId  " +
            ", aph.documentTypeId as documentTypeId  " +
            ", aph.exchangeRateId as exchangeRateId  " +
            ", aph.salePersonIdReceive as salePersonIdReceive  " +
            ", aph.paymentMethod as paymentMethod  " +
            ", aph.documentNumber as documentNumber  " +
            ", aph.referenceDocument as referenceDocument  " +
            ", aph.docDate as docDate  " +
            ", aph.postingDate as postingDate " +
            ", aph.periodId as periodId " +
            ", aph.description as description " +
            ", aph.dueDate as dueDate " +
            ", aph.sobId as sobId " +
            ", aph.termId as termId " +
            ", aph.transStage as transStage " +
            ", aph.discountAmount as discountAmount " +
            ", aph.paymentAmount as paymentAmount " +
            ", aph.debitAmount as debitAmount " +
            ", aph.creditAmount as creditAmount " +
            ", aph.organizationId as organizationId " +
            ", aph.paymentType as paymentType " +
            ", aph.salePersonId as salePersonId " +
            ", aph.approvedBy as approvedBy " +
            ", aph.approvedDate as approvedDate " +
            ", aph.postingType as postingType " +
            ", aph.exchangeRate as exchangeRate " +
            " from ArPaymentHeader aph " +
            " where aph.status = 1 " +
            " and aph.companyId = :companyId" +
            " and (aph.transactionTypeId in (:transactionTypeIdsToQuery) or 0 in (:transactionTypeIdsToQuery)) " +
            " and (aph.exchangeRateId in (:exchangeRateIdsToQuery) or 0 in (:exchangeRateIdsToQuery)) " +
            " and (aph.transStage in (:transactionStagesToQuery) or 0 in (:transactionStagesToQuery)) " +
            " and ((COALESCE(:fromDate, '#') = '#') or (aph.postingDate >= :fromDate))" +
            " and ((COALESCE(:toDate, '#') = '#') or (aph.postingDate < :toDate))" +
            " and (lower(coalesce(aph.documentNumber, ''))" +
            " like lower((concat('%',:search,'%'))) " +
            " or coalesce(:search, '#') = '#') "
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


    @Query(value = " select aph.id as id " +
            ", aph.customerId as customerId " +
            ", aph.transactionTypeId as transactionTypeId  " +
            ", aph.documentTypeId as documentTypeId  " +
            ", aph.exchangeRateId as exchangeRateId  " +
            ", aph.salePersonIdReceive as salePersonIdReceive  " +
            ", aph.paymentMethod as paymentMethod  " +
            ", aph.postingType as postingType  " +
            ", aph.documentNumber as documentNumber  " +
            ", aph.referenceDocument as referenceDocument  " +
            ", aph.docDate as docDate  " +
            ", aph.postingDate as postingDate " +
            ", aph.periodId as periodId " +
            ", aph.termId as termId " +
            ", aph.dueDate as dueDate " +
            ", aph.discountAmount as discountAmount " +
            ", aph.paymentAmount as paymentAmount " +
            ", aph.sobId as sobId " +
            ", aph.debitAmount as debitAmount " +
            ", aph.creditAmount as creditAmount " +
            ", aph.description as description " +
            ", aph.createDate as createDate " +
            ", aph.createBy as createBy " +
            ", aph.updateBy as updateBy " +
            ", aph.modifiedDate as modifiedDate " +
            ", aph.organizationId as organizationId " +
            ", aph.salePersonId as salePersonId " +
            ", aph.approvedBy as approvedBy " +
            ", aph.approvedDate as approvedDate " +
            ", aph.transStage as transStage " +
            ", aph.houseBankId as houseBankId " +
            ", aph.exchangeRate as exchangeRate " +
            " from ArPaymentHeader aph " +
            " where aph.status = 1 " +
            " and aph.companyId = :companyId" +
            " and aph.customerId = :customerId"

    )
    List<Map<String, Object>> list(
            @Param("companyId" ) Long cid
            , @Param("customerId" ) Long customerId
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