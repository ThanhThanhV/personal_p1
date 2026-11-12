package com.xdp.erp.accounting.new_feature.repo;


import com.xdp.erp.accounting.new_feature.model.ErpContractBalance;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.stereotype.Repository;

@Repository
public interface ErpContractBalanceRepo extends BaseRepo<ErpContractBalance, Long> {

    ErpContractBalance findByCompanyIdAndContractId(Long companyId, Long contractId);
}
