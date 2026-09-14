package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.AssetAccountingDTO;
import com.xdp.erp.accounting.dto.AssetDeprDetailDTO;
import com.xdp.erp.accounting.share.dto.OrganizationDTO;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.md.sdk.dto.UnitDTO;import com.xdp.erp.accounting.dto.Report.ReportAssetDeprDetailDTO;
import com.xdp.erp.accounting.model.AssetAccounting;
import com.xdp.erp.accounting.model.AssetDeprDetail;
import com.xdp.erp.accounting.model.AssetDeprHeader;
import com.xdp.erp.accounting.model.AssetDeprHistory;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.repo.AssetAccountingRepo;
import com.xdp.erp.accounting.repo.AssetDeprDetailRepo;
import com.xdp.erp.accounting.repo.AssetDeprHeaderRepo;
import com.xdp.erp.accounting.repo.AssetDeprHistoryRepo;
import com.xdp.erp.accounting.request.ToolAllocationReportRequest;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.ENumberUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;


import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.md.sdk.dto.erp.*;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*; 
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;


@Service
@Transactional
public class AssetAccountingService {

    private final AssetAccountingRepo repo;

    private final AssetDeprDetailRepo assetDeprDetailRepo;

    private final AssetDeprHeaderRepo assetDeprHeaderRepo;

    private final ErpMdModuleService erpMdModuleService;
    private final AccountConfigService accountConfigService;

    private final AssetDeprHistoryRepo assetDeprHistoryRepo;

    private final ImportTransactionAPService importTransactionAPService;

    public AssetAccountingService(AssetAccountingRepo repo, ErpMdModuleService erpMdModuleService, AssetDeprDetailRepo assetDeprDetailRepo, AssetDeprHeaderRepo assetDeprHeaderRepo, AssetDeprHistoryRepo assetDeprHistoryRepo, ImportTransactionAPService importTransactionAPService, AccountConfigService accountConfigService) {
        this.repo = repo;
        this.erpMdModuleService = erpMdModuleService;
        this.assetDeprDetailRepo = assetDeprDetailRepo;
        this.assetDeprHeaderRepo = assetDeprHeaderRepo;
        this.assetDeprHistoryRepo = assetDeprHistoryRepo;
        this.importTransactionAPService = importTransactionAPService;
        this.accountConfigService = accountConfigService;
    }

    public AssetAccountingDTO getAssetByIdAndPeriod(Long cid, String uid, Long assetId, Long periodId) {
        var asset = repo.findByCompanyIdAndAssetId(cid, assetId);
        if (!asset.isEmpty()) {
//            var assetDeprHistories = assetDeprHistoryRepo.findByCompanyIdAndAssetIdAndPeriodIdAndStatus(cid, assetId, periodId ,Constants.ENTITY_ACTIVE);
//            BigDecimal accumulatedDepr = BigDecimal.ZERO;
//            for (AssetDeprHistory dt: assetDeprHistories) {
//                accumulatedDepr = accumulatedDepr.add(dt.getAccumulatedDepr());
//            }
//            var dto = asset.get().toDTO();
//            accumulatedDepr.add(dto.getAccumulatedDepr());
//            dto.setAccumulatedDepr(accumulatedDepr);
//            return dto;
            var assetDeprDetails = assetDeprDetailRepo.getAllByCompanyIdInPeriodId(cid, assetId, periodId);
            BigDecimal accumulatedDepr = BigDecimal.ZERO;
            for (AssetDeprDetail dt : assetDeprDetails) {
                accumulatedDepr = accumulatedDepr.add(dt.getDeprAmount());
            }
            var dto = asset.get().toDTO();
            accumulatedDepr.add(dto.getAccumulatedDepr());
            dto.setAccumulatedDepr(accumulatedDepr);
            return dto;
        }
        return null;
    }

    public AssetAccountingDTO getAsset(Long cid, String uid, Long assetId) {
        var asset = repo.findByCompanyIdAndAssetId(cid, assetId);
        if (asset.isPresent()) {
            var assetDeprDetails = assetDeprDetailRepo.getAllById(cid, assetId);
            BigDecimal accumulatedDepr = BigDecimal.ZERO;
            for (AssetDeprDetail dt : assetDeprDetails) {
                accumulatedDepr = accumulatedDepr.add(
                        Optional.ofNullable(dt.getDeprAmount())
                        .orElse(BigDecimal.ZERO)
                );
            }
            var dto = asset.get().toDTO();
            accumulatedDepr.add(
                    Optional.ofNullable(dto.getAccumulatedDepr())
                    .orElse(BigDecimal.ZERO)
            );
            dto.setAccumulatedDepr(
                    Optional.ofNullable(dto.getAccumulatedDepr())
                            .orElse(BigDecimal.ZERO)
                    .add(accumulatedDepr));
            return dto;
        }
        return null;
    }

    public Page<AssetAccountingDTO> getPage(Long cid, String uid, List<Integer> assetStatus, List<Long> assetIds, Instant startDeprDateFrom, Instant startDeprDateTo, Pageable pageable) {
        List<Integer> assetStatusToQuery = (assetStatus == null || assetStatus.isEmpty()) ? List.of(0) : assetStatus;
        List<Long> assetIdsToQuery = (assetIds == null || assetIds.isEmpty()) ? List.of(0L) : assetIds;
        Page<AssetAccounting> page = repo.search(cid, Constants.ENTITY_ACTIVE, assetStatusToQuery, assetIdsToQuery, startDeprDateFrom, startDeprDateTo, pageable);
        return page.map(a -> a.toDTO());
    }

    public AssetAccountingDTO getById(Long cid, String uid, Long id) {
        AssetAccounting obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        return obj.toDTO();
    }

    public AssetAccountingDTO create(Long cid, String uid, AssetAccountingDTO request) {
        if (request.getAssetId() == null) {
            throw new BusinessException(Constants.ValidationCode.asset_id_is_required);
        }
        repo.findByCompanyIdAndAssetId(cid, request.getAssetId()).ifPresent(o -> {
            throw new BusinessException(Constants.ValidationCode.asset_accounting_already_existed);
        });
        AssetAccounting obj = AssetAccounting.of(cid, uid, request);
        obj.setId(null);
        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj = repo.save(obj);
        return obj.toDTO();
    }

    public AssetAccountingDTO update(Long cid, String uid, Long id, AssetAccountingDTO request) {
        AssetAccounting obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        MapperUtils.copyWithoutAudit(request, obj);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj.setCompanyId(cid);
        obj = repo.save(obj);
        return obj.toDTO();
    }

    public AssetAccountingDTO markDelete(Long cid, String uid, Long id) {
        AssetAccounting obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);
        return obj.toDTO();
    }

    public List<AssetDeprDetailDTO> getAssetByStatus(Long cid, String uid, String assetStatus, Integer assetType, Long sobId, Boolean depSituation, Instant toStartDeprDate, Long periodId) {
        List<Integer> _assetStatus = new ArrayList<>();
        var _assetStatusArray = assetStatus.split(",");

        for (String x : _assetStatusArray) {
            _assetStatus.add(Integer.parseInt(x));
        }

        if (_assetStatus.isEmpty()) {
            _assetStatus.add(Constants.ASSET_STATUS.in_use.v());
            _assetStatus.add(Constants.ASSET_STATUS.not_use.v());
            _assetStatus.add(Constants.ASSET_STATUS.retired.v());
        }
        var assetAccountings = repo.findByCompanyIdAndAssetStatusInAndStatus(cid, _assetStatus, Constants.ENTITY_ACTIVE);
        List<Long> ids = new ArrayList<>();
        if (toStartDeprDate != null) {
            Instant nextDay = toStartDeprDate.plus(
                    1,
                    ChronoUnit.DAYS
            );
            ids = assetAccountings.stream()
                    .filter(o ->
                            o.getStartDeprDate() != null
                                    && o.getStartDeprDate().isBefore(nextDay)
                    )
                    .map(o -> o.getAssetId())
                    .collect(Collectors.toList());

        } else {
            ids = assetAccountings.stream()
                    .map(o -> o.getAssetId())
                    .collect(Collectors.toList());
        }

        if (!ids.isEmpty()) {
            var assets = erpMdModuleService.listAssetByIds(cid, uid, ids);

            if (periodId != null) {
                var listIdAssets = assetDeprDetailRepo.getByCompanyIdInPeriodId(cid, periodId, Constants.CANCEL_STATUS_NORMAL);
                Set<Long> assetIds = listIdAssets.stream().map(AssetDeprDetail::getAssetId).collect(Collectors.toSet());
                assets = assets.stream().filter(o -> !assetIds.contains(o.getId())).collect(Collectors.toList());
            }

            var assetDeprDetails = assetDeprDetailRepo.findByCompanyIdAndAssetIdInAndStatus(cid, ids, Constants.ENTITY_ACTIVE);
            List<Long> headerIds = new ArrayList<>();
            for (AssetDeprDetail dt : assetDeprDetails) {
                if (!headerIds.contains(dt.getAssetDeprHeaderId())) {
                    headerIds.add(dt.getAssetDeprHeaderId());
                }
            }
            List<AssetDeprHeader> assetDeprHeaders = new ArrayList<>();
            if (!headerIds.isEmpty()) {
                assetDeprHeaders = assetDeprHeaderRepo.findByCompanyIdAndIdInAndStatus(cid, headerIds, Constants.ENTITY_ACTIVE);
            }
            List<Long> periodIds = new ArrayList<>();
            for (AssetDeprHeader hd : assetDeprHeaders) {
                if (hd.getPeriodId() != null && !periodIds.contains(hd.getPeriodId())) {
                    periodIds.add(hd.getPeriodId());
                }
            }
            List<PeriodDTO> periods = new ArrayList<>();
            if (!periodIds.isEmpty()) {
                periods = erpMdModuleService.listPeriodByIds(cid, uid, periodIds);
            }

            if (assets != null && !assets.isEmpty()
                    && (assetType != null || depSituation != null || sobId != null || toStartDeprDate != null)) {

                assets = assets.stream()
                        .filter(Objects::nonNull)
                        .filter(o ->
                                    (assetType == null || assetType == o.getAssetType())
                                        && (
                                        (toStartDeprDate != null
                                                && o.getStartDepreciationDate() != null
                                                && (
                                                toStartDeprDate.isBefore(o.getStartDepreciationDate())
                                                        || (
                                                        o.getEndDepreciationDate() != null
                                                                && toStartDeprDate.isAfter(o.getEndDepreciationDate())
                                                )
                                        )
                                        )
                                                ||
                                                (o.getStartDepreciationDate() == null
                                                        && depSituation != null
                                                        && depSituation == o.getDeprSituation())
                                )
                                        && (sobId == null || sobId.equals(o.getSobId()))
                        )
                        .collect(Collectors.toList());
            }

            List<Long> unitIds = new ArrayList<>();
            for (AssetDTO asset : assets) {
                if (asset.getUnitId() != null && !unitIds.contains(asset.getUnitId())) {
                    unitIds.add(asset.getUnitId());
                }
            }
            List<UnitDTO> mapUnits = new ArrayList<>();
            if (!unitIds.isEmpty()) {
                mapUnits = erpMdModuleService.listUnitByIds(cid, uid, unitIds);
            }

            List<AssetDeprDetailDTO> list = new ArrayList<>();
            Set<Long> accountIds = new HashSet<Long>();
            List<ErpAccountDTO> mapAccounts = new ArrayList<>();
            List<Long> segmentValueIds = new ArrayList<>();
            List<SegmentValueDTO> mapSegmentValues = new ArrayList<>();
            for (AssetDTO asset : assets) {
                var assetDeprDetail = assetDeprDetails.stream().filter(o -> o.getAssetId().equals(asset.getId())).collect(Collectors.toList());
                AssetDeprDetailDTO item =  MapperUtils.map(asset, AssetDeprDetailDTO.class);
                item.setAssetId(asset.getId());
                item.setStartDepreciationDate(asset.getStartDepreciationDate());
                item.setEndDepreciationDate(asset.getEndDepreciationDate());
                item.setId(null);
//                item.setAssetCode(asset.getAssetCode());
//                item.setAssetName(asset.getAssetName());
//                item.setAssetType(asset.getAssetType());
//                item.setOrganizationId(asset.getOrganizationId());
//                item.setQuantity(asset.getQuantity());
                item.setSegmentValueId(asset.getSegment01() != null ? asset.getSegment01() : asset.getSegment02() != null ? asset.getSegment02() : asset.getSegment03() != null ? asset.getSegment03() : asset.getSegment04() != null ? asset.getSegment04() : asset.getSegment05() != null ? asset.getSegment05() : asset.getSegment06() != null ? asset.getSegment06() : asset.getSegment07());
//                item.setUnitId(asset.getUnitId());
//                item.setUsefulLife(asset.getUsefulLife());
//                item.setValueAccount(asset.getValueAccount());
//                item.setDeprAccount(asset.getDeprAccount());
//                item.setExpenseAccount(asset.getExpenseAccount());
//                item.setAssetGroupId(asset.getAssetGroupId());
//                item.setInchargeUserId(asset.getInchargeUserId());
//                item.setState(asset.getState());
//                item.setStatus(asset.getStatus());

                if (asset.getValueAccount() != null) {
                    accountIds.add(asset.getValueAccount());
                }
                if (asset.getDeprAccount() != null) {
                    accountIds.add(asset.getDeprAccount());
                }
                if (asset.getExpenseAccount() != null) {
                    accountIds.add(asset.getExpenseAccount());
                }
                if (item.getSegmentValueId() != null && !segmentValueIds.contains(item.getSegmentValueId())) {
                    segmentValueIds.add(item.getSegmentValueId());
                }

                BigDecimal total = BigDecimal.ZERO;
                for (AssetDeprDetail dt : assetDeprDetail) {
                    total = total.add(dt.getDeprAmount());
                }

                var maxdepr = assetDeprDetail.stream().max(Comparator.comparing(AssetDeprDetail::getSequence)).orElse(null);
                if (maxdepr != null) {
                    var assetDeprHeader = assetDeprHeaders.stream().filter(o -> o.getId().equals(maxdepr.getAssetDeprHeaderId())).findFirst().orElse(null);

                    if (assetDeprHeader != null) {
                        var period = periods.stream().filter(o -> o.getId().equals(assetDeprHeader.getPeriodId())).findFirst().orElse(null);
                        if (period != null) {
                            item.setPeriodStartDate(period.getStartDate());
                        }
                    }
                }

                var unit = mapUnits.stream().filter(o -> o.getId().equals(item.getUnitId())).findFirst().orElse(null);
                if (unit != null) {
                    item.setUnitName(unit.getName());
                }

                var assetAccounting = assetAccountings.stream().filter(o -> o.getAssetId().equals(item.getAssetId())).findFirst().orElse(null);
                if (assetAccounting != null) {
                    item.setCurrentValue(assetAccounting.getCurrentValue());
                    item.setStartDeprDate(assetAccounting.getStartDeprDate());
                    item.setExpiredUl(assetAccounting.getExpiredUl());
                    if (assetAccounting.getAccumulatedDepr() != null) {
                        total = total.add(assetAccounting.getAccumulatedDepr());
                    }
                }
                item.setAccumulatedDepr(total);

                list.add(item);
            }
            if (!accountIds.isEmpty()) {
                mapAccounts = erpMdModuleService.listAccountByIds(cid, uid, accountIds);
            }
            if (!segmentValueIds.isEmpty()) {
                mapSegmentValues = erpMdModuleService.listSegmentValueByIds(cid, uid, segmentValueIds);
            }
            if (!mapAccounts.isEmpty()) {
                for (AssetDeprDetailDTO item : list) {
                    var valueAccount = mapAccounts.stream().filter(o -> o.getId().equals(item.getValueAccount())).findFirst().orElse(null);
                    if (valueAccount != null) {
                        item.setValueAccountName(valueAccount.getAccountName());
                        item.setValueAccountCode(valueAccount.getAccountCode());
                    }
                    var deprAccount = mapAccounts.stream().filter(o -> o.getId().equals(item.getDeprAccount())).findFirst().orElse(null);
                    if (deprAccount != null) {
                        item.setDeprAccountName(deprAccount.getAccountName());
                        item.setDeprAccountCode(deprAccount.getAccountCode());
                    }
                    var expenseAccount = mapAccounts.stream().filter(o -> o.getId().equals(item.getExpenseAccount())).findFirst().orElse(null);
                    if (expenseAccount != null) {
                        item.setExpenseAccountName(expenseAccount.getAccountName());
                        item.setExpenseAccountCode(expenseAccount.getAccountCode());
                    }
                    var segmentValue = mapSegmentValues.stream().filter(o -> o.getId().equals(item.getSegmentValueId())).findFirst().orElse(null);
                    if (segmentValue != null) {
                        item.setSegmentValueName(segmentValue.getSegmentValueName());
                    }
                }
            }
            return list;
        }
        return new ArrayList<>();
    }

    public List<ReportAssetDeprDetailDTO> getReportDepr(Long cid, String uid, Long sobId, List<Long> periodIds, Integer assetType, List<Integer> assetStatus) {
        var assetAccountings = repo.findByCompanyIdAndStatus(cid, Constants.ENTITY_ACTIVE);
        if (assetStatus != null && assetStatus.size() > 0) {
            assetAccountings = assetAccountings.stream().filter(o -> assetStatus.contains(o.getAssetStatus())).collect(Collectors.toList());
        }
        List<Long> ids = assetAccountings.stream().map(o -> o.getAssetId()).collect(Collectors.toList());

        if (!ids.isEmpty()) {
            var assets = erpMdModuleService.listAssetByIds(cid, uid, ids);

            var assetGroups = erpMdModuleService.getAllAssetGroup(cid, uid);

            var listIdAssets = assetDeprDetailRepo.getByCompanyIdAndPeriodIdIn(cid, periodIds, Constants.CANCEL_STATUS_NORMAL);
            Set<Long> assetIds = listIdAssets.stream().map(AssetDeprDetail::getAssetId).collect(Collectors.toSet());
            assets = assets.stream().filter(o -> !assetIds.contains(o.getId()) && o.getAssetType().equals(assetType)).collect(Collectors.toList());
            ids = assets.stream().map(o -> o.getId()).collect(Collectors.toList());

            var assetDeprDetails = assetDeprDetailRepo.findByCompanyIdAndAssetIdInAndStatus(cid, ids, Constants.ENTITY_ACTIVE);
            List<Long> headerIds = new ArrayList<>();
            for (AssetDeprDetail dt : assetDeprDetails) {
                if (!headerIds.contains(dt.getAssetDeprHeaderId())) {
                    headerIds.add(dt.getAssetDeprHeaderId());
                }
            }
            List<AssetDeprHeader> assetDeprHeaders = new ArrayList<>();
            if (!headerIds.isEmpty()) {
                assetDeprHeaders = assetDeprHeaderRepo.findByCompanyIdAndIdInAndStatus(cid, headerIds, Constants.ENTITY_ACTIVE);
            }

            for (AssetDeprHeader hd : assetDeprHeaders) {
                if (hd.getPeriodId() != null && !periodIds.contains(hd.getPeriodId())) {
                    periodIds.add(hd.getPeriodId());
                }
            }

            if (sobId != null) {
                assets = assets.stream().filter(o -> sobId.equals(o.getSobId())).collect(Collectors.toList());
                ids = assets.stream().map(o -> o.getId()).collect(Collectors.toList());
            }
            var orgIds = assets.stream().map(o -> o.getOrganizationId()).collect(Collectors.toList());
            List<OrganizationDTO> orgs = new ArrayList<>();
            if (!orgIds.isEmpty()) {
                orgs = erpMdModuleService.getOrgByIds(cid, uid, orgIds);
            }
            var inchangeUserIds = assets.stream().map(o -> o.getInchargeUserId()).collect(Collectors.toList());
            List<Map<String, Object>> inchangeUsers = new ArrayList<>();
            List<SalePersonDTO> inchanges = new ArrayList<>();
            if (!inchangeUserIds.isEmpty()) {
                inchanges = erpMdModuleService.getSalePersonByIds(cid, uid, inchangeUserIds);
                var userIds = inchanges.stream().map(o -> o.getSalePersonUserId()).collect(Collectors.toList());
                if (userIds.size() > 0) {
                    inchangeUsers = accountConfigService.getByUserIds(cid, uid, userIds);
                }
            }
            List<Long> unitIds = new ArrayList<>();
            for (AssetDTO asset : assets) {
                if (asset.getUnitId() != null && !unitIds.contains(asset.getUnitId())) {
                    unitIds.add(asset.getUnitId());
                }
            }
            List<UnitDTO> mapUnits = new ArrayList<>();
            if (!unitIds.isEmpty()) {
                mapUnits = erpMdModuleService.listUnitByIds(cid, uid, unitIds);
            }

            var assetDeprHistories = assetDeprHistoryRepo.findByCompanyIdAndAssetIdInAndPeriodIdInAndStatus(cid, ids, periodIds, Constants.ENTITY_ACTIVE);
            List<ReportAssetDeprDetailDTO> list = new ArrayList<>();
            for (AssetDTO asset : assets) {
                var assetGroup = assetGroups.stream().filter(o -> asset.getAssetGroupId() != null && o.getId().equals(asset.getAssetGroupId())).findFirst().orElse(null);
                var org = orgs.stream().filter(o -> o.getId().equals(asset.getOrganizationId())).findFirst().orElse(null);
                var inchange = inchanges.stream().filter(o -> o.getId().equals(asset.getInchargeUserId())).findFirst().orElse(null);


                var item = new ReportAssetDeprDetailDTO();
                item.setAssetId(asset.getId());
                item.setAssetCode(asset.getAssetCode());
                item.setAssetName(asset.getAssetName());
                item.setAssetType(asset.getAssetType());
                item.setOrganizationId(asset.getOrganizationId());
                item.setQuantity(BigDecimal.valueOf(asset.getQuantity()));
//                item.setSegmentValueId(asset.getSegment01() != null ? asset.getSegment01() : asset.getSegment02() != null ? asset.getSegment02() : asset.getSegment03() != null ? asset.getSegment03() : asset.getSegment04() != null ? asset.getSegment04() : asset.getSegment05() != null ? asset.getSegment05() : asset.getSegment06() != null ? asset.getSegment06() : asset.getSegment07());
                item.setUnitId(asset.getUnitId());
                item.setUsefulLife(asset.getUsefulLife());
//                item.setValueAccount(asset.getValueAccount());
//                item.setDeprAccount(asset.getDeprAccount());
//                item.setExpenseAccount(asset.getExpenseAccount());
                item.setAssetGroupId(asset.getAssetGroupId());
                item.setInchargeUserId(asset.getInchargeUserId());
                item.setState(asset.getState());
                item.setStatus(asset.getStatus());

                var unit = mapUnits.stream().filter(o -> o.getId().equals(item.getUnitId())).findFirst().orElse(null);
                if (unit != null) {
                    item.setUnitName(unit.getName());
                }

                item.setAssetGroupName(assetGroup != null ? assetGroup.getGroupName() : null);
                item.setOrganizationName(org != null ? org.getOrganizationName() : null);
                if (inchange != null) {
                    var inchargeUser = inchangeUsers.stream().filter(o -> o.get("id").toString().equals(inchange.getSalePersonUserId())).findFirst().orElse(null);
                    item.setInchargeUserName(inchargeUser != null ? inchargeUser.get("fullName").toString() : null);
                }


                BigDecimal total = BigDecimal.ZERO;

                var _assetDeprHistories = assetDeprHistories.stream().filter(o -> o.getAssetId().equals(asset.getId())).collect(Collectors.toList());
                for (AssetDeprHistory dt : _assetDeprHistories) {
                    total = total.add(dt.getDeprAmount());
                }
                var firstExpriredUl = _assetDeprHistories.stream().min(Comparator.comparing(AssetDeprHistory::getExpiredUl)).orElse(null);

                item.setStartDeprAmount(BigDecimal.ZERO);
                if (firstExpriredUl != null) {
                    var firstDeprs = _assetDeprHistories.stream().filter(o -> o.getExpiredUl().equals(firstExpriredUl.getExpiredUl())).collect(Collectors.toList());
                    if (firstExpriredUl.getExpiredUl() > 1) {
                        BigDecimal deprTotal = BigDecimal.ZERO;
                        var maxEdit = firstDeprs.stream().max(Comparator.comparing(AssetDeprHistory::getModifiedDate)).orElse(null);
                        for (AssetDeprHistory hs : firstDeprs) {
                            deprTotal.add(hs.getDeprAmount());
                        }
                        item.setStartDeprAmount(maxEdit.getAccumulatedDepr().subtract(deprTotal));
                    }
                }
                item.setDeprAmount(total);

                var assetAccounting = assetAccountings.stream().filter(o -> o.getAssetId().equals(item.getAssetId())).findFirst().orElse(null);
                if (assetAccounting != null) {
                    item.setCurrentValue(assetAccounting.getCurrentValue());
                    item.setStartDeprDate(assetAccounting.getStartDeprDate());
                    item.setExpiredUl(assetAccounting.getExpiredUl());
                    item.setAssetStatus(assetAccounting.getAssetStatus());
                }
                var lastExpriredUl = _assetDeprHistories.stream().max(Comparator.comparing(AssetDeprHistory::getExpiredUl)).orElse(null);

                item.setAccumulatedDepr(BigDecimal.ZERO);
                if (lastExpriredUl != null) {
                    var lastDeprs = _assetDeprHistories.stream().filter(o -> o.getExpiredUl().equals(lastExpriredUl.getExpiredUl())).collect(Collectors.toList());

                    var maxEdit = lastDeprs.stream().max(Comparator.comparing(AssetDeprHistory::getModifiedDate)).orElse(null);
                    if (maxEdit != null) {
                        item.setAccumulatedDepr(maxEdit.getAccumulatedDepr());
                    }
                }
                list.add(item);
            }
            return list;
        }
        return new ArrayList<>();
    }

    public List<AssetAccountingDTO> importAssetAccounting(Long cid, String uid, MultipartFile file, Map<Object, Object> objectMap) throws IOException {
        List<AssetAccountingDTO> accountingDTOList = MapperUtils.map(importTransactionAPService.importDataHeader(cid, uid, file, objectMap), AssetAccountingDTO.class);
        List<AssetAccountingDTO> validDTOList = new ArrayList<>();
        List<Integer> invalidRows = new ArrayList<>();

        for (int i = 0; i < accountingDTOList.size(); i++) {
            AssetAccountingDTO assetAccountingDTO = accountingDTOList.get(i);
            if (isValidAssetAccounting(assetAccountingDTO, i + 2, invalidRows)) {
                validDTOList.add(assetAccountingDTO);
            }
        }
        List<AssetAccounting> assetAccountings = MapperUtils.map(validDTOList, AssetAccounting.class);
        assetAccountings.forEach(x -> {
            x.setCompanyId(cid);
            x.setCreateBy(uid);
            x.setUpdateBy(uid);
        });

        assetAccountings = repo.saveAll(assetAccountings);
        assetAccountings.forEach(x -> System.out.println(x));
        return MapperUtils.map(assetAccountings, AssetAccountingDTO.class);
    }

    private boolean isValidAssetAccounting(AssetAccountingDTO assetAccountingDTO, int rowNum, List<Integer> invalidRows) {
        boolean isValid = true;
        if (assetAccountingDTO.getAssetId() == null ||
                assetAccountingDTO.getAssetStatus() == null ||
                assetAccountingDTO.getStartDeprDate() == null ||
                assetAccountingDTO.getExpiredUl() == null ||
                assetAccountingDTO.getInitialValue() == null ||
                assetAccountingDTO.getCurrentValue() == null ||
                assetAccountingDTO.getAccumulatedDepr() == null ||
                assetAccountingDTO.getLiquidatedDate() == null ||
                assetAccountingDTO.getLiquidateValue() == null ||
                assetAccountingDTO.getLiquidateReason() == null ||
                assetAccountingDTO.getLiquidateReason().isEmpty()
        ) {
            isValid = false;
            invalidRows.add(rowNum);
        }
        return isValid;
    }

    public List<Map<String, Object>> toolAllocationReport(Long cid, String uid, ToolAllocationReportRequest request) {
        validReportToolAllocation(request);
        Instant fromDate = DateTimeUtils.convertStringToDate(request.getFromDate(), "yyyy/MM/dd");
        Instant toDate = DateTimeUtils.convertStringToDate(request.getToDate(), "yyyy/MM/dd");
        fromDate = DateTimeUtils.truncMonth(fromDate);
        toDate = DateTimeUtils.getLastDayOfMonth(toDate);
        //assetType = 2 la CCDC
        List<Long> assetIds = new LinkedList<>();
        Map<String, Object> requestAsset = new HashMap<>();
        if (request.getSobId() != null) {
            requestAsset.put("sobId", request.getSobId());
        }
        requestAsset.put("assetType", request.getAssetType());
        requestAsset.put("deprAccounts", request.getDeprAccount());
        requestAsset.put("expenseAccounts", request.getExpenseAccount());
        requestAsset.put("valueAccounts", request.getValueAccount());
        requestAsset.put("asset", request.getAsset());
        requestAsset.put("assetGroup", request.getAssetGroup());
        Map<Long, AssetGroupDTO> assetGroupDTOMap = erpMdModuleService.getAllAssetGroup(cid, uid)
                .stream()
                .collect(Collectors.toMap(AssetGroupDTO::getId, Function.identity()));
        Map<Long, AssetDTO> mapAssets = erpMdModuleService.listAssetForReport(cid, uid, requestAsset).stream().peek(a -> assetIds.add(a.getId())).collect(Collectors.toMap(a -> a.getId(), a -> a));
        List<AssetAccounting> assetAccountings = repo.getAssetAccountingForReportAllocation(cid, fromDate, toDate, assetIds);
        Map<Long, Map<String, AssetDeprDetailDTO>> mapAssetDepr = assetDeprDetailRepo.getAssetToDate(cid, toDate, assetIds).stream().collect(Collectors.groupingBy(AssetDeprDetailDTO::getAssetId, Collectors.toMap(AssetDeprDetailDTO::getPostingDateFormat, o -> o)));
        List<String> listMonths = getMonthsBetweenDates(fromDate, toDate);
        LocalDate fromDateLocal = DateTimeUtils.convertToLocalDate(fromDate);

        List<Map<String, Object>> listResult = new ArrayList<>();

        Map<String, Object> mapTotal = new LinkedHashMap<>();
        mapTotal.put("total", ConstantsAccounting.getLocalisedText("total"));
        BigDecimal totalCurrentValue = new BigDecimal(0);
        BigDecimal totalBeginingValue = new BigDecimal(0);
        BigDecimal totalMonthlyAllocationValue = new BigDecimal(0);
        BigDecimal totalValueInMonths = new BigDecimal(0);
        BigDecimal totalEndingValue = new BigDecimal(0);
        BigDecimal totalResidualValue = new BigDecimal(0);
        Map<String, Map<String, Object>> mapTotalMonths = listMonths.stream().map(m -> {
            Map<String, Object> map = new HashMap<>();
            map.put("name", m);
            map.put("value", BigDecimal.ZERO);
            return map;
        }).collect(Collectors.toMap(m -> m.get("name").toString(), m -> m, (o1, o2) -> o1, LinkedHashMap::new));
        for (int i = 0; i < assetAccountings.size(); i++) {
            AssetAccounting a = assetAccountings.get(i);
            AssetDTO assetDTO = mapAssets.get(a.getAssetId());
            if (assetDTO != null) {
                AssetGroupDTO assetGroupDTO = assetGroupDTOMap.get(assetDTO.getAssetGroupId());
                Map<String, AssetDeprDetailDTO> mapDeprDetailDTO = mapAssetDepr.get(a.getAssetId());
                if (mapDeprDetailDTO == null) mapDeprDetailDTO = new HashMap<>();
                BigDecimal beginingValue = mapDeprDetailDTO.values().stream().filter(p -> fromDateLocal.isAfter(p.getPostingDateTrunc())).map(AssetDeprDetailDTO::getDeprAmount).reduce(a.getAccumulatedDepr(), BigDecimal::add);
                // Boolean.TRUE.equals(...) thay vì unbox trực tiếp getFullyAllocated() — null-safe bất kể
                // Jackson map JSON thiếu field "fullyAllocated" thành null qua đường nào (constructor
                // creator hay setter/field), xem chú thích ở ToolAllocationReportRequest#fullyAllocated.
                if (!Boolean.TRUE.equals(request.getFullyAllocated()) && a.getCurrentValue().subtract(beginingValue).compareTo(BigDecimal.ZERO) <= 0)
                    continue;
                Map<String, Object> map = new LinkedHashMap<>();
                if (assetGroupDTO != null) {
                    map.put("valueAccount", assetGroupDTO.getValueAccount());
                    map.put("expenseAccount", assetGroupDTO.getExpenseAccount());
                    map.put("deprAccount", assetGroupDTO.getDeprAccount());
                }
                map.put("groupName", assetDTO.getAssetGroupName());
                map.put("code", assetDTO.getAssetCode());
                map.put("name", assetDTO.getAssetName());
                map.put("organizationName", assetDTO.getOrganizationName());
                map.put("unitName", assetDTO.getUnitName());
                map.put("quantity", assetDTO.getQuantity());
                map.put("currentValue", a.getCurrentValue());
                totalCurrentValue = totalCurrentValue.add(a.getCurrentValue());
                map.put("startDeprDate", a.getStartDeprDate());
                map.put("usefulLife", assetDTO.getUsefulLife());
                BigDecimal monthlyAllocationValue = a.getCurrentValue().divide(new BigDecimal(assetDTO.getUsefulLife()), 0, RoundingMode.HALF_UP);
                map.put("monthlyAllocationValue", monthlyAllocationValue);
                totalMonthlyAllocationValue = totalMonthlyAllocationValue.add(monthlyAllocationValue);
                map.put("beginingValue", beginingValue);
                totalBeginingValue = totalBeginingValue.add(beginingValue);
                Map<String, AssetDeprDetailDTO> finalMapDeprDetailDTO = mapDeprDetailDTO;
                AtomicReference<BigDecimal> valueInMonths = new AtomicReference<>(BigDecimal.ZERO);
                List<Map<String, Object>> listMonthsDepr = listMonths.stream().map(month -> {
                    Map<String, Object> mapMonth = new HashMap<>();
                    mapMonth.put("name", month);
                    AssetDeprDetailDTO deprDetailDTO = finalMapDeprDetailDTO.get(month);
                    if (deprDetailDTO != null) {
                        mapMonth.put("value", deprDetailDTO.getDeprAmount());
                        valueInMonths.set(valueInMonths.get().add(deprDetailDTO.getDeprAmount()));
                        Map<String, Object> mapTotalMonth = mapTotalMonths.get(month);
                        if (mapTotalMonth != null) {
                            BigDecimal total = (BigDecimal) mapTotalMonth.get("value");
                            total = total.add(deprDetailDTO.getDeprAmount());
                            mapTotalMonth.put("value", total);
                            mapTotalMonths.put(month, mapTotalMonth);
                        }
                    } else mapMonth.put("value", null);
                    return mapMonth;
                }).collect(Collectors.toList());
                map.put("listMonthsDepr", listMonthsDepr);
                map.put("totalValueInMonths", valueInMonths.get());
                totalValueInMonths = totalValueInMonths.add(valueInMonths.get());
                BigDecimal valueEndMonths = beginingValue.add(valueInMonths.get());
                totalEndingValue = totalEndingValue.add(valueEndMonths);
                map.put("totalValueEndMonths", valueEndMonths);
                BigDecimal residualValue = a.getCurrentValue().subtract(valueEndMonths);
                totalResidualValue = totalResidualValue.add(residualValue);
                map.put("residualValue", residualValue);
                listResult.add(map);
            }
        }
        mapTotal.put("currentValue", totalCurrentValue);
        mapTotal.put("beginingValue", totalBeginingValue);
        mapTotal.put("monthlyAllocationValue", totalMonthlyAllocationValue);
        mapTotal.put("listMonthsDepr", mapTotalMonths.values());
        mapTotal.put("totalValueInMonths", totalValueInMonths);
        mapTotal.put("totalValueEndMonths", totalEndingValue);
        mapTotal.put("residualValue", totalResidualValue);
        listResult = listResult.stream().sorted(Comparator.comparing(o -> o.get("code").toString())).collect(Collectors.toList());
        listResult.add(mapTotal);
        return listResult;
    }

    private void validReportToolAllocation(ToolAllocationReportRequest request) {
        //if(request.getSobId() == null) throw new BusinessException("sob_id_is_null");
        //if(request.getFromDate() == null) throw new BusinessException("from_date_is_null");
        //if(request.getToDate() == null) throw new BusinessException("to_date_is_null");
    }

    public static List<String> getMonthsBetweenDates(
            Instant startDate,
            Instant endDate
    ) {
        List<String> months = new LinkedList<>();

        DateTimeFormatter formatter =
                DateTimeFormatter.ofPattern("MM/yyyy");

        LocalDate startDateLocal = startDate
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .withDayOfMonth(1);
        LocalDate endDateLocal = endDate
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .withDayOfMonth(1);

        while (!startDateLocal.isAfter(endDateLocal)) {

            months.add(startDateLocal.format(formatter));

            startDateLocal = startDateLocal.plusMonths(1);
        }
        return months;
    }
    public ResponseEntity export(Long cid, String uid, String request, MultipartFile file, String type) throws Exception {

        ToolAllocationReportRequest reportRequest = ExcelUtils.convertJsonToDTO(request, ToolAllocationReportRequest.class);

        List<ExcelHeader> listHeader = new ArrayList<>();
        List<Map<String, Object>> data = toolAllocationReport(cid, uid, reportRequest);
        Set<Long> accountIds = new HashSet<>();
        data.parallelStream().forEach(row -> {
            if (row.get("valueAccount") != null) {
                accountIds.add(Long.parseLong(row.get("valueAccount").toString()));
            }
            if (row.get("expenseAccount") != null) {
                accountIds.add(Long.parseLong(row.get("expenseAccount").toString()));
            }
            if (row.get("deprAccount") != null) {
                accountIds.add(Long.parseLong(row.get("deprAccount").toString()));
            }
        });
        Map<Long, ErpAccountDTO> ErpAccountDTOMap = erpMdModuleService.accountByIds(cid, uid, accountIds)
                .parallelStream()
                .collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity()));

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = data.stream().map(dto -> {
            Map<String, Object> rowData = new LinkedHashMap<>();

            rowData.put("stt", rowIndex.getAndIncrement());
            rowData.put("groupName", dto.get("groupName"));
            rowData.put("asset-code", dto.get("code"));

            int i = rowIndex.get();
            if (i - 1 == data.size()) {
                rowData.put("stt", "");
                rowData.put("nameCCDC", ConstantsAccounting.getLocalisedText("sum-report"));
            } else {
                rowData.put("nameCCDC", dto.get("name"));
            }

            rowData.put("organizationName", dto.get("organizationName"));
            rowData.put("unitName", dto.get("unitName"));
            rowData.put("quantity", dto.get("quantity"));

            rowData.put("currentValue", ObjectUtils.isNotEmpty(dto.get("currentValue"))
                    ? (BigDecimal) dto.get("currentValue") //.abs()
                    : BigDecimal.ZERO);

            rowData.put("startDeprDate", DateTimeUtils.convertDateToString((Instant) dto.get("startDeprDate"), "dd/MM/yyyy"));
            rowData.put("usefulLife", dto.get("usefulLife"));

            rowData.put("beginingValue", ObjectUtils.isNotEmpty(dto.get("beginingValue"))
                    ? (BigDecimal) dto.get("beginingValue") //.abs()
                    : BigDecimal.ZERO);

            rowData.put("monthlyAllocationValue", ObjectUtils.isNotEmpty(dto.get("monthlyAllocationValue"))
                    ? (BigDecimal) dto.get("monthlyAllocationValue") //.abs()
                    : BigDecimal.ZERO);

            Collection<Map<String, Object>> collection = (Collection<Map<String, Object>>) dto.get("listMonthsDepr");
            List<Map<String, Object>> listMonthsDepr = new ArrayList<>(collection);

//                    List<Map<String, Object>> listMonthsDepr = (List<Map<String, Object>>) dto.get("listMonthsDepr");
            for (Map<String, Object> monthData : listMonthsDepr) {
                BigDecimal totalValue = ObjectUtils.isNotEmpty(monthData.get("value")) ? (BigDecimal) monthData.get("value") : BigDecimal.ZERO;
                String valueTotalValue = ENumberUtils.formatAmount(totalValue);

                String key = "value_" + monthData.get("name");
                rowData.put(key, valueTotalValue);
            }

            rowData.put("totalValueInMonths", ObjectUtils.isNotEmpty(dto.get("totalValueInMonths"))
                    ? (BigDecimal) dto.get("totalValueInMonths") //.abs()
                    : BigDecimal.ZERO);

            rowData.put("totalValueEndMonths", ObjectUtils.isNotEmpty(dto.get("totalValueEndMonths"))
                    ? (BigDecimal) dto.get("totalValueEndMonths") //.abs()
                    : BigDecimal.ZERO);

            rowData.put("residualValue", ObjectUtils.isNotEmpty(dto.get("residualValue"))
                    ? (BigDecimal) dto.get("residualValue") //.abs()
                    : BigDecimal.ZERO);

            Long valueAccount = dto.get("valueAccount") != null ? Long.parseLong(dto.get("valueAccount").toString()) : null;
            if (valueAccount != null) {
                ErpAccountDTO ErpAccountDTO = ErpAccountDTOMap.get(valueAccount);
                rowData.put("valueAccount", ErpAccountDTO != null ? ErpAccountDTO.getAccountCode() + " - " + ErpAccountDTO.getAccountName() : "");
            } else {
                rowData.put("valueAccount", "");
            }
            Long expenseAccount = dto.get("expenseAccount") != null ? Long.parseLong(dto.get("expenseAccount").toString()) : null;
            if (expenseAccount != null) {
                ErpAccountDTO erpAccountDTO = ErpAccountDTOMap.get(expenseAccount);
                rowData.put("expenseAccount", erpAccountDTO != null ? erpAccountDTO.getAccountCode() + " - " + erpAccountDTO.getAccountName() : "");
            } else {
                rowData.put("expenseAccount", "");
            }

            Long deprAccount = dto.get("deprAccount") != null ? Long.parseLong(dto.get("deprAccount").toString()) : null;
            if (deprAccount != null) {
                ErpAccountDTO erpAccountDTO = ErpAccountDTOMap.get(deprAccount);
                rowData.put("deprAccount", erpAccountDTO != null ? erpAccountDTO.getAccountCode() + " - " + erpAccountDTO.getAccountName() : "");
            } else {
                rowData.put("deprAccount", "");
            }
            ExcelRow excelRow = new ExcelRow();
            excelRow.setData(rowData);

            return excelRow;
        }).toList();

        Map<String, Object> listDataFieldsTemplate = new LinkedHashMap<>();

        if (reportRequest.getAssetType() == 1) {
            listDataFieldsTemplate.put("reportName", ConstantsAccounting.getLocalisedText("export-depr"));
            listHeader = renderExcelHeaderDeprSheet(data);
        } else {
            if (reportRequest.getAssetType() == 2) {
                listDataFieldsTemplate.put("reportName", ConstantsAccounting.getLocalisedText("export-allocation"));
                listHeader = renderExcelHeaderAllocationSheet(data);
            }
        }

        listDataFieldsTemplate.put("createDate", DateTimeUtils.getDateTimeNow());

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, listHeader, excelRows, type);
    }

    private List<ExcelHeader> renderExcelHeaderAllocationSheet(List<Map<String, Object>> data) {
        List<ExcelHeader> listHeader = new ArrayList<>();
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put("align", "center");

        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put("align", "left");

        Map<String, Object> styleAlignRight = new HashMap<>();
        styleAlignRight.put("align", "right");

        listHeader.add(new ExcelHeader("stt", ConstantsAccounting.getLocalisedText("index"), styleAlignCenter));
        listHeader.add(new ExcelHeader("groupName", ConstantsAccounting.getLocalisedText("allocation-groupName"), styleAlignLeft));
        listHeader.add(new ExcelHeader("asset-code", ConstantsAccounting.getLocalisedText("allocation-asset-code"), styleAlignLeft));
        listHeader.add(new ExcelHeader("nameCCDC", ConstantsAccounting.getLocalisedText("allocation-nameCCDC"), styleAlignLeft));
        listHeader.add(new ExcelHeader("organizationName", ConstantsAccounting.getLocalisedText("allocation-organizationName"), styleAlignRight));
        listHeader.add(new ExcelHeader("unitName", ConstantsAccounting.getLocalisedText("allocation-unitName"), styleAlignRight));
        listHeader.add(new ExcelHeader("quantity", ConstantsAccounting.getLocalisedText("allocation-quantity"), styleAlignRight));
        listHeader.add(new ExcelHeader("currentValue", ConstantsAccounting.getLocalisedText("allocation-currentValue"), styleAlignRight));
        listHeader.add(new ExcelHeader("startDeprDate", ConstantsAccounting.getLocalisedText("allocation-startDeprDate"), styleAlignRight));
        listHeader.add(new ExcelHeader("usefulLife", ConstantsAccounting.getLocalisedText("allocation-usefulLife"), styleAlignRight));
        listHeader.add(new ExcelHeader("beginingValue", ConstantsAccounting.getLocalisedText("allocation-beginingValue"), styleAlignRight));
        listHeader.add(new ExcelHeader("monthlyAllocationValue", ConstantsAccounting.getLocalisedText("allocation-monthlyAllocationValue"), styleAlignRight));

        for (Map<String, Object> map : data) {
            Collection<Map<String, Object>> collection = (Collection<Map<String, Object>>) map.get("listMonthsDepr");
            List<Map<String, Object>> listMonthsDepr = new ArrayList<>(collection);
            ExcelHeader cellMonthly = new ExcelHeader("listMonthsDepr", ConstantsAccounting.getLocalisedText("allocation-listMonthsDepr"), styleAlignCenter);
            List<ExcelHeader> headerChildren = new ArrayList<>();
            for (Map<String, Object> monthData : listMonthsDepr) {
                String key = "value_" + monthData.get("name");
                ExcelHeader e = new ExcelHeader(key, (String) monthData.get("name"), styleAlignCenter);
                headerChildren.add(e);
                headerChildren.add(new ExcelHeader("totalValueInMonths", ConstantsAccounting.getLocalisedText("allocation-totalValueInMonths"), styleAlignRight));
            }
            cellMonthly.setChildren(headerChildren);
            listHeader.add(cellMonthly);
            break;
        }
        listHeader.add(new ExcelHeader("totalValueEndMonths", ConstantsAccounting.getLocalisedText("allocation-totalValueEndMonths"), styleAlignRight));
        listHeader.add(new ExcelHeader("residualValue", ConstantsAccounting.getLocalisedText("allocation-residualValue"), styleAlignRight));
        listHeader.add(new ExcelHeader("valueAccount", ConstantsAccounting.getLocalisedText("depr-valueAccount"), styleAlignRight));
//        listHeader.add(new ExcelHeader("deprAccount", ConstantsAccounting.getLocalisedText("depr-deprAccount"), styleAlignRight));
        listHeader.add(new ExcelHeader("expenseAccount", ConstantsAccounting.getLocalisedText("depr-expenseAccount"), styleAlignRight));

        return listHeader;
    }

    private List<ExcelHeader> renderExcelHeaderDeprSheet(List<Map<String, Object>> data) {
        List<ExcelHeader> listHeader = new ArrayList<>();
        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put("align", "center");

        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put("align", "left");

        Map<String, Object> styleAlignRight = new HashMap<>();
        styleAlignRight.put("align", "right");

        listHeader.add(new ExcelHeader("stt", ConstantsAccounting.getLocalisedText("index"), styleAlignCenter));
        listHeader.add(new ExcelHeader("groupName", ConstantsAccounting.getLocalisedText("depr-groupName"), styleAlignLeft));
        listHeader.add(new ExcelHeader("asset-code", ConstantsAccounting.getLocalisedText("depr-asset-code"), styleAlignLeft));
        listHeader.add(new ExcelHeader("nameCCDC", ConstantsAccounting.getLocalisedText("depr-nameCCDC"), styleAlignLeft));
        listHeader.add(new ExcelHeader("organizationName", ConstantsAccounting.getLocalisedText("depr-organizationName"), styleAlignRight));
        listHeader.add(new ExcelHeader("unitName", ConstantsAccounting.getLocalisedText("depr-unitName"), styleAlignRight));
        listHeader.add(new ExcelHeader("quantity", ConstantsAccounting.getLocalisedText("depr-quantity"), styleAlignRight));
        listHeader.add(new ExcelHeader("currentValue", ConstantsAccounting.getLocalisedText("depr-currentValue"), styleAlignRight));
        listHeader.add(new ExcelHeader("startDeprDate", ConstantsAccounting.getLocalisedText("depr-startDeprDate"), styleAlignRight));
        listHeader.add(new ExcelHeader("usefulLife", ConstantsAccounting.getLocalisedText("depr-usefulLife"), styleAlignRight));
        listHeader.add(new ExcelHeader("beginingValue", ConstantsAccounting.getLocalisedText("depr-beginingValue"), styleAlignRight));
        listHeader.add(new ExcelHeader("monthlyAllocationValue", ConstantsAccounting.getLocalisedText("depr-monthlyAllocationValue"), styleAlignRight));

        for (Map<String, Object> map : data) {
            Collection<Map<String, Object>> collection = (Collection<Map<String, Object>>) map.get("listMonthsDepr");
            List<Map<String, Object>> listMonthsDepr = new ArrayList<>(collection);

            ExcelHeader cellMonthly = new ExcelHeader("listMonthsDepr", ConstantsAccounting.getLocalisedText("depr-listMonthsDepr"), styleAlignCenter);
            List<ExcelHeader> headerChildren = new ArrayList<>();
            for (Map<String, Object> monthData : listMonthsDepr) {
                String key = "value_" + monthData.get("name");
                ExcelHeader e = new ExcelHeader(key, (String) monthData.get("name"), styleAlignRight);
                headerChildren.add(e);
                headerChildren.add(new ExcelHeader("totalValueInMonths", ConstantsAccounting.getLocalisedText("depr-totalValueInMonths"), styleAlignRight));
            }
            cellMonthly.setChildren(headerChildren);
            listHeader.add(cellMonthly);
            break;
        }
        listHeader.add(new ExcelHeader("totalValueEndMonths", ConstantsAccounting.getLocalisedText("depr-totalValueEndMonths"), styleAlignRight));
        listHeader.add(new ExcelHeader("residualValue", ConstantsAccounting.getLocalisedText("depr-residualValue"), styleAlignRight));
        listHeader.add(new ExcelHeader("valueAccount", ConstantsAccounting.getLocalisedText("depr-valueAccount"), styleAlignRight));
        listHeader.add(new ExcelHeader("deprAccount", ConstantsAccounting.getLocalisedText("depr-deprAccount"), styleAlignRight));
        listHeader.add(new ExcelHeader("expenseAccount", ConstantsAccounting.getLocalisedText("depr-expenseAccount"), styleAlignRight));

        return listHeader;
    }

    public List<AssetAccounting> getByStatus(Long companyId, String uid) {
        return repo.findAllByCompanyIdAndAssetStatusIn(companyId, List.of(1, 2));
    }
}
