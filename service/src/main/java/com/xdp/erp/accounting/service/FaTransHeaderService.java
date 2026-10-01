package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.*;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.repo.custom.RunningImportRepo;
import com.xdp.erp.accounting.request.AssetTrackingReportRequest;
import com.xdp.erp.accounting.request.CancelMultiTransHeaderRequest;
import com.xdp.erp.accounting.request.CreateFaTransHeader;
import com.xdp.erp.accounting.request.FaTransHeaderBatch;
import com.xdp.erp.accounting.request.ToolAllocationReportRequest;
import com.xdp.erp.accounting.request.importExel.FaTransImport;
import com.xdp.erp.accounting.request.importExel.ImportModelResponse;
import com.xdp.erp.accounting.request.oldMd.ApproveRequest;
import com.xdp.erp.accounting.share.dto.CoElementDTO;
import com.xdp.erp.accounting.share.dto.DeleteDTO;
import com.xdp.erp.accounting.share.dto.GlTransDetailsDTO;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.DateTimeUtils;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;


import com.xdp.fm.sdk.utils.AppConstants;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.*;
import com.xdp.md.sdk.dto.erp.*;
import com.xdp.workflow.sdk.service.WorkflowService;
import io.vertx.core.json.JsonObject;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.jetbrains.annotations.NotNull;
import org.springframework.beans.BeanUtils;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationContext;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.text.ParseException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*; 
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.xdp.erp.accounting.utils.ErrorUtil;
import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;
@Service
@Transactional
@Slf4j
public class FaTransHeaderService {

    public static final Integer CANCELED = 2;
    public static final Integer CANCEL = 1;


    private final FaTransHeaderRepo repo;

    private final FaTransDetailsRepo faTransDetailsRepo;

    private final CoElementRepo coElementRepo;

    private final GlTransDetailsRepo glTransDetailsRepo;

    private final GlTransHeaderRepo glTransHeaderRepo;

    private final ErpMdModuleService erpMdModuleService;

    private final CreateInvoiceFormatService createInvoiceFormatService;

    private final GlTransHeaderService glTransHeaderService;

    private final AssetAccountingRepo assetAccountingRepo;

    private final AssetDeprHeaderRepo assetDeprHeaderRepo;

    private final AssetDeprDetailRepo assetDeprDetailRepo;

    private final AccountHistoryService accountHistoryService;

    private final ImportTransactionAPService importTransactionAPService;

    private final AssetDeprHistoryRepo assetDeprHistoryRepo;
    private final FaTransHeaderRepo faTransHeaderRepo;
    private final TransactionDefinition transactionDefinition;
    private final WorkflowService workflowService;
    private final WorkflowConfigRepo workflowConfigRepo;
    private final RunningImportRepo runningImportRepo;


    private static final String transactionTypeCode = "AA01";
    private static final String accountCredit = "21109000000";
    private final SupportService supportService;
    private final ApplicationContext applicationContext;


    public FaTransHeaderService(FaTransHeaderRepo repo, FaTransDetailsRepo faTransDetailsRepo, CoElementRepo coElementRepo, GlTransDetailsRepo glTransDetailsRepo, GlTransHeaderRepo glTransHeaderRepo, ErpMdModuleService erpMdModuleService, CreateInvoiceFormatService createInvoiceFormatService, GlTransHeaderService glTransHeaderService, AssetAccountingRepo assetAccountingRepo, AssetDeprHeaderRepo assetDeprHeaderRepo, AccountHistoryService accountHistoryService, ImportTransactionAPService importTransactionAPService, AssetDeprHistoryRepo assetDeprHistoryRepo, AssetDeprDetailRepo assetDeprDetailRepo, FaTransHeaderRepo faTransHeaderRepo, TransactionDefinition transactionDefinition, WorkflowService workflowService, WorkflowConfigRepo workflowConfigRepo, RunningImportRepo runningImportRepo, SupportService supportService, ApplicationContext applicationContext) {
        this.repo = repo;
        this.faTransDetailsRepo = faTransDetailsRepo;
        this.coElementRepo = coElementRepo;
        this.glTransDetailsRepo = glTransDetailsRepo;
        this.glTransHeaderRepo = glTransHeaderRepo;
        this.erpMdModuleService = erpMdModuleService;
        this.createInvoiceFormatService = createInvoiceFormatService;
        this.glTransHeaderService = glTransHeaderService;
        this.assetAccountingRepo = assetAccountingRepo;
        this.assetDeprHeaderRepo = assetDeprHeaderRepo;
        this.accountHistoryService = accountHistoryService;
        this.importTransactionAPService = importTransactionAPService;
        this.assetDeprHistoryRepo = assetDeprHistoryRepo;
        this.assetDeprDetailRepo = assetDeprDetailRepo;
        this.faTransHeaderRepo = faTransHeaderRepo;
        this.transactionDefinition = transactionDefinition;
        this.workflowService = workflowService;
        this.workflowConfigRepo = workflowConfigRepo;
        this.runningImportRepo = runningImportRepo;
        this.supportService = supportService;
        this.applicationContext = applicationContext;
    }

    public String generateCode(Long cid, String uid, Instant date) {
        return supportService.generateCode(
                cid, uid,
                ConstantsAccounting.EntityType.gl_trans_header,
                null, date
        );
    }

    public Page<Map<String, Object>> search(Long cid, String uid, String search, String transactionTypeIds, String transactionStages, Instant fromDocDate, Instant toDocDate, Instant fromPostingDate, Instant toPostingDate, Integer statusWork, BigDecimal fromAmount, BigDecimal toAmount, Pageable pageable) {

        var transactionTypeIdsToQuery = new ArrayList<Long>();
        var transactionStagesToQuery = new ArrayList<Integer>();

        for (String x : transactionTypeIds.split(",")) {
            transactionTypeIdsToQuery.add(Long.parseLong(x));
        }

        for (String x : transactionStages.split(",")) {
            transactionStagesToQuery.add(Integer.parseInt(x));
        }

        if (toDocDate != null) {
            toDocDate = toDocDate.plus(1, ChronoUnit.DAYS
            );
        }

        if (toPostingDate != null) {
            toPostingDate = toPostingDate.plus(
                    1, ChronoUnit.DAYS);
        }

        return repo.search(cid, StringUtils.lowerCase(search), transactionTypeIdsToQuery, transactionStagesToQuery, fromDocDate, toDocDate, fromPostingDate, toPostingDate, Constants.FUNC_TYPE.tool_allocation.v(), statusWork, uid, fromAmount, toAmount, pageable);
    }

    public Page<FaDocumentDTO> searchAllDocument(Long cid, String uid, String search, String transactionTypeIds, String transactionStages, Instant fromDocDate, Instant toDocDate, Instant fromPostingDate, Instant toPostingDate, String assetTypes, Long assetId, Integer statusWork, BigDecimal fromAmount, BigDecimal toAmount, Pageable pageable) {

        var listFaDocument = new ArrayList<FaDocumentDTO>();

        var transactionTypeIdsToQuery = new ArrayList<Long>();
        var transactionStagesToQuery = new ArrayList<Integer>();
        var assetTypeIdsToQuery = new ArrayList<Integer>();

        for (String x : assetTypes.split(",")) {
            assetTypeIdsToQuery.add(Integer.parseInt(x));
        }

        if (assetTypeIdsToQuery.isEmpty()) {
            assetTypeIdsToQuery.add(0);
        }

        for (String x : transactionTypeIds.split(",")) {
            transactionTypeIdsToQuery.add(Long.parseLong(x));
        }

        for (String x : transactionStages.split(",")) {
            transactionStagesToQuery.add(Integer.parseInt(x));
        }

        if (toDocDate != null) {
            toDocDate = toDocDate.plus(1, ChronoUnit.DAYS
            );
        }

        if (toPostingDate != null) {toPostingDate = toPostingDate.plus(
                    1, ChronoUnit.DAYS
            );
        }

        List<Long> listAssetIds = new ArrayList<>();

        if (assetTypeIdsToQuery.contains(0)) {
            listAssetIds.add(0L);
        } else {
            listAssetIds = erpMdModuleService.listAssetIdsByAssetTypeIds(uid, cid, assetTypeIdsToQuery);
            if (listAssetIds.isEmpty()) {
                listAssetIds.add(0L);
            }
        }

        if (assetId != null) {
            listAssetIds = new ArrayList<>();
            listAssetIds.add(assetId);
        }
        var listFaTrans = repo.listByCompanyId(
        cid, search, transactionTypeIdsToQuery, transactionStagesToQuery, fromDocDate, toDocDate, fromPostingDate, toPostingDate, listAssetIds, statusWork, uid, fromAmount, toAmount);

        if (!listFaTrans.isEmpty()) {
            for (var faTransHeader : listFaTrans) {
                var faDocument = new FaDocumentDTO();

                faDocument = FaDocumentDTO.toDTOFromApTrans(faTransHeader.toDTO());
                faDocument.setOriginalCreditAmount(BigDecimal.ZERO);

                var listDetails = faTransDetailsRepo.findAllByCompanyIdAndFaTransHeaderIdAndStatus(cid, faTransHeader.getId(), Constants.ENTITY_ACTIVE);

                for (var paymentDetails : listDetails) {
                    if (Objects.equals(paymentDetails.getRecordType(), Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                        faDocument.setOriginalCreditAmount(faDocument.getOriginalCreditAmount().add(paymentDetails.getTransactionAmount()));
                    }
                }
                listFaDocument.add(faDocument);
            }
        }
        int start = (int) pageable.getOffset();
        final int end = Math.min((start + pageable.getPageSize()), listFaDocument.size());
        var activeList = listFaDocument.subList(start, end);

        List<String> docNumbers = new ArrayList<>();
        for (FaDocumentDTO item : activeList) {
            if (Objects.equals(item.getFuncType(), Constants.FUNC_TYPE.tool_allocation.v()) || Objects.equals(item.getFuncType(), Constants.FUNC_TYPE.asset_depreciation.v())) {
                docNumbers.add(item.getDocumentNumber());
            }
        }
        List<AssetDeprHeader> assetDeprHeaders = new ArrayList<>();
        if (!docNumbers.isEmpty()) {
            assetDeprHeaders = assetDeprHeaderRepo.findByCompanyIdAndDocumentNumberIn(cid, docNumbers);
        }
        for (FaDocumentDTO item : activeList) {
            if (Objects.equals(item.getFuncType(), Constants.FUNC_TYPE.tool_allocation.v()) || Objects.equals(item.getFuncType(), Constants.FUNC_TYPE.asset_depreciation.v())) {
                var assetDeprHeader = assetDeprHeaders.stream().filter(o -> o.getDocumentNumber().equals(item.getDocumentNumber())).findFirst().orElse(null);
                if (assetDeprHeader != null) {
                    item.setAssetDeprHeaderId(assetDeprHeader.getId());
                }
            }
        }
        var details = faTransDetailsRepo.findAllByCompanyIdAndFaTransHeaderIdInAndStatus(cid, activeList.stream().map(o -> o.getId()).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);
        List<Long> assetIds = new ArrayList<>();
        for (FaTransDetails item : details) {
            if (item.getAssetId() != null && !assetIds.contains(item.getAssetId())) {
                assetIds.add(item.getAssetId());
            }
        }
        List<AssetDTO> assets = new ArrayList<>();
        if (!assetIds.isEmpty()) {
            assets = erpMdModuleService.listAssetByIds(cid, uid, assetIds);
        }
        for (FaDocumentDTO item : activeList) {
            var _details = details.stream().filter(o -> o.getFaTransHeaderId().equals(item.getId())).collect(Collectors.toList());
            var _assets = assets.stream().filter(o -> _details.stream().anyMatch(x -> o.getId().equals(x.getAssetId()))).collect(Collectors.toList());
            item.setAssets(_assets);
        }

        final Page<FaDocumentDTO> result = new PageImpl<>(activeList, pageable, listFaDocument.size());
        for (var item : result.getContent()) {
            if (item.getCancelFromId() != null) {
                var cancelFrom = repo.findByCompanyIdAndId(cid, item.getCancelFromId()).orElse(null);
                if (cancelFrom != null) {
                    item.setDocumentCancel(cancelFrom.getDocumentNumber());
                }
            }
        }


        return result;
    }

    public FaTransHeaderDTO update(Long cid, String uid, Long id, CreateFaTransHeader request) {
        validateTransactionRequest(cid, uid, request);
        FaTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        var listItem = faTransDetailsRepo.findAllByCompanyIdAndFaTransHeaderIdAndStatus(cid, obj.getId(), Constants.ENTITY_ACTIVE);

        var listDetailsIds = new ArrayList<Long>();

        for (var item : listItem) {
            listDetailsIds.add(item.getId());
        }
        /**
         * update description in GlTransHeader
         **/
        GlTransHeader glTransHeader = glTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodIdAndStatus(
                cid,
                request.getDocumentNumber(),
                request.getPeriodId(),
                Constants.ENTITY_ACTIVE).orElse(new GlTransHeader());

        if (!glTransHeader.isNew()) {
            glTransHeader.setDescription(request.getDescription());
            glTransHeader.setUpdateBy(uid);
            glTransHeaderRepo.save(glTransHeader);
        }

        var listCo = coElementRepo.findByCompanyIdAndTransactionItemIdIn(cid, listDetailsIds);

        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        for (FaTransDetailsDTO faItem : request.getItems()) {
            //validate credit - debit = 0
            if (faItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                if (faItem.getLocalAmount() != null) {
                    debit = debit.add(faItem.getLocalAmount());
                }
            } else {
                if (faItem.getLocalAmount() != null) {
                    credit = credit.add(faItem.getLocalAmount());
                }
            }
        }
        if (debit.compareTo(BigDecimal.ZERO) == 0 || credit.compareTo(BigDecimal.ZERO) == 0) {
            throw new BusinessException(Constants.ValidationCode.debit_or_credit_is_zero);
        }
        if (debit.abs().subtract(credit.abs()).compareTo(BigDecimal.ZERO) != 0) {
            throw new BusinessException(Constants.ValidationCode.debit_and_credit_not_equal);
        }

        if (obj.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.draft.v())) {

            request.setDocumentNumber(obj.getDocumentNumber());

            MapperUtils.copyWithoutAudit(request, obj);

            //inactive items
            var inactiveIds = new ArrayList<Long>();
            for (var item : request.getItems()) {
                if (item.getId() != null) {
                    inactiveIds.add(item.getId());
                }
            }
            var listInactiveItems = faTransDetailsRepo.getInactiveFadetails(cid, obj.getId(), inactiveIds);
            for (var item : listInactiveItems) {
                item.setStatus(Constants.ENTITY_INACTIVE);
                item.setUpdateBy(uid);
                faTransDetailsRepo.save(item);
            }

            for (var itemDTO : request.getItems()) {

                var existItems = faTransDetailsRepo.findByCompanyIdAndId(cid, itemDTO.getId()).orElse(new FaTransDetails());
                if (existItems.isNew()) {
                    FaTransDetails item = FaTransDetails.of(cid, uid, itemDTO);
                    item.setFaTransHeaderId(obj.getId());

                    if (request.getPostingType() == null || request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) {
                        if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            if (item.getLocalAmount() != null) {
                                item.setLocalAmount(item.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                            if (item.getTransactionAmount() != null) {
                                item.setTransactionAmount(item.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                        }
                    } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) { //ghi dao
                        //RecordType 1 -> 2 || RecordType 2 -> 1
                        if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            item.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                            item.setLocalAmount(item.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            item.setTransactionAmount(item.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                        } else if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            item.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                        }

                    } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am
                        //RecordType 1 -> - || RecordType 2 -> +
                        if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            item.setLocalAmount(item.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            item.setTransactionAmount(item.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                        }
                    }

                    item.setCompanyId(cid);
                    item.setCreateBy(uid);
                    item.setUpdateBy(uid);
                    item.setStatus(Constants.ENTITY_ACTIVE);

                    CoElementDTO coElementDTO = CoElement.toDTOFromFaDetailsDTO(cid, uid, itemDTO);
                    CoElement coElement = CoElement.of(cid, uid, coElementDTO);

                    coElement.setCompanyId(cid);
                    coElement.setCreateBy(uid);
                    coElement.setUpdateBy(uid);
                    coElement.setStatus(Constants.ENTITY_ACTIVE);

                    if (itemDTO.getLocalAmount() != null) {
                        faTransDetailsRepo.save(item);
                        coElement.setTransactionItemId(item.getId());
                        coElementRepo.save(coElement);
                    }
                } else {
                    MapperUtils.copyWithoutAudit(itemDTO, existItems);
                    existItems.setCompanyId(cid);

                    if (request.getPostingType() == null || request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) {
                        if (existItems.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            if (existItems.getLocalAmount() != null) {
                                existItems.setLocalAmount(existItems.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                            if (existItems.getTransactionAmount() != null) {
                                existItems.setTransactionAmount(existItems.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                        }
                    } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) { //ghi dao
                        //RecordType 1 -> 2 || RecordType 2 -> 1
                        if (existItems.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            existItems.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                            existItems.setLocalAmount(existItems.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            existItems.setTransactionAmount(existItems.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                        } else if (existItems.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            existItems.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                        }

                    } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am
                        //RecordType 1 -> - || RecordType 2 -> +
                        if (existItems.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            existItems.setLocalAmount(existItems.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            existItems.setTransactionAmount(existItems.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                        }
                    }

                    existItems.setUpdateBy(uid);
                    existItems = faTransDetailsRepo.save(existItems);
                }

                for (var co : listCo) {
                    if (co.getTransactionItemId().equals(itemDTO.getId())) {
                        MapperUtils.copyWithoutAudit(itemDTO, co);
                        co.setUpdateBy(uid);
                        coElementRepo.save(co);
                        break;
                    }
                }

            }

        } else if (obj.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v()) || obj.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {

            obj.setReferenceDocument(request.getReferenceDocument());
            obj.setDescription(request.getDescription());

            for (var itemDTO : request.getItems()) {
                for (var item : listItem) {
                    if (item.getId().equals(itemDTO.getId())) {

                        MapperUtils.copyWithoutAudit(itemDTO, item);
                        item.setCompanyId(cid);
                        if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            if (item.getLocalAmount() != null) {
                                item.setLocalAmount(item.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                            if (item.getTransactionAmount() != null) {
                                item.setTransactionAmount(item.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                        }

                        item.setUpdateBy(uid);
                        item = faTransDetailsRepo.save(item);

                        /**
                         * Update GlItem description
                         */
                        GlTransDetails glTransDetails = glTransDetailsRepo.findByCompanyIdAndReferenceItemIdAndStatus(
                                cid, item.getId(), Constants.ENTITY_ACTIVE
                        ).orElse(null);
                        if (glTransDetails != null) {
                            glTransDetails.setDescription(item.getDescription());
                            glTransDetails.setUpdateBy(uid);
                            glTransDetailsRepo.save(glTransDetails);
                        }
                    }
                }
            }

        }

        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj.setCompanyId(cid);
        obj = repo.save(obj);

        return obj.toDTO();
    }

    public FaTransHeaderDTO markDelete(Long cid, String uid, Long id) {
        FaTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        return obj.toDTO();
    }

    public String deleteMulti(Long cid, String uid, DeleteDTO dto) {

        for (Long id : dto.getListIdToDelete()) {
            markDelete(cid, uid, id);
        }

        return "delete-success";
    }

    /**
     * find Account by id
     * cid : id of company update
     * search: String searchText
     **/
    public ExtendFaTransHeaderDTO findByCompanyIdAndId(Long cid, Long id) {

        FaTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElse(new FaTransHeader());
        var extendFaTransHeaderDTO = new ExtendFaTransHeaderDTO();
        MapperUtils.copy(obj.toDTO(), extendFaTransHeaderDTO);

        if (obj.getCancelFromId() != null) {
            repo.findByCompanyIdAndId(cid, obj.getCancelFromId()).ifPresent(cancelFrom -> extendFaTransHeaderDTO.setCancelFromDocumentNumber(cancelFrom.getDocumentNumber()));
        }
        Map<String, Object> workflowConfig = new HashMap<>();
        workflowConfig.put("refType", Constants.CLASS_NAME.FA.v());
        workflowConfig.put("refApp", Constants.APP_NAME);
        workflowConfig.put("refEntity", "fa_trans_header");
        workflowConfig.put("refId", id);
        extendFaTransHeaderDTO.setWorkflowConfig(workflowConfig);
        return extendFaTransHeaderDTO;
    }

    public List<Map<String, Object>> list(Long cid, String uid) {
        return repo.list(cid);
    }

    private void validateTransactionRequest(Long cid, String uid, CreateFaTransHeader request) {

        if (Objects.isNull(request.getAssetId())) {
            if (!Objects.equals(request.getFuncType(), Constants.FUNC_TYPE.asset_depreciation.v()) && !Objects.equals(request.getFuncType(), Constants.FUNC_TYPE.tool_allocation.v())) {
                 throw new BusinessException(Constants.ValidationCode.asset_id_is_null);
            }
        } else {
            List<FaTransHeader> existAssets = repo.findByCompanyIdAndAssetIdAndStatus(cid, request.getAssetId(), Constants.ENTITY_ACTIVE);
            var existAssetsWaitingApproveOrDraf = existAssets.stream().filter(o -> !Objects.equals(o.getId(), request.getId()) && (Objects.equals(o.getTransactionStage(), Constants.TRANSACTION_HEADER_STATUS.waiting.v()) || Objects.equals(o.getTransactionStage(), Constants.TRANSACTION_HEADER_STATUS.draft.v()))).collect(Collectors.toList());
            if (!existAssetsWaitingApproveOrDraf.isEmpty() && request.getId() == null) {
                var documents = existAssetsWaitingApproveOrDraf.stream().map(o -> o.getDocumentNumber()).collect(Collectors.toList());
                throw new BusinessException(errorMessage("approve_another_transaction_asset", String.join(", ", documents.stream().map(String::valueOf).toArray(String[]::new))));
            }
            if (Objects.equals(request.getFuncType(), Constants.FUNC_TYPE.asset_acquisition.v())) {
                var exitAssetAcquisition = existAssets.stream().filter(o -> (Objects.equals(o.getFuncType(), Constants.FUNC_TYPE.asset_retirement.v()) || Objects.equals(o.getFuncType(), Constants.FUNC_TYPE.asset_disposal.v())) && Objects.equals(o.getTransactionStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v())).collect(Collectors.toList());
                if (!exitAssetAcquisition.isEmpty()) {
                    throw new BusinessException(Constants.ValidationCode.retirement_disposal_another_transaction_asset);
                }
            }
        }

        if (Objects.isNull(request.getCurrencyId())) {
            throw new BusinessException(Constants.ValidationCode.currency_is_null);
        }
        if (Objects.isNull(request.getPostingDate())) {
            throw new BusinessException(Constants.ValidationCode.posting_date_is_null);
        }
        if (Objects.isNull(request.getDocDate())) {
            throw new BusinessException(Constants.ValidationCode.doc_date_is_null);
        }
        if (Objects.isNull(request.getSobId())) {
            throw new BusinessException(Constants.ValidationCode.sob_id_is_null);
        }
        if (Objects.isNull(request.getPeriodId())) {
            throw new BusinessException(Constants.ValidationCode.period_id_is_null);
        }
        if (request.getExchangeRate() == null) {
            throw new BusinessException(Constants.ValidationCode.exchange_rate_is_null);
        }
        if (Objects.isNull(request.getCancelStatus())) {
            throw new BusinessException(Constants.ValidationCode.cancel_status_is_null);
        }
        //moduleId
        if (Objects.isNull(request.getModuleId())) {
            throw new BusinessException(Constants.ValidationCode.module_id_is_null);
        }

        //postingType
        if (Objects.isNull(request.getPostingType())) {
            //        Phân bổ không require
        } else {
            List<ExtendPeriodDTO> periodDTO = erpMdModuleService.getPeriodByIdAndModuleId(cid, uid, request.getPeriodId(), request.getModuleId());

            for (var item : periodDTO) {
                if (!item.getIsOpen()) {
                    throw new BusinessException(Constants.ValidationCode.period_is_not_open);
                }
            }
        }

        //getBaseCurrency
        ExchangeRateDTO baseExchangeRate = erpMdModuleService.getBaseExchangeRate(cid, uid);

        Set<Long> listAccountIds = new HashSet<Long>();
        for (var item : request.getItems()) {
            if (item.getAccountId() != null) {
                listAccountIds.add(item.getAccountId());
            } else {
                throw new BusinessException(Constants.ValidationCode.account_id_is_null);
            }
        }
        List<ErpAccountDTO> accountIds = erpMdModuleService.listAccountByIds(cid, uid, listAccountIds);

        for (var accountId : accountIds) {
            if (accountId.getCurrencyId().equals(baseExchangeRate.getFromCurrency())) {
                continue;
            } else {
                if (accountId.getCurrencyId().equals(request.getCurrencyId())) {
                    continue;
                } else {
                    throw new BusinessException(Constants.ValidationCode.currency_account_not_equals_currency_transaction);
                }
            }
        }

        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        for (FaTransDetailsDTO faItem : request.getItems()) {
            //validate credit - debit = 0
            if (faItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                if (faItem.getTransactionAmount() != null) {
                    debit = debit.add(faItem.getTransactionAmount());
                }
            } else {
                if (faItem.getTransactionAmount() != null) {
                    credit = credit.add(faItem.getTransactionAmount());
                }
            }
        }
        if (debit.abs().subtract(credit.abs()).compareTo(BigDecimal.ZERO) != 0) {
            throw new BusinessException(Constants.ValidationCode.debit_and_credit_not_equal);
        }
    }

    public FaTransHeaderDTO createSingleFaTransHeader(Long cid, String uid, CreateFaTransHeader request, SalePersonDTO salePersonDTO) {

        FaTransHeader obj = FaTransHeader.of(cid, uid, request);

        if (salePersonDTO == null) {
            salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);
        }
        if (request.getTransactionStage() == null) {
            request.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        }

        obj.setSalePersonId(salePersonDTO.getId());
        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj.setType("FA");
        obj = repo.save(obj);

        if (request.getDocumentNumber() == null || request.getDocumentNumber().isEmpty()) {
            String generatedCode = generateCode(cid, uid, obj.getPostingDate());
            obj.setDocumentNumber(generatedCode);
        }

        obj = repo.save(obj);

        return obj.toDTO();
    }

    private boolean hasCoElement(CoElement coElement) {
        return hasValue(coElement.getSegment01()) || hasValue(coElement.getSegment02()) ||
                hasValue(coElement.getSegment03()) || hasValue(coElement.getSegment04()) ||
                hasValue(coElement.getSegment05()) || hasValue(coElement.getSegment06()) ||
                hasValue(coElement.getSegment07()) || hasValue(coElement.getSegment08()) ||
                hasValue(coElement.getSegment09()) || hasValue(coElement.getSegment10());
    }

    private boolean hasValue(Long segment) {
        return segment != null && segment != 0;
    }
    public FaTransHeaderDTO createList(Long cid, String uid, @NotNull List<CreateFaTransHeader> request) {
        List<Long> assetIds = request.stream()
                .map(CreateFaTransHeader::getAssetId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        TransactionTypeDTO transactionTypeDTO = erpMdModuleService.findTransactionTypeByCode(cid, uid, transactionTypeCode);
        List<AssetDTO> assetDTOs = erpMdModuleService.listAssetByIds(cid, uid, assetIds);
        List<AssetGroupDTO> assetGroupDTOS = erpMdModuleService.getAllAssetGroup(cid, uid);
        List<AccountChartDTO> accountChartDTOS = erpMdModuleService.getAccountChartDTOs(cid, uid);
        ErpAccountDTO accountCreditDTO = erpMdModuleService.findByIntermediaryAccount(cid, uid);
//        DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, transactionTypeDTO.getDocumentTypeId());
        if (accountCreditDTO == null) {
            log.warn("Account not found for code: {}", accountCredit);
            return null;
        }
        List<CreateFaTransHeader> createFaTransHeaderList = new ArrayList<>();
        for (CreateFaTransHeader createFaTransHeader : request) {
            AssetDTO assetDTO = assetDTOs.stream()
                    .filter(asset -> Objects.equals(asset.getId(), createFaTransHeader.getAssetId()))
                    .findFirst()
                    .orElse(null);
            if (assetDTO == null) {
                continue;
            }
            Long assetGroupId = assetDTO.getAssetGroupId();
            AssetGroupDTO assetGroupDTO = assetGroupDTOS.stream()
                    .filter(group -> Objects.equals(group.getId(), assetGroupId))
                    .findFirst()
                    .orElse(null);
            if (assetGroupDTO == null) {
                log.warn("Asset Group not found for id: {}", assetGroupId);
                continue;
            }
            AccountChartDTO accountChartDTO = accountChartDTOS.stream()
                    .filter(ac -> Objects.equals(ac.getId(), assetGroupDTO.getCoaId()))
                    .findFirst()
                    .orElse(null);
            if (accountChartDTO == null) {
                log.warn("Account Chart not found for id: {}", assetGroupDTO.getCoaId());
                continue;
            }
            createFaTransHeader.setCreateBy(uid);
            createFaTransHeader.setDescription("ReSync from SCM");
            createFaTransHeader.setTransactionTypeId(transactionTypeDTO.getId());
            createFaTransHeader.setDocumentTypeId(transactionTypeDTO.getDocumentTypeId());
//            createFaTransHeader.setInvoiceFormatId(documentTypeDTO.getInvoiceFormatId());
            createFaTransHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
            createFaTransHeader.setFuncType(Constants.FUNC_TYPE.asset_acquisition.v());
            createFaTransHeader.setSobId(accountChartDTO.getSobId());
            createFaTransHeader.setModuleId(Constants.MODULE_ID.FA.v());
            createFaTransHeader.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
            createFaTransHeader.setCancelStatus(0);
            FaTransDetailsDTO detailsDTODebit = new FaTransDetailsDTO();
            detailsDTODebit.setDescription(createFaTransHeader.getDescription());
            if (createFaTransHeader.getTransactionAmount() == null) {
                log.warn("Transaction Amount is null for asset id: {}", assetDTO.getId());
                continue;
            }
            detailsDTODebit.setTransactionAmount(createFaTransHeader.getTransactionAmount());
            detailsDTODebit.setLocalAmount(createFaTransHeader.getTransactionAmount().multiply(createFaTransHeader.getExchangeRate() != null ? createFaTransHeader.getExchangeRate() : BigDecimal.ONE));
            detailsDTODebit.setAccountId(assetGroupDTO.getValueAccount());
            detailsDTODebit.setRecordType(1);
            detailsDTODebit.setIndexItem(1);

            FaTransDetailsDTO detailsDTOCredit = new FaTransDetailsDTO();
            detailsDTOCredit.setAccountId(accountCreditDTO.getId());
            detailsDTOCredit.setDescription(createFaTransHeader.getDescription());
            detailsDTOCredit.setTransactionAmount(detailsDTODebit.getTransactionAmount());
            detailsDTOCredit.setLocalAmount(detailsDTODebit.getLocalAmount());
            detailsDTOCredit.setRecordType(2);
            detailsDTOCredit.setIndexItem(2);
            List<FaTransDetailsDTO> items = new ArrayList<>();
            items.add(detailsDTODebit);
            items.add(detailsDTOCredit);
            createFaTransHeader.setItems(items);
            createFaTransHeaderList.add(createFaTransHeader);
        }
        for (CreateFaTransHeader createFaTransHeader : createFaTransHeaderList) {
            create(cid, uid, createFaTransHeader);
        }
        return null;
    }

    public ImportModelResponse<CreateFaTransHeader> validateImport(Long cid, String uid, List<CreateFaTransHeader> requests) {
        if (CollectionUtils.isEmpty(requests)) throw new BusinessException(AppConstants.ValidationCode.data_not_found);
        int line = 1;
        int duplicate = 0;
        List<CreateFaTransHeader> listValid = new ArrayList<>();
        List<CreateFaTransHeader> listInValid = new ArrayList<>();
        List<CreateFaTransHeader> listDuplicate = new ArrayList<>();
        //getBaseCurrency
        ExchangeRateDTO baseExchangeRate = erpMdModuleService.getBaseExchangeRate(cid, uid);
        Set<Long> ListIds = new HashSet<>();
        requests.forEach(request ->{
            if (request.getItems() != null && !request.getItems().isEmpty()) {
                for (var item : request.getItems()) {
                    if (item.getAccountId() != null) {
                        ListIds.add(item.getAccountId());
                    }
                }
            }
        });
        List<ErpAccountDTO> ErpAccountDTOList = erpMdModuleService.listAccountByIds(cid, uid, ListIds);
        for (CreateFaTransHeader request : requests) {
            boolean valid = true;
            List<String> fieldErrs = new ArrayList<>();
            List<String> errMessages = new ArrayList<>();
            if (Objects.isNull(request.getAssetId())) {
                if (!Objects.equals(request.getFuncType(), Constants.FUNC_TYPE.asset_depreciation.v()) && !Objects.equals(request.getFuncType(), Constants.FUNC_TYPE.tool_allocation.v())) {
                    valid = false;
                    fieldErrs.add("assetId");
                    errMessages.add("asset_id_is_null");
                }
            } else {
                List<FaTransHeader> existAssets = repo.findByCompanyIdAndAssetIdAndStatus(cid, request.getAssetId(), Constants.ENTITY_ACTIVE);
                var existAssetsWaitingApproveOrDraf = existAssets.stream().filter(o -> !Objects.equals(o.getId(), request.getId()) && (Objects.equals(o.getTransactionStage(), Constants.TRANSACTION_HEADER_STATUS.waiting.v()) || Objects.equals(o.getTransactionStage(), Constants.TRANSACTION_HEADER_STATUS.draft.v()))).collect(Collectors.toList());
                if (!existAssetsWaitingApproveOrDraf.isEmpty() && request.getId() == null) {
                    var documents = existAssetsWaitingApproveOrDraf.stream().map(o -> o.getDocumentNumber()).collect(Collectors.toList());
                    valid = false;
                    fieldErrs.add("assetId");
                    errMessages.add(errorMessage("approve_another_transaction_asset", String.join(", ", documents.stream().map(String::valueOf).toArray(String[]::new))));
                }
                if (Objects.equals(request.getFuncType(), Constants.FUNC_TYPE.asset_acquisition.v())) {
                    var exitAssetAcquisition = existAssets.stream().filter(o -> (Objects.equals(o.getFuncType(), Constants.FUNC_TYPE.asset_retirement.v()) || Objects.equals(o.getFuncType(), Constants.FUNC_TYPE.asset_disposal.v())) && Objects.equals(o.getTransactionStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v())).collect(Collectors.toList());
                    if (!exitAssetAcquisition.isEmpty()) {
                        valid = false;
                        fieldErrs.add("assetId");
                        errMessages.add("retirement_disposal_another_transaction_asset");
                    }
                }
            }
//            if (Objects.isNull(request.getDocumentTypeId())) {
//                valid = false;
//                fieldErrs.add("documentTypeId");
//                errMessages.add("document_type_id_is_null");
//            }
            if (Objects.isNull(request.getCurrencyId())) {
                valid = false;
                fieldErrs.add("currencyId");
                errMessages.add("currency_is_null");
            }
            if (Objects.isNull(request.getPostingDate())) {
                valid = false;
                fieldErrs.add("postingDate");
                errMessages.add("posting_date_is_null");
            }
            if (Objects.isNull(request.getDocDate())) {
                valid = false;
                fieldErrs.add("docDate");
                errMessages.add("doc_date_is_null");
            }
            if (Objects.isNull(request.getSobId())) {
                valid = false;
                fieldErrs.add("sobId");
                errMessages.add("sob_id_is_null");
            }
            if (Objects.isNull(request.getPeriodId())) {
                valid = false;
                fieldErrs.add("periodId");
                errMessages.add("period_id_is_null");
            }
            if (request.getExchangeRate() == null) {
                valid = false;
                fieldErrs.add("exchangeRate");
                errMessages.add("exchange_rate_is_null");
            }
            if (Objects.isNull(request.getCancelStatus())) {
                valid = false;
                fieldErrs.add("cancelStatus");
                errMessages.add("cancel_status_is_null");
            }
            //moduleId
            if (Objects.isNull(request.getModuleId())) {
                valid = false;
                fieldErrs.add("moduleId");
                errMessages.add("module_id_is_null");
            }

            Set<Long> listAccountIds = new HashSet<Long>();
            for (var item : request.getItems()) {
                if (item.getAccountId() != null) {
                    listAccountIds.add(item.getAccountId());
                } else {
                    valid = false;
                    fieldErrs.add("accountId");
                    errMessages.add("account_id_is_null");
                }
            }
            List<ErpAccountDTO> accountIds = ErpAccountDTOList.stream()
                    .filter(account -> listAccountIds.contains(account.getId()))
                    .toList();

            for (var accountId : accountIds) {
                if (accountId.getCurrencyId().equals(baseExchangeRate.getFromCurrency())) {
                    continue;
                } else {
                    if (accountId.getCurrencyId().equals(request.getCurrencyId())) {
                        continue;
                    } else {
                        valid = false;
                        fieldErrs.add("accountId");
                        errMessages.add("currency-account-not-equals-currency-transaction");
                    }
                }
            }

            BigDecimal debit = BigDecimal.ZERO;
            BigDecimal credit = BigDecimal.ZERO;
            for (FaTransDetailsDTO faItem : request.getItems()) {
                //validate credit - debit = 0
                if (faItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    if (faItem.getTransactionAmount() != null) {
                        debit = debit.add(faItem.getTransactionAmount());
                    }
                } else {
                    if (faItem.getTransactionAmount() != null) {
                        credit = credit.add(faItem.getTransactionAmount());
                    }
                }
            }
            if (debit.abs().subtract(credit.abs()).compareTo(BigDecimal.ZERO) != 0) {
                valid = false;
                fieldErrs.add("debit_credit");
                errMessages.add("debit_and_credit_not_equal");
            }
            request.setFieldErrors(fieldErrs);
            request.setErrorMessage(errMessages);
            line++;

            if (valid) {
                listValid.add(request);
            } else {
                listInValid.add(request);
            }
        }
        ImportModelResponse<CreateFaTransHeader> response = new ImportModelResponse<>();
        response.setListInvalid(listInValid);
        response.setListValid(listValid);
        response.setListDuplicate(listDuplicate);
        response.setCountDuplicate(duplicate);
        return response;
    }

    @Transactional
    public List<CreateFaTransHeader> importFa(Long cid, String uid, List<CreateFaTransHeader> requests) {
        List<FaTransHeaderDTO> results = new ArrayList<>();
        List<FaTransHeader> savedHeaders = new ArrayList<>();
        List<FaTransDetails> savedDetails = new ArrayList<>();
        Long salePersonId = null;
        //create transaction header
        if (!uid.equals("system")) {
            ExtendSalePersonDTO salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);
            salePersonId = salePersonDTO.getId();
        } else {
            salePersonId = 1L;
        }
        for (CreateFaTransHeader request : requests) {
            request.setSalePersonId(salePersonId);
            FaTransImport glByImport = createFaByImport(cid, uid, request, false);
            FaTransHeader glTransHeader = glByImport.getFaTransHeader();
            if (glTransHeader != null) {
                savedHeaders.add(glTransHeader);
            }
            List<FaTransDetails> glTransDetails = glByImport.getFaTransDetails();
            if (glTransDetails != null && !glTransDetails.isEmpty()) {
                savedDetails.addAll(glTransDetails);
            }
        }
        List<FaTransHeader> glTransHeaders = runningImportRepo.insertOrUpdateFaTrans(cid, uid, savedHeaders);
        List<FaTransDetails> glTransDetails = runningImportRepo.insertOrUpdateFaTransDetails(cid, uid, savedDetails);
        return requests;
    }

    public FaTransImport createFaByImport(Long cid, String uid, CreateFaTransHeader request, boolean postFm) {
        FaTransImport mapResult = new FaTransImport();
        List<FaTransDetails> listDetails = new ArrayList<>();
        if (request.getTransactionTypeId() == null) {
            AutoFieldDetailDTO autoFieldDetailDTO = getAutoFieldDetail(cid, uid, request.getFuncType());
            request.setTransactionTypeId(autoFieldDetailDTO.getTransactionTypeId());
        }

        FaTransHeader obj = FaTransHeader.of(cid, uid, request);
        if (request.getTransactionStage() == null) {
            request.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        }
        obj.setCompanyId(cid);
        obj.setId(SnowflakeId.getInstance().nextId());
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj.setType("FA");
        obj.setFuncType(14);
        if (request.getDocumentNumber() == null || request.getDocumentNumber().isEmpty()) {
//            var invoiceFormatLog = createInvoiceFormatService.create(cid, uid, obj.getId(), request.getInvoiceFormatId());
//            obj.setDocumentNumber(invoiceFormatLog.getNumberRange());
            String documentNumber = generateCode(cid, uid, obj.getPostingDate());
            obj.setDocumentNumber(documentNumber);
        }

        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        for (FaTransDetailsDTO faItem : request.getItems()) {
            //validate credit - debit = 0
            if (faItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                if (faItem.getTransactionAmount() != null) {
                    debit = debit.add(faItem.getTransactionAmount());
                }
            } else {
                if (faItem.getTransactionAmount() != null) {
                    credit = credit.add(faItem.getTransactionAmount());
                }
            }
        }
        if (debit.compareTo(BigDecimal.ZERO) == 0 || credit.compareTo(BigDecimal.ZERO) == 0) {
            throw new BusinessException(Constants.ValidationCode.debit_or_credit_is_zero);
        }
        if (debit.subtract(credit).compareTo(BigDecimal.ZERO) != 0) {
            throw new BusinessException(Constants.ValidationCode.debit_and_credit_not_equal);
        }

        List<FaTransDetails> listFaDetails = new ArrayList<>();

        for (var item : request.getItems()) {
            item.setFaTransHeaderId(obj.getId());

            FaTransDetails transDetail = FaTransDetails.of(cid, uid, item);
            item.setIsAuto(true);
            item.setIndexItem(item.getIndexItem());
            if (obj.getAssetId() != null) {
                transDetail.setAssetId(obj.getAssetId());
            }
            /**
             * create items from new transaction
             **/

            if (request.getPostingType() == null || request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) {

                if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {

                    if (transDetail.getLocalAmount() != null) {
                        if (transDetail.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                            transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                        }
                    }

                    if (transDetail.getTransactionAmount() != null) {
                        transDetail.setTransactionAmount(transDetail.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                }

            }

            transDetail.setCompanyId(cid);
            transDetail.setCreateBy(uid);
            transDetail.setUpdateBy(uid);
            transDetail.setStatus(Constants.ENTITY_ACTIVE);
            transDetail.setId(SnowflakeId.getInstance().nextId());
            transDetail.setIsAuto(true);
            listFaDetails.add(transDetail);
        }

//        DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, request.getDocumentTypeId());
        // create printFormatLog
//        PrintFormatLogDTO printFormatLogDTO = new PrintFormatLogDTO();
//        printFormatLogDTO.setHeaderTransId(obj.getId());
//        printFormatLogDTO.setPrintFormatId(documentTypeDTO.getPrintFormatId());
//        printFormatLogDTO.setPostingDate(request.getPostingDate());
//        var printFormatLog = erpMdModuleService.createPrintFormatLog(cid, uid, printFormatLogDTO);
//        obj.setPrintFormatNumber(printFormatLog.getFormat());
        mapResult.setFaTransHeader(obj);
        mapResult.setFaTransDetails(listFaDetails);
        return mapResult;
    }

        public FaTransHeaderDTO create(Long cid, String uid, CreateFaTransHeader request) {
        validateTransactionRequest(cid, uid, request);

        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);
        if (salePersonDTO.getCompanyCodeStatus().equals(Constants.ENTITY_INACTIVE)) {
            throw new BusinessException(Constants.ValidationCode.company_code_is_inactive);
        }

        if (request.getTransactionTypeId() == null) {
            AutoFieldDetailDTO autoFieldDetailDTO = getAutoFieldDetail(cid, uid, request.getFuncType());
            request.setTransactionTypeId(autoFieldDetailDTO.getTransactionTypeId());
        }

        FaTransHeaderDTO faTransHeaderDTO = FaTransHeader.toDTOFromFaTransHeader(cid, uid, request);
        var result = createSingleFaTransHeader(cid, uid, request, salePersonDTO);

        var listAccountByType = erpMdModuleService.listAccountIds(cid, uid, "1,2,3"); //type of account

        var listAccountIdType1 = new ArrayList<Long>();
        var listAccountIdType2 = new ArrayList<Long>();
        var listAccountIdType3 = new ArrayList<Long>();

        for (var erpAccountDTO : listAccountByType) {

            if (erpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_REVENUE_COST)) {
                listAccountIdType1.add(erpAccountDTO.getId());
            }

            if (erpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_BALANCE_SHEET)) {
                listAccountIdType2.add(erpAccountDTO.getId());
            }

            if (erpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_EXPENSE_ITEM)) {
                listAccountIdType3.add(erpAccountDTO.getId());
            }

        }

        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        for (FaTransDetailsDTO faItem : request.getItems()) {
            //validate credit - debit = 0
            if (faItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                if (faItem.getTransactionAmount() != null) {
                    debit = debit.add(faItem.getTransactionAmount());
                }
            } else {
                if (faItem.getTransactionAmount() != null) {
                    credit = credit.add(faItem.getTransactionAmount());
                }
            }
        }
        if (debit.compareTo(BigDecimal.ZERO) == 0 || credit.compareTo(BigDecimal.ZERO) == 0) {
            throw new BusinessException(Constants.ValidationCode.debit_or_credit_is_zero);
        }
        if (debit.subtract(credit).compareTo(BigDecimal.ZERO) != 0) {
            throw new BusinessException(Constants.ValidationCode.debit_and_credit_not_equal);
        }

        List<FaTransDetails> listFaDetails = new ArrayList<>();

        for (var item : request.getItems()) {
            item.setFaTransHeaderId(result.getId());

            FaTransDetails transDetail = FaTransDetails.of(cid, uid, item);
            if (result.getAssetId() != null) {
                transDetail.setAssetId(result.getAssetId());
            }
            /**
             * create items from new transaction
             **/

            if (request.getPostingType() == null || request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) {

                if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {

                    if (transDetail.getLocalAmount() != null) {
                        if (transDetail.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                            transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                        }
                    }

                    if (transDetail.getTransactionAmount() != null) {
                        transDetail.setTransactionAmount(transDetail.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                }

            }

            /**
             * create items from old transaction
             **/

            else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) { //ghi dao

                transDetail.setRecordType(transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT) ? Constants.TRANSACTION_RECORD_TYPE_DEBIT : Constants.TRANSACTION_RECORD_TYPE_CREDIT);

                if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                    transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                    transDetail.setTransactionAmount(transDetail.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                }

            } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am

                if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                    transDetail.setTransactionAmount(transDetail.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                }

            }

            transDetail.setCompanyId(cid);
            transDetail.setCreateBy(uid);
            transDetail.setUpdateBy(uid);
            transDetail.setStatus(Constants.ENTITY_ACTIVE);

            CoElementDTO coElementDTO = CoElement.toDTOFromFaDetailsDTO(cid, uid, item);
            CoElement coElement = CoElement.of(cid, uid, coElementDTO);

            coElement.setCompanyId(cid);
            coElement.setCreateBy(uid);
            coElement.setUpdateBy(uid);
            coElement.setStatus(Constants.ENTITY_ACTIVE);


            if (transDetail.getLocalAmount() != null) {
                if (transDetail.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                    transDetail = faTransDetailsRepo.save(transDetail);

                    listFaDetails.add(transDetail);

                    if (hasCoElement(MapperUtils.map(coElementDTO, CoElement.class))) {
                        if (listAccountIdType1.contains(transDetail.getAccountId()) || listAccountIdType3.contains(transDetail.getAccountId())) {
                            coElement.setTransactionItemId(transDetail.getId());
                            coElementRepo.save(coElement);
                        }
                    }
                }
            }
        }

//        DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, request.getDocumentTypeId());
//        // create printFormatLog
//        PrintFormatLogDTO printFormatLogDTO = new PrintFormatLogDTO();
//        printFormatLogDTO.setHeaderTransId(result.getId());
//        printFormatLogDTO.setPrintFormatId(documentTypeDTO.getPrintFormatId());
//        printFormatLogDTO.setPostingDate(request.getPostingDate());
//        var printFormatLog = erpMdModuleService.createPrintFormatLog(cid, uid, printFormatLogDTO);

        Optional<FaTransHeader> optionalFaTransHeader = repo.findById(result.getId());
//        if (optionalFaTransHeader.isPresent()) {
//            optionalFaTransHeader.get().setPrintFormatNumber(printFormatLog.getFormat());
//        }

        repo.save(optionalFaTransHeader.get());
//        result.setPrintFormatNumber(printFormatLog.getFormat());


        if (request.getTransactionStage() == Constants.TRANSACTION_HEADER_STATUS.approved.v()) {

            var transHeaderDTO = FaTransHeaderDTO.toGlTransHeaderDTO(result);
            transHeaderDTO.setExchangeRate(result.getExchangeRate());
            transHeaderDTO.setFuncId(result.getId());

            List<GlTransDetailsDTO> listGlDetails = new ArrayList<>();

            for (var faToGlItem : listFaDetails) {
                var itemGL = FaTransDetailsDTO.toGlTransDetailsDTO(faToGlItem, transHeaderDTO);
                itemGL.setReferenceItemId(faToGlItem.getAssetId() != null ? faToGlItem.getAssetId() : faToGlItem.getId());
                itemGL.setTransactionAmount(itemGL.getTransactionAmount());
                itemGL.setLocalAmount(itemGL.getLocalAmount());
                listGlDetails.add(itemGL);
            }

            transHeaderDTO.setItems(listGlDetails);

            glTransHeaderService.createGeneralLedgerByFA(cid, uid, transHeaderDTO);
        }

        //        Create WF with case submit
        if (Objects.equals(result.getTransactionStage(), Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
            String locale = LocaleContextHolder.getLocale().toString();
            faTransHeaderDTO.setLocale(locale);
            sendRequest(cid, result.getId(), uid, Constants.TRANSACTION_HEADER_STATUS.waiting.v(), faTransHeaderDTO, null);
        }


        return result;
    }

    private AutoFieldDetailDTO getAutoFieldDetail(Long cid, String uid, Integer functionType) {
        List<AutoFieldDTO> autoFieldDTOs = erpMdModuleService.getAutoFieldByModuleIdAndFuncType(cid, uid,
                Constants.MODULE_ID.FA.v(), functionType);
        if ((autoFieldDTOs == null || autoFieldDTOs.isEmpty())) {
            throw new BusinessException(Constants.ValidationCode.auto_field_not_found);
        }

        AutoFieldDetailDTO autoFieldDetailDTO = autoFieldDTOs.stream().findFirst().orElse(new AutoFieldDTO())
                .getItems().stream().filter(x -> x.getModuleId().equals(Constants.MODULE_ID.GL.v()))
                .findFirst().orElse(new AutoFieldDetailDTO());

        return autoFieldDetailDTO;
    }

    public FaTransHeaderDTO createForImport(Long cid, String uid, CreateFaTransHeader request,
                                            SalePersonDTO salePersonDTO) {

        FaTransHeaderDTO faTransHeaderDTO = FaTransHeader.toDTOFromFaTransHeader(cid, uid, request);
        var result = createSingleFaTransHeader(cid, uid, request, salePersonDTO);

        for (var item : request.getItems()) {
            item.setFaTransHeaderId(result.getId());

            FaTransDetails transDetail = FaTransDetails.of(cid, uid, item);

            if (request.getPostingType() == null || request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) {

                if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {

                    if (transDetail.getLocalAmount() != null) {
                        if (transDetail.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                            transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                        }
                    }

                    if (transDetail.getTransactionAmount() != null) {
                        transDetail.setTransactionAmount(transDetail.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                }

            } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) { //ghi dao

                transDetail.setRecordType(transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT) ? Constants.TRANSACTION_RECORD_TYPE_DEBIT : Constants.TRANSACTION_RECORD_TYPE_CREDIT);

                if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                    transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                    transDetail.setTransactionAmount(transDetail.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                }

            } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am

                if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                    transDetail.setTransactionAmount(transDetail.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                }

            }

            transDetail.setCompanyId(cid);
            transDetail.setCreateBy(uid);
            transDetail.setUpdateBy(uid);
            transDetail.setStatus(Constants.ENTITY_ACTIVE);

            CoElementDTO coElementDTO = CoElement.toDTOFromFaDetailsDTO(cid, uid, item);
            CoElement coElement = CoElement.of(cid, uid, coElementDTO);

            coElement.setCompanyId(cid);
            coElement.setCreateBy(uid);
            coElement.setUpdateBy(uid);
            coElement.setStatus(Constants.ENTITY_INACTIVE);
        }
        return result;
    }

    public void createGlForImport(Long cid, String uid, FaTransHeaderDTO faTransHeader,
                                  ExtendSalePersonDTO salePersonDTO,
                                  Set<Long> accountRevenueCost,
                                  Set<Long> accountExpense) {
        var transHeaderDTO = FaTransHeaderDTO.toGlTransHeaderDTO(faTransHeader);
        transHeaderDTO.setExchangeRate(faTransHeader.getExchangeRate());
        transHeaderDTO.setFuncId(faTransHeader.getId());

        if (faTransHeader.getFuncType() != null) {
            if (faTransHeader.getFuncType().equals(Constants.FUNC_TYPE.asset_acquisition.v())) {
                transHeaderDTO.setFuncType(Constants.FUNC_TYPE.asset_acquisition.v());
            } else if (faTransHeader.getFuncType().equals(Constants.FUNC_TYPE.asset_disposal.v())) {
                transHeaderDTO.setFuncType(Constants.FUNC_TYPE.asset_disposal.v());
            } else if (faTransHeader.getFuncType().equals(Constants.FUNC_TYPE.asset_group_transfer.v())) {
                transHeaderDTO.setFuncType(Constants.FUNC_TYPE.asset_group_transfer.v());
            } else if (faTransHeader.getFuncType().equals(Constants.FUNC_TYPE.asset_retirement.v())) {
                transHeaderDTO.setFuncType(Constants.FUNC_TYPE.asset_retirement.v());
            } else if (faTransHeader.getFuncType().equals(Constants.FUNC_TYPE.asset_revaluation.v())) {
                transHeaderDTO.setFuncType(Constants.FUNC_TYPE.asset_revaluation.v());
            }
        }

        var listFaDetails = faTransDetailsRepo.findAllByCompanyIdAndFaTransHeaderIdAndStatus(cid, faTransHeader.getId(), Constants.ENTITY_ACTIVE);
        List<GlTransDetailsDTO> listGlDetails = new ArrayList<>();

        for (var faToGlItem : listFaDetails) {
            var itemGL = FaTransDetailsDTO.toGlTransDetailsDTO(faToGlItem, transHeaderDTO);
            itemGL.setReferenceItemId(faToGlItem.getId());
            itemGL.setTransactionAmount(itemGL.getTransactionAmount().abs());
            itemGL.setLocalAmount(itemGL.getLocalAmount().abs());
            listGlDetails.add(itemGL);
        }

        transHeaderDTO.setItems(listGlDetails);

        var glHeaderDTO = glTransHeaderService.createGLForImport(cid, uid, transHeaderDTO,
                salePersonDTO, accountRevenueCost,
                accountExpense);
    }

    public List<FaTransHeaderDTO> createMulti(Long cid, String uid, List<CreateFaTransHeader> requestDTOs) {
//        validateTransactionSequence(cid, request);

        var result = new ArrayList<FaTransHeaderDTO>();

        for (CreateFaTransHeader request : requestDTOs) {

            var faTransHeaderDTO = create(cid, uid, request);

            result.add(faTransHeaderDTO);
        }

        return result;
    }

    public List<FaTransHeaderDTO> massChangeStage(Long cid, String uid, List<ApproveRequest> items) throws ParseException {
        var result = new ArrayList<FaTransHeaderDTO>();

        for (ApproveRequest item : items) {
            var faTransHeaderDTO = changeStage(cid, uid, item);
            result.add(faTransHeaderDTO);
        }

        return result;
    }

    public FaTransHeaderDTO changeStage(Long cid, String uid, ApproveRequest request) throws ParseException {

        var salePerson = erpMdModuleService.getSalePersonByUid(cid, uid);

        var faTransHeader = repo.findByCompanyIdAndId(cid, request.getHeaderId()).orElse(new FaTransHeader());

        if (!request.getStage().equals(faTransHeader.getTransactionStage())) {

            var period = erpMdModuleService.getPeriod(cid, uid, faTransHeader.getPeriodId());
            faTransHeader.setFiscalYearId(period.getFiscalYearId());

            // xử lý duyệt
            if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
                // ----------- duyệt chứng từ hủy
                var faTransHeaderFrom = repo.findByCompanyIdAndId(cid, faTransHeader.getCancelFromId()).orElse(null);
                var sum = BigDecimal.ZERO;

                if (faTransHeader.getCancelStatus() != null && faTransHeader.getCancelStatus().equals(CANCEL)) {
//                    var assetAccounting = assetAccountingRepo.findByCompanyIdAndAssetId(cid, faTransHeader.getAssetId()).orElse(null);
                    if (faTransHeaderFrom != null) {
                        var items = faTransDetailsRepo.findAllByCompanyIdAndFaTransHeaderIdAndStatus(cid, faTransHeader.getId(), Constants.ENTITY_ACTIVE);
                        var checkLocalAmount = false;

                        for (var item : items) {
                            if (item.getIsAuto() != null && item.getIsAuto()) {
                                sum = sum.add(item.getLocalAmount());
                            }
                        }

                        faTransHeaderFrom.setCancelStatus(CANCELED);
                        //update cancelToId
                        faTransHeaderFrom.setCancelFromId(faTransHeader.getId());
                        //------
                        faTransHeaderFrom.setUpdateBy(uid);
                        repo.save(faTransHeaderFrom);
                        // update asset accounting

                    } else {
                        throw new BusinessException(Constants.ValidationCode.cancelled_record_not_found);
                    }


                }

                // ----------- end
                AssetAccounting assetAccounting = assetAccountingRepo.findByCompanyIdAndAssetId(cid, faTransHeader.getAssetId()).orElse(new AssetAccounting());


                if (!Objects.equals(faTransHeader.getCancelStatus(), CANCEL)) {
                    if (!assetAccounting.isNew()) {
                        if (assetAccounting.getStartDeprDate() == null) {
                            assetAccounting.setStartDeprDate(faTransHeader.getStartDeprDate());
                            assetAccounting.setAssetStatus(Constants.ASSET_STATUS.in_use.v());
                            assetAccountingRepo.save(assetAccounting);
                        } else {
                            if (Objects.equals(faTransHeader.getFuncType(), Constants.FUNC_TYPE.asset_acquisition.v()) && !assetAccounting.getStartDeprDate().equals(faTransHeader.getStartDeprDate())) {
                                throw new BusinessException(Constants.ValidationCode.trans_header_start_depr_date_is_not_match);
                            }
                        }
                    }
                }

                //check period module GL

                var extendPeriod = erpMdModuleService.getPeriodByIdAndModuleId(cid, uid, faTransHeader.getPeriodId(), Constants.MODULE_ID.FA.v());

                if (extendPeriod.size() > 1) {
                    throw new BusinessException(Constants.ValidationCode.period_is_invalid);
                }

                if (!extendPeriod.get(0).getIsOpen()) {
                    throw new BusinessException(Constants.ValidationCode.please_open_period);
                }

                faTransHeader.setApprovedBy(uid);
                faTransHeader.setApprovedDate(Instant.now());

                faTransHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());

                faTransHeader = repo.save(faTransHeader);

                var details = faTransDetailsRepo.findAllByCompanyIdAndFaTransHeaderIdAndStatus(cid, faTransHeader.getId(), Constants.ENTITY_ACTIVE);
                var detailIsAuto = details.stream().filter(o -> o.getIsAuto() != null && o.getIsAuto()).findFirst().orElse(null);

                if (assetAccounting.isNew()) {
                    assetAccounting.setAssetId(faTransHeader.getAssetId());
                    assetAccounting.setStartDeprDate(faTransHeader.getStartDeprDate());

                    assetAccounting.setCompanyId(faTransHeader.getCompanyId());
                    assetAccounting.setCreateBy(faTransHeader.getUpdateBy());
                    assetAccounting.setUpdateBy(faTransHeader.getUpdateBy());
                    assetAccounting.setStatus(Constants.ENTITY_ACTIVE);
                } else {
                    assetAccounting.setUpdateBy(faTransHeader.getUpdateBy());
                    if (Objects.equals(assetAccounting.getAssetStatus(), Constants.ASSET_STATUS.not_use.v())) {
                        assetAccounting.setAssetStatus(Constants.ASSET_STATUS.in_use.v());
                    }
                    if (assetAccounting.getStartDeprDate() == null) {
                        assetAccounting.setStartDeprDate(faTransHeader.getStartDeprDate());
                    }
                }
                if (Objects.equals(faTransHeader.getFuncType(), Constants.FUNC_TYPE.asset_acquisition.v())) {
                    if (assetAccounting.isNew()) {
                        assetAccounting.setAssetStatus(Constants.ASSET_STATUS.in_use.v());
                        assetAccounting.setExpiredUl(0);
                        assetAccounting.setAccumulatedDepr(BigDecimal.ZERO);
                    }
                }
                BigDecimal positive = BigDecimal.valueOf(1);
                if (Objects.equals(faTransHeader.getFuncType(), Constants.FUNC_TYPE.asset_retirement.v()) || (Objects.equals(faTransHeader.getFuncType(), Constants.FUNC_TYPE.asset_revaluation.v()) && faTransHeader.getPositive() == Constants.POSITIVE.negative.v())) {
                    positive = BigDecimal.valueOf(-1);
                }
                if (Objects.equals(faTransHeader.getFuncType(), Constants.FUNC_TYPE.asset_acquisition.v()) || Objects.equals(faTransHeader.getFuncType(), Constants.FUNC_TYPE.asset_revaluation.v())) {
                    if (!Objects.equals(faTransHeader.getCancelStatus(), CANCEL)) {
                        assetAccounting.setCurrentValue(assetAccounting.isNew() ? detailIsAuto == null ? BigDecimal.ZERO : detailIsAuto.getLocalAmount() : assetAccounting.getCurrentValue().add((detailIsAuto.getLocalAmount().abs().multiply(positive))));
                        BigDecimal existingInitialValue = assetAccounting.getInitialValue() == null ? BigDecimal.ZERO : assetAccounting.getInitialValue();
                        assetAccounting.setInitialValue(assetAccounting.isNew() ? detailIsAuto == null ? BigDecimal.ZERO : detailIsAuto.getLocalAmount() : existingInitialValue.add((detailIsAuto.getLocalAmount().abs().multiply(positive))));
                    }
                }

                if (Objects.equals(faTransHeader.getFuncType(), Constants.FUNC_TYPE.asset_retirement.v())) {
                    assetAccounting.setAssetStatus(Constants.ASSET_STATUS.retired.v());
                }

                if (Objects.equals(faTransHeader.getFuncType(), Constants.FUNC_TYPE.asset_disposal.v()) || Objects.equals(faTransHeader.getFuncType(), Constants.FUNC_TYPE.asset_retirement.v())) {
                    assetAccounting.setAssetStatus(Constants.ASSET_STATUS.retired.v());
                    assetAccounting.setLiquidatedDate(faTransHeader.getDocDate());
                }
                assetAccountingRepo.save(assetAccounting);


//                AssetMassChangeDTO assetMassChangeDTO = new AssetMassChangeDTO();
//                if (faTransHeader.getNewAssetGroupId() != null) {
//                    assetMassChangeDTO.setAssetGroupId(faTransHeader.getNewAssetGroupId());
//                } else {
//                    assetMassChangeDTO.setAssetGroupId(faTransHeader.getAssetGroupId());
//                }
//                if (faTransHeader.getFuncType().equals(Constants.FUNC_TYPE.asset_disposal.v())) {
//                    assetMassChangeDTO.setLiquidateDate(faTransHeader.getDocDate());
//                }
//                if (faTransHeader.getFuncType().equals(Constants.FUNC_TYPE.asset_acquisition.v())) {
//                    assetMassChangeDTO.setStartDeprDate(faTransHeader.getStartDeprDate());
//                }
//                assetMassChangeDTO.setAssetStatus(Constants.ASSET_STATUS.in_use.v());
//                assetMassChangeDTO.setUpdateBy(faTransHeader.getUpdateBy());
//                erpMdModuleService.massChangeAsset(cid, uid, assetMassChangeDTO, faTransHeader.getAssetId());

                if (faTransHeader.getFuncType().equals(Constants.FUNC_TYPE.asset_group_transfer.v())) {
                    erpMdModuleService.updateAssetGroup(cid, uid, faTransHeader.getAssetId(), faTransHeader.getNewAssetGroupId());
                }

                var transHeaderDTO = FaTransHeaderDTO.toGlTransHeaderDTO(faTransHeader.toDTO());
                transHeaderDTO.setExchangeRate(faTransHeader.getExchangeRate());
                transHeaderDTO.setFuncId(faTransHeader.getId());

                if (faTransHeader.getFuncType() != null) {
                    if (faTransHeader.getFuncType().equals(Constants.FUNC_TYPE.asset_acquisition.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.asset_acquisition.v());
                    } else if (faTransHeader.getFuncType().equals(Constants.FUNC_TYPE.asset_disposal.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.asset_disposal.v());
                    } else if (faTransHeader.getFuncType().equals(Constants.FUNC_TYPE.asset_group_transfer.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.asset_group_transfer.v());
                    } else if (faTransHeader.getFuncType().equals(Constants.FUNC_TYPE.asset_retirement.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.asset_retirement.v());
                    } else if (faTransHeader.getFuncType().equals(Constants.FUNC_TYPE.asset_revaluation.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.asset_revaluation.v());
                    }
                }

                var listFaDetails = faTransDetailsRepo.findAllByCompanyIdAndFaTransHeaderIdAndStatus(cid, faTransHeader.getId(), Constants.ENTITY_ACTIVE);
                List<GlTransDetailsDTO> listGlDetails = new ArrayList<>();

                for (var faToGlItem : listFaDetails) {
                    var itemGL = FaTransDetailsDTO.toGlTransDetailsDTO(faToGlItem, transHeaderDTO);
                    itemGL.setReferenceItemId(faToGlItem.getId());
                    itemGL.setTransactionAmount(itemGL.getTransactionAmount());
                    itemGL.setLocalAmount(itemGL.getLocalAmount());
                    listGlDetails.add(itemGL);
                }

                transHeaderDTO.setItems(listGlDetails);
                transHeaderDTO.setCancelStatus(faTransHeader.getCancelStatus());
                transHeaderDTO.setPostingType(faTransHeader.getPostingType());

                var glCancel = glTransHeaderRepo.findByCompanyIdAndStatusAndFuncId(cid, Constants.ENTITY_ACTIVE, faTransHeader.getCancelFromId()).orElse(null);
                transHeaderDTO.setCancelFromId(glCancel != null ? glCancel.getId() : null);

                var gl = glTransHeaderService.createGeneralLedgerByFA(cid, uid, transHeaderDTO);

                if (Objects.equals(faTransHeader.getCancelStatus(), CANCEL)) {
                    //---------------------
                    if (glCancel != null) {
                        glCancel.setCancelFromId(gl.getId());
                        glCancel.setCancelStatus(CANCELED);
                        glTransHeaderRepo.save(glCancel);
                    }
                }

                // Tạo liên kết CO
                List<CoElement> coe = new ArrayList<>();
                var listAccountByType = erpMdModuleService.listAccountIds(cid, uid, "1,2,3"); //type of account

                var listAccountIdType1 = new ArrayList<Long>();
//                var listAccountIdType2 = new ArrayList<Long>();
//                var listAccountIdType3 = new ArrayList<Long>();

                for (var ErpAccountDTO : listAccountByType) {

                    if (ErpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_REVENUE_COST)) {
                        listAccountIdType1.add(ErpAccountDTO.getId());
                    }

//                    if (ErpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_BALANCE_SHEET)) {
//                        listAccountIdType2.add(ErpAccountDTO.getId());
//                    }
//
//                    if (ErpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_EXPENSE_ITEM)) {
//                        listAccountIdType3.add(ErpAccountDTO.getId());
//                    }

                }
                List<Long> assetIds = new ArrayList<>();
                assetIds.add(faTransHeader.getAssetId());
                var asset = new AssetDTO();
                if (faTransHeader.getAssetId() != null) {
                    asset = erpMdModuleService.getAssetById(cid, uid, faTransHeader.getAssetId());
                } else {
                    asset = null;
                }
                for (FaTransDetails item : details) {
                    CoElementDTO coElementDTO = CoElement.toDTOFromFaDetailsDTO(cid, uid, item.toDTO());
                    CoElement coElement = CoElement.of(cid, uid, coElementDTO);

                    if (asset != null) {
                        coElement.setSegment01(asset.getSegment01());
                        coElement.setSegment02(asset.getSegment02());
                        coElement.setSegment03(asset.getSegment03());
                        coElement.setSegment04(asset.getSegment04());
                        coElement.setSegment05(asset.getSegment05());
                        coElement.setSegment06(asset.getSegment06());
                        coElement.setSegment07(asset.getSegment07());
                        coElement.setSegment08(asset.getSegment08());
                        coElement.setSegment09(asset.getSegment09());
                        coElement.setSegment10(asset.getSegment10());
                    }

                    coElement.setCompanyId(cid);
                    coElement.setCreateBy(uid);
                    coElement.setUpdateBy(uid);
                    coElement.setStatus(Constants.ENTITY_ACTIVE);

                    if (hasCoElement(coElement)) {
                        if (listAccountIdType1.contains(item.getAccountId())) {
                            coElement.setTransactionItemId(item.getId());
                            coe.add(coElement);
                        }
                    }
                }
                if (!coe.isEmpty()) {
                    coElementRepo.saveAll(coe);
                }
                if (faTransHeader.getCancelStatus() != null && faTransHeader.getCancelStatus().equals(CANCEL)) {
                    if (faTransHeaderFrom != null) {
                        if (faTransHeaderFrom.getAssetId() != null) {
                            var assetAccounting1 = assetAccountingRepo.findByCompanyIdAndAssetId(cid, faTransHeaderFrom.getAssetId()).orElse(null);

                            if (assetAccounting1 != null) {
                                if (Objects.equals(faTransHeaderFrom.getFuncType(), Constants.FUNC_TYPE.asset_retirement.v()) || Objects.equals(faTransHeaderFrom.getFuncType(), Constants.FUNC_TYPE.asset_disposal.v())) { // check ghi giảm tài sản và thanh lý
                                    assetAccounting1.setLiquidateReason(null);
                                    assetAccounting1.setLiquidatedDate(null);
                                    assetAccounting1.setAssetStatus(Constants.ASSET_STATUS.in_use.v());
                                    assetAccountingRepo.save(assetAccounting1);
                                } else { // ghi tăng
                                    var currentValue = assetAccounting1.getCurrentValue();
                                    var total = currentValue.add(sum);
                                    assetAccounting1.setCurrentValue(total);
                                    assetAccounting1 = assetAccountingRepo.save(assetAccounting1);

                                    if (Objects.equals(faTransHeaderFrom.getFuncType(), Constants.FUNC_TYPE.asset_acquisition.v())) {
                                        var listFaByAssetId = repo.findByCompanyIdAndAssetIdAndStatus(cid, faTransHeaderFrom.getAssetId(), Constants.ENTITY_ACTIVE);
                                        var check = true;
                                        for (var fa : listFaByAssetId) {

                                            if (!Objects.equals(fa.getCancelStatus(), CANCELED) && !Objects.equals(fa.getCancelStatus(), CANCEL)) {
                                                check = false;
                                                break;
                                            }
                                        }
                                        if (check) {
                                            assetAccounting1.setAssetStatus(Constants.ASSET_STATUS.not_use.v());
                                            assetAccounting1.setStartDeprDate(null);
                                            assetAccountingRepo.save(assetAccounting1);
                                        }
                                    }
                                }
                            }

                        }
                    }
                }
            } else {

                faTransHeader.setTransactionStage(request.getStage());
                faTransHeader.setUpdateBy(uid);

                var result = repo.save(faTransHeader);

                return result.toDTO();
            }
        }
        return faTransHeader.toDTO();
    }

    public List<FaTransHeaderDTO> getApprovedAsset(Long cid, String uid, Long assetId, Integer funcType) {
        var result = new ArrayList<FaTransHeaderDTO>();

        List<FaTransHeader> exist = repo.findByCompanyIdAndAssetIdAndFuncTypeAndTransactionStageAndStatus(
                cid, assetId, funcType, Constants.TRANSACTION_HEADER_STATUS.approved.v(), Constants.ENTITY_ACTIVE
        );

        for (FaTransHeader item : exist) {
            result.add(item.toDTO());
        }

        return result;
    }

    public List<String> accountInTransaction(Long cid, String uid, List<Long> headerIds) {
        List<String> response = new ArrayList<>();

        List<FaTransHeader> faTransHeaders = repo.findAllByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, headerIds);

        List<FaTransDetails> faTransDetails = faTransDetailsRepo.findAllByCompanyIdAndFaTransHeaderIdInAndStatus(cid, headerIds, Constants.ENTITY_ACTIVE);

        List<Long> accountIds = faTransDetails.stream().map(FaTransDetails::getAccountId).collect(Collectors.toList());

        var accounts = erpMdModuleService.listAccountByIds(cid, uid, new HashSet<>(accountIds));

        var periods = faTransHeaders.stream().map(FaTransHeader::getPeriodId).collect(Collectors.toList());

        Map<Long, List<FaTransDetails>> localAmountOfAccount = faTransDetails.stream()
                .collect(Collectors.groupingBy(FaTransDetails::getAccountId));

        Map<Long, ErpAccountDTO> ErpAccountDTOMap = accounts.stream().collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity()));

        List<AccountHistory> accountHistories = accountHistoryService.getListAccountHistoryByAccountIds(cid, accountIds, periods);

        Map<Long, List<AccountHistory>> accountHistoryMap = accountHistories.stream().collect(Collectors.groupingBy(AccountHistory::getAccountId));

        accountHistoryMap.forEach((accountId, detail) -> {
            BigDecimal endBalance = detail.stream()
                    .map(AccountHistory::getEndBalance)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            List<FaTransDetails> faTransDetailsAccount = localAmountOfAccount.get(accountId);

            BigDecimal localAmount = faTransDetailsAccount.stream()
                    .map(FaTransDetails::getLocalAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            if (ErpAccountDTOMap.get(accountId).getAccountType().equals(Constants.RECON_ACCOUNT_TYPE.account.v()) && endBalance.add(localAmount).compareTo(BigDecimal.ZERO) < 0) {
                response.add(ErpAccountDTOMap.get(accountId).getAccountCode());
            }
        });

        return response;
    }


    public void importFaTrans(Long cid, String uid, MultipartFile file, Map<Object, Object> objectMapHeader, Map<Object, Object> objectMapDetail) throws IOException {
        List<FaTransHeaderDTO> faTransHeaderDTOS = MapperUtils.map(importTransactionAPService.importDataHeader(cid, uid, file, objectMapHeader), FaTransHeaderDTO.class);
        List<FaTransDetailsDTO> faTransDetailsDTOS = MapperUtils.map(importTransactionAPService.importDataDeails(cid, uid, file, objectMapDetail), FaTransDetailsDTO.class);
//      faTransHeaderDTOS.forEach(y -> System.out.println(y));
//       faTransDetailsDTOS.forEach(x -> System.out.println(x));

        List<FaTransHeader> faTransHeaders = MapperUtils.map(faTransHeaderDTOS, FaTransHeader.class);
        faTransHeaders.forEach(x -> {
            x.setCompanyId(cid);
            x.setCreateBy(uid);
            x.setUpdateBy(uid);
        });

        List<CreateFaTransHeader> createFaTransHeaders = new ArrayList<>();

        for (int i = 0; i < faTransHeaderDTOS.size(); i++) {
            CreateFaTransHeader createFaTransHeader = new CreateFaTransHeader();
            List<FaTransDetailsDTO> transDetailsDTOS = new ArrayList<>();
            FaTransHeaderDTO faTransHeaderDTO = new FaTransHeaderDTO();
            for (FaTransDetailsDTO faTransDetailsDTO : faTransDetailsDTOS) {
                if (faTransHeaderDTOS.get(i).getId().equals(faTransDetailsDTO.getFaTransHeaderId())) {
                    FaTransDetailsDTO detailDTO = faTransDetailsDTO;
                    transDetailsDTOS.add(detailDTO);
                }
            }

            faTransHeaderDTO = faTransHeaderDTOS.get(i);
            createFaTransHeader = MapperUtils.map(faTransHeaderDTO, CreateFaTransHeader.class);
            createFaTransHeader.setItems(transDetailsDTOS);
            createFaTransHeaders.add(createFaTransHeader);
        }


//        createFaTransHeaders.stream().parallel().forEach(request -> {
        for (CreateFaTransHeader request : createFaTransHeaders) {
            validateTransactionRequest(cid, uid, request);

            var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);
            if (salePersonDTO.getCompanyCodeStatus().equals(Constants.ENTITY_INACTIVE)) {
                throw new BusinessException(Constants.ValidationCode.company_code_is_inactive);
            }

            if (request.getTransactionTypeId() == null) {
                AutoFieldDetailDTO autoFieldDetailDTO = getAutoFieldDetail(cid, uid, request.getFuncType());
                request.setTransactionTypeId(autoFieldDetailDTO.getTransactionTypeId());
            }

            FaTransHeaderDTO faTransHeaderDTO = FaTransHeader.toDTOFromFaTransHeader(cid, uid, request);
            var result = createSingleFaTransHeader(cid, uid, request, salePersonDTO);

            BigDecimal debit = BigDecimal.ZERO;
            BigDecimal credit = BigDecimal.ZERO;
            for (FaTransDetailsDTO faItem : request.getItems()) {
                //validate credit - debit = 0
                if (faItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    if (faItem.getTransactionAmount() != null) {
                        debit = debit.add(faItem.getTransactionAmount());
                    }
                } else {
                    if (faItem.getTransactionAmount() != null) {
                        credit = credit.add(faItem.getTransactionAmount());
                    }
                }
            }
            if (debit.compareTo(BigDecimal.ZERO) == 0 || credit.compareTo(BigDecimal.ZERO) == 0) {
                throw new BusinessException(Constants.ValidationCode.debit_or_credit_is_zero);
            }
            if (debit.subtract(credit).compareTo(BigDecimal.ZERO) != 0) {
                throw new BusinessException(Constants.ValidationCode.debit_and_credit_not_equal);
            }

            List<FaTransDetails> listFaDetails = new ArrayList<>();

            for (var item : request.getItems()) {
                item.setFaTransHeaderId(result.getId());

                FaTransDetails transDetail = FaTransDetails.of(cid, uid, item);
                if (result.getAssetId() != null) {
                    transDetail.setAssetId(result.getAssetId());
                }
                /**
                 * create items from new transaction
                 **/

                if (request.getPostingType() == null || request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) {

                    if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {

                        if (transDetail.getLocalAmount() != null) {
                            if (transDetail.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                                transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                        }

                        if (transDetail.getTransactionAmount() != null) {
                            transDetail.setTransactionAmount(transDetail.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                        }
                    }

                }

                /**
                 * create items from old transaction
                 **/

                else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) { //ghi dao

                    transDetail.setRecordType(transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT) ? Constants.TRANSACTION_RECORD_TYPE_DEBIT : Constants.TRANSACTION_RECORD_TYPE_CREDIT);

                    if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                        transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                        transDetail.setTransactionAmount(transDetail.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                    }

                } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am

                    if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                        transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                        transDetail.setTransactionAmount(transDetail.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                    }

                }

                transDetail.setCompanyId(cid);
                transDetail.setCreateBy(uid);
                transDetail.setUpdateBy(uid);
                transDetail.setStatus(Constants.ENTITY_ACTIVE);


                if (transDetail.getLocalAmount() != null) {
                    if (transDetail.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                        if ((transDetail.getLocalAmount().compareTo(BigDecimal.ZERO) > 0) && transDetail.getRecordType() == Constants.TRANSACTION_RECORD_TYPE_CREDIT) {
                        }
                        if ((transDetail.getTransactionAmount().compareTo(BigDecimal.ZERO) > 0) && transDetail.getRecordType() == Constants.TRANSACTION_RECORD_TYPE_CREDIT) {
                        }
                        transDetail = faTransDetailsRepo.save(transDetail);

                        listFaDetails.add(transDetail);

                    }
                }
            }

            if (request.getTransactionStage() == Constants.TRANSACTION_HEADER_STATUS.approved.v()) {

                var transHeaderDTO = FaTransHeaderDTO.toGlTransHeaderDTO(result);
                transHeaderDTO.setExchangeRate(result.getExchangeRate());
                transHeaderDTO.setFuncId(result.getId());

                List<GlTransDetailsDTO> listGlDetails = new ArrayList<>();

                for (var faToGlItem : listFaDetails) {
                    var itemGL = FaTransDetailsDTO.toGlTransDetailsDTO(faToGlItem, transHeaderDTO);
                    itemGL.setReferenceItemId(faToGlItem.getId());
                    itemGL.setTransactionAmount(itemGL.getTransactionAmount());
                    itemGL.setLocalAmount(itemGL.getLocalAmount());
                    listGlDetails.add(itemGL);
                }

                transHeaderDTO.setItems(listGlDetails);

                glTransHeaderService.createGeneralLedger(cid, uid, transHeaderDTO, false);
            }
        }

    }

    public Boolean checkPeriod(Long cid, String uid, Map<String, Object> payload) {
        Long assetId = MapUtils.getLong(payload, "assetId", null);
        Long prriodId = MapUtils.getLong(payload, "prriodId", null);
        String allocation = MapUtils.getString(payload, "allocation", null);
        if (assetId == null) {
            throw new BusinessException(Constants.ValidationCode.asset_id_cannot_be_empty);
        }
        if (prriodId == null) {
            throw new BusinessException(Constants.ValidationCode.period_id_cannot_be_empty_fa);
        }
        if (allocation == null || allocation.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.allocation_cannot_be_empty);
        }
        Map<String, Integer> periodNumberMap = erpMdModuleService.findPeriodNumberByIdAndCompanyIdAndStatus(uid, cid, prriodId);
                assetDeprHistoryRepo.findPeriodNumberByIdAndCompanyIdAndStatus(prriodId, cid, Constants.ENTITY_ACTIVE);
        List<Long> periodAssetIds = assetDeprHistoryRepo.findPeriodIdsByAssetIdAndCompanyIdAndStatus(assetId, cid, Constants.ENTITY_ACTIVE);
        List<Map<String, Integer>> periodNumberMapsByAssetId = erpMdModuleService.findAllPeriodNumberByIdAndCompanyIdAndStatus(uid, cid, periodAssetIds);
        Integer fiscalYear = Integer.parseInt(String.valueOf(periodNumberMap.get("fiscal_year")));
        Integer periodNumber = Integer.parseInt(String.valueOf(periodNumberMap.get("period_number")));


        Optional<Integer> maxNumber = periodNumberMapsByAssetId.stream()
                .filter(map -> Integer.parseInt(String.valueOf(map.get("fiscal_year"))) == fiscalYear)
                .map(map -> Integer.parseInt(String.valueOf(map.get("period_number"))))
                .max(Integer::compareTo);


        if (allocation.equals("current")) {
            for (Map<String, Integer> map : periodNumberMapsByAssetId) {
                if (Integer.parseInt(String.valueOf(map.get("fiscal_year"))) == fiscalYear) {
                    if (Integer.parseInt(String.valueOf(map.get("period_number"))) == periodNumber) {

                        return true;
                    }
                }
            }
            return false;
        }


        if (allocation.equals("later")) {
            for (Map<String, Integer> map : periodNumberMapsByAssetId) {
                if (Integer.parseInt(String.valueOf(map.get("fiscal_year"))) == fiscalYear) {
                    if (maxNumber.isPresent() && Integer.parseInt(String.valueOf(periodNumberMap.get("period_number"))) < maxNumber.get()) {
                        return true;
                    } else {
                        return false;
                    }
                }
            }
        }

        return false;

    }
    public List<Map<String, Object>> fixedAssetsReport(Long cid, String uid, ToolAllocationReportRequest request) {

        // ===== 1. Chuẩn hóa thời gian =====
        Instant fromDate = DateTimeUtils.convertStringToDate(request.getFromDate(), "yyyy/MM/dd");
        Instant toDate = DateTimeUtils.convertStringToDate(request.getToDate(), "yyyy/MM/dd");
        fromDate = DateTimeUtils.truncMonth(fromDate);
        toDate = DateTimeUtils.getLastDayOfMonth(toDate);

        // ===== 2. Lấy danh sách tài sản =====
        Map<String, Object> requestAsset = new HashMap<>();
        requestAsset.put("sobId", request.getSobId());
        requestAsset.put("assetType", request.getAssetType());
        requestAsset.put("deprAccounts", request.getDeprAccount());
        requestAsset.put("expenseAccounts", request.getExpenseAccount());
        requestAsset.put("valueAccounts", request.getValueAccount());
        requestAsset.put("asset", request.getAsset());
        requestAsset.put("assetGroup", request.getAssetGroup());

        List<AssetDTO> assetList = erpMdModuleService.listAssetForReport(cid, uid, requestAsset);
        if (assetList.isEmpty()) return Collections.emptyList();

        Map<Long, AssetDTO> mapAsset = assetList.stream()
                .collect(Collectors.toMap(AssetDTO::getId, Function.identity()));

        List<Long> assetIds = assetList.stream().map(AssetDTO::getId).toList();

        // ===== 3. Asset group =====
        Map<Long, AssetGroupDTO> mapGroup = erpMdModuleService.getAllAssetGroup(cid, uid)
                .stream()
                .collect(Collectors.toMap(AssetGroupDTO::getId, Function.identity()));

        // ===== 4. Accounting =====
        Map<Long, AssetAccounting> mapAccounting =
                assetAccountingRepo.getAssetAccountingForReportAllocation(cid, fromDate, toDate, assetIds)
                        .stream()
                        .collect(Collectors.toMap(AssetAccounting::getAssetId, Function.identity()));

        // ===== 5. Transaction =====
        List<Map<String, Object>> transList =
                faTransHeaderRepo.findByAssetIdsAndTransactionStage(
                        cid, assetIds, List.of(14, 15, 16, 17), 3);

        if (transList.isEmpty()) return Collections.emptyList();

        // ===== 6. Hao mòn lũy kế =====
        Map<Long, BigDecimal> mapAccumulated =
                assetDeprHistoryRepo.getAssetDeprByListAssets(cid, assetIds)
                        .stream()
                        .collect(Collectors.toMap(
                                o -> o.getAssetId(),
                                o -> o.getDeprAmount(),
                                BigDecimal::add
                        ));

        // ===== 7. Sort (ngày + tăng trước giảm) =====
        transList.sort((a, b) -> {
            Instant d1 = (Instant) a.get("postingDate");
            Instant d2 = (Instant) b.get("postingDate");
            int cmp = d1.compareTo(d2);
            if (cmp != 0) return cmp;
            Integer t1 = MapUtils.getInteger(a, "funcType");
            Integer t2 = MapUtils.getInteger(b, "funcType");

            Boolean positive1 = (Boolean) a.get("positive");
            Boolean positive2 = (Boolean) b.get("positive");
            return Boolean.compare(isDecrease(t1, positive1), isDecrease(t2, positive2));
        });

        // ===== 8. Tách nhóm =====
        List<Map<String, Object>> increaseList = new ArrayList<>();
        List<Map<String, Object>> decreaseList = new ArrayList<>();

        BigDecimal totalIncrease = BigDecimal.ZERO;
        BigDecimal totalDecrease = BigDecimal.ZERO;

        // ===== 9. Build data =====
        for (Map<String, Object> trans : transList) {

            Long assetId = MapUtils.getLong(trans, "assetId");
            AssetDTO asset = mapAsset.get(assetId);
            AssetAccounting acc = mapAccounting.get(assetId);

            if (asset == null || acc == null) continue;

            Map<String, Object> row = new LinkedHashMap<>();

            Integer type = MapUtils.getInteger(trans, "funcType");
            Boolean positive = (Boolean) trans.get("positive");

            BigDecimal originalValue = acc.getCurrentValue();
            BigDecimal accumulated = mapAccumulated.getOrDefault(assetId, BigDecimal.ZERO);
            BigDecimal remaining = originalValue.subtract(accumulated);

            // ===== Thông tin =====
            row.put("docNo", trans.get("printFormatNumber"));
            row.put("postingDate", trans.get("postingDate"));
            row.put("assetCode", asset.getAssetCode());
            row.put("assetName", asset.getAssetName());
            row.put("description", trans.get("description"));
            row.put("organizationId", asset.getOrganizationId());

            // ===== Giá trị =====
            row.put("originalValue", originalValue);
            row.put("accumulatedDepreciation", accumulated);
            row.put("remainingValue", remaining);

            // ===== Tài khoản =====
            AssetGroupDTO group = mapGroup.get(asset.getAssetGroupId());
            if (group != null) {
                row.put("valueAccount", group.getValueAccount());
                row.put("deprAccount", group.getDeprAccount());
                row.put("expenseAccount", group.getExpenseAccount());
            }

            // ===== Khấu hao =====
            Instant startDeprDate = acc.getStartDeprDate();
            Instant endDeprDate = null;

            if (startDeprDate != null && asset.getUsefulLife() != null) {
                endDeprDate = DateTimeUtils.addMonths(startDeprDate, asset.getUsefulLife() - 1);
            }

            row.put("startDeprDate", startDeprDate);
            row.put("endDeprDate", endDeprDate);

            // ===== Phân nhóm =====

            if (isIncrease(type, positive)) {
                increaseList.add(row);
                totalIncrease = totalIncrease.add(originalValue);
            } else if (isDecrease(type, positive)) {
                decreaseList.add(row);
                totalDecrease = totalDecrease.add(originalValue);
            }
        }

        // ===== 10. Build kết quả =====
        List<Map<String, Object>> result = new ArrayList<>();

        // --- Tăng ---
        if (!increaseList.isEmpty()) {
            result.addAll(increaseList);

            Map<String, Object> totalRow = new LinkedHashMap<>();
            totalRow.put("assetName", "Tổng tăng");
            totalRow.put("originalValue", totalIncrease);
            totalRow.put("remainingValue", totalIncrease);
            result.add(totalRow);
        }

        // --- Giảm ---
        if (!decreaseList.isEmpty()) {
            result.addAll(decreaseList);

            Map<String, Object> totalRow = new LinkedHashMap<>();
            totalRow.put("assetName", "Tổng giảm");
            totalRow.put("originalValue", totalDecrease);
            totalRow.put("remainingValue", totalDecrease);
            result.add(totalRow);
        }

        return result;
    }

    private boolean isIncrease(Integer type, Boolean positive) {
        if (type == 14) return true;  // acquisition

        if (type == 16) {
            // Đánh giá lại, nếu positive = true thì là tăng
            return Boolean.TRUE.equals(positive);
        }

        return false;
    }

    private boolean isDecrease(Integer type, Boolean positive) {
        if (type == 15 || type == 17) return true;  // retirement / disposal

        if (type == 16) {
            // Đánh giá lại, nếu positive = false thì là giảm
            return Boolean.FALSE.equals(positive);
        }

        return false;
    }
    public List<Map<String, Object>> assetTrackingReport(Long cid, String uid, AssetTrackingReportRequest request) {
        validAssetTrackingReport(request);
        Map<String, Object> requestAsset = new HashMap<>();
        requestAsset.put("assetGroup", List.of(request.getAssetGroupId()));
        requestAsset.put("sobId", request.getSobId());
        List<Integer> funcType = request.getFuncType();
        if (funcType == null || funcType.isEmpty()) {
            funcType = List.of(14, 16);
        }
        List<Long> assetIds = new ArrayList<>();
        Map<Long, AssetDTO> mapAssetDto = erpMdModuleService.listAssetForReport(cid, uid, requestAsset).stream().peek(o -> assetIds.add(o.getId())).collect(Collectors.toMap(AssetDTO::getId, o -> o));
        List<Map<String, Object>> transList =
                faTransHeaderRepo.findByAssetIdsAndTransactionStage(
                        cid, assetIds, List.of(14, 15, 16, 17), 3);
        Map<Long, List<Map<String, Object>>> mapFaIncrease = new HashMap<>();
        Map<Long, List<Map<String, Object>>> mapFaReduce = new HashMap<>();
        for (Map<String, Object> trans : transList) {

            Long assetId = MapUtils.getLong(trans, "assetId");
            Integer type = MapUtils.getInteger(trans, "funcType");
            Boolean positive = (Boolean) trans.get("positive");

            boolean isIncrease =
                    type == 14 ||
                            (type == 16 && Boolean.TRUE.equals(positive));

            boolean isDecrease =
                    type == 15 || type == 17 ||
                            (type == 16 && Boolean.FALSE.equals(positive));

            if (isIncrease) {
                mapFaIncrease.computeIfAbsent(assetId, k -> new ArrayList<>()).add(trans);
            } else if (isDecrease) {
                mapFaReduce.computeIfAbsent(assetId, k -> new ArrayList<>()).add(trans);
            }
        }
        List<Long> listAssetStatus3 = new ArrayList<>();
        Map<Long, AssetAccounting> mapAccounting = assetAccountingRepo.findByAssetIdInAndStatus(assetIds, Constants.ENTITY_ACTIVE).stream().peek(a -> {
            if (a.getAssetStatus().equals(3)) listAssetStatus3.add(a.getAssetId());
        }).collect(Collectors.toMap(AssetAccounting::getAssetId, a -> a));
        Map<Long, BigDecimal> mapAssetHistory = assetDeprHistoryRepo.getAssetDeprByListAssets(cid, listAssetStatus3).stream().collect(Collectors.toMap(o -> o.getAssetId(), o -> o.getDeprAmount()));
        List<Map<String, Object>> listResult = new ArrayList<>();
//        AtomicReference<BigDecimal> totalCurrentValue = new AtomicReference<>(BigDecimal.ZERO);
//        AtomicReference<BigDecimal> totalDeprWhenRecude = new AtomicReference<>(BigDecimal.ZERO);
//        AtomicReference<BigDecimal> totalDepreciationLevel = new AtomicReference<>(BigDecimal.ZERO);
        mapFaIncrease.forEach((k, listIncrease) -> {
            List<Map<String, Object>> listFaReduce = mapFaReduce.get(k);
            if (listFaReduce == null) listFaReduce = new LinkedList<>();
            for (int i = 0; i < listIncrease.size(); i++) {
                Map<String, Object> faIncrease = listIncrease.get(i);
                Long assetId = (Long) faIncrease.get("assetId");
                AssetDTO assetDTO = mapAssetDto.get(assetId);
                AssetAccounting assetAccounting = mapAccounting.get(assetId);
                Map<String, Object> mapResult = new LinkedHashMap<>();
                mapResult.put("printFormatNumber", faIncrease.get("printFormatNumber"));
                mapResult.put("docDate", faIncrease.get("docDate"));
                if (assetDTO != null && assetAccounting != null) {
                    mapResult.put("assetName", assetDTO.getAssetName());
                    mapResult.put("countryName", assetDTO.getCountryName());
                    mapResult.put("startDeprDate", assetAccounting.getStartDeprDate());
                    mapResult.put("assetCode", assetDTO.getAssetCode());
                    mapResult.put("currentValue", assetAccounting.getCurrentValue());
                    mapResult.put("usefulLife", assetDTO.getUsefulLife());
                    mapResult.put("startUseDate", assetDTO.getStartUseDate());
//                    totalCurrentValue.set(totalCurrentValue.get().add(assetAccounting.getCurrentValue()));
                    BigDecimal annualDepreciationRate;
                    if (assetDTO.getUsefulLife() <= 12) {
                        annualDepreciationRate = new BigDecimal(1);
                    } else
                        annualDepreciationRate = new BigDecimal(12).divide(new BigDecimal(assetDTO.getUsefulLife()), 4, RoundingMode.HALF_UP);
                    NumberFormat percentFormat = NumberFormat.getPercentInstance();
                    percentFormat.setMinimumFractionDigits(2);
                    mapResult.put("annualDepreciationRate", percentFormat.format(annualDepreciationRate));
                    mapResult.put("depreciationLevel", annualDepreciationRate.multiply(assetAccounting.getCurrentValue()));
//                    totalDepreciationLevel.set(totalDepreciationLevel.get().add(annualDepreciationRate.multiply(assetAccounting.getCurrentValue())));
                }
                if (!listFaReduce.isEmpty()) {
                    Map<String, Object> faReduce = listFaReduce.get(0);
                    mapResult.put("printFormatNumberReduce", faReduce.get("printFormatNumber"));
                    mapResult.put("docDateReduce", faReduce.get("docDate"));
                    mapResult.put("descriptionReduce", faReduce.get("description"));
                    if (mapAssetHistory.get(k) != null) {
                        mapResult.put("deprWhenRecude", mapAssetHistory.get(k));
                        //                      totalDeprWhenRecude.set(totalDeprWhenRecude.get().add(mapAssetHistory.get(k)));
                        mapAssetHistory.remove(k);
                    }
                    listFaReduce.remove(0);
                }
                listResult.add(mapResult);
            }
            if (!listFaReduce.isEmpty()) {
                for (Map<String, Object> faReduce : listFaReduce) {
                    Map<String, Object> mapResult = new LinkedHashMap<>();
                    mapResult.put("printFormatNumberReduce", faReduce.get("printFormatNumber"));
                    mapResult.put("docDateReduce", faReduce.get("docDate"));
                    mapResult.put("descriptionReduce", faReduce.get("description"));
                    if (mapAssetHistory.get(k) != null) {
                        mapResult.put("deprWhenRecude", mapAssetHistory.get(k));
                        mapAssetHistory.remove(k);
                    }
                    listResult.add(mapResult);
                }
            }
        });


        listResult.sort(
                Comparator.comparing(
                                (Map<String, Object> map) -> ((Date) map.get("startDeprDate")).toInstant(),
                                Comparator.nullsLast(Comparator.naturalOrder())
                        )
                        .thenComparing(
                                (Map<String, Object> map) -> ((Date) map.get("docDate")).toInstant(),
                                Comparator.nullsLast(Comparator.naturalOrder())
                        )
                        .thenComparing(
                                map -> (String) map.get("printFormatNumber"),
                                Comparator.nullsLast(Comparator.naturalOrder())
                        )
        );


        String prevAssetCode = null;

        for (Map<String, Object> map : listResult) {
            String currentAssetCode = (String) map.get("assetCode");
            if (!Objects.equals(currentAssetCode, prevAssetCode)) {
                prevAssetCode = currentAssetCode;
            } else {
                map.remove("assetName");
                map.remove("countryName");
                map.remove("startDeprDate");
                map.remove("assetCode");
                map.remove("currentValue");
                map.remove("annualDepreciationRate");
                map.remove("depreciationLevel");
            }
        }

        BigDecimal totalCurrentValue = BigDecimal.ZERO;
        BigDecimal totalDeprWhenReduce = BigDecimal.ZERO;
        BigDecimal totalDepreciationLevel = BigDecimal.ZERO;

        for (Map<String, Object> map : listResult) {
            BigDecimal currentValue = (BigDecimal) map.get("currentValue");
            BigDecimal deprWhenReduce = (BigDecimal) map.get("deprWhenRecude");
            BigDecimal depreciationLevel = (BigDecimal) map.get("depreciationLevel");

            if (currentValue != null) {
                totalCurrentValue = totalCurrentValue.add(currentValue);
            }
            if (deprWhenReduce != null) {
                totalDeprWhenReduce = totalDeprWhenReduce.add(deprWhenReduce);
            }
            if (depreciationLevel != null) {
                totalDepreciationLevel = totalDepreciationLevel.add(depreciationLevel);
            }
        }


        Map<String, Object> mapTotal = new LinkedHashMap<>();
        mapTotal.put("total", ConstantsAccounting.getLocalisedText("total"));
        mapTotal.put("currentValue", totalCurrentValue);
        mapTotal.put("deprWhenRecude", totalDeprWhenReduce);
        mapTotal.put("depreciationLevel", totalDepreciationLevel);

        listResult.add(mapTotal);

        return listResult;
    }

    private void validAssetTrackingReport(AssetTrackingReportRequest request) {
        if (request.getSobId() == null) throw new BusinessException(Constants.ValidationCode.sob_id_is_null);
        if (request.getFiscalYear() == null) throw new BusinessException(Constants.ValidationCode.fiscal_year_is_null);
        if (request.getAssetGroupId() == null) throw new BusinessException(Constants.ValidationCode.asset_group_id_is_null);
    }

    public FaTransHeader cancel(Long cid, String uid, Long id, Integer postingType, Integer stageId, boolean isAutoApprove, String NumberRange, String Format) {
        FaTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));

        var cloneFaTransHeader = new FaTransHeader();
        MapperUtils.copy(obj, cloneFaTransHeader, "createBy", "createDate", "version", "status", "companyId", "id", "postingType", "transactionStage", "documentNumber", "printFormatNumber");

        cloneFaTransHeader.setCreateBy(uid);
        cloneFaTransHeader.setUpdateBy(uid);
        cloneFaTransHeader.setCompanyId(cid);
        cloneFaTransHeader.setStatus(Constants.ENTITY_ACTIVE);
//        cloneGlTransHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        cloneFaTransHeader.setCancelStatus(CANCEL);
        cloneFaTransHeader.setPostingType(postingType);
        cloneFaTransHeader.setCancelFromId(obj.getId());
        cloneFaTransHeader.setTransactionStage(stageId);

        var fath = repo.save(cloneFaTransHeader);

        // create invoiceFormatLog and create printFormatLog
        if (NumberRange == null || NumberRange.isEmpty()) {
//            var invoiceFormatLog = createInvoiceFormatService.create(cid, uid, fath.getId(), invoiceFormatId);
//            fath.setDocumentNumber(invoiceFormatLog.getNumberRange());
            String documentNumber = generateCode(cid, uid, fath.getPostingDate());
            fath.setDocumentNumber(documentNumber);
        } else {
            fath.setDocumentNumber(NumberRange);
        }
//        var invoiceFormatLog = createInvoiceFormatService.create(cid, uid, fath.getId(), invoiceFormatId);
//        fath.setDocumentNumber(invoiceFormatLog.getNumberRange());


//        DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, fath.getDocumentTypeId());
//        PrintFormatLogDTO printFormatLogDTO = new PrintFormatLogDTO();
//        printFormatLogDTO.setHeaderTransId(fath.getId());
//        printFormatLogDTO.setPrintFormatId(documentTypeDTO.getPrintFormatId());
//        printFormatLogDTO.setPostingDate(fath.getPostingDate());
//
//        if (Format == null || Format.isEmpty()) {
//            var printFormatLog = erpMdModuleService.createPrintFormatLog(cid, uid, printFormatLogDTO);
//            fath.setPrintFormatNumber(printFormatLog.getFormat());
//        } else {
//            fath.setPrintFormatNumber(Format);
//        }
//        fath.setFuncId(fath.getId());

        repo.save(fath);

        // end create invoiceFormatLog and create printFormatLog

        var listItem = faTransDetailsRepo.findAllByCompanyIdAndFaTransHeaderIdAndStatus(cid, obj.getId(), Constants.ENTITY_ACTIVE);
        if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) {
            for (var item : listItem) {
                var cloneItem = new FaTransDetails();
                MapperUtils.copy(item, cloneItem, "createBy", "createDate", "version", "status", "companyId", "id");
                moneyIsland(cid, uid, fath, cloneItem);
            }
        } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) {
            for (var item : listItem) {
                var cloneItem = new FaTransDetails();
                MapperUtils.copy(item, cloneItem, "createBy", "createDate", "version", "status", "companyId", "id");
                if (cloneItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    cloneItem.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                } else if (cloneItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                    cloneItem.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                }

                moneyIsland(cid, uid, fath, cloneItem);
            }
        }
        if (isAutoApprove) {
            if (fath.getId() != null) {
                var approveRequest = new ApproveRequest();
                approveRequest.setHeaderId(fath.getId());
                approveRequest.setStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
                try {
                    changeStage(cid, uid, approveRequest);
                } catch (ParseException e) {
                    throw new RuntimeException(e);
                }
            }
        }
        return fath;
    }

    private void moneyIsland(Long cid, String uid, FaTransHeader glth, FaTransDetails cloneItem) {
        if (cloneItem.getLocalAmount() != null) {
            cloneItem.setLocalAmount(cloneItem.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
        }
        if (cloneItem.getTransactionAmount() != null) {
            cloneItem.setTransactionAmount(cloneItem.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
        }
        cloneItem.setCompanyId(cid);
        cloneItem.setUpdateBy(uid);
        cloneItem.setCreateBy(uid);
        cloneItem.setStatus(Constants.ENTITY_ACTIVE);
        cloneItem.setFaTransHeaderId(glth.getId());

        faTransDetailsRepo.save(cloneItem);
//        item.setReferenceItemId(item.getId());
//        faTransDetailsRepo.save(item);
    }

    public String checkCancel(Long cid, Long id) {
        Constants.ValidationCode reason = getCancelBlockReason(cid, id);
        if (reason != null) {
            throw new BusinessException(reason);
        }
        return "success";
    }

    // null = được phép huỷ, ngược lại là lý do không huỷ được (dùng chung cho checkCancel và cancelMulti)
    private Constants.ValidationCode getCancelBlockReason(Long cid, Long id) {
        FaTransHeader canceled = repo.getByCancelFromIdAndTransactionStage(cid, Constants.ENTITY_ACTIVE, id, Constants.TRANSACTION_HEADER_STATUS.reject.v());
        if (canceled != null) {
            return Constants.ValidationCode.cancellation_record_already_exists;
        }
        FaTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElse(null);
        if (obj == null) {
            return Constants.ValidationCode.data_not_found;
        }

        List<FaTransHeader> list = repo.findByCompanyIdAndAssetIdAndStatus(cid, obj.getAssetId(), Constants.ENTITY_ACTIVE);
        for (var fa : list) {
            if (Objects.equals(fa.getTransactionStage(), Constants.TRANSACTION_HEADER_STATUS.waiting.v()) || Objects.equals(fa.getTransactionStage(), Constants.TRANSACTION_HEADER_STATUS.draft.v())) {
                return Constants.ValidationCode.asset_has_pending_or_draft_record;
            }
            if (Objects.equals(obj.getFuncType(), Constants.FUNC_TYPE.asset_acquisition.v())) { // check tài sản đã ghi giảm/thanh lý
                if (Objects.equals(fa.getFuncType(), Constants.FUNC_TYPE.asset_revaluation.v())
                        && Objects.equals(fa.getTransactionStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v())
                        && fa.getCancelStatus() == 0) {
                    return Constants.ValidationCode.asset_has_adjustment_document;
                }
            }
        }

        var listAssetHistory = assetDeprHistoryRepo.findAllByCompanyIdAndStatusAndPeriodIdAndAssetId(cid, Constants.ENTITY_ACTIVE, obj.getPeriodId(), obj.getAssetId());
        if (!listAssetHistory.isEmpty()) {
            var sum = BigDecimal.ZERO;
            for (var item : listAssetHistory) {
                sum = sum.add(item.getDeprAmount());
            }
            if (sum.compareTo(BigDecimal.ZERO) != 0) {
                return Constants.ValidationCode.depreciated_assets_period;
            }
        }

        if (!Objects.equals(obj.getFuncType(), Constants.FUNC_TYPE.asset_retirement.v()) && !Objects.equals(obj.getFuncType(), Constants.FUNC_TYPE.asset_disposal.v())) {
            var assetAccounting = assetAccountingRepo.findByCompanyIdAndAssetId(cid, obj.getAssetId()).orElse(null);
            if (assetAccounting == null) {
                return Constants.ValidationCode.data_not_found;
            }
            if (assetAccounting.getAssetStatus().equals(Constants.ASSET_STATUS.retired.v())) {
                return Constants.ValidationCode.asset_already_retired;
            }
        }
        return null;
    }

    /**
     * Danh sách chứng từ có thể gửi vào cancelMulti: cùng điều kiện với checkCancelMulti (bao gồm
     * getCancelBlockReason), lọc theo postingDate. Lọc toàn bộ trong query để phân trang đúng.
     */
    public Page<FaTransHeaderDTO> listCancelableDocuments(Long cid, Instant fromDate, Instant toDate, Pageable pageable) {
        return repo.listCancelableDocuments(cid,
                        Constants.TRANSACTION_HEADER_STATUS.approved.v(),
                        Constants.TRANSACTION_HEADER_STATUS.reject.v(),
                        List.of(Constants.TRANSACTION_HEADER_STATUS.draft.v(), Constants.TRANSACTION_HEADER_STATUS.waiting.v()),
                        Constants.CANCEL_STATUS_NORMAL,
                        Constants.FUNC_TYPE.asset_acquisition.v(),
                        Constants.FUNC_TYPE.asset_revaluation.v(),
                        List.of(Constants.FUNC_TYPE.asset_retirement.v(), Constants.FUNC_TYPE.asset_disposal.v()),
                        Constants.ASSET_STATUS.retired.v(),
                        fromDate, toDate, pageable)
                .map(header -> header.toDTO());
    }

    /**
     * Huỷ hàng loạt chứng từ FA: mỗi chứng từ gốc sinh 1 chứng từ huỷ ở trạng thái NHÁP (ghi đảo/ghi âm) cùng
     * postingDate/docDate của chứng từ gốc, qua {@link #cancel}. Chứng từ lỗi được bỏ qua, trả về
     * {success: [...], failed: [...]} kèm lý do.
     */
    // NOT_SUPPORTED: the class is @Transactional, but each id must commit/rollback independently (see
    // cancelSingle's REQUIRES_NEW), so this method must not hold an outer transaction spanning the whole batch.
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Map<String, Object> cancelMulti(Long cid, String uid, CancelMultiTransHeaderRequest request) {
        List<Long> ids = request.validateAndGetIds();
        List<TransCancelResult> successItems = new ArrayList<>();
        List<TransCancelResult> failedItems = new ArrayList<>();
        for (Long id : ids) {
            TransCancelResult result = cancelOne(cid, uid, id, request.getPostingType());
            (result.isSuccess() ? successItems : failedItems).add(result);
        }
        Map<String, Object> response = new HashMap<>();
        response.put("success", successItems);
        response.put("failed", failedItems);
        return response;
    }

    private TransCancelResult cancelOne(Long cid, String uid, Long id, Integer postingType) {
        FaTransHeader root = repo.findByCompanyIdAndId(cid, id).orElse(null);
        String documentNumber = root == null ? null : root.getDocumentNumber();
        Constants.ValidationCode reason = checkCancelMulti(cid, root);
        if (reason != null) {
            return TransCancelResult.builder().id(id).success(false).documentNumber(documentNumber)
                    .errorCode(reason.getCode()).errorMessage(ErrorUtil.translate(reason.getMsg())).build();
        }
        try {
            // Go through the Spring proxy so cancelSingle's @Transactional(REQUIRES_NEW) applies.
            FaTransHeader cancelDoc = applicationContext.getBean(FaTransHeaderService.class)
                    .cancelSingle(cid, uid, id, postingType);
            return TransCancelResult.builder().id(id).success(true).documentNumber(documentNumber)
                    .cancelId(cancelDoc.getId())
                    .cancelDocumentNumber(cancelDoc.getDocumentNumber())
                    .build();
        } catch (Exception e) {
            log.error("Cancel FA transaction {} failed", id, e);
            return TransCancelResult.builder().id(id).success(false).documentNumber(documentNumber)
                    .errorMessage(e.getMessage() != null ? ErrorUtil.translate(e.getMessage()) : e.getClass().getSimpleName())
                    .build();
        }
    }

    // REQUIRES_NEW: one item's failure must never affect another item's already-committed cancel document.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public FaTransHeader cancelSingle(Long cid, String uid, Long id, Integer postingType) {
        FaTransHeader root = repo.findByCompanyIdAndId(cid, id).orElse(null);
        Constants.ValidationCode reason = checkCancelMulti(cid, root);
        if (reason != null) {
            throw new BusinessException(reason);
        }
        // chỉ tạo nháp, không duyệt / gửi workflow
        return cancel(cid, uid, id, postingType, Constants.TRANSACTION_HEADER_STATUS.draft.v(), false, null, null);
    }

    // Điều kiện huỷ hàng loạt: các điều kiện của checkCancel + chứng từ đã duyệt và chưa bị huỷ
    private Constants.ValidationCode checkCancelMulti(Long cid, FaTransHeader root) {
        if (root == null || !Objects.equals(root.getStatus(), Constants.ENTITY_ACTIVE)) {
            return Constants.ValidationCode.transaction_header_not_found;
        }
        if (!Objects.equals(root.getTransactionStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            return Constants.ValidationCode.cancel_document_not_approved;
        }
        // chứng từ huỷ / đã bị huỷ / đã điều chỉnh thì không huỷ tiếp
        if (root.getCancelStatus() != null && !Objects.equals(root.getCancelStatus(), Constants.CANCEL_STATUS_NORMAL)) {
            return Constants.ValidationCode.cancel_document_invalid_cancel_status;
        }
        return getCancelBlockReason(cid, root.getId());
    }

    public ResponseEntity export(Long cid, String uid, String request, MultipartFile file, String type) throws Exception {

        AssetTrackingReportRequest reportRequest = ExcelUtils.convertJsonToDTO(request, AssetTrackingReportRequest.class);

        List<Map<String, Object>> data = assetTrackingReport(cid, uid, reportRequest);

        List<ExcelHeader> listHeader = renderExcelHeaderAssetTrackingReport(data);

        AtomicInteger rowIndex = new AtomicInteger(1);
        List<ExcelRow> excelRows = data.stream().map(dto -> {
            Map<String, Object> rowData = new LinkedHashMap<>();

            rowData.put("stt", rowIndex.getAndIncrement());
            rowData.put("printFormatNumber", dto.get("printFormatNumber"));

            int i = rowIndex.get();
            if (i - 1 == data.size()) {
                rowData.put("stt", "");
                rowData.put("docDate", ConstantsAccounting.getLocalisedText("sum-report"));
            } else {
                rowData.put("docDate", DateTimeUtils.convertDateToString((Instant) dto.get("docDate"), "dd/MM/yyyy"));
            }

            rowData.put("assetName", dto.get("assetName"));
            rowData.put("countryName", dto.get("countryName"));
            rowData.put("startDeprDate", DateTimeUtils.convertDateToString((Instant) dto.get("startDeprDate"), "dd/MM/yyyy"));
            rowData.put("assetCode", dto.get("assetCode"));
            rowData.put("annualDepreciationRate", dto.get("annualDepreciationRate"));

            rowData.put("depreciationLevel", ObjectUtils.isNotEmpty(dto.get("depreciationLevel"))
                    ? (BigDecimal) dto.get("depreciationLevel") //.abs()
                    : BigDecimal.ZERO);

            rowData.put("deprWhenRecude", ObjectUtils.isNotEmpty(dto.get("deprWhenRecude"))
                    ? (BigDecimal) dto.get("deprWhenRecude") //.abs()
                    : BigDecimal.ZERO);

            rowData.put("printFormatNumberReduce", dto.get("printFormatNumber"));
            rowData.put("docDateReduce", DateTimeUtils.convertDateToString((Instant) dto.get("docDate"), "dd/MM/yyyy"));
            rowData.put("descriptionReduce", dto.get("description"));

            ExcelRow excelRow = new ExcelRow();
            excelRow.setData(rowData);

            return excelRow;
        }).toList();

        Map<String, Object> listDataFieldsTemplate = new LinkedHashMap<>();

        listDataFieldsTemplate.put("reportName", ConstantsAccounting.getLocalisedText("export-asset-book"));
        listDataFieldsTemplate.put("createDate", DateTimeUtils.getDateTimeNow());

        return ExcelUtils.processExportData(file, listDataFieldsTemplate, listHeader, excelRows, type);
    }

    private List<ExcelHeader> renderExcelHeaderAssetTrackingReport(List<Map<String, Object>> data) {
        List<ExcelHeader> listHeader = new ArrayList<>();

        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put("align", "center");

        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put("align", "left");

        Map<String, Object> styleAlignRight = new HashMap<>();
        styleAlignRight.put("align", "right");

        listHeader.add(new ExcelHeader("stt", ConstantsAccounting.getLocalisedText("index"), styleAlignCenter));

        ExcelHeader stHeaderGr = new ExcelHeader("recordIncrease", ConstantsAccounting.getLocalisedText("tracking-recordIncrease"), styleAlignCenter);
        List<ExcelHeader> stHeaderChildr = new ArrayList<>();
        stHeaderChildr.add(new ExcelHeader("printFormatNumber", ConstantsAccounting.getLocalisedText("tracking-printFormatNumber"), styleAlignCenter));
        stHeaderChildr.add(new ExcelHeader("docDate", ConstantsAccounting.getLocalisedText("tracking-docDate"), styleAlignCenter));
        stHeaderChildr.add(new ExcelHeader("assetName", ConstantsAccounting.getLocalisedText("tracking-assetName"), styleAlignCenter));
        stHeaderChildr.add(new ExcelHeader("countryName", ConstantsAccounting.getLocalisedText("tracking-countryName"), styleAlignCenter));
        stHeaderChildr.add(new ExcelHeader("startDeprDate", ConstantsAccounting.getLocalisedText("tracking-startDeprDate"), styleAlignCenter));
        stHeaderChildr.add(new ExcelHeader("assetCode", ConstantsAccounting.getLocalisedText("tracking-assetCode"), styleAlignCenter));
        stHeaderChildr.add(new ExcelHeader("currentValue", ConstantsAccounting.getLocalisedText("tracking-currentValue"), styleAlignCenter));
        stHeaderGr.setChildren(stHeaderChildr);

        ExcelHeader ndHeaderGr = new ExcelHeader("depreciationAssets", ConstantsAccounting.getLocalisedText("tracking-depreciationAssets"), styleAlignCenter);
        List<ExcelHeader> ndHeaderChildr = new ArrayList<>();
        ndHeaderChildr.add(new ExcelHeader("annualDepreciationRate", ConstantsAccounting.getLocalisedText("tracking-annualDepreciationRate"), styleAlignCenter));
        ndHeaderChildr.add(new ExcelHeader("depreciationLevel", ConstantsAccounting.getLocalisedText("tracking-depreciationLevel"), styleAlignRight));
        ndHeaderChildr.add(new ExcelHeader("deprWhenRecude", ConstantsAccounting.getLocalisedText("tracking-deprWhenRecude"), styleAlignRight));
        ndHeaderGr.setChildren(ndHeaderChildr);

        ExcelHeader rdHeaderGr = new ExcelHeader("recordDownAssets", ConstantsAccounting.getLocalisedText("tracking-recordDownAssets"), styleAlignCenter);
        List<ExcelHeader> rdHeaderChildr = new ArrayList<>();
        rdHeaderChildr.add(new ExcelHeader("printFormatNumberReduce", ConstantsAccounting.getLocalisedText("tracking-printFormatNumberReduce"), styleAlignCenter));
        rdHeaderChildr.add(new ExcelHeader("docDateReduce", ConstantsAccounting.getLocalisedText("tracking-docDateReduce"), styleAlignCenter));
        rdHeaderChildr.add(new ExcelHeader("descriptionReduce", ConstantsAccounting.getLocalisedText("tracking-descriptionReduce"), styleAlignCenter));
        rdHeaderGr.setChildren(rdHeaderChildr);

        listHeader.add(stHeaderGr);
        listHeader.add(ndHeaderGr);
        listHeader.add(rdHeaderGr);

        return listHeader;
    }

    public FaTransHeaderDTO createHcm(Long cid, String uid, CreateFaTransHeader request) {
//        validateTransactionRequest(cid, uid, request);

        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);
        if (salePersonDTO.getCompanyCodeStatus().equals(Constants.ENTITY_INACTIVE)) {
            throw new BusinessException(Constants.ValidationCode.company_code_is_inactive);
        }

        if (request.getTransactionTypeId() == null) {
            AutoFieldDetailDTO autoFieldDetailDTO = getAutoFieldDetail(cid, uid, request.getFuncType());
            request.setTransactionTypeId(autoFieldDetailDTO.getTransactionTypeId());
        }

        FaTransHeaderDTO faTransHeaderDTO = FaTransHeader.toDTOFromFaTransHeader(cid, uid, request);
        var result = createSingleFaTransHeaderHcm(cid, uid, request, salePersonDTO);

        var listAccountByType = erpMdModuleService.listAccountIds(cid, uid, "1,2,3"); //type of account

        var listAccountIdType1 = new ArrayList<Long>();
        var listAccountIdType2 = new ArrayList<Long>();
        var listAccountIdType3 = new ArrayList<Long>();

        for (var ErpAccountDTO : listAccountByType) {

            if (ErpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_REVENUE_COST)) {
                listAccountIdType1.add(ErpAccountDTO.getId());
            }

            if (ErpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_BALANCE_SHEET)) {
                listAccountIdType2.add(ErpAccountDTO.getId());
            }

            if (ErpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_EXPENSE_ITEM)) {
                listAccountIdType3.add(ErpAccountDTO.getId());
            }

        }

        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
//        for (FaTransDetailsDTO faItem : request.getItems()) {
//            //validate credit - debit = 0
//            if (faItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
//                if (faItem.getTransactionAmount() != null) {
//                    debit = debit.add(faItem.getTransactionAmount());
//                }
//            } else {
//                if (faItem.getTransactionAmount() != null) {
//                    credit = credit.add(faItem.getTransactionAmount());
//                }
//            }
//        }
//        if (debit.compareTo(BigDecimal.ZERO) == 0 || credit.compareTo(BigDecimal.ZERO) == 0) {
//            throw new BusinessException("debit_or_credit_is_zero");
//        }
//        if (debit.subtract(credit).compareTo(BigDecimal.ZERO) != 0) {
//            throw new BusinessException("debit_and_credit_not_equal");
//        }

//        List<FaTransDetails> listFaDetails = new ArrayList<>();
//
//        for (var item : request.getItems()) {
//            item.setFaTransHeaderId(result.getId());
//
//            FaTransDetails transDetail = FaTransDetails.of(cid, uid, item);
//            if (result.getAssetId() != null) {
//                transDetail.setAssetId(result.getAssetId());
//            }
//            /**
//             * create items from new transaction
//             **/
//
//            if (request.getPostingType() == null || request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) {
//
//                if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
//
//                    if (transDetail.getLocalAmount() != null) {
//                        if (transDetail.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
//                            transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
//                        }
//                    }
//
//                    if (transDetail.getTransactionAmount() != null) {
//                        transDetail.setTransactionAmount(transDetail.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
//                    }
//                }
//
//            }
//
//            /**
//             * create items from old transaction
//             **/
//
//            else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) { //ghi dao
//
//                transDetail.setRecordType(transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT) ? Constants.TRANSACTION_RECORD_TYPE_DEBIT : Constants.TRANSACTION_RECORD_TYPE_CREDIT);
//
//                if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
//                    transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
//                    transDetail.setTransactionAmount(transDetail.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
//                }
//
//            } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am
//
//                if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
//                    transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
//                    transDetail.setTransactionAmount(transDetail.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
//                }
//
//            }
//
//            transDetail.setCompanyId(cid);
//            transDetail.setCreateBy(uid);
//            transDetail.setUpdateBy(uid);
//            transDetail.setStatus(Constants.ENTITY_ACTIVE);
//
//            CoElementDTO coElementDTO = CoElement.toDTOFromFaDetailsDTO(cid, uid, item);
//            CoElement coElement = CoElement.of(cid, uid, coElementDTO);
//
//            coElement.setCompanyId(cid);
//            coElement.setCreateBy(uid);
//            coElement.setUpdateBy(uid);
//            coElement.setStatus(Constants.ENTITY_ACTIVE);
//
//
//            if (transDetail.getLocalAmount() != null) {
//                if (transDetail.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
//                    transDetail = faTransDetailsRepo.save(transDetail);
//
//                    listFaDetails.add(transDetail);
//
//                    if (hasCoElement(MapperUtils.map(coElementDTO, CoElement.class))) {
//                        if (listAccountIdType1.contains(transDetail.getAccountId()) || listAccountIdType3.contains(transDetail.getAccountId())) {
//                            coElement.setTransactionItemId(transDetail.getId());
//                            coElementRepo.save(coElement);
//                        }
//                    }
//                }
//            }
//        }
//
//        DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, request.getDocumentTypeId());
//        // create printFormatLog
//        PrintFormatLogDTO printFormatLogDTO = new PrintFormatLogDTO();
//        printFormatLogDTO.setHeaderTransId(result.getId());
//        printFormatLogDTO.setPrintFormatId(documentTypeDTO.getPrintFormatId());
//        printFormatLogDTO.setPostingDate(request.getPostingDate());
//        var printFormatLog = erpMdModuleService.createPrintFormatLog(cid, uid, printFormatLogDTO);
//
//        Optional<FaTransHeader> optionalFaTransHeader = repo.findById(result.getId());
//        if (optionalFaTransHeader.isPresent()) {
//            optionalFaTransHeader.get().setPrintFormatNumber(printFormatLog.getFormat());
//        }
//
//        repo.save(optionalFaTransHeader.get());
//        result.setPrintFormatNumber(printFormatLog.getFormat());
//
//
//        if (request.getTransactionStage() == Constants.TRANSACTION_HEADER_STATUS.approved.v()) {
//
//            var transHeaderDTO = FaTransHeaderDTO.toGlTransHeaderDTO(result);
//            transHeaderDTO.setExchangeRate(result.getExchangeRate());
//            transHeaderDTO.setFuncId(result.getId());
//
//            List<GlTransDetailsDTO> listGlDetails = new ArrayList<>();
//
//            for (var faToGlItem : listFaDetails) {
//                var itemGL = FaTransDetailsDTO.toGlTransDetailsDTO(faToGlItem, transHeaderDTO);
//                itemGL.setReferenceItemId(faToGlItem.getId());
//                itemGL.setTransactionAmount(itemGL.getTransactionAmount());
//                itemGL.setLocalAmount(itemGL.getLocalAmount());
//                listGlDetails.add(itemGL);
//            }
//
//            transHeaderDTO.setItems(listGlDetails);
//
//            glTransHeaderService.createGeneralLedgerByFA(cid, uid, transHeaderDTO);
//        }


        return result;
    }

    public FaTransHeaderDTO createSingleFaTransHeaderHcm(Long cid, String uid, CreateFaTransHeader request, SalePersonDTO salePersonDTO) {

        FaTransHeader obj = FaTransHeader.of(cid, uid, request);

        if (salePersonDTO == null) {
            salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);
        }
        if (request.getTransactionStage() == null) {
            request.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        }

        obj.setSalePersonId(salePersonDTO.getId());
        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj.setApplication("HCM");
        obj.setType("FA");
        obj = repo.save(obj);

//        if (request.getDocumentNumber() == null || request.getDocumentNumber().isEmpty()) {
//            var invoiceFormatLog = createInvoiceFormatService.create(cid, uid, obj.getId(), request.getInvoiceFormatId());
//            obj.setDocumentNumber(invoiceFormatLog.getNumberRange());
//        }
//
//        obj = repo.save(obj);

        return obj.toDTO();
    }


//    @Transactional
    public List<FaTransHeaderDTO> createMulrequesttiByAsset(Long cid, String uid, CreateFaTransHeaderDTO request) {

        PeriodDTO periodDTO = erpMdModuleService.getPeriod(cid, uid, request.getPeriodId());
        if (periodDTO == null) {
            throw new BusinessException(Constants.ValidationCode.not_found_period);
        }

//        DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, request.getDocumentTypeId());

        List<FaTransDetails> faTransDetailList = new ArrayList<>();
        List<FaTransHeaderDTO> faTransHeaderDTOS = new ArrayList<>();
        request.getDetails().forEach(detail -> {
            FaTransHeader newObj = new FaTransHeader();
            newObj.setAssetId(detail.getAssetId());
            newObj.setCurrencyId(request.getCurrencyId());
            newObj.setDescription(detail.getDescription());
            newObj.setDocDate(request.getDocDate());
            newObj.setPostingDate(request.getPostingDate());
//            newObj.setDocumentNumber();  document_number bảng invoice_format_log
            newObj.setDocumentTypeId(request.getDocumentTypeId());
            newObj.setExchangeRate(request.getExchangeRate());
            newObj.setFiscalYearId(periodDTO.getFiscalYearId());
            newObj.setFuncType(14);
            newObj.setCompanyId(cid);
            newObj.setCreateBy(uid);
            newObj.setModuleId(4L);
            newObj.setPeriodId(request.getPeriodId());
            newObj.setTransactionTypeId(request.getTransactionTypeId());
            newObj.setCancelStatus(0);
            newObj.setStartDeprDate(DateTimeUtils.getStartOfDate(detail.getStartDate()));
            newObj.setRefExportEtc(detail.getReference());
            newObj.setTransactionAmount(detail.getTransactionAmount());
            newObj.setSobId(request.getSobId());
            newObj.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
            newObj.setType("FA");
            newObj.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
//            newObj.setPrintFormatNumber();

            newObj = repo.save(newObj);

            PrintFormatLogDTO printFormatLogDTO = new PrintFormatLogDTO();
            printFormatLogDTO.setHeaderTransId(newObj.getId());
            printFormatLogDTO.setPostingDate(newObj.getPostingDate());
//            printFormatLogDTO.setPrintFormatId(documentTypeDTO.getPrintFormatId());
//            printFormatLogDTO = erpMdModuleService.createPrintFormatLog(cid, uid, printFormatLogDTO);
//            newObj.setPrintFormatNumber(printFormatLogDTO.getFormat());

//            InvoiceFormatLogDTO invoiceFormatLogDTO = new InvoiceFormatLogDTO();
//            invoiceFormatLogDTO.setHeaderTransId(newObj.getId());
//            invoiceFormatLogDTO.setInvoiceFormatId(documentTypeDTO.getInvoiceFormatId());
//            invoiceFormatLogDTO = erpMdModuleService.createInvoiceFormatLog(cid, uid, invoiceFormatLogDTO);
//            newObj.setDocumentNumber(invoiceFormatLogDTO.getNumberRange());
            String documentNumber = generateCode(cid, uid, newObj.getPostingDate());
            newObj.setDocumentNumber(documentNumber);
            newObj = repo.save(newObj);

            FaTransDetails faTransDetails = new FaTransDetails();
            faTransDetails.setCompanyId(cid);
            faTransDetails.setCreateBy(uid);
            faTransDetails.setAssetId(newObj.getAssetId());
            faTransDetails.setAccountId(detail.getDebitAccountId());
            faTransDetails.setFaTransHeaderId(newObj.getId());
            faTransDetails.setLocalAmount(detail.getLocalAmount());
            faTransDetails.setTransactionAmount(detail.getTransactionAmount());
            faTransDetails.setIsAuto(true);
            faTransDetails.setDescription(detail.getDescription());
            faTransDetails.setIndexItem(1);
            faTransDetails.setDescription(detail.getDescription());
            faTransDetails.setRecordType(1);
            faTransDetailList.add(faTransDetails);

            FaTransDetails newObjectDetail = new FaTransDetails();
            newObjectDetail.setCompanyId(cid);
            newObjectDetail.setCreateBy(uid);
            newObjectDetail.setAssetId(newObj.getAssetId());
            newObjectDetail.setAccountId(detail.getCreditAccountId());
            newObjectDetail.setFaTransHeaderId(newObj.getId());
            newObjectDetail.setLocalAmount(detail.getLocalAmount());
            newObjectDetail.setTransactionAmount(detail.getTransactionAmount());
            newObjectDetail.setIsAuto(true);
            newObjectDetail.setDescription(detail.getDescription());
            newObjectDetail.setIndexItem(1);
            newObjectDetail.setDescription(detail.getDescription());
            newObjectDetail.setRecordType(2);
            faTransDetailList.add(newObjectDetail);

            faTransHeaderDTOS.add(MapperUtils.map(newObj, FaTransHeaderDTO.class));
        });
        faTransDetailsRepo.saveAll(faTransDetailList);
        return faTransHeaderDTOS;
    }

    public List<FaTransHeaderDTO> getListByAssetIds(Long cid, String uid, List<Long> assetIds) {
        List<FaTransHeader> faTransHeaders = repo.getListByAssetIds(cid, assetIds);
        return faTransHeaders.stream().map(faTransHeader -> faTransHeader.toDTO()).toList();
    }

    @Transactional
    public List<FaTransHeaderDTO> updateByDocumentNumbers(Long cid, String uid, List<FaTransHeaderDTO> request) {
        if (request == null || request.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.no_data_to_update);
        }

        List<String> documentNumbers = request.stream()
                .map(FaTransHeaderDTO::getDocumentNumber)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        List<FaTransHeader> faTransHeaders = repo.findAllByCompanyIdAndStatusAndDocumentNumberIn(
                cid, Constants.ENTITY_ACTIVE, documentNumbers
        );

        Map<String, FaTransHeaderDTO> dtoMap = request.stream()
                .collect(Collectors.toMap(FaTransHeaderDTO::getDocumentNumber, Function.identity(), (a, b) -> a));

        List<FaTransHeaderDTO> newFaTransHeaderDTOS = new ArrayList<>();
        for (FaTransHeader header : faTransHeaders) {
            FaTransHeaderDTO dto = dtoMap.get(header.getDocumentNumber());
            if (dto == null) continue;

            if (dto.getFuncType() != null) {
                FaTransHeader newHeader = new FaTransHeader();
                BeanUtils.copyProperties(header, newHeader);
                newHeader.setId(null);
                newHeader.setFuncType(dto.getFuncType());
                if (dto.getTransactionAmount() != null) {
                    newHeader.setTransactionAmount(dto.getTransactionAmount());
                }
                CreateFaTransHeader createFaTransHeader = MapperUtils.map(newHeader.toDTO(), CreateFaTransHeader.class);
                validateTransactionRequest(cid, uid, createFaTransHeader);

                List<AutoFieldDTO> autoFieldDTOS = erpMdModuleService.getAutoFieldByModuleIdAndFuncType(cid, uid,
                        Constants.MODULE_ID.FA.v(), Constants.FUNC_TYPE.asset_revaluation.v());
                Long transactionTypeId = Optional.ofNullable(autoFieldDTOS)
                        .filter(list -> !list.isEmpty())
                        .map(List::getFirst)
                        .map(AutoFieldDTO::getItems)
                        .map(List::getFirst)
                        .map(AutoFieldDetailDTO::getTransactionTypeId)
                        .orElse(null);
//                Long documentTypeId = Optional.ofNullable(autoFieldDTOS)
//                        .filter(list -> !list.isEmpty())
//                        .map(List::getFirst)
//                        .map(AutoFieldDTO::getItems)
//                        .map(List::getFirst)
//                        .map(AutoFieldDetailDTO::getDocumentTypeId)
//                        .orElse(null);

                newHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
                newHeader.setTransactionTypeId(transactionTypeId);
//                newHeader.setDocumentTypeId(documentTypeId);
                FaTransHeader savedHeader = repo.save(newHeader);

//                var document = erpMdModuleService.getDocumentTypeById(cid, uid, header.getDocumentTypeId());

//                if (document != null) {
//                    var invoiceFormatLog = new InvoiceFormatLogDTO();
//                    invoiceFormatLog.setHeaderTransId(savedHeader.getId());
//                    invoiceFormatLog.setInvoiceFormatId(document.getInvoiceFormatId());
//                    InvoiceFormatLogDTO invoice = erpMdModuleService.createInvoiceFormatLog(cid, uid, invoiceFormatLog);
//                    if (invoice != null) {
//                        newHeader.setDocumentNumber(invoice.getNumberRange());
//                        repo.save(newHeader);
//                    }
//                }
                String documentNumber = generateCode(cid, uid, newHeader.getPostingDate());
                newHeader.setDocumentNumber(documentNumber);
                repo.save(newHeader);
                List<FaTransDetails> details = faTransDetailsRepo.findAllByCompanyIdAndFaTransHeaderIdAndStatus(
                        cid, header.getId(), Constants.ENTITY_ACTIVE
                );

                List<FaTransDetails> newDetails = new ArrayList<>();
                for (FaTransDetails detail : details) {
                    FaTransDetails newDetail = new FaTransDetails();
                    BeanUtils.copyProperties(detail, newDetail);
                    newDetail.setId(null);

                    BigDecimal oldAmount = detail.getTransactionAmount() != null ? detail.getTransactionAmount() : BigDecimal.ZERO;
                    BigDecimal newAmount = dto.getTransactionAmount() != null ? dto.getTransactionAmount() : oldAmount;
                    BigDecimal localAmount = newAmount.subtract(oldAmount);

                    if (localAmount.compareTo(BigDecimal.ZERO) < 0) {
                        newDetail.setRecordType(
                                detail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)
                                        ? Constants.TRANSACTION_RECORD_TYPE_DEBIT
                                        : Constants.TRANSACTION_RECORD_TYPE_CREDIT
                        );
                    }
                    newDetail.setLocalAmount(localAmount);
                    newDetail.setTransactionAmount(localAmount);
                    newDetails.add(newDetail);
                }

                for (FaTransDetails d : newDetails) {
                    d.setFaTransHeaderId(savedHeader.getId());
                }
                faTransDetailsRepo.saveAll(newDetails);

                FaTransHeaderDTO newFaTransHeaderDTO = savedHeader.toDTO();
                newFaTransHeaderDTO.setAssetJoinId(dto.getAssetJoinId());

                newFaTransHeaderDTOS.add(newFaTransHeaderDTO);
            } else {
                if (dto.getTransactionAmount() != null) {
                    header.setTransactionAmount(dto.getTransactionAmount());
                }
                List<FaTransDetails> details = faTransDetailsRepo.findAllByCompanyIdAndFaTransHeaderIdAndStatus(
                        cid, header.getId(), Constants.ENTITY_ACTIVE
                );

                for (FaTransDetails detail : details) {
                    if (dto.getTransactionAmount() != null) {
                        detail.setTransactionAmount(dto.getTransactionAmount());
                        detail.setLocalAmount(dto.getTransactionAmount());
                    }
                }
                faTransDetailsRepo.saveAll(details);
            }
        }

        repo.saveAll(faTransHeaders);
        return newFaTransHeaderDTOS;
    }

    public FaTransHeaderDTO changeStatus(Long cid, String uid, Long id, String state) {
        FaTransHeader faTransHeader = repo.findById(id)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.transaction_header_not_found));
        faTransHeader.setState(state);
        faTransHeader.setUpdateBy(uid);
        return FaTransHeader.toDTO(repo.save(faTransHeader));
    }

    @Transactional
    public FaTransHeader sendRequest(Long cid, Long id, String uid, Integer state, FaTransHeaderDTO req, Set<String> include) {
        FaTransHeader form = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(GlTransHeader.class, id));
        if (Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
            workflowService.cancelRequest(RequestContext.of(cid, uid), form.getId(), "fa_trans_header", form.getType());
            form.setTransactionStage(state);
            repo.save(form);
            return form;
        }
        startProcess(cid, uid, form, req.getLocale());
        form.setTransactionStage(state);
        repo.save(form);
        return form;
    }

    private void startProcess(Long cid, String uid, FaTransHeader faTransHeader, String locale) {
        String entityName = Pattern.compile("(?=\\p{Upper})").splitAsStream(FaTransHeader.class.getSimpleName()).map(String::toLowerCase).collect(Collectors.joining("_"));
        Map<String, Object> variables = com.xdp.erp.accounting.utils.MapUtils.processMapperData(JsonObject.mapFrom(faTransHeader).getMap());
        workflowService.startRequest(RequestContext.of(cid, uid), faTransHeader.getId(), "fa_trans_header", faTransHeader.getType(), faTransHeader.getDocumentNumber(), variables);
    }

    @Transactional
    public void finishRequest(Long cid, String uid, Map<String, Object> payload, Integer state) {
        Long rootId = org.apache.commons.collections.MapUtils.getLong(payload, "rootId", 0L);
        log.info("-------> uid: {}", uid);
        Long processInstanceId = org.apache.commons.collections.MapUtils.getLong(payload, "processInstanceId", 0L);
        if (CompareUtil.compare(rootId, 0L) && CompareUtil.compare(processInstanceId, 0L)) {
            throw new BusinessException(Constants.ValidationCode.invalid_workflow);
        }
        FaTransHeader form = repo.findByCompanyIdAndId(cid, rootId).orElseThrow(() -> new EntityNotFoundException(FaTransHeader.class, rootId));
        form.setTransactionStage(state);
        var period = erpMdModuleService.getPeriod(cid, uid, form.getPeriodId());
        form.setFiscalYearId(period.getFiscalYearId());
        if (Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            // ----------- duyệt chứng từ hủy
            var faTransHeaderFrom = repo.findByCompanyIdAndId(cid, form.getCancelFromId()).orElse(null);
            var sum = BigDecimal.ZERO;

            if (form.getCancelStatus() != null && form.getCancelStatus().equals(CANCEL)) {
//                    var assetAccounting = assetAccountingRepo.findByCompanyIdAndAssetId(cid, faTransHeader.getAssetId()).orElse(null);
                if (faTransHeaderFrom != null) {
                    var items = faTransDetailsRepo.findAllByCompanyIdAndFaTransHeaderIdAndStatus(cid, form.getId(), Constants.ENTITY_ACTIVE);
                    var checkLocalAmount = false;

                    for (var item : items) {
                        if (item.getIsAuto() != null && item.getIsAuto()) {
                            sum = sum.add(item.getLocalAmount());
                        }
                    }

                    faTransHeaderFrom.setCancelStatus(CANCELED);
                    //update cancelToId
                    faTransHeaderFrom.setCancelFromId(form.getId());
                    //------
                    faTransHeaderFrom.setUpdateBy(uid);
                    repo.save(faTransHeaderFrom);
                    // update asset accounting

                } else {
                    throw new BusinessException(Constants.ValidationCode.cancelled_record_not_found);
                }


            }

            // ----------- end
            AssetAccounting assetAccounting = assetAccountingRepo.findByCompanyIdAndAssetId(cid, form.getAssetId()).orElse(new AssetAccounting());


            if (!Objects.equals(form.getCancelStatus(), CANCEL)) {
                if (!assetAccounting.isNew()) {
                    if (assetAccounting.getStartDeprDate() == null) {
                        assetAccounting.setStartDeprDate(form.getStartDeprDate());
                        assetAccounting.setAssetStatus(Constants.ASSET_STATUS.in_use.v());
                        assetAccountingRepo.save(assetAccounting);
                    } else {
                        if (Objects.equals(form.getFuncType(), Constants.FUNC_TYPE.asset_acquisition.v()) && !assetAccounting.getStartDeprDate().equals(form.getStartDeprDate())) {
                            throw new BusinessException(Constants.ValidationCode.trans_header_start_depr_date_is_not_match);
                        }
                    }
                }
            }

            //check period module GL

            var extendPeriod = erpMdModuleService.getPeriodByIdAndModuleId(cid, uid, form.getPeriodId(), Constants.MODULE_ID.FA.v());

            if (extendPeriod.size() > 1) {
                throw new BusinessException(Constants.ValidationCode.period_is_invalid);
            }

            if (!extendPeriod.get(0).getIsOpen()) {
                throw new BusinessException(Constants.ValidationCode.please_open_period);
            }

            form.setApprovedBy(uid);
            form.setApprovedDate(Instant.now());

            form.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());

            form = repo.save(form);

            var details = faTransDetailsRepo.findAllByCompanyIdAndFaTransHeaderIdAndStatus(cid, form.getId(), Constants.ENTITY_ACTIVE);
            var detailIsAuto = details.stream().filter(o -> o.getIsAuto() != null && o.getIsAuto()).findFirst().orElse(null);

            if (assetAccounting.isNew()) {
                assetAccounting.setAssetId(form.getAssetId());
                assetAccounting.setStartDeprDate(form.getStartDeprDate());

                assetAccounting.setCompanyId(form.getCompanyId());
                assetAccounting.setCreateBy(form.getUpdateBy());
                assetAccounting.setUpdateBy(form.getUpdateBy());
                assetAccounting.setStatus(Constants.ENTITY_ACTIVE);
            } else {
                assetAccounting.setUpdateBy(form.getUpdateBy());
                if (Objects.equals(assetAccounting.getAssetStatus(), Constants.ASSET_STATUS.not_use.v())) {
                    assetAccounting.setAssetStatus(Constants.ASSET_STATUS.in_use.v());
                }
                if (assetAccounting.getStartDeprDate() == null) {
                    assetAccounting.setStartDeprDate(form.getStartDeprDate());
                }
            }
            if (Objects.equals(form.getFuncType(), Constants.FUNC_TYPE.asset_acquisition.v())) {
                if (assetAccounting.isNew()) {
                    assetAccounting.setAssetStatus(Constants.ASSET_STATUS.in_use.v());
                    assetAccounting.setExpiredUl(0);
                    assetAccounting.setAccumulatedDepr(BigDecimal.ZERO);
                }
            }
            BigDecimal positive = BigDecimal.valueOf(1);
            if (Objects.equals(form.getFuncType(), Constants.FUNC_TYPE.asset_retirement.v()) || (Objects.equals(form.getFuncType(), Constants.FUNC_TYPE.asset_revaluation.v()) && form.getPositive() == Constants.POSITIVE.negative.v())) {
                positive = BigDecimal.valueOf(-1);
            }
            if (Objects.equals(form.getFuncType(), Constants.FUNC_TYPE.asset_acquisition.v()) || Objects.equals(form.getFuncType(), Constants.FUNC_TYPE.asset_revaluation.v())) {
                if (!Objects.equals(form.getCancelStatus(), CANCEL)) {
                    assetAccounting.setCurrentValue(assetAccounting.isNew() ? detailIsAuto == null ? BigDecimal.ZERO : detailIsAuto.getLocalAmount() : assetAccounting.getCurrentValue().add((detailIsAuto.getLocalAmount().abs().multiply(positive))));
                }
            }

            if (Objects.equals(form.getFuncType(), Constants.FUNC_TYPE.asset_retirement.v())) {
                assetAccounting.setAssetStatus(Constants.ASSET_STATUS.retired.v());
            }

            if (Objects.equals(form.getFuncType(), Constants.FUNC_TYPE.asset_disposal.v()) || Objects.equals(form.getFuncType(), Constants.FUNC_TYPE.asset_retirement.v())) {
                assetAccounting.setAssetStatus(Constants.ASSET_STATUS.retired.v());
                assetAccounting.setLiquidatedDate(form.getDocDate());
            }
            assetAccountingRepo.save(assetAccounting);

            if (form.getFuncType().equals(Constants.FUNC_TYPE.asset_group_transfer.v())) {
                erpMdModuleService.updateAssetGroup(cid, uid, form.getAssetId(), form.getNewAssetGroupId());
            }

            var transHeaderDTO = FaTransHeaderDTO.toGlTransHeaderDTO(form.toDTO());
            transHeaderDTO.setExchangeRate(form.getExchangeRate());
            transHeaderDTO.setFuncId(form.getId());

            if (form.getFuncType() != null) {
                if (form.getFuncType().equals(Constants.FUNC_TYPE.asset_acquisition.v())) {
                    transHeaderDTO.setFuncType(Constants.FUNC_TYPE.asset_acquisition.v());
                } else if (form.getFuncType().equals(Constants.FUNC_TYPE.asset_disposal.v())) {
                    transHeaderDTO.setFuncType(Constants.FUNC_TYPE.asset_disposal.v());
                } else if (form.getFuncType().equals(Constants.FUNC_TYPE.asset_group_transfer.v())) {
                    transHeaderDTO.setFuncType(Constants.FUNC_TYPE.asset_group_transfer.v());
                } else if (form.getFuncType().equals(Constants.FUNC_TYPE.asset_retirement.v())) {
                    transHeaderDTO.setFuncType(Constants.FUNC_TYPE.asset_retirement.v());
                } else if (form.getFuncType().equals(Constants.FUNC_TYPE.asset_revaluation.v())) {
                    transHeaderDTO.setFuncType(Constants.FUNC_TYPE.asset_revaluation.v());
                }
            }

            var listFaDetails = faTransDetailsRepo.findAllByCompanyIdAndFaTransHeaderIdAndStatus(cid, form.getId(), Constants.ENTITY_ACTIVE);
            List<GlTransDetailsDTO> listGlDetails = new ArrayList<>();

            for (var faToGlItem : listFaDetails) {
                var itemGL = FaTransDetailsDTO.toGlTransDetailsDTO(faToGlItem, transHeaderDTO);
                itemGL.setReferenceItemId(faToGlItem.getId());
                itemGL.setTransactionAmount(itemGL.getTransactionAmount());
                itemGL.setLocalAmount(itemGL.getLocalAmount());
                listGlDetails.add(itemGL);
            }

            transHeaderDTO.setItems(listGlDetails);
            transHeaderDTO.setCancelStatus(form.getCancelStatus());
            transHeaderDTO.setPostingType(form.getPostingType());

            var glCancel = glTransHeaderRepo.findByCompanyIdAndStatusAndFuncId(cid, Constants.ENTITY_ACTIVE, form.getCancelFromId()).orElse(null);
            transHeaderDTO.setCancelFromId(glCancel != null ? glCancel.getId() : null);

            var gl = glTransHeaderService.createGeneralLedgerByFA(cid, form.getCreateBy(), transHeaderDTO);

            if (Objects.equals(form.getCancelStatus(), CANCEL)) {
                //---------------------
                if (glCancel != null) {
                    glCancel.setCancelFromId(gl.getId());
                    glCancel.setCancelStatus(CANCELED);
                    glTransHeaderRepo.save(glCancel);
                }
            }

            // Tạo liên kết CO
            List<CoElement> coe = new ArrayList<>();
            var listAccountByType = erpMdModuleService.listAccountIds(cid, uid, "1,2,3"); //type of account

            var listAccountIdType1 = new ArrayList<Long>();
            for (var ErpAccountDTO : listAccountByType) {

                if (ErpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_REVENUE_COST)) {
                    listAccountIdType1.add(ErpAccountDTO.getId());
                }
            }
            List<Long> assetIds = new ArrayList<>();
            assetIds.add(form.getAssetId());
            var asset = new AssetDTO();
            if (form.getAssetId() != null) {
                asset = erpMdModuleService.getAssetById(cid, uid, form.getAssetId());
            } else {
                asset = null;
            }
            for (FaTransDetails item : details) {
                CoElementDTO coElementDTO = CoElement.toDTOFromFaDetailsDTO(cid, uid, item.toDTO());
                CoElement coElement = CoElement.of(cid, uid, coElementDTO);

                if (asset != null) {
                    coElement.setSegment01(asset.getSegment01());
                    coElement.setSegment02(asset.getSegment02());
                    coElement.setSegment03(asset.getSegment03());
                    coElement.setSegment04(asset.getSegment04());
                    coElement.setSegment05(asset.getSegment05());
                    coElement.setSegment06(asset.getSegment06());
                    coElement.setSegment07(asset.getSegment07());
                    coElement.setSegment08(asset.getSegment08());
                    coElement.setSegment09(asset.getSegment09());
                    coElement.setSegment10(asset.getSegment10());
                }

                coElement.setCompanyId(cid);
                coElement.setCreateBy(uid);
                coElement.setUpdateBy(uid);
                coElement.setStatus(Constants.ENTITY_ACTIVE);

                if (hasCoElement(coElement)) {
                    if (listAccountIdType1.contains(item.getAccountId())) {
                        coElement.setTransactionItemId(item.getId());
                        coe.add(coElement);
                    }
                }
            }
            if (!coe.isEmpty()) {
                coElementRepo.saveAll(coe);
            }
            if (form.getCancelStatus() != null && form.getCancelStatus().equals(CANCEL)) {
                if (faTransHeaderFrom != null) {
                    if (faTransHeaderFrom.getAssetId() != null) {
                        var assetAccounting1 = assetAccountingRepo.findByCompanyIdAndAssetId(cid, faTransHeaderFrom.getAssetId()).orElse(null);

                        if (assetAccounting1 != null) {
                            if (Objects.equals(faTransHeaderFrom.getFuncType(), Constants.FUNC_TYPE.asset_retirement.v()) || Objects.equals(faTransHeaderFrom.getFuncType(), Constants.FUNC_TYPE.asset_disposal.v())) { // check ghi giảm tài sản và thanh lý
                                assetAccounting1.setLiquidateReason(null);
                                assetAccounting1.setLiquidatedDate(null);
                                assetAccounting1.setAssetStatus(Constants.ASSET_STATUS.in_use.v());
                                assetAccountingRepo.save(assetAccounting1);
                            } else { // ghi tăng - đảo ngược đúng công thức phiếu gốc đã dùng khi duyệt (abs + positive), không cộng thẳng dấu tự nhiên (debit/credit) của item phiếu hủy
                                BigDecimal positiveFrom = BigDecimal.valueOf(1);
                                if (Objects.equals(faTransHeaderFrom.getFuncType(), Constants.FUNC_TYPE.asset_revaluation.v()) && faTransHeaderFrom.getPositive() == Constants.POSITIVE.negative.v()) {
                                    positiveFrom = BigDecimal.valueOf(-1);
                                }
                                var currentValue = assetAccounting1.getCurrentValue();
                                var reverseDelta = sum.abs().multiply(positiveFrom).negate();
                                var total = currentValue.add(reverseDelta);
                                assetAccounting1.setCurrentValue(total);
                                assetAccounting1 = assetAccountingRepo.save(assetAccounting1);

                                if (Objects.equals(faTransHeaderFrom.getFuncType(), Constants.FUNC_TYPE.asset_acquisition.v())) {
                                    var listFaByAssetId = repo.findByCompanyIdAndAssetIdAndStatus(cid, faTransHeaderFrom.getAssetId(), Constants.ENTITY_ACTIVE);
                                    var check = true;
                                    for (var fa : listFaByAssetId) {

                                        if (!Objects.equals(fa.getCancelStatus(), CANCELED) && !Objects.equals(fa.getCancelStatus(), CANCEL)) {
                                            check = false;
                                            break;
                                        }
                                    }
                                    if (check) {
                                        assetAccounting1.setAssetStatus(Constants.ASSET_STATUS.not_use.v());
                                        assetAccounting1.setStartDeprDate(null);
                                        assetAccountingRepo.save(assetAccounting1);
                                    }
                                }
                            }
                        }

                    }
                }
            }
        }
        log.info("---> FA.finishRequest() ---> state: {}", state);
        log.info("---> FA.finishRequest() ---> form: {}", form);
        form.setTransactionStage(state);
        repo.save(form);
    }

//    public Long getByProcessInstance(Long cid, String uid, Long processInstanceId) {
//        return repo.findByCompanyIdAndProcessInstanceId(cid, processInstanceId)
//                .map(FaTransHeader::getId)
//                .orElse(null);
//    }


        @Transactional
    public Map<String, Object> importHeaders(Long cid, String uid, List<FaTransHeaderBatch> headers) {
        Map<String, Object> errors = new ConcurrentHashMap<>();
        Map<Long, Object> error = valid(cid, uid, headers);
        if (error != null && !error.isEmpty()) {
            errors.put("errors", error);
            return errors;
        }
        List<FaTransDetails> itemTransactions = new ArrayList<>();
        List<FaTransHeader> invHeaders = new ArrayList<>();
        headers.forEach(header -> {
            FaTransHeader invHeader = build(cid, uid, header.toDTO());
            invHeaders.add(invHeader);
            itemTransactions.addAll(createBatch(cid, uid, invHeader, header.getItems()));
        });
            repo.saveAll(invHeaders);
            faTransDetailsRepo.saveAll(itemTransactions);
            return null;
    }

    public Map<Long, Object> valid(Long cid, String uid, List<FaTransHeaderBatch> headers) {
        Map<Long, Object> error = new ConcurrentHashMap<>();
        headers.forEach(header -> {
            FaTransHeaderDTO dto = header.toDTO();
            Map<String, Object> headerError = validate(cid, uid, dto);
            if (headerError != null && !headerError.isEmpty()) {
                error.put(dto.getId(), headerError);
            }
            Map<Long, Object> transError = validBatch(cid, uid, header.getItems());
            if (transError != null && !transError.isEmpty()) {
                error.putAll(transError);
            }
        });
        return error;
    }

    @Transactional
    public Map<Long, Object> validBatch(Long cid, String uid, List<FaTransDetailsDTO> DTOs) {
        if (ObjectUtils.isEmpty(DTOs)) {
            throw new BusinessException(Constants.ValidationCode.import_data_empty);
        }
        Map<Long, Object> errors = new ConcurrentHashMap<>();
        return errors;
    }

    public Map<String, Object> validate(Long cid, String uid, FaTransHeaderDTO dto) {
        Map<String, Object> errors = new ConcurrentHashMap<>();
        if (dto.getAssetId() == null) {
            errors.put("siteId", MessageContext.getMessage("site_id_required"));
        }
        return errors;
    }

    public FaTransHeader build(Long cid, String uid, FaTransHeaderDTO dto) {
        return FaTransHeader.of(cid, uid, dto);
    }


    @Transactional
    public List<FaTransDetails> createBatch(Long cid, String uid, FaTransHeader invHeader, List<FaTransDetailsDTO> DTOs) {
        try {
            List<FaTransDetails> itemTransactions = new ArrayList<>();
            for (FaTransDetailsDTO dto : DTOs) {
                FaTransDetails itemTransaction = FaTransDetails.of(cid, uid, dto);
                itemTransaction.setFaTransHeaderId(invHeader.getId());
                itemTransaction.setCompanyId(cid);
                itemTransaction.setCreateBy(uid);
                itemTransaction.setUpdateBy(uid);
                itemTransaction.setStatus(dto.getStatus() == null ? Constants.ENTITY_ACTIVE : dto.getStatus());
                itemTransactions.add(itemTransaction);
            }
            return itemTransactions;
        } catch (Exception ex) {
            throw new BusinessException(Constants.ValidationCode.create_batch_failed);
        }
    }

    public TaskCountResponse countTask(RequestContext context) {
        return repo.countTaskSummary(context.getCompanyId(), context.getRequester());
    }

}
