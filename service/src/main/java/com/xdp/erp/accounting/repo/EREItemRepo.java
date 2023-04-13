package com.xdp.erp.accounting.repo;


import com.xdp.erp.accounting.model.EREItem;
import com.xdp.erp.accounting.model.ERERate;
import com.xdp.erp.md.share.base.XDPBaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface EREItemRepo extends XDPBaseRepo<EREItem, Long> {
    Optional<EREItem> findByCompanyIdAndId(long cid, Long id);

    List<EREItem> findByCompanyIdAndExchangeRateEvaluateIdAndStatus(Long cid, Long exchangeRateEvaluateId, Integer status);

}

