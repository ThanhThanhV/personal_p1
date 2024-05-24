package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.FaTransDetailsDTO;
import com.xdp.erp.accounting.dto.FaTransHeaderDTO;
import com.xdp.erp.accounting.dto.Report.ReportAssetDTO;
import com.xdp.erp.accounting.dto.Report.ReportFaTransDTO;
import com.xdp.erp.accounting.dto.Report.ReportFiscalYearAssetDepr;
import com.xdp.erp.accounting.model.AssetDeprDetail;
import com.xdp.erp.accounting.model.AssetDeprHeader;
import com.xdp.erp.accounting.model.FaTransDetails;
import com.xdp.erp.accounting.model.FaTransHeader;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.ReportAssetDeprReq;
import com.xdp.erp.md.share.dto.AssetDTO;
import com.xdp.erp.md.share.dto.FiscalYearDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
//import com.xdp.lib.utils.Constants;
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
    private final AssetDeprHeaderRepo assetDeprHeaderRepo;
    private final AssetDeprDetailRepo assetDeprDetailRepo;
    private final FaTransHeaderRepo faTransHeaderRepo;
    private final FaTransDetailsRepo faTransDetailsRepo;
    private final ErpMdModuleService erpMdModuleService;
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

    public ReportAssetDeprService(ErpMdModuleService mdService, AssetAccountingRepo assetAccountingRepo, AssetDeprHistoryRepo assetDeprHistoryRepo, AssetDeprDetailRepo assetDeprDetailRepo, FaTransHeaderRepo faTransHeaderRepo, FaTransDetailsRepo faTransDetailsRepo, AssetDeprHeaderRepo assetDeprHeaderRepo, ErpMdModuleService erpMdModuleService) {
        this.mdService = mdService;
        this.assetAccountingRepo = assetAccountingRepo;
        this.assetDeprHistoryRepo = assetDeprHistoryRepo;
        this.assetDeprDetailRepo = assetDeprDetailRepo;
        this.faTransHeaderRepo = faTransHeaderRepo;
        this.faTransDetailsRepo = faTransDetailsRepo;
        this.assetDeprHeaderRepo = assetDeprHeaderRepo;
        this.erpMdModuleService = erpMdModuleService;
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
        for (ReportAssetDTO item : result) {
            BigDecimal sum = item.getAccumulatedDepr();
            var detail = details.stream().filter(o -> o.getAssetId().equals(item.getId())).collect(Collectors.toList());
            for (AssetDeprDetail dt : detail) {
                sum = sum.add(dt.getDeprAmount());
            }
            item.setAccumulatedDepr(sum);
            item.setRemainAmount(item.getCurrentValue().subtract(sum));
        }
        return new PageImpl<>(result, pageable, dataAsset.getTotalElements());
    }

    public ReportFaTransDTO getReportFaTransByAssetIdAndCreateDate(Long cid, String uid, ReportAssetDeprReq req) {
        Long assetId = req.getAssetId();
        Integer funcType = req.getFuncType();
        Date createDate = req.getCreateDate();
        ReportFaTransDTO result = new ReportFaTransDTO();
        List<FaTransHeader> faHeaders = new ArrayList<>();
        if (funcType != 0) {
            faHeaders = faTransHeaderRepo.findByCompanyIdAndAssetIdAndFuncTypeAndCreateDateAndStatus(cid, assetId, funcType, createDate, Constants.ENTITY_ACTIVE);
        } else {
            faHeaders = faTransHeaderRepo.findByCompanyIdAndAssetIdAndCreateDateAndStatus(cid, assetId, createDate, Constants.ENTITY_ACTIVE);
        }

        var dto = faHeaders.stream().map(o -> o.toDTO()).collect(Collectors.toList());

        List<FaTransDetails> faDetails = new ArrayList<>();
        if (faHeaders.size() > 0) {
            faDetails = faTransDetailsRepo.findAllByCompanyIdAndFaTransHeaderIdInAndRecordTypeAndIsAutoAndStatus(cid, faHeaders.stream().map(o -> o.getId()).collect(Collectors.toList()), Constants.TRANSACTION_RECORD_TYPE_DEBIT, true, Constants.ENTITY_ACTIVE);
        }
        for (FaTransHeaderDTO item : dto) {
            var details = faDetails.stream().filter(o -> o.getFaTransHeaderId().equals(item.getId())).collect(Collectors.toList());
            BigDecimal debit = BigDecimal.ZERO;
            for (FaTransDetails dt : details) {
                debit = debit.add(dt.getLocalAmount());
            }
            item.setDebitAmount(debit);
        }
        result.setFaTransHeaders(dto);
        var deprDetails = assetDeprDetailRepo.findByCompanyIdAndAssetIdAndStatus(cid, assetId, Constants.ENTITY_ACTIVE);
        List<Long> deprHeaderIds = new ArrayList<>();
        for (AssetDeprDetail item : deprDetails) {
            if (!deprHeaderIds.contains(item.getAssetDeprHeaderId())) {
                deprHeaderIds.add(item.getAssetDeprHeaderId());
            }
        }
        List<AssetDeprHeader> headers = new ArrayList<>();
        if (deprHeaderIds.size() > 0) {
            headers = assetDeprHeaderRepo.findByCompanyIdAndIdInAndStatus(cid, deprHeaderIds, Constants.ENTITY_ACTIVE);
        }
        List<Long> fiscalYearIds = new ArrayList<>();
        for (AssetDeprHeader item : headers) {
            if (!fiscalYearIds.contains(item.getFiscalYearId())) {
                fiscalYearIds.add(item.getFiscalYearId());
            }
        }
        List<FiscalYearDTO> fiscalYears = new ArrayList<>();
        if (fiscalYearIds.size() > 0) {
            fiscalYears = erpMdModuleService.listFiscalYearByIds(cid, uid, fiscalYearIds);
        }
        List<ReportFiscalYearAssetDepr> reportFiscalYearAssetDepr = new ArrayList<>();
        for (FiscalYearDTO item : fiscalYears) {
            ReportFiscalYearAssetDepr rp = new ReportFiscalYearAssetDepr();
            var headerIds = headers.stream().filter(o -> o.getFiscalYearId().equals(item.getId())).map(o -> o.getId()).collect(Collectors.toList());
            var _deprDetails = deprDetails.stream().filter(o -> headerIds.contains(o.getAssetDeprHeaderId())).collect(Collectors.toList());
            rp.setFiscalYearId(item.getId());
            rp.setFiscalYearName(item.getFiscalYear());
            BigDecimal deprAmount = BigDecimal.ZERO;
            for (AssetDeprDetail x : _deprDetails) {
                deprAmount = deprAmount.add(x.getDeprAmount());
            }
            rp.setDeprAmount(deprAmount);
            reportFiscalYearAssetDepr.add(rp);
        }
        result.setFiscalYearAssetDepr(reportFiscalYearAssetDepr);
        return result;
    }

    public ReportFaTransDTO getReportFaTransByAssetId(Long cid, String uid, Long assetId, Integer funcType) {
        ReportFaTransDTO result = new ReportFaTransDTO();
        List<FaTransHeader> faHeaders = new ArrayList<>();
        if (funcType != 0) {
            faHeaders = faTransHeaderRepo.findByCompanyIdAndAssetIdAndFuncTypeAndStatus(cid, assetId, funcType, Constants.ENTITY_ACTIVE);
        } else {
            faHeaders = faTransHeaderRepo.findByCompanyIdAndAssetIdAndStatus(cid, assetId, Constants.ENTITY_ACTIVE);
        }

        var dto = faHeaders.stream().map(o -> o.toDTO()).collect(Collectors.toList());

        List<FaTransDetails> faDetails = new ArrayList<>();
        if (faHeaders.size() > 0) {
            faDetails = faTransDetailsRepo.findAllByCompanyIdAndFaTransHeaderIdInAndRecordTypeAndIsAutoAndStatus(cid, faHeaders.stream().map(o -> o.getId()).collect(Collectors.toList()), Constants.TRANSACTION_RECORD_TYPE_DEBIT, true, Constants.ENTITY_ACTIVE);
        }
        for (FaTransHeaderDTO item : dto) {
            var details = faDetails.stream().filter(o -> o.getFaTransHeaderId().equals(item.getId())).collect(Collectors.toList());
            BigDecimal debit = BigDecimal.ZERO;
            for (FaTransDetails dt : details) {
                debit = debit.add(dt.getLocalAmount());
            }
            item.setDebitAmount(debit);
        }
        result.setFaTransHeaders(dto);
        var deprDetails = assetDeprDetailRepo.findByCompanyIdAndAssetIdAndStatus(cid, assetId, Constants.ENTITY_ACTIVE);
        List<Long> deprHeaderIds = new ArrayList<>();
        for (AssetDeprDetail item : deprDetails) {
            if (!deprHeaderIds.contains(item.getAssetDeprHeaderId())) {
                deprHeaderIds.add(item.getAssetDeprHeaderId());
            }
        }
        List<AssetDeprHeader> headers = new ArrayList<>();
        if (deprHeaderIds.size() > 0) {
            headers = assetDeprHeaderRepo.findByCompanyIdAndIdInAndStatus(cid, deprHeaderIds, Constants.ENTITY_ACTIVE);
        }
        List<Long> fiscalYearIds = new ArrayList<>();
        for (AssetDeprHeader item : headers) {
            if (!fiscalYearIds.contains(item.getFiscalYearId())) {
                fiscalYearIds.add(item.getFiscalYearId());
            }
        }
        List<FiscalYearDTO> fiscalYears = new ArrayList<>();
        if (fiscalYearIds.size() > 0) {
            fiscalYears = erpMdModuleService.listFiscalYearByIds(cid, uid, fiscalYearIds);
        }
        List<ReportFiscalYearAssetDepr> reportFiscalYearAssetDepr = new ArrayList<>();
        for (FiscalYearDTO item : fiscalYears) {
            ReportFiscalYearAssetDepr rp = new ReportFiscalYearAssetDepr();
            var headerIds = headers.stream().filter(o -> o.getFiscalYearId().equals(item.getId())).map(o -> o.getId()).collect(Collectors.toList());
            var _deprDetails = deprDetails.stream().filter(o -> headerIds.contains(o.getAssetDeprHeaderId())).collect(Collectors.toList());
            rp.setFiscalYearId(item.getId());
            rp.setFiscalYearName(item.getFiscalYear());
            BigDecimal deprAmount = BigDecimal.ZERO;
            for (AssetDeprDetail x : _deprDetails) {
                deprAmount = deprAmount.add(x.getDeprAmount());
            }
            rp.setDeprAmount(deprAmount);
            reportFiscalYearAssetDepr.add(rp);
        }
        result.setFiscalYearAssetDepr(reportFiscalYearAssetDepr);
        return result;
    }

    public ReportFaTransDTO getReportFaTransByAssetIdAndFuncTypes(Long cid, String uid, Long assetId, Map<String, Object> req) {
        ReportFaTransDTO result = new ReportFaTransDTO();
        List<Integer> funcTypes = new LinkedList<>();
        AssetDTO assetDTO = mdService.getAssetById(cid, uid, assetId);
        if (assetDTO.getId() == null) throw new BusinessException("asset_id_is_null");
        if (req.get("funcTypes") != null) {
            try {
                funcTypes.addAll((List<Integer>) req.get("funcTypes"));
            } catch (Exception ex) {
                funcTypes.add(-1);
            }
        } else funcTypes.add(-1);
        List<Long> faHeaderIds = new ArrayList<>();
        List<FaTransHeaderDTO> listFaDTO = faTransHeaderRepo.findByCompanyIdAndAssetIdAndInFuncTypesAndStatus(cid, assetId, funcTypes, Constants.ENTITY_ACTIVE).stream().map(f -> {
            faHeaderIds.add(f.getId());
            return f.toDTO();
        }).collect(Collectors.toList());
        Map<Long, BigDecimal> mapFaDetails = faTransDetailsRepo.getDetailsForReportFaTrans(cid, faHeaderIds, assetDTO.getValueAccount()).stream().collect(Collectors.toMap(o -> o.getFaTransHeaderId(), o -> o.getLocalAmount()));

        BigDecimal total = BigDecimal.ZERO;
        for (FaTransHeaderDTO item : listFaDTO) {
            BigDecimal detailValue = mapFaDetails.get(item.getId());
            if (detailValue == null) detailValue = BigDecimal.ZERO;
            total = total.add(detailValue);
            item.setDebitAmount(total);
        }
        result.setFaTransHeaders(listFaDTO);
//        var deprDetails = assetDeprDetailRepo.findByCompanyIdAndAssetIdAndStatus(cid, assetId, Constants.ENTITY_ACTIVE);
//        List<Long> deprHeaderIds = new ArrayList<>();
//        for (AssetDeprDetail item : deprDetails) {
//            if (!deprHeaderIds.contains(item.getAssetDeprHeaderId())) {
//                deprHeaderIds.add(item.getAssetDeprHeaderId());
//            }
//        }
//        List<AssetDeprHeader> headers = new ArrayList<>();
//        if (deprHeaderIds.size() > 0) {
//            headers = assetDeprHeaderRepo.findByCompanyIdAndIdInAndStatus(cid, deprHeaderIds, Constants.ENTITY_ACTIVE);
//        }
//        List<Long> fiscalYearIds = new ArrayList<>();
//        for (AssetDeprHeader item : headers) {
//            if (!fiscalYearIds.contains(item.getFiscalYearId())) {
//                fiscalYearIds.add(item.getFiscalYearId());
//            }
//        }
//        List<FiscalYearDTO> fiscalYears = new ArrayList<>();
//        if (fiscalYearIds.size() > 0) {
//            fiscalYears = erpMdModuleService.listFiscalYearByIds(cid, uid, fiscalYearIds);
//        }
//        List<ReportFiscalYearAssetDepr> reportFiscalYearAssetDepr = new ArrayList<>();
//        for (FiscalYearDTO item : fiscalYears) {
//            ReportFiscalYearAssetDepr rp = new ReportFiscalYearAssetDepr();
//            var headerIds = headers.stream().filter(o -> o.getFiscalYearId().equals(item.getId())).map(o -> o.getId()).collect(Collectors.toList());
//            var _deprDetails = deprDetails.stream().filter(o -> headerIds.contains(o.getAssetDeprHeaderId())).collect(Collectors.toList());
//            rp.setFiscalYearId(item.getId());
//            rp.setFiscalYearName(item.getFiscalYear());
//            BigDecimal deprAmount = BigDecimal.ZERO;
//            for (AssetDeprDetail x : _deprDetails) {
//                deprAmount = deprAmount.add(x.getDeprAmount());
//            }
//            rp.setDeprAmount(deprAmount);
//            reportFiscalYearAssetDepr.add(rp);
//        }
        List<Map<String, Object>> listDeprYear = assetDeprDetailRepo.getSumDeprForYearByAssetId(cid, assetId);
        BigDecimal totalDepr = BigDecimal.ZERO;
        List<ReportFiscalYearAssetDepr> listReportFiscalYearAssetDepr = new ArrayList<>();
        for (Map<String, Object> deprYear : listDeprYear) {
            ReportFiscalYearAssetDepr rp = new ReportFiscalYearAssetDepr();
            rp.setFiscalYearName(deprYear.get("year").toString());
            totalDepr = totalDepr.add((BigDecimal) deprYear.get("total"));
            rp.setDeprAmount(totalDepr);
            listReportFiscalYearAssetDepr.add(rp);
        }
        result.setFiscalYearAssetDepr(listReportFiscalYearAssetDepr);
        return result;
    }


    public static int getYear(Date date) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(date);
        cal.get(Calendar.YEAR);
        return cal.get(Calendar.YEAR);
    }
}
