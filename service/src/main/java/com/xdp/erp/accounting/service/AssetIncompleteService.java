package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.AssetIncompleteDTO;
import com.xdp.erp.accounting.model.AssetIncomplete;
import com.xdp.erp.accounting.repo.AssetIncompleteRepo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@Transactional
public class AssetIncompleteService {

    private final AssetIncompleteRepo repo;

    public AssetIncompleteService(AssetIncompleteRepo repo) {
        this.repo = repo;
    }

    public AssetIncompleteDTO getAssetByIdAndDepartmentId(Long cid, Long assetId, String assetName, Long businessId, Long departmentId) {
        List<AssetIncomplete> result = repo.findByAssetIdAndNameAndBusinessIdAndDepartId(cid, assetId, assetName, businessId, departmentId);

        List<AssetIncompleteDTO> dto = result
                .stream()
                .map(item -> item.toDTO())
                .collect(Collectors.toList());

        return (AssetIncompleteDTO) dto;
    }
}
