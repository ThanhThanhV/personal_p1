package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.TransactionItem;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TransactionItemRepo extends BaseRepo<TransactionItem, Long> {

    Optional<TransactionItem> findByCompanyIdAndId(long cid, Long id);

    List<TransactionItem> findAllByCompanyIdAndTransactionHeaderIdAndStatus(Long cid, Long transactionHeaderId, Integer status);

    List<TransactionItem> findAllByCompanyIdAndAccountIdInAndStatus(Long cid, List<Long> items, Integer status);

    @Query(value = "select ti " +
            " from TransactionItem ti " +
            " where (ti.companyId = :companyId) " +
            " and (ti.status = :status or -1 = :status) "
    )
    List<TransactionItem> getAll(
            @Param("companyId") Long cid
            ,@Param("status") Integer status);
}