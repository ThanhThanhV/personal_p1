package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.TransactionItem;
import com.xdp.lib.repo.BaseRepo;

import java.util.List;
import java.util.Optional;

public interface TransactionItemRepo extends BaseRepo<TransactionItem, Long> {

    Optional<TransactionItem> findByCompanyIdAndId(long cid, Long id);

    List<TransactionItem> findAllByCompanyIdAndTransactionHeaderIdAndStatus(Long cid, Long transactionHeaderId, Integer status);

    List<TransactionItem> findAllByCompanyIdAndAccountIdInAndStatus(Long cid, List<Long> items, Integer status);
}