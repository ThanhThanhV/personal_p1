package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.CoProfitPlanDetail;
import com.xdp.erp.accounting.share.dto.XDPBaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CoProfitPlanDetailRepo extends XDPBaseRepo<CoProfitPlanDetail, Long> {
    List<CoProfitPlanDetail> findByCoProfitPlanId(Long coProfitPlanId);

    //list of coProfitPlan details by coProfitPlan id and company id
    @Query(value = "select b " +
            "from CoProfitPlanDetail b " +
            "where b.coProfitPlanId=:coProfitPlanId and b.companyId=:cid " +
            "and ( b.status = :status or (coalesce(:status, -1) = -1) )"
    )
    List<CoProfitPlanDetail> listByCoProfitPlanIdAndCompanyId(@Param("cid") Long cid,
                                                               @Param("coProfitPlanId") Long bomId,
                                                               @Param("status") Integer status);

}
