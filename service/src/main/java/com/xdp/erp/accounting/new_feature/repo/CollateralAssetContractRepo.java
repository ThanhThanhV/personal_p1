package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.model.CollateralAssetContract;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CollateralAssetContractRepo extends BaseRepo<CollateralAssetContract, Long> {

    List<CollateralAssetContract> findByCompanyIdAndContractId(Long companyId, Long contractId);

    void deleteByCompanyIdAndContractId(Long companyId, Long contractId);

    List<CollateralAssetContract> findByCompanyIdAndContractIdIn(Long companyId, List<Long> contractIds);
}
