package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.Report.FixedAssetsReportDTO;
import com.xdp.erp.accounting.model.AssetDeprHistory;
import com.xdp.erp.accounting.repo.AssetDeprHistoryRepo;
import com.xdp.erp.accounting.repo.FaTransHeaderRepo;
import com.xdp.erp.accounting.request.report.FixedAssetsReportRequest;
import com.xdp.erp.md.share.dto.AssetDTO;
import com.xdp.erp.md.share.dto.ExtendPeriodDTO;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
@FieldDefaults(level = AccessLevel.PRIVATE)
@RequiredArgsConstructor
public class FixedAssetsReportService {
    final ErpMdModuleService erpMdModuleService;
    final AssetDeprHistoryRepo assetDeprHistoryRepo;
    final FaTransHeaderRepo faTransHeaderRepo;
    public List<FixedAssetsReportDTO> getFixedAssetsReport(Long cid, String uid, FixedAssetsReportRequest request,Pageable pageable) {
        // Lấy ra các kì trong năm tài chính
        List<ExtendPeriodDTO> periods = erpMdModuleService.getPeriodByFiscalYearId(cid,uid,request.getFiscalYearId());
        List<Long> periodIds = periods.stream().map(ExtendPeriodDTO::getId).toList();
        // Tìm các tài sản cố định theo các kì
        List<AssetDeprHistory> assetDeprHistories = assetDeprHistoryRepo.getAssetDeprHistoryByListAssets(cid,periodIds, pageable);
        List<Long> assetIds = assetDeprHistories.stream().map(AssetDeprHistory::getAssetId).toList();
        // Lấy thông tin các tài sản cố định
        List<AssetDTO> assets = erpMdModuleService.listAssetByIds(cid,uid,assetIds);
        List<FixedAssetsReportDTO> reports = new ArrayList<>();
        if (assets != null) {
            assets.forEach(asset -> {
                FixedAssetsReportDTO report = new FixedAssetsReportDTO();
                // Xử lý lịch sử khấu hao
                assetDeprHistories.stream()
                        .filter(ele -> asset.getId().equals(ele.getAssetId()))
                        .findFirst()
                        .ifPresent(ele -> {
                            report.getIncreaseDuringPeriod().setDepreciationReceived(ele.getAccumulatedDepr());
                            report.getIncreaseDuringPeriod().setTotalDepreciation(ele.getAccumulatedDepr());
                        });
                report.getIncreaseDuringPeriod().setCost(faTransHeaderRepo.cost(asset.getId(), List.of(14, 16)));
                report.getDecreaseDuringPeriod().setCost(faTransHeaderRepo.cost(asset.getId(), List.of(17)));
                report.setAsset(asset);
                reports.add(report);
            });
        }

        return reports;
    }
}
