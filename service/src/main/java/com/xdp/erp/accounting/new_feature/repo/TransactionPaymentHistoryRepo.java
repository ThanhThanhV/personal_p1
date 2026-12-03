package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.model.TransactionPaymentHistory;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TransactionPaymentHistoryRepo extends BaseRepo<TransactionPaymentHistory, Long> {

    void deleteByTreasuryHeaderIdAndState(Long treasuryHeaderId, String state);

    List<TransactionPaymentHistory> findByTreasuryHeaderIdAndCompanyId(Long treasuryHeaderId, Long companyId);

    List<TransactionPaymentHistory> findByTreasuryTransactionIdAndCompanyId(Long treasuryTransactionId, Long companyId);
}
