package com.xdp.erp.accounting.repo;


import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.ExRateEvaluate;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.md.share.dto.ERERateDTO;
import com.xdp.erp.md.share.dto.ExRateEvaluateDTO;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import javax.persistence.Column;
import java.util.*;

public interface ExRateEvaluateRepo extends BaseRepo<ExRateEvaluate, Long> {
    Optional<ExRateEvaluate> findByCompanyIdAndId(long cid, Long id);

    Long countByCompanyIdAndIdLessThanEqual(long cid, Long id);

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
            ", e.exchangeRateTypeId as exchangeRateTypeId " +
            ", e.createBy as createBy " +
            ", e.createDate as createDate " +
            ", e.updateBy as updateBy " +
            ", e.modifiedDate as modifiedDate " +
            ", e.approvedBy as approvedBy " +
            ", e.approvedDate as approvedDate " +
            " from ExRateEvaluate e " +
            " where e.companyId = :companyId" +
            " and (e.exRateEvaluateStage in (:exRateEvaluateStage) or 0 in (:exRateEvaluateStage))" +
            " and (coalesce(:fromDate, null) is null or e.postingDate >= :fromDate) " +
            " and (coalesce(:toDate, null) is null or e.postingDate <= :toDate)" +
            " and ((coalesce(:search, '#') = '#') or lower(coalesce(e.exRateEvaluateNumber, ''))" +
            " like lower(concat('%',:search,'%')))" +
            " and e.status = 1 ")
    Page<List<Map<String, Object>>> search(
            @Param("companyId") Long cid
            , @Param("search") String search
            , @Param("exRateEvaluateStage") List<Integer> exRateEvaluateStageToQuerys
            , Date fromDate
            , Date toDate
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
            @Param("companyId") Long cid
            ,@Param("fiscalYearId") Long fiscalYearId
            ,@Param("accountingDeclarationId") Long accountingDeclarationId
            ,@Param("periodId") Long periodId
    );

    @Query(value = " select t1.id as transactionItemId" +
            ", t2.id as transactionHeaderId " +
            ", t1.accountId as accountId " +
            ", t2.documentNumber as documentNumber " +
            ", t2.documentTypeId as documentTypeId " +
            ", t1.transactionAmount as transactionAmount" +
            ", t1.localAmount as localAmount " +
            ", t2.exchangeRateId as exchangeRateId " +
            ", t2.exchangeRate as exchangeRate " +
            ", t2.fromCurrencyId as fromCurrencyId " +
            " from GlTransDetails t1 " +
            " left join GlTransHeader t2 on t1.glTransHeaderId = t2.id " +
            " where t1.companyId = :companyId"
            + " and t2.sobId = :sobId"
            + " and t1.accountId in :accountsId"
            + " and t2.periodId in :periodIds"
            + " and t2.fromCurrencyId in :fromCurrencyIds"
            + " and t2.funcType not in (2,4,7)"
            + " and t2.id not in (select t4.transactionHeaderId " +
            "                     from ExRateEvaluate t3" +
            "                     inner join EREItem t4 on t3.id = t4.exchangeRateEvaluateId" +
            "                     where t3.companyId = :companyId" +
            "                     and t3.periodId =:periodId"  +
            "                     and t3.status = 1" +
            "                     and t3.exRateEvaluateStage in (1,2,3))"
            + " and t2.status = 1 "
             )
    List<Map<String, Object>> getEREItems(
            @Param("companyId") Long cid,
            @Param("sobId") Long sobId,
            @Param("fromCurrencyIds") HashSet<Long> fromCurrencyIds,
            @Param("accountsId") HashSet<Long> accountIdsQuery,
            @Param("periodIds") HashSet<Long> periodIdsQuery,
            @Param("periodId") Long periodId

    );

    @Query(value = "select t1 " +
            " from AccountHistory t1 " +
            " where t1.companyId = :companyId " +
            " and t1.periodId = :periodId" +
            " and t1.status = 1" +
            " and t1.accountId = :accountsId" +
            " and t1.endBalance <> 0"
    )
    Optional<AccountHistory> getAccountHis(
            @Param("companyId") Long cid
            ,@Param("periodId") Long periodId,
            @Param("accountsId") Long accountsId
    );

}

