package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.AssetIncompleteDTO;
import com.xdp.erp.accounting.dto.AssetIncompleteFilterDTO;
import com.xdp.erp.accounting.model.AssetIncomplete;
import com.xdp.erp.accounting.repo.AssetIncompleteRepo;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import org.springframework.stereotype.Service;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;
import org.springframework.transaction.annotation.Transactional;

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

    public AssetIncomplete create(Long cid, String uid, AssetIncompleteDTO request) {
        Optional<AssetIncomplete> checkExist = repo.findByAssetIdAndCompanyId(request.getAssetId(), cid);

        if(checkExist.isPresent()) {
            throw new BusinessException(errorMessage("asset-id-already-exists", request.getAssetId()));
        }
        AssetIncomplete assetIncomplete = AssetIncomplete.of(cid, uid, request);
        assetIncomplete.setCompanyId(cid);
        assetIncomplete.setCreateBy(uid);
        AssetIncomplete save = repo.save(assetIncomplete);

        return save;
    }

    public AssetIncomplete update(Long cid, String uid, AssetIncompleteDTO request) {
        AssetIncomplete assetIncomplete = repo.findByIdAndCompanyId(request.getId(), cid).
                orElseThrow( ()-> new BusinessException(errorMessage("inventory-not-found-by-id", request.getId())));

        assetIncomplete.setAssetId(request.getAssetId());
        assetIncomplete.setAssetName(request.getAssetName());
        assetIncomplete.setBusinessId(request.getBusinessId());
        assetIncomplete.setDepartmentId(request.getDepartmentId());
        assetIncomplete.setUpdateBy(uid);

        AssetIncomplete save = repo.save(assetIncomplete);

        return save;
    }

    public String delete(Long companyId, String uid, Long id){
        AssetIncomplete assetIncomplete = repo.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        assetIncomplete.setStatus(0);
        assetIncomplete.setUpdateBy(uid);
        repo.save(assetIncomplete);
        return "success";
    }

    public List<AssetIncompleteDTO> getAssetByIdAndDepartmentId(Long cid, AssetIncompleteFilterDTO request) {
        List<String> assetId = (request.getAssetId() != null && !request.getAssetId().isEmpty()) ? request.getAssetId() : null;
        List<String> assetName = (request.getAssetName() != null && !request.getAssetName().isEmpty()) ? request.getAssetName() : null;
        List<Long> businessId = (request.getBusinessId() != null && !request.getBusinessId().isEmpty()) ? request.getBusinessId() : null;
        List<Long> departmentId = (request.getDepartmentId() != null && !request.getDepartmentId().isEmpty()) ? request.getDepartmentId() : null;

        List<AssetIncomplete> result = repo.filter(cid, assetId, assetName, businessId, departmentId);

        List<AssetIncompleteDTO> dto = result
                .stream()
                .map(item -> item.toDTO())
                .collect(Collectors.toList());

        return dto;
    }
}
