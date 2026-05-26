package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.model.TreasuryDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TreasuryDetailsRepo extends BaseRepo<TreasuryDetails, Long> {
    List<TreasuryDetails> findAllByTreasuryHeaderId(Long treasuryHeaderId);

}
