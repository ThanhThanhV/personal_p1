package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.AssetDeprHistory;
import com.xdp.lib.repo.BaseRepo;

import java.util.List;
import java.util.Optional;

public interface AssetDeprHistoryRepo extends BaseRepo<AssetDeprHistory, Long> {

    List<AssetDeprHistory> findByCompanyIdAndAssetDeprHeaderId(Long cid, Long id);

}
