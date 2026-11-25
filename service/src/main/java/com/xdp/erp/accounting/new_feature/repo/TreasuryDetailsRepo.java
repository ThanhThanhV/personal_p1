package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.model.TreasuryDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface TreasuryDetailsRepo extends BaseRepo<TreasuryDetails, Long> {
    List<TreasuryDetails> findAllByTreasuryHeaderId(Long treasuryHeaderId);
    List<TreasuryDetails> findByTreasuryHeaderIdInAndStatus(Collection<Long> treasuryHeaderIds, Integer status);
    List<TreasuryDetails> findByTreasuryHeaderIdIn(Collection<Long> treasuryHeaderIds);
    List<TreasuryDetails> findAllByCompanyIdAndTreasuryHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(Long cid, Long arTransHeaderId, Integer status);
    void deleteByTreasuryHeaderId(Long treasuryHeaderId);
}
