package com.xdp.erp.accounting.repo;


import com.xdp.erp.accounting.model.EREPosting;
import com.xdp.erp.accounting.model.ERERate;
import com.xdp.erp.md.share.base.XDPBaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import javax.persistence.Column;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface ERERateRepo extends XDPBaseRepo<ERERate, Long> {
    Optional<ERERate> findByCompanyIdAndId(long cid, Long id);

    List<ERERate> findByCompanyIdAndExRateEvaluateIdAndStatus(Long cid, Long exRateEvaluateId, Integer status);

    @Query(value = " select t2" +
            " from ExRateEvaluate t1 " +
            " inner join ERERate t2 on t1.id = t2.exRateEvaluateId" +
            " where t1.companyId = :companyId"
            + " and t1.fiscalYearId = :fiscalYearId"
            + " and t1.status = 1"
            + " and t1.periodId = :periodId"
            + " and t2.status = 1"
            + " and t1.exRateEvaluateStage = 3"
    )
    List<ERERate> getCurrentERERate(
            @Param("companyId") Long cid,
            @Param("fiscalYearId") Long fiscalYearId,
            @Param("periodId") Long periodId
    );
}

