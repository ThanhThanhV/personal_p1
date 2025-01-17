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
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.ReportAssetDeprReq;
import com.xdp.erp.accounting.request.export.AssetReportRequest;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;
import com.xdp.erp.md.share.dto.AssetDTO;
import com.xdp.erp.md.share.dto.FiscalYearDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
//import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.MapUtils;
import com.xdp.lib.utils.MapperUtils;
import io.vertx.core.json.JsonObject;
import org.apache.commons.lang.StringUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.ConstantsAccounting.DATE_IMPORT_FORMAT;
import static com.xdp.erp.accounting.utils.DateTimeUtils.convertDateToString;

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

    public ResponseEntity<?> exportDataReportAssetDepr(Long cid, String uid, String jsonData, MultipartFile file) throws Exception {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("not-input");
        }

        AssetReportRequest reportRequest = ExcelUtils.convertJsonToDTO(jsonData, AssetReportRequest.class);

        Pageable pageable = PageRequest.of(0, Integer.MAX_VALUE);
        Page<ReportAssetDTO> data = getReportAsset(cid, uid, reportRequest.getSearch(), reportRequest.getBranchIds()
                , reportRequest.getOrganizationIds(), reportRequest.getGroupIds(), reportRequest.getAssetStatus(), reportRequest.getAssetTypes(), pageable);

        List<ReportAssetDTO> reportAssetDTOS = data.getContent();

        if (ObjectUtils.isEmpty(reportAssetDTOS)) {
            throw new BusinessException("common.export.not_found.data");
        }

        AtomicInteger rowIndex = new AtomicInteger(1);

        List<ExcelRow> excelRows = reportAssetDTOS
                .stream()
                .map(dto -> {
                    //Truyền data vào từng dòng
                    Map<String, Object> rowData = new LinkedHashMap<>();
                    rowData.put("stt", rowIndex.getAndIncrement());
                    rowData.put("assetCode", dto.getAssetCode());
                    rowData.put("assetName", dto.getAssetName());
                    rowData.put("groupName", dto.getGroupName());
                    rowData.put("organizationName", dto.getOrganizationName());
                    rowData.put("startDeprDate", convertDateToString(dto.getStartDeprDate(), DATE_IMPORT_FORMAT));

                    String deprMethod = "";
                    if(dto.getDeprMethod() != null) {
                        deprMethod = ConstantsAccounting.ASSET_DEPRMETHOD.fromValue(dto.getDeprMethod()).getDescription();
                    }
                    rowData.put("deprMethod", deprMethod);

                    rowData.put("usefulLife", dto.getUsefulLife());
                    rowData.put("expiredUl", dto.getExpiredUl());

                    BigDecimal currentValue = ObjectUtils.isNotEmpty(dto.getCurrentValue())
                            ? dto.getCurrentValue() //.abs()
                            : BigDecimal.ZERO;
                    String valueCurrentValue = CommonUtils.formatAmount(currentValue);
                    rowData.put("currentValue", valueCurrentValue);

                    BigDecimal accumulatedDepr = ObjectUtils.isNotEmpty(dto.getAccumulatedDepr())
                            ? dto.getAccumulatedDepr() //.abs()
                            : BigDecimal.ZERO;
                    String valueAccumulatedDepr = CommonUtils.formatAmount(accumulatedDepr);
                    rowData.put("accumulatedDepr", valueAccumulatedDepr);

                    BigDecimal remainAmount = ObjectUtils.isNotEmpty(dto.getRemainAmount())
                            ? dto.getRemainAmount() //.abs()
                            : BigDecimal.ZERO;
                    String valueRemainAmount = CommonUtils.formatAmount(remainAmount);
                    rowData.put("remainAmount", valueRemainAmount);

                    String assetStatus = "";
                    if(dto.getAssetStatus() != null) {
                        assetStatus = ConstantsAccounting.ASSET_STATUS.fromValue(dto.getAssetStatus()).getDescription();
                    }
                    rowData.put("assetStatus", assetStatus);

                    ExcelRow excelRow = new ExcelRow();
                    excelRow.setData(rowData);

                    return excelRow;

                })
                .collect(Collectors.toList());

        List<ExcelHeader> excelHeaders = renderExcelHeaderAssetReport();

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());
    }

    private List<ExcelHeader> renderExcelHeaderAssetReport() {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put("align", "center");

        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put("align", "left");

        Map<String, Object> styleAlignRight = new HashMap<>();
        styleAlignRight.put("align", "right");

        renderHeaderExcel.put("stt", new ExcelHeaderDTO("STT", styleAlignCenter));
        renderHeaderExcel.put("assetCode", new ExcelHeaderDTO("Mã tài sản", styleAlignLeft));
        renderHeaderExcel.put("assetName", new ExcelHeaderDTO("Tên tài sản", styleAlignLeft));
        renderHeaderExcel.put("groupName", new ExcelHeaderDTO("Nhóm tài sản", styleAlignLeft));
        renderHeaderExcel.put("organizationName", new ExcelHeaderDTO("Bộ phận", styleAlignLeft));
        renderHeaderExcel.put("startDeprDate", new ExcelHeaderDTO("Ngày bắt đầu tính khấu hao", styleAlignCenter));
        renderHeaderExcel.put("deprMethod", new ExcelHeaderDTO("Phương pháp khấu hao", styleAlignLeft));
        renderHeaderExcel.put("usefulLife", new ExcelHeaderDTO("Thời gian khấu hao(tháng)", styleAlignRight));
        renderHeaderExcel.put("expiredUl", new ExcelHeaderDTO("Thời gian khấu hao con lại(tháng)", styleAlignRight));
        renderHeaderExcel.put("currentValue", new ExcelHeaderDTO("Nguyên giá", styleAlignRight));
        renderHeaderExcel.put("accumulatedDepr", new ExcelHeaderDTO("Khấu hao lũy kế", styleAlignRight));
        renderHeaderExcel.put("remainAmount", new ExcelHeaderDTO("Giá trị còn lại", styleAlignRight));
        renderHeaderExcel.put("assetStatus", new ExcelHeaderDTO("Trạng thái", styleAlignCenter));

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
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
