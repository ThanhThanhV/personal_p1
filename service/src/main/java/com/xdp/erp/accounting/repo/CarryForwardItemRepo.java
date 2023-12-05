package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.CarryForwardItem;
import com.xdp.lib.repo.BaseRepo;

import java.util.List;

public interface CarryForwardItemRepo extends BaseRepo<CarryForwardItem, Long> {

    List<CarryForwardItem> findByCompanyIdAndCarryForwardIdAndStatus(Long cid, Long id, Integer status);

    List<CarryForwardItem> findByCompanyIdAndCarryForwardIdAndStatusOrderBySequenceAsc(Long cid, Long id, Integer status);

    List<CarryForwardItem> findByCompanyIdAndAndCarryForwardIdAndSequenceAndStatus(Long cid, Long id, Integer sequence, Integer status);

}

