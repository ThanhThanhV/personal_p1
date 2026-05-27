package com.xdp.erp.accounting.repo;


import com.xdp.erp.accounting.model.ExRateEvaluate;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.*; 
import java.time.*;
import java.util.*;

@Repository
public interface ExRateEvaluateRepo extends BaseRepo<ExRateEvaluate, Long> {
    Optional<ExRateEvaluate> findByCompanyIdAndId(Long cid, Long id);

    Long countByCompanyIdAndIdLessThanEqual(Long cid, Long id);

    @Query(value = " select e.id as id" +
            ", e.fiscalYearId as fiscalYearId " +
            ", e.periodId as periodId " +
            ", e.documentTypeId as documentTypeId " +
            ", e.transactionTypeId as transactionTypeId " +
            ", e.sobId as sobId " +
            ", e.exRateEvaluateStage as exRateEvaluateStage " +
            ", e.postingDate as postingDate " +
            ", e.docDate as docDate " +
            ", e.description as description " +
            ", e.exRateEvaluateNumber as exRateEvaluateNumber " +
            ", e.createBy as createBy " +
            ", e.createDate as createDate " +
            ", e.updateBy as updateBy " +
            ", e.modifiedDate as modifiedDate " +
            ", e.approvedBy as approvedBy " +
            ", e.approvedDate as approvedDate " +
            " from ExRateEvaluate e " +
            " where e.companyId = :companyId" +
            " and (e.exRateEvaluateStage in (:exRateEvaluateStage) or 0 in (:exRateEvaluateStage))" +
            "and (cast(:fromDate as timestamp) is null or e.postingDate >= :fromDate) " +
            "and (cast(:toDate as timestamp) is null or e.postingDate <= :toDate) " +
            " and ((coalesce(:search, '#') = '#') or lower(coalesce(e.exRateEvaluateNumber, ''))" +
            " like lower(concat('%',:search,'%')))" +
            " and e.status = 1 ")
    Page<List<Map<String, Object>>> search(
            @Param("companyId") Long companyId
            , @Param("search") String search
            , @Param("exRateEvaluateStage") List<Integer> exRateEvaluateStage
            , @Param("fromDate") Instant fromDate
            , @Param("toDate") Instant toDate
            , Pageable pageable
    );

    @Query(value = "select t1 " +
            " from ExRateEvaluate t1 " +
            " where t1.companyId = :companyId " +
            " and t1.status = 1" +
            " and t1.fiscalYearId = :fiscalYearId" +
            " and t1.accountingDeclarationId = :accountingDeclarationId" +
            " and t1.periodId = :periodId" +
            " and t1.exRateEvaluateStage in (1,2)"
    )
    List<ExRateEvaluate> validERECreate(
            @Param("companyId") Long companyId
            , @Param("fiscalYearId") Long fiscalYearId
            , @Param("accountingDeclarationId") Long accountingDeclarationId
            , @Param("periodId") Long periodId
    );

    @Query(value = " select t1.id as transactionItemId" +
            ", t2.id as transactionHeaderId " +
            ", t1.accountId as accountId " +
            ", t2.documentNumber as documentNumber " +
            ", t2.documentTypeId as documentTypeId " +
            ", t1.transactionAmount as transactionAmount" +
            ", t1.localAmount as localAmount " +
            ", t2.exchangeRate as exchangeRate " +
            ", t2.currencyId as currencyId" +
            ", t1.referenceItemId as referenceItemId" +
            ", t2.funcType as funcType " +
            " from GlTransDetails t1 " +
            " left join GlTransHeader t2 on t1.glTransHeaderId = t2.id " +
            " where t1.companyId = :companyId"
            + " and t2.sobId = :sobId"
            + " and t1.accountId in :accountsId"
            + " and t2.periodId in :periodIds"
            + " and t2.currencyId in :currencyIds"
            + " and t2.funcType not in (2)"
            + " and t2.transactionStage = 3"
            + " and t1.status = 1 "
            + " and t2.status = 1 "
            + " and (t1.id not in :listTransactionItemIsUsed or coalesce(:listTransactionItemIsUsed, null) is null)")
    List<Map<String, Object>> getEREItems(
            @Param("companyId") Long cid,
            @Param("sobId") Long sobId,
            @Param("currencyIds") Set<Long> currencyIds,
            @Param("accountsId") Set<Long> accountsId,
            @Param("periodIds") Set<Long> periodIds,
            @Param("periodId") Long periodId,
            @Param("listTransactionItemIsUsed") List<Long> listTransactionItemIsUsed
    );

    @Query(value = " select t3.id as id, t3.exRateEvaluateStage as exRateEvaluateStage " +
            "from ExRateEvaluate t3 " +
            "inner join EREItem t4 on t3.id = t4.exchangeRateEvaluateId  " +
            "where t3.companyId = :companyId " +
            "and t3.periodId =:periodId " +
            "and t3.sobId =:sobId " +
            "and t3.status = 1 " +
            "and t4.status = 1 " +
            "and t3.exRateEvaluateStage in (1,2) " +
            "and t4.accountId = :accountId " +
            "and (:exchangeRateEvaluateId is null or t3.id <> :exchangeRateEvaluateId)")
    List<Map<String, Object>> accountIsUsing(
            @Param("companyId") Long cid,
            @Param("sobId") Long sobId,
            @Param("accountId") Long accountId,
            @Param("periodId") Long periodId,
            @Param("exchangeRateEvaluateId") Long exchangeRateEvaluateId
    );

    @Query(value = "select case when count(t1) > 0 then true else false end from ExRateEvaluate t1 " +
            "where t1.companyId = :cid and t1.sobId = :sobId and t1.status = :status")
    Boolean existsByCoaId(
            @Param("cid") Long cid,
            @Param("sobId") Long sobId,
            @Param("status") Integer status);




    @Query(value = " select e.id as id" +
            ", e.fiscalYearId as fiscalYearId " +
            ", e.periodId as periodId " +
            ", e.documentTypeId as documentTypeId " +
            ", e.transactionTypeId as transactionTypeId " +
            ", e.sobId as sobId " +
            ", e.exRateEvaluateStage as exRateEvaluateStage " +
            ", e.postingDate as postingDate " +
            ", e.docDate as docDate " +
            ", e.description as description " +
            ", e.exRateEvaluateNumber as exRateEvaluateNumber " +
            ", e.createBy as createBy " +
            ", e.createDate as createDate " +
            ", e.updateBy as updateBy " +
            ", e.modifiedDate as modifiedDate " +
            ", e.approvedBy as approvedBy " +
            ", e.approvedDate as approvedDate " +
            " from ExRateEvaluate e " +
            " where e.companyId = :companyId" +
            " and  e.id in :ids order by exRateEvaluateNumber desc ")

  List<Map<String, Object>> findAllByIdsAndCompanyId(
            @Param("companyId") Long companyId
            , @Param("ids" ) List<Long> ids


    );

//    @Query(value = "SELECT * FROM erp_md_service.set_of_book sob WHERE sob.company_id = :cid", nativeQuery = true)
//    List<Map<String, Object>> findAllSobByCid(@Param("cid") Long cid);

    @Query(value = "SELECT ere FROM ExRateEvaluate ere " +
            "   WHERE ere.companyId = :cid " +
            "       AND ere.id IN (:ids) " +
            "   ORDER BY ere.createDate DESC ")
    Optional<List<ExRateEvaluate>> findAllByCompanyIdAndIds(@Param("cid") Long cid,
                                                            @Param("ids") Set<Long> ids);

}

