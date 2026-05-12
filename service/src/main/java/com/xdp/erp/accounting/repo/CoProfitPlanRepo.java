package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.CoProfitPlan;
import com.xdp.erp.accounting.share.dto.XDPBaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CoProfitPlanRepo extends XDPBaseRepo<CoProfitPlan, Long> {
    List<CoProfitPlan> findByCompanyIdAndStatus(Long cid, Integer status);

    CoProfitPlan findByCompanyIdAndId(Long cid, Long id);

    @Query(value = "select count(*) " +
            "from CoProfitPlan b " +
            "where b.companyId=:cid and b.planCode=:code and b.status=:status"
    )
    Integer findByCompanyIdAndCodeAndStatus(@Param("cid") Long cid, @Param("code") String code, @Param("status") Integer status);

    @Query(value = "select b " +
            "from CoProfitPlan b " +
            "Where (b.companyId = :companyId)" +
            " and ( b.status = :status or (coalesce(:status, -1) = -1) )" +
            " and (lower(concat(coalesce(b.planCode, '')))" +
            " like (lower(concat('%',:search,'%'))) " +
            " or (coalesce(:search, '#') = '#')) "
    )
    Page<CoProfitPlan> search(@Param("companyId") Long cid, @Param("search") String search, @Param("status") Integer status, Pageable pageable);

    @Query(value = "select b " +
            "from CoProfitPlan b " +
            "where b.companyId=:cid"
    )
    List<CoProfitPlan> getAll(@Param("cid") Long cid);

    boolean existsByCompanyIdAndSegmentValueIdAndPeriodIdAndReportIdAndStatus(
            Long companyId, Long segmentValueId, Long periodId, Long reportId, Integer status);

    boolean existsByCompanyIdAndSegmentValueIdAndPeriodIdAndReportIdAndStatusAndIdNot(
            Long companyId,
            Long segmentValueId,
            Long periodId,
            Long reportId,
            Integer status,
            Long excludeId
    );
}
