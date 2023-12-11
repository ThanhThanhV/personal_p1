package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.Report.ReportAssetDTO;
import com.xdp.erp.accounting.repo.AssetAccountingRepo;
import com.xdp.erp.accounting.repo.AssetDeprHistoryRepo;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapUtils;
import com.xdp.lib.utils.MapperUtils;
import io.vertx.core.json.JsonObject;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReportAssetDeprService {
    private final ErpMdModuleService mdService;
    private final AssetAccountingRepo assetAccountingRepo;
    private final AssetDeprHistoryRepo assetDeprHistoryRepo;
    private static final String BRANCH_IDS_KEY = "branchIds";
    private static final String ORGANIZATION_IDS_KEY = "organizationIds";
    private static final String GROUP_IDS_KEY = "groupIds";
    private static final String ASSET_STATUS_KEY = "assetStatus";
    private static final String ASSET_TYPE_KEY = "assetType";
    private static final String PERIOD_KEY = "period";
    private static final String ID_KEY = "id";
    private static final String ASSET_ID_KEY = "asset_id";
    private static final String ALL_KEY = "all";
    private static final String accumulated_depr_KEY = "accumulated_depr";

    public ReportAssetDeprService(ErpMdModuleService mdService, AssetAccountingRepo assetAccountingRepo, AssetDeprHistoryRepo assetDeprHistoryRepo) {
        this.mdService = mdService;
        this.assetAccountingRepo = assetAccountingRepo;
        this.assetDeprHistoryRepo = assetDeprHistoryRepo;
    }

    public List<ReportAssetDTO> getReportAsset(Long cid, String uid, Map<String, Object> payload) {
        List<ReportAssetDTO> result = new ArrayList<>();
        List<Long> branchIds = new ArrayList<>();
        List<Long> organizationIds = new ArrayList<>();
        List<Long> groupIds = new ArrayList<>();
        List<Integer> lstAssetStatus = new ArrayList<>();
        String assetType = "";
        if (payload.containsKey(BRANCH_IDS_KEY)) {
            branchIds = MapUtils.getLongs(payload, BRANCH_IDS_KEY, new ArrayList<>());
        }
        if (payload.containsKey(ORGANIZATION_IDS_KEY)) {
            organizationIds = MapUtils.getLongs(payload, ORGANIZATION_IDS_KEY, new ArrayList<>());
        }
        if (payload.containsKey(GROUP_IDS_KEY)) {
            groupIds = MapUtils.getLongs(payload, GROUP_IDS_KEY, new ArrayList<>());
        }
        if (payload.containsKey(ASSET_STATUS_KEY)) {
            lstAssetStatus = MapUtils.getIntegers(payload, ASSET_STATUS_KEY, new ArrayList<>());
        }
        if (payload.containsKey(ASSET_TYPE_KEY)) {
            assetType = MapUtils.getString(payload, ASSET_TYPE_KEY, "all");
        }
        if (lstAssetStatus.isEmpty()) {
            lstAssetStatus.add(-1);
        }
        if (groupIds.isEmpty()) {
            groupIds.add(0L);
        }
        List<Map<String, Object>> listOrg = mdService.getOrgByParents(cid, uid, branchIds);
        List<Long> orgIds = new ArrayList<>();
        List<Long> selectOrgIds = new ArrayList<>();
        if (listOrg != null || !listOrg.isEmpty()) {
            orgIds = listOrg.stream().map(el -> Long.parseLong(el.get(ID_KEY).toString())).collect(Collectors.toList());
        }
        if (!organizationIds.isEmpty() && !orgIds.isEmpty()) {
            for (Long organizationId : organizationIds) {
                if (!orgIds.contains(organizationId)) {
                    throw new BusinessException("org-not-belong-to-branch");
                }
                selectOrgIds.add(organizationId);
            }
        } else if (!orgIds.isEmpty() && organizationIds.isEmpty()) {
            selectOrgIds.addAll(orgIds);
        } else {
            selectOrgIds.add(0L);
        }
        List<Map<String, Object>> dataAsset = assetAccountingRepo.getDataAsset(cid, groupIds, selectOrgIds, lstAssetStatus, assetType);
        if (dataAsset.size() > 0) {
            result = dataAsset.stream().map(el -> JsonObject.mapFrom(MapperUtils.underscoreToCamelcase(el, "_")).mapTo(ReportAssetDTO.class)).collect(Collectors.toList());
            List<Long> assetIds = result.stream().map(el -> el.getId()).collect(Collectors.toList());
            String year = String.valueOf(getYear(new Date()));
            List<Map<String, Object>> dataAssetDepr = assetDeprHistoryRepo.getAssetDeprHistoriesByYear(cid, assetIds, year);
            Map<Long, BigDecimal> mapAssetDepr = new HashMap<>();
            if (dataAssetDepr.size() > 0) {
                Set<Integer> lstMonth = dataAssetDepr.stream().map(el -> Integer.parseInt(el.get(PERIOD_KEY).toString())).collect(Collectors.toSet());
                Integer maxMonth = Collections.max(lstMonth);
                dataAssetDepr.forEach(el -> {
                    if (el.get(PERIOD_KEY) != null ?
                            Integer.parseInt(el.get(PERIOD_KEY).toString()) == maxMonth : false) {
                        BigDecimal accumulatedDepr = BigDecimal.valueOf(Double.valueOf(String.valueOf(el.getOrDefault(accumulated_depr_KEY, "0"))));
                        mapAssetDepr.put(Long.parseLong(el.get(ASSET_ID_KEY).toString()), accumulatedDepr);
                    }
                });
            }

            for (ReportAssetDTO el : result) {
                BigDecimal accumulatedDepr =  BigDecimal.ZERO;
                BigDecimal currValue = el.getCurrentValue() != null ? el.getCurrentValue() : BigDecimal.ZERO;
                BigDecimal residualValue = currValue.subtract(accumulatedDepr);
                el.setCurrentValue(currValue);
                el.setAccDepreciation(accumulatedDepr);
                el.setResidualValue(residualValue);
                if (mapAssetDepr.get(el.getId()) != null) {
                    accumulatedDepr = mapAssetDepr.get(el.getId());
                    residualValue = currValue.subtract(accumulatedDepr);
                    el.setAccDepreciation(accumulatedDepr);
                    el.setResidualValue(residualValue);
                }
            }
        }
        return result;
    }

    public static int getYear(Date date) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(date);
        cal.get(Calendar.YEAR);
        return cal.get(Calendar.YEAR);
    }
}
