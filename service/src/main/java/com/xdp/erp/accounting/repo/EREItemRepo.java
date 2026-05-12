package com.xdp.erp.accounting.repo;


import com.xdp.erp.accounting.model.EREItem;
import com.xdp.erp.accounting.share.dto.XDPBaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface EREItemRepo extends XDPBaseRepo<EREItem, Long> {
    Optional<EREItem> findByCompanyIdAndId(long cid, Long id);

    List<EREItem> findByCompanyIdAndExchangeRateEvaluateIdAndStatus(Long cid, Long exchangeRateEvaluateId, Integer status);


    @Query(value = "select e.transactionItemId " +
            "from EREItem e " +
            "inner join ExRateEvaluate ex on ex.id = e.exchangeRateEvaluateId " +
            "where e.companyId = :cid and ex.companyId = :cid " +
            "and ex.accountingDeclarationId = :accountingDeclarationId and ex.exRateEvaluateStage = 3 ")
    List<Long> getTransactionItemIdIsUser(@Param("cid") Long cid,@Param("accountingDeclarationId") Long accountingDeclarationId);

}

