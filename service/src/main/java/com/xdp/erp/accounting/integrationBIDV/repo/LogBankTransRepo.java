package com.xdp.erp.accounting.integrationBIDV.repo;

import com.xdp.erp.accounting.integrationBIDV.model.LogBankTrans;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.stereotype.Repository;

@Repository
public interface LogBankTransRepo extends BaseRepo<LogBankTrans, Long> {
}
