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
            + " and t1.reEvaluateAccountId is not null"
            + " and t1.fromCurrencyId = :fromCurrencyId and t1.status = 1 "
            + " order by t1.accountId"
    )
    List<EREPosting> getAccountPosting(
            @Param("companyId") Long cid,
            @Param("exchangeRateEvaluateId") Long exchangeRateEvaluateId,
            @Param("fromCurrencyId") Long fromCurrencyId
    );

    @Query(value = " select t1" +
            " from EREPosting t1 " +
            " where t1.companyId = :companyId"
            + " and t1.exchangeRateEvaluateId = :exchangeRateEvaluateId"
            + " and t1.reEvaluateAccountId is null"
            + " and t1.link = :link and t1.status = 1"
    )
    List<EREPosting> getOffSetAccount(
            @Param("companyId") Long cid,
            @Param("exchangeRateEvaluateId") Long exchangeRateEvaluateId,
            @Param("link") Integer link
    );

}

