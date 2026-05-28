package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.model.TreasuryInterest;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TreasuryInterestRepo extends BaseRepo<TreasuryInterest, Long> {

    List<TreasuryInterest> findByTreasuryProfileIdOrderByEffectiveDateAsc(Long profileId);

    List<TreasuryInterest> findByTreasuryProfileIdAndStateOrderByEffectiveDateAsc(Long profileId, String state);

}
