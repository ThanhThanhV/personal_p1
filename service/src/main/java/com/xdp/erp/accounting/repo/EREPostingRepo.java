package com.xdp.erp.accounting.repo;


import com.xdp.erp.accounting.model.EREItem;
import com.xdp.erp.accounting.model.EREPosting;
import com.xdp.erp.md.share.base.XDPBaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface EREPostingRepo extends XDPBaseRepo<EREPosting, Long> {
    Optional<EREPosting> findByCompanyIdAndId(long cid, Long id);

    List<EREPosting> findByCompanyIdAndExchangeRateEvaluateIdAndStatus(Long cid, Long exchangeRateEvaluateId, Integer status);

    @Query(value = " select t1" +
            " from EREPosting t1 " +
            " where t1.companyId = :companyId"
            + " and t1.exchangeRateEvaluateId = :exchangeRateEvaluateId"
            + " and t1.offSetAccountId is not null"
    )
    List<Map<String, Object>> getAccountPosting(
            @Param("companyId") Long cid,
            @Param("exchangeRateEvaluateId") Long exchangeRateEvaluateId
    );
    @Query(value = " select t1" +
            " from EREPosting t1 " +
            " where t1.companyId = :companyId"
            + " and t1.exchangeRateEvaluateId = :exchangeRateEvaluateId"
            + " and t1.offSetAccountId is null"
    )
    List<Map<String, Object>> getOffSetAccounts(
            @Param("companyId") Long cid,
            @Param("exchangeRateEvaluateId") Long exchangeRateEvaluateId
    );
}

