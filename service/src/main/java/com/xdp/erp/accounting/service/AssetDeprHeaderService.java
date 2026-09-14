package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.AssetDeprDetailDTO;
import com.xdp.erp.accounting.dto.AssetDeprHeaderDTO;
import com.xdp.erp.accounting.dto.FaTransDetailsDTO;
import com.xdp.erp.accounting.dto.FaTransHeaderDTO;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.md.sdk.dto.UnitDTO;import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.CreateFaTransHeader;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.md.sdk.dto.erp.*;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.MapperUtils;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Month;
import java.util.*; 
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;


@Service
@Transactional
public class AssetDeprHeaderService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AssetDeprHeaderService.class);

    public static final Integer CANCELED = 2;
    public static final Integer CANCEL = 1;

    private final AssetDeprHeaderRepo repo;
    private final ErpMdModuleService erpMdModuleService;

    private final AssetDeprDetailRepo assetDeprDetailRepo;
    private final AssetDeprHistoryRepo assetDeprHistoryRepo;
    private final AssetAccountingRepo assetAccountingRepo;
    private final FaTransHeaderService faTransHeaderService;
    private final FaTransHeaderRepo faTransHeaderRepo;
    private final CreateInvoiceFormatService createInvoiceFormatService;

    private final SupportService supportService;

    public AssetDeprHeaderService(AssetDeprHeaderRepo repo, ErpMdModuleService erpMdModuleService, AssetDeprDetailRepo assetDeprDetailRepo, AssetDeprHistoryRepo assetDeprHistoryRepo, AssetAccountingRepo assetAccountingRepo, FaTransHeaderService faTransHeaderService, FaTransHeaderRepo faTransHeaderRepo, CreateInvoiceFormatService createInvoiceFormatService, SupportService supportService) {
        this.repo = repo;
        this.erpMdModuleService = erpMdModuleService;
        this.assetDeprDetailRepo = assetDeprDetailRepo;
        this.assetDeprHistoryRepo = assetDeprHistoryRepo;
        this.assetAccountingRepo = assetAccountingRepo;
        this.faTransHeaderService = faTransHeaderService;
        this.faTransHeaderRepo = faTransHeaderRepo;
        this.createInvoiceFormatService = createInvoiceFormatService;
        this.supportService = supportService;
    }

    public String generateCode(Long cid, String uid, Instant date) {
        return supportService.generateCode(
                cid, uid,
                ConstantsAccounting.EntityType.gl_trans_header,
                null, date
        );
    }

    public Page<AssetDeprHeaderDTO> search(Long cid, String uid, String search, Long fiscalYearId, Long periodId, Integer deprType, Pageable pageable) {

        var headers = repo.search(cid, StringUtils.lowerCase(search), fiscalYearId, periodId, deprType, pageable);
        var list = headers.getContent().stream().map(o -> o.toDTO()).collect(Collectors.toList());
        var details = assetDeprDetailRepo.findByCompanyIdAndAssetDeprHeaderIdInAndStatus(cid, list.stream().map(o -> o.getId()).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);
        for (AssetDeprHeaderDTO item: list) {
            var lsDetail = details.stream().filter(o -> o.getAssetDeprHeaderId().equals(item.getId())).map(o -> o.getDeprAmount()).collect(Collectors.toList());
            var total = BigDecimal.ZERO;
            for (BigDecimal num: lsDetail) {
                total = total.add(num);
            }
            item.setDeprAmount(total);
        }

        return new PageImpl<>(list, pageable, headers.getTotalElements());
    }

    public FaTransHeaderDTO createFaTrans(Long cid, String uid, CreateFaTransHeader request)  throws Exception {
        try {
            request.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
            var asset = erpMdModuleService.getAssetById(cid, uid, request.getAssetId());
            var period = erpMdModuleService.getPeriod(cid, uid, request.getPeriodId());
            var assetDeprHeader = AssetDeprHeaderDTO.fromCreateFaTransHeader(request, period.getFiscalYearId(), asset);
            bindSegmentToItemFromFaTrans(request, asset);
            var header = create(cid, uid, assetDeprHeader, true);
            request.setIdFrom(header.getId());
            request.setDocumentNumber(header.getDocumentNumber());
            request.setFiscalYearId(header.getFiscalYearId()); //assign fiscalYearId to fix ticket 5634
            FaTransHeaderDTO faTransHeaderDTO = new FaTransHeaderDTO();
            faTransHeaderDTO= faTransHeaderService.create(cid, uid, request);

            Optional<FaTransHeader>optionalFaTransHeader = faTransHeaderRepo.findById(faTransHeaderDTO.getId());
            if(optionalFaTransHeader.isPresent()){
                Optional<AssetDeprHeader> assetDeprHeader2 = repo.findById(header.getId());
                if(assetDeprHeader2.isPresent()){
                    assetDeprHeader2.get().setPrintFormatNumber(optionalFaTransHeader.get().getPrintFormatNumber());
                    repo.save(assetDeprHeader2.get());
                }
            }


            return faTransHeaderDTO;
        }
        catch (Exception e) {
            throw new BusinessException(e);
        }
    }

    public CreateFaTransHeader bindSegmentToItemFromFaTrans(CreateFaTransHeader request, AssetDTO asset) {
        if (asset.getSegment01() != null) {
            request.setItems(request.getItems().stream().map(o -> {
                o.setSegment01(asset.getSegment01());
                return o;
            }).collect(Collectors.toList()));
        }
        if (asset.getSegment02() != null) {
            request.setItems(request.getItems().stream().map(o -> {
                o.setSegment02(asset.getSegment02());
                return o;
            }).collect(Collectors.toList()));
        }
        if (asset.getSegment03() != null) {
            request.setItems(request.getItems().stream().map(o -> {
                o.setSegment03(asset.getSegment03());
                return o;
            }).collect(Collectors.toList()));
        }
        if (asset.getSegment04() != null) {
            request.setItems(request.getItems().stream().map(o -> {
                o.setSegment04(asset.getSegment04());
                return o;
            }).collect(Collectors.toList()));
        }
        if (asset.getSegment05() != null) {
            request.setItems(request.getItems().stream().map(o -> {
                o.setSegment05(asset.getSegment05());
                return o;
            }).collect(Collectors.toList()));
        }
        if (asset.getSegment06() != null) {
            request.setItems(request.getItems().stream().map(o -> {
                o.setSegment06(asset.getSegment06());
                return o;
            }).collect(Collectors.toList()));
        }
        if (asset.getSegment07() != null) {
            request.setItems(request.getItems().stream().map(o -> {
                o.setSegment07(asset.getSegment07());
                return o;
            }).collect(Collectors.toList()));
        }
        if (asset.getSegment08() != null) {
            request.setItems(request.getItems().stream().map(o -> {
                o.setSegment08(asset.getSegment08());
                return o;
            }).collect(Collectors.toList()));
        }
        if (asset.getSegment09() != null) {
            request.setItems(request.getItems().stream().map(o -> {
                o.setSegment09(asset.getSegment09());
                return o;
            }).collect(Collectors.toList()));
        }
        if (asset.getSegment10() != null) {
            request.setItems(request.getItems().stream().map(o -> {
                o.setSegment10(asset.getSegment10());
                return o;
            }).collect(Collectors.toList()));
        }

        return request;
    }

    public AssetDeprHeaderDTO create(Long cid, String uid, AssetDeprHeaderDTO request, Boolean fromFA) throws Exception {
        try {
            AssetDeprHeader obj = AssetDeprHeader.of(cid, uid, request);
            obj.setCompanyId(cid);
            obj.setCreateBy(uid);
            obj.setUpdateBy(uid);
            obj.setCancelStatus(Constants.CANCEL_STATUS_NORMAL);
            obj.setStatus((request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus()));

            obj = repo.save(obj);
//            var document = erpMdModuleService.getDocumentTypeById(cid, uid, request.getDocumentTypeId());
//            if (document != null) {
//                var invoiceFormatLog = new InvoiceFormatLogDTO();
//                invoiceFormatLog.setHeaderTransId(obj.getId());
//                invoiceFormatLog.setInvoiceFormatId(document.getInvoiceFormatId());
//                InvoiceFormatLogDTO invoice = erpMdModuleService.createInvoiceFormatLog(cid, uid, invoiceFormatLog);
//                if (invoice != null) {
//                    obj.setDocumentNumber(invoice.getNumberRange());
//                    repo.save(obj);
//                }
//            }
            String documentNumber = generateCode(cid, uid, obj.getPostingDate());
            obj.setDocumentNumber(documentNumber);
            repo.save(obj);

            // Dau vao cua Tai san
            List<Long> inputAssetIds = request.getItems()
                    .stream()
                    .map(AssetDeprDetailDTO::getAssetId)
                    .collect(Collectors.toList());

            List<AssetDeprDetail> assetDeprDetails = assetDeprDetailRepo
                    .findByCompanyIdAndAssetIdInAndStatus(cid, inputAssetIds, Constants.ENTITY_ACTIVE);

            Set<Long> assetDeprHeaderIds = assetDeprDetails
                    .stream()
                    .filter(Objects::nonNull)
                    .map(AssetDeprDetail::getAssetDeprHeaderId)
                    .collect(Collectors.toSet());

            List<AssetDeprHeader> headerReferences = repo.getDataByCancelStatusApproved(cid, assetDeprHeaderIds, Constants.ENTITY_ACTIVE)
                    .orElse(Collections.emptyList());
            List<Long> headerReferenceIds = headerReferences.stream().map(AssetDeprHeader::getId).collect(Collectors.toList());

//            var assetDeprDetails = assetDeprDetailRepo.findByCompanyIdAndAssetIdInAndStatus(cid, request.getItems().stream().map(o -> o.getAssetId()).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);
//            var headerReference = repo.findByCompanyIdAndIdInAndPeriodIdAndStatus(cid, assetDeprDetails.stream().map(o -> o.getAssetDeprHeaderId()).collect(Collectors.toList()), request.getPeriodId(), Constants.ENTITY_ACTIVE);
//            var headerReferenceIds = headerReference.stream().map(o -> o.getId()).collect(Collectors.toList());

            List<AssetDeprDetail> items = new ArrayList<>();
            BigDecimal total = BigDecimal.ZERO;
            for (AssetDeprDetailDTO item : request.getItems()) {
                AssetDeprDetail _item = AssetDeprDetail.of(cid, uid, item);
                var assetDeprDetail = assetDeprDetails.stream().filter(o -> o.getAssetId().equals(item.getAssetId()) && headerReferenceIds.contains(o.getAssetDeprHeaderId())).collect(Collectors.toList());
                var maxdepr = assetDeprDetail.stream().max(Comparator.comparing(AssetDeprDetail::getSequence)).orElse(null);

                _item.setAssetDeprHeaderId(obj.getId());

                int sequence = fromFA && ObjectUtils.isNotEmpty(maxdepr) ? maxdepr.getSequence() + 1 : 1;

                BigDecimal deprAmount = _item.getDeprAmount();
                total = total.add(sequence > 1 ? deprAmount : _item.getDeprAmount());

                /*_item.setAssetDeprHeaderId(obj.getId());
                int sequence = 1;

                // Thay doi luong moi them huy chung tu len bo qua logic chan ben duoi
                int sequence = fromFA && ObjectUtils.isNotEmpty(maxdepr) ? maxdepr.getSequence() + 1 : 1;

                BigDecimal deprAmount = _item.getDeprAmount();
                total = total.add(sequence > 1 ? deprAmount : _item.getDeprAmount());

                /*_item.setAssetDeprHeaderId(obj.getId());
                int sequence = 1;
                if (maxdepr != null) {
                    sequence = maxdepr.getSequence() + 1;
                }
                if (sequence > 1) {
                    if (fromFA) {
                        BigDecimal deprAmount = _item.getDeprAmount();
//                        for (AssetDeprDetail dt : assetDeprDetail) {
//                            deprAmount = deprAmount.subtract(dt.getDeprAmount());
//                        }
                        _item.setDeprAmount(deprAmount);
                        total = total.add(deprAmount);
                    } else {
                        var period = erpMdModuleService.getPeriod(cid, uid, obj.getPeriodId());
                        var asset = erpMdModuleService.getAssetById(cid, uid, item.getAssetId());
                        throw new BusinessException(errorMessage("asset_allocation_of_period_is_calculated", asset.getAssetName(), period.getPeriodName()));
                    }
                } else {
                    total = total.add(_item.getDeprAmount());
                }*/
                _item.setSequence(sequence);
                _item.setCompanyId(cid);
                _item.setCreateBy(uid);
                _item.setUpdateBy(uid);
                _item.setStatus(Constants.ENTITY_ACTIVE);
                if (sequence > 1 && _item.getDeprAmount().compareTo(BigDecimal.ZERO) == 0) {
                    continue;
                }
                items.add(_item);
            }
            if (total.compareTo(BigDecimal.ZERO) == 0) {
                var period = erpMdModuleService.getPeriod(cid, uid, obj.getPeriodId());
                throw new BusinessException(errorMessage("allocation_of_period_is_calculated", period.getPeriodName()));
            }

            // Kiem tra ky truoc da co chua
            checkPrevPeriod(cid, uid, request);

            List<AssetDeprDetail> detail = new ArrayList<>();
            if (!items.isEmpty()) {
                detail = assetDeprDetailRepo.saveAll(items);
            }
            updateReference(cid, uid, obj, detail, assetDeprDetails, request.getItems(), fromFA , 0);

//            DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, request.getDocumentTypeId());
//            // create printFormatLog
//            PrintFormatLogDTO printFormatLogDTO = new PrintFormatLogDTO();
//            printFormatLogDTO.setHeaderTransId(obj.getId());
//            printFormatLogDTO.setPrintFormatId(documentTypeDTO.getPrintFormatId());
//            printFormatLogDTO.setPostingDate(request.getPostingDate());
//            var printFormatLog = erpMdModuleService.createPrintFormatLog(cid, uid, printFormatLogDTO);
//
//            Optional<AssetDeprHeader>optionalAssetDeprHeader = repo.findById(obj.getId());
//            if(optionalAssetDeprHeader.isPresent()){
//                optionalAssetDeprHeader.get().setPrintFormatNumber(printFormatLog.getFormat());
//            }
//            repo.save(optionalAssetDeprHeader.get());

            return obj.toDTO();
        }
        catch (Exception e) {
            throw new BusinessException(e);
        }
    }

    public AssetDeprHeaderDTO update(Long cid, String uid, Long id, AssetDeprHeaderDTO request) throws Exception {
        AssetDeprHeader obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        if (!obj.isNew()) {
            obj.setDocDate(request.getDocDate());
            obj.setDescription(request.getDescription());
            obj.setUpdateBy(uid);
            obj = repo.save(obj);
        }
        return obj.toDTO();
    }

    public AssetDeprHeaderDTO updateReference(Long cid, String uid, AssetDeprHeader obj, List<AssetDeprDetail> items, List<AssetDeprDetail> assetDeprDetails, List<AssetDeprDetailDTO> requestItems, Boolean fromFA , Integer postingType ) {
        List<AssetDeprHistory> histories = new ArrayList<>();
        List<AssetAccounting> listAssetAccounting = new ArrayList<>();
        var assetIds = items.stream().map(o -> o.getAssetId()).collect(Collectors.toList());
        var assetAccounting = assetAccountingRepo.findByCompanyIdAndAssetIdInAndStatus(cid, assetIds, Constants.ENTITY_ACTIVE);
        var company = erpMdModuleService.listCompanyInfo(cid, uid);
        var assets = erpMdModuleService.listAssetByIds(cid, uid, assetIds);
        Long currencyId = null;
        if (!company.isEmpty()) {
            currencyId = Long.parseLong(company.get(0).get("localCurrencyId").toString());
        }
        List<FaTransDetailsDTO> faItems = new ArrayList<>();
        CreateFaTransHeader createFaTranHeader = CreateFaTransHeader.ofAssetDeprHeader(uid, obj, currencyId);
        createFaTranHeader.setFuncType(Objects.equals(obj.getDeprType(), Constants.ASSET_TYPE.tool.v()) ? Constants.FUNC_TYPE.tool_allocation.v() : Constants.FUNC_TYPE.asset_depreciation.v());
        createFaTranHeader.setIdFrom(obj.getId());
        createFaTranHeader.setCancelStatus(obj.getCancelStatus());
        createFaTranHeader.setPostingType(postingType != 0 ? postingType : Constants.TRANSACTION_POSTING_TYPE.common.v());
        for (AssetDeprDetail item : items) {

            Integer expiredUl = null;
            var assetAc = assetAccounting.stream().filter(o -> o.getAssetId().equals(item.getAssetId())).findFirst().orElse(null);
            if (assetAc != null) {
                expiredUl = assetAc.getExpiredUl();
                if (item.getSequence() == 1) {
                    expiredUl = expiredUl + 1;
                    assetAc.setExpiredUl(expiredUl);
                    listAssetAccounting.add(assetAc);
                }
            }

            var assetDeprDetail = assetDeprDetails.stream().filter(o -> o.getAssetId().equals(item.getAssetId())).collect(Collectors.toList());

            // fa trans detail

            var requestItem = requestItems.stream().filter(o -> o.getAssetId().equals(item.getAssetId())).findFirst().orElse(null);
            if (requestItem != null) {
                var asset = assets.stream().filter(o -> o.getId().equals(item.getAssetId())).findFirst().orElse(new AssetDTO());
                var faTransItem1 = FaTransDetailsDTO.ofAssetDeprHeader(requestItem.getExpenseAccount(), Constants.TRANSACTION_RECORD_TYPE_DEBIT, item.getDeprAmount(), item.getDeprAmount(), 1, asset, obj.getDescription());
                Long accountId = obj.getDeprType().equals(Constants.ASSET_TYPE.tool.v()) ? requestItem.getValueAccount() : requestItem.getDeprAccount();
                var faTransItem2 = FaTransDetailsDTO.ofAssetDeprHeader(accountId, Constants.TRANSACTION_RECORD_TYPE_CREDIT, item.getDeprAmount(), item.getDeprAmount(), 1, asset, obj.getDescription());

                faItems.add(faTransItem1);
                faItems.add(faTransItem2);
            }

            // Lịch sử
            var history = new AssetDeprHistory();
            history.setAssetDeprHeaderId(obj.getId());
            history.setAssetId(item.getAssetId());
            history.setPeriodId(obj.getPeriodId());
            history.setDeprAmount(item.getDeprAmount());
            history.setExpiredUl(expiredUl);
            if (requestItem != null) {
                history.setRemainAmount(requestItem.getRemainAmount());
            }

            BigDecimal accumulatedDepr = BigDecimal.ZERO;
            for (AssetDeprDetail dt: assetDeprDetail) {
                accumulatedDepr = accumulatedDepr.add(dt.getDeprAmount());
            }
            if (assetAc != null) {
                accumulatedDepr.add(assetAc.getAccumulatedDepr());
            }
            accumulatedDepr = accumulatedDepr.add(item.getDeprAmount());
            history.setAccumulatedDepr(accumulatedDepr);

            history.setCompanyId(cid);
            history.setCreateBy(uid);
            history.setUpdateBy(uid);
            history.setStatus(Constants.ENTITY_ACTIVE);
            histories.add(history);
        }
        if (!fromFA) {
            createFaTranHeader.setItems(faItems);
            createFaTranHeader.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
           FaTransHeaderDTO faTransHeader= faTransHeaderService.create(cid, uid, createFaTranHeader);

            Optional<FaTransHeader>optionalFaTransHeader = faTransHeaderRepo.findById(faTransHeader.getId());
            if(optionalFaTransHeader.isPresent()){
                Optional<AssetDeprHeader> assetDeprHeader = repo.findById(obj.getId());
                if(assetDeprHeader.isPresent()){
                    assetDeprHeader.get().setPrintFormatNumber(optionalFaTransHeader.get().getPrintFormatNumber());
                    repo.save(assetDeprHeader.get());
                    ///
                }
            }

        }


        if (items.size() > 0) {
            assetDeprHistoryRepo.saveAll(histories);
        }
        if (listAssetAccounting.size() > 1) {
            assetAccountingRepo.saveAll(listAssetAccounting);
        }
        return null;
    }

    public AssetDeprHeaderDTO getById(Long cid, String uid, Long id) {
        AssetDeprHeader obj = repo.findByCompanyIdAndId(cid, id).orElse(null);
        var detail = assetDeprDetailRepo.findByCompanyIdAndAssetDeprHeaderIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);
        var histories = assetDeprHistoryRepo.findByCompanyIdAndAssetDeprHeaderId(cid, id);
        var list = detail.stream().map(o -> o.toDTO()).collect(Collectors.toList());
        if (obj != null) {
            var result = obj.toDTO();
            var assetIds = detail.stream().map(o -> o.getAssetId()).collect(Collectors.toList());

            if (assetIds.size() > 0) {

                var assetAccountings = assetAccountingRepo.findByCompanyIdAndAssetIdInAndStatus(cid, assetIds, Constants.ENTITY_ACTIVE);
                var assets = erpMdModuleService.listAssetByIds(cid, uid, assetIds);
                List<Long> unitIds = new ArrayList<>();
                Set<Long> accountIds = new HashSet<Long>();
                List<ErpAccountDTO> mapAccounts = new ArrayList<>();
                List<Long> segmentValueIds = new ArrayList<>();
                List<SegmentValueDTO> mapSegmentValues = new ArrayList<>();
                for (AssetDeprDetailDTO item: list) {
                    var asset = assets.stream().filter(o -> o.getId().equals(item.getAssetId())).findFirst().orElse(null);
                    if (asset != null) {

                        item.setAssetName(asset.getAssetName());
                        item.setAssetCode(asset.getAssetCode());
                        item.setQuantity(BigDecimal.valueOf(asset.getQuantity()));
                        item.setUnitId(asset.getUnitId());
                        item.setValueAccount(asset.getValueAccount());
                        item.setDeprAccount(asset.getDeprAccount());
                        item.setExpenseAccount(asset.getExpenseAccount());
                        item.setUsefulLife(asset.getUsefulLife());
                        var assetAccounting = assetAccountings.stream().filter(o -> o.getAssetId().equals(item.getAssetId())).findFirst().orElse(null);
                        if (assetAccounting != null) {
                            item.setStartDeprDate(assetAccounting.getStartDeprDate());
                            item.setCurrentValue(assetAccounting.getCurrentValue());
                        }

                        var history = histories.stream().filter(o -> o.getAssetId().equals(item.getAssetId())).findFirst().orElse(null);
                        if (history != null) {
                            item.setExpiredUl(history.getExpiredUl());
                            item.setAccumulatedDepr(history.getAccumulatedDepr());
                            item.setRemainAmount(history.getRemainAmount());
                        }
                        if (asset.getUnitId() != null && unitIds.contains(asset.getUnitId()) == false) {
                            unitIds.add(asset.getUnitId());
                        }
                        if (asset.getValueAccount() != null && accountIds.contains(asset.getValueAccount()) == false) {
                            accountIds.add(asset.getValueAccount());
                        }

                        if (asset.getDeprAccount() != null && accountIds.contains(asset.getDeprAccount()) == false) {
                            accountIds.add(asset.getDeprAccount());
                        }

                        if (asset.getExpenseAccount() != null && accountIds.contains(asset.getExpenseAccount()) == false) {
                            accountIds.add(asset.getExpenseAccount());
                        }
                        if (item.getSegmentValueId() != null && segmentValueIds.contains(item.getSegmentValueId()) == false) {
                            segmentValueIds.add(item.getSegmentValueId());
                        }
                    }
                }
                List<UnitDTO> mapUnits = new ArrayList<>();
                if (unitIds.size() > 0) {
                    mapUnits = erpMdModuleService.listUnitByIds(cid, uid, unitIds);
                }
                if (accountIds.size() > 0) {
                    mapAccounts = erpMdModuleService.listAccountByIds(cid, uid, accountIds);
                }
                if (segmentValueIds.size() > 0) {
                    mapSegmentValues = erpMdModuleService.listSegmentValueByIds(cid, uid, segmentValueIds);
                }
                for (AssetDeprDetailDTO item: list) {
                    var unit = mapUnits.stream().filter(o -> o.getId().equals(item.getUnitId())).findFirst().orElse(null);
                    if (unit != null) {
                        item.setUnitName(unit.getName());
                    }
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
                result.setItems(list);
            }

           BigDecimal totalDeprAmount = BigDecimal.valueOf(0);
            BigDecimal totalQuantity = BigDecimal.valueOf(0);
            BigDecimal totalCurrentValue = BigDecimal.valueOf(0);
            BigDecimal totalAccumulatedDepr = BigDecimal.valueOf(0);
            BigDecimal totalRemainAmount = BigDecimal.valueOf(0);
            for (AssetDeprDetailDTO item: list) {
                if (item.getDeprAmount() != null) {
                    totalDeprAmount = totalDeprAmount.add(item.getDeprAmount());
                }
                if (item.getQuantity() != null) {
                    totalQuantity = totalQuantity.add(item.getQuantity());
                }
                if (item.getCurrentValue() != null) {
                    totalCurrentValue = totalCurrentValue.add(item.getCurrentValue());
                }
                if (item.getAccumulatedDepr() != null) {
                    totalAccumulatedDepr = totalAccumulatedDepr.add(item.getAccumulatedDepr());
                }
                if (item.getRemainAmount() != null) {
                    totalRemainAmount = totalRemainAmount.add(item.getRemainAmount());
                }
            }

             Map<String,Object> total = new HashMap<>();
            total.put("totalDeprAmount",totalDeprAmount);
            total.put("totalQuantity",totalQuantity);
            total.put("totalCurrentValue",totalCurrentValue);
            total.put("totalAccumulatedDepr",totalAccumulatedDepr);
            total.put("totalRemainAmount",totalRemainAmount);

            result.setTotal(total);

            return result;
        } else {
            throw new BusinessException();
        }
    }

    public String checkCancel(Long cid, Long id , String uid) {
        AssetDeprHeader canceled = repo.getByCancelFromIdAndTransactionStage(cid, Constants.ENTITY_ACTIVE, id);
        if (canceled != null) {
            throw new BusinessException(Constants.ValidationCode.cancellation_record_already_exists);
        } else {
            AssetDeprHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));

            var detail = assetDeprDetailRepo.findByCompanyIdAndAssetDeprHeaderIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);
            var assetIds = detail.stream().map(o -> o.getAssetId()).collect(Collectors.toList());
            var assetAccounting = assetAccountingRepo.findByCompanyIdAndAssetIdInAndStatus(cid, assetIds, Constants.ENTITY_ACTIVE);

            for(var aa : assetAccounting){
                if(Objects.equals(aa.getAssetStatus(), Constants.ASSET_STATUS.retired.v())){
                    throw new BusinessException(Constants.ValidationCode.adjustment_document_includes_retired_asset);
                }
            }

            var period = erpMdModuleService.getAllPeriodDTO(cid, uid);

            List<PeriodDTO> sortedPeriod = period.stream()
                    .sorted(Comparator.comparing(PeriodDTO::getStartDate))
                    .collect(Collectors.toList());

            var nextPeriod = new PeriodDTO();

            var findPeriod = sortedPeriod.stream().filter(o -> Objects.equals(o.getId(), obj.getPeriodId())).findFirst().orElse(null);
            if(findPeriod != null){
                int position = sortedPeriod.indexOf(findPeriod);
                if(position < sortedPeriod.size() - 1 ){
                    nextPeriod = sortedPeriod.get(position + 1);
                }
            }

            if(obj.getDeprType() == 1) {
                var listAssetDerpHeader = repo.findAllByCompanyIdAndStatusAndPeriodId(cid, Constants.ENTITY_ACTIVE, findPeriod.getId());
                var listAssetDerpHeaderIds = listAssetDerpHeader.stream().map(o -> o.getId()).collect(Collectors.toList());

                if(detail.size() > 0){
                    if(detail.get(0).getSequence() == 1){
                        var itemDuplicate = assetDeprDetailRepo.matchingAssets(id, listAssetDerpHeaderIds);

                        if (itemDuplicate.size() > 0) {
                            for (var item : itemDuplicate) {
                                if (item.getSequence() > 1) {
                                    var header = repo.findByCompanyIdAndId(cid, item.getAssetDeprHeaderId()).orElse(null);
                                    if(Objects.equals(header.getCancelStatus(), Constants.CANCEL_STATUS_NORMAL)){
                                        throw new BusinessException(Constants.ValidationCode.asset_has_depreciation_adjustment_in_period);
                                    }
                                }
                            }
                        }
                    }
                }
            }

            var listByPeriod = repo.findAllByCompanyIdAndStatusAndPeriodId(cid, Constants.ENTITY_ACTIVE, nextPeriod.getId());
            var listIds = listByPeriod.stream().map(o -> o.getId()).collect(Collectors.toList());
//            AssetDeprHeader adnext = repo.getByCancelFromIdAndTransactionStage(cid, Constants.ENTITY_ACTIVE, id);

//            var itemDuplicate = assetDeprDetailRepo.countMatchingAssets(id , listIds);
//            if(itemDuplicate > 0){
//                throw new BusinessException(errorMessage("Tài sản đã được khấu hao ở kỳ sau"));
//            }
            var itemDuplicate = assetDeprDetailRepo.matchingAssets(id, listIds);
            if(itemDuplicate.size() > 0){
                for (var item : itemDuplicate) {
                    var header = repo.findByCompanyIdAndId(cid, item.getAssetDeprHeaderId()).orElse(null);
                        if(Objects.equals(header.getCancelStatus(), Constants.CANCEL_STATUS_NORMAL)){
                            throw new BusinessException(Constants.ValidationCode.asset_already_depreciated_in_later_period);
                        }
                }
            }

        }

        return "success";
    }


    public AssetDeprHeader cancel(Long cid, String uid, Long id, Integer postingType , Long invoiceFormatId) {
        AssetDeprHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));

        var cloneAssetDeprHeader = new AssetDeprHeader();
        MapperUtils.copy(obj, cloneAssetDeprHeader, "createBy", "createDate", "version", "status", "companyId", "id" , "documentNumber" , "printFormatNumber");

        cloneAssetDeprHeader.setCreateBy(uid);
        cloneAssetDeprHeader.setUpdateBy(uid);
        cloneAssetDeprHeader.setCompanyId(cid);
        cloneAssetDeprHeader.setStatus(Constants.ENTITY_ACTIVE);
        cloneAssetDeprHeader.setCancelStatus(CANCEL);
        cloneAssetDeprHeader.setCancelId(obj.getId());

        var aah = repo.save(cloneAssetDeprHeader);

        obj.setCancelId(aah.getId());
        obj.setCancelStatus(CANCELED);
        obj.setUpdateBy(uid);
        repo.save(obj);

        // create invoiceFormatLog and create printFormatLog
//        var invoiceFormatLog = createInvoiceFormatService.create(cid, uid, aah.getId(), invoiceFormatId);
//        aah.setDocumentNumber(invoiceFormatLog.getNumberRange());
        String documentNumber = generateCode(cid, uid, obj.getPostingDate());
        aah.setDocumentNumber(documentNumber);
//
//
//        DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, aah.getDocumentTypeId());
//        PrintFormatLogDTO printFormatLogDTO = new PrintFormatLogDTO();
//        printFormatLogDTO.setHeaderTransId(aah.getId());
//        printFormatLogDTO.setPrintFormatId(documentTypeDTO.getPrintFormatId());
//        printFormatLogDTO.setPostingDate(aah.getPostingDate());
//        var printFormatLog = erpMdModuleService.createPrintFormatLog(cid, uid, printFormatLogDTO);
//
//        aah.setPrintFormatNumber(printFormatLog.getFormat());

        repo.save(aah);

        // end create invoiceFormatLog and create printFormatLog
        var listItem = assetDeprDetailRepo.findByCompanyIdAndAssetDeprHeaderIdAndStatus(cid, obj.getId(), Constants.ENTITY_ACTIVE);
//        var listDTO = new ArrayList<AssetDeprDetailDTO>();
        if(!listItem.isEmpty()){
//            var listGroupAsset = erpMdModuleService.getAllAssetGroup(cid, uid);
//            var listAssetById = erpMdModuleService.listAssetByIds(cid, uid, listItem.stream().map(o -> o.getAssetId()).collect(Collectors.toList()));
            for (var item : listItem) {

                var cloneItem = new AssetDeprDetail();
                MapperUtils.copy(item, cloneItem, "createBy", "createDate", "version", "status", "companyId", "id");
                cloneItem.setCreateBy(uid);
                cloneItem.setUpdateBy(uid);
                cloneItem.setCompanyId(cid);
                cloneItem.setStatus(Constants.ENTITY_ACTIVE);
                cloneItem.setAssetDeprHeaderId(aah.getId());
                cloneItem.setDeprAmount(item.getDeprAmount().multiply(BigDecimal.valueOf(-1)));
                assetDeprDetailRepo.save(cloneItem);

                var assetAccounting = assetAccountingRepo.findByCompanyIdAndAssetId(cid, item.getAssetId()).orElse(null);
                if(assetAccounting != null){
                    if(obj.getDeprType() == 1){
                        if(item.getSequence() == 1){
                            assetAccounting.setExpiredUl(assetAccounting.getExpiredUl() - 1);
                            assetAccountingRepo.save(assetAccounting);
                        }
                    } else {
                        assetAccounting.setExpiredUl(assetAccounting.getExpiredUl() - 1);
                        assetAccountingRepo.save(assetAccounting);
                    }
                }
            }
        }

        var assetHistory = assetDeprHistoryRepo.findByCompanyIdAndAssetDeprHeaderId(cid, obj.getId());
        if(!assetHistory.isEmpty()){
            for (var item : assetHistory) {
                var cloneItem = new AssetDeprHistory();
                MapperUtils.copy(item, cloneItem, "createBy", "createDate", "version", "status", "companyId", "id");
                cloneItem.setCreateBy(uid);
                cloneItem.setUpdateBy(uid);
                cloneItem.setCompanyId(cid);
                cloneItem.setStatus(Constants.ENTITY_ACTIVE);
                cloneItem.setAssetDeprHeaderId(aah.getId());
                cloneItem.setDeprAmount(item.getDeprAmount().multiply(BigDecimal.valueOf(-1)));
                cloneItem.setAccumulatedDepr(item.getAccumulatedDepr().subtract(item.getDeprAmount()));
                if(cloneItem.getRemainAmount() != null){
                    cloneItem.setRemainAmount(item.getRemainAmount().add(item.getDeprAmount()));
                }
                assetDeprHistoryRepo.save(cloneItem);
            }
        }

        var faTransHeader = faTransHeaderRepo.findByCompanyIdAndStatusAndIdFrom(cid, Constants.ENTITY_ACTIVE, id).orElse(null);
        if(faTransHeader != null){
            faTransHeaderService.cancel(cid, uid, faTransHeader.getId(),
                    postingType , Constants.TRANSACTION_HEADER_STATUS.waiting.v(), true,
                    documentNumber, null);
        }

        return aah;
    }

    public void checkPrevPeriod(Long cid, String uid, AssetDeprHeaderDTO dto) {
        List<PeriodDTO> periodDTOs = erpMdModuleService.getAllPeriodDTO(cid, uid);

        // Ky hach toan ---> Sap xep su dung Comparator neu startDate == null ---> Se bi sep vao cuoi cung
        List<PeriodDTO> findPeriodDTOs = periodDTOs
                .stream()
                .sorted(Comparator.nullsLast(Comparator.comparing(PeriodDTO::getStartDate)))
                .collect(Collectors.toList());

        if (ObjectUtils.isEmpty(findPeriodDTOs)) {
            LOGGER.info("---> AssetDeprHeaderService.checkPrevPeriod() ---> findPeriodDTOs isEmpty");
            return;
        }

        Optional<PeriodDTO> currentPeriodOpt = findPeriodDTOs
                .stream()
                .filter(o -> Objects.equals(o.getId(), dto.getPeriodId()))
                .findFirst();

        PeriodDTO currentPeriod = currentPeriodOpt
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.asset_depr_header_validate_input_current_period_not_found));
        int monthOfCurrentPeriod = DateTimeUtils.getMonthValueFromDate(currentPeriod.getStartDate());

        // Lay ra du lieu ky hach toan truoc
        PeriodDTO prevPeriod = currentPeriodOpt
                .flatMap(findPeriodDTO -> {
                    int index = findPeriodDTOs.indexOf(findPeriodDTO);
                    if (index > 0) {
                        return Optional.of(findPeriodDTOs.get(index - 1));
                    } else {
                        return Optional.empty();
                    }
                })
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.asset_depr_header_validate_input_prev_period_not_found));

        List<AssetDeprHeader> assetDeprHeaders = repo
                .findAllByCompanyIdAndPeriodIdAndStatus(cid, prevPeriod.getId(), Constants.ENTITY_ACTIVE)
                .orElse(Collections.emptyList())
                .stream()
                .filter(o -> (ObjectUtils.isEmpty(o.getCancelStatus()) || o.getCancelStatus() == 0)
                        && o.getFiscalYearId().equals(dto.getFiscalYearId())
                        && o.getDeprType().equals(dto.getDeprType())
                )
                .collect(Collectors.toList());

        Set<Long> assetDeprHeaderIds = assetDeprHeaders.stream().map(AssetDeprHeader::getId).collect(Collectors.toSet());

        List<AssetDeprDetail> assetDeprDetails = assetDeprDetailRepo
                .findByCompanyIdAndAssetDeprHeaderIdInAndStatus(cid, new ArrayList<>(assetDeprHeaderIds), Constants.ENTITY_ACTIVE);

        // Tai san hien tai
        Set<Long> currentAssetIds = assetDeprDetails.stream().map(AssetDeprDetail::getAssetId).collect(Collectors.toSet());

        // Tai san nhap vao
        List<Long> inputAssetIds = dto.getItems()
                .stream()
                .map(AssetDeprDetailDTO::getAssetId)
                .collect(Collectors.toList());

        // Lay ID danh sach du lieu tai san co thoi gian Khau hao < Thoi gian cua ky hien tai
        List<Long> checkAssetIds = assetAccountingRepo.findByAssetIdInAndStatus(inputAssetIds, Constants.ENTITY_ACTIVE)
                .stream()
                .filter(o -> monthOfCurrentPeriod > DateTimeUtils.getMonthValueFromDate(o.getStartDeprDate()))
                .map(AssetAccounting::getAssetId)
                .collect(Collectors.toList());

        // Neu tai san ky hien tai truyen vao, ma chua co o ky truoc thi se bao loi
        Instant prevPeriodStartDate = prevPeriod.getStartDate();

        List<Long> invalidAssetIds = checkAssetIds.stream()
                .filter(assetId -> {
                    // neu ton tai o ky truoc -> khong loi
                    if (currentAssetIds.contains(assetId)) {
                        return false;
                    }

                    // Tim detail cua asset trong input
                    AssetDeprDetailDTO inputDetail = dto.getItems().stream()
                            .filter(i -> Objects.equals(i.getAssetId(), assetId))
                            .findFirst()
                            .orElse(null);

                    if (inputDetail == null) {
                        return true;
                    }

                    Instant stopStart = inputDetail.getStartDepreciationDate();
                    Instant stopEnd = inputDetail.getEndDepreciationDate();

                    // Neu khong co khoang ngung khau hao → loi
                    if (stopStart == null || stopEnd == null) {
                        return true;
                    }

                    // Neu ky truoc trong khoang ngung khau hap → khong loi
                    boolean isInStopPeriod =
                            !prevPeriodStartDate.isBefore(stopStart) &&
                                    !prevPeriodStartDate.isAfter(stopEnd);

                    return !isInStopPeriod;
                })
                .collect(Collectors.toList());

        if (!invalidAssetIds.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.asset_depr_header_validate_input_prev_period_not_check);
        }

    }

    public List<AssetDeprHeaderDTO> getListByDocumentNumbersAndDeprType(Long cid, Integer deprType, List<String> documentNumbers) {
        List<AssetDeprHeader> assetDeprHeaders = repo.getListByDocumentNumbersAndDeprType(cid, deprType, documentNumbers);
        return assetDeprHeaders.stream().map(assetDeprHeader -> assetDeprHeader.toDTO()).toList();
    }
}
