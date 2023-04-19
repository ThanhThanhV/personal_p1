package com.xdp.erp.accounting.repo;


import com.xdp.erp.accounting.model.CoElement;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;


import java.util.List;
import java.util.Optional;

public interface CoElementRepo extends BaseRepo<CoElement, Long> {
    Optional<CoElement> findByCompanyIdAndId(long cid, Long id);
    List<CoElement> findByCompanyIdAndIdIn(Long cid, List<Long> transactionIds);
//    List<CoElement> findByCompanyIdAndTransactionHeaderIdAndStatus(Long cid, Long transactionHeaderIds, Integer status);


    List<CoElement> findByCompanyIdAndTransactionItemIdIn(Long cid, List<Long> transactionItemIds);

    Optional<CoElement> findByCompanyIdAndTransactionItemId(Long cid, Long transactionItemId);

    @Query(value = " select co " +
            " from CoElement co" +
            " where (co.companyId = :companyId " +
            " and (co.status = :status or -1 = :status))"
    )
    List<CoElement> findByCompanyIdAndStatus(Long companyId, Integer status);

    // must make cleare with business
//    @Query(value = "select c.id as id" +
//            " from CoElement c" +
//            " where (c.companyId = :companyId)" +
//            " and (c.currencyId = :currencyId)" +
//            " and (c.status = :status)")
//    Optional<Map<String, Object>> checkExists(@Param("companyId")Long cid
//            , @Param("currencyId") Long currencyId
//            , @Param("status") Integer status);
//
//    @Query(value = "select c.id as id" +
//            " , c.transactionTypeId as transactionTypeId" +
//            " , c.totalLocalAmount as totalLocalAmount" +
//            " , c.totalOriginalAmount as totalOriginalAmount" +
//            " , c.currencyId as currencyId" +
//            " , c.rate as rate" +
//            " , c.description as description" +
//            " , c.invoiceNumber as invoiceNumber" +
//            " , c.recordType as recordType" +
//            " , c.sequence as sequence" +
//            " , c.transactionDate as transactionDate" +
//            " , c.periodId as periodId" +
//            " , c.projectId as projectId" +
//            " , c.account as account" +
//            " , c.batchId as batchId" +
//            " , c.postingType as postingType" +
//            " , c.organizationId as organizationId" +
//            " , c.segment01 as segment01" +
//            " , c.segment02 as segment02" +
//            " , c.segment03 as segment03" +
//            " , c.segment04 as segment04" +
//            " , c.segment05 as segment05" +
//            " , c.segment06 as segment06" +
//            " , c.segment07 as segment07" +
//            " , c.segment08 as segment08" +
//            " , c.segment09 as segment09" +
//            " , c.segment10 as segment10" +
//            " from CoElement c" +
//            " where (c.companyId = :companyId)" +
//            " and (c.status = :status)")
//    List<Map<String, Object>> listByCompanyIdAndStatus(@Param("companyId") Long cid, @Param("status") Integer status);
//
//    @Query(value = "select c.id as id" +
//            " , c.transactionTypeId as transactionTypeId" +
//            " , c.totalLocalAmount as totalLocalAmount" +
//            " , c.totalOriginalAmount as totalOriginalAmount" +
//            " , c.currencyId as currencyId" +
//            " , c.rate as rate" +
//            " , c.description as description" +
//            " , c.invoiceNumber as invoiceNumber" +
//            " , c.recordType as recordType" +
//            " , c.sequence as sequence" +
//            " , c.transactionDate as transactionDate" +
//            " , c.periodId as periodId" +
//            " , c.projectId as projectId" +
//            " , c.account as account" +
//            " , c.organizationId as organizationId" +
//            " , c.batchId as batchId" +
//            " , c.postingType as postingType" +
//            " , c.segment01 as segment01" +
//            " , c.segment02 as segment02" +
//            " , c.segment03 as segment03" +
//            " , c.segment04 as segment04" +
//            " , c.segment05 as segment05" +
//            " , c.segment06 as segment06" +
//            " , c.segment07 as segment07" +
//            " , c.segment08 as segment08" +
//            " , c.segment09 as segment09" +
//            " , c.segment10 as segment10" +
//            " , c.status as status" +
//            " , c.createBy as createBy" +
//            " , c.updateBy as updateBy" +
//            " , c.createDate as createDate" +
//            " , c.modifiedDate as modifiedDate" +
//            " , c.status as status" +
//            " from CoElement c" +
//            " where (c.companyId = :companyId)" +
//            " and (c.status = 1)" )
//    Page<Map<String, Object>> search(
//            @Param("companyId") Long cid
//            , Pageable pageable);
}

