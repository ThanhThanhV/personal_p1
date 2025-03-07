package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.InventoryCommittee;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InventoryComitteeRepository extends BaseRepo<InventoryCommittee, Long> {
    List<InventoryCommittee> findAllByInventoryIdAndCompanyIdAndStatus(Long inventoryId, Long cid, Integer status);
}
