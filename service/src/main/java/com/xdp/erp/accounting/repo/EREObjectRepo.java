package com.xdp.erp.accounting.repo;


import com.xdp.erp.accounting.model.EREObject;
import com.xdp.erp.accounting.model.ExRateEvaluate;
import com.xdp.lib.repo.BaseRepo;

import java.util.Optional;

public interface EREObjectRepo extends BaseRepo<EREObject, Long> {
    Optional<EREObject> findByCompanyIdAndId(long cid, Long id);

}

