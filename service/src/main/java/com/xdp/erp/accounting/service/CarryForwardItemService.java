package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.model.CarryForwardItem;
import com.xdp.erp.accounting.repo.CarryForwardItemRepo;
import com.xdp.erp.md.share.dto.CarryForwardItemDTO;
import lombok.extern.log4j.Log4j2;
import org.camunda.feel.syntaxtree.In;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
@Log4j2
public class CarryForwardItemService {
    private final CarryForwardItemRepo repo;

    public CarryForwardItemService(CarryForwardItemRepo repo) {
        this.repo = repo;
    }

    public Long getItemByAccountId(Long cid, Long accountId){
        Long exists = repo.findByCompanyIdAndAccountId(cid,accountId);
        return exists;
    }
}
