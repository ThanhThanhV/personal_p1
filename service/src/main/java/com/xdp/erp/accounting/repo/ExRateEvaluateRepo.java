package com.xdp.erp.accounting.repo;


import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.ExRateEvaluate;
import com.xdp.lib.repo.BaseRepo;

import java.util.List;
import java.util.Optional;

public interface ExRateEvaluateRepo extends BaseRepo<ExRateEvaluate, Long> {
    Optional<ExRateEvaluate> findByCompanyIdAndId(long cid, Long id);

}

