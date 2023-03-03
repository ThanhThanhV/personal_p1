package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.CFEndBalance;
import com.xdp.lib.repo.BaseRepo;

import java.util.List;

public interface CFEndBalanceRepo extends BaseRepo<CFEndBalance, Long> {


    List<CFEndBalance> findByCompanyIdAndCarryForwardIdAndStatus(Long companyId, Long carryForwardId, Integer status);

}

