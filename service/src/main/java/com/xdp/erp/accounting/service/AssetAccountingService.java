package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.AssetAccountingDTO;
import com.xdp.erp.accounting.repo.AssetAccountingRepo;
import com.xdp.erp.md.share.dto.AssetDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import io.netty.util.Constant;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;


@Service
@Transactional
@Log4j2
public class AssetAccountingService {

    private final AssetAccountingRepo repo;
    private final ErpMdModuleService erpMdModuleService;

    public AssetAccountingService(AssetAccountingRepo repo, ErpMdModuleService erpMdModuleService) {
        this.repo = repo;
        this.erpMdModuleService = erpMdModuleService;
    }

    public AssetAccountingDTO getAsset(Long cid, String uid, Long assetId) {
        var asset = repo.findByCompanyIdAndAssetId(cid, assetId);
        if (!asset.isEmpty()) {
            return asset.get().toDTO();
        }
        return null;
    }
    public List<AssetDTO> getAssetByStatus(Long cid, String uid, Integer assetStatus, Integer assetType) {
        var assetAccountings = repo.findByCompanyIdAndAssetStatusAndStatus(cid, assetStatus, Constants.ENTITY_ACTIVE);
        var ids = assetAccountings.stream().map(o -> o.getAssetId()).collect(Collectors.toList());

        if (ids.size() > 0) {
            var assets = erpMdModuleService.listAssetByIds(cid, uid, ids);
            if (assetType != -1) {
                assets = assets.stream().filter(o -> o.getAssetType() == assetType).collect(Collectors.toList());
            }
            return assets;
        }
        return new ArrayList<>();
    }
}
