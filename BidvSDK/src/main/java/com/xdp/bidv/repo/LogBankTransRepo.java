package com.xdp.bidv.repo;


import com.xdp.bidv.model.LogBankTrans;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.stereotype.Repository;

@Repository
public interface LogBankTransRepo extends BaseRepo<LogBankTrans, Long> {
}
