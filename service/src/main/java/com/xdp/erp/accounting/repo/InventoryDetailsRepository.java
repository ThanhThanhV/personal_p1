package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.InventoryDetails;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InventoryDetailsRepository extends BaseRepo<InventoryDetails, Long> {
    List<InventoryDetails> findAllByInventoryIdAndCompanyIdAndStatus(Long inventoryId, Long cid, Integer status);
}
