package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.repo.CarryForwardItemRepo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CarryForwardItemService {
    private final CarryForwardItemRepo repo;

    public CarryForwardItemService(CarryForwardItemRepo repo) {
        this.repo = repo;
    }

    public Long getItemByAccountId(Long cid, Long accountId) {
        Long exists = repo.findByCompanyIdAndAccountId(cid, accountId);
        return exists;
    }
}
