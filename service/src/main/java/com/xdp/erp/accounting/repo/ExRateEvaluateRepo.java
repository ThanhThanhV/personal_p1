package com.xdp.erp.accounting.repo;


import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.ExRateEvaluate;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
            " and (lower(coalesce(e.exRateEvaluateNumber, ''))" +
            " like lower((concat('%',:search,'%'))) " +
            " or coalesce(:search, '#') = '#') " +
            " and e.status = 1 ")
    Page<List<Map<String, Object>>> search(
            @Param("companyId") Long cid
            , @Param("search") String search
            , Pageable pageable
    );

}

