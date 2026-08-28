package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryProfileHistoryFilter;
import com.xdp.erp.accounting.new_feature.model.TreasuryProfileHistory;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Map;
import java.util.Optional;

public interface TreasuryProfileHistoryRepo extends BaseRepo<TreasuryProfileHistory, Long> {

    Optional<TreasuryProfileHistory> findTopByTreasuryProfileIdOrderByVersionDesc(Long treasuryProfileId);

    @Query("""
    select ph
    from TreasuryProfileHistory ph
    where ph.status = 1
    and ph.treasuryProfileId = :#{#filter.treasuryProfileId}

    and (
        :#{#filter.startDate == null} = true
        or ph.createDate >= :#{#filter.startDate}
    )

    and (
        :#{#filter.endDate == null} = true
        or ph.createDate <= :#{#filter.endDate}
    )
    order by ph.createDate desc
    """)
    Page<TreasuryProfileHistory> searchHistory(
            @Param("filter") TreasuryProfileHistoryFilter filter,
            Long cid,
            String uid,
            Pageable pageable
    );

}
