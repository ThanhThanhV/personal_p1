package com.xdp.erp.accounting.repo;


import com.xdp.erp.accounting.model.EREObject;
import com.xdp.erp.accounting.model.ExRateEvaluate;
import com.xdp.lib.repo.BaseRepo;

import java.util.List;
import java.util.Optional;

public interface EREObjectRepo extends BaseRepo<EREObject, Long> {
    Optional<EREObject> findByCompanyIdAndId(long cid, Long id);

    List<EREObject>  findByCompanyIdAndExRateEvaluateIdAndStatus(Long cid, Long exRateEvaluateId, Integer status);

}

