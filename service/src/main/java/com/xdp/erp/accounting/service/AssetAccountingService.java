package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.AssetAccountingDTO;
import com.xdp.erp.accounting.repo.AssetAccountingRepo;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
@Transactional
@Log4j2
public class AssetAccountingService {

    private final AssetAccountingRepo repo;

    public AssetAccountingService(AssetAccountingRepo repo) {
        this.repo = repo;
    }

    public AssetAccountingDTO getAsset(Long cid, String uid, Long assetId) {
        var asset = repo.findByCompanyIdAndAssetId(cid, assetId);
        if (asset != null) {
            return asset.get().toDTO();
        }
        return null;
    }

}
