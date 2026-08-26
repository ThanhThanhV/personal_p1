package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.model.TreasuryTransactionDetail;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TreasuryTransactionDetailRepo extends BaseRepo<TreasuryTransactionDetail, Long> {

    List<TreasuryTransactionDetail> findByTreasuryTransactionId(Long id);

    List<TreasuryTransactionDetail> findByTreasuryTransactionIdIn(List<Long> ids);

    void deleteByTreasuryTransactionId(Long id);
}
