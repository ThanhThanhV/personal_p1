package com.xdp.erp.accounting.service;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.xdp.erp.accounting.dto.FaTransDetailsDTO;
import com.xdp.erp.accounting.dto.FaTransHeaderDTO;
import com.xdp.erp.accounting.dto.Report.ReportAssetDTO;
import com.xdp.erp.accounting.dto.Report.ReportAssetCardDTO;
import com.xdp.erp.accounting.dto.Report.ReportAssetCardTransactionDTO;
import com.xdp.erp.accounting.dto.Report.ReportAssetCardYearlyDeprDTO;
import com.xdp.erp.accounting.dto.Report.ReportFaTransDTO;
import com.xdp.erp.accounting.dto.Report.ReportFiscalYearAssetDepr;
import com.xdp.erp.accounting.model.AssetAccounting;
import com.xdp.erp.accounting.model.AssetDeprDetail;
import com.xdp.erp.accounting.model.AssetDeprHeader;
import com.xdp.erp.accounting.model.FaTransDetails;
import com.xdp.erp.accounting.model.FaTransHeader;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.ReportAssetDeprReq;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;

import com.xdp.md.sdk.dto.erp.AssetDTO;
import com.xdp.md.sdk.dto.erp.*;


import com.xdp.lib.exceptions.BusinessException;
//import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.MapUtils;
import com.xdp.lib.utils.MapperUtils;
import io.vertx.core.json.JsonObject;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.*; 
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.ConstantsAccounting.DATE_IMPORT_FORMAT;
import static com.xdp.erp.accounting.utils.DateTimeUtils.convertDateToString;
import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;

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

    public Page<ReportAssetDTO> getReportAsset(Long cid, String uid, String search, String strbranchIds, String strorganizationIds, String strgroupIds, String strassetStatus, String strassetTypes, Pageable pageable, String deprSituation) {

        List<Long> branchIds = new ArrayList<>();
        List<Long> organizationIds = new ArrayList<>();
        List<Long> groupIds = new ArrayList<>();
        List<Integer> assetStatus = new ArrayList<>();
        List<Integer> assetTypes = new ArrayList<>();
        Boolean deprSituationBool;
        if (!deprSituation.isEmpty()) {
            if (deprSituation.equals("true")) {
                deprSituationBool = true;
            } else {
                deprSituationBool = false;
            }
        } else {
            deprSituationBool = null;
        }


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
        var dataAsset = assetAccountingRepo.getDataAsset(cid, StringUtils.lowerCase(search), groupIds, selectOrgIds, assetStatus, assetTypes, pageable, deprSituationBool);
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

    public ResponseEntity<?> exportDataReportAssetDepr(Long cid, String uid, String search, String strbranchIds, String strorganizationIds,
                                                       String strgroupIds, String strassetStatus, String strassetTypes, MultipartFile file, String type, String deprSituation) throws Exception {
        Pageable pageable = Pageable.unpaged();

        List<ReportAssetDTO> reportAssetDTOS = getReportAsset(cid, uid, search, strbranchIds, strorganizationIds, strgroupIds, strassetStatus, strassetTypes, pageable, deprSituation).getContent();

        List<ExcelHeader> excelHeaders;

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = reportAssetDTOS.stream().map(dto -> {
            Map<String, Object> rowData = new LinkedHashMap<>();

            rowData.put("stt", rowIndex.getAndIncrement());
            rowData.put("assetCode", dto.getAssetCode());
            rowData.put("assetName", dto.getAssetName());
            rowData.put("groupName", dto.getGroupName());
            rowData.put("organizationName", dto.getOrganizationName());
            if(dto.getQuantity() != null ) {
                rowData.put("quantity", dto.getQuantity());
            }
            rowData.put("startDeprDate", convertDateToString(dto.getStartDeprDate(), DATE_IMPORT_FORMAT));

            if(dto.getDeprMethod() != null) {
                String deprMethod = "";
                deprMethod = ConstantsAccounting.ASSET_DEPRMETHOD.fromValue(dto.getDeprMethod()).getDescription();
                rowData.put("deprMethod", deprMethod);
            }

            rowData.put("usefulLife", dto.getUsefulLife());
            rowData.put("expiredUl", dto.getUsefulLife() - dto.getExpiredUl());

            rowData.put("currentValue", ObjectUtils.isNotEmpty(dto.getCurrentValue()) ? dto.getCurrentValue() : BigDecimal.ZERO);

            rowData.put("accumulatedDepr", ObjectUtils.isNotEmpty(dto.getAccumulatedDepr()) ? dto.getAccumulatedDepr() : BigDecimal.ZERO);

            rowData.put("remainAmount", ObjectUtils.isNotEmpty(dto.getRemainAmount()) ? dto.getRemainAmount() : BigDecimal.ZERO);

            String assetStatus = "";
            if(dto.getAssetStatus() != null) {
                assetStatus = ConstantsAccounting.ASSET_STATUS.fromValue(dto.getAssetStatus()).getDescription();
            }
            rowData.put("assetStatus", assetStatus);

            ExcelRow excelRow = new ExcelRow();
            excelRow.setData(rowData);

            return excelRow;

        }).collect(Collectors.toList());


        Map<String, Object> listDataFieldsTemplate = new LinkedHashMap<>();
        if(strassetTypes.equals("1")) {
            excelHeaders = renderExcelHeaderAssetInforReport();
            listDataFieldsTemplate.put("reportName", ConstantsAccounting.getLocalisedText("export-report-asset"));

        } else {
            excelHeaders = renderExcelHeaderToolDirReport();
            listDataFieldsTemplate.put("reportName", ConstantsAccounting.getLocalisedText("export-report-tool-directory"));
        }
        listDataFieldsTemplate.put("createDate", DateTimeUtils.getDateTimeNow());

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, type);
    }

    private List<ExcelHeader> renderExcelHeaderAssetInforReport() {
        List<ExcelHeader> listHeader = new ArrayList<>();

        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_CENTER_KEY);

        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        Map<String, Object> styleAlignRight = new HashMap<>();
        styleAlignRight.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_RIGHT_KEY);

        listHeader.add(new ExcelHeader("stt", ConstantsAccounting.getLocalisedText("index"), styleAlignCenter));
        listHeader.add(new ExcelHeader("assetCode", ConstantsAccounting.getLocalisedText("asset-report-assetCode"), styleAlignLeft));
        listHeader.add(new ExcelHeader("assetName", ConstantsAccounting.getLocalisedText("asset-report-assetName"), styleAlignLeft));
        listHeader.add(new ExcelHeader( "groupName", ConstantsAccounting.getLocalisedText("asset-report-groupName"), styleAlignLeft));
        listHeader.add(new ExcelHeader( "organizationName", ConstantsAccounting.getLocalisedText("asset-report-organizationName"), styleAlignLeft));
        listHeader.add(new ExcelHeader( "startDeprDate", ConstantsAccounting.getLocalisedText("asset-report-startDeprDate"), styleAlignCenter));
        listHeader.add(new ExcelHeader( "deprMethod", ConstantsAccounting.getLocalisedText("asset-report-deprMethod"), styleAlignLeft));
        listHeader.add(new ExcelHeader( "usefulLife", ConstantsAccounting.getLocalisedText("asset-report-usefulLife"), styleAlignRight));
        listHeader.add(new ExcelHeader("expiredUl", ConstantsAccounting.getLocalisedText("asset-report-expiredUl"), styleAlignRight));
        listHeader.add(new ExcelHeader( "currentValue", ConstantsAccounting.getLocalisedText("asset-report-currentValue"), styleAlignRight));
        listHeader.add(new ExcelHeader( "accumulatedDepr", ConstantsAccounting.getLocalisedText("asset-report-accumulatedDepr"), styleAlignRight));
        listHeader.add(new ExcelHeader( "remainAmount", ConstantsAccounting.getLocalisedText("asset-report-remainAmount"), styleAlignRight));
        listHeader.add(new ExcelHeader("assetStatus", ConstantsAccounting.getLocalisedText("asset-report-assetStatus"), styleAlignCenter));

        return listHeader;
    }

    private List<ExcelHeader> renderExcelHeaderToolDirReport() {
        List<ExcelHeader> listHeader = new ArrayList<>();

        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_CENTER_KEY);

        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        Map<String, Object> styleAlignRight = new HashMap<>();
        styleAlignRight.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_RIGHT_KEY);

        listHeader.add(new ExcelHeader("stt", ConstantsAccounting.getLocalisedText("index"), styleAlignCenter));
        listHeader.add(new ExcelHeader("assetCode", ConstantsAccounting.getLocalisedText("tool-direct-assetCode"), styleAlignLeft));
        listHeader.add(new ExcelHeader("assetName", ConstantsAccounting.getLocalisedText("tool-direct-assetName"), styleAlignLeft));
        listHeader.add(new ExcelHeader( "groupName", ConstantsAccounting.getLocalisedText("tool-direct-groupName"), styleAlignLeft));
        listHeader.add(new ExcelHeader( "organizationName", ConstantsAccounting.getLocalisedText("tool-direct-organizationName"), styleAlignLeft));
        listHeader.add(new ExcelHeader( "quantity", ConstantsAccounting.getLocalisedText("tool-direct-quantity"), styleAlignRight));
        listHeader.add(new ExcelHeader( "startDeprDate", ConstantsAccounting.getLocalisedText("tool-direct-startDeprDate"), styleAlignCenter));
        listHeader.add(new ExcelHeader( "usefulLife", ConstantsAccounting.getLocalisedText("tool-direct-usefulLife"), styleAlignRight));
        listHeader.add(new ExcelHeader("expiredUl", ConstantsAccounting.getLocalisedText("tool-direct-expiredUl"), styleAlignRight));
        listHeader.add(new ExcelHeader( "currentValue", ConstantsAccounting.getLocalisedText("tool-direct-currentValue"), styleAlignRight));
        listHeader.add(new ExcelHeader( "accumulatedDepr", ConstantsAccounting.getLocalisedText("tool-direct-accumulatedDepr"), styleAlignRight));
        listHeader.add(new ExcelHeader( "remainAmount", ConstantsAccounting.getLocalisedText("tool-direct-remainAmount"), styleAlignRight));
        listHeader.add(new ExcelHeader("assetStatus", ConstantsAccounting.getLocalisedText("tool-direct-assetStatus"), styleAlignCenter));

        return listHeader;
    }

    public ReportFaTransDTO getReportFaTransByAssetIdAndCreateDate(Long cid, String uid, ReportAssetDeprReq req) {
        Long assetId = req.getAssetId();
        Integer funcType = req.getFuncType();
        Instant createDate = req.getCreateDate();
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

        var dto = faHeaders.stream()
                .filter(o -> o.getPostingType().equals(1))
                .map(o -> o.toDTO()).collect(Collectors.toList());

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
        List<AssetGroupDTO>  assetGroupDTO = mdService.getAllAssetGroup(cid, uid);
        List<Long> accountValueIds = Optional.ofNullable(assetGroupDTO)
                .orElse(Collections.emptyList())
                .stream()
                .map(AssetGroupDTO::getValueAccount)
                .filter(Objects::nonNull)
                .toList();
        if (assetDTO.getId() == null)  throw new BusinessException(Constants.ValidationCode.asset_id_is_null);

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
        Map<Long, BigDecimal> mapFaDetails = faTransDetailsRepo.getDetailsForReportFaTrans(cid, faHeaderIds, accountValueIds).stream().collect(Collectors.toMap(o -> o.getFaTransHeaderId(), o -> o.getLocalAmount()));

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

    /**
     * Báo cáo Thẻ tài sản (asset card) - xây dựng theo hướng module assetAccounting mới:
     * - Thông tin đầu thẻ (nguyên giá, giá trị hiện tại, hao mòn lũy kế, tình trạng, thanh lý...)
     *   lấy từ bảng AssetAccounting cục bộ - nguồn dữ liệu chuẩn sau khi xây assetAccounting,
     *   thay vì chỉ dựa vào asset bên MD service. Riêng accumulatedDepr = baseline lưu trên
     *   AssetAccounting (số hao mòn gốc, không tự cộng dồn khi chạy khấu hao từng kỳ) cộng thêm
     *   tổng deprAmount của các AssetDeprDetail đã phát sinh - nhất quán với cách tính đang dùng
     *   ở AssetAccountingService.getAsset().
     * - Lịch sử biến động nguyên giá: số phát sinh riêng từng chứng từ (changeAmount) và
     *   giá trị lũy kế sau từng chứng từ (accumulatedValue) - tách riêng, không gộp chung như report cũ.
     * - Khấu hao theo năm: số phát sinh riêng trong năm (deprAmountInYear) và lũy kế đến hết năm
     *   (accumulatedDeprToYearEnd) - tách riêng rõ ràng.
     *
     * Không sửa/đụng vào getReportFaTransByAssetIdAndFuncTypes cũ - đây là report độc lập, mới.
     */
    public ReportAssetCardDTO getAssetCardReport(Long cid, String uid, Long assetId, List<Integer> funcTypes) {
        AssetDTO assetDTO = mdService.getAssetById(cid, uid, assetId);
        if (assetDTO == null || assetDTO.getId() == null) {
            throw new BusinessException(Constants.ValidationCode.asset_id_is_null);
        }

        String unitName = null;
        if (assetDTO.getUnitId() != null) {
            var units = erpMdModuleService.listUnitByIds(cid, uid, List.of(assetDTO.getUnitId()));
            if (units != null && !units.isEmpty()) {
                unitName = units.get(0).getName();
            }
        }

        ReportAssetCardDTO.ReportAssetCardDTOBuilder builder = ReportAssetCardDTO.builder()
                .assetId(assetId)
                .assetCode(assetDTO.getAssetCode())
                .assetName(assetDTO.getAssetName())
                .groupName(assetDTO.getAssetGroupName())
                .organizationName(assetDTO.getOrganizationName())
                .unitName(unitName)
                .usefulLife(assetDTO.getUsefulLife());

        // Thông tin đầu thẻ lấy từ AssetAccounting - nguồn chuẩn sau khi xây module assetAccounting
        AssetAccounting assetAccounting = assetAccountingRepo.findByCompanyIdAndAssetId(cid, assetId).orElse(null);
        if (assetAccounting != null) {
            BigDecimal currentValue = ObjectUtils.isNotEmpty(assetAccounting.getCurrentValue()) ? assetAccounting.getCurrentValue() : BigDecimal.ZERO;
            // accumulatedDepr trên AssetAccounting chỉ là số hao mòn lũy kế gốc (baseline khi ghi tăng/backfill),
            // KHÔNG tự cộng dồn khi chạy khấu hao từng kỳ (AssetDeprHeaderService không update field này).
            // Để nhất quán với AssetAccountingService.getAsset(), cộng thêm tổng deprAmount của các
            // AssetDeprDetail đã phát sinh cho tài sản này thì mới ra số lũy kế đúng tới hiện tại.
            BigDecimal baseAccumulatedDepr = ObjectUtils.isNotEmpty(assetAccounting.getAccumulatedDepr()) ? assetAccounting.getAccumulatedDepr() : BigDecimal.ZERO;
            BigDecimal deprDetailSum = assetDeprDetailRepo.getAllById(cid, assetId).stream()
                    .map(AssetDeprDetail::getDeprAmount)
                    .filter(ObjectUtils::isNotEmpty)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal accumulatedDepr = baseAccumulatedDepr.add(deprDetailSum);
            builder.assetStatus(assetAccounting.getAssetStatus())
                    .startDeprDate(assetAccounting.getStartDeprDate())
                    .expiredUl(assetAccounting.getExpiredUl())
                    .initialValue(assetAccounting.getInitialValue())
                    .currentValue(assetAccounting.getCurrentValue())
                    .accumulatedDepr(accumulatedDepr)
                    .remainAmount(currentValue.subtract(accumulatedDepr))
                    .liquidatedDate(assetAccounting.getLiquidatedDate())
                    .liquidateValue(assetAccounting.getLiquidateValue())
                    .liquidateReason(assetAccounting.getLiquidateReason());
        }

        // Lịch sử biến động nguyên giá (ghi tăng, ghi giảm, điều chỉnh, thanh lý, chuyển nhóm...)
        List<Integer> funcTypesToQuery = (funcTypes == null || funcTypes.isEmpty())
                ? List.of(
                    Constants.FUNC_TYPE.asset_acquisition.v(),
                    Constants.FUNC_TYPE.asset_retirement.v(),
                    Constants.FUNC_TYPE.asset_revaluation.v(),
                    Constants.FUNC_TYPE.asset_disposal.v(),
                    Constants.FUNC_TYPE.asset_group_transfer.v())
                : funcTypes;

        List<FaTransHeader> faHeaders = faTransHeaderRepo.findByCompanyIdAndAssetIdAndInFuncTypesAndStatus(cid, assetId, funcTypesToQuery, Constants.ENTITY_ACTIVE);
        List<Long> faHeaderIds = faHeaders.stream().map(FaTransHeader::getId).collect(Collectors.toList());

        List<AssetGroupDTO> assetGroupDTOs = Optional.ofNullable(mdService.getAllAssetGroup(cid, uid)).orElse(Collections.emptyList());
        List<Long> valueAccountIds = assetGroupDTOs.stream()
                .map(AssetGroupDTO::getValueAccount)
                .filter(Objects::nonNull)
                .toList();

        Map<Long, BigDecimal> mapChangeAmount = faHeaderIds.isEmpty() || valueAccountIds.isEmpty()
                ? Collections.emptyMap()
                : faTransDetailsRepo.getDetailsForReportFaTrans(cid, faHeaderIds, valueAccountIds).stream()
                    .collect(Collectors.toMap(FaTransDetailsDTO::getFaTransHeaderId, FaTransDetailsDTO::getLocalAmount));

        List<ReportAssetCardTransactionDTO> transactions = new ArrayList<>();
        BigDecimal accumulatedValue = BigDecimal.ZERO;
        for (FaTransHeader header : faHeaders) {
            BigDecimal change = mapChangeAmount.getOrDefault(header.getId(), BigDecimal.ZERO);
            boolean isDecrease = Objects.equals(header.getFuncType(), Constants.FUNC_TYPE.asset_retirement.v())
                    || Objects.equals(header.getFuncType(), Constants.FUNC_TYPE.asset_disposal.v());
            BigDecimal signedChange = isDecrease ? change.abs().negate() : change.abs();
            accumulatedValue = accumulatedValue.add(signedChange);

            transactions.add(ReportAssetCardTransactionDTO.builder()
                    .faTransHeaderId(header.getId())
                    .documentNumber(header.getDocumentNumber())
                    .description(header.getDescription())
                    .docDate(header.getDocDate())
                    .postingDate(header.getPostingDate())
                    .funcType(header.getFuncType())
                    .funcTypeName(mapFuncTypeName(header.getFuncType()))
                    .changeAmount(signedChange)
                    .accumulatedValue(accumulatedValue)
                    .build());
        }
        builder.transactions(transactions);

        // Khấu hao theo năm: tách rõ số phát sinh trong năm và số lũy kế đến hết năm
        List<Map<String, Object>> yearlyDeprRaw = assetDeprDetailRepo.getSumDeprForYearByAssetId(cid, assetId);
        List<ReportAssetCardYearlyDeprDTO> yearlyDepr = new ArrayList<>();
        BigDecimal accumulatedDeprToDate = BigDecimal.ZERO;
        for (Map<String, Object> row : yearlyDeprRaw) {
            BigDecimal deprInYear = row.get("total") == null ? BigDecimal.ZERO : (BigDecimal) row.get("total");
            accumulatedDeprToDate = accumulatedDeprToDate.add(deprInYear);
            yearlyDepr.add(ReportAssetCardYearlyDeprDTO.builder()
                    .year(row.get("year") == null ? null : row.get("year").toString())
                    .deprAmountInYear(deprInYear)
                    .accumulatedDeprToYearEnd(accumulatedDeprToDate)
                    .build());
        }
        builder.yearlyDepr(yearlyDepr);

        return builder.build();
    }

    private String mapFuncTypeName(Integer funcType) {
        if (funcType == null) return "";
        if (funcType.equals(Constants.FUNC_TYPE.asset_acquisition.v())) return "Ghi tăng tài sản";
        if (funcType.equals(Constants.FUNC_TYPE.asset_retirement.v())) return "Ghi giảm tài sản";
        if (funcType.equals(Constants.FUNC_TYPE.asset_revaluation.v())) return "Điều chỉnh/đánh giá lại tài sản";
        if (funcType.equals(Constants.FUNC_TYPE.asset_disposal.v())) return "Thanh lý tài sản";
        if (funcType.equals(Constants.FUNC_TYPE.asset_group_transfer.v())) return "Chuyển nhóm tài sản";
        if (funcType.equals(Constants.FUNC_TYPE.asset_depreciation.v())) return "Khấu hao";
        return "";
    }
}
