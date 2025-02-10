package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.InventoryDTO;
import com.xdp.erp.accounting.model.AssetDeprHistory;
import com.xdp.erp.accounting.model.Inventory;
import com.xdp.erp.accounting.repo.AssetDeprHistoryRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AssetDeprHistoryService {
    private final AssetDeprHistoryRepo assetDeprHistoryRepo;

    public List<AssetDeprHistory> getAll(Long cid, String uid) {
        List<AssetDeprHistory> assetDeprHistoryList = assetDeprHistoryRepo.findAllByCompanyIdAndStatus(cid, 1);
        return assetDeprHistoryList;
    }

}
