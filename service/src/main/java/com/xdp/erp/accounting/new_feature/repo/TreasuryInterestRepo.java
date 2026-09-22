package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.model.TreasuryInterest;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface TreasuryInterestRepo extends BaseRepo<TreasuryInterest, Long> {

    List<TreasuryInterest> findByTreasuryProfileIdOrderByEffectiveDateAsc(Long profileId);

    List<TreasuryInterest> findByTreasuryProfileIdAndStateOrderByEffectiveDateAsc(Long profileId, String state);

    @Query("""
        SELECT i
        FROM TreasuryInterest i
        WHERE i.treasuryProfileId = :treasuryProfileId
          AND i.effectiveDate < :periodTo
        ORDER BY i.effectiveDate ASC
    """)
    List<TreasuryInterest> findInterestPeriods(
            @Param("treasuryProfileId") Long treasuryProfileId,
            @Param("periodTo") Instant periodTo
    );



}
