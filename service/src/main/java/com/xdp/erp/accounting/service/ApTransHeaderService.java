package com.xdp.erp.accounting.service;


import io.vertx.core.json.JsonObject;
import tools.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.config.FmServiceProperties;
import com.xdp.erp.accounting.dto.CurrencyDetailDTO;
import com.xdp.erp.accounting.dto.*;
import com.xdp.erp.accounting.dto.ManagementAccountingDTO;
import com.xdp.erp.accounting.dto.trialBalance.ApSignedAmountDTO;
import com.xdp.erp.accounting.dto.trialBalance.OffSettingItemReportAp;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.new_feature.service.TreasuryPaymentService;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.repo.custom.RunningImportRepo;
import com.xdp.erp.accounting.request.*;
import com.xdp.erp.accounting.request.importExel.ApTransImport;
import com.xdp.erp.accounting.request.importExel.ImportModelResponse;
import com.xdp.erp.accounting.request.oldMd.ApproveRequest;
import com.xdp.erp.accounting.share.dto.*;
import com.xdp.erp.accounting.utils.*;
import com.xdp.md.sdk.dto.erp.*;
import com.xdp.fm.sdk.api.ShareTransactionAPI;
import com.xdp.fm.sdk.dto.BudgetTransactionDTO;
import com.xdp.fm.sdk.payload.request.IntegratedTransactionRequest;
import com.xdp.fm.sdk.payload.response.BudgetTransactionResponse;
import com.xdp.fm.sdk.utils.AppConstants;
import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.service.EventPublish;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.CompareUtil;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.lib.utils.MessageContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.workflow.sdk.service.WorkflowService;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;

@Service
//@Transactional
@Slf4j
@AllArgsConstructor
public class ApTransHeaderService {

    public static final Integer CANCELED = 2;
    public static final Integer CANCEL = 1;
    private final ApTransHeaderRepo repo;

    private final FaTransHeaderRepo repoFa;
    private final FaTransDetailsRepo faTransDetailsRepo;
    private final AssetAccountingRepo assetAccountingRepo;

    private final ApTransDetailsRepo apTransDetailsRepo;

    private final ArTransHeaderRepo arTransHeaderRepo;

    private final ArTransDetailsRepo arTransDetailsRepo;

    private final ErpMdModuleService erpMdModuleService;

    private final CoElementRepo coElementRepo;

    private final InvoiceService invoiceService;

    private final InvoiceRepo invoiceRepo;

    private final GlTransHeaderService glTransHeaderService;

    private final GlTransDetailsService glTransDetailsService;

    private final AccountHistoryService accountHistoryService;

    private final AccountVendorHistoryService accountVendorHistoryService;

    private final AccountCustomerHistoryService accountCustomerHistoryService;

    private final CreateInvoiceFormatService createInvoiceFormatService;

    private final AccountVendorHistoryRepo accountVendorHistoryRepo;

    private final GlTransHeaderRepo glTransHeaderRepo;

    private final GlTransDetailsRepo glTransDetailsRepo;

    private final OffsettingHeaderRepo offsettingHeaderRepo;

    private final OffsettingItemRepo offsettingItemRepo;

    private final OffsettingAccountService offsettingAccountService;

    private final ErpInvService erpInvService;

    private final DataProcessAutoCreateRepo dataProcessAutoCreateRepo;
    private final ObjectMapper objectMapper;

    private final ShareTransactionAPI shareTransactionAPI;

    private final static String SOURCE = "erp-accounting-service-v2";
    private final static String TYPE = "ERP-AP";
    private final FmServiceProperties properties;

    private final WorkflowService workflowService;
    private final WorkflowConfigRepo workflowConfigRepo;

    private final CoElementDetailRepo coElementDetailRepo;

    private final RunningImportRepo runningImportRepo;

    private SupportService supportService;

    private final ApplicationContext applicationContext;
    private final AccountHistoryLockService accountHistoryLockService;
    private final TreasuryPaymentService treasuryPaymentService;

    @Autowired
    EventPublish eventPublish;

    public ApTransHeaderDTO createSingleApTransHeader(Long cid, String uid, ApTransHeaderDTO request,
                                                      ExtendSalePersonDTO salePersonDTO) {
        if (salePersonDTO == null && !uid.equals("system")) {
            salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);
        }
        ApTransHeader obj = ApTransHeader.of(cid, uid, request);
        if (request.getTransStage() == null) {
            request.setTransStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        }
        if (salePersonDTO == null) {
            obj.setSalePersonId(1L); // uid = system
        } else {
            if (salePersonDTO.getCompanyCodeStatus().equals(Constants.ENTITY_INACTIVE)) {
                throw new BusinessException("company-code-is-inactive");
            } else {
                obj.setSalePersonId(salePersonDTO.getId());
            }
        }
        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setType("AP");
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        if (!ObjectUtils.isEmpty(request.getDocumentNumber()) && !Objects.isNull(request.getId())) {
            obj.setDocumentNumber(request.getDocumentNumber());
        } else {
            String documentNumber = generateCode(cid, uid, obj.getPostingDate());
            obj.setDocumentNumber(documentNumber);
        }
        PeriodDTO periodDTO = erpMdModuleService.getPeriod(cid, uid, request.getPeriodId());
        if (periodDTO == null) {
            throw new BusinessException(errorMessage("period-not-found-with-id", request.getPeriodId()));
        }
        Long fiscalYearId = periodDTO.getFiscalYearId();
        if (fiscalYearId == null) {
            throw new BusinessException(errorMessage("fiscal-year-not-found-for-period", request.getPeriodId()));
        }
        obj.setFiscalYearId(fiscalYearId);
        /*
        // create printFormatLog
        if (!ObjectUtils.isEmpty(request.getPrintFormatNumber()) && !Objects.isNull(request.getId())) {
            obj.setPrintFormatNumber(request.getPrintFormatNumber());
        } else {
            PrintFormatLogDTO printFormatLogDTO = new PrintFormatLogDTO();
            printFormatLogDTO.setHeaderTransId(obj.getId());
            printFormatLogDTO.setPrintFormatId(documentTypeDTO.getPrintFormatId());
            printFormatLogDTO.setPostingDate(request.getPostingDate());
            var printFormatLog = erpMdModuleService.createPrintFormatLog(cid, uid, printFormatLogDTO);
            obj.setPrintFormatNumber(printFormatLog.getFormat());
        }
        */
        obj = repo.save(obj);
        return obj.toDTO();
    }

    public BudgetTransactionResponse checkValidIntegration(Long cid, String uid, IntegratedTransactionRequest integratedTransactionRequest) {
        return shareTransactionAPI.checkData(RequestContext.of(cid, uid), integratedTransactionRequest);
    }

    public BudgetTransactionResponse checkIntegration(Long cid, String uid, CreateApTransHeaderDTO payload) {
        if (payload.getPoType() != null && payload.getPoType() == 1) { // importRevice ko cần check FM
            return new BudgetTransactionResponse();
        }
        if (!cid.equals(properties.getCid())) {
            return new BudgetTransactionResponse();
        }
        IntegratedTransactionRequest integratedTransactionRequest = toIntegratedTransactionRequest(cid, uid, payload, new HashSet<>());
        return shareTransactionAPI.checkData(RequestContext.of(cid, uid), integratedTransactionRequest);
    }

    public BudgetTransactionResponse checkFm(Long cid, String uid, Long apTransHeaderId) {
        try {
            ApTransHeader apTransHeader = repo.findByCompanyIdAndId(cid, apTransHeaderId)
                    .orElseThrow(() -> new EntityNotFoundException("APTransHeader not found with id: " + apTransHeaderId));
            var listTransactionItem = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, apTransHeaderId, Constants.ENTITY_ACTIVE);
            IntegratedTransactionRequest integratedTransactionRequest = toIntegratedTransactionRequestPending(cid, uid, apTransHeader, listTransactionItem, new HashSet<>());
            return shareTransactionAPI.checkData(RequestContext.of(cid, uid), integratedTransactionRequest);
        } catch (Exception ex) {
            return new BudgetTransactionResponse();
        }
    }

    private ItemGroupDTO findLevel3Parent(ItemGroupDTO currentGroup, Map<Long, ItemGroupDTO> mapGroupDto) {
        ItemGroupDTO current = currentGroup;

        while (current != null && current.getItemLevel() > 3) {
            Long parentId = current.getParentId();
            if (parentId != null && mapGroupDto.containsKey(parentId)) {
                current = mapGroupDto.get(parentId);
            } else {
                return null; // Không tìm thấy parent
            }
        }

        // Trả về group level 3 hoặc null nếu không tìm thấy
        return (current != null && current.getItemLevel() == 3) ? current : null;
    }

    public String randomCode(Long cid, Instant date) {
        date = date != null ? date : Instant.now();
        SimpleDateFormat formatter = new SimpleDateFormat("yyyyMMdd");
        String formattedDate = formatter.format(date);
        String result;

        do {
            int number = ThreadLocalRandom.current().nextInt(1000, 10000);
            result = "AP_" + formattedDate + "_" + number;
        } while (
                repo.findByCompanyIdAndPrintFormatNumber(cid, result).isPresent()
        );
        return result;
    }

    IntegratedTransactionRequest toIntegratedTransactionRequest(Long cid, String uid, CreateApTransHeaderDTO payload, Set<String> deleteKeyIds) {
        IntegratedTransactionRequest request = new IntegratedTransactionRequest();
        String documentCode = payload.getPrintFormatNumber();
        if (documentCode != null) {
            documentCode = randomCode(cid, payload.getPostingDate());
        }
        request.setSource(SOURCE);
        request.setName(documentCode);
        request.setDocumentCode(documentCode);
        request.setTransactionType(TYPE);
        request.setTransactionDate(payload.getPostingDate());
        request.setResponsibleId(uid);
        request.setDescription(payload.getDescription());
        request.setThrow(false);
        request.setDeleteIntegrationKeys(deleteKeyIds);

        List<BudgetTransactionDTO> budgetTransactions = new ArrayList<>();

        SegmentDTO segmentDTO = erpMdModuleService.getSegmentByCode(cid, uid, "CC001");
        List<ApTransDetailDTO> items = payload.getItems();
        if (items == null || items.isEmpty()) {
            return request;
        }
        Map<Long, String> mapIdNameSegment = erpMdModuleService.getAllSegmentValue(cid, uid).stream().collect(Collectors.toMap(SegmentValueDTO::getId, SegmentValueDTO::getSegmentValueCode));
//        Map<Long, String> mapActivity = erpCoService.listActivityCenter(cid, uid);

        Map<Long, ErpAccountDTO> mapAccount = erpMdModuleService.listAccountByIds(cid, uid, payload.getItems().stream().map(a -> a.getAccountId()).collect(Collectors.toSet())).stream().collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity()));
        Map<Long, TaxDTO> taxDTOMap = new HashMap<>();
        List<Long> taxtIds = payload.getItems().stream().filter(x -> x.getTaxId() != null).map(item -> item.getTaxId()).collect(Collectors.toList());
        if (!taxtIds.isEmpty()) {
            taxDTOMap = erpMdModuleService.getListTaxByIds(cid, uid, taxtIds, Constants.ENTITY_ACTIVE).stream().collect(Collectors.toMap(TaxDTO::getId, Function.identity()));
        }


        for (ApTransDetailDTO detailsDTO : payload.getItems()) {
            Long activityCenterId = 0L;
            if (Objects.isNull(detailsDTO.getActivityCenterId())) continue;
            String accountCode = null;
            ErpAccountDTO ErpAccountDTO = mapAccount.get(detailsDTO.getAccountId());
            if (Objects.isNull(ErpAccountDTO)) {
                throw new BusinessException(errorMessage("account-not-found-by-id", detailsDTO.getAccountId()));
            }
            accountCode = ErpAccountDTO.getAccountCode();
            List<GlTransDetailsSegmentDTO> segmentItems = detailsDTO.getSegments();
            if (segmentItems == null || segmentItems.isEmpty()) {
                continue;
            }

            for (GlTransDetailsSegmentDTO segmentItem : segmentItems) {
                if (segmentItem.getSegmentId().equals(segmentDTO.getId())) {
                    if (segmentItem.getSegmentValueId() != null)
                        activityCenterId = segmentItem.getSegmentValueId();
                    break;
                }
            }

            String activityCenterCode = mapIdNameSegment.get(activityCenterId);
            if (Objects.isNull(activityCenterCode)) {
                throw new BusinessException(errorMessage("activity-center-not-found-by-id", detailsDTO.getActivityCenterId()));
            }


            BudgetTransactionDTO budgetTransaction = new BudgetTransactionDTO();
//            if (refDocumentCode != null) {
//                budgetTransaction.setRefDocumentCode(refDocumentCode);
//                budgetTransaction.setRefTransactionType(null);
//            }
            TaxDTO taxDTO = taxDTOMap.get(detailsDTO.getTaxId());
            budgetTransaction.setTaxRate(taxDTO != null ? taxDTO.getRate() : BigDecimal.ZERO);

            Map<String, Object> conversionField = new HashMap<>();
            conversionField.put("accountCode", accountCode);
            conversionField.put("activityCenterCode", activityCenterCode);
            budgetTransaction.setConversionField(conversionField);
            budgetTransaction.setFundCenterCode(null);
            budgetTransaction.setRefTransactionType(null);
            budgetTransaction.setAmount(detailsDTO.getLocalAmount() != null ? detailsDTO.getLocalAmount() : BigDecimal.ZERO);
            budgetTransaction.setAmount(detailsDTO.getLocalAmount() != null ? detailsDTO.getLocalAmount() : BigDecimal.ZERO);
            budgetTransaction.setAmountAfterTax(BigDecimal.ZERO);
            budgetTransaction.setDescription(null); //can thi bo sung sau
            budgetTransaction.setUnit("VND"); //thay day bang baseCurrencyCode
            budgetTransaction.setIntegrationKey(detailsDTO.getId() != null ? detailsDTO.getId().toString() : null);
            budgetTransactions.add(budgetTransaction);
        }

        request.setBudgetTransactionDTOs(budgetTransactions);

        return request;
    }

    IntegratedTransactionRequest toIntegratedTransactionRequestPending(Long cid, String uid, ApTransHeader payload, List<ApTransDetails> items, Set<String> deleteKeyIds) {
        IntegratedTransactionRequest request = new IntegratedTransactionRequest();
        String documentCode = payload.getPrintFormatNumber();
        if (Objects.isNull(documentCode)) {
            documentCode = randomCode(cid, payload.getPostingDate());
        } else {
            documentCode = "AP_" + documentCode;
        }
        request.setSource(SOURCE);
        request.setStatus(2);
        request.setName(documentCode);
        request.setDocumentCode(documentCode);
        request.setTransactionType(TYPE);
        request.setTransactionDate(payload.getPostingDate());
        request.setResponsibleId(uid);
        request.setDescription(payload.getDescription());
        request.setThrow(false);
        request.setDeleteIntegrationKeys(deleteKeyIds);
        List<BudgetTransactionDTO> budgetTransactions = new ArrayList<>();
        SegmentDTO segmentDTO = erpMdModuleService.getSegmentByCode(cid, uid, "CC001");
        if (items == null || items.isEmpty()) {
            return request;
        }
        List<Long> itemIds = items.stream().map(ApTransDetails::getId).toList();
        List<CoElementDetail> coElementDetails = coElementDetailRepo.findByCompanyIdAndTransactionItemIdIn(cid, itemIds).orElse(new ArrayList<>());
        Map<Long, String> mapIdNameSegment = erpMdModuleService.getAllSegmentValue(cid, uid).stream().collect(Collectors.toMap(SegmentValueDTO::getId, SegmentValueDTO::getSegmentValueCode));
        Map<Long, ErpAccountDTO> mapAccount = erpMdModuleService.listAccountByIds(cid, uid, items.stream().map(a -> a.getAccountId()).collect(Collectors.toSet())).stream().collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity()));
        Map<Long, TaxDTO> taxDTOMap = new HashMap<>();
        List<Long> taxtIds = items.stream().filter(x -> x.getTaxId() != null).map(item -> item.getTaxId()).collect(Collectors.toList());
        if (!taxtIds.isEmpty()) {
            taxDTOMap = erpMdModuleService.getListTaxByIds(cid, uid, taxtIds, Constants.ENTITY_ACTIVE).stream().collect(Collectors.toMap(TaxDTO::getId, Function.identity()));
        }


        for (ApTransDetails detailsDTO : items) {
            Long activityCenterId = 0L;
            List<CoElementDetail> segmentItems = coElementDetails.stream().filter(x -> x.getTransactionItemId().equals(detailsDTO.getId())).toList();
            if (segmentItems.isEmpty()) {
                continue;
            }
            for (CoElementDetail segmentItem : segmentItems) {
                if (segmentItem.getSegmentId().equals(segmentDTO.getId())) {
                    if (segmentItem.getSegmentValueId() != null)
                        activityCenterId = segmentItem.getSegmentValueId();
                    break;
                }
            }
            String accountCode = null;
            ErpAccountDTO ErpAccountDTO = mapAccount.get(detailsDTO.getAccountId());
            if (Objects.isNull(ErpAccountDTO)) {
                throw new BusinessException(errorMessage("account-not-found-by-id", detailsDTO.getAccountId()));
            }
            accountCode = ErpAccountDTO.getAccountCode();
            String activityCenterCode = mapIdNameSegment.get(activityCenterId);
            if (Objects.isNull(activityCenterCode)) {
                throw new BusinessException(errorMessage("activity-center-not-found-by-id", activityCenterId));
            }

            BudgetTransactionDTO budgetTransaction = new BudgetTransactionDTO();
            TaxDTO taxDTO = taxDTOMap.get(detailsDTO.getTaxId());
            budgetTransaction.setTaxRate(taxDTO != null ? taxDTO.getRate() : BigDecimal.ZERO);

            Map<String, Object> conversionField = new HashMap<>();
            conversionField.put("accountCode", accountCode);
            conversionField.put("activityCenterCode", activityCenterCode);
            budgetTransaction.setConversionField(conversionField);
            budgetTransaction.setFundCenterCode(null);
            budgetTransaction.setRefTransactionType(null);
            budgetTransaction.setAmount(detailsDTO.getLocalAmount() != null ? detailsDTO.getLocalAmount() : BigDecimal.ZERO);
            budgetTransaction.setAmountAfterTax(BigDecimal.ZERO);
            budgetTransaction.setAmountBeforeTax(detailsDTO.getLocalAmount() != null ? detailsDTO.getLocalAmount() : BigDecimal.ZERO);
            budgetTransaction.setDescription(null); //can thi bo sung sau
            budgetTransaction.setUnit("VND"); //thay day bang baseCurrencyCode
            budgetTransaction.setIntegrationKey(detailsDTO.getId() != null ? detailsDTO.getId().toString() : null);
            budgetTransactions.add(budgetTransaction);
        }

        request.setBudgetTransactionDTOs(budgetTransactions);

        return request;
    }


    public Page<Map<String, Object>> search(Long cid, String uid, String search, String transactionTypeIds, String fromCurrencyIds, String transactionStages, Instant fromDate, Instant toDate, Long vendorId, Pageable pageable) {

        var transactionTypeIdsToQuery = new ArrayList<Long>();
        var fromCurrencyIdsToQuery = new ArrayList<Long>();
        var transactionStagesToQuery = new ArrayList<Integer>();

        for (String x : transactionTypeIds.split(",")) {
            transactionTypeIdsToQuery.add(Long.parseLong(x));
        }

        for (String x : fromCurrencyIds.split(",")) {
            fromCurrencyIdsToQuery.add(Long.parseLong(x));
        }

        for (String x : transactionStages.split(",")) {
            transactionStagesToQuery.add(Integer.parseInt(x));
        }

//        if (toDate != null) {
//            toDate = toDate.plus(1, ChronoUnit.DAYS);
//        }
        return repo.search(cid, StringUtils.lowerCase(search), transactionTypeIdsToQuery, fromCurrencyIdsToQuery, transactionStagesToQuery, fromDate, toDate, vendorId, pageable);
    }

    public Page<ApDocumentDTO> searchAllDocument(Long cid, String uid, Long vendorId, Instant fromDate, Instant toDate, String search, String transStageIds, Pageable pageable) {

        var listApDocument = new ArrayList<ApDocumentDTO>();

        var listTransStageIds = new ArrayList<Integer>();

        for (String x : transStageIds.split(",")) {
            listTransStageIds.add(Integer.parseInt(x));
        }

//        if (toDate != null) {
//            toDate = toDate.plus(1, ChronoUnit.DAYS);
//        }

        var listAccount = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.vendor.v());
        var listAccountIds = new ArrayList<Long>();

        for (ErpAccountDTO account : listAccount) {
            listAccountIds.add(account.getId());
        }

        var listApTrans = repo.listByCompanyIdAndVendorId(cid, vendorId, fromDate, toDate, search, listTransStageIds);

        var listApTransIds = new ArrayList<Long>();

        for (ApTransHeader apTransHeader : listApTrans) {
            listApTransIds.add(apTransHeader.getId());
        }

        var listInvoice = invoiceRepo.findByCompanyIdAndTransHeaderIdInAndStatus(cid, listApTransIds, Constants.ENTITY_ACTIVE);

        if (!listApTrans.isEmpty()) {
            for (ApTransHeader apTransHeader : listApTrans) {

                var invoice = listInvoice.stream().filter(x -> x.getTransHeaderId().equals(apTransHeader.getId())).findFirst().orElse(new Invoice());

                var apDocument = new ApDocumentDTO();

                var listDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndAccountIdInAndStatus(cid, apTransHeader.getId(), listAccountIds, Constants.ENTITY_ACTIVE);

                var amount = BigDecimal.ZERO;
                var amountPrepaid = BigDecimal.ZERO;
                var amountTotalPayment = BigDecimal.ZERO;
                var amountTransfer = BigDecimal.ZERO;

                var listAllDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderId(cid, apTransHeader.getId());
                for (var item : listAllDetails) {
                    if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.postWithClearing.v())) {
                        BigDecimal transfer = Optional.ofNullable(item.getTransferAmount())
                                .orElse(BigDecimal.ZERO);
                        amountTransfer = amountTransfer.add(transfer);
                    }
                }
                for (var paymentDetails : listDetails) {
                    if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.postWithClearing.v()) ||
                            (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.outGoingPayment.v())
                                    && apTransHeader.getIsClearing() != null && apTransHeader.getIsClearing())) {
                        var apTransHeaderRef = repo.findDoctypeFromItem(cid, paymentDetails.getDocumentNumberHeader(), apTransHeader.getVendorId(), apTransHeader.getPeriodId());
                        if (apTransHeaderRef.isPresent() && !Objects.equals(apTransHeaderRef.get().get("apDocType"), null) &&
                                apTransHeaderRef.get().get("apDocType") == Constants.AP_DOC_TYPE.downPayment.v()) {
                            amountPrepaid = amountPrepaid.add(paymentDetails.getLocalAmount());
                        } else if (apTransHeaderRef.isPresent() && !Objects.equals(apTransHeaderRef.get().get("apDocType"), null) &&
                                apTransHeaderRef.get().get("apDocType") != Constants.AP_DOC_TYPE.downPayment.v()) {
                            amountTotalPayment = amountTotalPayment.add(paymentDetails.getLocalAmount());
                        }
                    } else {
                        if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.downPayment.v()))
                            amountPrepaid = amountPrepaid.add(paymentDetails.getLocalAmount());
                        else
                            amountTotalPayment = amountTotalPayment.add(paymentDetails.getLocalAmount());
                    }
                }

                apDocument = ApDocumentDTO.toDTOFromApTrans(apTransHeader.toDTO());

                if (!amountPrepaid.equals(BigDecimal.ZERO) || !amountTotalPayment.equals(BigDecimal.ZERO)) {
                    apDocument.setPrepaidAmount(amountPrepaid);
                    apDocument.setTotalPaymentAmount(amountTotalPayment);
                    apDocument.setRemainingAmount((amountTotalPayment.add(amountPrepaid)).multiply(BigDecimal.valueOf(-1)));
                    if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.postWithClearing.v())){
                        BigDecimal total = Optional.ofNullable(amountTotalPayment)
                                .orElse(BigDecimal.ZERO)
                                .abs(); // ✅ lấy trị tuyệt đối
                        BigDecimal transfer = Optional.ofNullable(amountTransfer)
                                .orElse(BigDecimal.ZERO);
                        apDocument.setRemainingAmount(total.subtract(transfer));
                    }
                }

                if (!invoice.isNew()) {
                    apDocument.setInvoiceId(invoice.getId());
                    apDocument.setInvoiceNumber(invoice.getInvoiceNumber());
                }

                listApDocument.add(apDocument);

            }
        }

        int start = (int) pageable.getOffset();

        final int end = Math.min((start + pageable.getPageSize()), listApDocument.size());

        final Page<ApDocumentDTO> result = new PageImpl<>(listApDocument.subList(start, end), pageable, listApDocument.size());

        return result;
    }

    public Page<ApDocumentDTO> filterDocument(Long cid, String uid, ApTransHeaderFilterReq req, Integer statusWork, Pageable pageable) {

        req.setToDate(req.getToDate() != null ? req.getToDate().plus(1, ChronoUnit.DAYS) : null);
        var listApDocument = new ArrayList<ApDocumentDTO>();

        String search = req.getSearch() == null ? "#" : req.getSearch();

        var listAccount = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.vendor.v());
        var listAccountIds = new ArrayList<Long>();

        for (ErpAccountDTO account : listAccount) {
            listAccountIds.add(account.getId());
        }

        var cancelStatuses = req.getCancelStatuses();
        boolean cancelStatusEmpty = cancelStatuses == null || cancelStatuses.isEmpty();

        var listApTrans = repo.listByCompanyIdAndVendorIds(
                cid,
                (req.getVendorIds() == null || req.getVendorIds().isEmpty())
                        ? null
                        : req.getVendorIds(),
                req.getFromDate(),
                req.getToDate(),
                (req.getTransactionStageIds() == null || req.getTransactionStageIds().isEmpty())
                        ? null
                        : req.getTransactionStageIds(),
                cancelStatuses,
                cancelStatusEmpty,
                search,
                req.getApDocType(),
                statusWork,
                uid
        );

        var listApTransIds = new ArrayList<Long>();

        for (ApTransHeader apTransHeader : listApTrans) {
            listApTransIds.add(apTransHeader.getId());
        }

        var listInvoice = invoiceRepo.findByCompanyIdAndTransHeaderIdInAndStatus(cid, listApTransIds, Constants.ENTITY_ACTIVE);
        // index hoa theo transHeaderId de tra O(1) thay vi stream().filter().findFirst() O(n) moi lan lap
        // merge function (a, b) -> a giu dung ngu nghia "lay phan tu dau tien" nhu findFirst() cu neu trung key
        Map<Long, Invoice> invoiceByTransHeaderId = listInvoice.stream()
                .collect(Collectors.toMap(Invoice::getTransHeaderId, Function.identity(), (a, b) -> a));

        List<ApTransDetails> listDetails = new ArrayList<>();
        Map<Long, List<ApTransDetails>> mapDetails = new HashMap<>();
        if (!listApTrans.isEmpty()) {
            listDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdInAndAccountIdInAndStatus(cid, listApTransIds, listAccountIds, Constants.ENTITY_ACTIVE);
            if (listDetails != null && !listDetails.isEmpty()) {
                mapDetails = listDetails.stream().collect(Collectors.groupingBy(ApTransDetails::getApTransHeaderId));
            }
            List<Map<String, Object>> arTransHeaderRefs = repo.listDoctypeFromItem(cid,
                    listDetails.stream().map(ApTransDetails::getDocumentNumberHeader).collect(Collectors.toList()),
                    listApTrans.stream().map(ApTransHeader::getVendorId).collect(Collectors.toList()));
            // gom nhom truoc theo documentNumber (1 trong 2 dieu kien so khop goc) de thu hep danh sach
            // truoc khi loc theo vendorId - giu nguyen thu tu va dieu kien so sanh cu, chi giam pham vi quet
            Map<String, List<Map<String, Object>>> arTransHeaderRefsByDocNumber = arTransHeaderRefs.stream()
                    .collect(Collectors.groupingBy(x -> (String) x.get("documentNumber")));

            for (ApTransHeader apTransHeader : listApTrans) {

                var invoice = invoiceByTransHeaderId.getOrDefault(apTransHeader.getId(), new Invoice());

                var apDocument = new ApDocumentDTO();

                var amount = BigDecimal.ZERO;
                var amountPrepaid = BigDecimal.ZERO;
                var amountTotalPayment = BigDecimal.ZERO;

                if (mapDetails.containsKey(apTransHeader.getId())) {
                    List<ApTransDetails> details = mapDetails.get(apTransHeader.getId());
                    for (var paymentDetails : details) {

                        if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.postWithClearing.v()) ||
                                (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.outGoingPayment.v())
                                        && apTransHeader.getIsClearing() != null && apTransHeader.getIsClearing() == true)) {
                            var arTransHeaderRef = arTransHeaderRefsByDocNumber
                                    .getOrDefault(paymentDetails.getDocumentNumberHeader(), Collections.emptyList())
                                    .stream().filter(x ->
                                    x.get("vendorId").equals(apTransHeader.getVendorId())
                            ).findFirst().orElse(null);
                            if (arTransHeaderRef != null && arTransHeaderRef.get("apDocType") == Constants.AP_DOC_TYPE.downPayment.v()) {
                                amountPrepaid = amountPrepaid.add(paymentDetails.getLocalAmount());
                            } else if (arTransHeaderRef != null && arTransHeaderRef.get("apDocType") != Constants.AP_DOC_TYPE.downPayment.v()) {
                                amountTotalPayment = amountTotalPayment.add(paymentDetails.getLocalAmount());
                            }
                        } else {
                            if (apTransHeader.getApDocType() == Constants.AP_DOC_TYPE.downPayment.v())
                                amountPrepaid = amountPrepaid.add(paymentDetails.getLocalAmount());
                            else
                                amountTotalPayment = amountTotalPayment.add(paymentDetails.getLocalAmount());
                        }
                    }
                }

                // loc theo totalPaymentAmount (fromAmount/toAmount)
                if (req.getFromAmount() != null && amountTotalPayment.compareTo(req.getFromAmount()) < 0) {
                    continue;
                }
                if (req.getToAmount() != null && amountTotalPayment.compareTo(req.getToAmount()) > 0) {
                    continue;
                }

                apDocument = ApDocumentDTO.toDTOFromApTrans(apTransHeader.toDTO());
                if (amountPrepaid != BigDecimal.ZERO || amountTotalPayment != BigDecimal.ZERO) {
                    apDocument.setPrepaidAmount(amountPrepaid);
                    apDocument.setTotalPaymentAmount(amountTotalPayment);
                }

                if (!invoice.isNew()) {
                    apDocument.setInvoiceId(invoice.getId());
                    apDocument.setInvoiceNumber(invoice.getInvoiceNumber());
                }

                listApDocument.add(apDocument);

            }
        }

        int start = (int) pageable.getOffset();

        final int end = Math.min((start + pageable.getPageSize()), listApDocument.size());

        final Page<ApDocumentDTO> result = new PageImpl<>(listApDocument.size() > 1 ? listApDocument.subList(start, end) : listApDocument, pageable, listApDocument.size());
        return result;
    }

    private boolean hasSegment(ApTransDetailDTO item) {
//        return hasValue(item.getSegment01()) || hasValue(item.getSegment02()) || hasValue(item.getSegment03())
//                || hasValue(item.getSegment04()) || hasValue(item.getSegment05()) || hasValue(item.getSegment06())
//                || hasValue(item.getSegment07()) || hasValue(item.getSegment08()) || hasValue(item.getSegment09())
//                || hasValue(item.getSegment10());
        return item.getSegments() != null && !item.getSegments().isEmpty();

    }

    /**
     * update Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/

    public ApTransHeaderDTO update(Long cid, String uid, Long id, CreateApTransHeaderDTO request) {
        validateTaxApTransDetailsFromPo(cid, uid, request);
        erpMdModuleService.validateLeafAccounts(cid, uid, request.getItems().stream()
                .map(ApTransDetailDTO::getAccountId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));
        ApTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException("Item-not-found"));
        var listItem = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderId(cid, obj.getId());
        /**
         * update description in ArTransHeader
         **/
        ArTransHeader arTransHeader = arTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodIdAndStatus(cid, request.getDocumentNumber(), request.getPeriodId(), Constants.ENTITY_ACTIVE).orElse(new ArTransHeader());
        if (!arTransHeader.isNew()) {
            arTransHeader.setDescription(request.getDescription());
            arTransHeader.setUpdateBy(uid);
            arTransHeaderRepo.save(arTransHeader);
        }
        /**
         * update description in ApTransHeaderOther
         **/
        ApTransHeader apTransHeaderOther = repo.findByCompanyIdAndDocumentNumberAndPeriodIdAndIdIsNotAndStatus(
                cid, request.getDocumentNumber(), request.getPeriodId(), id, Constants.ENTITY_ACTIVE).orElse(new ApTransHeader());
        if (!apTransHeaderOther.isNew()) {
            apTransHeaderOther.setDescription(request.getDescription());
            apTransHeaderOther.setUpdateBy(uid);
            repo.save(apTransHeaderOther);
        }
        /**
         * update description in GlTransHeader
         **/
        GlTransHeader glTransHeader = glTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodIdAndStatus(
                cid,
                request.getDocumentNumber(),
                arTransHeader.getPeriodId(),
                Constants.ENTITY_ACTIVE).orElse(new GlTransHeader());

        if (!glTransHeader.isNew()) {
            glTransHeader.setDescription(request.getDescription());
            glTransHeader.setUpdateBy(uid);
            glTransHeaderRepo.save(glTransHeader);
        }

        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        if (request.getItems().size() > 0) {
            for (ApTransDetailDTO apItem : request.getItems()) {
                BigDecimal amount = Optional.ofNullable(apItem.getLocalAmount())
                        .orElse(BigDecimal.ZERO)
                        .abs();
                //validate credit - debit = 0
                if (apItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    if (apItem.getLocalAmount() != null) {
                        debit = debit.add(amount);
                    }
                } else if (apItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                    if (apItem.getLocalAmount() != null) {
                        credit = credit.add(amount);
                    }
                }
            }
        } else {
            throw new BusinessException("items-can-not-be-empty");
        }
        debit = debit.setScale(0, RoundingMode.HALF_UP);
        credit = credit.setScale(0, RoundingMode.HALF_UP);
        if (debit.subtract(credit).compareTo(BigDecimal.ZERO) != 0) {
            throw new BusinessException("debit_and_credit_not_equal");
        }

        List<ApTransDetailDTO> currentItems = new ArrayList<>();
        if (obj.getTransStage().equals(Constants.TRANSACTION_HEADER_STATUS.draft.v())) {
            request.setDocumentNumber(obj.getDocumentNumber());
            MapperUtils.copyWithoutAudit(request, obj);
            //inactive items
            var inactiveIds = new ArrayList<Long>();
            for (var item : request.getItems()) {
                if (item.getId() != null) {
                    inactiveIds.add(item.getId());
                }
            }
            var listInactiveItems = apTransDetailsRepo.getInactiveApdetails(cid, obj.getId(), inactiveIds);
            for (var item : listInactiveItems) {
                item.setStatus(Constants.ENTITY_INACTIVE);
                item.setUpdateBy(uid);
                apTransDetailsRepo.save(item);
            }

            for (var itemDTO : request.getItems()) {

                var existItems = apTransDetailsRepo.findByCompanyIdAndId(cid, itemDTO.getId()).orElse(new ApTransDetails());
                if (existItems.isNew()) {
                    ApTransDetails item = ApTransDetails.of(cid, uid, itemDTO);
                    item.setApTransHeaderId(obj.getId());

                    if (request.getPostingType() == null || request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) {
                        if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            if (item.getLocalAmount() != null) {
                                item.setLocalAmount(item.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                            if (item.getBaseAmount() != null) {
                                item.setBaseAmount(item.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                        }
                    } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) { //ghi dao
                        //RecordType 1 -> 2 || RecordType 2 -> 1
                        if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            item.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                            item.setLocalAmount(item.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            item.setBaseAmount(item.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                        } else if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            item.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                        }

                    } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am
                        //RecordType 1 -> - || RecordType 2 -> +
                        if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            item.setLocalAmount(item.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            item.setBaseAmount(item.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                        }
                    }


                    item.setCompanyId(cid);
                    item.setCreateBy(uid);
                    item.setUpdateBy(uid);
                    item.setStatus(Constants.ENTITY_ACTIVE);

                    CoElementDTO coElementDTO = CoElement.toDTOFromApDetailsDTO(cid, uid, itemDTO);
                    CoElement coElement = CoElement.of(cid, uid, coElementDTO);

                    coElement.setCompanyId(cid);
                    coElement.setCreateBy(uid);
                    coElement.setUpdateBy(uid);
                    coElement.setStatus(Constants.ENTITY_ACTIVE);

//                    item = apTransDetailsRepo.save(item);
//                    item.setReferenceItemId(item.getId());
                    item.setLocalAmount(item.getLocalAmount().setScale(0, RoundingMode.HALF_UP));
                    item = apTransDetailsRepo.save(item);
                    itemDTO.setId(item.getId());
                    if (hasSegment(itemDTO)) {
                        coElement.setTransactionItemId(item.getId());
                    }
                } else {
                    ApTransDetails item = ApTransDetails.of(cid, uid, itemDTO);
                    MapperUtils.copyWithoutAudit(itemDTO, existItems);

                    if (request.getPostingType() == null || request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) {
                        if (existItems.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            if (existItems.getLocalAmount() != null) {
                                existItems.setLocalAmount(existItems.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                            if (existItems.getBaseAmount() != null) {
                                existItems.setBaseAmount(existItems.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                        }
                    } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) { //ghi dao
                        //RecordType 1 -> 2 || RecordType 2 -> 1
                        if (existItems.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            existItems.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                            existItems.setLocalAmount(existItems.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            existItems.setBaseAmount(existItems.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                        } else if (existItems.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            existItems.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                        }

                    } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am
                        //RecordType 1 -> - || RecordType 2 -> +
                        if (existItems.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            existItems.setLocalAmount(existItems.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            existItems.setBaseAmount(existItems.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                        }
                    }
                    existItems.setCompanyId(cid);
                    existItems.setUpdateBy(uid);
                    existItems.setLocalAmount(existItems.getLocalAmount().setScale(0, RoundingMode.HALF_UP));
                    existItems = apTransDetailsRepo.save(existItems);
                }
                currentItems.add(itemDTO);
            }
            updateCoElement(cid, uid, currentItems, listItem);
        } else if (obj.getTransStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v()) || obj.getTransStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {

            obj.setReferenceDocument(request.getReferenceDocument());
            obj.setIsPaymentBlock(request.getIsPaymentBlock());
            obj.setDescription(request.getDescription());

            for (var itemDTO : request.getItems()) {
                for (var item : listItem) {
                    if (item.getId().equals(itemDTO.getId())) {

                        MapperUtils.copyWithoutAudit(itemDTO, item);

                        if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            if (item.getLocalAmount() != null) {
                                item.setLocalAmount(item.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                            if (item.getBaseAmount() != null) {
                                item.setBaseAmount(item.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                        }
                        item.setCompanyId(cid);
                        item.setUpdateBy(uid);
                        item.setLocalAmount(item.getLocalAmount().setScale(0, RoundingMode.HALF_UP));
                        item = apTransDetailsRepo.save(item);
                        currentItems.add(itemDTO);

                        CoElementDTO glCoElementDTO = CoElement.toDTOFromApDetailsDTO(cid, uid, itemDTO);
                        List<GlTransDetailsSegmentDTO> glSegments = itemDTO.getSegments();

                        /**
                         * Update GlItem description + segment
                         */
                        GlTransDetails glTransDetails = glTransDetailsRepo.findByCompanyIdAndReferenceItemIdAndStatus(
                                cid, item.getId(), Constants.ENTITY_ACTIVE
                        ).orElse(null);
                        if (glTransDetails != null) {
                            glTransDetails.setDescription(item.getDescription());
                            glTransDetails.setUpdateBy(uid);
                            glTransDetailsRepo.save(glTransDetails);
                            glTransHeaderService.syncCoElementSegmentToGl(cid, uid, glTransDetails.getId(), glTransDetails.getGlTransHeaderId(), glCoElementDTO, glSegments);
                        }

                        /**
                         * Update ArItem description + segment
                         */
                        ArTransDetails arTransDetails = arTransDetailsRepo.findByCompanyIdAndArTransHeaderIdAndIndexItemAndStatus(
                                cid, arTransHeader.getId(), item.getIndexItem(), Constants.ENTITY_ACTIVE
                        ).orElse(null);
                        if (arTransDetails != null) {
                            arTransDetails.setDescription(item.getDescription());
                            arTransDetails.setUpdateBy(uid);
                            arTransDetailsRepo.save(arTransDetails);

                            /**
                             * Update GlItem description + segment
                             */
                            glTransDetails = glTransDetailsRepo.findByCompanyIdAndReferenceItemIdAndStatus(
                                    cid, arTransDetails.getId(), Constants.ENTITY_ACTIVE
                            ).orElse(null);
                            if (glTransDetails != null) {
                                glTransDetails.setDescription(item.getDescription());
                                glTransDetails.setUpdateBy(uid);
                                glTransDetailsRepo.save(glTransDetails);
                                glTransHeaderService.syncCoElementSegmentToGl(cid, uid, glTransDetails.getId(), glTransDetails.getGlTransHeaderId(), glCoElementDTO, glSegments);
                            }
                        }

                        /**
                         * Update ApItemOther description + segment
                         */
                        ApTransDetails apTransDetailsOther = apTransDetailsRepo.findByCompanyIdAndApTransHeaderIdAndIndexItemAndStatus(
                                cid, apTransHeaderOther.getId(), item.getIndexItem(), Constants.ENTITY_ACTIVE
                        ).orElse(null);
                        if (apTransDetailsOther != null) {
                            apTransDetailsOther.setDescription(item.getDescription());
                            apTransDetailsOther.setUpdateBy(uid);
                            apTransDetailsRepo.save(apTransDetailsOther);

                            /**
                             * Update GlItem description + segment
                             */
                            glTransDetails = glTransDetailsRepo.findByCompanyIdAndReferenceItemIdAndStatus(
                                    cid, apTransDetailsOther.getId(), Constants.ENTITY_ACTIVE
                            ).orElse(null);
                            if (glTransDetails != null) {
                                glTransDetails.setDescription(item.getDescription());
                                glTransDetails.setUpdateBy(uid);
                                glTransDetailsRepo.save(glTransDetails);
                                glTransHeaderService.syncCoElementSegmentToGl(cid, uid, glTransDetails.getId(), glTransDetails.getGlTransHeaderId(), glCoElementDTO, glSegments);
                            }
                        }
                    }
                }
            }
            updateCoElement(cid, uid, currentItems, listItem);
        }

        var invoice = invoiceRepo.findByCompanyIdAndTransHeaderIdAndStatus(cid, request.getId(), Constants.ENTITY_ACTIVE).orElse(new Invoice());

        if (!invoice.isNew()) {
            invoice.setInvoiceFormat(request.getInvoiceFormat());
            invoice.setInvoiceNumber(request.getInvoiceNo());
            invoice.setInvoiceSign(request.getInvoiceSign());
            invoice.setUrl(request.getUrl());
            invoice.setInvoiceDate(request.getInvoiceDate());
            invoice.setPartnerIssueId(request.getPartnerIssueId());
            invoice.setTaxCategory(request.getTaxCategory());
            invoice.setUpdateBy(uid);
            invoiceRepo.save(invoice);
        } else {
            invoice.setInvoiceFormat(request.getInvoiceFormat());
            invoice.setInvoiceNumber(request.getInvoiceNo());
            invoice.setInvoiceSign(request.getInvoiceSign());
            invoice.setUrl(request.getUrl());
            invoice.setInvoiceDate(request.getInvoiceDate());
            invoice.setTransHeaderId(request.getId());
            invoice.setPartnerIssueId(request.getPartnerIssueId());
            invoice.setTaxCategory(request.getTaxCategory());
            invoice.setCompanyId(cid);
            invoice.setCreateBy(uid);
            invoice.setUpdateBy(uid);
            invoice.setStatus(Constants.ENTITY_ACTIVE);
            invoiceRepo.save(invoice);
        }

        obj.setCompanyId(cid);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj = repo.save(obj);

        if (obj.getApDocType() != null && obj.getApDocType() == 5 && cid.equals(properties.getCid()) && obj.getPoType() != null && obj.getPoType() != 1) {
            Set<Long> requestIdSet = request.getItems()
                    .parallelStream()
                    .filter(x -> x.getId() != null)
                    .map(x -> x.getId())
                    .collect(Collectors.toSet());
            Set<String> deleteIds = listItem
                    .parallelStream()
                    .map(x -> x.getId())
                    .filter(Objects::nonNull)
                    .filter(existId -> !requestIdSet.contains(existId))
                    .map(x -> x.toString())
                    .collect(Collectors.toSet());
//            //tích hợp với FM Service để check ngân sách và các điều kiện kiểm soát
//            try {
//                IntegratedTransactionRequest integratedTransactionRequest = toIntegratedTransactionRequest(cid, uid, request, deleteIds);
//                BudgetTransactionResponse valid = checkValidIntegration(cid, uid, integratedTransactionRequest);
//                if (valid == null || valid.getCountError() > 0) {
//                    throw new BusinessException("Xảy ra lỗi xử lý diệu bên FM");
//                }
//                shareTransactionAPI.updateBy(cid, uid, integratedTransactionRequest);
//            } catch (Exception e) {
//                log.error("Error sync update fm {} ", e.getMessage());
//            }

        }

        return obj.toDTO();
    }

    /**
     * delete Account
     * cid : id of company update
     * uid: id of user update
     * id: id of record
     **/

    @Transactional
    public ApTransHeaderDTO markDelete(Long cid, String uid, Long id) {
        ApTransHeader obj =
                repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException("Item-not-found"));

        // Chứng từ bị xóa có thể đã từng khóa (BLOCK_STATUS_CLOSE) dòng AR/AP mà nó tham chiếu tới
        // (referenceItemId) khi được duyệt trước đó. Xóa mà không mở lại sẽ làm dòng đó kẹt CLOSE
        // vĩnh viễn dù chứng từ khóa nó không còn tồn tại - nhất quán với logic reopen ở nhánh reject
        // của changeStage().
        var listApDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatus(cid, obj.getId(), Constants.ENTITY_ACTIVE);
        for (var apDetails : listApDetails) {
            if (isRealReference(apDetails.getReferenceItemId(), apDetails.getId())) {
                var arTransDetailsRef = arTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId());
                if (arTransDetailsRef.isPresent()) {
                    arTransDetailsRef.get().setClearingStatus(Constants.CONTRA_STATUS_OPEN);
                    arTransDetailsRef.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                    arTransDetailsRef.get().setUpdateBy(uid);
                    arTransDetailsRepo.save(arTransDetailsRef.get());
                }

                var apTransDetailsRef = apTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId());
                if (apTransDetailsRef.isPresent()) {
                    apTransDetailsRef.get().setClearingStatus(Constants.CONTRA_STATUS_OPEN);
                    apTransDetailsRef.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                    apTransDetailsRef.get().setUpdateBy(uid);
                    apTransDetailsRepo.save(apTransDetailsRef.get());
                }
            }
            apDetails.setStatus(Constants.ENTITY_INACTIVE);
            apDetails.setUpdateBy(uid);
            apTransDetailsRepo.save(apDetails);
        }

        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);
        try {
            if (obj.getApDocType() != null && obj.getApDocType() == 5 && cid.equals(properties.getCid()) && obj.getPoType() != null && obj.getPoType() != 1) {
                shareTransactionAPI.deleteBy(RequestContext.of(cid, uid), SOURCE, obj.getPrintFormatNumber());
            }
        } catch (Exception e) {
            log.error("Error sync cancel fm {} ", e.getMessage());
        }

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
    @Transactional
    public ApTransHeaderDTO findByCompanyIdAndId(Long cid, String uid, Long id)
            throws ParseException {

        ApTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElse(new ApTransHeader());
        ApTransHeaderDTO result = obj.toDTO();
        Map<String, Object> workflowConfig = new HashMap<>();
        workflowConfig.put("refType", Constants.CLASS_NAME.AP.v());
        workflowConfig.put("refApp", Constants.APP_NAME);
        workflowConfig.put("refEntity", "ap_trans_header");
        workflowConfig.put("refId", id);
        result.setWorkflowConfig(workflowConfig);
        return result;
    }

    @Transactional
    public List<Map<String, Object>> list(Long cid, String uid, Long vendorId)
            throws ParseException {

        List<Map<String, Object>> result = repo.list(cid, vendorId);
        return result;
    }
    public CreateApTransHeaderDTO setTransApHeader(
            Long cid, String uid, AutoFieldDetailDTO item, ProcessCreateApDTO request,
            CurrencyDetailDTO currency, VendorDTO vendor, PeriodDTO period, Long processInstanceId) {
        List<ApTransDetailDTO> ListApTransDetailDTO = new ArrayList<>();
        var createApTransHeaderDTO = new CreateApTransHeaderDTO();
        createApTransHeaderDTO.setProcessInstanceName(request.getDescription());
        createApTransHeaderDTO.setIsPaymentBlock(false);
        createApTransHeaderDTO.setIsClearing(false);
        createApTransHeaderDTO.setTransactionTypeId(item.getTransactionTypeId());
        createApTransHeaderDTO.setSobId(item.getSobId());
        createApTransHeaderDTO.setDocumentTypeId(item.getDocumentTypeId());
        createApTransHeaderDTO.setDescription(request.getDescription());
        createApTransHeaderDTO.setPostingDate(Instant.now());
        createApTransHeaderDTO.setDocDate(Instant.now());
        createApTransHeaderDTO.setModuleId(item.getModuleId());
        createApTransHeaderDTO.setCancelStatus(0);
        createApTransHeaderDTO.setPostingType(1);
        createApTransHeaderDTO.setInvoiceFormatId(item.getInvoiceFormatId());
        createApTransHeaderDTO.setPrintFormatId(item.getPrintFormatId());
        if (Constants.FUNC_TYPE.vendor_down_payment.v().equals(Integer.parseInt(String.valueOf(item.getFunctionalTarget())))) {
            createApTransHeaderDTO.setApDocType(Constants.AP_DOC_TYPE.downPayment.v());
        }
        if (Constants.FUNC_TYPE.vendor_outgoing_payment.v().equals(Integer.parseInt(String.valueOf(item.getFunctionalTarget())))) {
            createApTransHeaderDTO.setApDocType(Constants.AP_DOC_TYPE.outGoingPayment.v());
        }
        createApTransHeaderDTO.setFromCurrencyId(currency.getId());
        createApTransHeaderDTO.setExchangeRate(currency.getExchangeRate());
        createApTransHeaderDTO.setVendorId(vendor.getId());
        if (request.getPaymentMethod() == null) {
            createApTransHeaderDTO.setPaymentMethod(Long.valueOf(Constants.AR_PAYMENT_METHOD_CASH));
        } else {
            createApTransHeaderDTO.setPaymentMethod(Long.valueOf(request.getPaymentMethod()));
        }
        createApTransHeaderDTO.setTransStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        createApTransHeaderDTO.setCreditAmount(vendor.getTotalAmount().multiply(currency.getExchangeRate()).abs());
        createApTransHeaderDTO.setDebitAmount(vendor.getTotalAmount().multiply(currency.getExchangeRate()).abs());
        createApTransHeaderDTO.setPeriodId(period.getId());
        List<ProcessAutoGetAccountDTO> listAccount = erpMdModuleService.processGetTransCoaBySobIdAndTransactionTypeId(cid, uid, item.getSobId(), item.getTransactionTypeId());
        for (var i = 1; i < 3; i++) {
            var apTransDetailDTO = new ApTransDetailDTO();
            apTransDetailDTO.setDescription(request.getDescription());
            apTransDetailDTO.setBaseAmount(vendor.getTotalAmount().abs());
            apTransDetailDTO.setLocalAmount(vendor.getTotalAmount().multiply(currency.getExchangeRate()).abs());
            apTransDetailDTO.setRecordType(i);
            apTransDetailDTO.setClearingStatus(1);
            apTransDetailDTO.setBlockStatus(1);
            apTransDetailDTO.setVendorId(vendor.getId());
            if (listAccount.size() == 0) {
                throw new BusinessException("no-account-for-sob-and-transaction-type");
            } else {
                if (listAccount.get(0).getAccountRefType() == null) { // nợ = 1 , có = 2
                    apTransDetailDTO.setAccountId(listAccount.get(0).getId());
                    break;
                } else {
                    for (var account : listAccount) {
                        if (account.getAccountRefType() == i) { // nợ = 1 , có = 2
                            apTransDetailDTO.setAccountId(account.getId());
                            break;
                        }
                    }
                }

            }
            ListApTransDetailDTO.add(apTransDetailDTO);
        }
        createApTransHeaderDTO.setItems(ListApTransDetailDTO);

        create(cid, uid, createApTransHeaderDTO);

        return createApTransHeaderDTO;
    }

    public void checkLogError(String data, String error) {
        var dataProcess = new DataProcessAutoCreate();
        dataProcess.setData(data);
        dataProcess.setError(error);
        dataProcessAutoCreateRepo.save(dataProcess);
    }

//    public void syncWaiting(Long cid, String uid, Map<String, Object> req) throws ParseException {
//        if (req.get("processInstanceId") == null) {
//            throw new BusinessException("ProcessInstanceId không tồn tại");
//        }
//
//        var ap = repo.findByCompanyIdAndId(cid, Constants.ENTITY_ACTIVE, Long.parseLong(req.get("processInstanceId").toString()));
//        if (ap.size() == 0) {
//            throw new BusinessException("Không tìm thấy phiếu");
//        }
//
//        for (var val : ap) {
//            ApproveRequest approveRequest = new ApproveRequest();
//            approveRequest.setHeaderId(val.getId());
//            approveRequest.setStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
//
//            changeStage(cid, uid, approveRequest);
//        }
//
//
//    }

//    public void syncReject(Long cid, String uid, Map<String, Object> req) throws ParseException {
//        if (req.get("processInstanceId") == null) {
//            throw new BusinessException("ProcessInstanceId không tồn tại");
//        }
//
//        var ap = repo.findAllByCompanyIdAndStatusAndProcessInstanceId(cid, Constants.ENTITY_ACTIVE, Long.parseLong(req.get("processInstanceId").toString()));
//        if (ap.size() == 0) {
//            throw new BusinessException("Không tìm thấy phiếu");
//        }
//
//        for (var val : ap) {
//            ApproveRequest approveRequest = new ApproveRequest();
//            approveRequest.setHeaderId(val.getId());
//            approveRequest.setStage(Constants.TRANSACTION_HEADER_STATUS.reject.v());
//
//            changeStage(cid, uid, approveRequest);
//        }
//
//    }
//
//    public void syncApprove(Long cid, String uid, Map<String, Object> req) throws ParseException {
//        if (req.get("processInstanceId") == null) {
//            throw new BusinessException("ProcessInstanceId không tồn tại");
//        }
//
//        var ap = repo.findAllByCompanyIdAndStatusAndProcessInstanceId(cid, Constants.ENTITY_ACTIVE, Long.parseLong(req.get("processInstanceId").toString()));
//        if (ap.size() == 0) {
//            throw new BusinessException("Không tìm thấy phiếu");
//        }
//
//        for (var val : ap) {
//            ApproveRequest approveRequest = new ApproveRequest();
//            approveRequest.setHeaderId(val.getId());
//            approveRequest.setStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
//
//            changeStage(cid, uid, approveRequest);
//        }
//
//    }

    @Transactional
    public void processCreate(Long cid, String uid, Map<String, Object> req) {
        var request = new ProcessCreateApDTO();
        var dataPayment = Optional.ofNullable(req)
                .map(r -> (Map<String,Object>) r.get("data"))
                .map(d -> (Map<String,Object>) d.get("payable_document"))
                .map(pd -> pd.get("dataPayment"))
                .orElseThrow(() -> new BusinessException("missing-data-payment"));
        request = MapperUtils.map(dataPayment, ProcessCreateApDTO.class);

        Long processInstanceId = req.get("processInstanceId") == null ? null : Long.parseLong(req.get("processInstanceId").toString());

        if (request.getCodeType() == null) {
            throw new BusinessException("process-type-not-found");
        }
        var autoFieldDTO = erpMdModuleService.getByCodeType(cid, uid, request.getCodeType());
        var currency = erpMdModuleService.getCurrencyByCode(cid, uid, request.getCurrencyCode());

        Integer paymentMethod = request.getPaymentMethod().equals("banking") ? 2 : 1; // 1 tiền mặt, 2 chuyển khoản

        var period = erpMdModuleService.getPeriodByDate(cid, uid, Instant.now());
        if (autoFieldDTO.getId() == null) {
            throw new BusinessException("process-type-not-configured");
        } else {

            for (var item : autoFieldDTO.getItems()) {
                if (item.getFiscalYearEndDate().isAfter(Instant.now()) && item.getFiscalYearStartDate().isBefore(Instant.now())) {
                    for (var val : request.getVendorProcessDTOS()) {
                        if (val.getTotalAmount().compareTo(BigDecimal.ZERO) == -1 && item.getCurrency() == 1 && paymentMethod.equals(item.getPaymentMethod())) { // 1 là âm, 2 là dương
                            VendorDTO vendor = erpMdModuleService.processAutoCreate(cid, uid, val);
                            setTransApHeader(cid, uid, item, request, currency, vendor, period, processInstanceId);
                        } else if (val.getTotalAmount().compareTo(BigDecimal.ZERO) == 1 && item.getCurrency() == 2 && paymentMethod.equals(item.getPaymentMethod())) {
                            VendorDTO vendor = erpMdModuleService.processAutoCreate(cid, uid, val);
                            setTransApHeader(cid, uid, item, request, currency, vendor, period, processInstanceId);
                        }
                    }
                }
            }
        }
    }

//    public Optional<ApTransHeader> getByProcess(Long cid, String uid, Long processInstanceId) {
//        return repo.findByCompanyIdAndProcessInstanceId(cid, processInstanceId);
//    }

    @Transactional
    public ApTransHeaderDTO createGeneralWithoutValid(Long cid, String uid, CreateApTransHeaderDTO request) {
        ApTransHeader rootApTransHeader = null;
        if (!ObjectUtils.isEmpty(request.getRootDocumentNumber())) {
            String referenceDocument = request.getRootDocumentNumber();
            rootApTransHeader = repo.findFirstByCompanyIdAndStatusAndReferenceDocument(
                    cid, Constants.STATUS_ACTIVE, referenceDocument).orElse(null);

            if (rootApTransHeader == null) {
                log.warn("Root AP transaction not found for referenceDocument: {}", referenceDocument);
            } else {
                request.setRootDocumentNumber(rootApTransHeader.getDocumentNumber());
                log.info("Root AP transaction {} updated to CANCEL status", rootApTransHeader.getId());
            }
        }

        if (Objects.equals(request.getTransChangeType(), ConstantsAccounting.TRANS_CHANGE_TYPE.REPLACEMENT.v()) && rootApTransHeader != null) {
            CreateApTransHeaderDTO clonedRequest = new CreateApTransHeaderDTO();
            var apDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(
                    cid,
                    rootApTransHeader.getId(),
                    Constants.ENTITY_ACTIVE
            );
            var invoiceRoot = invoiceRepo.findByCompanyIdAndTransHeaderIdAndStatus(cid, rootApTransHeader.getId(), Constants.ENTITY_ACTIVE)
                    .orElse(new Invoice());
            BeanUtils.copyProperties(rootApTransHeader, clonedRequest);

            clonedRequest.setDocumentNumber(null);
            clonedRequest.setInvoiceFormat(invoiceRoot.getInvoiceFormat());
            clonedRequest.setInvoiceSign(invoiceRoot.getInvoiceSign());
            clonedRequest.setInvoiceNo(invoiceRoot.getInvoiceNumber());
            clonedRequest.setPartnerIssueId(invoiceRoot.getPartnerIssueId());
            clonedRequest.setTaxCategory(invoiceRoot.getTaxCategory());
            clonedRequest.setUrl(invoiceRoot.getInvoiceAdjustmentUrl());
            clonedRequest.setInvoiceDate(invoiceRoot.getInvoiceDate());
            clonedRequest.setTransStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());

            clonedRequest.setCancelStatus(Constants.CANCEL_STATUS_OPEN);
            clonedRequest.setDocDate(request.getDocDate());
            clonedRequest.setRootDocumentNumber(rootApTransHeader.getDocumentNumber());
            clonedRequest.setPostingDate(request.getPostingDate());
            clonedRequest.setPostingType(Constants.TRANSACTION_POSTING_TYPE.invert.v());
            clonedRequest.setItems(ApTransDetails.toDTOsSyncSCM(apDetails));
            clonedRequest.setValid(request.getValid());
            createAndChangeStage(cid, uid, clonedRequest);
        }

        if (Objects.equals(request.getTransChangeType(), ConstantsAccounting.TRANS_CHANGE_TYPE.ADJUSTMENT_INF0.v()) && rootApTransHeader != null) {
            var invoice = invoiceRepo.findByCompanyIdAndTransHeaderIdAndStatus(cid, rootApTransHeader.getId(), Constants.ENTITY_ACTIVE)
                    .orElse(new Invoice());

            invoice.setInvoiceAdjustmentUrl(request.getUrl());
            invoiceRepo.save(invoice);
            return rootApTransHeader.toDTO();
        }


        return createAndChangeStage(cid, uid, request);
    }

    @Transactional
    public ApTransHeaderDTO createAndChangeStage(Long cid, String uid, CreateApTransHeaderDTO request) {
        ApTransHeaderDTO apTransHeaderDTO = create(cid, uid, request);
        log.info("AP Transaction created with ID: {}, cid: {}", apTransHeaderDTO.getId(), cid);
        ApproveRequest approveTransactionRequest = new ApproveRequest();
        if (apTransHeaderDTO.getId() != null) {
            approveTransactionRequest.setHeaderId(apTransHeaderDTO.getId());
            approveTransactionRequest.setStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
            try {
                changeStage(cid, uid, approveTransactionRequest);
            } catch (ParseException e) {
                log.error("Error approve transaction header: " + e.getMessage());
            }
        }
        return apTransHeaderDTO;
    }

    @Transactional
    public ApTransHeaderDTO create(Long cid, String uid, CreateApTransHeaderDTO request) {
        Integer cancelStatus = request.getCancelStatus();
        if (cancelStatus != null && cancelStatus == 1) {
            request.setProcessInstanceName(null);
            // request.setRootDocumentNumber(null);
        }
        List<Long> accountIds = request.getItems().stream()
                .map(ApTransDetailDTO::getAccountId)
                .collect(Collectors.toList());
        List<Long> longList = repo.checkCreateAPByAccountId(accountIds);
        if (longList == null || longList.isEmpty()) {
            throw new BusinessException("a-transaction-must-include-at-least-one-supplier-account-object");
        }
        validateTransactionRequest(cid, uid, request);
        validateTaxApTransDetailsFromPo(cid, uid, request);
        ApTransHeaderDTO apTransHeaderDTO = ApTransHeader.toDTOFromApTransHeader(cid, uid, request);
        var result = createSingleApTransHeader(cid, uid, apTransHeaderDTO, null);
        request.setDocumentNumber(result.getDocumentNumber());
        request.setPrintFormatNumber(result.getPrintFormatNumber());
        var invoiceDTO = new InvoiceDTO();
        invoiceDTO.setTransHeaderId(result.getId());
        invoiceDTO.setInvoiceFormat(request.getInvoiceFormat());
        invoiceDTO.setInvoiceNumber(request.getInvoiceNo());
        invoiceDTO.setInvoiceSign(request.getInvoiceSign());
        invoiceDTO.setUrl(request.getUrl());
        invoiceDTO.setInvoiceDate(request.getInvoiceDate());
        invoiceDTO.setPartnerIssueId(request.getPartnerIssueId());
        invoiceDTO.setTaxCategory(request.getTaxCategory());
        invoiceDTO.setTaxType(Constants.TAX_TYPE.input.v());
        invoiceDTO.setPostingDate(request.getPostingDate());
        invoiceDTO.setSrcApp(Constants.MODULE_ID.AP.v());
        var invoice = invoiceService.create(cid, uid, invoiceDTO);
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

        for (var item : request.getItems()) {
            item.setApTransHeaderId(result.getId());
//            if (item.getReferenceItemId() == null) {
//                item.setReferenceItemId(result.getId());
//            }
            if (item.getInvoiceId() == null
                    && !request.getApDocType().equals(Constants.AP_DOC_TYPE.outGoingPayment.v())
                    && !request.getApDocType().equals(Constants.AP_DOC_TYPE.downPayment.v())
            ) item.setInvoiceId(invoice.getId());
            // clearingStatus/blockStatus có thể không được FE truyền — mặc định 1 (open) khi thiếu.
            if (Objects.isNull(item.getClearingStatus())) {
                item.setClearingStatus(Constants.CONTRA_STATUS_OPEN);
            }
            if (Objects.isNull(item.getBlockStatus())) {
                item.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
            }
            ApTransDetails transDetail = ApTransDetails.of(cid, uid, item);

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

                    if (transDetail.getBaseAmount() != null) {
                        transDetail.setBaseAmount(transDetail.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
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
                    transDetail.setBaseAmount(transDetail.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                }

            } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am

                if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                    transDetail.setBaseAmount(transDetail.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                }
            }

            if (item.getReferenceItemId() != null) {
                var arTransDetails = arTransDetailsRepo.findByCompanyIdAndId(cid, item.getReferenceItemId());
                var apTransDetails = apTransDetailsRepo.findByCompanyIdAndId(cid, item.getReferenceItemId());

                if (arTransDetails.isPresent()) {
                    arTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_CLOSE);
                    arTransDetails.get().setUpdateBy(uid);
                    arTransDetailsRepo.save(arTransDetails.get());
                }

                if (apTransDetails.isPresent()) {
                    apTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_CLOSE);
                    apTransDetails.get().setUpdateBy(uid);
                    apTransDetailsRepo.save(apTransDetails.get());
                }
            }

            if (request.getApDocType() == Constants.AP_DOC_TYPE.vendorInvoice.v()) {
                transDetail.setDueDate(request.getDueDate());
            }
            transDetail.setVendorId(item.getVendorId());
            transDetail.setCompanyId(cid);
            transDetail.setCreateBy(uid);
            transDetail.setUpdateBy(uid);
            transDetail.setStatus(Constants.ENTITY_ACTIVE);

            CoElementDTO coElementDTO = CoElement.toDTOFromApDetailsDTO(cid, uid, item);
            CoElement coElement = CoElement.of(cid, uid, coElementDTO);

            coElement.setCompanyId(cid);
            coElement.setCreateBy(uid);
            coElement.setUpdateBy(uid);
            coElement.setStatus(Constants.ENTITY_ACTIVE);


            if (transDetail.getLocalAmount() != null) {
                if (transDetail.getLocalAmount().compareTo(BigDecimal.ZERO) != 0 || request.getApDocType() == Constants.AP_DOC_TYPE.postWithClearing.v()) {
                    if ((transDetail.getLocalAmount().compareTo(BigDecimal.ZERO) > 0) && transDetail.getRecordType() == Constants.TRANSACTION_RECORD_TYPE_CREDIT) {
//                        transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                    if ((transDetail.getBaseAmount().compareTo(BigDecimal.ZERO) > 0) && transDetail.getRecordType() == Constants.TRANSACTION_RECORD_TYPE_CREDIT) {
//                        transDetail.setBaseAmount(transDetail.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                    transDetail.setLocalAmount(transDetail.getLocalAmount().setScale(0, RoundingMode.HALF_UP));
                    transDetail = apTransDetailsRepo.save(transDetail);
                    if (transDetail.getReferenceItemId() == null) {
                        transDetail.setReferenceItemId(transDetail.getId());
                    }
                    transDetail = apTransDetailsRepo.save(transDetail);
                    item.setId(transDetail.getId());

                    if (listAccountIdType1.contains(transDetail.getAccountId()) || listAccountIdType3.contains(transDetail.getAccountId())) {
                        coElement.setTransactionItemId(transDetail.getId());
                        coElement = coElementRepo.save(coElement);
                        List<GlTransDetailsSegmentDTO> segments = item.getSegments();
                        if (segments != null && !segments.isEmpty()) {
                            for (GlTransDetailsSegmentDTO segment : segments) {
                                glTransHeaderService.createCoElementDetail(cid, uid, segment, coElement);
                            }
                        }
                    }

                }
            }

        }
        System.out.println("check cid: " + cid);
        System.out.println("check config cid: " + properties.getCid() + " " + cid.equals(properties.getCid()));
//        if (result.getApDocType() != null && result.getApDocType() == 5 && cid.equals(properties.getCid()) && request.getPoType() != null && request.getPoType() != 1) {
//            //tích hợp với FM Service để check ngân sách và các điều kiện kiểm soát
//            try {
//                IntegratedTransactionRequest integratedTransactionRequest = toIntegratedTransactionRequest(cid, uid, request, new HashSet<>());
//                BudgetTransactionResponse valid = checkValidIntegration(cid, uid, integratedTransactionRequest);
//                if (valid == null || valid.getCountError() > 0) {
//                    throw new BusinessException("Xảy ra lỗi xử lý diệu bên FM");
//                }
//                shareTransactionAPI.create(RequestContext.of(cid, uid), integratedTransactionRequest);
//            } catch (Exception e) {
//                log.error("Error sync create fm {} ", e.getMessage());
//            }
//        }

//        Create WF with case submit
        if (Objects.equals(result.getTransStage(), Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
            String locale = LocaleContextHolder.getLocale().toString();
            sendRequest(cid, result.getId(), uid, Constants.TRANSACTION_HEADER_STATUS.waiting.v(), null, locale);
        }

        return result;
    }


    @Transactional
    public String updateAssetIdByIds(Long cid, String uid, Map<String, Object> request) {
        List<Long> ids = (List<Long>) request.get("ids");
        Long assetId = (Long) request.get("assetId");
        List<ApTransHeader> apTransHeaders = repo.findAllByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, ids);
        for (ApTransHeader apTransHeader : apTransHeaders) {
            apTransHeader.setAssetId(assetId);
            apTransHeader.setUpdateBy(uid);
        }
        repo.saveAll(apTransHeaders);
        return "Thành công";
    }

    private void validateTransactionRequest(Long cid, String uid, CreateApTransHeaderDTO request) {
        if (Objects.isNull(request.getTransactionTypeId())) {
            throw new BusinessException("transaction_type_id_is_null");
        }
        if (Objects.isNull(request.getFromCurrencyId())) {
            throw new BusinessException("currency_is_null");
        }
        if (Objects.isNull(request.getPostingDate())) {
            throw new BusinessException("posting_date_is_null");
        }
        if (Objects.isNull(request.getDocDate())) {
            throw new BusinessException("doc_date_is_null");
        }
        if (Objects.isNull(request.getSobId())) {
            throw new BusinessException("sob_id_is_null");
        }
        if (Objects.isNull(request.getPeriodId())) {
            throw new BusinessException("period_id_is_null");
        }
        if (request.getExchangeRate() == null) {
            throw new BusinessException("exchange_rate_is_null");
        }
        //moduleId
        if (Objects.isNull(request.getModuleId())) {
            throw new BusinessException("module_id_is_null");
        }
        if (Objects.isNull(request.getVendorId())) {
            throw new BusinessException("vendor_id_is_null");
        }
        if (Objects.isNull(request.getApDocType())) {
            throw new BusinessException("doc_type_is_null");
        }
        if (Objects.isNull(request.getCancelStatus())) {
            throw new BusinessException("cancel_status_is_null");
        }
        //postingType
        if (Objects.isNull(request.getPostingType())) {
            throw new BusinessException("posting_type_is_null");
        } else {
            List<ExtendPeriodDTO> periodDTO = erpMdModuleService.getPeriodByIdAndModuleId(cid, uid, request.getPeriodId(), request.getModuleId());

            for (var item : periodDTO) {
                if (!item.getIsOpen()) {
                    throw new BusinessException("period_is_not_open");
                }
            }
        }
        //validate account
        TransCoaDTO transCoaDTO = erpMdModuleService.getTransCoaBySobIdAndTransactionTypeId(cid, uid, request.getSobId(), request.getTransactionTypeId());
        if (transCoaDTO == null) {
            throw new BusinessException("TransCoa-not-found-with-sobId-and-transTypeId");
        }
        if (transCoaDTO.getGetAllAccount() != 1) {
            List<ErpAccountDTO> accountDTO = erpMdModuleService.getAccountBySobIdAndTransTypeId(cid, uid, request.getSobId(), request.getTransactionTypeId());
            List<Long> accountIds = accountDTO.stream().map(ErpAccountDTO::getId).collect(Collectors.toList());
            request.getItems().forEach(t -> {
                if (Objects.isNull(t.getAccountId())) {
                    throw new BusinessException("account_id_is_null");
                }
                //                if (!accountIds.contains(t.getAccountId())) {
                //                    throw new BusinessException(errorMessage("account_id_is_not_exist_in_sob_and_transaction_type"));
                //                }
            });
        }

        //getBaseCurrency
        ExchangeRateDTO baseExchangeRate = erpMdModuleService.getBaseExchangeRate(cid, uid);

        // indexItem có thể không được FE truyền — tự gán cho item còn thiếu (giữ nguyên item đã có).
        CommonUtils.assignMissingIndexItems(request.getItems(), ApTransDetailDTO::getIndexItem, ApTransDetailDTO::setIndexItem);

        Set<Long> listAccountIds = new HashSet<Long>();
        for (var item : request.getItems()) {
            if (item.getAccountId() != null) {
                listAccountIds.add(item.getAccountId());
            } else {
                throw new BusinessException("account_id_is_null");
            }

            // clearingStatus/blockStatus có thể không được FE truyền — mặc định 1 khi thiếu.
            if (Objects.isNull(item.getClearingStatus())) {
                item.setClearingStatus(Constants.CONTRA_STATUS_OPEN);
            }

            if (Objects.isNull(item.getVendorId()) && request.getApDocType() != Constants.AP_DOC_TYPE.postWithClearing.v()) {
                throw new BusinessException("vendor_id_is_null");
            }

            if (Objects.isNull(item.getBlockStatus())) {
                item.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
            }
        }
        erpMdModuleService.validateLeafAccounts(cid, uid, listAccountIds);
        List<ErpAccountDTO> accountIds = erpMdModuleService.listAccountByIds(cid, uid, listAccountIds);

        for (var accountId : accountIds) {
            if (accountId.getCurrencyId().equals(baseExchangeRate.getFromCurrency())) {
                continue;
            } else {
                if (accountId.getCurrencyId().equals(request.getFromCurrencyId())) {
                    continue;
                } else {
                    throw new BusinessException("currency-account-not-equals-currency-transaction");
                }
            }
        }

        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        if (request.getItems().size() > 0) {
            for (ApTransDetailDTO apItem : request.getItems()) {
                //validate credit - debit = 0
                if (apItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    if (apItem.getLocalAmount() != null) {
                        debit = debit.add(apItem.getLocalAmount());
                    }
                } else {
                    if (apItem.getLocalAmount() != null) {
                        credit = credit.add(apItem.getLocalAmount());
                    }
                }
            }
        } else {
            throw new BusinessException("items-can-not-be-empty");
        }

        debit = debit.setScale(0, RoundingMode.HALF_UP);
        credit = credit.setScale(0, RoundingMode.HALF_UP);
        if (debit.subtract(credit).compareTo(BigDecimal.ZERO) != 0) {
            throw new BusinessException("debit_and_credit_not_equal");
        }
    }

    private void validateTaxApTransDetailsFromPo(Long cid, String uid, CreateApTransHeaderDTO request) {
        if (request.getApDocType() != null && request.getApDocType().equals(Constants.AP_DOC_TYPE.vendorInvoicePo.v())) {

            var listTaxCoa = erpMdModuleService.listTaxCoa(cid, uid);

            //remove account null in listTaxCoa
            listTaxCoa.removeIf(x -> x.getPurchaseAccountId() == null);

            Map<Long, List<TaxCoaDTO>> listTaxCoasMap = listTaxCoa.stream().collect(Collectors.groupingBy(TaxCoaDTO::getTaxId));

            List<ApTransDetailDTO> details = request.getItems();

            List<TaxDTO> taxDTOs = erpMdModuleService.listTax(cid, uid);

            Map<Long, TaxDTO> taxDTOMap = taxDTOs.stream()
                    .collect(Collectors.toMap(TaxDTO::getId, Function.identity()));

            Map<Long, List<ApTransDetailDTO>> detailsGroupByTax = details.stream()
                    .filter(apTransDetailDTO -> apTransDetailDTO.getTaxId() != null)
                    .collect(Collectors.groupingBy(ApTransDetailDTO::getTaxId));

            detailsGroupByTax.forEach((taxId, detailsOfTax) -> {
                if (taxId != null && taxId == 568028552945152L) return; // bỏ qua với tax ko chịu thuế
                TaxDTO taxDTO = taxDTOMap.get(taxId);

                var listByIsTax = detailsOfTax
                        .stream()
                        .filter(apTransDetailDTO -> isTaxAP(listTaxCoasMap, apTransDetailDTO.getAccountId(), taxDTO))
                        .collect(Collectors.toList());

                var listByIsNotTax = detailsOfTax
                        .stream()
                        .filter(apTransDetailDTO -> !isTaxAP(listTaxCoasMap, apTransDetailDTO.getAccountId(), taxDTO))
                        .collect(Collectors.toList());

                BigDecimal amountIsTax = listByIsTax.stream()
                        .map(apTransDetailDTO -> apTransDetailDTO.getLocalAmount() != null ? apTransDetailDTO.getLocalAmount() : BigDecimal.ZERO)
                        .reduce(BigDecimal.ZERO, BigDecimal::add)
                        .setScale(0, RoundingMode.HALF_UP);

                BigDecimal amountIsNotTax = listByIsNotTax.stream()
                        .map(apTransDetailDTO -> apTransDetailDTO.getTaxAmount() != null ? apTransDetailDTO.getTaxAmount() : BigDecimal.ZERO)
                        .reduce(BigDecimal.ZERO, BigDecimal::add)
                        .setScale(0, RoundingMode.HALF_UP);

                if (!amountIsTax.equals(amountIsNotTax) || listByIsTax.isEmpty()) {
                    throw new BusinessException("5000", "vat_amount_and_recorded_vat_amount_po_not_same", new Object[]{taxDTO.getTaxCode()});
                }
            });
        }
    }

    private Boolean isTaxAP(Map<Long, List<TaxCoaDTO>> listTaxCoasMap, Long accountId, TaxDTO taxDTO) {
        List<Long> accountPurchases =
                listTaxCoasMap.containsKey(taxDTO.getId()) ?
                        listTaxCoasMap.get(taxDTO.getId())
                                .stream()
                                .map(tax ->
                                     taxDTO.getTaxType().equals(Constants.TAX_TYPE.input.v()) ?
                                             tax.getPurchaseAccountId() :
                                     taxDTO.getTaxType().equals(Constants.TAX_TYPE.output.v()) ?
                                             tax.getSaleAccountId() :
                                             tax.getContractorAccountId()
                                )
                                .collect(Collectors.toList())
                        : new ArrayList<>();
        return !accountPurchases.isEmpty() && accountPurchases.contains(accountId);
    }

    @Transactional
    public List<ApTransHeaderDTO> createMulti(Long cid, String uid, List<CreateApTransHeaderDTO> requestDTOs) {
        var result = new ArrayList<ApTransHeaderDTO>();
        for (CreateApTransHeaderDTO request : requestDTOs) {
            var apTransHeaderDTO = create(cid, uid, request);
            result.add(apTransHeaderDTO);
        }
        return result;
    }


    public List<ApTransHeaderDTO> massChangeStage(Long cid, String uid, List<ApproveRequest> items) throws ParseException {
        var result = new ArrayList<ApTransHeaderDTO>();

        for (ApproveRequest item : items) {
            var apTransHeaderDTO = changeStage(cid, uid, item);
            result.add(apTransHeaderDTO);
        }

        return result;
    }

    public FaTransHeaderDTO createAcquisition(Long cid, String uid, ApTransHeader apTransHeader) {
        if (apTransHeader.getAssetId() == null) {
            return null;
        }
        var listApDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid,
                apTransHeader.getId(), Constants.ENTITY_ACTIVE);
        Long purchaseOrderId = listApDetails.stream()
                .findFirst()
                .map(ApTransDetails::getPurchaseOrderId)
                .orElse(null);
        CreateFaTransHeader createFaTransHeader = new CreateFaTransHeader();
        createFaTransHeader.setSobId(apTransHeader.getSobId());
        createFaTransHeader.setTransactionTypeId(apTransHeader.getTransactionTypeId());
        createFaTransHeader.setDocumentTypeId(apTransHeader.getDocumentTypeId());
        createFaTransHeader.setCurrencyId(apTransHeader.getFromCurrencyId());
        createFaTransHeader.setExchangeRate(apTransHeader.getExchangeRate());
        createFaTransHeader.setCancelStatus(apTransHeader.getCancelStatus());
        createFaTransHeader.setModuleId(4L);
        DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, apTransHeader.getDocumentTypeId());
        createFaTransHeader.setInvoiceFormatId(documentTypeDTO.getInvoiceFormatId());
        createFaTransHeader.setFuncType(14);
//        createFaTransHeader.setInvoiceFormatId(4401182475199488L);
        createFaTransHeader.setDocDate(apTransHeader.getDocDate()); //ngay chung tu
        createFaTransHeader.setPostingDate(apTransHeader.getPostingDate()); // ngay hach toan
        createFaTransHeader.setPostingType(apTransHeader.getPostingType());
        createFaTransHeader.setPeriodId(apTransHeader.getPeriodId());
        createFaTransHeader.setAssetId(apTransHeader.getAssetId());
        createFaTransHeader.setStartDeprDate(apTransHeader.getPostingDate());
        createFaTransHeader.setDescription(apTransHeader.getDescription());

        List<PurchaseOrderDetailDTO> orderDetailDTOList = erpInvService.orderDetailDTOList(cid, uid)
                .stream()
                .filter(orderDetailDTO ->
                        orderDetailDTO.getAssetId() != null
                                && orderDetailDTO.getPurchaseOrderId().equals(purchaseOrderId)
                                && orderDetailDTO.getAssetId().equals(apTransHeader.getAssetId())
                )
                .collect(Collectors.toList());
        BigDecimal totalAmount = orderDetailDTOList.stream()
                .map(PurchaseOrderDetailDTO::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        //tai khoan no
        Map<Long, AssetGroupDTO> assetGroupDTOMap = erpMdModuleService.getAllAssetGroup(cid, uid)
                .stream()
                .collect(Collectors.toMap(AssetGroupDTO::getId, Function.identity()));
        AssetDTO asset = erpMdModuleService.getAssetById(cid, uid, apTransHeader.getAssetId());

        AssetGroupDTO assetGroupDTO = assetGroupDTOMap.get(asset.getAssetGroupId());

        List<FaTransDetailsDTO> faTransDetailsDTOs = new ArrayList<>();
        if (assetGroupDTO != null) {
            FaTransDetailsDTO faTransDetailsDTO = new FaTransDetailsDTO();
            faTransDetailsDTO.setAccountId(assetGroupDTO.getValueAccount());
            faTransDetailsDTO.setLocalAmount(totalAmount);
            faTransDetailsDTO.setTransactionAmount(totalAmount);
            faTransDetailsDTO.setDescription(apTransHeader.getDescription());
            faTransDetailsDTO.setRecordType(1);
            faTransDetailsDTO.setIsAuto(true);
            faTransDetailsDTO.setIndexItem(1);
            faTransDetailsDTOs.add(faTransDetailsDTO);
        }
        //tai khoan co la am
        List<TechClearingDTO> techClearings = erpMdModuleService.listAllTechClearing(cid, uid);
        TechClearingDTO techClearing = techClearings.stream()
                .filter(item -> item.getFlow().equals(2))
                .findFirst()
                .orElseThrow(() -> new BusinessException("tech-clearing-not-found"));
        TechClearingAccountDTO techClearingAccountDTO = techClearing.getItems().stream()
                .findFirst()
                .orElseThrow(() -> new BusinessException("tech-clearing-not-found"));
        if (techClearingAccountDTO != null) {
            FaTransDetailsDTO faTransDetailsDTO = new FaTransDetailsDTO();
            faTransDetailsDTO.setAccountId(techClearingAccountDTO.getAccountId());
            faTransDetailsDTO.setLocalAmount(totalAmount);
            faTransDetailsDTO.setTransactionAmount(totalAmount);
            faTransDetailsDTO.setDescription(apTransHeader.getDescription());
            faTransDetailsDTO.setRecordType(2);
            faTransDetailsDTO.setIsAuto(true);
            faTransDetailsDTO.setIndexItem(2);
            faTransDetailsDTOs.add(faTransDetailsDTO);
        }
        createFaTransHeader.setItems(faTransDetailsDTOs);
        FaTransHeaderDTO faTransHeaderDTO = new CreateFaTransHeader();
        if (createFaTransHeader != null) {
            faTransHeaderDTO = createFa(cid, uid, createFaTransHeader);
            ApproveRequest request = new ApproveRequest();
            request.setHeaderId(faTransHeaderDTO.getId());
            request.setStage(3);
            try {
                changeStageFa(cid, uid, request);
            } catch (ParseException e) {
                e.printStackTrace();
            }
        }


        return faTransHeaderDTO;
    }

    private void validateTransactionRequestFA(Long cid, String uid, CreateFaTransHeader request) {
        //        Phân bổ không require
//        if (Objects.isNull(request.getTransactionTypeId())) {
//            throw new BusinessException("transaction_type_id_is_null");
//        }

        if (Objects.isNull(request.getAssetId())) {
            if (!Objects.equals(request.getFuncType(), Constants.FUNC_TYPE.asset_depreciation.v()) && !Objects.equals(request.getFuncType(), Constants.FUNC_TYPE.tool_allocation.v())) {
                throw new BusinessException(errorMessage("asset_id_is_null"));

            }
        } else {
            List<FaTransHeader> existAssets = repoFa.findByCompanyIdAndAssetIdAndStatus(cid, request.getAssetId(), Constants.ENTITY_ACTIVE);
            var existAssetsWaitingApproveOrDraf = existAssets.stream().filter(o -> !Objects.equals(o.getId(), request.getId()) && (Objects.equals(o.getTransactionStage(), Constants.TRANSACTION_HEADER_STATUS.waiting.v()) || Objects.equals(o.getTransactionStage(), Constants.TRANSACTION_HEADER_STATUS.draft.v()))).collect(Collectors.toList());
            if (!existAssetsWaitingApproveOrDraf.isEmpty() && request.getId() == null) {
                var documents = existAssetsWaitingApproveOrDraf.stream().map(o -> o.getDocumentNumber()).collect(Collectors.toList());
                throw new BusinessException("approve_another_transaction_asset", String.join(", ", documents.stream().map(String::valueOf).toArray(String[]::new)));
            }
            if (Objects.equals(request.getFuncType(), Constants.FUNC_TYPE.asset_acquisition.v())) {
                var exitAssetAcquisition = existAssets.stream().filter(o -> (Objects.equals(o.getFuncType(), Constants.FUNC_TYPE.asset_retirement.v()) || Objects.equals(o.getFuncType(), Constants.FUNC_TYPE.asset_disposal.v())) && Objects.equals(o.getTransactionStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v())).collect(Collectors.toList());
                if (!exitAssetAcquisition.isEmpty()) {
                    throw new BusinessException("retirement_disposal_another_transaction_asset");
                }
            }

//            List<FaTransHeader> exist = repo.findByCompanyIdAndAssetIdAndFuncTypeAndTransactionStageAndStatus(
//                    cid, request.getAssetId(), request.getFuncType(), Constants.TRANSACTION_HEADER_STATUS.draft.v(), Constants.ENTITY_ACTIVE
//            );
//            if (exist.size() > 0) {
//                throw new BusinessException(errorMessage("approve_another_transaction_asset"));
//            } else {
//                exist = repo.findByCompanyIdAndAssetIdAndFuncTypeAndTransactionStageAndStatus(
//                        cid, request.getAssetId(), request.getFuncType(), Constants.TRANSACTION_HEADER_STATUS.waiting.v(), Constants.ENTITY_ACTIVE
//                );
//                if (exist.size() > 0) {
//                    throw new BusinessException(errorMessage("approve_another_transaction_asset"));
//                }
//            }
        }
        if (Objects.isNull(request.getDocumentTypeId())) {
            throw new BusinessException("document_type_id_is_null");
        }
        if (Objects.isNull(request.getCurrencyId())) {
            throw new BusinessException("currency_is_null");
        }
        if (Objects.isNull(request.getPostingDate())) {
            throw new BusinessException("posting_date_is_null");
        }
        if (Objects.isNull(request.getDocDate())) {
            throw new BusinessException("doc_date_is_null");
        }
        if (Objects.isNull(request.getSobId())) {
            throw new BusinessException("sob_id_is_null");
        }
        if (Objects.isNull(request.getPeriodId())) {
            throw new BusinessException("period_id_is_null");
        }
        if (request.getExchangeRate() == null) {
            throw new BusinessException("exchange_rate_is_null");
        }
        if (Objects.isNull(request.getCancelStatus())) {
            throw new BusinessException("cancel_status_is_null");
        }
        //moduleId
        if (Objects.isNull(request.getModuleId())) {
            throw new BusinessException("module_id_is_null");
        }
//        Phân bổ không require
//        if (Objects.isNull(request.getFuncType())) {
//            throw new BusinessException("doc_type_is_null");
//        }
        //postingType
        if (Objects.isNull(request.getPostingType())) {
            //        Phân bổ không require
//            throw new BusinessException("posting_type_is_null");
        } else {
            List<ExtendPeriodDTO> periodDTO = erpMdModuleService.getPeriodByIdAndModuleId(cid, uid, request.getPeriodId(), request.getModuleId());

            for (var item : periodDTO) {
                if (!item.getIsOpen()) {
                    throw new BusinessException("period_is_not_open");
                }
            }
        }
        //validate account
//        TransCoaDTO transCoaDTO = erpMdModuleService.getTransCoaBySobIdAndTransactionTypeId(cid, uid, request.getSobId(), request.getTransactionTypeId());
//        if (transCoaDTO == null) {
//            throw new BusinessException("TransCoa-not-found-with-sobId-and-transTypeId");
//        }
//        if (transCoaDTO.getGetAllAccount() != 1) {
//            List<ErpAccountDTO> ErpAccountDTO = erpMdModuleService.getAccountBySobIdAndTransTypeId(cid, uid, request.getSobId(), request.getTransactionTypeId());
//            List<Long> accountIds = ErpAccountDTO.stream().map(ErpAccountDTO::getId).collect(Collectors.toList());
//            request.getItems().forEach(t -> {
//                if (Objects.isNull(t.getAccountId())) {
//                    throw new BusinessException("account_id_is_null");
//                }
//                if (!accountIds.contains(t.getAccountId())) {
//                    throw new BusinessException(errorMessage("account_id_is_not_exist_in_sob_and_transaction_type"));
//                }
//            });
//        }

        //getBaseCurrency
        ExchangeRateDTO baseExchangeRate = erpMdModuleService.getBaseExchangeRate(cid, uid);

        Set<Long> listAccountIds = new HashSet<Long>();
        for (var item : request.getItems()) {
            if (item.getAccountId() != null) {
                listAccountIds.add(item.getAccountId());
            } else {
                throw new BusinessException("account_id_is_null");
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
                    throw new BusinessException("currency-account-not-equals-currency-transaction");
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
            throw new BusinessException("debit_and_credit_not_equal");
        }
    }

    private AutoFieldDetailDTO getAutoFieldDetail(Long cid, String uid, Integer functionType) {
        List<AutoFieldDTO> autoFieldDTOs = erpMdModuleService.getAutoFieldByModuleIdAndFuncType(cid, uid,
                Constants.MODULE_ID.FA.v(), functionType);
        if ((autoFieldDTOs == null || autoFieldDTOs.isEmpty())) {
            throw new BusinessException("auto-field-not-found");
        }

        AutoFieldDetailDTO autoFieldDetailDTO = autoFieldDTOs.stream().findFirst().orElse(new AutoFieldDTO())
                .getItems().stream().filter(x -> x.getModuleId().equals(Constants.MODULE_ID.GL.v()))
                .findFirst().orElse(new AutoFieldDetailDTO());

        return autoFieldDetailDTO;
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
        obj = repoFa.save(obj);

        if (request.getDocumentNumber() == null || request.getDocumentNumber().isEmpty()) {
            //var invoiceFormatLog = createInvoiceFormatService.create(cid, uid, obj.getId(), request.getInvoiceFormatId());
            //obj.setDocumentNumber(invoiceFormatLog.getNumberRange());
            String documentNumber = generateCode(cid, uid, obj.getPostingDate());
            obj.setDocumentNumber(documentNumber);
        }

        obj = repoFa.save(obj);

        return obj.toDTO();
    }

    public FaTransHeaderDTO createFa(Long cid, String uid, CreateFaTransHeader request) {
        validateTransactionRequestFA(cid, uid, request);

        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);
        if (salePersonDTO.getCompanyCodeStatus().equals(Constants.ENTITY_INACTIVE)) {
            throw new BusinessException("company-code-is-inactive");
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
            throw new BusinessException("debit_or_credit_is_zero");
        }
        if (debit.subtract(credit).compareTo(BigDecimal.ZERO) != 0) {
            throw new BusinessException("debit_and_credit_not_equal");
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

                    if (hasCoElementFa(MapperUtils.map(coElementDTO, CoElement.class))) {
                        if (listAccountIdType1.contains(transDetail.getAccountId()) || listAccountIdType3.contains(transDetail.getAccountId())) {
                            coElement.setTransactionItemId(transDetail.getId());
                            coElement = coElementRepo.save(coElement);
                            List<GlTransDetailsSegmentDTO> segments = item.getSegments();
                            if (segments != null && !segments.isEmpty()) {
                                for (GlTransDetailsSegmentDTO segment : segments) {
                                    glTransHeaderService.createCoElementDetail(cid, uid, segment, coElement);
                                }
                            }
                        }
                    }
                }
            }
        }

        DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, request.getDocumentTypeId());
        // create printFormatLog
        PrintFormatLogDTO printFormatLogDTO = new PrintFormatLogDTO();
        printFormatLogDTO.setHeaderTransId(result.getId());
        printFormatLogDTO.setPrintFormatId(documentTypeDTO.getPrintFormatId());
        printFormatLogDTO.setPostingDate(request.getPostingDate());
        var printFormatLog = erpMdModuleService.createPrintFormatLog(cid, uid, printFormatLogDTO);

        Optional<FaTransHeader> optionalFaTransHeader = repoFa.findById(result.getId());
        if (optionalFaTransHeader.isPresent()) {
            optionalFaTransHeader.get().setPrintFormatNumber(printFormatLog.getFormat());
        }

        repoFa.save(optionalFaTransHeader.get());
        result.setPrintFormatNumber(printFormatLog.getFormat());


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

            glTransHeaderService.createGeneralLedgerByFA(cid, uid, transHeaderDTO);
        }


        return result;
    }


    public FaTransHeaderDTO changeStageFa(Long cid, String uid, ApproveRequest request) throws ParseException {

        var salePerson = erpMdModuleService.getSalePersonByUid(cid, uid);

        var faTransHeader = repoFa.findByCompanyIdAndId(cid, request.getHeaderId()).orElse(new FaTransHeader());

        if (!request.getStage().equals(faTransHeader.getTransactionStage())) {

            var period = erpMdModuleService.getPeriod(cid, uid, faTransHeader.getPeriodId());
            faTransHeader.setFiscalYearId(period.getFiscalYearId());

            // xử lý duyệt
            if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
                // ----------- duyệt chứng từ hủy
                var faTransHeaderFrom = repoFa.findByCompanyIdAndId(cid, faTransHeader.getCancelFromId()).orElse(null);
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
                        repoFa.save(faTransHeaderFrom);
                        // update asset accounting

                    } else {
                        throw new BusinessException("cancelled-record-not-found");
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
                                throw new BusinessException("trans-header-start-depr-date-is-not-match");
                            }
                        }
                    }
                }

                //check period module GL

                var extendPeriod = erpMdModuleService.getPeriodByIdAndModuleId(cid, uid, faTransHeader.getPeriodId(), Constants.MODULE_ID.FA.v());

                if (extendPeriod.size() > 1) {
                    throw new BusinessException("period-is-invalid");
                }

                if (!extendPeriod.get(0).getIsOpen()) {
                    throw new BusinessException("please-open-period");
                }

                faTransHeader.setApprovedBy(uid);
                faTransHeader.setApprovedDate(Instant.now());

                faTransHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());

                faTransHeader = repoFa.save(faTransHeader);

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
                        assetAccounting.setAssetStatus(Constants.ASSET_STATUS.in_use.v());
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

                    if (hasCoElementFa(coElement)) {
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
                                        var listFaByAssetId = repoFa.findByCompanyIdAndAssetIdAndStatus(cid, faTransHeaderFrom.getAssetId(), Constants.ENTITY_ACTIVE);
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

                var result = repoFa.save(faTransHeader);

                return result.toDTO();
            }
        }
        return faTransHeader.toDTO();
    }

    /**
     * True if refId is a real cross-reference to a different row, not the "no reference" self-id
     * placeholder that some create paths (e.g. line ~1518, ~7288) default referenceItemId to when the
     * caller doesn't pass one. Treating a self-reference as a real reference would make a detail row
     * close/reopen itself as soon as its own header is approved/canceled/rejected.
     */
    private static boolean isRealReference(Long refId, Long ownId) {
        return refId != null && !refId.equals(ownId);
    }

    public ApTransHeaderDTO changeStage(Long cid, String uid, ApproveRequest request) throws ParseException {

        if (!uid.equals("system")) {
            var salePerson = erpMdModuleService.getSalePersonByUid(cid, uid);
        }
        log.info("change stage with request id: {}", request.getHeaderId());
        var apTransHeader = repo.findByCompanyIdAndId(cid, request.getHeaderId())
                .orElseThrow(() -> new BusinessException("ap-trans-header-not-found"));
        var listAccountVendor = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.vendor.v());

        var listAccountCustomer = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.customer.v());

        if (!request.getStage().equals(apTransHeader.getTransStage())) {

//            var exchangeRate = erpMdModuleService.getExchangeRate(cid, uid, apTransHeader.getExchangeRateId());
//            apTransHeader.setFromCurrencyId(exchangeRate.getFromCurrency());

            var period = erpMdModuleService.getPeriod(cid, uid, apTransHeader.getPeriodId());
            apTransHeader.setFiscalYearId(period.getFiscalYearId());

            //change stage AR
            if (apTransHeader.getApDocType() == Constants.AP_DOC_TYPE.postWithClearing.v()) {
                var arTransHeader = arTransHeaderRepo.findByCompanyIdAndClearingHeaderId(cid, apTransHeader.getClearingHeaderId());
                arTransHeader.forEach(arTransHeader1 -> {
                    if (arTransHeader1.getTransStage() == Constants.TRANSACTION_HEADER_STATUS.waiting.v()) {
                        arTransHeader1.setTransStage(request.getStage());
                        arTransHeader1.setFiscalYearId(apTransHeader.getFiscalYearId());
                        arTransHeader1.setFromCurrencyId(apTransHeader.getFromCurrencyId());
                        arTransHeader1.setUpdateBy(uid);
                        arTransHeaderRepo.save(arTransHeader1);
                    }
                });
            }
            //change stage AP
            if (apTransHeader.getApDocType() == Constants.AP_DOC_TYPE.postWithClearing.v()) {
                var apTransHeaderClearing = repo.findByCompanyIdAndClearingHeaderIdAndIdIsNot(cid, apTransHeader.getClearingHeaderId(), apTransHeader.getId());
                apTransHeaderClearing.forEach(header -> {
                    if (header.getTransStage() == Constants.TRANSACTION_HEADER_STATUS.waiting.v()) {
                        header.setTransStage(request.getStage());
                        header.setFiscalYearId(apTransHeader.getFiscalYearId());
                        header.setFromCurrencyId(apTransHeader.getFromCurrencyId());
                        header.setUpdateBy(uid);
                        repo.save(header);
                    }
                });
            }

            if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v()) &&
                    !Objects.equals(apTransHeader.getTransStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v())) {

                createAcquisition(cid, uid, apTransHeader);
                //check period module GL

                var extendPeriod = erpMdModuleService.getPeriodByIdAndModuleId(cid, uid, apTransHeader.getPeriodId(), Constants.MODULE_ID.GL.v());

                if (extendPeriod.size() > 1) {
                    throw new BusinessException("period-is-invalid");
                }

                if (!extendPeriod.get(0).getIsOpen()) {
                    throw new BusinessException("please-open-period");
                }

                apTransHeader.setApproveBy(uid);
                apTransHeader.setApproveDate(Instant.now());

                apTransHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());

//                Long vendorId = apTransHeader.getVendorId();
//                String vendorCode = "";
//                if (vendorId != null) {
//                    var vendor = erpMdModuleService.findVendorDTOById(cid, uid, vendorId);
//                    if (vendor != null) {
//                        vendorCode = Objects.toString(vendor.getVendorCode(), "")
//                                + " - " +
//                                Objects.toString(vendor.getVendorName(), "");
//                    }
//                }
                var transHeaderDTO = ApTransHeaderDTO.toGlTransHeaderDTO(apTransHeader.toDTO());
                var invoiceRoot = invoiceRepo.findByCompanyIdAndTransHeaderIdAndStatus(cid, apTransHeader.getId(), Constants.ENTITY_ACTIVE)
                        .orElse(new Invoice());

                //add invoice info to gl header
                transHeaderDTO.setInvoiceFormat(invoiceRoot.getInvoiceFormat());
                transHeaderDTO.setInvoiceSign(invoiceRoot.getInvoiceSign());
                transHeaderDTO.setInvoiceNumber(invoiceRoot.getInvoiceNumber());
                transHeaderDTO.setPartnerIssueId(invoiceRoot.getPartnerIssueId());
                transHeaderDTO.setTaxCategory(invoiceRoot.getTaxCategory());
                transHeaderDTO.setUrl(invoiceRoot.getUrl());
                transHeaderDTO.setInvoiceDate(invoiceRoot.getInvoiceDate());


//                transHeaderDTO.setObjectCode(vendorCode);
                transHeaderDTO.setExchangeRate(apTransHeader.getExchangeRate());
                transHeaderDTO.setFuncId(apTransHeader.getId());
                transHeaderDTO.setCancelStatus(apTransHeader.getCancelStatus());
//
                if (apTransHeader.getApDocType() != null) {
                    if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.vendorInvoice.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.vendor_invoice.v());
                    } else if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.vendorInvoicePo.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.vendor_invoice_po.v());
                    } else if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.outGoingPayment.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.vendor_outgoing_payment.v());
                    } else if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.downPayment.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.vendor_down_payment.v());
                    } else if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.postWithClearing.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.post_with_clearing.v());
                    }
                }

                var listApDetails = apTransDetailsRepo
                        .findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(
                                cid, apTransHeader.getId(), Constants.ENTITY_ACTIVE);
                List<GlTransDetailsDTO> listGlDetails = new ArrayList<>();
                var itemIds = listApDetails.stream().map(ApTransDetails::getId).toList();
                var listCoElements = coElementRepo.findByCompanyIdAndTransactionItemIdIn(cid, itemIds);
                Map<Long, CoElement> coElementMap = listCoElements.stream()
                        .collect(Collectors.toMap(
                                CoElement::getTransactionItemId,
                                x -> x
                        ));

                for (var apToGlItem : listApDetails) {
                    var itemGL = ApTransDetailDTO.toGlTransDetailsDTO(apToGlItem, transHeaderDTO);
                    itemGL.setReferenceItemId(
                            apToGlItem.getReferenceItemId() != null
                                    ? apToGlItem.getReferenceItemId()
                                    : apToGlItem.getId()
                    );
                    var coElement = coElementMap.getOrDefault(
                            apToGlItem.getId(),
                            new CoElement()
                    );
                    if (!coElement.isNew()) {
                        List<CoElementDetail> coElementDetails =
                                coElementDetailRepo.findByCompanyIdAndCoElementIdAndTypeAndStatus(
                                        cid,
                                        coElement.getId(),
                                        ConstantsAccounting.CO_ELEMENT_TYPE.CO_ELEMENT.v(), Constants.STATUS_ACTIVE
                                ).orElse(new ArrayList<>());
                        List<GlTransDetailsSegmentDTO> segmentDTOS =
                                coElementDetails.stream()
                                        .map(CoElementDetail::toDTOTrans)
                                        .toList();
                        itemGL.setSegments(segmentDTOS);
                    }
                    listGlDetails.add(itemGL);
                    if (apToGlItem.getPurchaseOrderId() != null
                            && apToGlItem.getPurchaseOrderItemId() != null) {
                    }
                }

                transHeaderDTO.setItems(listGlDetails);

//                var glHeaderDTO = glTransHeaderService.createSingleTransactionHeader(cid, uid, transHeaderDTO);
                var gl = glTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodIdAndStatus(cid, apTransHeader.getRootDocumentNumber(), apTransHeader.getPeriodId(), Constants.ENTITY_ACTIVE).orElse(new GlTransHeader());
                if (Objects.equals(apTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_OPEN)) {
                    transHeaderDTO.setCancelFromId(gl.getId());
                }

                Optional<GlTransHeader> existed = glTransHeaderRepo
                        .findByCompanyIdAndModuleIdAndFuncTypeAndFuncIdAndPeriodIdAndDocumentNumberAndTransactionTypeIdAndReferenceDocument(
                                cid, transHeaderDTO.getModuleId(), transHeaderDTO.getFuncType(), transHeaderDTO.getFuncId(),
                                transHeaderDTO.getPeriodId(), transHeaderDTO.getDocumentNumber(), transHeaderDTO.getTransactionTypeId(),
                                transHeaderDTO.getReferenceDocument());

                if (existed.isPresent()) {
                    throw new BusinessException(errorMessage("gl-already-exists", transHeaderDTO.getFuncId(), transHeaderDTO.getFuncType()));
                }

                var glHeaderDTO = glTransHeaderService.createGeneralLedgerV2(cid, uid, transHeaderDTO);

                // check update gl because cancelStatus = 1
                if (Objects.equals(apTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_OPEN)) {
                    if (!gl.isNew()) {
                        gl.setCancelStatus(Constants.CANCEL_STATUS_CANCEL);
                        gl.setCancelFromId(glHeaderDTO.getId());
                        gl.setUpdateBy(uid);
                        glTransHeaderRepo.save(gl);
                        glHeaderDTO.setCancelFromId(gl.getId());
                    }
                }
//                erpInvService.poPosting(cid, uid, poPostingDTOS); //temporarily disable, open after deploy erp-inv

                for (var apDetails : listApDetails) {
                    var accountVendor = listAccountVendor.stream().filter(x -> x.getId().equals(apDetails.getAccountId())).findFirst().orElse(null);
                    //Save account vendor history
                    if (accountVendor != null) {
                        AccountVendorHistoryDTO dtoVendor = new AccountVendorHistoryDTO();
                        dtoVendor.setAccountId(apDetails.getAccountId());
                        dtoVendor.setPeriodId(glHeaderDTO.getPeriodId());
                        dtoVendor.setVendorId(apDetails.getVendorId());
                        if (apDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            dtoVendor.setDebitAmount(apDetails.getLocalAmount());
                            dtoVendor.setCreditAmount(BigDecimal.ZERO);
                        }

                        if (apDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            dtoVendor.setCreditAmount(apDetails.getLocalAmount());
                            dtoVendor.setDebitAmount(BigDecimal.ZERO);
                        }

                        accountVendorHistoryService.create(cid, uid, dtoVendor);
                    }

                    var accountCustomer = listAccountCustomer.stream().filter(x -> x.getId().equals(apDetails.getAccountId())).findFirst().orElse(null);
                    //Save account customer history
                    if (accountCustomer != null) {
                        AccountCustomerHistoryDTO dtoCustomer = new AccountCustomerHistoryDTO();
                        dtoCustomer.setAccountId(apDetails.getAccountId());
                        dtoCustomer.setPeriodId(glHeaderDTO.getPeriodId());
                        dtoCustomer.setCustomerId(apDetails.getCustomerId());
                        if (apDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            dtoCustomer.setDebitAmount(apDetails.getLocalAmount());
                            dtoCustomer.setCreditAmount(BigDecimal.ZERO);
                        }

                        if (apDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            dtoCustomer.setCreditAmount(apDetails.getLocalAmount());
                            dtoCustomer.setDebitAmount(BigDecimal.ZERO);
                        }

                        accountCustomerHistoryService.create(cid, uid, dtoCustomer);
                    }

                    if (isRealReference(apDetails.getReferenceItemId(), apDetails.getId()) && Objects.equals(apTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_NORMAL)) {
                        var arTransDetails = arTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId());
                        var apTransDetails = apTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId());

                        if (arTransDetails.isPresent()) {
                            arTransDetails.get().setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                            arTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_CLOSE);
                            arTransDetails.get().setUpdateBy(uid);
                            arTransDetailsRepo.save(arTransDetails.get());
                        }

                        if (apTransDetails.isPresent()) {
                            apTransDetails.get().setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                            apTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_CLOSE);
                            apTransDetails.get().setUpdateBy(uid);
                            apTransDetailsRepo.save(apTransDetails.get());
                        }
                    }
                    /**
                     * process clearing status when cancel transaction
                     **/
                    if (Objects.equals(apTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_OPEN)) {
                        var apTransDetails = isRealReference(apDetails.getReferenceItemId(), apDetails.getId())
                                ? apTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId())
                                : Optional.<ApTransDetails>empty();
                        var apTransHeaderCancels = repo.findByCompanyIdAndDocumentNumberAndPeriodId(cid, apTransHeader.getRootDocumentNumber(), apTransHeader.getPeriodId());
                        for (var apTransHeaderCancel : apTransHeaderCancels) {
                            apTransHeaderCancel.setCancelStatus(Constants.CANCEL_STATUS_CANCEL);
//                                apTransHeaderCancel.setRootDocumentNumber(apTransHeader.getDocumentNumber());
                            apTransHeaderCancel.setUpdateBy(uid);
                            repo.save(apTransHeaderCancel);

                            var apTransHeaderCancelsOthers = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, apTransHeaderCancel.getId(), Constants.ENTITY_ACTIVE);
                            for (var apTransHeaderCancelsOther : apTransHeaderCancelsOthers) {
                                apTransHeaderCancelsOther.setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                                apTransHeaderCancelsOther.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                                apTransHeaderCancelsOther.setUpdateBy(uid);
                                apTransDetailsRepo.save(apTransHeaderCancelsOther);
                            }
                        }
                        if (apTransDetails.isPresent()) {
                            apTransDetails.get().setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                            apTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                            apTransDetails.get().setUpdateBy(uid);
                            apTransDetailsRepo.save(apTransDetails.get());
                            var apTransDetailOthers = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, apTransDetails.get().getApTransHeaderId(), Constants.ENTITY_ACTIVE);
                            for (var apTransDetailOther : apTransDetailOthers) {
                                if (apTransDetailOther.getReferenceItemId() == null) {
                                    apTransDetailOther.setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                                    apTransDetailOther.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                                    apTransDetailOther.setUpdateBy(uid);
                                    apTransDetailsRepo.save(apTransDetailOther);
                                }
                            }

                            if (isRealReference(apTransDetails.get().getReferenceItemId(), apTransDetails.get().getId())) {
                                var apTransDetailsRoot = apTransDetailsRepo.findByCompanyIdAndId(cid, apTransDetails.get().getReferenceItemId());
                                if (apTransDetailsRoot.isPresent()) {
                                    apTransDetailsRoot.get().setClearingStatus(Constants.CONTRA_STATUS_OPEN);
                                    apTransDetailsRoot.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                                    apTransDetailsRoot.get().setUpdateBy(uid);
                                    apTransDetailsRepo.save(apTransDetailsRoot.get());
                                }
                            }

                            var arTransHeaderCancels = arTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodId(cid, apTransHeader.getRootDocumentNumber(), apTransHeader.getPeriodId());
                            for (var arTransHeaderCancel : arTransHeaderCancels) {
                                arTransHeaderCancel.setCancelStatus(Constants.CANCEL_STATUS_CANCEL);
//                                arTransHeaderCancel.setRootDocumentNumber(apTransHeader.getDocumentNumber());
                                arTransHeaderCancel.setUpdateBy(uid);
                                arTransHeaderRepo.save(arTransHeaderCancel);

                                var arTransHeaderCancelsOthers = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, arTransHeaderCancel.getId(), Constants.ENTITY_ACTIVE);
                                for (var arTransHeaderCancelsOther : arTransHeaderCancelsOthers) {
                                    arTransHeaderCancelsOther.setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                                    arTransHeaderCancelsOther.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                                    arTransHeaderCancelsOther.setUpdateBy(uid);
                                    arTransDetailsRepo.save(arTransHeaderCancelsOther);

                                    var arTransDetailsRoot = isRealReference(arTransHeaderCancelsOther.getReferenceItemId(), arTransHeaderCancelsOther.getId())
                                            ? arTransDetailsRepo.findByCompanyIdAndId(cid, arTransHeaderCancelsOther.getReferenceItemId())
                                            : Optional.<ArTransDetails>empty();
                                    if (arTransDetailsRoot.isPresent()) {
                                        arTransDetailsRoot.get().setClearingStatus(Constants.CONTRA_STATUS_OPEN);
                                        arTransDetailsRoot.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                                        arTransDetailsRoot.get().setUpdateBy(uid);
                                        arTransDetailsRepo.save(arTransDetailsRoot.get());
                                    }
                                }
                            }
                        }
                    }
                    /**
                     * End process clearing status when cancel transaction
                     **/
                }

                if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.vendorInvoicePo.v())) {
                    List<PoIrHisDTO> poIrHisDTOList = new ArrayList<>();
                    listApDetails.forEach(apTransDetails -> {
                        if (apTransDetails.getPurchaseOrderId() != null) {
                            PoIrHisDTO poIrHisDTO = new PoIrHisDTO();
                            poIrHisDTO.setApDetailsId(apTransDetails.getId());
                            poIrHisDTO.setPoDetailsId(apTransDetails.getPurchaseOrderItemId());
                            poIrHisDTO.setPoHeaderId(apTransDetails.getPurchaseOrderId());
                            poIrHisDTO.setApQuantity(apTransDetails.getQuantity() == null ? 0 : apTransDetails.getQuantity());
                            poIrHisDTO.setApLocalAmount(apTransDetails.getLocalAmount() == null ? BigDecimal.ZERO : apTransDetails.getLocalAmount());
                            poIrHisDTO.setApBaseAmount(apTransDetails.getBaseAmount() == null ? BigDecimal.ZERO : apTransDetails.getBaseAmount());
                            poIrHisDTO.setTax(apTransDetails.getTaxId());
                            poIrHisDTO.setApDocType(apTransHeader.getApDocType());
                            poIrHisDTO.setRecordType(apTransDetails.getRecordType());
                            poIrHisDTO.setCurrency(apTransHeader.getFromCurrencyId());
                            poIrHisDTO.setTaxAmount(apTransDetails.getTaxAmount());
                            poIrHisDTOList.add(poIrHisDTO);
                        }
                    });
                    erpInvService.poHistoryFromAP(cid, uid, poIrHisDTOList);
                }

            } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
                var listApDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, apTransHeader.getId(), Constants.ENTITY_ACTIVE);
                for (var apDetails : listApDetails) {
                    if (isRealReference(apDetails.getReferenceItemId(), apDetails.getId()) && (apTransHeader.getCancelStatus() == Constants.CANCEL_STATUS_NORMAL || apTransHeader.getCancelStatus() == null)) {
                        var arTransDetails = arTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId());
                        var apTransDetails = apTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId());

                        if (arTransDetails.isPresent()) {
                            arTransDetails.get().setClearingStatus(Constants.CONTRA_STATUS_OPEN);
                            arTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                            arTransDetails.get().setUpdateBy(uid);
                            arTransDetailsRepo.save(arTransDetails.get());
                        }

                        if (apTransDetails.isPresent()) {
                            apTransDetails.get().setClearingStatus(Constants.CONTRA_STATUS_OPEN);
                            apTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                            apTransDetails.get().setUpdateBy(uid);
                            apTransDetailsRepo.save(apTransDetails.get());
                        }
                    }
                    /**
                     * process clearing status when cancel transaction
                     **/
                    if (apTransHeader.getCancelStatus() == Constants.CANCEL_STATUS_OPEN && isRealReference(apDetails.getReferenceItemId(), apDetails.getId())) {
                        var arTransDetails = arTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId());
                        if (arTransDetails.isPresent()) {
                            arTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                            arTransDetails.get().setUpdateBy(uid);
                            arTransDetailsRepo.save(arTransDetails.get());
                        }
                        var apTransDetails = apTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId());
                        if (apTransDetails.isPresent()) {
                            apTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                            apTransDetails.get().setUpdateBy(uid);
                            apTransDetailsRepo.save(apTransDetails.get());
                        }
                    }
                    /**
                     * End process clearing status when cancel transaction
                     **/
                    apDetails.setStatus(Constants.ENTITY_ACTIVE);
                    apDetails.setUpdateBy(uid);
                    apTransDetailsRepo.save(apDetails);
                }
                apTransHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.reject.v());
            } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
                apTransHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
                //tích hợp với FM Service để check ngân sách và các điều kiện kiểm soát
                try {
                    if (cid.equals(properties.getCid()) && apTransHeader.getDocumentNumber() != null) {
                        var listTransactionItem = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, apTransHeader.getId(), Constants.ENTITY_ACTIVE);
                        IntegratedTransactionRequest integratedTransactionRequest = toIntegratedTransactionRequestPending(cid, uid, apTransHeader, listTransactionItem, new HashSet<>());
                        BudgetTransactionResponse valid = checkValidIntegration(cid, uid, integratedTransactionRequest);
                        if (valid == null || valid.getCountError() > 0) {
                            throw new BusinessException("fm-data-processing-error");
                        }
                        shareTransactionAPI.create(RequestContext.of(cid, uid), integratedTransactionRequest);
                    }
                } catch (Exception e) {
                    log.error("Error integrating with FM Service: " + e.getMessage());
                }
            }

            apTransHeader.setUpdateBy(uid);

            var result = repo.save(apTransHeader);

            try {
                if (apTransHeader.getApDocType() != null && apTransHeader.getApDocType() == 5 && cid.equals(properties.getCid()) && apTransHeader.getPoType() != null && apTransHeader.getPoType() != 1) {
                    Integer fmSate = MapStateFM.mapPRState(request.getStage());
                    if (fmSate != null) {
                        shareTransactionAPI.changeStatusBy(RequestContext.of(cid, uid), SOURCE, apTransHeader.getPrintFormatNumber(), fmSate);
                    }
                }
            } catch (Exception e) {
                log.error("Error sysn state: {} to fm {} ", request.getStage(), e.getMessage());
            }

            return result.toDTO();
        }
        return apTransHeader.toDTO();
    }


    public List<ApDocDTO> listByVendorIdAndType(Long cid, String uid, List<Long> vendorIds, List<Long> accountIds, Long currencyId, Instant fromDate, Instant toDate, String keyword, BigDecimal maxAmount) throws ParseException {

        var listAccount = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.vendor.v());

        var listAccountIds = new ArrayList<Long>();

        if (!CollectionUtils.isEmpty(accountIds)) {
            listAccountIds.addAll(accountIds);
        } else {
            for (var account : listAccount) {
                listAccountIds.add(account.getId());
            }
        }

        var types = new ArrayList<Integer>();
        types.add(Constants.AP_DOC_TYPE.vendorInvoice.v());
        types.add(Constants.AP_DOC_TYPE.downPayment.v());
        types.add(Constants.AP_DOC_TYPE.outGoingPayment.v());
        types.add(Constants.AP_DOC_TYPE.postWithClearing.v());
        types.add(Constants.AP_DOC_TYPE.vendorInvoicePo.v());

        var vendorIdQuery = new ArrayList<>(vendorIds);

        // Escape ký tự wildcard của LIKE (%, _) để giữ đúng ngữ nghĩa "contains" như bản lọc in-memory cũ.
        String keywordParam = null;
        if (StringUtils.isNotBlank(keyword)) {
            keywordParam = keyword.trim()
                    .replace("\\", "\\\\")
                    .replace("%", "\\%")
                    .replace("_", "\\_");
        }

        // Query header+details+invoice, lọc keyword/maxAmount được đẩy xuống DB trong 1 native
        // query duy nhất (xem ApTransHeaderRepo#listByVendorIdAndType) thay vì load hết dữ liệu
        // rồi filter bằng Java.
        var rows = repo.listByVendorIdAndType(
                cid, vendorIdQuery, types, listAccountIds, currencyId, fromDate, toDate,
                Constants.ENTITY_ACTIVE, Constants.BLOCK_STATUS_OPEN, Constants.CONTRA_STATUS_OPEN,
                keywordParam, maxAmount
        );

        var vendorIdsInPage = rows.stream()
                .map(row -> SqlUtil.toLong(row.get("vendor_id")))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        var vendors = vendorIdsInPage.isEmpty()
                ? new ArrayList<VendorDTO>()
                : erpMdModuleService.findByVendorIds(cid, uid, vendorIdsInPage);

        var result = rows.stream().map(row -> {

            var apDoc = new ApDocDTO();

            apDoc.setApHeaderId(SqlUtil.toLong(row.get("ap_header_id")));
            apDoc.setTransactionTypeId(SqlUtil.toLong(row.get("transaction_type_id")));
            apDoc.setReferenceDocument((String) row.get("reference_document"));
            apDoc.setDocDate(SqlUtil.toInstant(row.get("doc_date")));
            apDoc.setBaseLineDate(SqlUtil.toInstant(row.get("base_line_date")));
            apDoc.setDocumentTypeId(SqlUtil.toLong(row.get("document_type_id")));
            apDoc.setInvoiceId(SqlUtil.toLong(row.get("invoice_id")));
            apDoc.setInvoiceNumber((String) row.get("invoice_number"));
            apDoc.setTransStage(SqlUtil.toInteger(row.get("trans_stage")));
            apDoc.setDocumentNumber((String) row.get("document_number"));
            apDoc.setPostingDate(SqlUtil.toInstant(row.get("posting_date")));
            apDoc.setDueDate(SqlUtil.toInstant(row.get("due_date")));
            apDoc.setExchangeRateId(SqlUtil.toLong(row.get("exchange_rate_id")));
            apDoc.setExchangeRate(SqlUtil.toBigDecimal(row.get("exchange_rate")));
            apDoc.setTermId(SqlUtil.toLong(row.get("term_id")));
            apDoc.setSobId(SqlUtil.toLong(row.get("sob_id")));
            apDoc.setBaseAmount(SqlUtil.toBigDecimal(row.get("base_amount")));
            apDoc.setLocalAmount(SqlUtil.toBigDecimal(row.get("local_amount")));
            apDoc.setDescription((String) row.get("description"));
            apDoc.setApDocType(SqlUtil.toInteger(row.get("ap_doc_type")));
            apDoc.setClearingStatus(SqlUtil.toInteger(row.get("clearing_status")));
            apDoc.setIsClearing((Boolean) row.get("is_clearing"));
            apDoc.setFromCurrencyId(SqlUtil.toLong(row.get("from_currency_id")));
            apDoc.setItemId(SqlUtil.toLong(row.get("item_id")));
            apDoc.setPrintFormatNumber((String) row.get("print_format_number"));
            apDoc.setPrintFormatId(SqlUtil.toLong(row.get("print_format_id")));

            var vendorId = SqlUtil.toLong(row.get("vendor_id"));
            apDoc.setVendorId(vendorId);
            var vendorDTO = vendors.stream().filter(x -> x.getId().equals(vendorId)).findAny().orElse(null);
            if (vendorDTO != null && vendorDTO.getVendorName() != null) {
                apDoc.setVendorName(vendorDTO.getVendorName());
                apDoc.setVendorCode(vendorDTO.getVendorCode());
            }

            var accountId = SqlUtil.toLong(row.get("account_id"));
            apDoc.setAccountId(accountId);
            var accountDTO = listAccount.stream().filter(x -> x.getId().equals(accountId)).findAny().orElse(null);
            if (accountDTO != null) {
                apDoc.setAccountCode(accountDTO.getAccountCode());
                apDoc.setAccountName(accountDTO.getAccountName());
            }

            return apDoc;
        }).collect(Collectors.toList());

        return result;
    }


    public Page<ApVendorDTO> searchApVendor(Long cid, String uid, String vendorIdStr, String search, Pageable pageable) {
        List<Long> vendorIds = new ArrayList<>();
        if (vendorIdStr != null && !vendorIdStr.isBlank()) {
            vendorIds = Arrays.stream(vendorIdStr.split(",")).map(Long::parseLong).collect(Collectors.toList());
        }
        List<ApVendorDTO> apVendorDTOS = new ArrayList<>();
        List<VendorDTO> allVendorDTOs = erpMdModuleService.getAllVendorByCid(cid, uid);
        List<VendorDTO> vendorDTOS = new ArrayList<>();
        for (VendorDTO vendorDTO : allVendorDTOs) {
            boolean isValid = false;
            if (StringUtils.equals(search, "#") || StringUtils.contains(vendorDTO.getVendorCode().toLowerCase(), search.toLowerCase()) || StringUtils.contains(vendorDTO.getVendorName().toLowerCase(), search.toLowerCase())) {
                isValid = true;
            }
            if (isValid && !ObjectUtils.isEmpty(vendorIds) && !vendorIds.contains(vendorDTO.getId())) {
                isValid = false;
            }
            if (isValid) {
                vendorDTOS.add(vendorDTO);
            }
        }
        for (VendorDTO vendorDTO : vendorDTOS) {
            ApVendorDTO apVendorDTO = new ApVendorDTO();
            apVendorDTO.setVendorId(vendorDTO.getId());
            apVendorDTO.setVendorName(vendorDTO.getVendorName());
            apVendorDTO.setVendorCode(vendorDTO.getVendorCode());
            apVendorDTO.setAddress1(vendorDTO.getAddress1());
            apVendorDTO.setAddress2(vendorDTO.getAddress2());
            apVendorDTO.setContactName(vendorDTO.getContactName());
            apVendorDTO.setTaxCode(vendorDTO.getTaxCode());
            apVendorDTO.setContactPhone(vendorDTO.getContactPhone());
            apVendorDTO.setContactEmail(vendorDTO.getEmail());

            apVendorDTOS.add(apVendorDTO);
        }
        calculateApVendor(apVendorDTOS, cid, uid);
        int start = (int) pageable.getOffset();

        final int end = Math.min((start + pageable.getPageSize()), apVendorDTOS.size());

        final Page<ApVendorDTO> result = new PageImpl<>(apVendorDTOS.subList(start, end), pageable, apVendorDTOS.size());

        return result;
    }

    private void calculateApVendor(List<ApVendorDTO> apVendorDTOS, Long cid, String uid) {

        var listAccountIds = new ArrayList<Long>();

        var listAccount = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.vendor.v());

        listAccountIds.addAll(listAccount.stream().map(ErpAccountDTO::getId).collect(Collectors.toList()));

        List<ApTransHeader> listApTransHeaders = repo.findByCompanyIdAndVendorIdInAndStatus(
                cid,
                apVendorDTOS.stream().map(ApVendorDTO::getVendorId).collect(Collectors.toList()),
                Constants.ENTITY_ACTIVE
        );

        List<ApTransDetails> listApTransDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdInAndAccountIdInAndStatus(
                cid,
                listApTransHeaders.stream().map(ApTransHeader::getId).collect(Collectors.toList()),
                listAccountIds,
                Constants.ENTITY_ACTIVE
        );

        for (ApVendorDTO apVendorDTO : apVendorDTOS) {

            List<ApTransHeader> apTransHeaders = listApTransHeaders.stream().filter(apTransHeader -> apTransHeader.getVendorId().equals(apVendorDTO.getVendorId())).collect(Collectors.toList());

            for (ApTransHeader apTransHeader : apTransHeaders) {

                List<ApTransDetails> apTransDetails = listApTransDetails.stream().filter(apTransDetail -> apTransDetail.getApTransHeaderId().equals(apTransHeader.getId())).collect(Collectors.toList());

                var amount = BigDecimal.ZERO;
                var amountPrepaid = BigDecimal.ZERO;
                var amountTotalPayment = BigDecimal.ZERO;

                for (var paymentDetails : apTransDetails) {
                    if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.postWithClearing.v()) ||
                            (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.outGoingPayment.v())
                                    && apTransHeader.getIsClearing() != null && apTransHeader.getIsClearing())) {
                        var apTransHeaderRef = repo.findDoctypeFromItem(cid, paymentDetails.getDocumentNumberHeader(), apTransHeader.getVendorId(), apTransHeader.getPeriodId());
                        if (apTransHeaderRef.isPresent() && !Objects.equals(apTransHeaderRef.get().get("apDocType"), null) &&
                                apTransHeaderRef.get().get("arDocType") == Constants.AP_DOC_TYPE.downPayment.v()) {
                            amountPrepaid = amountPrepaid.add(paymentDetails.getLocalAmount());
                        } else if (apTransHeaderRef.isPresent() && !Objects.equals(apTransHeaderRef.get().get("apDocType"), null) &&
                                apTransHeaderRef.get().get("arDocType") != Constants.AP_DOC_TYPE.downPayment.v()) {
                            amountTotalPayment = amountTotalPayment.add(paymentDetails.getLocalAmount());
                        }
                    } else {
                        if (apTransHeader.getApDocType().equals(Constants.AR_DOC_TYPE.downPayment.v()))
                            amountPrepaid = amountPrepaid.add(paymentDetails.getLocalAmount());
                        else
                            amountTotalPayment = amountTotalPayment.add(paymentDetails.getLocalAmount());
                    }

                    if (paymentDetails.getTransferAmount() != null) {
                        if (apTransHeader.getVendorId().equals(paymentDetails.getCustomerId())
                                && paymentDetails.getTransferAmount().compareTo(BigDecimal.ZERO) != 0) {
                            if (paymentDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                                amountTotalPayment = amountTotalPayment.subtract(paymentDetails.getTransferAmount());
                            } else {
                                amountTotalPayment = amountTotalPayment.add(paymentDetails.getTransferAmount());
                            }
                        } else if (!apTransHeader.getVendorId().equals(paymentDetails.getCustomerId())
                                && paymentDetails.getTransferAmount().compareTo(BigDecimal.ZERO) != 0) {
                            if (paymentDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                                amountTotalPayment = amountTotalPayment.add(paymentDetails.getTransferAmount());
                            } else {
                                amountTotalPayment = amountTotalPayment.subtract(paymentDetails.getTransferAmount());
                            }
                        }
                    }
                }

                if (Objects.equals(apTransHeader.getTransStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
                    if (!amountPrepaid.equals(BigDecimal.ZERO) || !amountTotalPayment.equals(BigDecimal.ZERO)) {
                        apVendorDTO.setDownPayment(apVendorDTO.getDownPayment().add(amountPrepaid));
                        apVendorDTO.setDept(apVendorDTO.getDept().add(amountTotalPayment.add(amount)));
                    }
                }
            }
            apVendorDTO.setDeptRemain(apVendorDTO.getDept().add(apVendorDTO.getDownPayment()));
        }
    }

    public List<ApAgedTrialBalanceReportDTO> listAgedTrialBalance(Long cid, String uid, String vendorIds, String accountIds, Instant toDate) throws ParseException {

        List<ApAgedTrialBalanceReportDTO> result = new ArrayList<ApAgedTrialBalanceReportDTO>();

        Instant toDateFilter = toDate;
        if (toDateFilter != null) {
            toDateFilter = toDateFilter.plus(1, ChronoUnit.DAYS);
        }

        var listVendorIds = new ArrayList<Long>();
        var listAccountIds = new ArrayList<Long>();
        var listIds = new HashSet<Long>();

        for (String vendor : vendorIds.split(",")) {
            listVendorIds.add(Long.parseLong(vendor));
        }

        for (String account : accountIds.split(",")) {
            listAccountIds.add(Long.parseLong(account));
        }

        var listDocument = repo.listByApReport(cid, listVendorIds, toDateFilter);

        List<Long> transHeaderIds = listDocument.stream().map(ApTransHeader::getId).collect(Collectors.toList());

        var listAccountDetails = apTransDetailsRepo.getDetailApAgedTrial(cid, listAccountIds, Constants.CONTRA_STATUS_OPEN, transHeaderIds);

        for (var accountDetail : listAccountDetails) {
            listIds.add(accountDetail.getApTransHeaderId());
        }

        Map<Long, ApTransHeader> listDocumentMap = listDocument.stream().collect(Collectors.toMap(ApTransHeader::getId, Function.identity()));

        List<Long> invoiceIds = listAccountDetails.stream().map(ApTransDetails::getInvoiceId).filter(Objects::nonNull).collect(Collectors.toList());

        List<Invoice> invoices = invoiceRepo.findByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, invoiceIds);

        List<Long> apTransHeaderIds = invoices.stream().map(Invoice::getTransHeaderId).filter(Objects::nonNull).collect(Collectors.toList());

        var apTransHeader = repo.findAllByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, apTransHeaderIds);

        Map<Long, ApTransHeader> apTransHeaderMap = apTransHeader.stream().collect(Collectors.toMap(ApTransHeader::getId, Function.identity()));

        Map<Long, Invoice> invoiceMap = invoices.stream().collect(Collectors.toMap(Invoice::getId, Function.identity()));

        //
        Map<Long, List<ApTransDetails>> detailNonDebitMapInvoice = listAccountDetails.stream()
                .filter(
                        apTransDetails -> apTransDetails.getInvoiceId() != null
                                && apTransDetails.getDueDate() == null
                )
                .collect(Collectors.groupingBy(ApTransDetails::getInvoiceId));

        Map<Long, List<ApTransDetails>> detailInDueDebitMapInvoice = listAccountDetails.stream()
                .filter(
                        apTransDetails -> apTransDetails.getInvoiceId() != null
                                && apTransDetails.getDueDate() != null
                                && diffDay(apTransDetails.getDueDate(), toDate) < 0
                )
                .collect(Collectors.groupingBy(ApTransDetails::getInvoiceId));

        Map<Long, List<ApTransDetails>> detailDueDebitMapInvoice = listAccountDetails.stream()
                .filter(
                        apTransDetails -> apTransDetails.getInvoiceId() != null
                                && apTransDetails.getDueDate() != null
                                && diffDay(apTransDetails.getDueDate(), toDate) == 0
                )
                .collect(Collectors.groupingBy(ApTransDetails::getInvoiceId));

        Map<Long, List<ApTransDetails>> detailInDue1_30DebitMapInvoice = listAccountDetails.stream()
                .filter(
                        apTransDetails -> {
                            int diffDay = diffDay(apTransDetails.getDueDate(), toDate);
                            return apTransDetails.getInvoiceId() != null
                                    && apTransDetails.getDueDate() != null
                                    && diffDay > 0 && diffDay <= 30;
                        }
                )
                .collect(Collectors.groupingBy(ApTransDetails::getInvoiceId));

        Map<Long, List<ApTransDetails>> detailInDue31_60DebitMapInvoice = listAccountDetails.stream()
                .filter(
                        apTransDetails -> {
                            int diffDay = diffDay(apTransDetails.getDueDate(), toDate);
                            return apTransDetails.getInvoiceId() != null
                                    && apTransDetails.getDueDate() != null
                                    && diffDay > 30 && diffDay <= 60;
                        }
                )
                .collect(Collectors.groupingBy(ApTransDetails::getInvoiceId));

        Map<Long, List<ApTransDetails>> detailOver60DebitMapInvoice = listAccountDetails.stream()
                .filter(
                        apTransDetails -> {
                            int diffDay = diffDay(apTransDetails.getDueDate(), toDate);
                            return apTransDetails.getInvoiceId() != null
                                    && apTransDetails.getDueDate() != null
                                    && diffDay >= 61;
                        }
                )
                .collect(Collectors.groupingBy(ApTransDetails::getInvoiceId));


        for (var accountDetails : listAccountDetails) {
            var document = listDocumentMap.get(accountDetails.getApTransHeaderId());

            if (document != null) {
                var resultLine = new ApAgedTrialBalanceReportDTO();
                resultLine.setInDueDate(accountDetails.getDueDate());
                resultLine.setDocumentNumber(document.getDocumentNumber());
                if (accountDetails.getInvoiceId() == null) {
                    resultLine.setBillingDate(document.getDocDate());
                    resultLine.setDescription(document.getDescription());
                } else {
                    Invoice invoice = invoiceMap.get(accountDetails.getInvoiceId());

                    if (invoice != null) {
                        resultLine.setInvoiceNumber(invoice.getInvoiceNumber());

                        ApTransHeader apTransHeaderInvoice = apTransHeaderMap.get(invoice.getTransHeaderId());
                        if (apTransHeaderInvoice != null) {
                            resultLine.setBillingDate(apTransHeaderInvoice.getDocDate());
                            resultLine.setDescription(apTransHeaderInvoice.getDescription());
                        }
                    }
                }

                BigDecimal nonDueAmount = BigDecimal.ZERO;

                int diffDay = diffDay(accountDetails.getDueDate(), toDate);

                if (accountDetails.getDueDate() == null) {
                    // không có hạn nợ
                    resultLine.setNonDueAmount(accountDetails.getLocalAmount().negate());
                    if (diffDay < 0) {
                        resultLine.setInDueAmount(accountDetails.getLocalAmount().negate());
                    }

                    // tổng nợ
                    BigDecimal totalDebit = resultLine.getNonDueAmount().add(resultLine.getInDueAmount());

                    resultLine.setTotalDebitAmount(totalDebit);

                } else {
                    if (accountDetails.getInvoiceId() != null) {

                        nonDueAmount = dueAmount(detailNonDebitMapInvoice, accountDetails.getInvoiceId());

                        // nợ trong hạn
                        BigDecimal inDueDebit = dueAmount(detailInDueDebitMapInvoice, accountDetails.getInvoiceId());

                        resultLine.setInDueAmount(inDueDebit.negate());

                        // nợ đến hạn
                        BigDecimal dueDebit = dueAmount(detailDueDebitMapInvoice, accountDetails.getInvoiceId());

                        resultLine.setDueAmount(dueDebit.negate());

                        // nợ quá 1-30 ngày
                        BigDecimal in1_30Debit = dueAmount(detailInDue1_30DebitMapInvoice, accountDetails.getInvoiceId());

                        resultLine.setBeforeDue1_30Amount(in1_30Debit.negate());

                        // nợ quá 31-60 ngày

                        BigDecimal in31_60Debit = dueAmount(detailInDue31_60DebitMapInvoice, accountDetails.getInvoiceId());

                        resultLine.setBeforeDue31_60Amount(in31_60Debit.negate());

                        // nợ quá 61 ngày

                        BigDecimal over60Debit = dueAmount(detailOver60DebitMapInvoice, accountDetails.getInvoiceId());

                        resultLine.setBeforeDueOver60Amount(over60Debit.negate());

                        // tổng nợ quá hạn

                        BigDecimal totalDebitDue = in1_30Debit.negate().add(in31_60Debit.negate()).add(over60Debit.negate());

                        resultLine.setTotalDebitDueAmount(totalDebitDue);

                        // tổng nợ
                        BigDecimal totalDebit = resultLine.getNonDueAmount().add(resultLine.getInDueAmount()).add(resultLine.getDueAmount()).add(totalDebitDue);

                        resultLine.setTotalDebitAmount(totalDebit);

                    } else {
                        resultLine.setNonDueAmount(BigDecimal.ZERO);

                        if (diffDay < 0) {
                            resultLine.setInDueAmount(accountDetails.getLocalAmount().negate());
                        } else if (diffDay == 0) {
                            resultLine.setDueAmount(accountDetails.getLocalAmount().negate());
                        } else if (diffDay > 0 && diffDay <= 30) {
                            resultLine.setBeforeDue1_30Amount(accountDetails.getLocalAmount().negate());
                        } else if (diffDay > 30 && diffDay <= 60) {
                            resultLine.setBeforeDue31_60Amount(accountDetails.getLocalAmount().negate());
                        } else if (diffDay > 60) {
                            resultLine.setBeforeDueOver60Amount(accountDetails.getLocalAmount().negate());
                        }

                        BigDecimal totalDebitDue = resultLine.getBeforeDue1_30Amount().add(resultLine.getBeforeDue31_60Amount()).add(resultLine.getBeforeDueOver60Amount());

                        resultLine.setTotalDebitDueAmount(totalDebitDue);

                        // tổng nợ
                        BigDecimal totalDebit = resultLine.getNonDueAmount().add(resultLine.getInDueAmount()).add(resultLine.getDueAmount()).add(totalDebitDue);

                        resultLine.setTotalDebitAmount(totalDebit);
                    }
                }

                resultLine.setDueDay(diffDay);

                resultLine.setVendorId(document.getVendorId());
                resultLine.setAccountId(accountDetails.getAccountId());
                resultLine.setPostingDate(document.getPostingDate());
                resultLine.setInvoiceId(accountDetails.getInvoiceId());

                if (resultLine.getInvoiceId() != null) {
                    AtomicReference<Boolean> duplicate = new AtomicReference<>(false);
                    result.stream().forEach(r -> {
                        if (r.getInvoiceId() != null && r.getInvoiceId().equals(resultLine.getInvoiceId())) {
                            duplicate.set(true);

                            if (accountDetails.getDueDate() == null) {
                                r.setTotalDebitAmount(resultLine.getTotalDebitAmount().add(r.getTotalDebitAmount()));
                                r.setTotalDebitDueAmount(resultLine.getTotalDebitDueAmount().add(r.getTotalDebitDueAmount()));
                                r.setBeforeDueOver60Amount(resultLine.getBeforeDueOver60Amount().add(r.getBeforeDueOver60Amount()));
                                r.setBeforeDue1_30Amount(resultLine.getBeforeDue1_30Amount().add(r.getBeforeDue1_30Amount()));
                                r.setBeforeDue31_60Amount(resultLine.getBeforeDue31_60Amount().add(r.getBeforeDue31_60Amount()));
                                r.setDueAmount(resultLine.getDueAmount().add(r.getDueAmount()));
                                r.setInDueAmount(resultLine.getInDueAmount().add(r.getInDueAmount()));
                                r.setNonDueAmount(resultLine.getNonDueAmount().add(r.getNonDueAmount()));
                            }
                        }
                    });

                    if (!duplicate.get())
                        result.add(resultLine);
                } else
                    result.add(resultLine);
            }
        }

        result.sort(Comparator.comparing(ApAgedTrialBalanceReportDTO::getVendorId).thenComparing(ApAgedTrialBalanceReportDTO::getBillingDate).thenComparing(ApAgedTrialBalanceReportDTO::getPostingDate).thenComparing(ApAgedTrialBalanceReportDTO::getDocumentNumber));
        //sum total by CompanyId
        var _atNewCompanyId = 0L;
        var resultLineTotal = new ApAgedTrialBalanceReportDTO();
        //clone arraylist
        var resultTotal = new ArrayList<ApAgedTrialBalanceReportDTO>();
        resultTotal.addAll(result);

        for (var item : resultTotal) {
            if (item.getVendorId().compareTo(_atNewCompanyId) != 0 && item.getVendorId().compareTo(_atNewCompanyId) != 0) {
                if (_atNewCompanyId != 0L) {
                    result.add(resultLineTotal);
                    resultLineTotal = new ApAgedTrialBalanceReportDTO();
                }
                _atNewCompanyId = item.getVendorId();
            }
            resultLineTotal.setVendorId(item.getVendorId());
            resultLineTotal.setDocumentNumber("Total");
            resultLineTotal.setDueAmount(resultLineTotal.getDueAmount().add(item.getDueAmount()));
            resultLineTotal.setNonDueAmount(resultLineTotal.getNonDueAmount().add(item.getNonDueAmount()));
            resultLineTotal.setInDueAmount(resultLineTotal.getInDueAmount().add(item.getInDueAmount()));
            resultLineTotal.setTotalDebitAmount(resultLineTotal.getTotalDebitAmount().add(item.getTotalDebitAmount()));
            resultLineTotal.setTotalDebitDueAmount(resultLineTotal.getTotalDebitDueAmount().add(item.getTotalDebitDueAmount()));
            resultLineTotal.setBeforeDue1_30Amount(resultLineTotal.getBeforeDue1_30Amount().add(item.getBeforeDue1_30Amount()));
            resultLineTotal.setBeforeDue31_60Amount(resultLineTotal.getBeforeDue31_60Amount().add(item.getBeforeDue31_60Amount()));
            resultLineTotal.setDueDay(resultLineTotal.getDueDay() + item.getDueDay());
            resultLineTotal.setBeforeDueOver60Amount(resultLineTotal.getBeforeDueOver60Amount().add(item.getBeforeDueOver60Amount()));
        }
        if (resultLineTotal.getVendorId() != null) {
            result.add(resultLineTotal);
        }
        return result;
    }

    private BigDecimal dueAmount(Map<Long, List<ApTransDetails>> debitAmount, Long invoiceId) {
        List<ApTransDetails> apTransDetailDebit = debitAmount.get(invoiceId);

        BigDecimal nonDueAmount = BigDecimal.ZERO;

        if (apTransDetailDebit != null && !apTransDetailDebit.isEmpty()) {
            nonDueAmount = apTransDetailDebit.stream()
                    .map(ApTransDetails::getLocalAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        return nonDueAmount;
    }

    private int diffDay(Instant dueDate, Instant toDate) {
        if (dueDate == null || toDate == null) {
            return 0;
        }

        LocalDate dueLocalDate = dueDate
                .atZone(ZoneId.systemDefault())
                .toLocalDate();

        LocalDate toLocalDate = toDate
                .atZone(ZoneId.systemDefault())
                .toLocalDate();

        return (int) ChronoUnit.DAYS.between(dueLocalDate, toLocalDate);
    }

    public List<ListOfInvoiceDocumentsReportDTO> listOfInvoiceDocumentsReport(
            Long cid,
            String uid,
            Instant fromDate,
            Instant toDate,
            Instant fromDateInvoice,
            Instant toDateInvoice
    ) {

        var company = erpMdModuleService.listCompanyInfo(cid, uid);

        var result = new ArrayList<ListOfInvoiceDocumentsReportDTO>();

        var listVendor = erpMdModuleService.listVendor(cid, uid);

        var listAccount = erpMdModuleService.getAllAccountByCid(cid, uid);

        var listTaxCoa = erpMdModuleService.listTaxCoa(cid, uid);

        var listTax = erpMdModuleService.listTax(cid, uid);

        // remove account null in listTaxCoa
        listTaxCoa.removeIf(x -> x.getPurchaseAccountId() == null);

        Map<Long, List<TaxCoaDTO>> listTaxCoasMap = listTaxCoa.stream()
                .collect(Collectors.groupingBy(TaxCoaDTO::getTaxId));

//        if (toDate != null) {
//            toDate = toDate.plus(1, ChronoUnit.DAYS);
//        }

        var listTaxCategory = new ArrayList<Integer>();
        for (var taxCategory : ConstantsAccounting.TAX_CATEGORY) {
            listTaxCategory.add(taxCategory);
        }

        List<Long> srcApp = List.of(Constants.MODULE_ID.AP.v());

        var listDocumentInvoice = invoiceRepo.listByApListOfDocumentReport(
                cid,
                fromDate,
                toDate,
                fromDateInvoice,
                toDateInvoice,
                listTaxCategory,
                srcApp
        );

        if (listDocumentInvoice.isEmpty()) {
            throw new BusinessException("no_data_in_period");
        }

        List<Long> tranHeaderIdOfAP = listDocumentInvoice
                .stream()
                .filter(l -> l.getSrcApp().equals(Constants.MODULE_ID.AP.v()))
                .map(Invoice::getTransHeaderId)
                .collect(Collectors.toList());

        List<ApTransHeader> apTransHeaders = repo.findAllByCompanyIdAndStatusAndIdInAndCancelStatus(
                cid,
                Constants.ENTITY_ACTIVE,
                tranHeaderIdOfAP,
                Constants.ENTITY_INACTIVE
        );

        Map<Long, ApTransHeader> apTransHeaderMap = apTransHeaders.stream()
                .collect(Collectors.toMap(ApTransHeader::getId, Function.identity()));

        List<ApTransDetails> apTransDetailsList = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdInAndStatus(
                cid,
                tranHeaderIdOfAP,
                Constants.ENTITY_ACTIVE
        );

        Map<Long, List<ApTransDetails>> apTransDetailsListMap = apTransDetailsList.stream()
                .collect(Collectors.groupingBy(ApTransDetails::getApTransHeaderId));

        List<Long> tranHeaderIdOfGL = listDocumentInvoice
                .stream()
                .filter(l -> l.getSrcApp().equals(Constants.MODULE_ID.GL.v()))
                .map(Invoice::getTransHeaderId)
                .collect(Collectors.toList());

        List<GlTransHeader> glTransHeaders = glTransHeaderRepo.findAllByCompanyIdAndStatusAndIdInAndCancelStatus(
                cid,
                Constants.ENTITY_ACTIVE,
                tranHeaderIdOfGL,
                Constants.ENTITY_INACTIVE
        );

        Map<Long, GlTransHeader> glTransHeaderMap = glTransHeaders.stream()
                .collect(Collectors.toMap(GlTransHeader::getId, Function.identity()));

        List<GlTransDetails> glTransDetailsList = glTransDetailsRepo.findAllByCompanyIdAndGlTransHeaderIdInAndStatus(
                cid,
                tranHeaderIdOfGL,
                Constants.ENTITY_ACTIVE
        );

        Map<Long, List<GlTransDetails>> glTransDetailsListMap = glTransDetailsList.stream()
                .collect(Collectors.groupingBy(GlTransDetails::getGlTransHeaderId));

        BigDecimal totalRevenueAll = BigDecimal.ZERO;
        BigDecimal totalGTGTAll = BigDecimal.ZERO;

        for (var taxCategory : listTaxCategory) {
            var listInvoice = new ArrayList<ListOfInvoiceDocumentsReportDTO>();

            var listDocumentReport = listDocumentInvoice.stream()
                    .filter(x -> x.getTaxCategory().equals(taxCategory))
                    .collect(Collectors.toList());

            var level = 0;
            var sumRevenueAmount = BigDecimal.ZERO;
            var sumGTGTAmount = BigDecimal.ZERO;

            for (Invoice invoice : listDocumentInvoice) {
                if (Objects.equals(invoice.getInvoiceNumber(), "2113") && ((invoice.getTransHeaderId() == 662231836783618L) || (invoice.getTransHeaderId() == 662231836603394L))) {
                    log.info("Debug invoice: {}", invoice.getInvoiceNumber());
                }

                if (!invoice.getTaxCategory().equals(taxCategory)) {
                    continue;
                }

                if (invoice.getSrcApp().equals(Constants.MODULE_ID.GL.v())
                        && invoice.getTransHeaderId() != null
                        && invoice.getTaxType().equals(Constants.TAX_TYPE.input.v())) {

                    GlTransHeader glTransHeader = glTransHeaderMap.get(invoice.getTransHeaderId());

                    if (glTransHeader != null
                            && glTransHeader.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {

                        var listDetails = glTransDetailsListMap.get(invoice.getTransHeaderId());

                        if (listDetails == null || listDetails.isEmpty()) {
                            continue;
                        }

                        Map<Long, ListOfInvoiceDocumentsReportDTO> lineByTaxId = new LinkedHashMap<>();

                        for (var itemDetail : listDetails) {
                            var revenueAccount = listAccount.stream()
                                    .filter(x -> x.getId().equals(itemDetail.getAccountId()))
                                    .findFirst();

                            if (!revenueAccount.isPresent() || itemDetail.getTaxId() == null) {
                                continue;
                            }

                            Long taxId = itemDetail.getTaxId();

                            ListOfInvoiceDocumentsReportDTO resultLine = lineByTaxId.computeIfAbsent(taxId, k -> {
                                var line = new ListOfInvoiceDocumentsReportDTO();

                                line.setInvoiceSign(invoice.getInvoiceSign());
                                line.setInvoiceFormat(invoice.getInvoiceFormat());
                                line.setTransHeaderId(glTransHeader.getId());
                                line.setDocumentNumber(glTransHeader.getDocumentNumber());
                                line.setInvoiceNumber(invoice.getInvoiceNumber());
                                line.setInvoiceDate(invoice.getInvoiceDate());
                                line.setNoted(glTransHeader.getDescription());
                                if(glTransHeader.getObjectId() != null) {
                                    var vendor = listVendor.stream()
                                            .filter(x -> x.getId().equals(glTransHeader.getObjectId()))
                                            .findFirst();
                                    if (vendor.isPresent()) {
                                        line.setVendorId(glTransHeader.getObjectId());
                                        line.setSalesPersonName(vendor.get().getVendorName());
                                        line.setSalesPersonTaxCode(vendor.get().getTaxCode());
                                        line.setAddress(vendor.get().getAddress1() != null
                                                ? vendor.get().getAddress1()
                                                : vendor.get().getAddress2());
                                    }
                                }
//                                if (invoice.getPartnerIssueId() != null) {
//                                    var vendor = listVendor.stream()
//                                            .filter(x -> x.getId().equals(invoice.getPartnerIssueId()))
//                                            .findFirst();
//
//                                    if (vendor.isPresent()) {
//                                        line.setVendorId(invoice.getPartnerIssueId());
//                                        line.setSalesPersonName(vendor.get().getVendorName());
//                                        line.setSalesPersonTaxCode(vendor.get().getTaxCode());
//                                        line.setAddress(vendor.get().getAddress1() != null
//                                                ? vendor.get().getAddress1()
//                                                : vendor.get().getAddress2());
//                                    }
//                                }

                                line.setTaxCategoryId(invoice.getTaxCategory());
                                line.setTaxId(k);

                                listTax.stream()
                                        .filter(t -> k.equals(t.getId()))
                                        .findFirst()
                                        .ifPresent(tax -> {
                                            line.setTaxCode(tax.getTaxCode());
                                            line.setTaxName(tax.getTaxName());
                                            if (tax.getNotTaxable() == null || !tax.getNotTaxable()) {
                                                line.setTaxRate(tax.getRate());
                                            }
                                        });

                                line.setRevenueNonTax(BigDecimal.ZERO);
                                line.setGtgtHaveDeducted(BigDecimal.ZERO);
                                line.setTotalAmount(BigDecimal.ZERO);

                                return line;
                            });

                            Boolean isTax = isTax(listTaxCoasMap, itemDetail.getTaxId(), itemDetail.getAccountId());
                            BigDecimal localAmount = itemDetail.getLocalAmount() == null
                                    ? BigDecimal.ZERO
                                    : itemDetail.getLocalAmount();

                            if (!isTax && itemDetail.getTaxId() != null) {
                                resultLine.setRevenueNonTax(resultLine.getRevenueNonTax().add(localAmount));
                                sumRevenueAmount = sumRevenueAmount.add(localAmount);
                                totalRevenueAll = totalRevenueAll.add(localAmount);
                            }

                            if (isTax && itemDetail.getTaxId() != null) {
                                resultLine.setGtgtHaveDeducted(resultLine.getGtgtHaveDeducted().add(localAmount));
                                sumGTGTAmount = sumGTGTAmount.add(localAmount);
                                totalGTGTAll = totalGTGTAll.add(localAmount);
                            }

                            resultLine.setTotalAmount(
                                    resultLine.getRevenueNonTax().add(resultLine.getGtgtHaveDeducted())
                            );
                        }

                        for (var resultLine : lineByTaxId.values()) {
                            boolean exists = listInvoice.stream()
                                    .anyMatch(x -> Objects.equals(x.getInvoiceNumber(), resultLine.getInvoiceNumber())
                                            && Objects.equals(x.getVendorId(), resultLine.getVendorId())
                                            && Objects.equals(x.getTaxId(), resultLine.getTaxId())
                                            && Objects.equals(x.getTransHeaderId(), resultLine.getTransHeaderId()));

                            if (!exists) {
                                listInvoice.add(resultLine);
                            }
                        }
                    }

                } else if (invoice.getSrcApp().equals(Constants.MODULE_ID.AP.v())
                        && invoice.getTransHeaderId() != null
                        && invoice.getTaxType().equals(Constants.TAX_TYPE.input.v())) {

                    ApTransHeader apTransHeader = apTransHeaderMap.get(invoice.getTransHeaderId());

                    if (apTransHeader != null
                            && apTransHeader.getTransStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())
                            && !apTransHeader.getCancelStatus().equals(Constants.CANCEL_STATUS_CANCEL)
                            && !apTransHeader.getCancelStatus().equals(Constants.CANCEL_STATUS_OPEN)) {

                        var listDetails = apTransDetailsListMap.get(invoice.getTransHeaderId());

                        if (listDetails == null || listDetails.isEmpty()) {
                            continue;
                        }

                        Map<Long, ListOfInvoiceDocumentsReportDTO> lineByTaxId = new LinkedHashMap<>();

                        for (var itemDetail : listDetails) {
                            var revenueAccount = listAccount.stream()
                                    .filter(x -> x.getId().equals(itemDetail.getAccountId()))
                                    .findFirst();

                            if (!revenueAccount.isPresent() || itemDetail.getTaxId() == null) {
                                continue;
                            }

                            Long taxId = itemDetail.getTaxId();

                            ListOfInvoiceDocumentsReportDTO resultLine = lineByTaxId.computeIfAbsent(taxId, k -> {
                                var line = new ListOfInvoiceDocumentsReportDTO();

                                line.setInvoiceSign(invoice.getInvoiceSign());
                                line.setInvoiceFormat(invoice.getInvoiceFormat());
                                line.setTransHeaderId(apTransHeader.getId());
                                line.setDocumentNumber(apTransHeader.getDocumentNumber());
                                line.setInvoiceNumber(invoice.getInvoiceNumber());
                                line.setInvoiceDate(invoice.getInvoiceDate());
                                line.setNoted(apTransHeader.getDescription());
                                line.setApDocType(apTransHeader.getApDocType());
                                line.setVendorId(apTransHeader.getVendorId());
                                if (invoice.getPartnerIssueId() != null) {
                                    var vendor = listVendor.stream()
                                            .filter(x -> x.getId().equals(invoice.getPartnerIssueId()))
                                            .findFirst();

                                    if (vendor.isPresent()) {
//                                        line.setVendorId(invoice.getPartnerIssueId());
                                        line.setSalesPersonName(vendor.get().getVendorName());
                                        line.setSalesPersonTaxCode(vendor.get().getTaxCode());
                                        line.setAddress(vendor.get().getAddress1() != null
                                                ? vendor.get().getAddress1()
                                                : vendor.get().getAddress2());
                                    }

                                } else if (apTransHeader.getVendorId() != null) {
                                    var vendor = listVendor.stream()
                                            .filter(x -> x.getId().equals(apTransHeader.getVendorId()))
                                            .findFirst();

                                    if (vendor.isPresent()) {
//                                        line.setVendorId(apTransHeader.getVendorId());
                                        line.setSalesPersonName(vendor.get().getVendorName());
                                        line.setSalesPersonTaxCode(vendor.get().getTaxCode());
                                        line.setAddress(vendor.get().getAddress1() != null
                                                ? vendor.get().getAddress1()
                                                : vendor.get().getAddress2());
                                    }
                                }

                                line.setTaxCategoryId(invoice.getTaxCategory());
                                line.setTaxId(k);

                                listTax.stream()
                                        .filter(t -> k.equals(t.getId()))
                                        .findFirst()
                                        .ifPresent(tax -> {
                                            line.setTaxCode(tax.getTaxCode());
                                            line.setTaxName(tax.getTaxName());
                                            if (tax.getNotTaxable() == null || !tax.getNotTaxable()) {
                                                line.setTaxRate(tax.getRate());
                                            }
                                        });

                                line.setRevenueNonTax(BigDecimal.ZERO);
                                line.setGtgtHaveDeducted(BigDecimal.ZERO);
                                line.setTotalAmount(BigDecimal.ZERO);

                                return line;
                            });

                            Boolean isTax = isTax(listTaxCoasMap, itemDetail.getTaxId(), itemDetail.getAccountId());
                            BigDecimal localAmount = itemDetail.getLocalAmount() == null
                                    ? BigDecimal.ZERO
                                    : itemDetail.getLocalAmount();

                            if (itemDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                                if (localAmount.compareTo(BigDecimal.ZERO) > 0) {
                                    localAmount = BigDecimal.ZERO.subtract(localAmount);
                                }
                            } else {
                                localAmount = BigDecimal.ZERO.add(localAmount);
                            }

                            if (!isTax && itemDetail.getTaxId() != null) {
                                resultLine.setRevenueNonTax(resultLine.getRevenueNonTax().add(localAmount));
                                sumRevenueAmount = sumRevenueAmount.add(localAmount);
                                totalRevenueAll = totalRevenueAll.add(localAmount);
                            }

                            if (isTax && itemDetail.getTaxId() != null) {
                                resultLine.setGtgtHaveDeducted(resultLine.getGtgtHaveDeducted().add(localAmount));
                                sumGTGTAmount = sumGTGTAmount.add(localAmount);
                                totalGTGTAll = totalGTGTAll.add(localAmount);
                            }

                            resultLine.setTotalAmount(
                                    resultLine.getRevenueNonTax().add(resultLine.getGtgtHaveDeducted())
                            );
                        }

                        for (var resultLine : lineByTaxId.values()) {
                            boolean exists = listInvoice.stream()
                                    .anyMatch(x -> Objects.equals(x.getInvoiceNumber(), resultLine.getInvoiceNumber())
                                            && Objects.equals(x.getVendorId(), resultLine.getVendorId())
                                            && Objects.equals(x.getTaxId(), resultLine.getTaxId())
                                            && Objects.equals(x.getTransHeaderId(), resultLine.getTransHeaderId()));

                            if (!exists) {
                                listInvoice.add(resultLine);
                            }
                        }
                    }
                }
            }

            if (listDocumentReport.isEmpty()) {
                ListOfInvoiceDocumentsReportDTO resultLine = new ListOfInvoiceDocumentsReportDTO();
                resultLine.setTaxCategoryId(taxCategory);
                listInvoice.add(resultLine);
            } else {
                listInvoice.sort(
                        Comparator.comparing(
                                ListOfInvoiceDocumentsReportDTO::getInvoiceDate,
                                Comparator.nullsLast(Instant::compareTo)
                        )
                );
            }

            level = 0;
            for (var resultLine : listInvoice) {
                level++;
                resultLine.setLevel(level);
            }

            ListOfInvoiceDocumentsReportDTO resultLine = new ListOfInvoiceDocumentsReportDTO();
            resultLine.setLevel(0);
            resultLine.setRevenueNonTax(sumRevenueAmount);
            resultLine.setGtgtHaveDeducted(sumGTGTAmount);
            resultLine.setTotalAmount(sumRevenueAmount.add(sumGTGTAmount));
            resultLine.setTaxCategoryId(taxCategory);

            listInvoice.add(resultLine);
            result.addAll(listInvoice);
        }

        ListOfInvoiceDocumentsReportDTO totalLine = new ListOfInvoiceDocumentsReportDTO();
        totalLine.setLevel(-1);
        totalLine.setRevenueNonTax(totalRevenueAll);
        totalLine.setGtgtHaveDeducted(totalGTGTAll);
        totalLine.setTotalAmount(totalRevenueAll.add(totalGTGTAll));
        result.add(totalLine);

        return result;
    }
    private Boolean isTax(Map<Long, List<TaxCoaDTO>> listTaxCoasMap, Long taxId, Long accountId) {
        List<Long> accountPurchases =
                listTaxCoasMap.containsKey(taxId) ?
                        listTaxCoasMap.get(taxId)
                                .stream()
                                .map(TaxCoaDTO::getPurchaseAccountId).toList()
                        : new ArrayList<>();
        return !accountPurchases.isEmpty() && accountPurchases.contains(accountId);
    }

    public List<ApTrialBalanceDetailReportDTO> trialBalanceReport(Long cid, String uid, String vendorIds, Long vendorIdSelected, String accountIds, String offsetAccountIds, String search, Instant fromDate, Instant toDate) {
        // search: lọc theo description HOẶC invoiceNumber (chứa chuỗi, không phân biệt hoa/thường).
        // Rỗng/null -> không lọc theo search (giữ hành vi cũ). Mirror accountsPayablePaymentsReportVer3
        // (search ở đó khớp documentNumber/description; ở đây khớp description/invoiceNumber theo yêu
        // cầu lọc "diễn giải và số hoá đơn").
        String searchLower = (search == null || search.isBlank()) ? null : search.trim().toLowerCase();
        var response = new ArrayList<ApTrialBalanceDetailReportDTO>();
        Instant toDateFilter = DateTimeUtils.getLastDayOfMonth(toDate);
        var listVendorIds = new ArrayList<Long>();
        var listVendorIdsTemp = new HashSet<Long>();
        var listAccountIds = new ArrayList<Long>();
        var listAccountIdsTemp = new HashSet<Long>();
        // Danh sách tài khoản đối ứng dùng để lọc: chỉ giữ lại các dòng chứng từ có tài khoản đối
        // ứng (offsetAccountId, xem line.setOffsetAccountId ở dưới) nằm trong list này. Rỗng/không
        // truyền -> không lọc theo tài khoản đối ứng (giữ hành vi cũ). Mirror
        // accountsPayablePaymentsReportVer3.
        var listOffsetAccountIds = new HashSet<Long>();
        if (offsetAccountIds != null && !offsetAccountIds.trim().isEmpty()) {
            for (String offsetAccount : offsetAccountIds.split(",")) {
                if (!offsetAccount.trim().isEmpty()) {
                    listOffsetAccountIds.add(Long.parseLong(offsetAccount.trim()));
                }
            }
        }
        var listPeriodIds = new ArrayList<Long>();
        var listBetweenPeriodIds = new ArrayList<Long>();
        var listBetweenFiscalYearIds = new ArrayList<Long>();
        var listVendor = erpMdModuleService.getAllVendorByCid(cid, uid);
        try {
            if (vendorIds != null && !vendorIds.isBlank()) {
                listVendorIds.addAll(
                        Arrays.stream(vendorIds.split(","))

                                .filter(s -> !s.isEmpty())
                                .map(Long::parseLong)
                                .toList()
                );
            }
        } catch (Exception e) {
            listVendorIds.clear();
        }

        /* fallback */
        if (listVendorIds.isEmpty() && listVendor != null && !listVendor.isEmpty()) {
            listVendorIds.addAll(
                    listVendor.stream()
                            .map(VendorDTO::getId)
                            .toList()
            );
        }

        var listAccount = erpMdModuleService
                .listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.vendor.v());

        try {
            if (accountIds != null && !accountIds.isBlank()) {
                listAccountIds.addAll(
                        Arrays.stream(accountIds.split(","))
                                .map(String::trim)
                                .filter(s -> !s.isEmpty())
                                .map(Long::parseLong)
                                .toList()
                );
            }
        } catch (Exception e) {
            listAccountIds.clear();
        }

        /* fallback */
        if (listAccountIds.isEmpty()) {
            listAccountIds.addAll(
                    listAccount.stream()
                            .map(ErpAccountDTO::getId)
                            .toList()
            );
        }
        var fromPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);

        var listBeforeFromPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, fromDate);

        //sort Date desc in array
        listBeforeFromPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        var betweenPeriodDTO = erpMdModuleService.getBetweenPeriod(cid, uid, fromDate, toDate);

        var toPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, toDate);

        var listBeforeToPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, toDate);
        var listAllPeriod = erpMdModuleService.getAllPeriodDTO(cid, uid);
        listAllPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());
        //sort Date desc in array
        listBeforeToPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());
        Map<Long, PeriodDTO> listBeforeFromPeriodMap = listAllPeriod.stream().collect(Collectors.toMap(PeriodDTO::getId, Function.identity()));

        for (var periodBeforeTo : listBeforeToPeriod) {
            listPeriodIds.add(periodBeforeTo.getId());
        }

        if (fromPeriodDTO.getId() != null) {
            listBetweenPeriodIds.add(fromPeriodDTO.getId());
            listBetweenFiscalYearIds.add(fromPeriodDTO.getFiscalYearId());
        }

        for (var periodBetween : betweenPeriodDTO) {
            listBetweenPeriodIds.add(periodBetween.getId());
            listBetweenFiscalYearIds.add(periodBetween.getFiscalYearId());
        }
        if (toPeriodDTO.getId() != null) {
            listBetweenPeriodIds.add(toPeriodDTO.getId());
            listBetweenFiscalYearIds.add(toPeriodDTO.getFiscalYearId());
        }

        var listAccVenHistoryBefore = accountVendorHistoryRepo.listTrialBalance(cid, listPeriodIds, listAccountIds, listVendorIds);

        if (vendorIdSelected.compareTo(0L) != 0) {
            listVendorIdsTemp.add(vendorIdSelected);
        } else if (!listAccVenHistoryBefore.isEmpty()) {
            listVendorIdsTemp.addAll(listAccVenHistoryBefore.stream().map(AccountVendorHistory::getVendorId).toList());
        } else if (!listVendorIds.isEmpty() && listVendorIds.getFirst() != 0) {
            listVendorIdsTemp.addAll(listVendorIds);
        } else {
            listVendorIdsTemp.addAll(listVendor.stream().map(VendorDTO::getId).toList());
        }

        if (!listAccVenHistoryBefore.isEmpty()) {
            listAccountIdsTemp.addAll(listAccVenHistoryBefore.stream().map(AccountVendorHistory::getAccountId).toList());
        } else {
            listAccountIdsTemp.addAll(listAccountIds);
        }

        var listReport = offsettingItemRepo.getListReport(cid, listVendorIdsTemp, listAccountIdsTemp, fromDate, toDateFilter);
        List<Instant> docDates = listReport.stream().map(OffSettingItemReportAp::getDocumentDate).distinct().sorted().toList();
        Set<Long> referenceItemIds = new HashSet<>();

        for (OffSettingItemReportAp offSettingItemReportAp : listReport) {
            referenceItemIds.add(offSettingItemReportAp.getReferenceCreditId());
            referenceItemIds.add(offSettingItemReportAp.getReferenceDebitId());
        }

        List<ApTransDetails> apTransDetails = apTransDetailsRepo.getByReport(cid, listAccountIds, docDates);
        Map<Long, ApTransDetails> apTransDetailsMap = apTransDetails.stream().collect(Collectors.toMap(ApTransDetails::getId, Function.identity()));

        List<GlTransDetails> glTransDetailsList = glTransDetailsRepo.findAllByCompanyIdAndStatusAndReferenceItemIdInOrIdIn(cid, Constants.ENTITY_ACTIVE, referenceItemIds, referenceItemIds);

        Map<Long, GlTransDetails> glTransDetailsMap = glTransDetailsList.stream().collect(Collectors.toMap(GlTransDetails::getId, Function.identity()));

        // Map số tiền CÓ DẤU của dòng AP nguồn (documentNumber|accountId|recordType -> localAmount),
        // dùng để biết chứng từ có bị "hạch toán âm" hay không — mirror accountsPayablePaymentsReportVer3,
        // xem resolveApOrGlSignedAmount()/signedApAmount().
        Map<String, BigDecimal> apSignedAmountMap = apTransDetailsRepo.getSignedAmountsByReport(cid, listAccountIds, docDates)
                .stream()
                .collect(Collectors.toMap(ApSignedAmountDTO::key, ApSignedAmountDTO::getLocalAmount, (a, b) -> a));

        // referenceCreditId/referenceDebitId của OffsettingAccountItem có thể là referenceItemId (bút
        // toán GL thuần, không có dòng ApTransDetails khớp) thay vì trực tiếp id của GlTransDetails —
        // cần map này để resolveApOrGlSignedAmount() tra được cả 2 trường hợp, xem GlSignedAmountResolver.
        Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType =
                GlSignedAmountResolver.buildRefItemIdRecordTypeMap(glTransDetailsList);

        Map<Long, List<OffSettingItemReportAp>> listReportGroupAccountId = listReport.stream().collect(Collectors.groupingBy(OffSettingItemReportAp::getAccountId));

        Map<String, AccountVendorHistory> lineFromAccountVendorMap = accountVendorHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdAndVendorIdInAndStatus(
                        cid,
                        new ArrayList<>(listAccountIdsTemp),
                        fromPeriodDTO.getId(),
                        new ArrayList<>(listVendorIdsTemp), Constants.ENTITY_ACTIVE)
                .stream()
                .collect(
                        Collectors.toMap(item -> ConstantsAccounting.genKeyAccount(item.getAccountId(), item.getVendorId()),
                                Function.identity())
                );

        Map<String, List<AccountVendorHistory>> lineFromAccountVendorOthersMap = accountVendorHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdInAndVendorIdInAndStatus(
                        cid,
                        new ArrayList<>(listAccountIdsTemp),
                        listBeforeFromPeriod.stream().map(PeriodDTO::getId).collect(Collectors.toList()),
                        new ArrayList<>(listVendorIdsTemp), Constants.ENTITY_ACTIVE)
                .stream()
                .collect(
                        Collectors.groupingBy(item -> ConstantsAccounting.genKeyAccount(item.getAccountId(), item.getVendorId()))
                );

        for (var vendorLine : listVendorIdsTemp) {
            List<ApTrialBalanceDetailReportDTO> result = new ArrayList<>();
            BigDecimal openDebit = BigDecimal.ZERO;
            BigDecimal openCredit = BigDecimal.ZERO;
            for (var accountLine : listAccountIdsTemp) {
                var key = ConstantsAccounting.genKeyAccount(accountLine, vendorLine);
                AccountVendorHistory history = null;
                // Cộng dồn NET (debit + credit) rồi mới phân loại dấu — mirror
                // accountsPayablePaymentsReportVer3 (xem sumOpenDebitAmount/sumOpenCreditAmount).
                // Trước đây openDebitBalance/openCreditBalance được cộng RIÊNG BIỆT vào openDebit/
                // openCredit; nếu 1 trong 2 field mang dấu âm (chứng từ "hạch toán âm" đã đóng vào
                // lịch sử kỳ trước) thì openCredit/openDebit bị âm theo, khiến endBalance tính sai
                // (double-count) ở phía dưới.
                BigDecimal sumAmount = BigDecimal.ZERO;
                if (lineFromAccountVendorMap.containsKey(key)) {
                    history = lineFromAccountVendorMap.get(key);
                    if (!history.isNew()) {
                        sumAmount = history.getOpenDebitBalance().add(history.getOpenCreditBalance());
                    }
                } else if (lineFromAccountVendorOthersMap.containsKey(key)) {
                    var histories = lineFromAccountVendorOthersMap.get(key);
                    if (histories != null && !histories.isEmpty()) {

                        histories.sort(Comparator.comparing(
                                h -> listBeforeFromPeriodMap.get(h.getPeriodId()).getStartDate()
                        ));
                        history = histories.getLast();
                        if (!history.isNew()) {
                            sumAmount = history.getEndBalance();
                        }
                    }
                }
                if (sumAmount.signum() < 0) {
                    openCredit = openCredit.add(sumAmount.abs());
                } else if (sumAmount.signum() > 0) {
                    openDebit = openDebit.add(sumAmount);
                }
            }
            ApTrialBalanceDetailReportDTO openLine = new ApTrialBalanceDetailReportDTO();
            openLine.setVendorId(vendorLine);
            openLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.OPEN_BALANCE.v());
            openLine.setDebitAmount(openDebit);
            openLine.setCreditAmount(openCredit);
            result.add(openLine);
            BigDecimal sumDebitAmount = BigDecimal.ZERO;
            BigDecimal sumCreditAmount = BigDecimal.ZERO;
            for (var accountLine : listAccountIdsTemp) {
                List<OffSettingItemReportAp> offSettingItemReportAps = listReportGroupAccountId.get(accountLine);
                if (offSettingItemReportAps == null) continue;

                for (OffSettingItemReportAp ap : offSettingItemReportAps) {

                    if (!vendorLine.equals(ap.getVendorId())) continue;

                    Long idTransApDebit = glTransDetailsMap.containsKey(ap.getReferenceDebitId())
                            ? glTransDetailsMap.get(ap.getReferenceDebitId()).getReferenceItemId()
                            : null;
                    Long vendorDebit = idTransApDebit != null && apTransDetailsMap.containsKey(idTransApDebit)
                            ? apTransDetailsMap.get(idTransApDebit).getVendorId()
                            : null;

                    Long idTransApCredit = glTransDetailsMap.containsKey(ap.getReferenceCreditId())
                            ? glTransDetailsMap.get(ap.getReferenceCreditId()).getReferenceItemId()
                            : null;
                    Long vendorCredit = idTransApCredit != null && apTransDetailsMap.containsKey(idTransApCredit)
                            ? apTransDetailsMap.get(idTransApCredit).getVendorId()
                            : null;

                    if (!isReportTrialBalance(ap, accountLine, vendorDebit, vendorCredit)) continue;
                    Long debitAcct = ap.getDebitAcct();
                    Long creditAcct = ap.getCreditAcct();

                    // Lọc theo tài khoản đối ứng (nếu có truyền listOffsetAccountIds) — xác định trước
                    // tài khoản đối ứng theo ĐÚNG logic gán offsetAccountId ở vòng lặp build dòng chi
                    // tiết phía dưới, để "Số phát sinh" (sumDebitAmount/sumCreditAmount) khớp với các
                    // dòng chi tiết thực sự hiển thị sau khi lọc.
                    if (!listOffsetAccountIds.isEmpty()) {
                        Long offsetAccountId = null;
                        if (!debitAcct.equals(creditAcct)) {
                            if (creditAcct.equals(accountLine)) {
                                offsetAccountId = debitAcct;
                            } else if (debitAcct.equals(accountLine)) {
                                offsetAccountId = creditAcct;
                            }
                        } else if (vendorCredit != null && creditAcct.equals(accountLine) && vendorCredit.equals(ap.getVendorId())) {
                            offsetAccountId = creditAcct;
                        } else if (vendorDebit != null && debitAcct.equals(accountLine) && vendorDebit.equals(ap.getVendorId())) {
                            offsetAccountId = debitAcct;
                        }
                        if (!listOffsetAccountIds.contains(offsetAccountId)) continue;
                    }

                    // Lọc theo search (nếu có truyền) — khớp description HOẶC invoiceNumber, không phân
                    // biệt hoa/thường. Description dùng ĐÚNG logic fallback qua glDesc như ở vòng lặp
                    // build dòng chi tiết phía dưới, để "Số phát sinh" (sumDebitAmount/sumCreditAmount)
                    // khớp với các dòng chi tiết thực sự hiển thị sau khi lọc.
                    if (searchLower != null) {
                        GlTransDetails glDescCheck = glTransDetailsMap.getOrDefault(
                                debitAcct.equals(accountLine) ? ap.getReferenceCreditId() : ap.getReferenceDebitId(),
                                new GlTransDetails());
                        String descriptionCheck = glDescCheck.getDescription() == null ? ap.getDescription() : glDescCheck.getDescription();
                        boolean matchDescription = descriptionCheck != null && descriptionCheck.toLowerCase().contains(searchLower);
                        boolean matchInvoiceNumber = ap.getInvoiceNumber() != null && ap.getInvoiceNumber().toLowerCase().contains(searchLower);
                        if (!matchDescription && !matchInvoiceNumber) continue;
                    }

                    // Cộng dồn magnitude CÓ DẤU thật (không phải luôn cộng abs() như trước) — chứng từ
                    // "hạch toán âm" phải TRỪ khỏi sumCreditAmount/sumDebitAmount, nếu không endBalance
                    // (openDebit - openCredit + sumDebitAmount - sumCreditAmount) sẽ lệch khỏi số dư
                    // thực tế trên sổ chi tiết. Xem signedApAmount().
                    if (!debitAcct.equals(creditAcct)) {
                        if (creditAcct.equals(accountLine)) {
                            sumCreditAmount = sumCreditAmount.add(signedApAmount(apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ap.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_CREDIT,
                                    ap.getReferenceCreditId(), ap.getLocalAmount()));
                        } else if (debitAcct.equals(accountLine)) {
                            sumDebitAmount = sumDebitAmount.add(signedApAmount(apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ap.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_DEBIT,
                                    ap.getReferenceDebitId(), ap.getLocalAmount()));
                        }
                    } else {
                        // Chỉ được cộng vế THUỘC VỀ vendorLine hiện tại (else-if loại trừ lẫn nhau) —
                        // trước đây khi vendorCredit khớp thì cộng LUÔN CẢ debit theo referenceDebitId dù
                        // vendorDebit có thể là vendor KHÁC (double-count vào vendor sai), đồng thời case
                        // chỉ vendorDebit khớp (không có vendorCredit) bị bỏ sót hoàn toàn — mirror
                        // AccountVendorHistoryService.listTrialBalanceV2/accountsPayablePaymentsReportVer3.
                        if (vendorCredit != null && ap.getCreditAcct().equals(accountLine) && vendorCredit.equals(ap.getVendorId())) {
                            sumCreditAmount = sumCreditAmount.add(signedApAmount(apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ap.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_CREDIT,
                                    ap.getReferenceCreditId(), ap.getLocalAmount()));
                        } else if (vendorDebit != null && ap.getDebitAcct().equals(accountLine) && vendorDebit.equals(ap.getVendorId())) {
                            sumDebitAmount = sumDebitAmount.add(signedApAmount(apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ap.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_DEBIT,
                                    ap.getReferenceDebitId(), ap.getLocalAmount()));
                        }
                    }
                }
            }

            // Số dư cuối kỳ đi lũy kế theo TỪNG dòng chứng từ hiển thị bên dưới (bắt đầu từ số dư đầu
            // kỳ đã chuẩn hoá ở trên), thay vì dùng công thức openDebit - openCredit + sumDebitAmount -
            // sumCreditAmount — mirror accountsPayablePaymentsReportVer3 (sumDebitTopLine/
            // sumCreditTopLine). Công thức cộng dồn riêng chỉ đúng khi mọi chứng từ đều đúng bên Nợ/Có
            // gốc; với chứng từ "hạch toán âm" (dấu bị đảo), sumDebitAmount/sumCreditAmount đã mang dấu
            // thật nên trừ/cộng lại lần nữa vào openDebit/openCredit sẽ cộng dội — xem thảo luận thực tế
            // tại PKT-202607-00040 (đối chiếu với accounts-payable-payments-ver2 luôn khớp).
            BigDecimal runningBalance = openDebit.subtract(openCredit);
            for (var accountLine : listAccountIdsTemp) {
                List<OffSettingItemReportAp> offSettingItemReportAps =
                        listReportGroupAccountId.get(accountLine);
                if (offSettingItemReportAps == null) continue;
                for (OffSettingItemReportAp ap : offSettingItemReportAps) {
                    if (!vendorLine.equals(ap.getVendorId())) continue;
                    Long idTransApDebit = glTransDetailsMap.containsKey(ap.getReferenceDebitId()) ? glTransDetailsMap.get(ap.getReferenceDebitId()).getReferenceItemId() : null;
                    Long vendorDebit = idTransApDebit != null && apTransDetailsMap.containsKey(idTransApDebit) ? apTransDetailsMap.get(idTransApDebit).getVendorId() : null;
                    Long idTransApCredit = glTransDetailsMap.containsKey(ap.getReferenceCreditId()) ? glTransDetailsMap.get(ap.getReferenceCreditId()).getReferenceItemId() : null;
                    Long vendorCredit = idTransApCredit != null && apTransDetailsMap.containsKey(idTransApCredit) ? apTransDetailsMap.get(idTransApCredit).getVendorId() : null;
                    if (!isReportTrialBalance(ap, accountLine, vendorDebit, vendorCredit)) continue;

                    // Lọc theo tài khoản đối ứng (nếu có truyền listOffsetAccountIds) — xem giải thích
                    // ở vòng lặp tính sumDebitAmount/sumCreditAmount phía trên.
                    if (!listOffsetAccountIds.isEmpty()) {
                        Long debitAcctCheck = ap.getDebitAcct();
                        Long creditAcctCheck = ap.getCreditAcct();
                        Long offsetAccountId = null;
                        if (!debitAcctCheck.equals(creditAcctCheck)) {
                            if (creditAcctCheck.equals(accountLine)) {
                                offsetAccountId = debitAcctCheck;
                            } else if (debitAcctCheck.equals(accountLine)) {
                                offsetAccountId = creditAcctCheck;
                            }
                        } else if (vendorCredit != null && creditAcctCheck.equals(accountLine) && vendorCredit.equals(ap.getVendorId())) {
                            offsetAccountId = creditAcctCheck;
                        } else if (vendorDebit != null && debitAcctCheck.equals(accountLine) && vendorDebit.equals(ap.getVendorId())) {
                            offsetAccountId = debitAcctCheck;
                        }
                        if (!listOffsetAccountIds.contains(offsetAccountId)) continue;
                    }

                    ApTrialBalanceDetailReportDTO line = new ApTrialBalanceDetailReportDTO();
                    line.setVendorId(vendorLine);
                    line.setAccountId(accountLine);
                    line.setPostingDate(ap.getPostingDate());
                    line.setDocumentNumber(ap.getDocumentNumber());
                    line.setInvoiceNumber(ap.getInvoiceNumber());
                    line.setTransHeaderId(ap.getTransHeaderId());
                    line.setApDocType(ap.getApDocType());
                    Long debitAcct = ap.getDebitAcct();
                    Long creditAcct = ap.getCreditAcct();
                    BigDecimal localAmount = ap.getLocalAmount();
                    GlTransDetails glDesc = glTransDetailsMap.getOrDefault(ap.getDebitAcct().equals(accountLine) ? ap.getReferenceCreditId() : ap.getReferenceDebitId(), new GlTransDetails());
                    if (glDesc.getDescription() == null) {
                        line.setDescription(ap.getDescription());
                    } else {
                        line.setDescription(glDesc.getDescription());
                    }

                    // Lọc theo search (nếu có truyền) — khớp description HOẶC invoiceNumber, không
                    // phân biệt hoa/thường. Cùng cơ chế continue như filter tài khoản đối ứng ở trên
                    // (loại hẳn khỏi result và khỏi running balance).
                    if (searchLower != null) {
                        boolean matchDescription = line.getDescription() != null && line.getDescription().toLowerCase().contains(searchLower);
                        boolean matchInvoiceNumber = line.getInvoiceNumber() != null && line.getInvoiceNumber().toLowerCase().contains(searchLower);
                        if (!matchDescription && !matchInvoiceNumber) continue;
                    }
                    // Hiển thị dấu THẬT của chứng từ (âm nếu "hạch toán âm") thay vì luôn hiện dương
                    // như trước — mirror convention của báo cáo sổ chi tiết tài khoản
                    // (ReportDetailAccountService): Nợ/Có bình thường đều dương, hạch toán âm thì cả 2
                    // vế cùng âm.
                    if (!debitAcct.equals(creditAcct)) {
                        if (creditAcct.equals(accountLine)) {
                            line.setOffsetAccountId(debitAcct);
                            line.setCreditAmount(signedApAmount(apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ap.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_CREDIT,
                                    ap.getReferenceCreditId(), localAmount));
                        } else if (debitAcct.equals(accountLine)) {
                            line.setOffsetAccountId(creditAcct);
                            line.setDebitAmount(signedApAmount(apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ap.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_DEBIT,
                                    ap.getReferenceDebitId(), localAmount));
                        }
                    } else {
                        // Cùng bug/fix như khối tính sumDebitAmount/sumCreditAmount phía trên: chỉ set vế
                        // THUỘC VỀ vendorLine hiện tại, else-if loại trừ lẫn nhau — trước đây khi vendorCredit
                        // khớp thì set LUÔN CẢ debitAmount theo referenceDebitId dù vendor của vế Nợ có thể
                        // khác, khiến 1 dòng chứng từ hiện cả 2 cột Nợ/Có dù chỉ 1 vế thuộc vendor này.
                        if (vendorCredit != null && ap.getCreditAcct().equals(accountLine) && vendorCredit.equals(ap.getVendorId())) {
                            line.setOffsetAccountId(ap.getCreditAcct());
                            line.setCreditAmount(signedApAmount(apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ap.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_CREDIT,
                                    ap.getReferenceCreditId(), ap.getLocalAmount()));
                        } else if (vendorDebit != null && ap.getDebitAcct().equals(accountLine) && vendorDebit.equals(ap.getVendorId())) {
                            line.setOffsetAccountId(ap.getDebitAcct());
                            line.setDebitAmount(signedApAmount(apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ap.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_DEBIT,
                                    ap.getReferenceDebitId(), ap.getLocalAmount()));
                        }
                    }
                    result.add(line);
                    // debitAmount/creditAmount mặc định ZERO nên chỉ vế thực sự được set (Nợ hoặc Có)
                    // mới đóng góp vào số dư lũy kế — cùng công thức với balance ở
                    // accountsPayablePaymentsReportVer3.
                    runningBalance = runningBalance.add(line.getDebitAmount()).subtract(line.getCreditAmount());
                }
            }
            ApTrialBalanceDetailReportDTO ariseLine = new ApTrialBalanceDetailReportDTO();
            ariseLine.setVendorId(vendorLine);
            ariseLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v());
            ariseLine.setDebitAmount(sumDebitAmount);
            ariseLine.setCreditAmount(sumCreditAmount);
            result.add(ariseLine);
            BigDecimal endBalance = runningBalance;
            ApTrialBalanceDetailReportDTO endLine = new ApTrialBalanceDetailReportDTO();
            endLine.setVendorId(vendorLine);
            endLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v());

            if (endBalance.compareTo(BigDecimal.ZERO) >= 0) {
                endLine.setDebitAmount(endBalance);
            } else {
                endLine.setCreditAmount(endBalance.abs());
            }
            result.add(endLine);
            result.forEach(r -> {
                if (r.getDocumentNumber() == null) r.setDocumentNumber("");
                if (r.getDescription() == null) r.setDescription("");
            });

            response.addAll(result);
        }

        return response;
    }

    private Boolean isReportTrialBalance(OffSettingItemReportAp item, Long accountLine, Long vendorDebit, Long vendorCredit) {
        Long debitAcc = item.getDebitAcct();
        Long creditAcc = item.getCreditAcct();
        if (!debitAcc.equals(creditAcc)) {
            return debitAcc.equals(accountLine) || creditAcc.equals(accountLine);
        }
        if (debitAcc.equals(accountLine)) {
            // Cùng account: chỉ coi là "cấn trừ công nợ" hợp lệ khi 2 vế thuộc 2 vendor KHÁC NHAU —
            // nếu vendorDebit == vendorCredit (cùng 1 vendor) thì đây không phải cấn trừ chéo vendor,
            // tránh double-count debit=credit cùng giá trị cho cùng 1 vendor. Mirror
            // AccountVendorHistoryService#isReportTrialBalance (đã fix cùng bug).
            if (vendorDebit != null && vendorCredit != null) {
                return !vendorDebit.equals(vendorCredit);
            }
            if (vendorCredit != null || vendorDebit != null) {
                return true;
            }
        }
        return false;
    }

    public List<ApTrialBalanceDetailReportDTO> trialBalanceDetailReport(Long cid, String uid, String vendorIds, Long vendorIdSlected, String accountIds, Instant fromDate, Instant toDate) {

        var result = new ArrayList<ApTrialBalanceDetailReportDTO>();

        Instant toDateFilter = toDate;

        var listVendorIds = new ArrayList<Long>();
        var listVendorIdsTemp = new HashSet<Long>();
        var listAccountIds = new ArrayList<Long>();
        var listAccountIdsTemp = new HashSet<Long>();
        var listPeriodIds = new ArrayList<Long>();
        var listBetweenPeriodIds = new ArrayList<Long>();
        var listBetweenFiscalYearIds = new ArrayList<Long>();

//        if (toDate != null) {
//            toDate = toDate.plus(1, ChronoUnit.DAYS);
//        }

        for (String customer : vendorIds.split(",")) {
            listVendorIds.add(Long.parseLong(customer));
        }

        for (String account : accountIds.split(",")) {
            listAccountIds.add(Long.parseLong(account));
        }

        var fromPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);
        var listBeforeFromPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, fromDate);
        //sort Date desc in array
        listBeforeFromPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());
        var betweenPeriodDTO = erpMdModuleService.getBetweenPeriod(cid, uid, fromDate, toDate);
        var toPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, toDate);
        var listBeforeToPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, toDate);

        //sort Date desc in array
        listBeforeToPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        for (var periodBeforeTo : listBeforeToPeriod) {
            listPeriodIds.add(periodBeforeTo.getId());
        }

        if (fromPeriodDTO.getId() != null) {
            listBetweenPeriodIds.add(fromPeriodDTO.getId());
            listBetweenFiscalYearIds.add(fromPeriodDTO.getFiscalYearId());
        }
        for (var periodBetween : betweenPeriodDTO) {
            listBetweenPeriodIds.add(periodBetween.getId());
            listBetweenFiscalYearIds.add(periodBetween.getFiscalYearId());
        }
        if (toPeriodDTO.getId() != null) {
            listBetweenPeriodIds.add(toPeriodDTO.getId());
            listBetweenFiscalYearIds.add(toPeriodDTO.getFiscalYearId());
        }

        var listAccVenHistoryBefore = accountVendorHistoryRepo.listTrialBalance(cid, listPeriodIds, listAccountIds, listVendorIds);

        var listVendor = erpMdModuleService.listVendor(cid, uid);

        if (vendorIdSlected.compareTo(0L) != 0) {
            listVendorIdsTemp.add(vendorIdSlected);
        } else if (listAccVenHistoryBefore.size() > 0) {
            listVendorIdsTemp.addAll(listAccVenHistoryBefore.stream().map(AccountVendorHistory::getVendorId).collect(Collectors.toList()));
        } else if (listVendorIds.size() > 0 && listVendorIds.get(0) != 0) {
            listVendorIdsTemp.addAll(listVendorIds);
        } else {
            listVendorIdsTemp.addAll(listVendor.stream().map(VendorDTO::getId).collect(Collectors.toList()));
        }

        if (listAccVenHistoryBefore.size() > 0) {
            listAccountIdsTemp.addAll(listAccVenHistoryBefore.stream().map(AccountVendorHistory::getAccountId).collect(Collectors.toList()));
        } else {
            listAccountIdsTemp.addAll(listAccountIds);
        }

        var listApDocument = repo.listByApHeaderReport(cid, listVendorIdsTemp, listBetweenFiscalYearIds, fromDate, toDateFilter);

        listApDocument = listApDocument.stream().collect(
                Collectors.collectingAndThen(
                        Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(ApTransHeader::getDocumentNumber))), ArrayList::new)
        );

        if (listAccountIdsTemp.size() == 0) {
            listAccountIdsTemp.addAll(listAccountIds);
        }

        List<ApTransDetails> listApDocumentDetails = apTransDetailsRepo.findAllByCompanyIdAndVendorIdInAndAccountIdInAndStatus(
                cid,
                listVendorIdsTemp,
                listAccountIdsTemp,
                Constants.ENTITY_ACTIVE
        );

//        for (var customerLine : listCustomerIdsTemp) {
        for (var accountLine : listAccountIdsTemp) {
            ApTrialBalanceDetailReportDTO resultLine = new ApTrialBalanceDetailReportDTO();
            var resultTemp = new ArrayList<ApTrialBalanceDetailReportDTO>();

            var sumDebitAmount = BigDecimal.ZERO;
            var sumCreditAmount = BigDecimal.ZERO;
            var sumOpenDebitAmount = BigDecimal.ZERO;
            var sumOpenCreditAmount = BigDecimal.ZERO;
            var sumCloseDebitAmount = BigDecimal.ZERO;
            var sumCloseCreditAmount = BigDecimal.ZERO;

            for (var vendorLine : listVendorIdsTemp) {
                for (var beforeFromPeriod : listBeforeFromPeriod) {
                    if (fromPeriodDTO.getId() == null || fromPeriodDTO.getId().compareTo(beforeFromPeriod.getId()) != 0) {
                        var lineFromAccountVendorHistory = accountVendorHistoryRepo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, accountLine, beforeFromPeriod.getId(), vendorLine, Constants.ENTITY_ACTIVE).orElse(null);
                        if (lineFromAccountVendorHistory != null) {
                            if (lineFromAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                                sumOpenDebitAmount = sumOpenDebitAmount.add(lineFromAccountVendorHistory.getEndBalance());
                            } else if (lineFromAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                                sumOpenCreditAmount = sumOpenCreditAmount.add(lineFromAccountVendorHistory.getEndBalance());
                            }
                            break;
                        }
                    }
                }
                for (var beforeToPeriod : listBeforeToPeriod) {
                    var lineToAccountVendorHistory = accountVendorHistoryRepo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, accountLine, beforeToPeriod.getId(), vendorLine, Constants.ENTITY_ACTIVE).orElse(null);
                    if (lineToAccountVendorHistory != null) {
                        if (lineToAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                            sumCloseDebitAmount = sumCloseDebitAmount.add(lineToAccountVendorHistory.getEndBalance());
                        } else if (lineToAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                            sumCloseCreditAmount = sumCloseCreditAmount.add(lineToAccountVendorHistory.getEndBalance());
                        }
                        break;
                    }
                }
            }

            //Set So du dau thang
            resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.OPEN_BALANCE.v());
            resultLine.setDebitAmount(sumOpenDebitAmount);
            resultLine.setCreditAmount(sumOpenCreditAmount);
            resultLine.setAccountId(accountLine);
            resultTemp.add(resultLine);

            //Set So chung tu phat sinh
            listApDocument.sort(Comparator.comparing(ApTransHeader::getPostingDate));
            List<ApTransDetails> apDocumentDetail = listApDocumentDetails.stream().filter(x -> x.getAccountId().compareTo(accountLine) == 0).collect(Collectors.toList());

            Set<String> documentNumbers = listApDocument
                    .stream()
                    .map(ApTransHeader::getDocumentNumber)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            List<GlTransHeader> glTransHeaders = glTransHeaderRepo.findAllByCompanyIdAndDocumentNumberInAndStatus(cid, documentNumbers, Constants.ENTITY_ACTIVE);
            Map<String, List<GlTransHeader>> glTransHeadersMap = glTransHeaders.stream().collect(Collectors.groupingBy(GlTransHeader::getDocumentNumber));

            for (var apDocument : listApDocument) {
                var glDocument = glTransHeadersMap.containsKey(apDocument.getDocumentNumber())
                        ? glTransHeadersMap.get(apDocument.getDocumentNumber()).stream().findFirst().get()
                        : null;
                if (glDocument != null) {
                    var offsetDocument = offsettingHeaderRepo.findByCompanyIdAndTransHeaderIdAndStatusAndOffsetStatus(cid, glDocument.getId(), Constants.ENTITY_ACTIVE, Constants.ENTITY_ACTIVE).orElse(null);
                    if (offsetDocument != null) {
                        List<OffsettingAccountItem> listOffsetDebitDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(
                                cid,
                                offsetDocument.getId(),
                                apDocumentDetail.stream().map(ApTransDetails::getId).collect(Collectors.toList()),
                                Constants.ENTITY_ACTIVE
                        );
                        List<OffsettingAccountItem> listOffsetCreditDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(
                                cid,
                                offsetDocument.getId(),
                                apDocumentDetail.stream().map(ApTransDetails::getId).collect(Collectors.toList()),
                                Constants.ENTITY_ACTIVE
                        );

                        //Get another offset document
                        if (listOffsetDebitDocumentDetails.size() == 0 && listOffsetCreditDocumentDetails.size() == 0) {
                            var arDocument = arTransHeaderRepo.findByCompanyIdAndDocumentNumberAndStatus(
                                    cid,
                                    apDocument.getDocumentNumber(),
                                    Constants.ENTITY_ACTIVE
                            ).orElse(null);

                            if (arDocument != null) {
                                var arDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(
                                        cid,
                                        arDocument.getId(),
                                        Constants.ENTITY_ACTIVE
                                );

                                List<ArTransDetails> arAccountDetails = arDetails.stream().filter(x -> x.getAccountId().compareTo(accountLine) == 0).collect(Collectors.toList());

                                listOffsetDebitDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(
                                        cid,
                                        offsetDocument.getId(),
                                        arAccountDetails.stream().map(ArTransDetails::getId).collect(Collectors.toList()),
                                        Constants.ENTITY_ACTIVE
                                );

                                listOffsetCreditDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(
                                        cid,
                                        offsetDocument.getId(),
                                        arAccountDetails.stream().map(ArTransDetails::getId).collect(Collectors.toList()),
                                        Constants.ENTITY_ACTIVE
                                );
                            }

                            if (listOffsetDebitDocumentDetails.size() == 0 && listOffsetCreditDocumentDetails.size() == 0) {
                                var apDocumentOther = repo.findAllByCompanyIdAndDocumentNumberAndStatus(
                                        cid,
                                        apDocument.getDocumentNumber(),
                                        Constants.ENTITY_ACTIVE
                                ).stream().findFirst().orElse(null);

                                if (apDocumentOther != null) {
                                    var apDetailsOther = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(
                                            cid,
                                            apDocumentOther.getId(),
                                            Constants.ENTITY_ACTIVE
                                    );

                                    List<ApTransDetails> apAccountDetails = apDetailsOther.stream().filter(x -> x.getAccountId().compareTo(accountLine) == 0).collect(Collectors.toList());

                                    listOffsetDebitDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(
                                            cid,
                                            offsetDocument.getId(),
                                            apAccountDetails.stream().map(ApTransDetails::getId).collect(Collectors.toList()),
                                            Constants.ENTITY_ACTIVE
                                    );

                                    listOffsetCreditDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(
                                            cid,
                                            offsetDocument.getId(),
                                            apAccountDetails.stream().map(ApTransDetails::getId).collect(Collectors.toList()),
                                            Constants.ENTITY_ACTIVE
                                    );
                                }
                            }
                        }

                        for (var offsetCreditDocumentDetail : listOffsetCreditDocumentDetails) {
                            var descriptionDetail = apDocumentDetail.stream().filter(x -> x.getId().compareTo(offsetCreditDocumentDetail.getReferenceCreditId()) == 0).findFirst().orElse(new ApTransDetails());
                            resultLine = new ApTrialBalanceDetailReportDTO();
                            resultLine.setDocumentNumber(apDocument.getDocumentNumber());
                            resultLine.setPostingDate(apDocument.getPostingDate());
                            resultLine.setDescription(descriptionDetail.getDescription());
                            sumCreditAmount = sumCreditAmount.add(offsetCreditDocumentDetail.getLocalAmount());
                            resultLine.setCreditAmount(offsetCreditDocumentDetail.getLocalAmount());
                            resultLine.setOffsetAccountId(offsetCreditDocumentDetail.getDebitAcct());
                            resultLine.setVendorId(apDocument.getVendorId());
                            resultLine.setAccountId(accountLine);
                            resultTemp.add(resultLine);
                        }
                        for (var offsetDebitDocumentDetail : listOffsetDebitDocumentDetails) {
                            var descriptionDetail = apDocumentDetail.stream().filter(x -> x.getId().compareTo(offsetDebitDocumentDetail.getReferenceDebitId()) == 0).findFirst().orElse(new ApTransDetails());
                            resultLine = new ApTrialBalanceDetailReportDTO();
                            resultLine.setDocumentNumber(apDocument.getDocumentNumber());
                            resultLine.setPostingDate(apDocument.getPostingDate());
                            resultLine.setDescription(descriptionDetail.getDescription());
                            sumDebitAmount = sumDebitAmount.add(offsetDebitDocumentDetail.getLocalAmount());
                            resultLine.setDebitAmount(offsetDebitDocumentDetail.getLocalAmount());
                            resultLine.setOffsetAccountId(offsetDebitDocumentDetail.getCreditAcct());
                            resultLine.setVendorId(apDocument.getVendorId());
                            resultLine.setAccountId(accountLine);
                            resultTemp.add(resultLine);
                        }
                    }
                }
            }

            //Set Tong so phat sinh
            resultLine = new ApTrialBalanceDetailReportDTO();
            resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v());
            resultLine.setDebitAmount(sumDebitAmount);
            resultLine.setCreditAmount(sumCreditAmount);
            resultLine.setAccountId(accountLine);
            resultTemp.add(resultLine);

            //Set So du cuoi thang
            resultLine = new ApTrialBalanceDetailReportDTO();
            resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v());
            resultLine.setDebitAmount(sumCloseDebitAmount);
            resultLine.setCreditAmount(sumCloseCreditAmount);
            resultLine.setAccountId(accountLine);
            resultTemp.add(resultLine);

            if (sumOpenDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumOpenCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    || sumDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    || sumCloseDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCloseCreditAmount.compareTo(BigDecimal.ZERO) != 0) {
                result.addAll(resultTemp);
            }
        }
//        }

//        result.sort(Comparator.comparing(ArTrialBalanceDetailReportDTO::getAccountId));
        return result;
    }

    public List<ApAccountsPayablePaymentsReportDTO> accountsPayablePaymentsReport(Long cid, String uid, String vendorIds, String accountIds, Instant fromDate, Instant toDate) {

        List<ApAccountsPayablePaymentsReportDTO> result = new ArrayList<>();

        Instant toDateFilter = toDate;

        var listVendorIds = new ArrayList<Long>();
        var listVendorIdsTemp = new HashSet<Long>();
        var listAccountIds = new ArrayList<Long>();
        var listAccountIdsTemp = new HashSet<Long>();
        var listPeriodIds = new ArrayList<Long>();
        var listBetweenPeriodIds = new ArrayList<Long>();
        var listBetweenFiscalYearIds = new ArrayList<Long>();

//        if (toDate != null) {
//            toDate = toDate.plus(1, ChronoUnit.DAYS);
//        }

        for (String vendor : vendorIds.split(",")) {
            listVendorIds.add(Long.parseLong(vendor));
        }

        for (String account : accountIds.split(",")) {
            listAccountIds.add(Long.parseLong(account));
        }

        var fromPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);

        var listBeforeFromPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, fromDate);

        //sort Date desc in array
        listBeforeFromPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        var betweenPeriodDTO = erpMdModuleService.getBetweenPeriod(cid, uid, fromDate, toDate);

        var toPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, toDate);

        var listBeforeToPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, toDate);

        //sort Date desc in array
        listBeforeToPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());


        listPeriodIds.addAll(listBeforeToPeriod.stream().map(PeriodDTO::getId).collect(Collectors.toList()));

        if (fromPeriodDTO.getId() != null) {
            listBetweenPeriodIds.add(fromPeriodDTO.getId());
            listBetweenFiscalYearIds.add(fromPeriodDTO.getFiscalYearId());
        }
        for (var periodBetween : betweenPeriodDTO) {
            listBetweenPeriodIds.add(periodBetween.getId());
            listBetweenFiscalYearIds.add(periodBetween.getFiscalYearId());
        }
        if (toPeriodDTO.getId() != null) {
            listBetweenPeriodIds.add(toPeriodDTO.getId());
            listBetweenFiscalYearIds.add(toPeriodDTO.getFiscalYearId());
        }

        var listAccCusHistoryBefore = accountVendorHistoryRepo.listTrialBalance(cid, listPeriodIds, listAccountIds, listVendorIds);

        var listVendor = erpMdModuleService.listVendor(cid, uid);

        if (listAccCusHistoryBefore.size() > 0) {
            listVendorIdsTemp.addAll(listAccCusHistoryBefore.stream().map(AccountVendorHistory::getVendorId).collect(Collectors.toList()));
        } else if (listVendorIds.size() > 0) {
            listVendorIdsTemp.addAll(listVendorIds);
        } else {
            listVendorIdsTemp.addAll(listVendor.stream().map(VendorDTO::getId).collect(Collectors.toList()));
        }

        if (listAccCusHistoryBefore.size() > 0) {
            listAccountIdsTemp.addAll(listAccCusHistoryBefore.stream().map(AccountVendorHistory::getAccountId).collect(Collectors.toList()));
        } else {
            listAccountIdsTemp.addAll(listAccountIds);
        }

        var listApDocument = repo.listByApHeaderReport(cid, listVendorIdsTemp, listBetweenFiscalYearIds, fromDate, toDateFilter);

        if (listAccountIdsTemp.size() == 0) {
            listAccountIdsTemp.addAll(listAccountIds);
        }

        List<ApTransDetails> listApDocumentDetails = apTransDetailsRepo.findAllByCompanyIdAndVendorIdInAndAccountIdInAndStatus(
                cid,
                listVendorIdsTemp,
                listAccountIdsTemp,
                Constants.ENTITY_ACTIVE
        );

        for (var accountLine : listAccountIdsTemp) {

            ApAccountsPayablePaymentsReportDTO resultLineAdd = new ApAccountsPayablePaymentsReportDTO();

            List<ApAccountsPayablePaymentsReportDTO> resultTemp = new ArrayList<>();

            List<ApAccountsPayablePaymentsReportDTO> resultAddTemp = new ArrayList<>();

            BigDecimal sumAccountDebitLocalAmount = BigDecimal.ZERO;
            BigDecimal sumAccountCreditLocalAmount = BigDecimal.ZERO;
            BigDecimal sumAccountOpenAccountBalanceDebitAmount = BigDecimal.ZERO;
            BigDecimal sumAccountOpenAccountBalanceCreditAmount = BigDecimal.ZERO;
            BigDecimal sumAccountCloseAccountBalanceDebitAmount = BigDecimal.ZERO;
            BigDecimal sumAccountCloseAccountBalanceCreditAmount = BigDecimal.ZERO;

            for (var vendorLine : listVendorIdsTemp) {
                ApAccountsPayablePaymentsReportDTO resultLine = new ApAccountsPayablePaymentsReportDTO();
                List<ApAccountsPayablePaymentsReportDTO> resultAddTempLine = new ArrayList<>();

                BigDecimal sumVendorDebitLocalAmount = BigDecimal.ZERO;
                BigDecimal sumVendorCreditLocalAmount = BigDecimal.ZERO;
                BigDecimal sumVendorOpenAccountBalanceDebitAmount = BigDecimal.ZERO;
                BigDecimal sumVendorOpenAccountBalanceCreditAmount = BigDecimal.ZERO;
                BigDecimal sumVendorCloseAccountBalanceDebitAmount = BigDecimal.ZERO;
                BigDecimal sumVendorCloseAccountBalanceCreditAmount = BigDecimal.ZERO;

                for (var beforeFromPeriod : listBeforeFromPeriod) {
                    if (fromPeriodDTO.getId() == null || fromPeriodDTO.getId().compareTo(beforeFromPeriod.getId()) != 0) {
                        var lineFromAccountVendorHistory = accountVendorHistoryRepo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, accountLine, beforeFromPeriod.getId(), vendorLine, Constants.ENTITY_ACTIVE).orElse(null);
                        if (lineFromAccountVendorHistory != null) {
                            if (lineFromAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                                sumVendorOpenAccountBalanceDebitAmount = sumVendorOpenAccountBalanceDebitAmount.add(lineFromAccountVendorHistory.getEndBalance());
                                sumAccountOpenAccountBalanceDebitAmount = sumAccountOpenAccountBalanceDebitAmount.add(lineFromAccountVendorHistory.getEndBalance());
                            } else if (lineFromAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                                sumVendorOpenAccountBalanceCreditAmount = sumVendorOpenAccountBalanceCreditAmount.add(lineFromAccountVendorHistory.getEndBalance());
                                sumAccountOpenAccountBalanceCreditAmount = sumAccountOpenAccountBalanceCreditAmount.add(lineFromAccountVendorHistory.getEndBalance());
                            }
                            break;
                        }
                    }
                }
                for (var beforeToPeriod : listBeforeToPeriod) {
                    var lineToAccountVendorHistory = accountVendorHistoryRepo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, accountLine, beforeToPeriod.getId(), vendorLine, Constants.ENTITY_ACTIVE).orElse(null);
                    if (lineToAccountVendorHistory != null) {
                        if (lineToAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                            sumVendorCloseAccountBalanceDebitAmount = sumVendorCloseAccountBalanceDebitAmount.add(lineToAccountVendorHistory.getEndBalance());
                            sumAccountCloseAccountBalanceDebitAmount = sumAccountCloseAccountBalanceDebitAmount.add(lineToAccountVendorHistory.getEndBalance());
                        } else if (lineToAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                            sumVendorCloseAccountBalanceCreditAmount = sumVendorCloseAccountBalanceCreditAmount.add(lineToAccountVendorHistory.getEndBalance());
                            sumAccountCloseAccountBalanceCreditAmount = sumAccountCloseAccountBalanceCreditAmount.add(lineToAccountVendorHistory.getEndBalance());
                        }
                        break;
                    }
                }

                //Set So du dau thang
                resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.OPEN_BALANCE.v());
                resultLine.setAccountDebitBalance(sumVendorOpenAccountBalanceDebitAmount);
                resultLine.setAccountCreditBalance(sumVendorOpenAccountBalanceCreditAmount);
                resultLine.setAccountId(accountLine);
                resultLine.setVendorId(vendorLine);
                resultLine.setObjectId(vendorLine);
                resultAddTempLine.add(resultLine);

                //Set So chung tu phat sinh
                listApDocument.sort(Comparator.comparing(ApTransHeader::getPostingDate));
                List<ApTransHeader> listApDocumentByVendor = new ArrayList<>();
                listApDocumentByVendor.addAll(listApDocument.stream().filter(x -> x.getVendorId().compareTo(vendorLine) == 0).collect(Collectors.toList()));

                List<ApTransDetails> apDocumentDetail = listApDocumentDetails.stream().filter(x -> x.getAccountId().compareTo(accountLine) == 0).collect(Collectors.toList());

                for (var apDocument : listApDocumentByVendor) {
                    var glDocument = glTransHeaderRepo.findByCompanyIdAndDocumentNumberAndStatus(cid, apDocument.getDocumentNumber(), Constants.ENTITY_ACTIVE).orElse(null);
                    if (glDocument != null) {
                        var offsetDocument = offsettingHeaderRepo.findByCompanyIdAndTransHeaderIdAndStatusAndOffsetStatus(cid, glDocument.getId(), Constants.ENTITY_ACTIVE, Constants.ENTITY_ACTIVE).orElse(null);
                        if (offsetDocument != null) {
                            List<OffsettingAccountItem> listOffsetDebitDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(
                                    cid,
                                    offsetDocument.getId(),
                                    apDocumentDetail.stream().map(ApTransDetails::getId).collect(Collectors.toList()),
                                    Constants.ENTITY_ACTIVE
                            );
                            List<OffsettingAccountItem> listOffsetCreditDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(
                                    cid,
                                    offsetDocument.getId(),
                                    apDocumentDetail.stream().map(ApTransDetails::getId).collect(Collectors.toList()),
                                    Constants.ENTITY_ACTIVE
                            );

                            //Get another offset document
                            if (listOffsetDebitDocumentDetails.size() == 0 && listOffsetCreditDocumentDetails.size() == 0) {
                                var arDocument = arTransHeaderRepo.findByCompanyIdAndDocumentNumberAndStatus(
                                        cid,
                                        apDocument.getDocumentNumber(),
                                        Constants.ENTITY_ACTIVE
                                ).orElse(null);

                                if (arDocument != null) {
                                    var arDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(
                                            cid,
                                            arDocument.getId(),
                                            Constants.ENTITY_ACTIVE
                                    );

                                    List<ArTransDetails> arAccountDetails = arDetails.stream().filter(x -> x.getAccountId().compareTo(accountLine) == 0).collect(Collectors.toList());

                                    listOffsetDebitDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(
                                            cid,
                                            offsetDocument.getId(),
                                            arAccountDetails.stream().map(ArTransDetails::getId).collect(Collectors.toList()),
                                            Constants.ENTITY_ACTIVE
                                    );

                                    listOffsetCreditDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(
                                            cid,
                                            offsetDocument.getId(),
                                            arAccountDetails.stream().map(ArTransDetails::getId).collect(Collectors.toList()),
                                            Constants.ENTITY_ACTIVE
                                    );
                                }

                                if (listOffsetDebitDocumentDetails.size() == 0 && listOffsetCreditDocumentDetails.size() == 0) {
                                    var apDocumentOther = repo.findByCompanyIdAndDocumentNumberAndStatus(
                                            cid,
                                            apDocument.getDocumentNumber(),
                                            Constants.ENTITY_ACTIVE
                                    ).orElse(null);

                                    if (apDocumentOther != null) {
                                        var apDetailsOther = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(
                                                cid,
                                                apDocumentOther.getId(),
                                                Constants.ENTITY_ACTIVE
                                        );

                                        List<ApTransDetails> apAccountDetails = apDetailsOther.stream().filter(x -> x.getAccountId().compareTo(accountLine) == 0).collect(Collectors.toList());

                                        listOffsetDebitDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(
                                                cid,
                                                offsetDocument.getId(),
                                                apAccountDetails.stream().map(ApTransDetails::getId).collect(Collectors.toList()),
                                                Constants.ENTITY_ACTIVE
                                        );

                                        listOffsetCreditDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(
                                                cid,
                                                offsetDocument.getId(),
                                                apAccountDetails.stream().map(ApTransDetails::getId).collect(Collectors.toList()),
                                                Constants.ENTITY_ACTIVE
                                        );
                                    }
                                }
                            }

                            for (var offsetCreditDocumentDetail : listOffsetCreditDocumentDetails) {
                                var descriptionDetail = apDocumentDetail.stream().filter(x -> x.getId().compareTo(offsetCreditDocumentDetail.getReferenceCreditId()) == 0).findFirst().orElse(new ApTransDetails());
                                resultLine = new ApAccountsPayablePaymentsReportDTO();
                                resultLine.setPostingDate(apDocument.getPostingDate());
                                resultLine.setDocumentNumber(apDocument.getDocumentNumber());
                                resultLine.setDocumentDate(apDocument.getDocDate());
                                resultLine.setDescription(descriptionDetail.getDescription());
                                resultLine.setOffsetAccountId(offsetCreditDocumentDetail.getDebitAcct());
                                resultLine.setBaseCreditAmount(offsetCreditDocumentDetail.getTransactionAmount());
                                resultLine.setCurrencyId(apDocument.getFromCurrencyId());
                                if (offsetCreditDocumentDetail.getTransactionAmount().equals(BigDecimal.ZERO)) {
                                    resultLine.setExchangeRate(BigDecimal.ZERO);
                                } else {
                                    resultLine.setExchangeRate(offsetCreditDocumentDetail.getLocalAmount().divide(offsetCreditDocumentDetail.getTransactionAmount(), 2, RoundingMode.HALF_UP));
                                }
                                resultLine.setLocalCreditAmount(offsetCreditDocumentDetail.getLocalAmount());
                                sumVendorCreditLocalAmount = sumVendorCreditLocalAmount.add(offsetCreditDocumentDetail.getLocalAmount());
                                sumAccountCreditLocalAmount = sumAccountCreditLocalAmount.add(offsetCreditDocumentDetail.getLocalAmount());
                                resultLine.setAccountId(accountLine);
                                resultLine.setVendorId(vendorLine);
                                resultLine.setObjectId(vendorLine);
                                resultLine.setTransHeaderId(apDocument.getId());
                                resultLine.setApDocType(apDocument.getApDocType());
                                resultAddTempLine.add(resultLine);
                            }
                            for (var offsetDebitDocumentDetail : listOffsetDebitDocumentDetails) {
                                var descriptionDetail = apDocumentDetail.stream().filter(x -> x.getId().compareTo(offsetDebitDocumentDetail.getReferenceDebitId()) == 0).findFirst().orElse(new ApTransDetails());
                                resultLine = new ApAccountsPayablePaymentsReportDTO();
                                resultLine.setPostingDate(apDocument.getPostingDate());
                                resultLine.setDocumentNumber(apDocument.getDocumentNumber());
                                resultLine.setDocumentDate(apDocument.getDocDate());
                                resultLine.setDescription(descriptionDetail.getDescription());
                                resultLine.setOffsetAccountId(offsetDebitDocumentDetail.getDebitAcct());
                                resultLine.setBaseDebitAmount(offsetDebitDocumentDetail.getTransactionAmount());
                                resultLine.setCurrencyId(apDocument.getFromCurrencyId());
                                if (offsetDebitDocumentDetail.getTransactionAmount().equals(BigDecimal.ZERO)) {
                                    resultLine.setExchangeRate(BigDecimal.ZERO);
                                } else {
                                    resultLine.setExchangeRate(offsetDebitDocumentDetail.getLocalAmount().divide(offsetDebitDocumentDetail.getTransactionAmount(), 2, RoundingMode.HALF_UP));
                                }
                                resultLine.setLocalDebitAmount(offsetDebitDocumentDetail.getLocalAmount());
                                sumVendorDebitLocalAmount = sumVendorDebitLocalAmount.add(offsetDebitDocumentDetail.getLocalAmount());
                                sumAccountDebitLocalAmount = sumAccountDebitLocalAmount.add(offsetDebitDocumentDetail.getLocalAmount());
                                resultLine.setAccountId(accountLine);
                                resultLine.setVendorId(vendorLine);
                                resultLine.setObjectId(vendorLine);
                                resultLine.setTransHeaderId(apDocument.getId());
                                resultLine.setApDocType(apDocument.getApDocType());
                                resultAddTempLine.add(resultLine);
                            }
                        }
                    }
                }

                //Set Tong so phat sinh
                resultLine = new ApAccountsPayablePaymentsReportDTO();
                resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v());
                resultLine.setLocalDebitAmount(sumVendorDebitLocalAmount);
                resultLine.setLocalCreditAmount(sumVendorCreditLocalAmount);
                resultLine.setAccountId(accountLine);
                resultLine.setVendorId(vendorLine);
                resultLine.setObjectId(vendorLine);
                resultAddTempLine.add(resultLine);

                //Set So du cuoi thang
                resultLine = new ApAccountsPayablePaymentsReportDTO();
                resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v());
                resultLine.setAccountDebitBalance(sumVendorCloseAccountBalanceDebitAmount);
                resultLine.setAccountCreditBalance(sumVendorCloseAccountBalanceCreditAmount);
                resultLine.setAccountId(accountLine);
                resultLine.setVendorId(vendorLine);
                resultLine.setObjectId(vendorLine);
                resultAddTempLine.add(resultLine);

//                if (resultAddTempLine.size() > 3) {
//                    resultTemp.addAll(resultAddTempLine);
//                }
                if (sumVendorOpenAccountBalanceDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumVendorOpenAccountBalanceCreditAmount.compareTo(BigDecimal.ZERO) != 0
                        || sumVendorDebitLocalAmount.compareTo(BigDecimal.ZERO) != 0 || sumVendorCreditLocalAmount.compareTo(BigDecimal.ZERO) != 0
                        || sumVendorCloseAccountBalanceDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumVendorCloseAccountBalanceCreditAmount.compareTo(BigDecimal.ZERO) != 0) {
                    resultTemp.addAll(resultAddTempLine);
                }
            }

            resultLineAdd = new ApAccountsPayablePaymentsReportDTO();
            resultLineAdd.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.OPEN_BALANCE.v());
            resultLineAdd.setAccountDebitBalance(sumAccountOpenAccountBalanceDebitAmount);
            resultLineAdd.setAccountCreditBalance(sumAccountOpenAccountBalanceCreditAmount);
            resultLineAdd.setAccountId(accountLine);
            resultLineAdd.setVendorId(0L);
            resultLineAdd.setObjectId(accountLine);
            resultAddTemp.add(resultLineAdd);

            resultLineAdd = new ApAccountsPayablePaymentsReportDTO();
            resultLineAdd.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v());
            resultLineAdd.setLocalDebitAmount(sumAccountDebitLocalAmount);
            resultLineAdd.setLocalCreditAmount(sumAccountCreditLocalAmount);
            resultLineAdd.setAccountId(accountLine);
            resultLineAdd.setVendorId(0L);
            resultLineAdd.setObjectId(accountLine);
            resultAddTemp.add(resultLineAdd);

            resultLineAdd = new ApAccountsPayablePaymentsReportDTO();
            resultLineAdd.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v());
            resultLineAdd.setAccountDebitBalance(sumAccountCloseAccountBalanceDebitAmount);
            resultLineAdd.setAccountCreditBalance(sumAccountCloseAccountBalanceCreditAmount);
            resultLineAdd.setAccountId(accountLine);
            resultLineAdd.setVendorId(0L);
            resultLineAdd.setObjectId(accountLine);
            resultAddTemp.add(resultLineAdd);

//            if (resultTemp.size() > 3) {
//                result.addAll(resultAddTemp);
//                result.addAll(resultTemp);
//            }
            if (sumAccountOpenAccountBalanceDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumAccountOpenAccountBalanceCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    || sumAccountDebitLocalAmount.compareTo(BigDecimal.ZERO) != 0 || sumAccountCreditLocalAmount.compareTo(BigDecimal.ZERO) != 0
                    || sumAccountCloseAccountBalanceDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumAccountCloseAccountBalanceCreditAmount.compareTo(BigDecimal.ZERO) != 0) {
                result.addAll(resultAddTemp);
                result.addAll(resultTemp);
            }
        }

        return result;

    }

    public List<ApAccountsPayablePaymentsReportDTO> accountsPayablePaymentsReportVer3(Long cid, String uid, String vendorIds, Long vendorIdSelected, String accountIds, String offsetAccountIds, String search, Instant fromDate, Instant toDate) {
        // search: lọc theo documentNumber HOẶC description (chứa chuỗi, không phân biệt hoa/thường).
        // Rỗng/null -> không lọc theo search (giữ hành vi cũ). Mirror
        // accountsReceivablePaymentsReportVer3 (AR).
        String searchLower = (search == null || search.isBlank()) ? null : search.trim().toLowerCase();
        var response = new ArrayList<ApAccountsPayablePaymentsReportDTO>();
        Instant toDateFilter = DateTimeUtils.getLastDayOfMonth(toDate);
        var listVendorIds = new ArrayList<Long>();
        var listVendorIdsTemp = new HashSet<Long>();
        var listAccountIds = new ArrayList<Long>();
        var listAccountIdsTemp = new HashSet<Long>();
        // Danh sách tài khoản đối ứng dùng để lọc: chỉ giữ lại các dòng chứng từ có tài khoản
        // đối ứng (offsetAccountId, xem resultLine.setOffsetAccountId ở dưới) nằm trong list này.
        // Rỗng/không truyền -> không lọc theo tài khoản đối ứng (giữ hành vi cũ). Mirror của
        // accountsReceivablePaymentsReportVer3 (AR).
        var listOffsetAccountIds = new HashSet<Long>();
        var listPeriodIds = new ArrayList<Long>();
        var listBetweenPeriodIds = new ArrayList<Long>();
        var listBetweenFiscalYearIds = new ArrayList<Long>();
        for (String customer : vendorIds.split(",")) {
            listVendorIds.add(Long.parseLong(customer));
        }
        if (accountIds == null || accountIds.isEmpty()) {
            throw new BusinessException("account_id_is_null");
        }
        for (String account : accountIds.split(",")) {
            listAccountIds.add(Long.parseLong(account));
        }
        if (offsetAccountIds != null && !offsetAccountIds.trim().isEmpty()) {
            for (String offsetAccount : offsetAccountIds.split(",")) {
                if (!offsetAccount.trim().isEmpty()) {
                    listOffsetAccountIds.add(Long.parseLong(offsetAccount.trim()));
                }
            }
        }
        var fromPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);
        var listBeforeFromPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, fromDate);
        var listAllPeriod = erpMdModuleService.getAllPeriodDTO(cid, uid);
        //sort Date desc in array
        listBeforeFromPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());
        listAllPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());
        Map<Long, PeriodDTO> listBeforeFromPeriodMap = listAllPeriod.stream().collect(Collectors.toMap(PeriodDTO::getId, Function.identity()));
        var betweenPeriodDTO = erpMdModuleService.getBetweenPeriod(cid, uid, fromDate, toDate);
        var toPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, toDate);
        var listBeforeToPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, toDate);
        //sort Date desc in array
        listBeforeToPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());
        for (var periodBeforeTo : listBeforeToPeriod) {
            listPeriodIds.add(periodBeforeTo.getId());
        }
        if (fromPeriodDTO.getId() != null) {
            listBetweenPeriodIds.add(fromPeriodDTO.getId());
            listBetweenFiscalYearIds.add(fromPeriodDTO.getFiscalYearId());
        }
        for (var periodBetween : betweenPeriodDTO) {
            listBetweenPeriodIds.add(periodBetween.getId());
            listBetweenFiscalYearIds.add(periodBetween.getFiscalYearId());
        }
        if (toPeriodDTO.getId() != null) {
            listBetweenPeriodIds.add(toPeriodDTO.getId());
            listBetweenFiscalYearIds.add(toPeriodDTO.getFiscalYearId());
        }
        var listAccVenHistoryBefore = accountVendorHistoryRepo.listTrialBalance(cid, listPeriodIds, listAccountIds, listVendorIds);
        var listVendor = erpMdModuleService.listVendor(cid, uid);

        if (vendorIdSelected.compareTo(0L) != 0) {
            listVendorIdsTemp.add(vendorIdSelected);
        } else if (listAccVenHistoryBefore.size() > 0) {
            listVendorIdsTemp.addAll(listAccVenHistoryBefore.stream().map(AccountVendorHistory::getVendorId).collect(Collectors.toList()));
        } else if (listVendorIds.size() > 0 && listVendorIds.get(0) != 0) {
            listVendorIdsTemp.addAll(listVendorIds);
        } else {
            listVendorIdsTemp.addAll(listVendor.stream().map(VendorDTO::getId).collect(Collectors.toList()));
        }

        if (listAccVenHistoryBefore.size() > 0) {
            listAccountIdsTemp.addAll(listAccVenHistoryBefore.stream().map(AccountVendorHistory::getAccountId).collect(Collectors.toList()));
        } else {
            listAccountIdsTemp.addAll(listAccountIds);
        }
        var listReport = offsettingItemRepo.getListReport(cid, listVendorIdsTemp, listAccountIdsTemp, fromDate, toDateFilter);
        List<Instant> docDates = listReport.stream().map(OffSettingItemReportAp::getDocumentDate).distinct().sorted().toList();
        Set<Long> referenceItemIds = new HashSet<>();
        for (OffSettingItemReportAp offSettingItemReportAp : listReport) {
            referenceItemIds.add(offSettingItemReportAp.getReferenceCreditId());
            referenceItemIds.add(offSettingItemReportAp.getReferenceDebitId());
        }
        List<ApTransDetails> apTransDetails = apTransDetailsRepo.getByReport(cid, listAccountIds, docDates);
        Map<Long, ApTransDetails> apTransDetailsMap = apTransDetails.stream().collect(Collectors.toMap(ApTransDetails::getId, Function.identity()));

        List<GlTransDetails> glTransDetailsList = glTransDetailsRepo.findAllByCompanyIdAndStatusAndReferenceItemIdInOrIdIn(cid, Constants.ENTITY_ACTIVE, referenceItemIds, referenceItemIds);

        Map<Long, GlTransDetails> glTransDetailsMap = glTransDetailsList.stream().collect(Collectors.toMap(GlTransDetails::getId, Function.identity()));

        // Map số tiền CÓ DẤU của dòng AP nguồn (documentNumber|accountId|recordType -> localAmount),
        // ưu tiên dùng để hiển thị thay cho abs() từ offsetting — xem ApSignedAmountDTO / resolveSignedAmount().
        Map<String, BigDecimal> apSignedAmountMap = apTransDetailsRepo.getSignedAmountsByReport(cid, listAccountIds, docDates)
                .stream()
                .collect(Collectors.toMap(ApSignedAmountDTO::key, ApSignedAmountDTO::getLocalAmount, (a, b) -> a));

        // referenceCreditId/referenceDebitId của OffsettingAccountItem có thể là referenceItemId (bút
        // toán GL thuần, không có dòng ApTransDetails khớp) thay vì trực tiếp id của GlTransDetails —
        // cần map này để resolveApOrGlSignedAmount() tra được cả 2 trường hợp, xem GlSignedAmountResolver.
        Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType =
                GlSignedAmountResolver.buildRefItemIdRecordTypeMap(glTransDetailsList);

        Map<Long, List<OffSettingItemReportAp>> listReportGroupAccountId = listReport.stream().collect(Collectors.groupingBy(OffSettingItemReportAp::getAccountId));

        Map<String, AccountVendorHistory> lineFromAccountVendorMap = accountVendorHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdAndVendorIdInAndStatus(
                        cid,
                        listAccountIdsTemp.stream().collect(Collectors.toList()),
                        fromPeriodDTO.getId(),
                        listVendorIdsTemp.stream().collect(Collectors.toList()), Constants.ENTITY_ACTIVE)
                .stream()
                .collect(
                        Collectors.toMap(item -> ConstantsAccounting.genKeyAccount(item.getAccountId(), item.getVendorId()),
                                Function.identity())
                );

        // lấy các kỳ khác


        Map<String, List<AccountVendorHistory>> lineFromAccountVendorOthersMap = accountVendorHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdInAndVendorIdInAndStatus(
                        cid,
                        listAccountIdsTemp.stream().collect(Collectors.toList()),
                        listBeforeFromPeriod.stream().map(p -> p.getId()).collect(Collectors.toList()),
                        listVendorIdsTemp.stream().collect(Collectors.toList()), Constants.ENTITY_ACTIVE)
                .stream()
                .collect(
                        Collectors.groupingBy(item -> ConstantsAccounting.genKeyAccount(item.getAccountId(), item.getVendorId()))
                );

        for (var accountLine : listAccountIdsTemp) {
            List<OffSettingItemReportAp> offSettingItemReportAps = listReportGroupAccountId.get(accountLine);
            var result = new ArrayList<ApAccountsPayablePaymentsReportDTO>();

            ApAccountsPayablePaymentsReportDTO resultLine = new ApAccountsPayablePaymentsReportDTO();

            var sumOpenDebitAmount = BigDecimal.ZERO;
            var sumOpenCreditAmount = BigDecimal.ZERO;

            for (var vendorLine : listVendorIdsTemp) {
                var key = ConstantsAccounting.genKeyAccount(accountLine, vendorLine);
                var lineFromAccountVendorHistory = new AccountVendorHistory();

                var sumAmount = BigDecimal.ZERO;

                if (!lineFromAccountVendorMap.containsKey(key)) {
                    if (lineFromAccountVendorOthersMap.containsKey(key)) {
                        List<AccountVendorHistory> accountHistories = lineFromAccountVendorOthersMap.get(key);

                        if (accountHistories != null && !accountHistories.isEmpty()) {
                            Comparator<AccountVendorHistory> comParseAccount = (f1, f2) -> {
                                PeriodDTO periodDTO1 = listBeforeFromPeriodMap.get(f1.getPeriodId());
                                PeriodDTO periodDTO2 = listBeforeFromPeriodMap.get(f2.getPeriodId());
                                return (periodDTO1 != null && periodDTO2 != null) ? periodDTO1.getStartDate().compareTo(periodDTO2.getStartDate()) : 1;
                            };

                            accountHistories.sort(comParseAccount);

                            lineFromAccountVendorHistory = accountHistories.stream().reduce((first, second) -> second).get();

                            if (lineFromAccountVendorHistory != null && !lineFromAccountVendorHistory.isNew()) {
                                sumAmount = lineFromAccountVendorHistory.getEndBalance();
                            }
                        }
                    }
                } else {
                    lineFromAccountVendorHistory = lineFromAccountVendorMap.get(key);
                    if (lineFromAccountVendorHistory != null && !lineFromAccountVendorHistory.isNew()) {
                        sumAmount = lineFromAccountVendorHistory.getOpenDebitBalance().add(lineFromAccountVendorHistory.getOpenCreditBalance());
                    }
                }

                if (sumAmount.signum() < 0) {
                    sumOpenCreditAmount = sumOpenCreditAmount.add(sumAmount.abs());
                } else if (sumAmount.signum() > 0) {
                    sumOpenDebitAmount = sumOpenDebitAmount.add(sumAmount);
                }

            }

            //Set So du dau thang
            resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.OPEN_BALANCE.v());
            resultLine.setAccountDebitBalance(sumOpenDebitAmount);
            resultLine.setAccountCreditBalance(sumOpenCreditAmount);
            resultLine.setAccountId(accountLine);
            result.add(resultLine);

            if (offSettingItemReportAps != null) {
                var sumDebitAmount = BigDecimal.ZERO;
                var sumCreditAmount = BigDecimal.ZERO;

                var sumCreditTopLine = sumOpenCreditAmount;
                var sumDebitTopLine = sumOpenDebitAmount;

                for (OffSettingItemReportAp offSettingItemReportAp : offSettingItemReportAps) {

                    var sumCreditTopLineCopy = sumCreditTopLine.abs();
                    var sumDebitTopLineCopy = sumDebitTopLine.abs();

                    Long idTransApDebit = glTransDetailsMap.containsKey(offSettingItemReportAp.getReferenceDebitId()) ? glTransDetailsMap.get(offSettingItemReportAp.getReferenceDebitId()).getReferenceItemId() : null;
                    Long vendorDebit = idTransApDebit != null && apTransDetailsMap.containsKey(idTransApDebit) ? apTransDetailsMap.get(idTransApDebit).getVendorId() : null;

                    Long idTransApCredit = glTransDetailsMap.containsKey(offSettingItemReportAp.getReferenceCreditId()) ? glTransDetailsMap.get(offSettingItemReportAp.getReferenceCreditId()).getReferenceItemId() : null;
                    Long vendorCredit = idTransApCredit != null && apTransDetailsMap.containsKey(idTransApCredit) ? apTransDetailsMap.get(idTransApCredit).getVendorId() : null;

                    //loc vendor (rỗng -> không có vendor nào để lọc, bỏ qua điều kiện này)
                    if (isReportTrialBalance(offSettingItemReportAp, accountLine, vendorDebit, vendorCredit)
                            && (listVendorIdsTemp.isEmpty() || listVendorIdsTemp.contains(offSettingItemReportAp.getVendorId()))) {
                        resultLine = new ApAccountsPayablePaymentsReportDTO();
                        resultLine.setAccountId(accountLine);
                        resultLine.setDocumentDate(offSettingItemReportAp.getDocumentDate());
                        resultLine.setVendorId(offSettingItemReportAp.getVendorId());
                        resultLine.setPostingDate(offSettingItemReportAp.getPostingDate());
                        resultLine.setDocumentNumber(offSettingItemReportAp.getDocumentNumber());
                        resultLine.setTransHeaderId(offSettingItemReportAp.getTransHeaderId());
                        resultLine.setApDocType(offSettingItemReportAp.getApDocType());
                        Long debitAcct = offSettingItemReportAp.getDebitAcct();
                        Long creditAcct = offSettingItemReportAp.getCreditAcct();
                        BigDecimal localAmount = offSettingItemReportAp.getLocalAmount();

                        // Check desc
                        GlTransDetails glTransDetails = glTransDetailsMap.getOrDefault(
                                debitAcct.equals(accountLine) ? offSettingItemReportAp.getReferenceCreditId() : offSettingItemReportAp.getReferenceDebitId(),
                                new GlTransDetails()
                        );
                        resultLine.setDescription(glTransDetails.getDescription());

                        // Handle amounts and offset accounts
                        if (!debitAcct.equals(creditAcct)) {
                            if (creditAcct.equals(accountLine)) {
                                resultLine.setOffsetAccountId(debitAcct);
                                resultLine.setLocalCreditAmount(localAmount);
                                resultLine.setLocalCreditAmountSigned(resolveApOrGlSignedAmount(
                                        apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap, offSettingItemReportAp.getDocumentNumber(),
                                        accountLine, Constants.TRANSACTION_RECORD_TYPE_CREDIT, offSettingItemReportAp.getReferenceCreditId()));
                            } else if (debitAcct.equals(accountLine)) {
                                resultLine.setOffsetAccountId(creditAcct);
                                resultLine.setLocalDebitAmount(localAmount);
                                resultLine.setLocalDebitAmountSigned(resolveApOrGlSignedAmount(
                                        apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap, offSettingItemReportAp.getDocumentNumber(),
                                        accountLine, Constants.TRANSACTION_RECORD_TYPE_DEBIT, offSettingItemReportAp.getReferenceDebitId()));
                            }
                        } else {
                            if (vendorCredit != null && offSettingItemReportAp.getCreditAcct().equals(accountLine) && vendorCredit.equals(offSettingItemReportAp.getVendorId())) {
                                resultLine.setOffsetAccountId(offSettingItemReportAp.getDebitAcct());

                                resultLine.setLocalCreditAmount(offSettingItemReportAp.getLocalAmount());
                                resultLine.setLocalCreditAmountSigned(resolveApOrGlSignedAmount(
                                        apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap, offSettingItemReportAp.getDocumentNumber(),
                                        accountLine, Constants.TRANSACTION_RECORD_TYPE_CREDIT, offSettingItemReportAp.getReferenceCreditId()));
                            } else if (vendorDebit != null && offSettingItemReportAp.getDebitAcct().equals(accountLine) && vendorDebit.equals(offSettingItemReportAp.getVendorId())) {
                                resultLine.setOffsetAccountId(offSettingItemReportAp.getCreditAcct());

                                resultLine.setLocalDebitAmount(offSettingItemReportAp.getLocalAmount());
                                resultLine.setLocalDebitAmountSigned(resolveApOrGlSignedAmount(
                                        apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap, offSettingItemReportAp.getDocumentNumber(),
                                        accountLine, Constants.TRANSACTION_RECORD_TYPE_DEBIT, offSettingItemReportAp.getReferenceDebitId()));
                            }
                        }

                        // Lọc theo tài khoản đối ứng (nếu có truyền listOffsetAccountIds) — bỏ hẳn dòng
                        // chứng từ này (không tính vào sumDebitAmount/sumCreditAmount/balance lũy kế phía
                        // dưới) khi tài khoản đối ứng không thuộc danh sách lọc.
                        if (!listOffsetAccountIds.isEmpty() && !listOffsetAccountIds.contains(resultLine.getOffsetAccountId())) {
                            continue;
                        }

                        // Lọc theo search (nếu có truyền) — khớp documentNumber HOẶC description, không
                        // phân biệt hoa/thường. Cùng cơ chế continue như filter tài khoản đối ứng ở trên
                        // (loại hẳn khỏi result và khỏi balance lũy kế).
                        if (searchLower != null) {
                            boolean matchDocumentNumber = resultLine.getDocumentNumber() != null
                                    && resultLine.getDocumentNumber().toLowerCase().contains(searchLower);
                            boolean matchDescription = resultLine.getDescription() != null
                                    && resultLine.getDescription().toLowerCase().contains(searchLower);
                            if (!matchDocumentNumber && !matchDescription) {
                                continue;
                            }
                        }

                        // localCreditAmount ở trên dùng giá trị DƯƠNG (từ offsetting, abs()) để tính
                        // balance lũy kế phía trên — chỉ đảo dấu ở đây, SAU khi đã dùng xong cho balance.
                        // Dấu hiển thị cho FE lấy NGƯỢC với dấu của localCreditAmountSigned (số tiền có
                        // dấu thực tế của dòng, đọc thẳng từ ApTransDetails/GlTransDetails nguồn) để phản
                        // ánh đúng bản chất từng chứng từ — kể cả case "hạch toán âm" bị lệch quy ước dấu —
                        // thay vì luôn ép về âm như trước. Nếu không resolve được localCreditAmountSigned
                        // (null, xem resolveApOrGlSignedAmount), fallback về hành vi cũ (luôn âm).
                        if (resultLine.getLocalCreditAmount() != null) {
                            BigDecimal creditAbs = resultLine.getLocalCreditAmount().abs();
                            BigDecimal creditSigned = resultLine.getLocalCreditAmountSigned();
                            resultLine.setLocalCreditAmount(
                                    creditSigned != null && creditSigned.signum() < 0 ? creditAbs : creditAbs.negate()
                            );
                        }

                        // Mirror của khối localCreditAmount ở trên — localDebitAmount CŨNG dùng giá trị
                        // DƯƠNG (từ offsetting, abs()) mặc định, nhưng trước đây KHÔNG BAO GIỜ được đảo
                        // dấu cho case "hạch toán âm" ở vế Nợ (dù localDebitAmountSigned đã tính sẵn) —
                        // khiến balance lũy kế cộng nhầm chiều cho mọi dòng Nợ bị hạch toán âm (lẽ ra phải
                        // trừ ra, lại cộng vào, sai lệch gấp đôi magnitude mỗi dòng). Quy ước dấu RAW cho vế
                        // Nợ ngược với vế Có (mirror GlSignedAmountResolver.resolvePair): bình thường raw
                        // >=0, hạch toán âm thì raw <0 — nên điều kiện đảo dấu ở đây NGƯỢC với khối Có.
                        if (resultLine.getLocalDebitAmount() != null) {
                            BigDecimal debitAbs = resultLine.getLocalDebitAmount().abs();
                            BigDecimal debitSigned = resultLine.getLocalDebitAmountSigned();
                            resultLine.setLocalDebitAmount(
                                    debitSigned != null && debitSigned.signum() < 0 ? debitAbs.negate() : debitAbs
                            );
                        }

                        // sumCreditAmount/sumDebitAmount ("Tổng phát sinh") PHẢI cộng dồn từ giá trị ĐÃ
                        // đảo dấu ở trên (không phải abs() gốc) — nếu không, dòng "Phát sinh trong kỳ" sẽ
                        // không khớp công thức đầu kỳ + Nợ - Có = cuối kỳ mỗi khi có chứng từ "hạch toán
                        // âm" (Số dư cuối kỳ đã tính đúng qua sumDebitTopLine/sumCreditTopLine bên dưới,
                        // nhưng dòng phát sinh vẫn cộng abs() gốc thì 2 dòng sẽ lệch nhau, dù cả 2 đều
                        // hiển thị trên cùng 1 báo cáo).
                        if (resultLine.getLocalCreditAmount() != null) {
                            sumCreditAmount = sumCreditAmount.add(resultLine.getLocalCreditAmount());
                        }
                        if (resultLine.getLocalDebitAmount() != null) {
                            sumDebitAmount = sumDebitAmount.add(resultLine.getLocalDebitAmount());
                        }

                        BigDecimal balance = sumCreditTopLineCopy
                                .subtract(sumDebitTopLineCopy)
                                .add(resultLine.getLocalCreditAmount())
                                .subtract(resultLine.getLocalDebitAmount());

                        if (balance.signum() > 0) {
                            resultLine.setAccountCreditBalance(balance);
                            resultLine.setAccountDebitBalance(BigDecimal.ZERO);
                        } else if (balance.signum() < 0) {
                            resultLine.setAccountDebitBalance(balance.abs());
                            resultLine.setAccountCreditBalance(BigDecimal.ZERO);
                        } else {
                            resultLine.setAccountDebitBalance(BigDecimal.ZERO);
                            resultLine.setAccountCreditBalance(BigDecimal.ZERO);
                        }

                        sumCreditTopLine = resultLine.getAccountCreditBalance();
                        sumDebitTopLine = resultLine.getAccountDebitBalance();

                        result.add(resultLine);
                    }
                }

                //Set Tong so phat sinh
                resultLine = new ApAccountsPayablePaymentsReportDTO();
                resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v());
                resultLine.setLocalDebitAmount(sumDebitAmount);
                resultLine.setLocalCreditAmount(sumCreditAmount);
                resultLine.setAccountId(accountLine);
                result.add(resultLine);

                //Set So du cuoi thang — lấy từ số dư LŨY KẾ đã chạy qua từng dòng chứng từ
                // (sumDebitTopLine/sumCreditTopLine, cập nhật ngay sau mỗi dòng ở vòng lặp phía trên),
                // KHÔNG tính lại bằng công thức riêng từ sumOpenDebitAmount/sumOpenCreditAmount/
                // sumDebitAmount/sumCreditAmount. Công thức tính lại chỉ đúng khi mọi offsetting item
                // đều rơi đúng bên debit/credit theo cấu trúc gốc; một khi có chứng từ bị lệch (hạch
                // toán âm / vào sai bên — loại đang audit ở SignConventionAuditService), công thức tính
                // lại có thể lệch khỏi số dư thực tế đã hiển thị ở dòng chứng từ cuối cùng ngay phía
                // trên. Dùng lại sumDebitTopLine/sumCreditTopLine đảm bảo "Số dư cuối kỳ" LUÔN khớp với
                // số dư của dòng chứng từ cuối cùng — không thể lệch nhau vì cùng một nguồn.
                BigDecimal closingBalance = sumDebitTopLine.subtract(sumCreditTopLine);

                resultLine = new ApAccountsPayablePaymentsReportDTO();
                resultLine.setDescription(
                        ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v()
                );

                if (closingBalance.signum() > 0) {
                    resultLine.setAccountDebitBalance(closingBalance);
                    resultLine.setAccountCreditBalance(BigDecimal.ZERO);
                } else if (closingBalance.signum() < 0) {
                    resultLine.setAccountDebitBalance(BigDecimal.ZERO);
                    resultLine.setAccountCreditBalance(closingBalance.abs());
                } else {
                    resultLine.setAccountDebitBalance(BigDecimal.ZERO);
                    resultLine.setAccountCreditBalance(BigDecimal.ZERO);
                }

                resultLine.setAccountId(accountLine);
                result.add(resultLine);
            } else {
                resultLine = new ApAccountsPayablePaymentsReportDTO();
                resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v());
                resultLine.setLocalDebitAmount(BigDecimal.ZERO);
                resultLine.setLocalCreditAmount(BigDecimal.ZERO);
                resultLine.setAccountId(accountLine);
                result.add(resultLine);

                //Set So du cuoi thang
                BigDecimal closingBalance = sumOpenDebitAmount
                        .subtract(sumOpenCreditAmount);

                resultLine = new ApAccountsPayablePaymentsReportDTO();
                resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v());

                if (closingBalance.signum() > 0) {
                    resultLine.setAccountDebitBalance(closingBalance);
                    resultLine.setAccountCreditBalance(BigDecimal.ZERO);
                } else if (closingBalance.signum() < 0) {
                    resultLine.setAccountDebitBalance(BigDecimal.ZERO);
                    resultLine.setAccountCreditBalance(closingBalance.abs());
                } else {
                    resultLine.setAccountDebitBalance(BigDecimal.ZERO);
                    resultLine.setAccountCreditBalance(BigDecimal.ZERO);
                }

                resultLine.setAccountId(accountLine);
                result.add(resultLine);
            }


            if (!result.isEmpty()) {
                result.stream()
                        .filter(a ->
                                a.getDescription() == null ||
                                        (
                                                a.getDescription() != null
                                                        && !a.getDescription().equals(ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v())
                                                        && !a.getDescription().equals(ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v())
                                                        && !a.getDescription().equals(ConstantsAccounting.TRANSACTION_PERIOD.OPEN_BALANCE.v())
                                        )
                        ).map(a -> {
                            if (a.getDocumentNumber() == null) {
                                a.setDocumentNumber("");
                            }
                            if (a.getDescription() == null) {
                                a.setDescription("");
                            }
                            return a;
                        })
                        .collect(Collectors.toList());
                response.addAll(result);
            }
        }

        return response;
    }

    /**
     * Trả về số tiền CÓ DẤU thực sự của 1 dòng report (dùng cho localDebitAmountSigned/
     * localCreditAmountSigned trên accountsPayablePaymentsReportVer3), ưu tiên lấy từ
     * ApTransDetails nguồn (documentNumber+accountId+recordType); nếu bút toán không xuất phát
     * từ AP (GL thuần, không có dòng AP tương ứng) thì fallback tra GlTransDetails — thử referenceItemId
     * (mapRefItemIdAndRecordType) trước, cuối cùng mới tra trực tiếp theo id (glDetailIdFallback có thể
     * là 1 trong 2 loại tùy nguồn tạo offsetting item, xem GlSignedAmountResolver). Thiếu bước
     * referenceItemId sẽ bỏ sót các bút toán GL thuần (không có ApTransDetails khớp) — dấu vẫn hiện sai
     * dù đã có apSignedAmountMap.
     */
    private BigDecimal resolveApOrGlSignedAmount(Map<String, BigDecimal> apSignedAmountMap,
                                                 Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType,
                                                 Map<Long, GlTransDetails> glTransDetailsMap,
                                                 String documentNumber, Long accountId, Integer recordType,
                                                 Long glDetailIdFallback) {
        String key = documentNumber + "|" + accountId + "|" + recordType;
        BigDecimal fromAp = apSignedAmountMap.get(key);
        if (fromAp != null) {
            return fromAp;
        }
        return GlSignedAmountResolver.resolveSignedAmount(mapRefItemIdAndRecordType, glTransDetailsMap, glDetailIdFallback, recordType, null);
    }

    /**
     * Trả về magnitude (dương) hoặc -magnitude (âm, nếu chứng từ bị "hạch toán âm" — dấu ngược quy
     * ước Nợ/Có bình thường) — dùng cho cả cộng dồn sumDebitAmount/sumCreditAmount lẫn hiển thị
     * từng dòng trên trialBalanceReport (AP). Ưu tiên tra dấu THẬT qua resolveApOrGlSignedAmount();
     * không tra được (null) thì fallback giữ nguyên abs() như hành vi cũ (an toàn hơn giả định sai dấu).
     * <p>
     * QUY ƯỚC DẤU RAW không đối xứng theo recordType (mirror GlSignedAmountResolver.resolvePair —
     * verify thực tế qua accounts-payable-payments-ver2/localCreditAmountSigned cho PKT-202607-00040:
     * dòng Có bình thường raw &lt;=0, hạch toán âm thì raw &gt;0; dòng Nợ thì NGƯỢC LẠI — bình thường
     * raw &gt;=0, hạch toán âm thì raw &lt;0). Dùng chung 1 ngưỡng "raw &lt; 0 ⟹ hạch toán âm" cho cả
     * 2 vế (như bản trước) là SAI cho vế Có.
     */
    private BigDecimal signedApAmount(Map<String, BigDecimal> apSignedAmountMap,
                                      Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType,
                                      Map<Long, GlTransDetails> glTransDetailsMap,
                                      String documentNumber, Long accountId, Integer recordType, Long referenceIdFallback,
                                      BigDecimal magnitudeFallback) {
        BigDecimal signed = resolveApOrGlSignedAmount(apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap, documentNumber, accountId, recordType, referenceIdFallback);
        BigDecimal magnitude = magnitudeFallback == null ? BigDecimal.ZERO : magnitudeFallback.abs();
        if (signed == null) {
            return magnitude;
        }
        boolean reversed = Constants.TRANSACTION_RECORD_TYPE_CREDIT.equals(recordType)
                ? signed.signum() > 0
                : signed.signum() < 0;
        return reversed ? magnitude.negate() : magnitude;
    }

    public List<ApAccountsPayablePaymentsReportDTO> accountsPayablePaymentsReportVer2(Long cid, String uid, String vendorIds, Long vendorIdSlected, String accountIds, Instant fromDate, Instant toDate) {

        var result = new ArrayList<ApAccountsPayablePaymentsReportDTO>();

        Instant toDateFilter = toDate;

        var listVendorIds = new ArrayList<Long>();
        var listVendorIdsTemp = new HashSet<Long>();
        var listAccountIds = new ArrayList<Long>();
        var listAccountIdsTemp = new HashSet<Long>();
        var listPeriodIds = new ArrayList<Long>();
        var listBetweenPeriodIds = new ArrayList<Long>();
        var listBetweenFiscalYearIds = new ArrayList<Long>();

        if (toDateFilter != null) {
            toDateFilter = toDateFilter.plus(1, ChronoUnit.DAYS);
        }

        for (String vendor : vendorIds.split(",")) {
            listVendorIds.add(Long.parseLong(vendor));
        }

        for (String account : accountIds.split(",")) {
            listAccountIds.add(Long.parseLong(account));
        }

        var fromPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);

        var listBeforeFromPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, fromDate);

        //sort Date desc in array
        listBeforeFromPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        var betweenPeriodDTO = erpMdModuleService.getBetweenPeriod(cid, uid, fromDate, toDate);

        var toPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, toDate);

        var listBeforeToPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, toDate);

        //sort Date desc in array
        listBeforeToPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        for (var periodBeforeTo : listBeforeToPeriod) {
            listPeriodIds.add(periodBeforeTo.getId());
        }

        if (fromPeriodDTO.getId() != null) {
            listBetweenPeriodIds.add(fromPeriodDTO.getId());
            listBetweenFiscalYearIds.add(fromPeriodDTO.getFiscalYearId());
        }
        for (var periodBetween : betweenPeriodDTO) {
            listBetweenPeriodIds.add(periodBetween.getId());
            listBetweenFiscalYearIds.add(periodBetween.getFiscalYearId());
        }
        if (toPeriodDTO.getId() != null) {
            listBetweenPeriodIds.add(toPeriodDTO.getId());
            listBetweenFiscalYearIds.add(toPeriodDTO.getFiscalYearId());
        }

        var listAccVenHistoryBefore = accountVendorHistoryRepo.listTrialBalance(cid, listPeriodIds, listAccountIds, listVendorIds);

        var listVendor = erpMdModuleService.listVendor(cid, uid);

        if (vendorIdSlected.compareTo(0L) != 0) {
            listVendorIdsTemp.add(vendorIdSlected);
        } else if (listAccVenHistoryBefore.size() > 0) {
            listVendorIdsTemp.addAll(listAccVenHistoryBefore.stream().map(AccountVendorHistory::getVendorId).collect(Collectors.toList()));
        } else if (listVendorIds.size() > 0 && listVendorIds.get(0) != 0) {
            listVendorIdsTemp.addAll(listVendorIds);
        } else {
            listVendorIdsTemp.addAll(listVendor.stream().map(VendorDTO::getId).collect(Collectors.toList()));
        }

        if (listAccVenHistoryBefore.size() > 0) {
            listAccountIdsTemp.addAll(listAccVenHistoryBefore.stream().map(AccountVendorHistory::getAccountId).collect(Collectors.toList()));
        } else {
            listAccountIdsTemp.addAll(listAccountIds);
        }

        var listApDocument = repo.listByApHeaderReport(cid, listVendorIdsTemp, listBetweenFiscalYearIds, fromDate, toDateFilter);
        listApDocument.sort(Comparator.comparing(ApTransHeader::getDocumentNumber));
        //remove duplicate
        listApDocument = listApDocument.stream().collect(
                Collectors.collectingAndThen(
                        Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(ApTransHeader::getDocumentNumber))), ArrayList::new)
        );

        if (listAccountIdsTemp.size() == 0) {
            listAccountIdsTemp.addAll(listAccountIds);
        }

        List<ApTransDetails> listApDocumentDetails = apTransDetailsRepo.findAllByCompanyIdAndVendorIdInAndAccountIdInAndStatus(
                cid,
                listVendorIdsTemp,
                listAccountIdsTemp,
                Constants.ENTITY_ACTIVE
        );

//        for (var customerLine : listCustomerIdsTemp) {
        for (var accountLine : listAccountIdsTemp) {
            ApAccountsPayablePaymentsReportDTO resultLine = new ApAccountsPayablePaymentsReportDTO();
            var resultTemp = new ArrayList<ApAccountsPayablePaymentsReportDTO>();

            var sumDebitAmount = BigDecimal.ZERO;
            var sumCreditAmount = BigDecimal.ZERO;
            var sumOpenDebitAmount = BigDecimal.ZERO;
            var sumOpenCreditAmount = BigDecimal.ZERO;
            var sumCloseDebitAmount = BigDecimal.ZERO;
            var sumCloseCreditAmount = BigDecimal.ZERO;

            for (var vendorLine : listVendorIdsTemp) {
                for (var beforeFromPeriod : listBeforeFromPeriod) {
                    if (fromPeriodDTO.getId() == null || fromPeriodDTO.getId().compareTo(beforeFromPeriod.getId()) != 0) {
                        var lineFromAccountVendorHistory = accountVendorHistoryRepo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, accountLine, beforeFromPeriod.getId(), vendorLine, Constants.ENTITY_ACTIVE).orElse(null);
                        if (lineFromAccountVendorHistory != null) {
                            if (lineFromAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                                sumOpenDebitAmount = sumOpenDebitAmount.add(lineFromAccountVendorHistory.getEndBalance());
                            } else if (lineFromAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                                sumOpenCreditAmount = sumOpenCreditAmount.add(lineFromAccountVendorHistory.getEndBalance());
                            }
                            break;
                        }
                    }
                }
                for (var beforeToPeriod : listBeforeToPeriod) {
                    var lineToAccountVendorHistory = accountVendorHistoryRepo.findByCompanyIdAndAccountIdAndPeriodIdAndVendorIdAndStatus(cid, accountLine, beforeToPeriod.getId(), vendorLine, Constants.ENTITY_ACTIVE).orElse(null);
                    if (lineToAccountVendorHistory != null) {
                        if (lineToAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                            sumCloseDebitAmount = sumCloseDebitAmount.add(lineToAccountVendorHistory.getEndBalance());
                        } else if (lineToAccountVendorHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                            sumCloseCreditAmount = sumCloseCreditAmount.add(lineToAccountVendorHistory.getEndBalance());
                        }
                        break;
                    }
                }
            }

            //Set So du dau thang
            resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.OPEN_BALANCE.v());
            resultLine.setAccountDebitBalance(sumOpenDebitAmount);
            resultLine.setAccountCreditBalance(sumOpenCreditAmount);
            resultLine.setAccountId(accountLine);
            resultTemp.add(resultLine);

            //Set So chung tu phat sinh
            listApDocument.sort(Comparator.comparing(ApTransHeader::getPostingDate));
            List<ApTransDetails> apDocumentDetail = listApDocumentDetails.stream().filter(x -> x.getAccountId().compareTo(accountLine) == 0).collect(Collectors.toList());

            for (var apDocument : listApDocument) {
                var glDocument = glTransHeaderRepo.findAllByCompanyIdAndDocumentNumberAndStatus(
                        cid,
                        apDocument.getDocumentNumber(),
                        Constants.ENTITY_ACTIVE).stream().findFirst().orElse(null);
                if (glDocument != null) {
                    var offsetDocument = offsettingHeaderRepo.findByCompanyIdAndTransHeaderIdAndStatusAndOffsetStatus(cid, glDocument.getId(), Constants.ENTITY_ACTIVE, Constants.ENTITY_ACTIVE).orElse(null);
                    if (offsetDocument != null) {
                        List<OffsettingAccountItem> listOffsetDebitDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(
                                cid,
                                offsetDocument.getId(),
                                apDocumentDetail.stream().map(ApTransDetails::getId).collect(Collectors.toList()),
                                Constants.ENTITY_ACTIVE
                        );
                        List<OffsettingAccountItem> listOffsetCreditDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(
                                cid,
                                offsetDocument.getId(),
                                apDocumentDetail.stream().map(ApTransDetails::getId).collect(Collectors.toList()),
                                Constants.ENTITY_ACTIVE
                        );

                        //Get another offset document
                        if (listOffsetDebitDocumentDetails.size() == 0 && listOffsetCreditDocumentDetails.size() == 0) {
                            var arDocument = arTransHeaderRepo.findByCompanyIdAndDocumentNumberAndStatus(
                                    cid,
                                    apDocument.getDocumentNumber(),
                                    Constants.ENTITY_ACTIVE
                            ).orElse(null);

                            if (arDocument != null) {
                                var arDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(
                                        cid,
                                        arDocument.getId(),
                                        Constants.ENTITY_ACTIVE
                                );

                                List<ArTransDetails> arAccountDetails = arDetails.stream().filter(x -> x.getAccountId().compareTo(accountLine) == 0).collect(Collectors.toList());

                                listOffsetDebitDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(
                                        cid,
                                        offsetDocument.getId(),
                                        arAccountDetails.stream().map(ArTransDetails::getId).collect(Collectors.toList()),
                                        Constants.ENTITY_ACTIVE
                                );

                                listOffsetCreditDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(
                                        cid,
                                        offsetDocument.getId(),
                                        arAccountDetails.stream().map(ArTransDetails::getId).collect(Collectors.toList()),
                                        Constants.ENTITY_ACTIVE
                                );
                            }

                            if (listOffsetDebitDocumentDetails.size() == 0 && listOffsetCreditDocumentDetails.size() == 0) {
                                var apDocumentOther = repo.findAllByCompanyIdAndDocumentNumberAndStatus(
                                        cid,
                                        apDocument.getDocumentNumber(),
                                        Constants.ENTITY_ACTIVE
                                ).stream().findFirst().orElse(null);

                                if (apDocumentOther != null) {
                                    var apDetailsOther = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(
                                            cid,
                                            apDocumentOther.getId(),
                                            Constants.ENTITY_ACTIVE
                                    );

                                    List<ApTransDetails> apAccountDetails = apDetailsOther.stream().filter(x -> x.getAccountId().compareTo(accountLine) == 0).collect(Collectors.toList());

                                    listOffsetDebitDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(
                                            cid,
                                            offsetDocument.getId(),
                                            apAccountDetails.stream().map(ApTransDetails::getId).collect(Collectors.toList()),
                                            Constants.ENTITY_ACTIVE
                                    );

                                    listOffsetCreditDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(
                                            cid,
                                            offsetDocument.getId(),
                                            apAccountDetails.stream().map(ApTransDetails::getId).collect(Collectors.toList()),
                                            Constants.ENTITY_ACTIVE
                                    );
                                }
                            }
                        }

                        for (var offsetCreditDocumentDetail : listOffsetCreditDocumentDetails) {
                            var descriptionDetail = apDocumentDetail.stream().filter(x -> x.getId().compareTo(offsetCreditDocumentDetail.getReferenceCreditId()) == 0).findFirst().orElse(new ApTransDetails());
                            resultLine = new ApAccountsPayablePaymentsReportDTO();
                            resultLine.setPostingDate(apDocument.getPostingDate());
                            resultLine.setDocumentNumber(apDocument.getDocumentNumber());
                            resultLine.setDocumentDate(apDocument.getDocDate());
                            resultLine.setDescription(descriptionDetail.getDescription());
                            sumCreditAmount = sumCreditAmount.add(offsetCreditDocumentDetail.getLocalAmount());
                            resultLine.setLocalCreditAmount(offsetCreditDocumentDetail.getLocalAmount());
                            resultLine.setOffsetAccountId(offsetCreditDocumentDetail.getDebitAcct());
                            resultLine.setVendorId(apDocument.getVendorId());
                            resultLine.setAccountId(accountLine);
                            resultTemp.add(resultLine);
                        }
                        for (var offsetDebitDocumentDetail : listOffsetDebitDocumentDetails) {
                            var descriptionDetail = apDocumentDetail.stream().filter(x -> x.getId().compareTo(offsetDebitDocumentDetail.getReferenceDebitId()) == 0).findFirst().orElse(new ApTransDetails());
                            resultLine = new ApAccountsPayablePaymentsReportDTO();
                            resultLine.setPostingDate(apDocument.getPostingDate());
                            resultLine.setDocumentNumber(apDocument.getDocumentNumber());
                            resultLine.setDocumentDate(apDocument.getDocDate());
                            resultLine.setDescription(descriptionDetail.getDescription());
                            sumDebitAmount = sumDebitAmount.add(offsetDebitDocumentDetail.getLocalAmount());
                            resultLine.setLocalDebitAmount(offsetDebitDocumentDetail.getLocalAmount());
                            resultLine.setOffsetAccountId(offsetDebitDocumentDetail.getCreditAcct());
                            resultLine.setVendorId(apDocument.getVendorId());
                            resultLine.setAccountId(accountLine);
                            resultTemp.add(resultLine);
                        }
                    }
                }
            }

            //Set Tong so phat sinh
            resultLine = new ApAccountsPayablePaymentsReportDTO();
            resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v());
            resultLine.setLocalDebitAmount(sumDebitAmount);
            resultLine.setLocalCreditAmount(sumCreditAmount);
            resultLine.setAccountId(accountLine);
            resultTemp.add(resultLine);

            //Set So du cuoi thang
            resultLine = new ApAccountsPayablePaymentsReportDTO();
            resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v());
            resultLine.setAccountDebitBalance(sumCloseDebitAmount);
            resultLine.setAccountCreditBalance(sumCloseCreditAmount);
            resultLine.setAccountId(accountLine);
            resultTemp.add(resultLine);

            if (sumOpenDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumOpenCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    || sumDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCreditAmount.compareTo(BigDecimal.ZERO) != 0
                    || sumCloseDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCloseCreditAmount.compareTo(BigDecimal.ZERO) != 0) {
                result.addAll(resultTemp);
            }
        }
//        }

//        result.sort(Comparator.comparing(ApAccountsPayablePaymentsReportDTO::getAccountId));
        return result;
    }

    public ApTransHeaderDTO createForImport(Long cid, String uid, CreateApTransHeaderDTO request,
                                            ExtendSalePersonDTO salePersonDTO, Set<Long> accountRevenueCost,
                                            Set<Long> accountExpense,
                                            List<ErpAccountDTO> accountCustomerList,
                                            List<ErpAccountDTO> accountVendorList) {
        ApTransHeaderDTO apTransHeaderDTO = ApTransHeader.toDTOFromApTransHeader(cid, uid, request);
        var result = createSingleApTransHeader(cid, uid, apTransHeaderDTO, salePersonDTO);
        var invoiceDTO = new InvoiceDTO();
        invoiceDTO.setTransHeaderId(result.getId());
        invoiceDTO.setInvoiceFormat(request.getInvoiceFormat());
        invoiceDTO.setInvoiceNumber(request.getInvoiceNo());
        invoiceDTO.setInvoiceSign(request.getInvoiceSign());
        invoiceDTO.setUrl(request.getUrl());
        invoiceDTO.setInvoiceDate(request.getInvoiceDate());
        invoiceDTO.setTaxType(Constants.TAX_TYPE.input.v());
        invoiceDTO.setPostingDate(request.getPostingDate());
        invoiceDTO.setSrcApp(Constants.MODULE_ID.AP.v());

        invoiceService.create(cid, uid, invoiceDTO);
        for (var item : request.getItems()) {
            item.setApTransHeaderId(result.getId());
//            if (item.getReferenceItemId() == null) {
//                item.setReferenceItemId(result.getId());
//            }

            // clearingStatus/blockStatus có thể không được set trước khi tới đây — mặc định 1 (open) khi thiếu.
            if (Objects.isNull(item.getClearingStatus())) {
                item.setClearingStatus(Constants.CONTRA_STATUS_OPEN);
            }
            if (Objects.isNull(item.getBlockStatus())) {
                item.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
            }

            ApTransDetails transDetail = ApTransDetails.of(cid, uid, item);

            if (request.getPostingType() == null || request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) {

                if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {

                    if (transDetail.getLocalAmount() != null) {
                        if (transDetail.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                            transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                        }
                    }

                    if (transDetail.getBaseAmount() != null) {
                        transDetail.setBaseAmount(transDetail.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                }

            } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) { //ghi dao

                transDetail.setRecordType(transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT) ? Constants.TRANSACTION_RECORD_TYPE_DEBIT : Constants.TRANSACTION_RECORD_TYPE_CREDIT);

                if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                    transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                    transDetail.setBaseAmount(transDetail.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                }

            } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am

                if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                    transDetail.setBaseAmount(transDetail.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                }

            }
            if (item.getReferenceItemId() != null) {
                var arTransDetails = arTransDetailsRepo.findByCompanyIdAndId(cid, item.getReferenceItemId());
                var apTransDetails = apTransDetailsRepo.findByCompanyIdAndId(cid, item.getReferenceItemId());

                if (arTransDetails.isPresent()) {
                    arTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_CLOSE);
                    arTransDetails.get().setUpdateBy(uid);
                    arTransDetailsRepo.save(arTransDetails.get());
                }

                if (apTransDetails.isPresent()) {
                    apTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_CLOSE);
                    apTransDetails.get().setUpdateBy(uid);
                    apTransDetailsRepo.save(apTransDetails.get());
                }
            }

            if (Objects.equals(request.getApDocType(), Constants.AP_DOC_TYPE.vendorInvoice.v())) {
                transDetail.setDueDate(request.getDueDate());
            }
            transDetail.setVendorId(item.getVendorId());
            transDetail.setCompanyId(cid);
            transDetail.setCreateBy(uid);
            transDetail.setUpdateBy(uid);
            transDetail.setStatus(Constants.ENTITY_ACTIVE);

            CoElementDTO coElementDTO = CoElement.toDTOFromApDetailsDTO(cid, uid, item);
            CoElement coElement = CoElement.of(cid, uid, coElementDTO);

            coElement.setCompanyId(cid);
            coElement.setCreateBy(uid);
            coElement.setUpdateBy(uid);
            coElement.setStatus(Constants.ENTITY_ACTIVE);

            if (transDetail.getLocalAmount() != null) {
                if (transDetail.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                    transDetail = apTransDetailsRepo.save(transDetail);
                    if (hasSegment(item)) {
                        if (accountRevenueCost.contains(transDetail.getAccountId()) || accountExpense.contains(transDetail.getAccountId())) {
                            coElement.setTransactionItemId(transDetail.getId());
                            coElement = coElementRepo.save(coElement);
                            List<GlTransDetailsSegmentDTO> segments = item.getSegments();
                            if (segments != null && !segments.isEmpty()) {
                                for (GlTransDetailsSegmentDTO segment : segments) {
                                    glTransHeaderService.createCoElementDetail(cid, uid, segment, coElement);
                                }
                            }
                        }
                    }

                    ApTransDetails finalTransDetail = transDetail;
                    var accountVendor = accountVendorList.stream().filter(x -> x.getId().equals(finalTransDetail.getAccountId())).findFirst().orElse(null);
                    //Save account vendor history
                    if (accountVendor != null) {
                        AccountVendorHistoryDTO dtoVendor = new AccountVendorHistoryDTO();
                        dtoVendor.setAccountId(transDetail.getAccountId());
                        dtoVendor.setPeriodId(request.getPeriodId());
                        dtoVendor.setVendorId(transDetail.getVendorId());
                        if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            dtoVendor.setDebitAmount(transDetail.getLocalAmount());
                            dtoVendor.setCreditAmount(BigDecimal.ZERO);
                        }

                        if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            dtoVendor.setCreditAmount(transDetail.getLocalAmount());
                            dtoVendor.setDebitAmount(BigDecimal.ZERO);
                        }

                        accountVendorHistoryService.create(cid, uid, dtoVendor);
                    }

                    var accountCustomer = accountCustomerList.stream().filter(x -> x.getId().equals(finalTransDetail.getAccountId())).findFirst().orElse(null);
                    //Save account customer history
                    if (accountCustomer != null) {
                        AccountCustomerHistoryDTO dtoCustomer = new AccountCustomerHistoryDTO();
                        dtoCustomer.setAccountId(transDetail.getAccountId());
                        dtoCustomer.setPeriodId(request.getPeriodId());
                        dtoCustomer.setCustomerId(transDetail.getCustomerId());
                        if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            dtoCustomer.setDebitAmount(transDetail.getLocalAmount());
                            dtoCustomer.setCreditAmount(BigDecimal.ZERO);
                        }

                        if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            dtoCustomer.setCreditAmount(transDetail.getLocalAmount());
                            dtoCustomer.setDebitAmount(BigDecimal.ZERO);
                        }

                        accountCustomerHistoryService.create(cid, uid, dtoCustomer);
                    }
                }
            }
        }
        System.out.println("Result before returning: " + result);
        return result;
    }

    private boolean hasCoElement(CoElementDTO coElementDTO) {
        return hasValue(coElementDTO.getSegment01()) || hasValue(coElementDTO.getSegment02()) ||
                hasValue(coElementDTO.getSegment03()) || hasValue(coElementDTO.getSegment04()) ||
                hasValue(coElementDTO.getSegment05()) || hasValue(coElementDTO.getSegment06()) ||
                hasValue(coElementDTO.getSegment07()) || hasValue(coElementDTO.getSegment08()) ||
                hasValue(coElementDTO.getSegment09()) || hasValue(coElementDTO.getSegment10());
    }

    private boolean hasCoElementFa(CoElement coElement) {
        return hasValue(coElement.getSegment01()) || hasValue(coElement.getSegment02()) ||
                hasValue(coElement.getSegment03()) || hasValue(coElement.getSegment04()) ||
                hasValue(coElement.getSegment05()) || hasValue(coElement.getSegment06()) ||
                hasValue(coElement.getSegment07()) || hasValue(coElement.getSegment08()) ||
                hasValue(coElement.getSegment09()) || hasValue(coElement.getSegment10());
    }

    private boolean hasValue(Long segment) {
        return segment != null && segment != 0;
    }

    public void createGlForImport(Long cid, String uid, ApTransHeaderDTO apTransHeader, ExtendSalePersonDTO salePersonDTO,
                                  Set<Long> accountRevenueCost, Set<Long> accountExpense) {
//        String vendorCode = "";
//        Long vendorId = apTransHeader.getVendorId();
//        if (vendorId != null) {
//            var vendor = erpMdModuleService.findVendorDTOById(cid, uid, vendorId);
//            if (vendor != null) {
//                vendorCode = Objects.toString(vendor.getVendorCode(), "")
//                        + " - " +
//                        Objects.toString(vendor.getVendorName(), "");
//            }
//        }
        var transHeaderDTO = ApTransHeaderDTO.toGlTransHeaderDTO(apTransHeader);
//        transHeaderDTO.setObjectCode(vendorCode);
        transHeaderDTO.setExchangeRate(apTransHeader.getExchangeRate());
        transHeaderDTO.setFuncId(apTransHeader.getId());

        if (apTransHeader.getApDocType() != null) {
            if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.vendorInvoice.v())) {
                transHeaderDTO.setFuncType(Constants.FUNC_TYPE.vendor_invoice.v());
            } else if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.outGoingPayment.v())) {
                transHeaderDTO.setFuncType(Constants.FUNC_TYPE.vendor_outgoing_payment.v());
            } else if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.downPayment.v())) {
                transHeaderDTO.setFuncType(Constants.FUNC_TYPE.vendor_down_payment.v());
            } else if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.postWithClearing.v())) {
                transHeaderDTO.setFuncType(Constants.FUNC_TYPE.post_with_clearing.v());
            }
        }


        var listApDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid,
                apTransHeader.getId(), Constants.ENTITY_ACTIVE);
        List<GlTransDetailsDTO> listGlDetails = new ArrayList<>();

        for (var apToGlItem : listApDetails) {
            var itemGL = ApTransDetailDTO.toGlTransDetailsDTO(apToGlItem, transHeaderDTO);
            if (apToGlItem.getReferenceItemId() != null) {
                itemGL.setReferenceItemId(apToGlItem.getReferenceItemId());
            } else {
                itemGL.setReferenceItemId(apToGlItem.getId());
            }
            itemGL.setTransactionAmount(itemGL.getTransactionAmount().abs());
            itemGL.setLocalAmount(itemGL.getLocalAmount().abs());
            listGlDetails.add(itemGL);
        }
        transHeaderDTO.setItems(listGlDetails);

        var glHeaderDTO = glTransHeaderService.createGLForImport(cid, uid, transHeaderDTO,
                salePersonDTO, accountRevenueCost,
                accountExpense);
    }

    public Boolean existsByCoaId(Long cid, String uid, Long sobId) {
        return repo.existsByCoaId(cid, sobId, Constants.ENTITY_ACTIVE);
    }

    public List<String> accountInTransaction(Long cid, String uid, List<Long> headerIds) {
        List<String> response = new ArrayList<>();

        List<ApTransHeader> apTransHeaders = repo.findAllByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, headerIds);

        List<ApTransDetails> apTransDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdInAndStatus(cid, headerIds, Constants.ENTITY_ACTIVE);

        List<Long> accountIds = apTransDetails.stream().map(ApTransDetails::getAccountId).collect(Collectors.toList());

        var accounts = erpMdModuleService.listAccountByIds(cid, uid, new HashSet<>(accountIds));

        var periods = apTransHeaders.stream().map(ApTransHeader::getPeriodId).collect(Collectors.toList());

        Map<Long, List<ApTransDetails>> localAmountOfAccount = apTransDetails.stream()
                .collect(Collectors.groupingBy(ApTransDetails::getAccountId));

        Map<Long, ErpAccountDTO> ErpAccountDTOMap = accounts.stream().collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity()));

        List<AccountHistory> accountHistories = accountHistoryService.getListAccountHistoryByAccountIds(cid, accountIds, periods);

        Map<Long, List<AccountHistory>> accountHistoryMap = accountHistories.stream().collect(Collectors.groupingBy(AccountHistory::getAccountId));

        accountHistoryMap.forEach((accountId, detail) -> {
            BigDecimal endBalance = detail.stream()
                    .map(AccountHistory::getEndBalance)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            List<ApTransDetails> apTransDetailsAccount = localAmountOfAccount.get(accountId);

            BigDecimal localAmount = apTransDetailsAccount.stream()
                    .map(ApTransDetails::getLocalAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            if (ErpAccountDTOMap.get(accountId).getAccountType().equals(Constants.RECON_ACCOUNT_TYPE.account.v()) && endBalance.add(localAmount).compareTo(BigDecimal.ZERO) < 0) {
                response.add(ErpAccountDTOMap.get(accountId).getAccountCode());
            }
        });

        return response;
    }

    public ApTransHeaderDTO createAuto(Long cid, String uid, CreateApTransHeaderAutoDTO request) {
        validVendor(request.getVendorDTO());
        validAp(request);

        VendorDTO vendor = new VendorDTO();
        Long vendorDTOSaveId = null;
        if (request.getIsEmployee() != null && request.getIsEmployee()) {
            if (request.getVendorDTO() != null && request.getVendorDTO().getId() != null) {
                var vendorDTO = erpMdModuleService.findVendorById(cid, uid, request.getVendorDTO().getId());
                if (vendorDTO == null) {
                    vendor = MapperUtils.map(request.getVendorDTO(), VendorDTO.class);
                    vendor.setId(null);
                    vendor.setVendorGroupId(request.getVendorGroupId());
                    var vendorDTOSave = erpMdModuleService.saveVendor(cid, uid, vendor);
                    vendorDTOSaveId = vendorDTOSave.getId();
                }
            }
        }
        Map<String, Object> objectMap = repo.getCurrencyIdByCode(request.getCurrency(), cid, Constants.ENTITY_ACTIVE);
        Long currencyid = Long.parseLong(objectMap.get("id").toString());
        Long sobId = repo.findSobIdByCid(cid);
        Map<String, Object> optionalExchangeRate = repo.findExchangeRateByFromCurrency(currencyid, cid, Constants.ENTITY_ACTIVE);
//        List<Long> idsAPDetail = repo.findAccountIdByTransIdAndCid(cid, request.getTransactionTypeId());
        List<Map<String, Object>> idsAPDetail = repo.findAccountIdByTransIdAndCid(cid, request.getTransactionTypeId());
        Long accountId = null;
        Long debt = null;
        Long credit = null;


        if (idsAPDetail.get(0).get("get_all").equals(0)) {
            accountId = Long.parseLong(String.valueOf((BigInteger) idsAPDetail.get(0).get("id")));
        }
        if (idsAPDetail.get(0).get("get_all").equals(1)) {
            debt = repo.findAccountIdByTransIdAndCidAndAccRefDebt(cid, request.getTransactionTypeId());
            credit = repo.findAccountIdByTransIdAndCidAndAccRefCredit(cid, request.getTransactionTypeId());

        }
        Long priodId = repo.getPeriodByPostingDate(request.getPostingDate(), cid, Constants.ENTITY_ACTIVE);
        Long invoiceFormatId = repo.findInvoiceFormatIdById(request.getDocumentTypeId());

        CreateApTransHeaderDTO createApTransHeaderDTO = new CreateApTransHeaderDTO();
        createApTransHeaderDTO.setItems(new ArrayList<>());

        for (int i = 0; i < 2; i++) {
            ApTransDetailDTO apTransDetailDTO = new ApTransDetailDTO();
            apTransDetailDTO.setRecordType(i == 0 ? 1 : 2);
            if (idsAPDetail.get(0).get("get_all").equals(0)) {
                apTransDetailDTO.setAccountId(accountId);
            }
            if (i == 0 && idsAPDetail.get(0).get("get_all").equals(1)) {
                apTransDetailDTO.setAccountId(debt);
            }
            if (i == 1 && idsAPDetail.get(0).get("get_all").equals(1)) {
                apTransDetailDTO.setAccountId(credit);
            }
            apTransDetailDTO.setBaseAmount(request.getBaseAmount());
            apTransDetailDTO.setClearingStatus(1);
            apTransDetailDTO.setBlockStatus(1);
            apTransDetailDTO.setDescription(request.getDescription());

            apTransDetailDTO.setLocalAmount(
                    new BigDecimal(optionalExchangeRate.get("exchangerate").toString())
                            .multiply(request.getBaseAmount())
            );

            if (vendorDTOSaveId != null) {
                apTransDetailDTO.setVendorId(vendorDTOSaveId);
            } else {
                apTransDetailDTO.setVendorId(request.getVendorDTO().getId());
            }
            createApTransHeaderDTO.getItems().add(apTransDetailDTO);

        }
        createApTransHeaderDTO.setFromCurrencyId(currencyid);
        createApTransHeaderDTO.setDocDate(request.getDocDate());
        createApTransHeaderDTO.setPostingDate(request.getPostingDate());
        createApTransHeaderDTO.setPaymentMethod(Long.valueOf(request.getPaymentMethod()));
        createApTransHeaderDTO.setDescription(request.getDescription());
        createApTransHeaderDTO.setSobId(sobId);
        createApTransHeaderDTO.setDocumentTypeId(request.getDocumentTypeId());
        createApTransHeaderDTO.setTransactionTypeId(request.getTransactionTypeId());
        createApTransHeaderDTO.setExchangeRate(new BigDecimal(optionalExchangeRate.get("exchangerate").toString()));
        createApTransHeaderDTO.setPeriodId(priodId);
        createApTransHeaderDTO.setModuleId(request.getModuleId());
        createApTransHeaderDTO.setVendorId(vendorDTOSaveId != null ? vendorDTOSaveId : request.getVendorDTO().getId());
        createApTransHeaderDTO.setId(request.getVendorGroupId());
        createApTransHeaderDTO.setInvoiceFormatId(invoiceFormatId);
        createApTransHeaderDTO.setPostingType(1);
        createApTransHeaderDTO.setIsClearing(false);
        createApTransHeaderDTO.setCancelStatus(0);
        createApTransHeaderDTO.setTransStage(1);
        if (request.getFuncType() == 7) {
            createApTransHeaderDTO.setApDocType(2);
        } else if (request.getFuncType() == 9) {
            createApTransHeaderDTO.setApDocType(3);
        }
        ApTransHeaderDTO transHeaderDTO = create(cid, uid, createApTransHeaderDTO);
        return transHeaderDTO;
    }

    private void validAp(CreateApTransHeaderAutoDTO request) {
        if (request.getIsEmployee() == null) {
            throw new BusinessException("invalid-isEmployee");
        }
        if (request.getVendorGroupId() == null) {
            throw new BusinessException("invalid-vendor-group-id");
        }
        if (request.getDocDate() == null) {
            throw new BusinessException("invalid-docDate");
        }
        if (request.getPostingDate() == null) {
            throw new BusinessException("invalid-posting-date");
        }
        if (request.getPaymentMethod() == null) {
            throw new BusinessException("invalid-payment-method");
        }
        if (request.getBaseAmount() == null) {
            throw new BusinessException("invalid-base-amount");
        }
        if (request.getDocumentTypeId() == null) {
            throw new BusinessException("invalid-document-type-id");
        }
        if (request.getTransactionTypeId() == null) {
            throw new BusinessException("invalid-transaction-type-id");
        }
        if (request.getCurrency() == null || request.getCurrency().isEmpty()) {
            throw new BusinessException("invalid-currency");
        }
        if (request.getModuleId() == null) {
            throw new BusinessException("invalid-module-id");
        }
        if (request.getFuncType() == null) {
            throw new BusinessException("invalid-funcType");
        }
    }

    public void validVendor(VendorDTO request) {
        if (request == null) {
            throw new BusinessException("invalid-vendor");
        }
        if (StringUtils.isEmpty(request.getVendorCode())) {
            throw new BusinessException("invalid-vendor-code");
        }
        if (StringUtils.isEmpty(request.getVendorName())) {
            throw new BusinessException("invalid-vendor-name");
        }
    }

    public ApTransHeaderDTO changeStatus(Long cid, String uid, Long id, String state) {
        ApTransHeader courseHeader = repo.findByCompanyIdAndId(cid, id)
                .orElseThrow(() -> new BusinessException("transaction-header-not-found"));
        courseHeader.setState(state);
        courseHeader.setUpdateBy(uid);
        return ApTransHeader.toDTO(repo.save(courseHeader));
    }


    public ApTransHeader sendRequest(Long cid, Long id, String uid, Integer state, Set<String> include, String locale) {
        ApTransHeader form = repo.findByCompanyIdAndId(cid, id)
                .orElseThrow(() -> new EntityNotFoundException(ApTransHeader.class, id));
        if (Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
            workflowService.cancelRequest(RequestContext.of(cid, uid), form.getId(), "ap_trans_header", form.getType());
            form.setTransStage(state);
            treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.AP.v(), form.getId(), Constants.TRANSACTION_HEADER_STATUS.reject.v());
            repo.save(form);
            return form;
        }
        startProcess(cid, uid, form, locale);
        form.setTransStage(state);
        //tích hợp với FM Service để check ngân sách và các điều kiện kiểm soát
        try {
            if (cid.equals(properties.getCid()) && form.getDocumentNumber() != null) {
                var listTransactionItem = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, form.getId(), Constants.ENTITY_ACTIVE);
                IntegratedTransactionRequest integratedTransactionRequest = toIntegratedTransactionRequestPending(cid, uid, form, listTransactionItem, new HashSet<>());
                BudgetTransactionResponse valid = checkValidIntegration(cid, uid, integratedTransactionRequest);
                if (valid == null || valid.getCountError() > 0) {
                    throw new BusinessException("fm-data-processing-error");
                }
                shareTransactionAPI.create(RequestContext.of(cid, uid), integratedTransactionRequest);
            }
        } catch (Exception e) {
            log.error("Error integrating with FM Service: " + e.getMessage());
        }
        repo.save(form);
        return form;
    }

    public List<ApTransHeader> sendRequest(Long cid, String uid, List<CreateMultiApTransHeaderWfDTO> request, String locale) {
        List<ApTransHeader> apTransHeaders = request.stream()
                .map(dto -> {
                    ApTransHeader form = repo.findByCompanyIdAndId(cid, dto.getHeaderId())
                            .orElseThrow(() -> new EntityNotFoundException(ApTransHeader.class, dto.getHeaderId()));
                    if (Objects.equals(dto.getState(), Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
                        workflowService.cancelRequest(RequestContext.of(cid, uid), form.getId(), "ap_trans_header", form.getType());
                        form.setTransStage(dto.getState());
                        form.setLocale(locale);
                        treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.AP.v(), form.getId(), Constants.TRANSACTION_HEADER_STATUS.reject.v());
                        return form;
                    }
                    startProcess(cid, uid, form, locale);
                    form.setTransStage(dto.getState());
                    //tích hợp với FM Service để check ngân sách và các điều kiện kiểm soát
                    try {
                        if (cid.equals(properties.getCid()) && form.getDocumentNumber() != null) {
                            var listTransactionItem = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, form.getId(), Constants.ENTITY_ACTIVE);
                            IntegratedTransactionRequest integratedTransactionRequest = toIntegratedTransactionRequestPending(cid, uid, form, listTransactionItem, new HashSet<>());
                            BudgetTransactionResponse valid = checkValidIntegration(cid, uid, integratedTransactionRequest);
                            if (valid == null || valid.getCountError() > 0) {
                                throw new BusinessException("fm-data-processing-error");
                            }
                            shareTransactionAPI.create(RequestContext.of(cid, uid), integratedTransactionRequest);
                        }
                    } catch (Exception e) {
                        log.error("Error integrating with FM Service: " + e.getMessage());
                    }
                    return form;
                })
                .collect(Collectors.toCollection(ArrayList::new));

        return repo.saveAll(apTransHeaders);
    }

    private void startProcess(Long cid, String uid, ApTransHeader apTransHeader, String locale) {
        String entityName = Pattern.compile("(?=\\p{Upper})").splitAsStream(
                ApTransHeader.class.getSimpleName()).map(String::toLowerCase).collect(Collectors.joining("_"));
        Map<String, Object> variables = com.xdp.erp.accounting.utils.MapUtils.processMapperData(JsonObject.mapFrom(apTransHeader).getMap());
        workflowService.startRequest(RequestContext.of(cid, uid), apTransHeader.getId(), "ap_trans_header", apTransHeader.getType(), Constants.CLASS_NAME.AP.v(), variables);
        treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.AP.v(), apTransHeader.getId(), Constants.TRANSACTION_HEADER_STATUS.waiting.v());
    }

    // No @Transactional here: each rootId must commit/rollback independently (see finishRequest's
    // REQUIRES_NEW), so this method must not hold an outer transaction spanning the whole batch.
    public Map<String, Object> finishRequestMulti(Long cid, String uid, List<Long> rootIds, Integer state) {
        List<Long> successRootIds = new ArrayList<>();
        List<Map<String, Object>> failedItems = new ArrayList<>();

        // Go through the Spring proxy (not a plain `this` call) so finishRequest's own
        // @Transactional(REQUIRES_NEW) actually applies per item.
        ApTransHeaderService self = applicationContext.getBean(ApTransHeaderService.class);

        for (Long rootId : rootIds) {
            try {
                Map<String, Object> payload = new HashMap<>();
                payload.put("rootId", rootId);
                self.finishRequest(cid, uid, payload, state);
                successRootIds.add(rootId);
            } catch (Exception e) {
                Map<String, Object> failedItem = new HashMap<>();
                failedItem.put("rootId", rootId);
                failedItem.put("message", e.getMessage());
                failedItems.add(failedItem);
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("success", successRootIds);
        result.put("failed", failedItems);
        return result;
    }


    // REQUIRES_NEW: each call (single API hit or one item of finishRequestMulti) is its own atomic
    // unit of work — GL creation and the header state change must commit or roll back together, and
    // one item's failure must never affect another item's already-committed transaction.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void finishRequest(Long cid, String uid, Map<String, Object> payload, Integer state) {
        Long rootId = org.apache.commons.collections.MapUtils.getLong(payload, "rootId", 0L);
        Long processInstanceId = org.apache.commons.collections.MapUtils.getLong(payload, "processInstanceId", 0L);
        if (CompareUtil.compare(rootId, 0L) && CompareUtil.compare(processInstanceId, 0L)) {
            throw new BusinessException("invalid-workflow");
        }
        ApTransHeader apTransHeader = repo.findByCompanyIdAndId(cid, rootId)
                .orElseThrow(() -> new EntityNotFoundException(GlTransHeader.class, rootId));
        if (Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.approved.v()) &&
                !Objects.equals(apTransHeader.getTransStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            try {
                apTransHeader.setApproveBy(uid);
                apTransHeader.setApproveDate(Instant.now());
                apTransHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());

                var listAccountVendor = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.vendor.v());

                var listAccountCustomer = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.customer.v());

                // O(1) membership checks below instead of re-scanning listAccountVendor/listAccountCustomer
                // (each an O(n) linear scan) for every ap detail line, twice per line.
                Set<Long> vendorAccountIds = listAccountVendor.stream().map(ErpAccountDTO::getId).collect(Collectors.toSet());
                Set<Long> customerAccountIds = listAccountCustomer.stream().map(ErpAccountDTO::getId).collect(Collectors.toSet());

                createAcquisition(cid, uid, apTransHeader);

                var extendPeriod = erpMdModuleService.getPeriodByIdAndModuleId(cid, uid, apTransHeader.getPeriodId(), Constants.MODULE_ID.GL.v());

                if (extendPeriod.size() > 1) {
                    throw new BusinessException("period-is-invalid");
                }

                if (!extendPeriod.get(0).getIsOpen()) {
                    throw new BusinessException("please-open-period");
                }

                apTransHeader.setApproveBy(uid);
                apTransHeader.setApproveDate(Instant.now());

                apTransHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
                String vendorCode = "";
                Long vendorId = apTransHeader.getVendorId();
                if (vendorId != null) {
                    var vendor = erpMdModuleService.findVendorDTOById(cid, uid, vendorId);
                    if (vendor != null) {
                        vendorCode = Objects.toString(vendor.getVendorCode(), "")
                                + " - " +
                                Objects.toString(vendor.getVendorName(), "");
                    }
                }
                var transHeaderDTO = ApTransHeaderDTO.toGlTransHeaderDTO(apTransHeader.toDTO());
                var invoiceRoot = invoiceRepo.findByCompanyIdAndTransHeaderIdAndStatus(cid, apTransHeader.getId(), Constants.ENTITY_ACTIVE)
                        .orElse(new Invoice());

                //add invoice info to gl header
                transHeaderDTO.setInvoiceFormat(invoiceRoot.getInvoiceFormat());
                transHeaderDTO.setInvoiceSign(invoiceRoot.getInvoiceSign());
                transHeaderDTO.setInvoiceNumber(invoiceRoot.getInvoiceNumber());
                transHeaderDTO.setPartnerIssueId(invoiceRoot.getPartnerIssueId());
                transHeaderDTO.setTaxCategory(invoiceRoot.getTaxCategory());
                transHeaderDTO.setUrl(invoiceRoot.getUrl());
                transHeaderDTO.setInvoiceDate(invoiceRoot.getInvoiceDate());

                transHeaderDTO.setExchangeRate(apTransHeader.getExchangeRate());
                transHeaderDTO.setFuncId(apTransHeader.getId());
                transHeaderDTO.setCancelStatus(apTransHeader.getCancelStatus());
                transHeaderDTO.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());

                if (apTransHeader.getApDocType() != null) {
                    if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.vendorInvoice.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.vendor_invoice.v());
                    } else if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.vendorInvoicePo.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.vendor_invoice_po.v());
                    } else if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.outGoingPayment.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.vendor_outgoing_payment.v());
                    } else if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.downPayment.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.vendor_down_payment.v());
                    } else if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.postWithClearing.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.post_with_clearing.v());
                    }
                }

                var listApDetails = apTransDetailsRepo
                        .findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(
                                cid, apTransHeader.getId(), Constants.ENTITY_ACTIVE);
                List<GlTransDetailsDTO> listGlDetails = new ArrayList<>();
                var itemIds = listApDetails.stream().map(ApTransDetails::getId).toList();
                var listCoElements = coElementRepo.findByCompanyIdAndTransactionItemIdIn(cid, itemIds);
                Map<Long, CoElement> coElementMap = listCoElements.stream()
                        .collect(Collectors.toMap(
                                CoElement::getTransactionItemId,
                                x -> x
                        ));

                for (var apToGlItem : listApDetails) {
                    var itemGL = ApTransDetailDTO.toGlTransDetailsDTO(apToGlItem, transHeaderDTO);
                    itemGL.setReferenceItemId(
                            apToGlItem.getReferenceItemId() != null
                                    ? apToGlItem.getReferenceItemId()
                                    : apToGlItem.getId()
                    );
                    var coElement = coElementMap.getOrDefault(
                            apToGlItem.getId(),
                            new CoElement()
                    );
                    if (!coElement.isNew()) {
                        List<CoElementDetail> coElementDetails =
                                coElementDetailRepo.findByCompanyIdAndCoElementIdAndTypeAndStatus(
                                        cid,
                                        coElement.getId(),
                                        ConstantsAccounting.CO_ELEMENT_TYPE.CO_ELEMENT.v(),
                                        Constants.STATUS_ACTIVE
                                ).orElse(new ArrayList<>());
                        List<GlTransDetailsSegmentDTO> segmentDTOS =
                                coElementDetails.stream()
                                        .map(CoElementDetail::toDTOTrans)
                                        .toList();
                        itemGL.setSegments(segmentDTOS);
                    }
                    listGlDetails.add(itemGL);
                }

                transHeaderDTO.setItems(listGlDetails);

                var gl = glTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodIdAndStatus(cid, apTransHeader.getRootDocumentNumber(), apTransHeader.getPeriodId(), Constants.ENTITY_ACTIVE).orElse(new GlTransHeader());
                if (Objects.equals(apTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_OPEN)) {
                    transHeaderDTO.setCancelFromId(gl.getId());
                }
                Optional<GlTransHeader> existed = glTransHeaderRepo
                        .findByCompanyIdAndModuleIdAndFuncTypeAndFuncIdAndPeriodIdAndDocumentNumberAndTransactionTypeIdAndReferenceDocument(
                                cid, transHeaderDTO.getModuleId(), transHeaderDTO.getFuncType(), transHeaderDTO.getFuncId(),
                                transHeaderDTO.getPeriodId(), transHeaderDTO.getDocumentNumber(), transHeaderDTO.getTransactionTypeId(),
                                transHeaderDTO.getReferenceDocument());

                if (existed.isPresent()) {
                    throw new BusinessException(errorMessage("gl-already-exists", transHeaderDTO.getFuncId(), transHeaderDTO.getFuncType()));
                }

                var glHeaderDTO = glTransHeaderService.createGeneralLedgerV2(cid, uid, transHeaderDTO);

//                //Auto doi ung
//                if (listApDetails.stream().filter(o -> o.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)).collect(Collectors.toList()).size() == 1 || listApDetails.stream().filter(o -> o.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)).collect(Collectors.toList()).size() == 1) {
//                    offsettingAccountService.autoOffsettingDocument(cid, uid, Arrays.asList(glHeaderDTO.getId()));
//                }

                if (Objects.equals(apTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_OPEN)) {
                    if (!gl.isNew()) {
                        gl.setCancelStatus(Constants.CANCEL_STATUS_CANCEL);
                        gl.setCancelFromId(glHeaderDTO.getId());
                        gl.setUpdateBy(uid);
                        glTransHeaderRepo.save(gl);
                        glHeaderDTO.setCancelFromId(gl.getId());
                    }
                }

                // Pre-acquire every AccountVendorHistory / AccountCustomerHistory lock this transaction
                // will need, in one fixed ascending order, before touching any of them below. This is
                // what prevents a deadlock between two concurrent finishRequest calls whose detail lines
                // reference the same accounts/vendors/customers in a different order.
                Set<Long> historyLockKeys = new TreeSet<>();
                for (var d : listApDetails) {
                    if (vendorAccountIds.contains(d.getAccountId())) {
                        historyLockKeys.add(accountHistoryLockService.vendorKey(cid, d.getAccountId(), d.getVendorId()));
                    }
                    if (customerAccountIds.contains(d.getAccountId())) {
                        historyLockKeys.add(accountHistoryLockService.customerKey(cid, d.getAccountId(), d.getCustomerId()));
                    }
                }
                accountHistoryLockService.acquireAll(historyLockKeys);

                for (var apDetails : listApDetails) {
                    boolean isVendorAccount = vendorAccountIds.contains(apDetails.getAccountId());
                    //Save account vendor history
                    if (isVendorAccount) {
                        AccountVendorHistoryDTO dtoVendor = new AccountVendorHistoryDTO();
                        dtoVendor.setAccountId(apDetails.getAccountId());
                        dtoVendor.setPeriodId(glHeaderDTO.getPeriodId());
                        dtoVendor.setVendorId(apDetails.getVendorId());
                        if (apDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            dtoVendor.setDebitAmount(apDetails.getLocalAmount());
                            dtoVendor.setCreditAmount(BigDecimal.ZERO);
                        }

                        if (apDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            dtoVendor.setCreditAmount(apDetails.getLocalAmount());
                            dtoVendor.setDebitAmount(BigDecimal.ZERO);
                        }

                        accountVendorHistoryService.create(cid, uid, dtoVendor);
                    }

                    boolean isCustomerAccount = customerAccountIds.contains(apDetails.getAccountId());
                    //Save account customer history
                    if (isCustomerAccount) {
                        AccountCustomerHistoryDTO dtoCustomer = new AccountCustomerHistoryDTO();
                        dtoCustomer.setAccountId(apDetails.getAccountId());
                        dtoCustomer.setPeriodId(glHeaderDTO.getPeriodId());
                        dtoCustomer.setCustomerId(apDetails.getCustomerId());
                        if (apDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            dtoCustomer.setDebitAmount(apDetails.getLocalAmount());
                            dtoCustomer.setCreditAmount(BigDecimal.ZERO);
                        }

                        if (apDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            dtoCustomer.setCreditAmount(apDetails.getLocalAmount());
                            dtoCustomer.setDebitAmount(BigDecimal.ZERO);
                        }

                        accountCustomerHistoryService.create(cid, uid, dtoCustomer);
                    }

                    if (isRealReference(apDetails.getReferenceItemId(), apDetails.getId()) && Objects.equals(apTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_NORMAL)) {
                        var arTransDetails = arTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId());
                        var apTransDetails = apTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId());

                        if (arTransDetails.isPresent()) {
                            arTransDetails.get().setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                            arTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_CLOSE);
                            arTransDetails.get().setUpdateBy(uid);
                            arTransDetailsRepo.save(arTransDetails.get());
                        }

                        if (apTransDetails.isPresent()) {
                            apTransDetails.get().setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                            apTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_CLOSE);
                            apTransDetails.get().setUpdateBy(uid);
                            apTransDetailsRepo.save(apTransDetails.get());
                        }
                    }
                    /**
                     * process clearing status when cancel transaction
                     **/
                    if (Objects.equals(apTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_OPEN)) {
                        var apTransDetails = isRealReference(apDetails.getReferenceItemId(), apDetails.getId())
                                ? apTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId())
                                : Optional.<ApTransDetails>empty();
                        if (apTransDetails.isPresent()) {
                            apTransDetails.get().setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                            apTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                            apTransDetails.get().setUpdateBy(uid);
                            apTransDetailsRepo.save(apTransDetails.get());
                            var apTransDetailOthers = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, apTransDetails.get().getApTransHeaderId(), Constants.ENTITY_ACTIVE);
                            for (var apTransDetailOther : apTransDetailOthers) {
                                if (apTransDetailOther.getReferenceItemId() == null) {
                                    apTransDetailOther.setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                                    apTransDetailOther.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                                    apTransDetailOther.setUpdateBy(uid);
                                    apTransDetailsRepo.save(apTransDetailOther);
                                }
                            }
                            var apTransHeaderCancels = repo.findByCompanyIdAndDocumentNumberAndPeriodId(cid, apTransHeader.getRootDocumentNumber(), apTransHeader.getPeriodId());
                            for (var apTransHeaderCancel : apTransHeaderCancels) {
                                apTransHeaderCancel.setCancelStatus(Constants.CANCEL_STATUS_CANCEL);
//                                apTransHeaderCancel.setRootDocumentNumber(apTransHeader.getDocumentNumber());
                                apTransHeaderCancel.setUpdateBy(uid);
                                repo.save(apTransHeaderCancel);

                                var apTransHeaderCancelsOthers = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, apTransHeaderCancel.getId(), Constants.ENTITY_ACTIVE);
                                for (var apTransHeaderCancelsOther : apTransHeaderCancelsOthers) {
                                    apTransHeaderCancelsOther.setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                                    apTransHeaderCancelsOther.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                                    apTransHeaderCancelsOther.setUpdateBy(uid);
                                    apTransDetailsRepo.save(apTransHeaderCancelsOther);
                                }
                            }

                            if (isRealReference(apTransDetails.get().getReferenceItemId(), apTransDetails.get().getId())) {
                                var apTransDetailsRoot = apTransDetailsRepo.findByCompanyIdAndId(cid, apTransDetails.get().getReferenceItemId());
                                if (apTransDetailsRoot.isPresent()) {
                                    apTransDetailsRoot.get().setClearingStatus(Constants.CONTRA_STATUS_OPEN);
                                    apTransDetailsRoot.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                                    apTransDetailsRoot.get().setUpdateBy(uid);
                                    apTransDetailsRepo.save(apTransDetailsRoot.get());
                                }
                            }

                            var arTransHeaderCancels = arTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodId(cid, apTransHeader.getRootDocumentNumber(), apTransHeader.getPeriodId());
                            for (var arTransHeaderCancel : arTransHeaderCancels) {
                                arTransHeaderCancel.setCancelStatus(Constants.CANCEL_STATUS_CANCEL);
//                                arTransHeaderCancel.setRootDocumentNumber(apTransHeader.getDocumentNumber());
                                arTransHeaderCancel.setUpdateBy(uid);
                                arTransHeaderRepo.save(arTransHeaderCancel);

                                var arTransHeaderCancelsOthers = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, arTransHeaderCancel.getId(), Constants.ENTITY_ACTIVE);
                                for (var arTransHeaderCancelsOther : arTransHeaderCancelsOthers) {
                                    arTransHeaderCancelsOther.setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                                    arTransHeaderCancelsOther.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                                    arTransHeaderCancelsOther.setUpdateBy(uid);
                                    arTransDetailsRepo.save(arTransHeaderCancelsOther);

                                    var arTransDetailsRoot = isRealReference(arTransHeaderCancelsOther.getReferenceItemId(), arTransHeaderCancelsOther.getId())
                                            ? arTransDetailsRepo.findByCompanyIdAndId(cid, arTransHeaderCancelsOther.getReferenceItemId())
                                            : Optional.<ArTransDetails>empty();
                                    if (arTransDetailsRoot.isPresent()) {
                                        arTransDetailsRoot.get().setClearingStatus(Constants.CONTRA_STATUS_OPEN);
                                        arTransDetailsRoot.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                                        arTransDetailsRoot.get().setUpdateBy(uid);
                                        arTransDetailsRepo.save(arTransDetailsRoot.get());
                                    }
                                }
                            }
                        }
                    }
                    /**
                     * End process clearing status when cancel transaction
                     **/
                }

                if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.vendorInvoicePo.v())) {
                    List<PoIrHisDTO> poIrHisDTOList = new ArrayList<>();
                    listApDetails.forEach(apTransDetails -> {
                        if (apTransDetails.getPurchaseOrderId() != null) {
                            PoIrHisDTO poIrHisDTO = new PoIrHisDTO();
                            poIrHisDTO.setApDetailsId(apTransDetails.getId());
                            poIrHisDTO.setPoDetailsId(apTransDetails.getPurchaseOrderItemId());
                            poIrHisDTO.setPoHeaderId(apTransDetails.getPurchaseOrderId());
                            poIrHisDTO.setApQuantity(apTransDetails.getQuantity() == null ? 0 : apTransDetails.getQuantity());
                            poIrHisDTO.setApLocalAmount(apTransDetails.getLocalAmount() == null ? BigDecimal.ZERO : apTransDetails.getLocalAmount());
                            poIrHisDTO.setApBaseAmount(apTransDetails.getBaseAmount() == null ? BigDecimal.ZERO : apTransDetails.getBaseAmount());
                            poIrHisDTO.setTax(apTransDetails.getTaxId());
                            poIrHisDTO.setApDocType(apTransHeader.getApDocType());
                            poIrHisDTO.setRecordType(apTransDetails.getRecordType());
                            poIrHisDTO.setCurrency(apTransHeader.getFromCurrencyId());
                            poIrHisDTO.setTaxAmount(apTransDetails.getTaxAmount());
                            poIrHisDTOList.add(poIrHisDTO);
                        }
                    });
                    erpInvService.poHistoryFromAP(cid, uid, poIrHisDTOList);
                }
            } catch (Exception e) {
                log.error("Error while creating integrated transaction request: {}", e.getMessage(), e);
                // Must rethrow: this block creates the GL entry and mutates apTransHeader's approval
                // state. Swallowing the error here would let repo.save(apTransHeader) below persist
                // the header as approved even though the GL was never created.
                throw (e instanceof RuntimeException re) ? re : new BusinessException(e.getMessage());
            }
        } else if (Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
            var listApDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, apTransHeader.getId(), Constants.ENTITY_ACTIVE);
            for (var apDetails : listApDetails) {
                if (isRealReference(apDetails.getReferenceItemId(), apDetails.getId()) && (apTransHeader.getCancelStatus() == Constants.CANCEL_STATUS_NORMAL || apTransHeader.getCancelStatus() == null)) {
                    var arTransDetails = arTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId());
                    var apTransDetails = apTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId());

                    if (arTransDetails.isPresent()) {
                        arTransDetails.get().setClearingStatus(Constants.CONTRA_STATUS_OPEN);
                        arTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                        arTransDetails.get().setUpdateBy(uid);
                        arTransDetailsRepo.save(arTransDetails.get());
                    }

                    if (apTransDetails.isPresent()) {
                        apTransDetails.get().setClearingStatus(Constants.CONTRA_STATUS_OPEN);
                        apTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                        apTransDetails.get().setUpdateBy(uid);
                        apTransDetailsRepo.save(apTransDetails.get());
                    }
                }
                /**
                 * process clearing status when cancel transaction
                 **/
                if (apTransHeader.getCancelStatus() == Constants.CANCEL_STATUS_OPEN && isRealReference(apDetails.getReferenceItemId(), apDetails.getId())) {
                    var arTransDetails = arTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId());
                    if (arTransDetails.isPresent()) {
                        arTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                        arTransDetails.get().setUpdateBy(uid);
                        arTransDetailsRepo.save(arTransDetails.get());
                    }
                    var apTransDetails = apTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId());
                    if (apTransDetails.isPresent()) {
                        apTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                        apTransDetails.get().setUpdateBy(uid);
                        apTransDetailsRepo.save(apTransDetails.get());
                    }
                }
                /**
                 * End process clearing status when cancel transaction
                 **/
                apDetails.setStatus(Constants.ENTITY_ACTIVE);
                apDetails.setUpdateBy(uid);
                apTransDetailsRepo.save(apDetails);
            }
            apTransHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.reject.v());
        }
        else {
//            apTransHeader.setTransStage(state);
//            apTransHeader.setApproveBy(uid);
//            apTransHeader.setApproveDate(Instant.now());
        }
        log.info("---> AP.finishRequest() ---> state: {}", state);
        log.info("---> AP.finishRequest() ---> form: {}", apTransHeader);
        try {
            if (cid.equals(properties.getCid()) && apTransHeader.getDocumentNumber() != null) {
                Integer fmSate = MapStateFM.mapPRState(apTransHeader.getTransStage());
                if (fmSate != null) {
                    shareTransactionAPI.changeStatusBy(RequestContext.of(cid, uid), SOURCE,"AP_" + apTransHeader.getPrintFormatNumber(), fmSate);
                }
            }
        } catch (Exception e) {
            log.error("Error sysn state: {} to fm {} ", apTransHeader.getTransStage(), e.getMessage());
        }
        repo.save(apTransHeader);
        treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.AP.v(), apTransHeader.getId(), apTransHeader.getTransStage());
    }

//    public Long getByProcessInstance(Long cid, String uid, Long processInstanceId) {
//        return repo.findByCompanyIdAndProcessInstanceId(cid, processInstanceId)
//                .map(ApTransHeader::getId)
//                .orElse(null);
//    }

    public CreateApTransHeaderDTO mapRequestSCMToCreateApTransHeaderDTO(Long cid, Map<String, Object> mapper) {
        CreateApTransHeaderDTO createApTransHeaderDTO = objectMapper.convertValue(mapper, CreateApTransHeaderDTO.class);
        String uid = createApTransHeaderDTO.getCreateBy() != null ? createApTransHeaderDTO.getCreateBy() : "system";
//        DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, createApTransHeaderDTO.getDocumentTypeId());
//        createApTransHeaderDTO.setInvoiceFormatId(documentTypeDTO.getInvoiceFormatId());
//        createApTransHeaderDTO.setPrintFormatId(documentTypeDTO.getPrintFormatId());
        createApTransHeaderDTO.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
        createApTransHeaderDTO.setModuleId(Constants.MODULE_ID.AP.v());
        createApTransHeaderDTO.setTransStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
        createApTransHeaderDTO.setCreateBy("system");
        if (Objects.equals(createApTransHeaderDTO.getDescription(), null)) {
            createApTransHeaderDTO.setDescription("Create AP from SCM");
        }
        createApTransHeaderDTO.setApproveBy(uid);
        createApTransHeaderDTO.setApproveDate(Instant.now());

        createApTransHeaderDTO.setProcessInstanceName(
                Objects.equals(createApTransHeaderDTO.getProcessInstanceName(), null) ? "Create AP from SCM" : createApTransHeaderDTO.getProcessInstanceName()
        );
        createApTransHeaderDTO.setIsPaymentBlock(
                !Objects.equals(createApTransHeaderDTO.getIsPaymentBlock(), null) && createApTransHeaderDTO.getIsPaymentBlock());
        createApTransHeaderDTO.setIsClearing(
                !Objects.equals(createApTransHeaderDTO.getIsClearing(), null) && createApTransHeaderDTO.getIsClearing());
        createApTransHeaderDTO.setCancelStatus(
                Objects.equals(createApTransHeaderDTO.getCancelStatus(), null) ? 0 : createApTransHeaderDTO.getCancelStatus());
        createApTransHeaderDTO.setApDocType(Constants.AP_DOC_TYPE.vendorInvoice.v());
        if (createApTransHeaderDTO.getPaymentMethod() == null) {
            createApTransHeaderDTO.setPaymentMethod(Long.valueOf(Constants.AR_PAYMENT_METHOD_CASH));
        }
        if (createApTransHeaderDTO.getValid() == null) {
            createApTransHeaderDTO.setValid(1);
        }
        createApTransHeaderDTO.setDocDate(Instant.now());

        createApTransHeaderDTO.getItems().forEach(detail -> {
            detail.setClearingStatus(Objects.equals(detail.getClearingStatus(), null) ? 1 : detail.getClearingStatus());
            detail.setBlockStatus(Objects.equals(detail.getBlockStatus(), null) ? 1 : detail.getBlockStatus());
            detail.setVendorId(Objects.equals(detail.getVendorId(), null) ? createApTransHeaderDTO.getVendorId() : detail.getVendorId());
        });

        return createApTransHeaderDTO;
    }

    public void updateCoElement(
            Long cid,
            String uid,
            List<ApTransDetailDTO> items,
            List<ApTransDetails> oldItems
    ) {
        if (items == null) {
            items = new ArrayList<>();
        }
        if (oldItems == null) {
            oldItems = new ArrayList<>();
        }

        List<Long> itemIds = items.stream()
                .map(ApTransDetailDTO::getId)
                .filter(Objects::nonNull)
                .toList();

        List<CoElement> cos = itemIds.isEmpty()
                ? new ArrayList<>()
                : coElementRepo.findByCompanyIdAndTransactionItemIdIn(cid, itemIds);

        Map<Long, CoElement> coByTransactionItemId = cos.stream()
                .filter(o -> o.getTransactionItemId() != null)
                .collect(Collectors.toMap(
                        CoElement::getTransactionItemId,
                        Function.identity(),
                        (a, b) -> a
                ));

        List<Long> coIds = cos.stream()
                .map(CoElement::getId)
                .filter(Objects::nonNull)
                .toList();

        List<CoElementDetail> oldDetails = coIds.isEmpty()
                ? new ArrayList<>()
                : coElementDetailRepo.findByCompanyIdAndCoElementIdInAndStatusAndType(
                cid,
                coIds,
                Constants.ENTITY_ACTIVE,
                ConstantsAccounting.CO_ELEMENT_TYPE.CO_ELEMENT.v()
        ).orElseGet(ArrayList::new);

        Map<Long, CoElementDetail> detailById = oldDetails.stream()
                .filter(o -> o.getId() != null)
                .collect(Collectors.toMap(
                        CoElementDetail::getId,
                        Function.identity(),
                        (a, b) -> a
                ));

        Map<Long, List<CoElementDetail>> detailByCoId = oldDetails.stream()
                .filter(o -> o.getCoElementId() != null)
                .collect(Collectors.groupingBy(CoElementDetail::getCoElementId));

        Set<Long> accountIds = items.stream()
                .map(ApTransDetailDTO::getAccountId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        var accounts = accountIds.isEmpty()
                ? new ArrayList<ErpAccountDTO>()
                : erpMdModuleService.listAccountByIds(cid, uid, accountIds);

        Map<Long, ErpAccountDTO> accountById = accounts.stream()
                .filter(o -> o.getId() != null)
                .collect(Collectors.toMap(
                        ErpAccountDTO::getId,
                        Function.identity(),
                        (a, b) -> a
                ));

        List<CoElement> saveCos = new ArrayList<>();

        for (ApTransDetailDTO itemDTO : items) {
            if (itemDTO.getId() == null) {
                continue;
            }

            CoElement co = coByTransactionItemId.getOrDefault(itemDTO.getId(), new CoElement());

            if (co.isNew()) {
                if (!hasSegment(itemDTO)) {
                    continue;
                }

                CoElementDTO coElementDTO = CoElement.toDTOFromApDetailsDTO(cid, uid, itemDTO);
                co = CoElement.of(cid, uid, coElementDTO);

                co.setCompanyId(cid);
                co.setCreateBy(uid);
                co.setUpdateBy(uid);
                co.setStatus(Constants.ENTITY_ACTIVE);
                co.setTransactionItemId(itemDTO.getId());
            } else {
                MapperUtils.copy(itemDTO, co, "createBy", "createDate", "version", "status", "companyId", "id", "transactionItemId"
                );
                co.setUpdateBy(uid);
            }

            if (hasSegment(itemDTO) && co.getAccountId() != null) {
                var account = accountById.get(itemDTO.getAccountId());

                if (account != null && account.getAccountType() != null) {
                    if (account.getAccountType() != 1 && account.getAccountType() != 3) {
                        co.setStatus(Constants.ENTITY_INACTIVE);
                    } else {
                        co.setStatus(Constants.ENTITY_ACTIVE);
                    }
                }
            }

            if (co.getTransactionItemId() != null) {
                saveCos.add(co);
            }
        }

        List<CoElement> savedCos = saveCos.isEmpty()
                ? new ArrayList<>()
                : coElementRepo.saveAll(saveCos);

        Map<Long, CoElement> savedCoByTransactionItemId = savedCos.stream()
                .filter(o -> o.getTransactionItemId() != null)
                .collect(Collectors.toMap(
                        CoElement::getTransactionItemId,
                        Function.identity(),
                        (a, b) -> a
                ));

        List<CoElementDetail> saveDetails = new ArrayList<>();

        for (ApTransDetailDTO itemDTO : items) {
            if (itemDTO.getId() == null || itemDTO.getSegments() == null) {
                continue;
            }

            CoElement co = savedCoByTransactionItemId.get(itemDTO.getId());

            if (co == null || co.getId() == null) {
                continue;
            }

            Set<Long> requestSegmentIds = itemDTO.getSegments().stream()
                    .map(GlTransDetailsSegmentDTO::getId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());

            for (GlTransDetailsSegmentDTO segment : itemDTO.getSegments()) {
                if (segment.getId() != null) {
                    CoElementDetail detail = detailById.get(segment.getId());

                    if (detail == null) {
                        continue;
                    }

                    MapperUtils.copy(segment, detail, "createBy", "createDate", "version", "status", "companyId", "id", "coElementId"
                    );

                    detail.setUpdateBy(uid);
                    saveDetails.add(detail);
                } else {
                    CoElementDetail detail = new CoElementDetail();

                    MapperUtils.copy(
                            segment, detail, "id",
                            "companyId", "createBy", "createDate", "updateBy", "updateDate", "version", "status", "coElementId"
                    );

                    detail.setCompanyId(cid);
                    detail.setCreateBy(uid);
                    detail.setUpdateBy(uid);
                    detail.setStatus(Constants.ENTITY_ACTIVE);
                    detail.setCoElementId(co.getId());
                    detail.setType(ConstantsAccounting.CO_ELEMENT_TYPE.CO_ELEMENT.v());

                    saveDetails.add(detail);
                }
            }

            List<CoElementDetail> oldDetailsOfCo = detailByCoId.getOrDefault(co.getId(), List.of());

            for (CoElementDetail oldDetail : oldDetailsOfCo) {
                if (oldDetail.getId() != null && !requestSegmentIds.contains(oldDetail.getId())) {
                    oldDetail.setStatus(Constants.ENTITY_INACTIVE);
                    oldDetail.setUpdateBy(uid);
                    saveDetails.add(oldDetail);
                }
            }
        }

        if (!saveDetails.isEmpty()) {
            coElementDetailRepo.saveAll(saveDetails);
        }

        List<Long> oldItemIds = oldItems.stream()
                .map(ApTransDetails::getId)
                .filter(Objects::nonNull)
                .toList();

        if (!oldItemIds.isEmpty()) {
            List<CoElement> oldCos = coElementRepo.findByCompanyIdAndTransactionItemIdIn(cid, oldItemIds);

            Set<Long> currentItemIds = new HashSet<>(itemIds);

            List<CoElement> inactiveCos = oldCos.stream()
                    .filter(co -> co.getTransactionItemId() != null)
                    .filter(co -> !currentItemIds.contains(co.getTransactionItemId()))
                    .peek(co -> {
                        co.setStatus(Constants.ENTITY_INACTIVE);
                        co.setUpdateBy(uid);
                    })
                    .toList();

            if (!inactiveCos.isEmpty()) {
                coElementRepo.saveAll(inactiveCos);
            }
        }
    }

    public ImportModelResponse<CreateApTransHeader> validateImport(Long cid, String uid, List<CreateApTransHeader> requests) {
        if (CollectionUtils.isEmpty(requests)) throw new BusinessException(AppConstants.ValidationCode.data_not_found);
        int line = 1;
        int duplicate = 0;
        List<CreateApTransHeader> listValid = new ArrayList<>();
        List<CreateApTransHeader> listInValid = new ArrayList<>();
        List<CreateApTransHeader> listDuplicate = new ArrayList<>();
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
        List<ManagementAccountingDTO> managementAccountingDTOS = erpMdModuleService.getAccountManagementDTOs(cid, uid);
        List<Long> accountIdList = managementAccountingDTOS.stream()
                .map(ManagementAccountingDTO::getAccountId)
                .filter(Objects::nonNull)
                .toList();
        List<ErpAccountDTO> ErpAccountDTOList = erpMdModuleService.listAccountByIds(cid, uid, ListIds);
        for (CreateApTransHeader request : requests) {
            boolean valid = true;
            List<String> fieldErrs = new ArrayList<>();
            List<String> errMessages = new ArrayList<>();
            if (Objects.isNull(request.getTransactionTypeId())) {
                valid = false;
                fieldErrs.add("transactionTypeId");
                errMessages.add(MessageContext.getMessage("transaction_type_id_is_null", new Object[]{line}));
            }
            if (Objects.isNull(request.getFromCurrencyId())) {
                valid = false;
                fieldErrs.add("currencyId");
                errMessages.add(MessageContext.getMessage("currency_id_is_null", new Object[]{line}));
            }
            if (Objects.isNull(request.getPostingDate())) {
                valid = false;
                fieldErrs.add("postingDate");
                errMessages.add(MessageContext.getMessage("posting_date_is_null", new Object[]{line}));
            }
            if (Objects.isNull(request.getDocDate())) {
                valid = false;
                fieldErrs.add("docDate");
                errMessages.add(MessageContext.getMessage("doc_date_is_null", new Object[]{line}));
            }
            if (Objects.isNull(request.getVendorId())) {
                valid = false;
                fieldErrs.add("vendorId");
                errMessages.add(MessageContext.getMessage("vendor_id_is_null", new Object[]{line}));
            }
            if (Objects.isNull(request.getSobId())) {
                valid = false;
                fieldErrs.add("sobId");
                errMessages.add(MessageContext.getMessage("sob_id_is_null", new Object[]{line}));
            }
            if (Objects.isNull(request.getDescription())) {
                valid = false;
                fieldErrs.add("description");
                errMessages.add(MessageContext.getMessage("description_is_null", new Object[]{line}));
            }
            if (Objects.isNull(request.getPeriodId())) {
                valid = false;
                fieldErrs.add("periodId");
                errMessages.add(MessageContext.getMessage("period_id_is_null", new Object[]{line}));
            }
            if (request.getExchangeRate() == null) {
                valid = false;
                fieldErrs.add("exchangeRate");
                errMessages.add(MessageContext.getMessage("exchange_rate_is_null", new Object[]{line}));
            }
            //moduleId
            if (Objects.isNull(request.getModuleId())) {
                valid = false;
                fieldErrs.add("moduleId");
                errMessages.add(MessageContext.getMessage("module_id_is_null", new Object[]{line}));
            }
            //postingType
            if (Objects.isNull(request.getPostingType())) {
                valid = false;
                fieldErrs.add("postingType");
                errMessages.add(MessageContext.getMessage("posting_type_is_null", new Object[]{line}));
            }
            //Description
            if (Objects.isNull(request.getDescription())) {
                valid = false;
                fieldErrs.add("description");
                errMessages.add(MessageContext.getMessage("description_must_be_null", new Object[]{line}));
            }
            Set<Long> listAccountIds = new HashSet<Long>();
            for (var item : request.getItems()) {
                if (Objects.isNull(item.getDescription())) {
                    valid = false;
                    fieldErrs.add("description");
                    errMessages.add(MessageContext.getMessage("description_must_be_null", new Object[]{line}));
                }

                if (item.getAccountId() != null) {
                    listAccountIds.add(item.getAccountId());
                } else {
                    valid = false;
                    fieldErrs.add("items");
                    errMessages.add(MessageContext.getMessage("account_id_is_null", new Object[]{line}));
                    break;
                }
            }
            List<ErpAccountDTO> accountIds = ErpAccountDTOList.stream()
                    .filter(account -> listAccountIds.contains(account.getId()))
                    .toList();

            for (var accountId : accountIds) {
                if (accountId.getCurrencyId().equals(baseExchangeRate.getFromCurrency())) {
                    continue;
                } else {
                    if (accountId.getCurrencyId().equals(request.getFromCurrencyId())) {
                        continue;
                    } else {
                        valid = false;
                        fieldErrs.add("items");
                        errMessages.add(MessageContext.getMessage("currency-account-not-equals-currency-transaction", new Object[]{line}));
                        break;
                    }
                }
            }
            BigDecimal debit = BigDecimal.ZERO;
            BigDecimal credit = BigDecimal.ZERO;
            for (ApTransDetailDTO glItem : request.getItems()) {
                //validate credit - debit = 0
                if (glItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    if (glItem.getLocalAmount() != null) {
                        debit = debit.add(glItem.getLocalAmount());
                    }
                } else {
                    if (glItem.getLocalAmount() != null) {
                        credit = credit.add(glItem.getLocalAmount());
                    }
                }
                Long accountId = glItem.getAccountId();
                if (accountIdList.contains(accountId)) {
                    if (Objects.isNull(glItem.getSegments()) || glItem.getSegments().isEmpty()) {
                        valid = false;
                        fieldErrs.add("items");
                        errMessages.add(MessageContext.getMessage("segment_is_null", new Object[]{line}));
                    }
                }
            }
            if (debit.abs().subtract(credit.abs()).compareTo(BigDecimal.ZERO) != 0) {
                valid = false;
                fieldErrs.add("items");
                errMessages.add(MessageContext.getMessage("debit_and_credit_not_equal", new Object[]{line}));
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
        ImportModelResponse<CreateApTransHeader> response = new ImportModelResponse<>();
        response.setListInvalid(listInValid);
        response.setListValid(listValid);
        response.setListDuplicate(listDuplicate);
        response.setCountDuplicate(duplicate);
        return response;
    }

    public List<CreateApTransHeader> importAp(Long cid, String uid, List<CreateApTransHeader> requests) {
        ImportModelResponse<CreateApTransHeader> result = validateImport(cid, uid, requests);
        if (result.getListInvalid() != null && !result.getListInvalid().isEmpty()) {
            throw new BusinessException("data-invalid");
        }
        List<ApTransHeaderDTO> results = new ArrayList<>();
        List<ApTransHeader> savedHeaders = new ArrayList<>();
        List<ApTransDetails> savedDetails = new ArrayList<>();
        List<CoElement> savedCoElements = new ArrayList<>();
        List<CoElementDetail> savedCoElementDetails = new ArrayList<>();
        Long salePersonId = null;
        //create transaction header
        if (!uid.equals("system")) {
            ExtendSalePersonDTO salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);
            salePersonId = salePersonDTO.getId();
        } else {
            salePersonId = 1L;
        }
        // Batch fetch period 1 lần cho cả import thay vì gọi getPeriod() per-row (tránh N+1 REST call).
        List<Long> periodIds = requests.stream()
                .map(CreateApTransHeader::getPeriodId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, Long> periodFiscalYearMap = periodIds.isEmpty() ? Collections.emptyMap()
                : erpMdModuleService.listPeriodByIds(cid, uid, periodIds).stream()
                .filter(p -> p.getId() != null && p.getFiscalYearId() != null)
                .collect(Collectors.toMap(PeriodDTO::getId, PeriodDTO::getFiscalYearId, (a, b) -> a));
        for (CreateApTransHeader request : requests) {
            request.setSalePersonId(salePersonId);
            ApTransImport apByImport = createApByImport(cid, uid, request, false, periodFiscalYearMap);
            ApTransHeader apTransHeader = apByImport.getApTransHeader();
            if (apTransHeader != null) {
                savedHeaders.add(apTransHeader);
            }
            List<ApTransDetails> glTransDetails = apByImport.getApTransDetails();
            if (glTransDetails != null && !glTransDetails.isEmpty()) {
                savedDetails.addAll(glTransDetails);
            }
            List<CoElement> coElements = apByImport.getSavedCoElements();
            if (coElements != null && !coElements.isEmpty()) {
                savedCoElements.addAll(coElements);
            }
            List<CoElementDetail> coElementDetails = apByImport.getSavedCoElementDetails();
            if (coElementDetails != null && !coElementDetails.isEmpty()) {
                savedCoElementDetails.addAll(coElementDetails);
            }
        }
        List<ApTransHeader> apTransHeaders = runningImportRepo.insertApTransHeader(cid, uid, savedHeaders);
        List<ApTransDetails> apTransDetails = runningImportRepo.insertApTransDetails(cid, uid, savedDetails);
        List<CoElement> coElements = runningImportRepo.insertOrUpdateCoElement(cid, uid, savedCoElements);
        List<CoElementDetail> coElementDetails = runningImportRepo.insertOrUpdateCoElementDetail(cid, uid, savedCoElementDetails);
        return requests;
    }

    /**
     * fiscalYearId không có trong CreateApTransHeader (DTO import) — derive từ periodId trước khi lưu,
     * tra trong map đã batch-fetch sẵn (xem importAp()) thay vì gọi REST per-row.
     */
    private void syncFiscalYearId(ApTransHeader apTransHeader, Map<Long, Long> periodFiscalYearMap) {
        if (apTransHeader.getPeriodId() == null) {
            return;
        }
        Long fiscalYearId = periodFiscalYearMap.get(apTransHeader.getPeriodId());
        if (fiscalYearId != null) {
            apTransHeader.setFiscalYearId(fiscalYearId);
        }
    }

    @Transactional
    public ApTransImport createApByImport(Long cid, String uid, CreateApTransHeader request, boolean postFm, Map<Long, Long> periodFiscalYearMap) {
        ApTransImport mapResult = new ApTransImport();
        List<ApTransDetails> listDetails = new ArrayList<>();
        ApTransHeader apTransHeader = ApTransHeader.of(cid, uid, request);
        apTransHeader.setId(null);
        apTransHeader.setCompanyId(cid);
        apTransHeader.setCreateBy(uid);
        apTransHeader.setUpdateBy(uid);
        apTransHeader.setStatus(Constants.ENTITY_ACTIVE);
        apTransHeader.setType("AP");
        syncFiscalYearId(apTransHeader, periodFiscalYearMap);
        apTransHeader.setId(SnowflakeId.getInstance().nextId());
        request.setDocumentNumber(apTransHeader.getDocumentNumber());
        if(request.getBaseLineDate() != null) {
            apTransHeader.setBaseLineDate(request.getBaseLineDate());
        }
        if(request.getTermId() != null){
            apTransHeader.setTermId(request.getTermId());
            // Lay du lieu Dieu khoan thanh toan Map theo ID
            Map<Long, TermDTO> termDTOByMap = CommonDataUtils.getTermDTOByMap(cid, uid, org.apache.commons.lang3.StringUtils.EMPTY);
            TermDTO termDTO = termDTOByMap.getOrDefault(request.getTermId(), new TermDTO());
            if (request.getBaseLineDate() != null) {
                apTransHeader.setBaseLineDate(
                        request.getBaseLineDate()
                );
                Instant baseDate = request.getBaseLineDate();

                Instant newDate = baseDate.plus(
                        Math.toIntExact(termDTO.getTerm()),
                        ChronoUnit.DAYS
                );
                // set due date
                apTransHeader.setDueDate(newDate);
            }
        }
        if(request.getInternalUnit() != null){
            apTransHeader.setInternalTransaction(true);
            apTransHeader.setInternalUnit(request.getInternalUnit());
        }
        //create invoiceFormatLog
        if (request.getDocumentNumber() == null || request.getDocumentNumber().isEmpty()) {
            String documentNumber = generateCode(cid, uid, apTransHeader.getPostingDate());
            apTransHeader.setDocumentNumber(documentNumber);
        }
        /*
        DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, request.getDocumentTypeId());
        // create printFormatLog
        if (documentTypeDTO.getPrintFormatId() != null && request.getPrintFormatNumber() == null) {
            PrintFormatLogDTO printFormatLogDTO = new PrintFormatLogDTO();
            printFormatLogDTO.setHeaderTransId(apTransHeader.getId());
            printFormatLogDTO.setPrintFormatId(documentTypeDTO.getPrintFormatId());
            printFormatLogDTO.setPostingDate(request.getPostingDate());
            var printFormatLog = erpMdModuleService.createPrintFormatLog(cid, uid, printFormatLogDTO);
            apTransHeader.setPrintFormatNumber(printFormatLog.getFormat());
        }
        */
        //coElement
        List<Integer> accountType = new ArrayList<>();
        accountType.add(Constants.ACCOUNT_TYPE_REVENUE_COST);
        accountType.add(Constants.ACCOUNT_TYPE_BALANCE_SHEET);
        accountType.add(Constants.ACCOUNT_TYPE_EXPENSE_ITEM);
        String accountTypeStr = accountType.stream()
                .map(Object::toString)
                .collect(Collectors.joining(","));

        List<ErpAccountDTO> listAccountByType = erpMdModuleService.listAccountIds(cid, uid, accountTypeStr); //type of account

        List<Long> accountsRevenueCost = new ArrayList<>();
        List<Long> accountsBalanceSheet = new ArrayList<>();
        List<Long> accountsExpense = new ArrayList<>();

        for (ErpAccountDTO ErpAccountDTO : listAccountByType) {
            if (ErpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_REVENUE_COST)) {
                accountsRevenueCost.add(ErpAccountDTO.getId());
            }
            if (ErpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_BALANCE_SHEET)) {
                accountsBalanceSheet.add(ErpAccountDTO.getId());
            }
            if (ErpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_EXPENSE_ITEM)) {
                accountsExpense.add(ErpAccountDTO.getId());
            }
        }
        //insert invoice
        var resultInvoice = new InvoiceDTO();
        if(request.getInvoiceDate() != null){
            var invoiceDTO = new InvoiceDTO();
            invoiceDTO.setTransHeaderId(apTransHeader.getId());
            invoiceDTO.setInvoiceFormat(request.getInvoiceFormat());
            invoiceDTO.setInvoiceNumber(request.getInvoiceNo());
            invoiceDTO.setPartnerIssueId(request.getPartnerIssueId());
            invoiceDTO.setInvoiceSign(request.getInvoiceSign());
            invoiceDTO.setUrl(request.getUrl());
            invoiceDTO.setInvoiceDate(request.getInvoiceDate());
            invoiceDTO.setTaxType(Constants.TAX_TYPE.input.v());
            invoiceDTO.setPostingDate(request.getPostingDate());
            invoiceDTO.setSrcApp(Constants.MODULE_ID.AP.v());
            invoiceDTO.setTaxCategory(request.getTaxCategory());
            resultInvoice = invoiceService.create(cid, uid, invoiceDTO);
        }
        List<CoElement> savedCoElements = new ArrayList<>();
        List<CoElementDetail> savedCoElementDetails = new ArrayList<>();
        //end invoice
        for (ApTransDetailDTO item : request.getItems()) {
            CoElement coElement;
            List<CoElementDetail> savedCoElementDetailList = new ArrayList<>();
            item.setApTransHeaderId(apTransHeader.getId());
            ApTransDetails arTransDetails = createTransDetailImport(cid, uid, request.getPostingType(), item, apTransHeader);
            item.setId(arTransDetails.getId());
            listDetails.add(arTransDetails);
            if (hasSegment(item)) {
                //create coElement
                item.setId(arTransDetails.getId());
                coElement = createCoElementImport(cid, uid, item, accountsRevenueCost, accountsExpense, savedCoElementDetailList);
                savedCoElements.add(coElement);
                savedCoElementDetails.addAll(savedCoElementDetailList);
            }
        }
        mapResult.setApTransHeader(apTransHeader);
        mapResult.setApTransDetails(listDetails);
        mapResult.setSavedCoElements(savedCoElements);
        mapResult.setSavedCoElementDetails(savedCoElementDetails);
        return mapResult;
    }


    private CoElement createCoElementImport(Long cid, String uid, ApTransDetailDTO item, List<Long> accountsRevenueCost, List<Long> accountsExpense
            , List<CoElementDetail> savedCoElementDetails) {
        CoElementDTO coElementDTO = CoElement.toDTOFromApDetailsDTO(cid, uid, item);
        CoElement coElement = CoElement.of(cid, uid, coElementDTO);

        coElement.setCompanyId(cid);
        coElement.setCreateBy(uid);
        coElement.setUpdateBy(uid);
        coElement.setStatus(Constants.ENTITY_ACTIVE);
        coElement.setId(SnowflakeId.getInstance().nextId());
        if (accountsRevenueCost.contains(item.getAccountId()) || accountsExpense.contains(item.getAccountId())) {
            coElement.setTransactionItemId(item.getId());
            List<GlTransDetailsSegmentDTO> segments = item.getSegments();
            if (segments != null && !segments.isEmpty()) {
                for (GlTransDetailsSegmentDTO segment : segments) {
                    CoElementDetail coElementDetail;
                    coElementDetail = createCoElementDetailImport(cid, uid, segment, coElement);
                    savedCoElementDetails.add(coElementDetail);
                }
            }
        }
        return coElement;
    }

    public CoElementDetail createCoElementDetailImport(Long cid, String uid, GlTransDetailsSegmentDTO segment, CoElement coElement) {
        CoElementDetailDTO coaSegmentDTO = CoElementDetail.toDTOFromGlTransDetailsSegment(cid, uid, segment);
        CoElementDetail coElementDetail = CoElementDetail.of(cid, uid, coaSegmentDTO);

        coElementDetail.setCompanyId(cid);
        coElementDetail.setCreateBy(uid);
        coElementDetail.setUpdateBy(uid);
        coElementDetail.setStatus(Constants.ENTITY_ACTIVE);
        coElementDetail.setCoElementId(coElement.getId());
        coElementDetail.setTransactionItemId(coElement.getTransactionItemId());
        coElementDetail.setTransactionHeaderId(coElement.getTransactionHeaderId());
        coElementDetail.setType(ConstantsAccounting.CO_ELEMENT_TYPE.CO_ELEMENT.v());
        coElementDetail.setId(SnowflakeId.getInstance().nextId());
        return coElementDetail;
//        coElementDetailRepo.save(coElementDetail);
    }

    private ApTransDetails createTransDetailImport(Long cid, String uid, Integer postingType,
                                                   ApTransDetailDTO item, ApTransHeader apTransHeader) {
        ApTransDetails apTransDetails = ApTransDetails.of(cid, uid, item);
        if ((postingType == null || postingType.equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) && apTransHeader.getModuleId().equals(Constants.MODULE_ID.AP.v())) {
            if (apTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                if (apTransDetails.getLocalAmount() != null && apTransDetails.getLocalAmount().compareTo(BigDecimal.ZERO) > 0) {
                    apTransDetails.setLocalAmount(apTransDetails.getLocalAmount().negate());
                }
                if (apTransDetails.getTransferAmount() != null && apTransDetails.getTransferAmount().compareTo(BigDecimal.ZERO) > 0) {
                    apTransDetails.setTransferAmount(apTransDetails.getTransferAmount().negate());
                }
                if (apTransDetails.getBaseAmount() != null && apTransDetails.getBaseAmount().compareTo(BigDecimal.ZERO) > 0) {
                    apTransDetails.setBaseAmount(apTransDetails.getBaseAmount().negate());
                }
            } else if (apTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                if (apTransDetails.getLocalAmount() != null && apTransDetails.getLocalAmount().compareTo(BigDecimal.ZERO) < 0) {
                    apTransDetails.setLocalAmount(apTransDetails.getLocalAmount().negate());
                }
                if (apTransDetails.getTransferAmount() != null && apTransDetails.getTransferAmount().compareTo(BigDecimal.ZERO) < 0) {
                    apTransDetails.setTransferAmount(apTransDetails.getTransferAmount().negate());
                }
                if (apTransDetails.getBaseAmount() != null && apTransDetails.getBaseAmount().compareTo(BigDecimal.ZERO) < 0) {
                    apTransDetails.setBaseAmount(apTransDetails.getBaseAmount().negate());
                }
            }
        } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.invert.v()) && apTransHeader.getModuleId().equals(Constants.MODULE_ID.AP.v())) { //ghi dao
            //RecordType 1 -> 2 || RecordType 2 -> 1
            if (apTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                apTransDetails.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                apTransDetails.setLocalAmount(apTransDetails.getLocalAmount().negate());
                apTransDetails.setTransferAmount(apTransDetails.getTransferAmount().negate());
                apTransDetails.setBaseAmount(apTransDetails.getBaseAmount().negate());
            } else if (apTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                apTransDetails.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
            }
        } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am
            //RecordType 1 -> - || RecordType 2 -> +
            if (apTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                if (apTransDetails.getLocalAmount().compareTo(BigDecimal.ZERO) > 0)
                    apTransDetails.setLocalAmount(apTransDetails.getLocalAmount().negate());
                if (apTransDetails.getTransferAmount().compareTo(BigDecimal.ZERO) > 0)
                    apTransDetails.setTransferAmount(apTransDetails.getTransferAmount().negate());
                if (apTransDetails.getBaseAmount().compareTo(BigDecimal.ZERO) > 0)
                    apTransDetails.setBaseAmount(apTransDetails.getBaseAmount().negate());
            }
        }
        apTransDetails.setId(SnowflakeId.getInstance().nextId());
        apTransDetails.setCompanyId(cid);
        apTransDetails.setCreateBy(uid);
        apTransDetails.setUpdateBy(uid);
        apTransDetails.setStatus(Constants.ENTITY_ACTIVE);
        apTransDetails.setVendorId(apTransHeader.getVendorId());
        if (apTransHeader.getModuleId().equals(Constants.MODULE_ID.AP.v())) {
            apTransDetails.setReferenceItemId(apTransDetails.getId());
        }
        return apTransDetails;
    }

    public String generateCode(Long cid, String uid, Instant date) {
        return supportService.generateCode(
                cid, uid,
                ConstantsAccounting.EntityType.gl_trans_header,
                null, date
        );
    }


    public ApTransHeaderDTO checkSyncFromScm(Long cid, String uid, EventRequest<Map<String, Object>> request) {
        Map<String, Object> mapper = request.getPayload();
        CreateApTransHeaderDTO createApTransHeaderDTO = mapRequestSCMToCreateApTransHeaderDTO(request.getCompanyId(), mapper);
        return createGeneralWithoutValid(cid, uid, createApTransHeaderDTO);
    }

    public TaskCountResponse countTask(RequestContext context) {
        return repo.countTaskSummary(context.getCompanyId(), context.getRequester());
    }
}
