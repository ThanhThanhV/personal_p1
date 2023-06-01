package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.EREObject;
import com.xdp.erp.accounting.model.ExRateEvaluate;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import javax.persistence.Column;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public interface EREObjectRepo extends BaseRepo<EREObject, Long> {
    Optional<EREObject> findByCompanyIdAndId(long cid, Long id);

    List<EREObject>  findByCompanyIdAndExRateEvaluateIdAndStatus(Long cid, Long exRateEvaluateId, Integer status);

    Optional<EREObject> findByCompanyIdAndExRateEvaluateIdAndObjectIdAndStatus(long cid, Long exRateEvaluateId, Long objectId, Integer status);


    @Query(value = "select t1" +
            " from EREObject t1 " +
            " where (t1.companyId = :companyId)" +
            " and t1.status = 1 " +
            " and t1.exRateEvaluateId = :exRateEvaluateId " +
            " and t1.objectId not in :objectId "
    )
    List<EREObject> getEREObjectToInactive(
            @Param("companyId") Long companyId,
            @Param("exRateEvaluateId") Long id,
            @Param("objectId") ArrayList<Long> inactiveObjectId
    );

}

