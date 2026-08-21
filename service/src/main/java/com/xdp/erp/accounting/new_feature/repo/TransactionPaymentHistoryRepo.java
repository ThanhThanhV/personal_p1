package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.model.TransactionPaymentHistory;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.stereotype.Repository;

@Repository
public interface TransactionPaymentHistoryRepo extends BaseRepo<TransactionPaymentHistory, Long> {
}
