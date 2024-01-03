package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.Report.ReportAssetDTO;
import com.xdp.erp.accounting.model.AssetDeprDetail;
import com.xdp.erp.accounting.repo.AssetAccountingRepo;
import com.xdp.erp.accounting.repo.AssetDeprDetailRepo;
import com.xdp.erp.accounting.repo.AssetDeprHistoryRepo;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.MapUtils;
import com.xdp.lib.utils.MapperUtils;
import io.vertx.core.json.JsonObject;
import org.apache.commons.lang.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReportAssetDeprService {
    private final ErpMdModuleService mdService;
    private final AssetAccountingRepo assetAccountingRepo;
    private final AssetDeprHistoryRepo assetDeprHistoryRepo;
    private final AssetDeprDetailRepo assetDeprDetailRepo;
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

    public ReportAssetDeprService(ErpMdModuleService mdService, AssetAccountingRepo assetAccountingRepo, AssetDeprHistoryRepo assetDeprHistoryRepo, AssetDeprDetailRepo assetDeprDetailRepo) {
        this.mdService = mdService;
        this.assetAccountingRepo = assetAccountingRepo;
        this.assetDeprHistoryRepo = assetDeprHistoryRepo;
        this.assetDeprDetailRepo = assetDeprDetailRepo;
    }

    public Page<ReportAssetDTO> getReportAsset(Long cid, String uid, String search, String strbranchIds, String strorganizationIds, String strgroupIds, String strassetStatus, String strassetTypes, Pageable pageable) {

        List<Long> branchIds = new ArrayList<>();
        List<Long> organizationIds = new ArrayList<>();
        List<Long> groupIds = new ArrayList<>();
        List<Integer> assetStatus = new ArrayList<>();
        List<Integer> assetTypes = new ArrayList<>();
        if (!strbranchIds.equals("")) {
            for (String x : strbranchIds.split(",")) {
                branchIds.add(Long.parseLong(x));
            }
        }
        if (!strorganizationIds.equals("")) {
            for (String x : strorganizationIds.split(",")) {
                organizationIds.add(Long.parseLong(x));
            }
        }
        if (!strgroupIds.equals("")) {
            for (String x : strgroupIds.split(",")) {
                groupIds.add(Long.parseLong(x));
            }
        }
        if (!strassetStatus.equals("")) {
            for (String x : strassetStatus.split(",")) {
                assetStatus.add(Integer.parseInt(x));
            }
        }
        if (!strassetTypes.equals("")) {
            for (String x : strassetTypes.split(",")) {
                assetTypes.add(Integer.parseInt(x));
            }
        }
        List<Long> orgIds = new ArrayList<>();
        List<Long> selectOrgIds = new ArrayList<>();
        if (organizationIds.size() > 0) {
            selectOrgIds.addAll(organizationIds);
        } else if (branchIds.size() > 0) {
            List<Map<String, Object>> listOrg = mdService.getOrgByParents(cid, uid, branchIds);

            if (listOrg != null || !listOrg.isEmpty()) {
                orgIds = listOrg.stream().map(el -> Long.parseLong(el.get(ID_KEY).toString())).collect(Collectors.toList());
            }
            if (!orgIds.isEmpty() && organizationIds.isEmpty()) {
                selectOrgIds.addAll(orgIds);
            }
        }

        if (groupIds.size() == 0) {
            groupIds.add(0L);
        }
        if (assetStatus.size() == 0) {
            assetStatus.add(0);
        }
        if (assetTypes.size() == 0) {
            assetTypes.add(0);
        }
        if (branchIds.size() == 0 && selectOrgIds.size() == 0) {
            selectOrgIds.add(0L);
        }
        var dataAsset = assetAccountingRepo.getDataAsset(cid, StringUtils.lowerCase(search), groupIds, selectOrgIds, assetStatus, assetTypes, pageable);
        var result = ReportAssetDTO.parseResultReportAssetDTO(dataAsset.getContent());
        List<Long> ids = result.stream().map(o -> o.getId()).collect(Collectors.toList());
        var details = assetDeprDetailRepo.findByCompanyIdAndAssetIdInAndStatus(cid, ids, Constants.ENTITY_ACTIVE);
        for(ReportAssetDTO item: result) {
            BigDecimal sum = item.getAccumulatedDepr();
            var detail = details.stream().filter(o -> o.getAssetId().equals(item.getId())).collect(Collectors.toList());
            for (AssetDeprDetail dt: detail) {
                sum = sum.add(dt.getDeprAmount());
            }
            item.setAccumulatedDepr(sum);
            item.setRemainAmount(item.getCurrentValue().subtract(sum));
        }
        return new PageImpl <>(result, pageable, dataAsset.getTotalElements());
    }

    public static int getYear(Date date) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(date);
        cal.get(Calendar.YEAR);
        return cal.get(Calendar.YEAR);
    }
}
