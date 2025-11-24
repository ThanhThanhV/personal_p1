package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.CoElementDetail;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CoElementDetailRepo extends BaseRepo<CoElementDetail, Long> {

    Optional<CoElementDetail> findByCompanyIdAndId(long cid, Long id);

    Optional<List<CoElementDetail>> findByCompanyIdAndCoElementId(long cid, Long coElementId);
    Optional<List<CoElementDetail>> findByCompanyIdAndCoElementIdIn(long cid, List<Long> coElementId);
}
