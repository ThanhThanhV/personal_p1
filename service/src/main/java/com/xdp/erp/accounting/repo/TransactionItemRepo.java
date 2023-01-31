package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.TransactionItem;
import com.xdp.lib.repo.BaseRepo;

import java.util.Optional;

public interface TransactionItemRepo extends BaseRepo<TransactionItem, Long> {

    Optional<TransactionItem> findByCompanyIdAndId(long cid, Long id);


}