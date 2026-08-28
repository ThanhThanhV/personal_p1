package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.model.TreasuryProfileHistory;
import com.xdp.lib.repo.BaseRepo;

import java.util.Optional;

public interface TreasuryProfileHistoryRepo extends BaseRepo<TreasuryProfileHistory, Long> {

    Optional<TreasuryProfileHistory> findTopByTreasuryProfileIdOrderByVersionDesc(Long treasuryProfileId);

}
