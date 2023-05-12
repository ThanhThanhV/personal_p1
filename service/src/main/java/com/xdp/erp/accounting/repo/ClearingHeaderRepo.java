package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.ClearingDocDTO;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.model.ClearingHeader;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ClearingHeaderRepo extends BaseRepo<ClearingHeader, Long> {

    Optional<ClearingHeader> findByCompanyIdAndId(long cid, Long id);

//    List<ClearingHeader> findByTransStage(Integer stage);

//    Long countByCompanyIdAndIdLessThanEqual(long cid, Long id);
//
//    Long countByCompanyIdAndSalePersonIdInAndStatus(Long cid, List<Long> salePersonIds, Integer status);
//
//    Long countByCompanyIdAndExchangeRateIdInAndStatus(Long cid, List<Long> exchangeRateIds, Integer status);

    @Query(value = "select clh.id as clearingHeaderId " +
            ", cld.id as clearingDetailsId " +
            ", cld.clearingStatus as clearingStatus " +
            ", clh.documentNumber as documentNumber " +
            ", clh.postingDate as postingDate " +
            ", cld.recordType as recordType " +
            ", cld.accountId as accountId " +
            ", cld.documentNumberHeader as documentNumberHeader " +
            ", cld.dueDate as dueDate " +
            ", cld.customerId as customerId " +
            ", cld.vendorId as vendorId " +
            ", cld.baseAmount as baseAmount " +
            ", cld.localAmount as localAmount " +
            ", cld.description as description " +
            " from ClearingHeader clh " +
            " inner join ClearingDetails cld on cld.clearingHeaderId = clh.id " +
            " and (cld.customerId in :customerIds or 0 in :customerIds) " +
//            " and (cld.accountId in :accountIds or 0 in :accountIds) " +
//            " and cld.clearingStatus in :clearingStatus or -1 = :clearingStatus " +
            " where cld.companyId = :companyId " +
            " and (cld.accountId in :accountIds or 0 in :accountIds) " +
            " and (cld.clearingStatus in :clearingStatus or -1 = :clearingStatus) " +
            " and clh.status = 1" +
            " and cld.status = 1" +
            " and ((COALESCE(:toDate, '#') = '#') or (clh.postingDate < :toDate))" +
            " and ((COALESCE(:toDate, '#') = '#') or (clh.postingDate >= :fromDate))"
    )
    List<Map<String, Object>> listByCustomerId(
            @Param("companyId") Long cid
            , @Param("customerIds") List<Long> customerIds
            , @Param("accountIds") List<Long> accountIds
            , @Param("clearingStatus") Integer clearingStatus
            , @Param("fromDate") Date fromDate
            , @Param("toDate") Date toDate
    );

    @Query(value = "select clh.id as clearingHeaderId " +
            ", cld.id as clearingDetailsId " +
            ", cld.clearingStatus as clearingStatus " +
            ", clh.documentNumber as documentNumber " +
            ", clh.postingDate as postingDate " +
            ", cld.recordType as recordType " +
            ", cld.accountId as accountId " +
            ", cld.documentNumberHeader as documentNumberHeader " +
            ", cld.dueDate as dueDate " +
            ", cld.customerId as customerId " +
            ", cld.vendorId as vendorId " +
            ", cld.baseAmount as baseAmount " +
            ", cld.localAmount as localAmount " +
            ", cld.description as description " +
            " from ClearingHeader clh " +
            " inner join ClearingDetails cld on cld.clearingHeaderId = clh.id " +
            " and (cld.vendorId in :vendorIds or 0 in :vendorIds) " +
//            " and (cld.accountId in :accountIds or 0 in :accountIds) " +
//            " and cld.clearingStatus in :clearingStatus or 0 = :clearingStatus " +
            " where cld.companyId = :companyId " +
            " and (cld.accountId in :accountIds or 0 in :accountIds) " +
            " and (cld.clearingStatus in :clearingStatus or -1 = :clearingStatus) " +
            " and clh.status = 1" +
            " and cld.status = 1" +
            " and ((COALESCE(:toDate, '#') = '#') or (clh.postingDate < :toDate))" +
            " and ((COALESCE(:toDate, '#') = '#') or (clh.postingDate >= :fromDate))"
    )
    List<Map<String, Object>> listByVendorId(
            @Param("companyId") Long cid
            , @Param("vendorIds") List<Long> vendorIds
            , @Param("accountIds") List<Long> accountIds
            , @Param("clearingStatus") Integer clearingStatus
            , @Param("fromDate") Date fromDate
            , @Param("toDate") Date toDate
    );

//
//    @Query(value = "select ath " +
//            " from ArTransHeader ath " +
//            " where ath.companyId = :companyId " +
//            " and ath.customerId = :customerId " +
//            " and (ath.transStage in :transStage or 0 in :transStage)" +
//            " and ((COALESCE(:fromDate, '#') = '#') or (ath.postingDate >= :fromDate))" +
//            " and ((COALESCE(:toDate, '#') = '#') or (ath.postingDate < :toDate))" +
//            " and (lower(coalesce(ath.documentNumber, ''))" +
//            " like lower((concat('%',:search,'%'))) " +
//            " or coalesce(:search, '#') = '#') " +
//            " and ath.status = 1 " +
//            " order by ath.createDate desc " )
//    List<ArTransHeader> listByCompanyIdAndCustomerId(
//            @Param("companyId") Long cid
//            , @Param("customerId") Long customerId
//            , @Param("fromDate") Date fromDate
//            , @Param("toDate") Date toDate
//            , @Param("search") String search
//            , @Param("transStage") List<Integer> transStage
//    );
//
//    @Query(value = "select ath " +
//            " from ArTransHeader ath " +
//            " where ath.companyId = :companyId " +
//            " and ath.customerId = :customerId " +
//            " and ath.arDocType in :types " +
//            " and ath.status = 1" )
//    List<ArTransHeader> listByCustomerId(
//            @Param("companyId") Long cid
//            , @Param("customerId") Long customerId
//            , @Param("types") List<Integer> types
//    );
//
//    @Query(value = " select ath.id as id " +
//            ", ath.customerId as customerId " +
//            ", ath.termId as termId  " +
//            ", ath.transactionTypeId as transactionTypeId  " +
//            ", ath.documentTypeId as documentTypeId  " +
//            ", ath.exchangeRateId as exchangeRateId  " +
//            ", ath.exchangeRate as exchangeRate  " +
//            ", ath.postingType as postingType  " +
//            ", ath.documentNumber as documentNumber  " +
//            ", ath.referenceDocument as referenceDocument  " +
//            ", ath.docDate as docDate  " +
//            ", ath.postingDate as postingDate " +
//            ", ath.periodId as periodId " +
//            ", ath.description as description " +
//            ", ath.createDate as createDate " +
//            ", ath.baseLineDate as baseLineDate " +
//            ", ath.createBy as createBy " +
//            ", ath.updateBy as updateBy " +
//            ", ath.modifiedDate as modifiedDate " +
//            ", ath.dueDate as dueDate " +
//            ", ath.sobId as sobId " +
//            ", ath.transStage as transStage " +
//            ", ath.debitAmount as debitAmount " +
//            ", ath.creditAmount as creditAmount " +
//            ", ath.organizationId as organizationId " +
//            ", ath.moduleId as moduleId " +
//            ", i.invoiceNumber as invoiceNo " +
//            ", i.invoiceFormat as invoiceFormat " +
//            ", i.invoiceSign as invoiceSign " +
//            ", ath.taxCal as taxCal " +
//            ", ath.salePersonId as salePersonId " +
//            ", ath.internalTransaction as internalTransaction " +
//            ", ath.internalUnit as internalUnit " +
//            ", ath.approvedBy as approvedBy " +
//            ", ath.approvedDate as approvedDate " +
//            ", ath.taxId as taxId " +
//            " from ArTransHeader ath " +
//            " left join Invoice i on i.transHeaderId = ath.id and i.status = 1 " +
//            " where ath.status = 1 " +
//            " and ath.companyId = :companyId" +
//            " and (ath.transactionTypeId in (:transactionTypeIdsToQuery) or 0 in (:transactionTypeIdsToQuery)) " +
//            " and (ath.exchangeRateId in (:exchangeRateIdsToQuery) or 0 in (:exchangeRateIdsToQuery)) " +
//            " and (ath.transStage in (:transactionStagesToQuery) or 0 in (:transactionStagesToQuery)) " +
//            " and ((COALESCE(:fromDate, '#') = '#') or (ath.postingDate >= :fromDate))" +
//            " and ((COALESCE(:toDate, '#') = '#') or (ath.postingDate < :toDate))" +
//            " and (lower(coalesce(ath.documentNumber, ''))" +
//            " like lower((concat('%',:search,'%'))) " +
//            " or coalesce(:search, '#') = '#') "
//    )
//    Page<Map<String, Object>> search(
//            @Param("companyId" ) Long cid
//            , @Param("search" ) String search
//            , @Param("transactionTypeIdsToQuery" ) List<Long> transactionTypeIdsToQuery
//            , @Param("exchangeRateIdsToQuery" ) List<Long> exchangeRateIdsToQuery
//            , @Param("transactionStagesToQuery" ) List<Integer> transactionStagesToQuery
//            , @Param("fromDate" ) Date fromDate
//            , @Param("toDate" ) Date toDate
//            , Pageable pageable
//    );
//
//    @Query(value = " select ath.id as id " +
//            ", ath.customerId as customerId " +
//            ", ath.termId as termId  " +
//            ", ath.transactionTypeId as transactionTypeId  " +
//            ", ath.documentTypeId as documentTypeId  " +
//            ", ath.exchangeRateId as exchangeRateId  " +
//            ", ath.exchangeRate as exchangeRate  " +
//            ", ath.postingType as postingType  " +
//            ", ath.documentNumber as documentNumber  " +
//            ", ath.referenceDocument as referenceDocument  " +
//            ", ath.docDate as docDate  " +
//            ", ath.postingDate as postingDate " +
//            ", ath.periodId as periodId " +
//            ", ath.description as description " +
//            ", ath.createDate as createDate " +
//            ", ath.baseLineDate as baseLineDate " +
//            ", ath.createBy as createBy " +
//            ", ath.updateBy as updateBy " +
//            ", ath.modifiedDate as modifiedDate " +
//            ", ath.dueDate as dueDate " +
//            ", ath.sobId as sobId " +
//            ", ath.salePersonIdReceive as salePersonIdReceive " +
//            ", ath.houseBankId as houseBankId " +
//            ", ath.paymentMethod as paymentMethod " +
//            ", ath.discountAmount as discountAmount " +
//            ", ath.paymentAmount as paymentAmount " +
//            ", ath.transStage as transStage " +
//            ", ath.debitAmount as debitAmount " +
//            ", ath.creditAmount as creditAmount " +
//            ", ath.organizationId as organizationId " +
//            ", ath.moduleId as moduleId " +
//            ", i.invoiceNumber as invoiceNo " +
//            ", i.invoiceFormat as invoiceFormat " +
//            ", i.invoiceSign as invoiceSign " +
//            ", ath.taxCal as taxCal " +
//            ", ath.salePersonId as salePersonId " +
//            ", ath.internalTransaction as internalTransaction " +
//            ", ath.internalUnit as internalUnit " +
//            ", ath.approvedBy as approvedBy " +
//            ", ath.approvedDate as approvedDate " +
//            ", ath.taxId as taxId " +
//            ", ath.arDocType as arDocType " +
//            ", ath.status as status " +
//            " from ArTransHeader ath " +
//            " left join Invoice i on i.transHeaderId = ath.id and i.status = 1 " +
//            " where ath.status = 1 " +
//            " and ath.companyId = :companyId" +
//            " and (ath.customerId = :customerId or 0 = :customerId) "
//
//    )
//    List<Map<String, Object>> list(
//            @Param("companyId" ) Long cid
//            , @Param("customerId" ) Long customerId
//    );
//

}