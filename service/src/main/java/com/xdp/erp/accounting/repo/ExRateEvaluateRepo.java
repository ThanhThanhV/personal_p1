package com.xdp.erp.accounting.repo;


import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.ExRateEvaluate;
import com.xdp.erp.md.share.dto.ERERateDTO;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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
            " from ExRateEvaluate e " +
            " where e.companyId = :companyId" +
            " and (e.exRateEvaluateStage in (:exRateEvaluateStage) or 0 in (:exRateEvaluateStage))"+
            " and (lower(coalesce(e.exRateEvaluateNumber, ''))" +
            " like lower((concat('%',:search,'%'))) " +
            " or coalesce(:search, '#') = '#') " +
            " and e.status = 1 ")
    Page<List<Map<String, Object>>> search(
            @Param("companyId") Long cid
            , @Param("search") String search
            , @Param("exRateEvaluateStage") List<Integer> exRateEvaluateStageToQuerys
            , Pageable pageable
    );

    @Query(value = " select t1.id as transactionItemId" +
            ", t2.id as transactionHeaderId " +
            ", t1.accountId as accountId " +
            //NCC/KH
            ", t2.documentNumber as documentNumber " +
            ", t2.documentTypeId as documentTypeId " +
            ", t1.transactionAmount as transactionAmount " +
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
            + " and t2.status = 1 "
             )
    List<Map<String, Object>> getEREItems(
            @Param("companyId") Long cid,
//            @Param("fiscalYearId") Long fiscalYearId,
            @Param("sobId") Long sobId,
            @Param("fromCurrencyIds") HashSet<Long> fromCurrencyIds,
            @Param("accountsId") HashSet<Long> accountsId,
            @Param("periodIds") HashSet<Long> periodIdsQuery

    );

}

