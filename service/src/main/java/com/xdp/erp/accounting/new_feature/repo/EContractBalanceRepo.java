package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.model.EContractBalance;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.stereotype.Repository;


@Repository
public interface EContractBalanceRepo extends BaseRepo<EContractBalance, Long> {

    EContractBalance findByCompanyIdAndContractId(Long companyId, Long contractId);

}
