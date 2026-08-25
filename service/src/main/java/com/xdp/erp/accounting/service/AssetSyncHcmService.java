package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.AssetSyncHcmDto;
import com.xdp.erp.accounting.model.AssetSyncHcm;
import com.xdp.erp.accounting.repo.AssetSyncHcmRepo;
import com.xdp.lib.exceptions.BusinessException;
import lombok.AllArgsConstructor;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@Transactional
@AllArgsConstructor
public class AssetSyncHcmService {

    private final AssetSyncHcmRepo assetSyncHcmRepo;

    public AssetSyncHcm create(AssetSyncHcmDto payload, Long cid, String uid){
        AssetSyncHcm assetSyncHcm = AssetSyncHcm.of(payload, cid, uid);
        return assetSyncHcmRepo.save(assetSyncHcm);
    }

    public Page<AssetSyncHcm> search(Map<String, Object> payload, Long cid, String uid, Pageable pageable) {
        String search = null;
        if (payload.containsKey("search") && payload.get("search") != null) {
            search = payload.get("search").toString();
        }
        return assetSyncHcmRepo.search(cid, search, pageable);
    }

    public AssetSyncHcm findOne(Long id, Long cid, String uid){
        return assetSyncHcmRepo.findById(id).orElseThrow(
                ()-> new BusinessException(errorMessage("record-not-found-by-id", id))
        );
    }

}
