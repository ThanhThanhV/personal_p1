package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AssetAccounting;
import com.xdp.lib.repo.BaseRepo;

import java.util.List;
import java.util.Optional;

public interface AssetAccountingRepo extends BaseRepo<AssetAccounting, Long> {
    Optional<AssetAccounting> findByCompanyIdAndAssetId(Long cid, Long assetId);
    List<AssetAccounting> findByCompanyIdAndAssetIdInAndStatus(Long cid, List<Long> assetIds, Integer status);

    List<AssetAccounting> findByCompanyIdAndAssetStatusAndStatus(Long cid, Integer assetStatus, Integer status);
}