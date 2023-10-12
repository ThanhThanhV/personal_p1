package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.AssetAccountingDTO;
import com.xdp.erp.accounting.repo.AssetAccountingRepo;
import com.xdp.lib.exceptions.BusinessException;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;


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
        if (!asset.isEmpty()) {
            return asset.get().toDTO();
        }
        return null;
    }

}
