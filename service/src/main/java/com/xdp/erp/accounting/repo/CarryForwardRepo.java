package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.model.CarryForward;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CarryForwardRepo extends BaseRepo<CarryForward, Long> {

    Long countByCompanyIdAndIdLessThanEqual(long cid, Long id);
    Optional<CarryForward> findByCompanyIdAndIdAndStatus(Long cid, Long id, Integer status);

}

