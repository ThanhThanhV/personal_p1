package com.xdp.erp.accounting.repo;


import com.xdp.erp.accounting.model.EREItem;
import com.xdp.erp.accounting.model.ERERate;
import com.xdp.erp.md.share.base.XDPBaseRepo;

import java.util.List;
import java.util.Optional;

public interface EREItemRepo extends XDPBaseRepo<EREItem, Long> {
    Optional<EREItem> findByCompanyIdAndId(long cid, Long id);

    List<EREItem> findByCompanyIdAndExchangeRateEvaluateIdAndStatus(Long cid, Long exchangeRateEvaluateId, Integer status);

}

