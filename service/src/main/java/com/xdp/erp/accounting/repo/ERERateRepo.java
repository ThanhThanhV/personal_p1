package com.xdp.erp.accounting.repo;


import com.xdp.erp.accounting.model.ERERate;
import com.xdp.erp.md.share.base.XDPBaseRepo;

import java.util.List;
import java.util.Optional;

public interface ERERateRepo extends XDPBaseRepo<ERERate, Long> {
    Optional<ERERate> findByCompanyIdAndId(long cid, Long id);

    List<ERERate> findByCompanyIdAndExRateEvaluateIdAndStatus(Long cid, Long exRateEvaluateId, Integer status);

}

