package com.xdp.erp.accounting.repo;


import com.xdp.erp.accounting.model.CoElement;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CoElementRepo extends BaseRepo<CoElement, Long> {
    Optional<CoElement> findByCompanyIdAndId(long cid, Long id);
    List<CoElement> findByCompanyIdAndTransactionItemIdInAndStatus(Long cid, List<Long> transactionItemIds,Integer status);

    List<CoElement> findByCompanyIdAndTransactionItemIdIn(Long cid, List<Long> transactionItemIds);
    List<CoElement> findByCompanyIdAndTransactionItemIdNotIn(Long cid, List<Long> transactionItemIds);

    Optional<CoElement> findByCompanyIdAndTransactionItemId(Long cid, Long transactionItemId);
    @Query(value = "select co " +
            "from CoElement co " +
            "where (co.companyId = :companyId " +
            "and (co.status = :status or -1 = :status))")
    List<CoElement> findByCompanyIdAndStatus(
            @Param("companyId") Long companyId,
            @Param("status") Integer status
    );


    List<CoElement> findCoElementByTransactionItemIdIn(List<Long> transactionItemIds);

    void deleteByTransactionItemId(Long transactionItemId);
}

