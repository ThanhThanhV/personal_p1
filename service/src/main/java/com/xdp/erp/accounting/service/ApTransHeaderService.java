package com.xdp.erp.accounting.service;


import com.xdp.erp.accounting.new_feature.service.TreasuryImportService;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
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
import com.xdp.erp.accounting.new_feature.client.ScmInvoiceShareService;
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
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.erp.accounting.service.print.VoucherAttachmentBuilder;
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
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.xdp.erp.accounting.utils.ErrorUtil;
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
    private final ClearingBalanceService clearingBalanceService;
    // Công nợ theo hoá đơn (cấp header) - xem docs/thanh-toan-theo-hoa-don.md
    private final HeaderClearingService headerClearingService;
    private final ApInvoicesToPayService apInvoicesToPayService;
    private final TreasuryPaymentRepo treasuryPaymentRepo;
    // Mã cấu hình tự tạo chứng từ (MD) dùng cho process-create thanh toán NCC
    private static final String PAY_SUPPLIER_CODE_TYPE = "PAY_SUPPLIER";

    private final ArTransHeaderRepo arTransHeaderRepo;

    private final ArTransDetailsRepo arTransDetailsRepo;

    private final ErpMdModuleService erpMdModuleService;
    private final VoucherAttachmentBuilder voucherAttachmentBuilder;

    private final CoElementRepo coElementRepo;

    private final InvoiceService invoiceService;

    private final InvoiceRepo invoiceRepo;

    private final GlTransHeaderService glTransHeaderService;

    private final AccountHistoryService accountHistoryService;

    private final AccountVendorHistoryService accountVendorHistoryService;

    private final AccountCustomerHistoryService accountCustomerHistoryService;

    private final PartnerCurrencyHistoryService partnerCurrencyHistoryService;

    private final AccountVendorHistoryRepo accountVendorHistoryRepo;

    private final GlTransHeaderRepo glTransHeaderRepo;

    private final GlTransDetailsRepo glTransDetailsRepo;

    private final OffsettingHeaderRepo offsettingHeaderRepo;

    private final OffsettingItemRepo offsettingItemRepo;

    private final ErpInvService erpInvService;

    private final DataProcessAutoCreateRepo dataProcessAutoCreateRepo;
    private final ObjectMapper objectMapper;

    private final ShareTransactionAPI shareTransactionAPI;

    private final static String SOURCE = "erp-accounting-service-v2";
    private final static String TYPE = "ERP-AP";
    private final FmServiceProperties properties;

    private final WorkflowService workflowService;

    private final CoElementDetailRepo coElementDetailRepo;

    private final RunningImportRepo runningImportRepo;
    private final TreasuryImportService treasuryImportService;

    private SupportService supportService;

    private final ApplicationContext applicationContext;
    private final AccountHistoryLockService accountHistoryLockService;
    private final TreasuryPaymentService treasuryPaymentService;
    private final ScmInvoiceShareService scmInvoiceShareService;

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
                throw new BusinessException(Constants.ValidationCode.company_code_is_inactive);
            } else {
                obj.setSalePersonId(salePersonDTO.getId());
            }
        }
        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setType("AP");
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        if (!ObjectUtils.isEmpty(request.getDocumentNumber())) { // need to check impact id request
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

        Map<Long, ErpAccountDTO> mapAccount = erpMdModuleService.listAccountByIds(cid, uid, payload.getItems().stream().map(ApTransDetailDTO::getAccountId).collect(Collectors.toSet())).stream().collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity()));
        Map<Long, TaxDTO> taxDTOMap = new HashMap<>();
        List<Long> taxtIds = payload.getItems().stream().map(ApTransDetailDTO::getTaxId).filter(Objects::nonNull).collect(Collectors.toList());
        if (!taxtIds.isEmpty()) {
            taxDTOMap = erpMdModuleService.getListTaxByIds(cid, uid, taxtIds, Constants.ENTITY_ACTIVE).stream().collect(Collectors.toMap(TaxDTO::getId, Function.identity()));
        }


        for (ApTransDetailDTO detailsDTO : payload.getItems()) {
            long activityCenterId = 0L;
            if (Objects.isNull(detailsDTO.getActivityCenterId())) continue;
            ErpAccountDTO erpAccountDTO = mapAccount.get(detailsDTO.getAccountId());
            if (Objects.isNull(erpAccountDTO)) {
                throw new BusinessException(errorMessage("account-not-found-by-id", detailsDTO.getAccountId()));
            }
            String accountCode = erpAccountDTO.getAccountCode();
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
        Map<Long, ErpAccountDTO> mapAccount = erpMdModuleService.listAccountByIds(cid, uid, items.stream().map(ApTransDetails::getAccountId).collect(Collectors.toSet())).stream().collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity()));
        Map<Long, TaxDTO> taxDTOMap = new HashMap<>();
        List<Long> taxtIds = items.stream().map(ApTransDetails::getTaxId).filter(Objects::nonNull).collect(Collectors.toList());
        if (!taxtIds.isEmpty()) {
            taxDTOMap = erpMdModuleService.getListTaxByIds(cid, uid, taxtIds, Constants.ENTITY_ACTIVE).stream().collect(Collectors.toMap(TaxDTO::getId, Function.identity()));
        }


        for (ApTransDetails detailsDTO : items) {
            long activityCenterId = 0L;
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
            ErpAccountDTO erpAccountDTO = mapAccount.get(detailsDTO.getAccountId());
            if (Objects.isNull(erpAccountDTO)) {
                throw new BusinessException(errorMessage("account-not-found-by-id", detailsDTO.getAccountId()));
            }
            String accountCode = erpAccountDTO.getAccountCode();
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


    public Page<Map<String, Object>> search(Long cid, String search, String transactionTypeIds, String fromCurrencyIds, String transactionStages, Instant fromDate, Instant toDate, Long vendorId, Pageable pageable) {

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

        return repo.search(cid, StringUtils.lowerCase(search), transactionTypeIdsToQuery, fromCurrencyIdsToQuery, transactionStagesToQuery, fromDate, toDate, vendorId, pageable);
    }

    public Page<ApDocumentDTO> searchAllDocument(Long cid, String uid, Long vendorId, Instant fromDate, Instant toDate, String search, String transStageIds, Pageable pageable) {

        var listApDocument = new ArrayList<ApDocumentDTO>();

        var listTransStageIds = new ArrayList<Integer>();

        for (String x : transStageIds.split(",")) {
            listTransStageIds.add(Integer.parseInt(x));
        }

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

                if (amountPrepaid.compareTo(BigDecimal.ZERO) != 0 || amountTotalPayment.compareTo(BigDecimal.ZERO) != 0) {
                    apDocument.setPrepaidAmount(amountPrepaid);
                    apDocument.setTotalPaymentAmount(amountTotalPayment);
                    apDocument.setRemainingAmount((amountTotalPayment.add(amountPrepaid)).multiply(BigDecimal.valueOf(-1)));
                    if (apTransHeader.getApDocType().equals(Constants.AP_DOC_TYPE.postWithClearing.v())){
                        BigDecimal total = Optional.of(amountTotalPayment)
                                .orElse(BigDecimal.ZERO)
                                .abs();
                        BigDecimal transfer = Optional.of(amountTransfer)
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

        return new PageImpl<>(listApDocument.subList(start, end), pageable, listApDocument.size());
    }

    /**
     * Dữ liệu điền file đính kèm Phiếu chi (Mẫu 02-TT) cho chứng từ AP. payload: {"rootId": id chứng từ AP}.
     * Người nhận tiền / địa chỉ lấy theo nhà cung cấp (VendorDTO); số tiền = tổng phát sinh Nợ.
     */
    public Map<String, Object> actionAttachment(Long cid, String uid, Map<String, Object> payload) {
        Long rootId = org.apache.commons.collections.MapUtils.getLong(payload, "rootId", 0L);
        if (CompareUtil.compare(rootId, 0L)) {
            throw new BusinessException(Constants.ValidationCode.data_not_found);
        }
        ApTransHeader header = repo.findByCompanyIdAndId(cid, rootId)
                .orElseThrow(() -> new EntityNotFoundException(ApTransHeader.class, rootId));

        String receiverName = "";
        String receiverAddress = "";
        if (header.getVendorId() != null) {
            try {
                VendorDTO vendor = erpMdModuleService.findVendorDTOById(cid, uid, header.getVendorId());
                if (vendor != null) {
                    receiverName = Objects.toString(vendor.getVendorName(), "");
                    receiverAddress = Objects.toString(vendor.getAddress1(), "");
                }
            } catch (Exception e) {
                log.warn("actionAttachment: failed to load vendor {} for cid={}", header.getVendorId(), cid, e);
            }
        }

        List<Long> debitAccountIds = new ArrayList<>();
        List<Long> creditAccountIds = new ArrayList<>();
        BigDecimal debitTotal = BigDecimal.ZERO;
        for (ApTransDetails d : apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(
                cid, header.getId(), Constants.ENTITY_ACTIVE)) {
            if (Constants.TRANSACTION_RECORD_TYPE_DEBIT.equals(d.getRecordType())) {
                debitAccountIds.add(d.getAccountId());
                debitTotal = debitTotal.add(d.getLocalAmount() != null ? d.getLocalAmount().abs() : BigDecimal.ZERO);
            } else {
                creditAccountIds.add(d.getAccountId());
            }
        }

        return voucherAttachmentBuilder.build(cid, uid, new VoucherAttachmentBuilder.VoucherSource(
                header.getDocumentNumber(), header.getPostingDate(), header.getDescription(), header.getReferenceDocument(),
                header.getSobId(), header.getFromCurrencyId(), receiverName, receiverAddress,
                debitAccountIds, creditAccountIds, debitTotal));
    }

    public Page<ApDocumentDTO> filterDocument(Long cid, String uid, ApTransHeaderFilterReq req, Integer statusWork, Pageable pageable) {

        req.setToDate(req.getToDate() != null ? req.getToDate().plus(1, ChronoUnit.DAYS) : null);
        var listApDocument = new ArrayList<ApDocumentDTO>();

        String search = req.getSearch() == null ? "#" : req.getSearch();

        var listAccount = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.vendor.v());

        var allowedAccountIds = listAccount.stream()
                .map(ErpAccountDTO::getId)
                .collect(Collectors.toSet());

        var listAccountIds = req.getAccountIds() != null && !req.getAccountIds().isEmpty()
                ? req.getAccountIds().stream()
                .filter(allowedAccountIds::contains)
                .distinct()
                .toList()
                : new ArrayList<>(allowedAccountIds);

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
                (req.getTransactionTypeIds() == null || req.getTransactionTypeIds().isEmpty())
                        ? null
                        : req.getTransactionTypeIds(),
                cancelStatuses,
                cancelStatusEmpty,
                search,
                req.getApDocType(),
                statusWork,
                uid,
                listAccountIds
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

        List<ApTransDetails> listDetails;
        Map<Long, List<ApTransDetails>> mapDetails = new HashMap<>();
        if (!listApTrans.isEmpty()) {
            listDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdInAndAccountIdInAndStatus(cid, listApTransIds, listAccountIds, Constants.ENTITY_ACTIVE);
            if (!listDetails.isEmpty()) {
                mapDetails = listDetails.stream().
                        collect(Collectors.groupingBy(ApTransDetails::getApTransHeaderId));
            }

            List<String> documentNumbers = listDetails.stream()
                    .map(ApTransDetails::getDocumentNumberHeader)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();

            List<Long> vendorIds = listApTrans.stream()
                    .map(ApTransHeader::getVendorId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();
            List<Map<String, Object>> arTransHeaderRefs = repo.listDoctypeFromItem(
                    cid,
                    documentNumbers,
                    vendorIds
            );

            // gom nhom truoc theo documentNumber (1 trong 2 dieu kien so khop goc) de thu hep danh sach
            // truoc khi loc theo vendorId - giu nguyen thu tu va dieu kien so sanh cu, chi giam pham vi quet
            Map<String, List<Map<String, Object>>> arTransHeaderRefsByDocNumber = arTransHeaderRefs.stream()
                    .collect(Collectors.groupingBy(x -> (String) x.get("documentNumber")));

            for (ApTransHeader apTransHeader : listApTrans) {

                var invoice = invoiceByTransHeaderId.getOrDefault(apTransHeader.getId(), new Invoice());

                var apDocument = new ApDocumentDTO();

                var amountPrepaid = BigDecimal.ZERO;
                var amountTotalPayment = BigDecimal.ZERO;

                if (mapDetails.containsKey(apTransHeader.getId())) {
                    List<ApTransDetails> details = mapDetails.get(apTransHeader.getId());
                    for (var paymentDetails : details) {

                        if (Objects.equals(apTransHeader.getApDocType(), Constants.AP_DOC_TYPE.postWithClearing.v()) ||
                                (Objects.equals(apTransHeader.getApDocType(), Constants.AP_DOC_TYPE.outGoingPayment.v())
                                        && Boolean.TRUE.equals(apTransHeader.getIsClearing()))) {
                            var arTransHeaderRef = arTransHeaderRefsByDocNumber
                                    .getOrDefault(paymentDetails.getDocumentNumberHeader(), Collections.emptyList())
                                    .stream().filter(x ->
                                    Objects.equals(x.get("vendorId"), apTransHeader.getVendorId())
                            ).findFirst().orElse(null);
                            if (arTransHeaderRef != null && Objects.equals(arTransHeaderRef.get("apDocType"), Constants.AP_DOC_TYPE.downPayment.v())) {
                                amountPrepaid = amountPrepaid.add(paymentDetails.getLocalAmount());
                            } else if (arTransHeaderRef != null) {
                                amountTotalPayment = amountTotalPayment.add(paymentDetails.getLocalAmount());
                            }
                        } else {
                            if (Objects.equals(apTransHeader.getApDocType(), Constants.AP_DOC_TYPE.downPayment.v()))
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
                if (amountPrepaid.compareTo(BigDecimal.ZERO) != 0 || amountTotalPayment.compareTo(BigDecimal.ZERO) != 0) {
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

        return new PageImpl<>(listApDocument.size() > 1 ? listApDocument.subList(start, end) : listApDocument, pageable, listApDocument.size());
    }

    private boolean hasSegment(ApTransDetailDTO item) {
        return item.getSegments() != null && !item.getSegments().isEmpty();
    }

    /**
     * update Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/

    /**
     * Công nợ theo hoá đơn (docs/thanh-toan-theo-hoa-don.md): hoá đơn chỉ 1 TK công nợ; dòng thanh toán / cấn trừ không
     * được trả hoá đơn đang bị chứng từ khác giữ và không vượt số còn lại của hoá đơn. Chứng từ huỷ không kiểm tra
     * thanh toán (nó tham chiếu dòng của chứng từ gốc đã đóng).
     */
    private void validateHeaderClearing(Long cid, String uid, Long currentHeaderId, CreateApTransHeaderDTO request) {
        if (request.getItems() == null || request.getItems().isEmpty()) {
            return;
        }
        headerClearingService.validateSinglePayableAccount(cid, uid, HeaderClearingService.Module.AP, request.getApDocType(),
                request.getItems().stream()
                        .map(i -> new HeaderClearingService.LineRef(i.getId(), i.getAccountId(), i.getReferenceItemId()))
                        .toList());
        Integer cancelStatus = request.getCancelStatus();
        if (cancelStatus == null || Objects.equals(cancelStatus, Constants.CANCEL_STATUS_NORMAL)) {
            headerClearingService.validatePayments(cid, uid, currentHeaderId, request.getItems().stream()
                    .filter(i -> i.getReferenceItemId() != null && !Objects.equals(i.getReferenceItemId(), i.getId()))
                    .map(i -> new HeaderClearingService.PaymentRef(i.getReferenceItemId(), i.getBaseAmount(), i.getLocalAmount()))
                    .toList());
        }
    }

    // @Transactional: sửa header + dòng + liên kết phải nguyên tử, và để khoá chống thanh toán trùng trong
    // validateHeaderClearing giữ tới khi commit (create / markDelete đã có @Transactional)
    @Transactional
    public ApTransHeaderDTO update(Long cid, String uid, Long id, CreateApTransHeaderDTO request) {
        validateTaxApTransDetailsFromPo(cid, uid, request);
        erpMdModuleService.validateLeafAccounts(cid, uid, request.getItems().stream()
                .map(ApTransDetailDTO::getAccountId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));
        ApTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        var listItem = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderId(cid, obj.getId());
        // Hoá đơn đang được chứng từ này tham chiếu TRƯỚC khi sửa (dòng cũ có thể bị bỏ) - để tính lại công nợ header
        var clearingBefore = headerClearingService.collectAffected(cid, HeaderClearingService.Module.AP, obj.getId());
        if (!Objects.equals(obj.getTransStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            validateHeaderClearing(cid, uid, obj.getId(), request);
        }

        ArTransHeader arTransHeader = arTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodIdAndStatus(cid, request.getDocumentNumber(), request.getPeriodId(), Constants.ENTITY_ACTIVE).orElse(new ArTransHeader());
        if (!arTransHeader.isNew()) {
            arTransHeader.setDescription(request.getDescription());
            arTransHeader.setUpdateBy(uid);
            arTransHeaderRepo.save(arTransHeader);
        }

        ApTransHeader apTransHeaderOther = repo.findByCompanyIdAndDocumentNumberAndPeriodIdAndIdIsNotAndStatus(
                cid, request.getDocumentNumber(), request.getPeriodId(), id, Constants.ENTITY_ACTIVE).orElse(new ApTransHeader());
        if (!apTransHeaderOther.isNew()) {
            apTransHeaderOther.setDescription(request.getDescription());
            apTransHeaderOther.setUpdateBy(uid);
            repo.save(apTransHeaderOther);
        }

        // GL sinh từ AP lúc duyệt dùng cùng số chứng từ + kỳ của chính AP (toGlTransHeaderDTO) — không lấy
        // kỳ của arTransHeader (chỉ tồn tại ở chứng từ bù trừ, AP thường sẽ là null -> không tìm thấy GL).

        GlTransHeader glTransHeader = glTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodIdAndStatus(
                cid,
                obj.getDocumentNumber(),
                obj.getPeriodId(),
                Constants.ENTITY_ACTIVE).orElse(new GlTransHeader());

        if (!glTransHeader.isNew()) {
            glTransHeader.setDescription(request.getDescription());
            glTransHeader.setUpdateBy(uid);
            glTransHeaderRepo.save(glTransHeader);
        }

        // Chứng từ đã gửi duyệt/đã duyệt không cho sửa số tiền (xem nhánh waiting/approved bên dưới) -> bỏ qua kiểm tra Nợ = Có
        boolean isPostedDoc = obj.getTransStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v())
                || obj.getTransStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v());
        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        if (!request.getItems().isEmpty()) {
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
            throw new BusinessException(Constants.ValidationCode.items_can_not_be_empty);
        }
        debit = debit.setScale(0, RoundingMode.HALF_UP);
        credit = credit.setScale(0, RoundingMode.HALF_UP);
        if (!isPostedDoc && debit.subtract(credit).compareTo(BigDecimal.ZERO) != 0) {
            throw new BusinessException(Constants.ValidationCode.debit_and_credit_not_equal);
        }

        List<ApTransDetailDTO> currentItems = new ArrayList<>();
        if (obj.getTransStage().equals(Constants.TRANSACTION_HEADER_STATUS.draft.v())) {
            request.setDocumentNumber(obj.getDocumentNumber());
            Long oldHeaderVendorId = obj.getVendorId();
            MapperUtils.copyWithoutAudit(request, obj);
            syncFiscalYearId(cid, uid, obj);
            Long headerVendorId = obj.getVendorId() != null ? obj.getVendorId() : oldHeaderVendorId;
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
                // FE có thể không truyền vendorId ở dòng: dòng đang giữ NCC riêng (khác header cũ) thì giữ nguyên,
                // còn lại (dòng mới, hoặc trước đó được điền theo header) thì lấy theo dòng tham chiếu / header mới.
                if (Objects.isNull(itemDTO.getVendorId())) {
                    Long existVendorId = existItems.getVendorId();
                    Long referenceItemId = itemDTO.getReferenceItemId() != null ? itemDTO.getReferenceItemId() : existItems.getReferenceItemId();
                    itemDTO.setVendorId(existVendorId != null && !existVendorId.equals(oldHeaderVendorId)
                            ? existVendorId
                            : resolveDetailVendorId(cid, referenceItemId, existItems.getId(), headerVendorId));
                }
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
                            if (item.getLocalAmount() != null) {
                                item.setLocalAmount(item.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                            if (item.getBaseAmount() != null) {
                                item.setBaseAmount(item.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                        } else if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            item.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                        }

                    } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am
                        //RecordType 1 -> - || RecordType 2 -> +
                        if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            if (item.getLocalAmount() != null) {
                                item.setLocalAmount(item.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                            if (item.getBaseAmount() != null) {
                                item.setBaseAmount(item.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                            }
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

                    if (item.getLocalAmount() != null) {
                        item.setLocalAmount(item.getLocalAmount().setScale(0, RoundingMode.HALF_UP));
                    }
                    item = apTransDetailsRepo.save(item);
                    itemDTO.setId(item.getId());
                    if (hasSegment(itemDTO)) {
                        coElement.setTransactionItemId(item.getId());
                    }
                } else {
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
                            if (existItems.getLocalAmount() != null) {
                                existItems.setLocalAmount(existItems.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                            if (existItems.getBaseAmount() != null) {
                                existItems.setBaseAmount(existItems.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                        } else if (existItems.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            existItems.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                        }

                    } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am
                        //RecordType 1 -> - || RecordType 2 -> +
                        if (existItems.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            if (existItems.getLocalAmount() != null) {
                                existItems.setLocalAmount(existItems.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                            if (existItems.getBaseAmount() != null) {
                                existItems.setBaseAmount(existItems.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                        }
                    }
                    existItems.setCompanyId(cid);
                    existItems.setUpdateBy(uid);
                    if (existItems.getLocalAmount() != null) {
                        existItems.setLocalAmount(existItems.getLocalAmount().setScale(0, RoundingMode.HALF_UP));
                    }
                    existItems = apTransDetailsRepo.save(existItems);
                }
                currentItems.add(itemDTO);
            }
            updateCoElement(cid, uid, currentItems, listItem);
        } else if (obj.getTransStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v()) || obj.getTransStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {

            obj.setReferenceDocument(request.getReferenceDocument());
            obj.setIsPaymentBlock(request.getIsPaymentBlock());
            obj.setDescription(request.getDescription());

            List<GlTransDetails> glDetailsOfDoc = glTransHeader.isNew()
                    ? List.of()
                    : glTransDetailsRepo.findByCompanyIdAndGlTransHeaderIdAndStatus(cid, glTransHeader.getId(), Constants.ENTITY_ACTIVE);
            Set<Long> usedGlDetailIds = new HashSet<>();

            for (var itemDTO : request.getItems()) {
                for (var item : listItem) {
                    if (Objects.equals(item.getId(), itemDTO.getId())) {

                        // Chứng từ đã gửi duyệt/đã duyệt đã sinh GL + công nợ: chỉ cho sửa diễn giải, hạn thanh toán
                        // và segment; các trường hạch toán giữ nguyên theo DB để AP không lệch với GL.
                        lockPostingFields(itemDTO, item);
                        if (Objects.isNull(itemDTO.getVendorId())) {
                            itemDTO.setVendorId(resolveDetailVendorId(cid, item.getReferenceItemId(), item.getId(), obj.getVendorId()));
                        }
                        item.setDescription(itemDTO.getDescription());
                        if (itemDTO.getDueDate() != null) {
                            item.setDueDate(itemDTO.getDueDate());
                        }
                        item.setUpdateBy(uid);
                        item = apTransDetailsRepo.save(item);
                        currentItems.add(itemDTO);

                        CoElementDTO glCoElementDTO = CoElement.toDTOFromApDetailsDTO(cid, uid, itemDTO);
                        List<GlTransDetailsSegmentDTO> glSegments = itemDTO.getSegments();

                        GlTransDetails glTransDetails = glTransHeaderService.findGlDetailBySourceItem(cid, glDetailsOfDoc, usedGlDetailIds,
                                item.getId(), item.getReferenceItemId(), item.getAccountId(), item.getRecordType());
                        if (glTransDetails != null) {
                            glTransDetails.setDescription(item.getDescription());
                            glTransDetails.setUpdateBy(uid);
                            glTransDetailsRepo.save(glTransDetails);
                            glTransHeaderService.syncCoElementSegmentToGl(cid, uid, glTransDetails.getId(), glTransDetails.getGlTransHeaderId(), glCoElementDTO, glSegments);
                        }
                        
                        ArTransDetails arTransDetails = arTransDetailsRepo.findByCompanyIdAndArTransHeaderIdAndIndexItemAndStatus(
                                cid, arTransHeader.getId(), item.getIndexItem(), Constants.ENTITY_ACTIVE
                        ).orElse(null);
                        if (arTransDetails != null) {
                            arTransDetails.setDescription(item.getDescription());
                            arTransDetails.setUpdateBy(uid);
                            arTransDetailsRepo.save(arTransDetails);

                            glTransDetails = glTransHeaderService.findGlDetailBySourceItem(cid, glDetailsOfDoc, usedGlDetailIds,
                                    arTransDetails.getId(), arTransDetails.getReferenceItemId(), arTransDetails.getAccountId(), arTransDetails.getRecordType());
                            if (glTransDetails != null) {
                                glTransDetails.setDescription(item.getDescription());
                                glTransDetails.setUpdateBy(uid);
                                glTransDetailsRepo.save(glTransDetails);
                                glTransHeaderService.syncCoElementSegmentToGl(cid, uid, glTransDetails.getId(), glTransDetails.getGlTransHeaderId(), glCoElementDTO, glSegments);
                            }
                        }

                        ApTransDetails apTransDetailsOther = apTransDetailsRepo.findByCompanyIdAndApTransHeaderIdAndIndexItemAndStatus(
                                cid, apTransHeaderOther.getId(), item.getIndexItem(), Constants.ENTITY_ACTIVE
                        ).orElse(null);
                        if (apTransDetailsOther != null) {
                            apTransDetailsOther.setDescription(item.getDescription());
                            apTransDetailsOther.setUpdateBy(uid);
                            apTransDetailsRepo.save(apTransDetailsOther);

                            glTransDetails = glTransHeaderService.findGlDetailBySourceItem(cid, glDetailsOfDoc, usedGlDetailIds,
                                    apTransDetailsOther.getId(), apTransDetailsOther.getReferenceItemId(), apTransDetailsOther.getAccountId(), apTransDetailsOther.getRecordType());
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

        headerClearingService.recalcForDocumentSafely(cid, uid, HeaderClearingService.Module.AP, obj.getId(), clearingBefore);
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
                repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));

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

        headerClearingService.recalcForDocumentSafely(cid, uid, HeaderClearingService.Module.AP, obj.getId());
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
    public ApTransHeaderDTO findByCompanyIdAndId(Long cid, Long id)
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
    public List<Map<String, Object>> list(Long cid, Long vendorId)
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
                throw new BusinessException(Constants.ValidationCode.no_account_for_sob_and_transaction_type);
            } else {
                if (listAccount.getFirst().getAccountRefType() == null) { // nợ = 1 , có = 2
                    apTransDetailDTO.setAccountId(listAccount.getFirst().getId());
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

    /**
     * Tạo chứng từ thanh toán NCC từ đề nghị thanh toán (eoffice advance_payment PAY_SUPPLIER).
     * <p>
     * Payload: { "paymentRequestId": ... }. Hoá đơn, số tiền, NCC, vỏ chứng từ lấy từ bảng liên kết
     * ap_invoice_payment_request (lưu khi tạo đề nghị ở màn "Danh sách hoá đơn cần thanh toán").
     * Tạo ở trạng thái nháp, giống màn Thanh toán tạo tay:
     * - chứng từ AP thanh toán NCC: mỗi hoá đơn 1 dòng (tài khoản của dòng hoá đơn, referenceItemId để cấn trừ)
     *   + 1 dòng tiền (isMoney) lấy tài khoản bên Có của transCoa;
     * - treasury_payment bọc ngoài: typeCreate = 3, treasuryType = 1 (phiếu chi) / 3 (giấy báo nợ).
     */
    @Transactional
    public ApTransHeaderDTO processCreate(Long cid, String uid, Map<String, Object> req) {
        Long paymentRequestId = req == null ? null : SqlUtil.toLong(req.get("paymentRequestId"));
        if (paymentRequestId == null) {
            throw new BusinessException("Thiếu paymentRequestId (id đề nghị thanh toán)");
        }
        var links = apInvoicesToPayService.linksForPayment(cid, paymentRequestId);
        var first = links.getFirst();
        String requestCode = StringUtils.defaultIfBlank(first.getPaymentRequestCode(), String.valueOf(paymentRequestId));

        if (links.stream().map(ApInvoicePaymentRequest::getVendorId).distinct().count() > 1) {
            throw new BusinessException("Đề nghị " + requestCode + " gồm hoá đơn của nhiều nhà cung cấp");
        }
        if (links.stream().map(ApInvoicePaymentRequest::getCurrencyId).distinct().count() > 1) {
            throw new BusinessException("Đề nghị " + requestCode + " gồm hoá đơn khác loại tiền");
        }
        Integer treasuryType = first.getTreasuryType();
        if (treasuryType == null || !ApInvoicesToPayService.PAYMENT_TREASURY_TYPES.contains(treasuryType)) {
            throw new BusinessException("Đề nghị " + requestCode + " chưa chọn hình thức: phiếu chi hoặc giấy báo nợ");
        }
        // Phiếu chi = tiền mặt (1), giấy báo nợ = chuyển khoản (2)
        int paymentMethod = treasuryType == 1 ? 1 : 2;

        // Cấu hình tự tạo chứng từ của MD (mã PAY_SUPPLIER): dòng thanh toán NCC, đúng năm tài chính và hình thức thanh toán
        var autoField = erpMdModuleService.getByCodeType(cid, uid, PAY_SUPPLIER_CODE_TYPE);
        Instant now = Instant.now();
        var config = autoField == null || autoField.getItems() == null ? null : autoField.getItems().stream()
                .filter(x -> x.getFiscalYearStartDate() != null && x.getFiscalYearEndDate() != null
                        && x.getFiscalYearStartDate().isBefore(now) && x.getFiscalYearEndDate().isAfter(now))
                .filter(x -> x.getFunctionalTarget() != null
                        && Constants.FUNC_TYPE.vendor_outgoing_payment.v().equals(x.getFunctionalTarget().intValue()))
                .filter(x -> Objects.equals(x.getPaymentMethod(), paymentMethod))
                .findFirst()
                .orElseThrow(() -> new BusinessException("Chưa cấu hình tự tạo chứng từ '" + PAY_SUPPLIER_CODE_TYPE
                        + "' cho thanh toán NCC, hình thức " + (paymentMethod == 1 ? "tiền mặt" : "chuyển khoản")
                        + " trong năm tài chính hiện tại"));

        // Tài khoản tiền: bên Có của cấu hình tài khoản theo loại giao dịch
        var moneyAccount = erpMdModuleService.processGetTransCoaBySobIdAndTransactionTypeId(cid, uid, config.getSobId(), config.getTransactionTypeId())
                .stream()
                .filter(x -> Objects.equals(x.getAccountRefType(), Constants.TRANSACTION_RECORD_TYPE_CREDIT))
                .findFirst()
                .orElseThrow(() -> new BusinessException("Cấu hình tài khoản của loại giao dịch thanh toán NCC chưa khai báo tài khoản bên Có (tài khoản tiền)"));

        // Dòng hoá đơn được thanh toán
        var invoiceLines = apTransDetailsRepo.findByCompanyIdAndIdIn(cid,
                        links.stream().map(ApInvoicePaymentRequest::getItemId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(ApTransDetails::getId, Function.identity()));
        var invoiceHeaders = new HashMap<Long, ApTransHeader>();
        for (var detail : invoiceLines.values()) {
            invoiceHeaders.computeIfAbsent(detail.getApTransHeaderId(),
                    id -> repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.ap_trans_header_not_found)));
        }
        if (invoiceLines.size() != links.size()) {
            throw new BusinessException("Có hoá đơn trong đề nghị " + requestCode + " không còn tồn tại");
        }
        ApTransHeader firstInvoice = invoiceHeaders.get(invoiceLines.get(first.getItemId()).getApTransHeaderId());
        BigDecimal exchangeRate = firstInvoice.getExchangeRate() == null ? BigDecimal.ONE : firstInvoice.getExchangeRate();
        var period = erpMdModuleService.getPeriodByDate(cid, uid, now);
        String description = "Thanh toán theo đề nghị " + requestCode;

        List<ApTransDetailDTO> items = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (var link : links) {
            var line = invoiceLines.get(link.getItemId());
            var invoice = invoiceHeaders.get(line.getApTransHeaderId());
            BigDecimal amount = link.getAmount() == null ? BigDecimal.ZERO : link.getAmount().abs();
            total = total.add(amount);
            var item = new ApTransDetailDTO();
            item.setAccountId(line.getAccountId());
            item.setVendorId(line.getVendorId());
            item.setReferenceItemId(line.getId());
            item.setDocumentNumberHeader(invoice.getDocumentNumber());
            item.setDueDate(line.getDueDate());
            item.setInvoiceId(line.getInvoiceId());
            item.setDescription(StringUtils.defaultIfBlank(line.getDescription(), description));
            item.setBaseAmount(amount);
            item.setLocalAmount(amount.multiply(exchangeRate));
            // Hoá đơn ghi Có (phải trả) thì dòng thanh toán ghi Nợ, và ngược lại - giống màn Thanh toán
            item.setRecordType(Objects.equals(line.getRecordType(), Constants.TRANSACTION_RECORD_TYPE_CREDIT)
                    ? Constants.TRANSACTION_RECORD_TYPE_DEBIT : Constants.TRANSACTION_RECORD_TYPE_CREDIT);
            item.setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
            item.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
            items.add(item);
        }
        var moneyLine = new ApTransDetailDTO();
        moneyLine.setAccountId(moneyAccount.getId());
        moneyLine.setVendorId(first.getVendorId());
        moneyLine.setIsMoney(true);
        moneyLine.setDescription(description);
        moneyLine.setBaseAmount(total);
        moneyLine.setLocalAmount(total.multiply(exchangeRate));
        moneyLine.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
        moneyLine.setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
        moneyLine.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
        items.add(moneyLine);
        for (int i = 0; i < items.size(); i++) {
            items.get(i).setIndexItem(i + 1);
        }

        var header = new CreateApTransHeaderDTO();
        header.setApDocType(Constants.AP_DOC_TYPE.outGoingPayment.v());
        header.setTransactionTypeId(config.getTransactionTypeId());
        header.setSobId(config.getSobId());
        header.setDocumentTypeId(config.getDocumentTypeId());
        header.setModuleId(config.getModuleId());
        header.setInvoiceFormatId(config.getInvoiceFormatId());
        header.setPrintFormatId(config.getPrintFormatId());
        header.setVendorId(first.getVendorId());
        header.setFromCurrencyId(first.getCurrencyId());
        header.setExchangeRate(exchangeRate);
        header.setPaymentMethod((long) paymentMethod);
        header.setDescription(description);
        header.setProcessInstanceName(description);
        header.setPostingDate(now);
        header.setDocDate(now);
        header.setPeriodId(period.getId());
        header.setPostingType(1);
        header.setCancelStatus(Constants.CANCEL_STATUS_NORMAL);
        header.setIsPaymentBlock(false);
        header.setIsClearing(false);
        header.setTransStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        header.setDebitAmount(total.multiply(exchangeRate));
        header.setCreditAmount(total.multiply(exchangeRate));
        header.setItems(items);
        ApTransHeaderDTO payment = create(cid, uid, header);

        // Vỏ phiếu chi / giấy báo nợ (giống TreasuryHeaderService.createTreasuryPayment)
        TreasuryPayment treasuryPayment = TreasuryPayment.builder()
                .typeCreate(3)
                .treasuryType(treasuryType)
                .referenceTransaction("AP")
                .referenceTransactionId(payment.getId())
                .documentNumber(payment.getDocumentNumber())
                .docDate(payment.getDocDate() != null ? payment.getDocDate() : now)
                .postingDate(payment.getPostingDate() != null ? payment.getPostingDate() : now)
                .currencyId(first.getCurrencyId())
                .vendorId(first.getVendorId())
                .paymentMethod((long) paymentMethod)
                .description(description)
                .transactionAmount(total)
                .localAmount(total.multiply(exchangeRate))
                .transactionTypeId(config.getTransactionTypeId())
                .transactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v())
                .type("TREASURY_HEADER")
                .build();
        treasuryPayment.setCompanyId(cid);
        treasuryPayment.setStatus(Constants.ENTITY_ACTIVE);
        treasuryPayment.setCreateBy(uid);
        treasuryPayment.setUpdateBy(uid);
        treasuryPayment.setCreateDate(now);
        treasuryPayment.setModifiedDate(now);
        treasuryPayment = treasuryPaymentRepo.save(treasuryPayment);

        apInvoicesToPayService.markPaymentCreated(uid, links, payment.getId(), treasuryPayment.getId());
        return payment;
    }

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
            throw new BusinessException(Constants.ValidationCode.a_transaction_must_include_at_least_one_supplier_account_object);
        }
        validateTransactionRequest(cid, uid, request);
        validateTaxApTransDetailsFromPo(cid, uid, request);
        validateHeaderClearing(cid, uid, null, request);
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
        var listAccountIdType3 = new ArrayList<Long>();

        for (var erpAccountDTO : listAccountByType) {
            if (erpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_REVENUE_COST)) {
                listAccountIdType1.add(erpAccountDTO.getId());
            }

            if (erpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_EXPENSE_ITEM)) {
                listAccountIdType3.add(erpAccountDTO.getId());
            }
        }

        for (var item : request.getItems()) {
            item.setApTransHeaderId(result.getId());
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

            if (Objects.equals(request.getApDocType(), Constants.AP_DOC_TYPE.vendorInvoice.v())) {
                transDetail.setDueDate(request.getDueDate());
            }
            transDetail.setVendorId(item.getVendorId() != null
                    ? item.getVendorId()
                    : resolveDetailVendorId(cid, item.getReferenceItemId(), null, request.getVendorId()));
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
                if (transDetail.getLocalAmount().compareTo(BigDecimal.ZERO) != 0 || Objects.equals(request.getApDocType(), Constants.AP_DOC_TYPE.postWithClearing.v())) {
                    transDetail.setLocalAmount(transDetail.getLocalAmount().setScale(0, RoundingMode.HALF_UP));
                    transDetail = apTransDetailsRepo.save(transDetail);
                    if (transDetail.getReferenceItemId() == null) {
                        transDetail.setReferenceItemId(transDetail.getId());
                    }
                    transDetail = apTransDetailsRepo.save(transDetail);
                    item.setId(transDetail.getId());

                    // Không lọc theo loại tài khoản: FE gửi segment là lưu CoElement.
                    if (hasSegment(item)) {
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
//        Create WF with case submit
        if (Objects.equals(result.getTransStage(), Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
            String locale = LocaleContextHolder.getLocale().toString();
            sendRequest(cid, result.getId(), uid, Constants.TRANSACTION_HEADER_STATUS.waiting.v(), null, locale);
        }

        headerClearingService.recalcForDocumentSafely(cid, uid, HeaderClearingService.Module.AP, result.getId());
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

    public void validateTransactionRequest(Long cid, String uid, CreateApTransHeaderDTO request) {
        if (Objects.isNull(request.getTransactionTypeId())) {
            throw new BusinessException(Constants.ValidationCode.transaction_type_id_is_null);
        }
        if (Objects.isNull(request.getFromCurrencyId())) {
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
        //moduleId
        if (Objects.isNull(request.getModuleId())) {
            throw new BusinessException(Constants.ValidationCode.module_id_is_null);
        }
        if (Objects.isNull(request.getVendorId())) {
            throw new BusinessException(Constants.ValidationCode.vendor_id_is_null);
        }
        if (Objects.isNull(request.getApDocType())) {
            throw new BusinessException(Constants.ValidationCode.doc_type_is_null);
        }
        if (Objects.isNull(request.getCancelStatus())) {
            throw new BusinessException(Constants.ValidationCode.cancel_status_is_null);
        }
        //postingType
        if (Objects.isNull(request.getPostingType())) {
            throw new BusinessException(Constants.ValidationCode.posting_type_is_null);
        } else {
            List<ExtendPeriodDTO> periodDTO = erpMdModuleService.getPeriodByIdAndModuleId(cid, uid, request.getPeriodId(), request.getModuleId());

            for (var item : periodDTO) {
                if (!item.getIsOpen()) {
                    throw new BusinessException(Constants.ValidationCode.period_is_not_open);
                }
            }
        }
        //validate account
        TransCoaDTO transCoaDTO = erpMdModuleService.getTransCoaBySobIdAndTransactionTypeId(cid, uid, request.getSobId(), request.getTransactionTypeId());
        if (transCoaDTO == null) {
            throw new BusinessException(Constants.ValidationCode.transcoa_not_found_with_sobid_and_transtypeid);
        }
        if (transCoaDTO.getGetAllAccount() != 1) {
            request.getItems().forEach(t -> {
                if (Objects.isNull(t.getAccountId())) {
                    throw new BusinessException(Constants.ValidationCode.account_id_is_null);
                }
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
                throw new BusinessException(Constants.ValidationCode.account_id_is_null);
            }

            // clearingStatus/blockStatus có thể không được FE truyền — mặc định 1 khi thiếu.
            if (Objects.isNull(item.getClearingStatus())) {
                item.setClearingStatus(Constants.CONTRA_STATUS_OPEN);
            }

            if (Objects.isNull(item.getVendorId()) && !Objects.equals(request.getApDocType(), Constants.AP_DOC_TYPE.postWithClearing.v())) {
                throw new BusinessException(Constants.ValidationCode.vendor_id_is_null);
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
                    throw new BusinessException(Constants.ValidationCode.currency_account_not_equals_currency_transaction);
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
            throw new BusinessException(Constants.ValidationCode.items_can_not_be_empty);
        }

        debit = debit.setScale(0, RoundingMode.HALF_UP);
        credit = credit.setScale(0, RoundingMode.HALF_UP);
        if (debit.subtract(credit).compareTo(BigDecimal.ZERO) != 0) {
            throw new BusinessException(Constants.ValidationCode.debit_and_credit_not_equal);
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

    /**
     * Danh sách chứng từ có thể gửi vào cancelMulti: cùng điều kiện với checkCancel, lọc theo postingDate.
     * Lọc toàn bộ trong query để phân trang đúng.
     */
    public Page<ApTransHeaderDTO> listCancelableDocuments(Long cid, Instant fromDate, Instant toDate, Pageable pageable) {
        return repo.listCancelableDocuments(cid,
                        Constants.TRANSACTION_HEADER_STATUS.approved.v(),
                        Constants.TRANSACTION_HEADER_STATUS.reject.v(),
                        Constants.CANCEL_STATUS_NORMAL,
                        Constants.CANCEL_STATUS_OPEN,
                        fromDate, toDate, pageable)
                .map(header -> header.toDTO());
    }

    /**
     * Huỷ hàng loạt chứng từ AP: mỗi chứng từ gốc sinh 1 chứng từ huỷ ở trạng thái NHÁP (cancelStatus = 1,
     * ghi đảo/ghi âm) cùng postingDate/docDate của chứng từ gốc; người dùng tự duyệt / gửi workflow sau.
     * Chứng từ lỗi được bỏ qua, trả về {success: [...], failed: [...]} kèm lý do.
     */
    // No @Transactional here: each id commits/rolls back independently (see cancelSingle's REQUIRES_NEW).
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
        ApTransHeader root = repo.findByCompanyIdAndId(cid, id).orElse(null);
        String documentNumber = root == null ? null : root.getDocumentNumber();
        Constants.ValidationCode reason = checkCancel(cid, root);
        if (reason != null) {
            return TransCancelResult.builder().id(id).success(false).documentNumber(documentNumber)
                    .errorCode(reason.getCode()).errorMessage(ErrorUtil.translate(reason.getMsg())).build();
        }
        try {
            // Go through the Spring proxy so cancelSingle's @Transactional(REQUIRES_NEW) applies.
            ApTransHeaderDTO cancelDoc = applicationContext.getBean(ApTransHeaderService.class)
                    .cancelSingle(cid, uid, id, postingType);
            return TransCancelResult.builder().id(id).success(true).documentNumber(documentNumber)
                    .cancelId(cancelDoc.getId())
                    .cancelDocumentNumber(cancelDoc.getDocumentNumber())
                    .build();
        } catch (Exception e) {
            log.error("Cancel AP transaction {} failed", id, e);
            return TransCancelResult.builder().id(id).success(false).documentNumber(documentNumber)
                    .errorMessage(e.getMessage() != null ? ErrorUtil.translate(e.getMessage()) : e.getClass().getSimpleName())
                    .build();
        }
    }

    // REQUIRES_NEW: one item's failure must never affect another item's already-committed cancel document.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public ApTransHeaderDTO cancelSingle(Long cid, String uid, Long id, Integer postingType) {
        ApTransHeader root = repo.findByCompanyIdAndId(cid, id).orElse(null);
        Constants.ValidationCode reason = checkCancel(cid, root);
        if (reason != null) {
            throw new BusinessException(reason);
        }
        // chỉ tạo nháp, không duyệt / gửi workflow
        return create(cid, uid, toCancelRequest(cid, root, postingType));
    }

    /**
     * Kiểm tra chứng từ AP có đủ điều kiện hủy hay không (null = hợp lệ) — dùng cho Treasury.
     */
    public Constants.ValidationCode checkCancelById(Long cid, Long id) {
        ApTransHeader root = id == null ? null : repo.findByCompanyIdAndId(cid, id).orElse(null);
        return checkCancel(cid, root);
    }

    /**
     * Tạo chứng từ hủy nháp trong transaction hiện tại — dùng cho TreasuryPaymentCancelService.
     */
    @Transactional
    public ApTransHeaderDTO createCancelDraft(Long cid, String uid, Long id, Integer postingType) {
        ApTransHeader root = repo.findByCompanyIdAndId(cid, id).orElse(null);
        Constants.ValidationCode reason = checkCancel(cid, root);
        if (reason != null) {
            throw new BusinessException(reason);
        }
        return create(cid, uid, toCancelRequest(cid, root, postingType));
    }

    // null = được phép huỷ, ngược lại là lý do không huỷ được
    private Constants.ValidationCode checkCancel(Long cid, ApTransHeader root) {
        if (root == null || !Objects.equals(root.getStatus(), Constants.ENTITY_ACTIVE)) {
            return Constants.ValidationCode.transaction_header_not_found;
        }
        if (!Objects.equals(root.getTransStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            return Constants.ValidationCode.cancel_document_not_approved;
        }
        // chứng từ huỷ / đã bị huỷ / đã điều chỉnh thì không huỷ tiếp
        if (root.getCancelStatus() != null && !Objects.equals(root.getCancelStatus(), Constants.CANCEL_STATUS_NORMAL)) {
            return Constants.ValidationCode.cancel_document_invalid_cancel_status;
        }
        if (repo.existsByCompanyIdAndStatusAndRootDocumentNumberAndPeriodIdAndCancelStatusAndTransStageNot(
                cid, Constants.ENTITY_ACTIVE, root.getDocumentNumber(), root.getPeriodId(),
                Constants.CANCEL_STATUS_OPEN, Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
            return Constants.ValidationCode.cancellation_record_already_exists;
        }
        // chứng từ đã được thanh toán/cấn trừ bởi chứng từ khác còn hiệu lực -> phải huỷ chứng từ đó trước
        List<Long> detailIds = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(
                        cid, root.getId(), Constants.ENTITY_ACTIVE)
                .stream().map(ApTransDetails::getId).toList();
        if (!detailIds.isEmpty()
                && (apTransDetailsRepo.countActiveBlockingReferences(cid, detailIds, root.getId()) > 0
                || arTransDetailsRepo.countActiveBlockingReferences(cid, detailIds, root.getId()) > 0)) {
            return Constants.ValidationCode.cancel_document_is_referenced;
        }
        return null;
    }

    // Clone chứng từ gốc thành chứng từ huỷ, giống luồng REPLACEMENT của createGeneralWithoutValid
    private CreateApTransHeaderDTO toCancelRequest(Long cid, ApTransHeader root, Integer postingType) {
        var apDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(
                cid, root.getId(), Constants.ENTITY_ACTIVE);
        var invoiceRoot = invoiceRepo.findByCompanyIdAndTransHeaderIdAndStatus(cid, root.getId(), Constants.ENTITY_ACTIVE)
                .orElse(new Invoice());

        CreateApTransHeaderDTO cancelRequest = new CreateApTransHeaderDTO();
        // postingDate, docDate, periodId giữ nguyên theo chứng từ gốc
        BeanUtils.copyProperties(root, cancelRequest);
        cancelRequest.setId(null);
        cancelRequest.setDocumentNumber(null);
        cancelRequest.setPrintFormatNumber(null);
        cancelRequest.setApproveBy(null);
        cancelRequest.setApproveDate(null);
        cancelRequest.setState(null);

        cancelRequest.setInvoiceFormat(invoiceRoot.getInvoiceFormat());
        cancelRequest.setInvoiceSign(invoiceRoot.getInvoiceSign());
        cancelRequest.setInvoiceNo(invoiceRoot.getInvoiceNumber());
        cancelRequest.setPartnerIssueId(invoiceRoot.getPartnerIssueId());
        cancelRequest.setTaxCategory(invoiceRoot.getTaxCategory());
        cancelRequest.setUrl(invoiceRoot.getInvoiceAdjustmentUrl());
        cancelRequest.setInvoiceDate(invoiceRoot.getInvoiceDate());

        cancelRequest.setTransStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        cancelRequest.setCancelStatus(Constants.CANCEL_STATUS_OPEN);
        cancelRequest.setRootDocumentNumber(root.getDocumentNumber());
        cancelRequest.setPostingType(postingType);
        cancelRequest.setItems(ApTransDetails.toDTOsSyncSCM(apDetails));
        return cancelRequest;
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
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.tech_clearing_not_found));
        TechClearingAccountDTO techClearingAccountDTO = techClearing.getItems().stream()
                .findFirst()
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.tech_clearing_not_found));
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
        FaTransHeaderDTO faTransHeaderDTO = createFa(cid, uid, createFaTransHeader);
        ApproveRequest request = new ApproveRequest();
        request.setHeaderId(faTransHeaderDTO.getId());
        request.setStage(3);
        try {
            changeStageFa(cid, uid, request);
        } catch (ParseException e) {
            log.error("failed to change stage for fa trans header id: {}", faTransHeaderDTO.getId(), e);
        }

        return faTransHeaderDTO;
    }

    private void validateTransactionRequestFA(Long cid, String uid, CreateFaTransHeader request) {
        // Phân bổ không require transactionTypeId
        if (Objects.isNull(request.getAssetId())) {
            if (!Objects.equals(request.getFuncType(), Constants.FUNC_TYPE.asset_depreciation.v()) && !Objects.equals(request.getFuncType(), Constants.FUNC_TYPE.tool_allocation.v())) {
                throw new BusinessException(Constants.ValidationCode.asset_id_is_null);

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
                    throw new BusinessException(Constants.ValidationCode.retirement_disposal_another_transaction_asset);
                }
            }

        }
        if (Objects.isNull(request.getDocumentTypeId())) {
            throw new BusinessException(Constants.ValidationCode.document_type_id_is_null);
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
        // Phân bổ không require funcType
        //postingType
        if (Objects.isNull(request.getPostingType())) {
            // Phân bổ không require postingType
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
        var listAccountIdType3 = new ArrayList<Long>();

        for (var erpAccountDTO : listAccountByType) {
            if (erpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_REVENUE_COST)) {
                listAccountIdType1.add(erpAccountDTO.getId());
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

                    // Không lọc theo loại tài khoản: FE gửi segment là lưu CoElement.
                    if (hasCoElementFa(MapperUtils.map(coElementDTO, CoElement.class))) {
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


        if (Objects.equals(request.getTransactionStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v())) {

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

                if (extendPeriod.isEmpty()) {
                    throw new BusinessException(Constants.ValidationCode.period_not_found);
                }
                if (extendPeriod.size() > 1) {
                    throw new BusinessException(Constants.ValidationCode.period_is_invalid);
                }

                if (!extendPeriod.getFirst().getIsOpen()) {
                    throw new BusinessException(Constants.ValidationCode.please_open_period);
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
                if (Objects.equals(faTransHeader.getFuncType(), Constants.FUNC_TYPE.asset_retirement.v()) || (Objects.equals(faTransHeader.getFuncType(), Constants.FUNC_TYPE.asset_revaluation.v()) && Objects.equals(faTransHeader.getPositive(), Constants.POSITIVE.negative.v()))) {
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

                for (var erpAccountDTO : listAccountByType) {
                    if (erpAccountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_REVENUE_COST)) {
                        listAccountIdType1.add(erpAccountDTO.getId());
                    }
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

    /**
     * vendorId cho dòng khi FE không truyền: ưu tiên dòng được tham chiếu (chứng từ bù trừ có thể
     * tham chiếu công nợ của NCC khác header), không có mới lấy theo header.
     */
    private Long resolveDetailVendorId(Long cid, Long referenceItemId, Long ownId, Long headerVendorId) {
        if (isRealReference(referenceItemId, ownId)) {
            Long refVendorId = apTransDetailsRepo.findByCompanyIdAndId(cid, referenceItemId)
                    .map(ApTransDetails::getVendorId)
                    .orElseGet(() -> arTransDetailsRepo.findByCompanyIdAndId(cid, referenceItemId)
                            .map(ArTransDetails::getVendorId)
                            .orElse(null));
            if (refVendorId != null) {
                return refVendorId;
            }
        }
        return headerVendorId;
    }

    public ApTransHeaderDTO changeStage(Long cid, String uid, ApproveRequest request) throws ParseException {

        if (!uid.equals("system")) {
            var salePerson = erpMdModuleService.getSalePersonByUid(cid, uid);
        }
        log.info("change stage with request id: {}", request.getHeaderId());
        var apTransHeader = repo.findByCompanyIdAndId(cid, request.getHeaderId())
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.ap_trans_header_not_found));
        var listAccountVendor = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.vendor.v());

        var listAccountCustomer = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.customer.v());

        if (!request.getStage().equals(apTransHeader.getTransStage())) {

            var period = erpMdModuleService.getPeriod(cid, uid, apTransHeader.getPeriodId());
            apTransHeader.setFiscalYearId(period.getFiscalYearId());

            //change stage AR
            if (Objects.equals(apTransHeader.getApDocType(), Constants.AP_DOC_TYPE.postWithClearing.v())) {
                var arTransHeader = arTransHeaderRepo.findByCompanyIdAndClearingHeaderId(cid, apTransHeader.getClearingHeaderId());
                arTransHeader.forEach(arTransHeader1 -> {
                    if (Objects.equals(arTransHeader1.getTransStage(), Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
                        arTransHeader1.setTransStage(request.getStage());
                        arTransHeader1.setFiscalYearId(apTransHeader.getFiscalYearId());
                        arTransHeader1.setFromCurrencyId(apTransHeader.getFromCurrencyId());
                        arTransHeader1.setUpdateBy(uid);
                        arTransHeaderRepo.save(arTransHeader1);
                    }
                });
            }
            //change stage AP
            if (Objects.equals(apTransHeader.getApDocType(), Constants.AP_DOC_TYPE.postWithClearing.v())) {
                var apTransHeaderClearing = repo.findByCompanyIdAndClearingHeaderIdAndIdIsNot(cid, apTransHeader.getClearingHeaderId(), apTransHeader.getId());
                apTransHeaderClearing.forEach(header -> {
                    if (Objects.equals(header.getTransStage(), Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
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

                if (extendPeriod.isEmpty()) {
                    throw new BusinessException(Constants.ValidationCode.period_not_found);
                }
                if (extendPeriod.size() > 1) {
                    throw new BusinessException(Constants.ValidationCode.period_is_invalid);
                }

                if (!extendPeriod.getFirst().getIsOpen()) {
                    throw new BusinessException(Constants.ValidationCode.please_open_period);
                }

                apTransHeader.setApproveBy(uid);
                apTransHeader.setApproveDate(Instant.now());

                apTransHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());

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

                Integer initialCancelStatus = apTransHeader.getCancelStatus();
                for (var apDetails : listApDetails) {
                    var accountVendor = listAccountVendor.stream().filter(x -> Objects.equals(x.getId(), apDetails.getAccountId())).findFirst().orElse(null);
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

                    var accountCustomer = listAccountCustomer.stream().filter(x -> Objects.equals(x.getId(), apDetails.getAccountId())).findFirst().orElse(null);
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
                            // Chỉ đóng khi đã cấn trừ đủ; cấn trừ một phần thì dòng gốc vẫn mở
                            clearingBalanceService.refreshArRoot(cid, uid, arTransDetails.get(), apTransHeader.getId(), null);
                        }

                        if (apTransDetails.isPresent()) {
                            // Chỉ đóng khi đã cấn trừ đủ; cấn trừ một phần thì dòng gốc vẫn mở
                            clearingBalanceService.refreshApRoot(cid, uid, apTransDetails.get(), apTransHeader.getId(), null);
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
                                    // Chứng từ thanh toán bị huỷ: tính lại số còn lại thay vì mở lại toàn bộ
                                    clearingBalanceService.refreshApRoot(cid, uid, apTransDetailsRoot.get(), null, apTransDetails.get().getApTransHeaderId());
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
                                        // Chứng từ thanh toán bị huỷ: tính lại số còn lại thay vì mở lại toàn bộ
                                        clearingBalanceService.refreshArRoot(cid, uid, arTransDetailsRoot.get(), null, arTransHeaderCancel.getId());
                                    }
                                }
                            }
                        }
                    }
                    /**
                     * End process clearing status when cancel transaction
                     **/
                }
                treasuryPaymentService.markCanceledByRootDocument(
                        cid, uid, apTransHeader.getId(), null,
                        apTransHeader.getRootDocumentNumber(), apTransHeader.getPeriodId(), initialCancelStatus);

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
                    if (isRealReference(apDetails.getReferenceItemId(), apDetails.getId()) && (Objects.equals(apTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_NORMAL) || apTransHeader.getCancelStatus() == null)) {
                        var arTransDetails = arTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId());
                        var apTransDetails = apTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId());

                        if (arTransDetails.isPresent()) {
                            // Bỏ chứng từ bị từ chối ra rồi tính lại: còn lần cấn trừ khác đủ tiền thì vẫn đóng
                            clearingBalanceService.refreshArRoot(cid, uid, arTransDetails.get(), null, apTransHeader.getId());
                        }

                        if (apTransDetails.isPresent()) {
                            // Bỏ chứng từ bị từ chối ra rồi tính lại: còn lần cấn trừ khác đủ tiền thì vẫn đóng
                            clearingBalanceService.refreshApRoot(cid, uid, apTransDetails.get(), null, apTransHeader.getId());
                        }
                    }
                    /**
                     * process clearing status when cancel transaction
                     **/
                    if (Objects.equals(apTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_OPEN) && isRealReference(apDetails.getReferenceItemId(), apDetails.getId())) {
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
                            throw new BusinessException(Constants.ValidationCode.fm_data_processing_error);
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

            headerClearingService.recalcForDocumentSafely(cid, uid, HeaderClearingService.Module.AP, result.getId());
            return result.toDTO();
        }
        headerClearingService.recalcForDocumentSafely(cid, uid, HeaderClearingService.Module.AP, apTransHeader.getId());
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

        // Thanh toán theo hoá đơn (docs/thanh-toan-theo-hoa-don.md): mỗi chứng từ còn công nợ mở 1 dòng, trạng thái và
        // số còn lại lấy ở header (HeaderClearingService). Giữ nguyên contract ApDocDTO: itemId = dòng công nợ đại diện,
        // baseAmount/localAmount = số còn lại của cả chứng từ (giữ dấu), original* = tổng công nợ.
        var rows = repo.listOpenInvoicesByVendor(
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
            var amounts = HeaderClearingService.signedAmounts(
                    SqlUtil.toBigDecimal(row.get("signed_base")), SqlUtil.toBigDecimal(row.get("signed_local")),
                    SqlUtil.toBigDecimal(row.get("payable_base_amount")), SqlUtil.toBigDecimal(row.get("payable_local_amount")),
                    SqlUtil.toBigDecimal(row.get("cleared_base_amount")), SqlUtil.toBigDecimal(row.get("cleared_local_amount")));
            apDoc.setOriginalBaseAmount(amounts[0]);
            apDoc.setOriginalLocalAmount(amounts[1]);
            apDoc.setBaseAmount(amounts[2]);
            apDoc.setLocalAmount(amounts[3]);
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
            var vendorDTO = vendors.stream().filter(x -> Objects.equals(x.getId(), vendorId)).findAny().orElse(null);
            if (vendorDTO != null && vendorDTO.getVendorName() != null) {
                apDoc.setVendorName(vendorDTO.getVendorName());
                apDoc.setVendorCode(vendorDTO.getVendorCode());
            }

            var accountId = SqlUtil.toLong(row.get("account_id"));
            apDoc.setAccountId(accountId);
            var accountDTO = listAccount.stream().filter(x -> Objects.equals(x.getId(), accountId)).findAny().orElse(null);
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
        if (pageable.isPaged()) {
            int start = (int) pageable.getOffset();
            final int end = Math.min((start + pageable.getPageSize()), apVendorDTOS.size());
            return new PageImpl<>(apVendorDTOS.subList(start, end), pageable, apVendorDTOS.size());
        }

        return new PageImpl<>(apVendorDTOS, pageable, apVendorDTOS.size());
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
                    if (amountPrepaid.compareTo(BigDecimal.ZERO) != 0 || amountTotalPayment.compareTo(BigDecimal.ZERO) != 0) {
                        apVendorDTO.setDownPayment(apVendorDTO.getDownPayment().add(amountPrepaid));
                        apVendorDTO.setDept(apVendorDTO.getDept().add(amountTotalPayment.add(amount)));
                    }
                }
            }
            apVendorDTO.setDeptRemain(apVendorDTO.getDept().add(apVendorDTO.getDownPayment()));
        }
    }

    public List<ApAgedTrialBalanceReportDTO> listAgedTrialBalance(Long cid, String uid, String vendorIds, String accountIds, Instant toDate) throws ParseException {
        return listAgedTrialBalance(cid, uid, vendorIds, accountIds, toDate, DateTimeUtils.DEFAULT_ZONE, null);
    }

    /**
     * Báo cáo tuổi nợ phải trả tại ngày toDate. Gồm:
     * <ul>
     *   <li>dòng công nợ còn mở cấn trừ (paymentStatus = UNPAID);</li>
     *   <li>dòng công nợ đã đóng cấn trừ nhưng ngày thanh toán (ngày chứng từ thanh toán, trống thì ngày ghi
     *   sổ; nhiều chứng từ thì lấy ngày muộn nhất) sau ngày đến hạn (paymentStatus = PAID_LATE).</li>
     * </ul>
     * paymentStatus lọc theo trạng thái (UNPAID / PAID_LATE; trống hoặc ALL = tất cả); dòng tổng theo nhà cung
     * cấp chỉ cộng các dòng thỏa bộ lọc. Tuổi nợ vẫn tính như cũ: số ngày = toDate - ngày đến hạn. Ngày được
     * quy đổi theo múi giờ zone (header tz của FE). Dòng có hóa đơn gộp thành 1 dòng theo (hóa đơn, tài khoản,
     * trạng thái thanh toán), mỗi dòng chi tiết xếp vào cột theo ngày đến hạn của chính nó.
     */
    public List<ApAgedTrialBalanceReportDTO> listAgedTrialBalance(Long cid, String uid, String vendorIds, String accountIds,
                                                                  Instant toDate, ZoneId zone, String paymentStatus) throws ParseException {
        ZoneId reportZone = zone != null ? zone : DateTimeUtils.DEFAULT_ZONE;
        String statusFilter = Constants.normalizeAgedPaymentStatus(paymentStatus);
        boolean includeUnpaid = statusFilter == null || Constants.AGED_PAYMENT_STATUS_UNPAID.equals(statusFilter);
        boolean includePaidLate = statusFilter == null || Constants.AGED_PAYMENT_STATUS_PAID_LATE.equals(statusFilter);
        List<ApAgedTrialBalanceReportDTO> result = new ArrayList<>();

        // Lấy chứng từ ghi sổ trước hết ngày toDate (theo múi giờ báo cáo)
        Instant toDateFilter = toDate == null ? null
                : toDate.atZone(reportZone).toLocalDate().plusDays(1).atStartOfDay(reportZone).toInstant();

        var listVendorIds = new ArrayList<Long>();
        var listAccountIds = new ArrayList<Long>();

        for (String vendor : vendorIds.split(",")) {
            listVendorIds.add(Long.parseLong(vendor.trim()));
        }

        for (String account : accountIds.split(",")) {
            listAccountIds.add(Long.parseLong(account.trim()));
        }

        var listDocument = repo.listByApReport(cid, listVendorIds, toDateFilter);
        if (listDocument.isEmpty()) {
            return result;
        }
        List<Long> transHeaderIds = listDocument.stream().map(ApTransHeader::getId).collect(Collectors.toList());
        Map<Long, ApTransHeader> listDocumentMap = listDocument.stream().collect(Collectors.toMap(ApTransHeader::getId, Function.identity()));

        // 1. Dòng còn mở cấn trừ
        List<ApTransDetails> openDetails = !includeUnpaid ? List.of()
                : apTransDetailsRepo.getDetailApAgedTrial(cid, listAccountIds, Constants.CONTRA_STATUS_OPEN, transHeaderIds);

        // 2. Dòng đã đóng cấn trừ nhưng thanh toán sau ngày đến hạn
        List<ApTransDetails> closedDetails = !includePaidLate ? List.of()
                : apTransDetailsRepo.getDetailApAgedTrial(cid, listAccountIds, Constants.CONTRA_STATUS_CLOSE, transHeaderIds)
                .stream().filter(d -> d.getDueDate() != null).toList();
        Map<Long, AgedPaymentInfo> paymentByDetailId = shareAgedPaymentByHeader(closedDetails,
                loadAgedPaymentInfo(cid, closedDetails.stream().map(ApTransDetails::getId).toList()));
        List<ApTransDetails> latePaidDetails = closedDetails.stream()
                .filter(d -> {
                    AgedPaymentInfo payment = paymentByDetailId.get(d.getId());
                    return payment != null && payment.paymentDate() != null
                            && toLocalDate(payment.paymentDate(), reportZone).isAfter(toLocalDate(d.getDueDate(), reportZone));
                })
                .toList();

        List<ApTransDetails> listAccountDetails = new ArrayList<>(openDetails);
        listAccountDetails.addAll(latePaidDetails);
        Set<Long> latePaidIds = latePaidDetails.stream().map(ApTransDetails::getId).collect(Collectors.toSet());

        // Hóa đơn và chứng từ của hóa đơn (ngày lập, diễn giải)
        List<Long> invoiceIds = listAccountDetails.stream().map(ApTransDetails::getInvoiceId).filter(Objects::nonNull).distinct().collect(Collectors.toList());
        List<Invoice> invoices = invoiceIds.isEmpty() ? List.of() : invoiceRepo.findByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, invoiceIds);
        List<Long> apTransHeaderIds = invoices.stream().map(Invoice::getTransHeaderId).filter(Objects::nonNull).collect(Collectors.toList());
        var apTransHeader = apTransHeaderIds.isEmpty() ? List.<ApTransHeader>of()
                : repo.findAllByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, apTransHeaderIds);
        Map<Long, ApTransHeader> invoiceHeaderMap = apTransHeader.stream().collect(Collectors.toMap(ApTransHeader::getId, Function.identity()));
        Map<Long, Invoice> invoiceMap = invoices.stream().collect(Collectors.toMap(Invoice::getId, Function.identity()));

        // Gộp dòng: có hóa đơn -> 1 dòng / (hóa đơn, tài khoản, trạng thái thanh toán); không có hóa đơn -> giữ từng dòng
        Map<String, ApAgedTrialBalanceReportDTO> rowByKey = new LinkedHashMap<>();
        for (var accountDetails : listAccountDetails) {
            var document = listDocumentMap.get(accountDetails.getApTransHeaderId());
            if (document == null) {
                continue;
            }
            boolean latePaid = latePaidIds.contains(accountDetails.getId());
            String lineStatus = latePaid ? Constants.AGED_PAYMENT_STATUS_PAID_LATE : Constants.AGED_PAYMENT_STATUS_UNPAID;
            String key = accountDetails.getInvoiceId() == null
                    ? "D:" + accountDetails.getId()
                    : "I:" + accountDetails.getInvoiceId() + ":" + accountDetails.getAccountId() + ":" + lineStatus;

            ApAgedTrialBalanceReportDTO resultLine = rowByKey.computeIfAbsent(key, k ->
                    newAgedRow(document, accountDetails, lineStatus, invoiceMap, invoiceHeaderMap));

            addToAgingBucket(resultLine, accountDetails, toDate, reportZone);

            if (latePaid) {
                AgedPaymentInfo payment = paymentByDetailId.get(accountDetails.getId());
                if (resultLine.getPaymentDate() == null || payment.paymentDate().isAfter(resultLine.getPaymentDate())) {
                    resultLine.setPaymentDate(payment.paymentDate());
                }
                resultLine.setPaymentDocumentNumber(joinDistinct(resultLine.getPaymentDocumentNumber(), payment.documentNumbers()));
            }
        }

        for (ApAgedTrialBalanceReportDTO resultLine : rowByKey.values()) {
            // tổng nợ quá hạn / tổng nợ
            BigDecimal totalDebitDue = resultLine.getBeforeDue1_30Amount()
                    .add(resultLine.getBeforeDue31_60Amount())
                    .add(resultLine.getBeforeDueOver60Amount());
            resultLine.setTotalDebitDueAmount(totalDebitDue);
            resultLine.setTotalDebitAmount(resultLine.getNonDueAmount()
                    .add(resultLine.getInDueAmount())
                    .add(resultLine.getDueAmount())
                    .add(totalDebitDue));
            // số ngày quá hạn theo ngày đến hạn sớm nhất của dòng (0 nếu không có hạn)
            resultLine.setDueDay(diffDay(resultLine.getInDueDate(), toDate, reportZone));
            result.add(resultLine);
        }

        result.sort(Comparator.comparing(ApAgedTrialBalanceReportDTO::getVendorId, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(ApAgedTrialBalanceReportDTO::getBillingDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(ApAgedTrialBalanceReportDTO::getPostingDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(ApAgedTrialBalanceReportDTO::getDocumentNumber, Comparator.nullsLast(Comparator.naturalOrder())));
        //sum total by CompanyId
        Long _atNewCompanyId = 0L;
        var resultLineTotal = new ApAgedTrialBalanceReportDTO();
        //clone arraylist
        var resultTotal = new ArrayList<ApAgedTrialBalanceReportDTO>();
        resultTotal.addAll(result);

        for (var item : resultTotal) {
            if (!Objects.equals(item.getVendorId(), _atNewCompanyId)) {
                if (!Objects.equals(_atNewCompanyId, 0L)) {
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

    // Ngày thanh toán (muộn nhất) và số chứng từ thanh toán của 1 dòng công nợ đã đóng cấn trừ
    private record AgedPaymentInfo(Instant paymentDate, Set<String> documentNumbers) {
    }

    // Số id mỗi lần truy vấn IN - tránh vượt giới hạn tham số của PostgreSQL
    private static final int AGED_QUERY_BATCH = 1000;

    /**
     * Chứng từ AP / AR đã cấn trừ các dòng công nợ detailIds. Ngày thanh toán = ngày chứng từ, trống thì
     * ngày ghi sổ; dòng được nhiều chứng từ cấn trừ thì lấy ngày muộn nhất (ngày tất toán).
     */
    /**
     * Thanh toán theo hoá đơn (docs/thanh-toan-theo-hoa-don.md): phiếu chi chỉ tham chiếu dòng đại diện của hoá đơn nên
     * các dòng công nợ khác của cùng hoá đơn không có chứng từ thanh toán trỏ tới. Dùng chung thông tin thanh toán (ngày
     * tất toán muộn nhất, số chứng từ) của hoá đơn cho mọi dòng đã đóng của nó.
     */
    private static Map<Long, AgedPaymentInfo> shareAgedPaymentByHeader(List<ApTransDetails> closedDetails,
                                                                        Map<Long, AgedPaymentInfo> paymentByDetailId) {
        Map<Long, AgedPaymentInfo> byHeader = new HashMap<>();
        for (ApTransDetails d : closedDetails) {
            AgedPaymentInfo info = paymentByDetailId.get(d.getId());
            if (info != null && d.getApTransHeaderId() != null) {
                byHeader.merge(d.getApTransHeaderId(), info, ApTransHeaderService::mergeAgedPayment);
            }
        }
        Map<Long, AgedPaymentInfo> result = new HashMap<>(paymentByDetailId);
        for (ApTransDetails d : closedDetails) {
            AgedPaymentInfo info = d.getApTransHeaderId() == null ? null : byHeader.get(d.getApTransHeaderId());
            if (info != null) {
                result.put(d.getId(), info);
            }
        }
        return result;
    }

    private static AgedPaymentInfo mergeAgedPayment(AgedPaymentInfo a, AgedPaymentInfo b) {
        Set<String> numbers = new LinkedHashSet<>(a.documentNumbers());
        numbers.addAll(b.documentNumbers());
        Instant latest = a.paymentDate() == null ? b.paymentDate()
                : b.paymentDate() == null ? a.paymentDate()
                : (b.paymentDate().isAfter(a.paymentDate()) ? b.paymentDate() : a.paymentDate());
        return new AgedPaymentInfo(latest, numbers);
    }

    private Map<Long, AgedPaymentInfo> loadAgedPaymentInfo(Long cid, List<Long> detailIds) {
        Map<Long, AgedPaymentInfo> result = new HashMap<>();
        for (int from = 0; from < detailIds.size(); from += AGED_QUERY_BATCH) {
            List<Long> batch = detailIds.subList(from, Math.min(from + AGED_QUERY_BATCH, detailIds.size()));
            List<ClearingPaymentRefDTO> refs = new ArrayList<>(apTransDetailsRepo.findClearingPaymentRefs(cid, batch));
            refs.addAll(arTransDetailsRepo.findClearingPaymentRefs(cid, batch));
            for (ClearingPaymentRefDTO ref : refs) {
                Instant paymentDate = ref.getDocDate() != null ? ref.getDocDate() : ref.getPostingDate();
                result.merge(ref.getReferenceItemId(),
                        new AgedPaymentInfo(paymentDate, ref.getDocumentNumber() == null ? Set.of() : Set.of(ref.getDocumentNumber())),
                        (a, b) -> {
                            Set<String> numbers = new LinkedHashSet<>(a.documentNumbers());
                            numbers.addAll(b.documentNumbers());
                            Instant latest = a.paymentDate() == null ? b.paymentDate()
                                    : b.paymentDate() == null ? a.paymentDate()
                                    : (b.paymentDate().isAfter(a.paymentDate()) ? b.paymentDate() : a.paymentDate());
                            return new AgedPaymentInfo(latest, numbers);
                        });
            }
        }
        return result;
    }

    private ApAgedTrialBalanceReportDTO newAgedRow(ApTransHeader document, ApTransDetails accountDetails, String paymentStatus,
                                                   Map<Long, Invoice> invoiceMap, Map<Long, ApTransHeader> invoiceHeaderMap) {
        var resultLine = new ApAgedTrialBalanceReportDTO();
        resultLine.setDocumentNumber(document.getDocumentNumber());
        if (accountDetails.getInvoiceId() == null) {
            resultLine.setBillingDate(document.getDocDate());
            resultLine.setDescription(document.getDescription());
        } else {
            Invoice invoice = invoiceMap.get(accountDetails.getInvoiceId());
            if (invoice != null) {
                resultLine.setInvoiceNumber(invoice.getInvoiceNumber());
                ApTransHeader invoiceHeader = invoiceHeaderMap.get(invoice.getTransHeaderId());
                if (invoiceHeader != null) {
                    resultLine.setBillingDate(invoiceHeader.getDocDate());
                    resultLine.setDescription(invoiceHeader.getDescription());
                }
            }
        }
        resultLine.setVendorId(document.getVendorId());
        resultLine.setAccountId(accountDetails.getAccountId());
        resultLine.setPostingDate(document.getPostingDate());
        resultLine.setInvoiceId(accountDetails.getInvoiceId());
        resultLine.setPaymentStatus(paymentStatus);
        return resultLine;
    }

    // Xếp số tiền của 1 dòng chi tiết vào cột tuổi nợ theo ngày đến hạn của chính dòng đó.
    // Công nợ phải trả ghi bên Có (số âm) nên đổi dấu để hiển thị số dương.
    private void addToAgingBucket(ApAgedTrialBalanceReportDTO row, ApTransDetails detail, Instant toDate, ZoneId zone) {
        BigDecimal amount = detail.getLocalAmount() == null ? BigDecimal.ZERO : detail.getLocalAmount().negate();
        if (detail.getDueDate() == null) {
            // không có hạn nợ
            row.setNonDueAmount(row.getNonDueAmount().add(amount));
            return;
        }
        // ngày đến hạn hiển thị = ngày đến hạn sớm nhất trong các dòng gộp
        if (row.getInDueDate() == null || detail.getDueDate().isBefore(row.getInDueDate())) {
            row.setInDueDate(detail.getDueDate());
        }
        int diffDay = diffDay(detail.getDueDate(), toDate, zone);
        if (diffDay < 0) {
            row.setInDueAmount(row.getInDueAmount().add(amount));                    // nợ trong hạn
        } else if (diffDay == 0) {
            row.setDueAmount(row.getDueAmount().add(amount));                        // nợ đến hạn
        } else if (diffDay <= 30) {
            row.setBeforeDue1_30Amount(row.getBeforeDue1_30Amount().add(amount));     // quá hạn 1-30 ngày
        } else if (diffDay <= 60) {
            row.setBeforeDue31_60Amount(row.getBeforeDue31_60Amount().add(amount));   // quá hạn 31-60 ngày
        } else {
            row.setBeforeDueOver60Amount(row.getBeforeDueOver60Amount().add(amount)); // quá hạn trên 60 ngày
        }
    }

    private String joinDistinct(String current, Set<String> numbers) {
        Set<String> all = new LinkedHashSet<>();
        if (current != null && !current.isBlank()) {
            all.addAll(Arrays.asList(current.split(", ")));
        }
        all.addAll(numbers);
        return all.isEmpty() ? null : String.join(", ", all);
    }

    private LocalDate toLocalDate(Instant instant, ZoneId zone) {
        return instant.atZone(zone).toLocalDate();
    }

    // Số ngày = toDate - ngày đến hạn (theo ngày lịch ở múi giờ báo cáo); 0 nếu thiếu 1 trong 2 ngày
    private int diffDay(Instant dueDate, Instant toDate, ZoneId zone) {
        if (dueDate == null || toDate == null) {
            return 0;
        }
        return (int) ChronoUnit.DAYS.between(toLocalDate(dueDate, zone), toLocalDate(toDate, zone));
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
            throw new BusinessException(Constants.ValidationCode.no_data_in_period);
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
                                    .filter(x -> Objects.equals(x.getId(), itemDetail.getAccountId()))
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
                                            .filter(x -> Objects.equals(x.getId(), glTransHeader.getObjectId()))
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
                                    .filter(x -> Objects.equals(x.getId(), itemDetail.getAccountId()))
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
                                            .filter(x -> Objects.equals(x.getId(), invoice.getPartnerIssueId()))
                                            .findFirst();

                                    if (vendor.isPresent()) {
                                        line.setSalesPersonName(vendor.get().getVendorName());
                                        line.setSalesPersonTaxCode(vendor.get().getTaxCode());
                                        line.setAddress(vendor.get().getAddress1() != null
                                                ? vendor.get().getAddress1()
                                                : vendor.get().getAddress2());
                                    }

                                } else if (apTransHeader.getVendorId() != null) {
                                    var vendor = listVendor.stream()
                                            .filter(x -> Objects.equals(x.getId(), apTransHeader.getVendorId()))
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

    public List<ApPurchasePayableItemDetailReportDTO> purchasePayableItemDetailReport(Long cid, String uid, String vendorIds, Long vendorIdSelected, String accountIds, String offsetAccountIds, String search, Instant fromDate, Instant toDate) {
        // search: lọc theo description HOẶC invoiceNumber (chứa chuỗi, không phân biệt hoa/thường).
        // Rỗng/null -> không lọc theo search (giữ hành vi cũ). Mirror accountsPayablePaymentsReportVer3
        // (search ở đó khớp documentNumber/description; ở đây khớp description/invoiceNumber theo yêu
        // cầu lọc "diễn giải và số hoá đơn").
        String searchLower = (search == null || search.isBlank()) ? null : search.trim().toLowerCase();
        var response = new ArrayList<ApPurchasePayableItemDetailReportDTO>();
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
        Map<Long, VendorDTO> vendorDTOMap = (listVendor != null)
                ? listVendor.stream().filter(v -> v.getId() != null).collect(Collectors.toMap(VendorDTO::getId, Function.identity(), (a, b) -> a))
                : Collections.emptyMap();
        Map<Long, ErpAccountDTO> erpAccountDTOMap = Collections.emptyMap();
        try {
            List<ErpAccountDTO> allAccounts = erpMdModuleService.getAllAccountByCid(cid, uid);
            if (allAccounts != null) {
                erpAccountDTOMap = allAccounts.stream().filter(a -> a.getId() != null).collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity(), (a, b) -> a));
            }
        } catch (Exception ignored) {}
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

        // Query all ApTransDetails for these headers so we can access referenceItemId (itemId) and tax info directly
        Set<Long> transHeaderIds = listReport.stream().map(OffSettingItemReportAp::getTransHeaderId).filter(Objects::nonNull).collect(Collectors.toSet());
        List<ApTransDetails> allDetailsForHeaders = transHeaderIds.isEmpty() ? Collections.emptyList() :
                apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdInAndStatus(cid, new ArrayList<>(transHeaderIds), Constants.ENTITY_ACTIVE);
        Map<Long, ApTransDetails> allDetailsById = allDetailsForHeaders.stream()
                .collect(Collectors.toMap(ApTransDetails::getId, Function.identity(), (a, b) -> a));

        // Collect all referenceItemId (ApInvoiceTransaction IDs) to query from scm-invoice-service
        Set<Long> allRefTransactionIds = allDetailsForHeaders.stream()
                .map(ApTransDetails::getReferenceItemId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Double totalGrandQuantity = 0.0;
        BigDecimal totalGrandPayable = BigDecimal.ZERO;
        BigDecimal totalGrandDiscount = BigDecimal.ZERO;
        BigDecimal totalGrandPaid = BigDecimal.ZERO;
        BigDecimal finalGrandBalance = BigDecimal.ZERO;

        for (var vendorLine : listVendorIdsTemp) {
            BigDecimal openDebit = BigDecimal.ZERO;
            BigDecimal openCredit = BigDecimal.ZERO;
            for (var accountLine : listAccountIdsTemp) {
                var key = ConstantsAccounting.genKeyAccount(accountLine, vendorLine);
                AccountVendorHistory history = null;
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

            BigDecimal runningBalance = openCredit.subtract(openDebit);
            String vendorCode = vendorDTOMap.containsKey(vendorLine) ? vendorDTOMap.get(vendorLine).getVendorCode() : "";
            String vendorName = vendorDTOMap.containsKey(vendorLine) ? vendorDTOMap.get(vendorLine).getVendorName() : "";

            ApPurchasePayableItemDetailReportDTO openLine = ApPurchasePayableItemDetailReportDTO.builder()
                    .rowType("OPEN_BALANCE")
                    .vendorId(vendorLine)
                    .vendorCode(vendorCode)
                    .vendorName(vendorName)
                    .description("Số dư đầu kỳ")
                    .balance(runningBalance)
                    .fontStyle("B")
                    .build();

            List<ApPurchasePayableItemDetailReportDTO> vendorLines = new ArrayList<>();
            for (var accountLine : listAccountIdsTemp) {
                List<OffSettingItemReportAp> offSettingItemReportAps = listReportGroupAccountId.get(accountLine);
                if (offSettingItemReportAps == null) continue;
                for (OffSettingItemReportAp ap : offSettingItemReportAps) {
                    if (!vendorLine.equals(ap.getVendorId())) continue;
                    Long idTransApDebit = glTransDetailsMap.containsKey(ap.getReferenceDebitId()) ? glTransDetailsMap.get(ap.getReferenceDebitId()).getReferenceItemId() : null;
                    Long vendorDebit = idTransApDebit != null && apTransDetailsMap.containsKey(idTransApDebit) ? apTransDetailsMap.get(idTransApDebit).getVendorId() : null;
                    Long idTransApCredit = glTransDetailsMap.containsKey(ap.getReferenceCreditId()) ? glTransDetailsMap.get(ap.getReferenceCreditId()).getReferenceItemId() : null;
                    Long vendorCredit = idTransApCredit != null && apTransDetailsMap.containsKey(idTransApCredit) ? apTransDetailsMap.get(idTransApCredit).getVendorId() : null;
                    if (!isReportTrialBalance(ap, accountLine, vendorDebit, vendorCredit)) continue;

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

                    ApPurchasePayableItemDetailReportDTO line = new ApPurchasePayableItemDetailReportDTO();
                    line.setVendorId(vendorLine);
                    line.setAccountId(accountLine);
                    line.setPostingDate(ap.getPostingDate());
                    line.setDocumentNumber(ap.getDocumentNumber());
                    line.setInvoiceNumber(ap.getInvoiceNumber());
                    line.setTransHeaderId(ap.getTransHeaderId());
                    line.setApDocType(ap.getApDocType());
                    line.setDocDate(ap.getDocumentDate());
                    if (erpAccountDTOMap.containsKey(accountLine)) {
                        line.setAccountCode(erpAccountDTOMap.get(accountLine).getAccountCode());
                    }
                    if (vendorDTOMap.containsKey(vendorLine)) {
                        line.setVendorCode(vendorDTOMap.get(vendorLine).getVendorCode());
                        line.setVendorName(vendorDTOMap.get(vendorLine).getVendorName());
                    }
                    Long debitAcct = ap.getDebitAcct();
                    Long creditAcct = ap.getCreditAcct();
                    BigDecimal localAmount = ap.getLocalAmount();
                    GlTransDetails glDesc = glTransDetailsMap.getOrDefault(ap.getDebitAcct().equals(accountLine) ? ap.getReferenceCreditId() : ap.getReferenceDebitId(), new GlTransDetails());
                    if (glDesc.getDescription() == null) {
                        line.setDescription(ap.getDescription());
                    } else {
                        line.setDescription(glDesc.getDescription());
                    }

                    if (searchLower != null) {
                        boolean matchDescription = line.getDescription() != null && line.getDescription().toLowerCase().contains(searchLower);
                        boolean matchInvoiceNumber = line.getInvoiceNumber() != null && line.getInvoiceNumber().toLowerCase().contains(searchLower);
                        if (!matchDescription && !matchInvoiceNumber) continue;
                    }

                    if (!debitAcct.equals(creditAcct)) {
                        if (creditAcct.equals(accountLine)) {
                            line.setOffsetAccountId(debitAcct);
                            if (erpAccountDTOMap.containsKey(debitAcct)) line.setOffsetAccountCode(erpAccountDTOMap.get(debitAcct).getAccountCode());
                            line.setCreditAmount(signedApAmount(apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ap.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_CREDIT,
                                    ap.getReferenceCreditId(), localAmount));
                        } else if (debitAcct.equals(accountLine)) {
                            line.setOffsetAccountId(creditAcct);
                            if (erpAccountDTOMap.containsKey(creditAcct)) line.setOffsetAccountCode(erpAccountDTOMap.get(creditAcct).getAccountCode());
                            line.setDebitAmount(signedApAmount(apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ap.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_DEBIT,
                                    ap.getReferenceDebitId(), localAmount));
                        }
                    } else {
                        if (vendorCredit != null && ap.getCreditAcct().equals(accountLine) && vendorCredit.equals(ap.getVendorId())) {
                            line.setOffsetAccountId(ap.getCreditAcct());
                            line.setCreditAmount(signedApAmount(apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ap.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_CREDIT,
                                    ap.getReferenceCreditId(), localAmount));
                        } else if (vendorDebit != null && ap.getDebitAcct().equals(accountLine) && vendorDebit.equals(ap.getVendorId())) {
                            line.setOffsetAccountId(ap.getDebitAcct());
                            line.setDebitAmount(signedApAmount(apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ap.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_DEBIT,
                                    ap.getReferenceDebitId(), localAmount));
                        }
                    }

                    Long debitDetailId = idTransApDebit;
                    Long creditDetailId = idTransApCredit;
                    Long resolvedRefId = null;

                    if (debitDetailId != null) {
                        if (allDetailsById.containsKey(debitDetailId)) {
                            ApTransDetails apDet = allDetailsById.get(debitDetailId);
                            if (apDet != null && apDet.getReferenceItemId() != null) {
                                resolvedRefId = apDet.getReferenceItemId();
                            }
                        } else {
                            // debitDetailId vốn đã là SCM transaction ID (referenceItemId) lưu trực tiếp từ GL
                            resolvedRefId = debitDetailId;
                        }
                    }
                    if (resolvedRefId == null && creditDetailId != null) {
                        if (allDetailsById.containsKey(creditDetailId)) {
                            ApTransDetails apDet = allDetailsById.get(creditDetailId);
                            if (apDet != null && apDet.getReferenceItemId() != null) {
                                resolvedRefId = apDet.getReferenceItemId();
                            }
                        } else {
                            resolvedRefId = creditDetailId;
                        }
                    }
                    // Fallback: nếu vẫn chưa tìm thấy, tìm trong allDetailsForHeaders dòng ApTransDetails có accountId tương ứng
                    if (resolvedRefId == null && ap.getTransHeaderId() != null) {
                        for (ApTransDetails apDet : allDetailsForHeaders) {
                            if (Objects.equals(apDet.getApTransHeaderId(), ap.getTransHeaderId())
                                    && Objects.equals(apDet.getAccountId(), ap.getDebitAcct())
                                    && apDet.getReferenceItemId() != null) {
                                resolvedRefId = apDet.getReferenceItemId();
                                break;
                            }
                        }
                    }

                    if (resolvedRefId != null) {
                        line.setReferenceItemId(resolvedRefId);
                        allRefTransactionIds.add(resolvedRefId);
                    }
                    vendorLines.add(line);
                }
            }

            Map<Long, ApTrialBalanceItemDTO> itemMap = Collections.emptyMap();
            if (!allRefTransactionIds.isEmpty() && scmInvoiceShareService != null) {
                try {
                    itemMap = scmInvoiceShareService.fetchItemsByTransactionIds(cid, uid, allRefTransactionIds);
                } catch (Exception e) {
                    log.warn("Error enriching items from scm-invoice: {}", e.getMessage());
                }
            }
            if (itemMap == null) {
                itemMap = Collections.emptyMap();
            }

            Map<String, List<ApPurchasePayableItemDetailReportDTO>> docGroupMap = new LinkedHashMap<>();
            for (ApPurchasePayableItemDetailReportDTO l : vendorLines) {
                if (StringUtils.isNotEmpty(l.getDocumentNumber())) {
                    docGroupMap.computeIfAbsent(l.getDocumentNumber(), k -> new ArrayList<>()).add(l);
                }
            }

            Double vendorTotalQuantity = 0.0;
            BigDecimal vendorTotalPayable = BigDecimal.ZERO;
            BigDecimal vendorTotalDiscount = BigDecimal.ZERO;
            BigDecimal vendorTotalPaid = BigDecimal.ZERO;

            List<ApPurchasePayableItemDetailReportDTO> vendorResult = new ArrayList<>();

            for (Map.Entry<String, List<ApPurchasePayableItemDetailReportDTO>> docEntry : docGroupMap.entrySet()) {
                String docNo = docEntry.getKey();
                List<ApPurchasePayableItemDetailReportDTO> docGroup = docEntry.getValue();
                ApPurchasePayableItemDetailReportDTO firstLine = docGroup.get(0);

                Instant postingDate = firstLine.getPostingDate();
                Instant docDate = firstLine.getDocDate() != null ? firstLine.getDocDate() : postingDate;
                String invoiceNo = StringUtils.isNotEmpty(firstLine.getInvoiceNumber()) ? firstLine.getInvoiceNumber() : "";
                String docDesc = StringUtils.isNotEmpty(firstLine.getDescription()) ? firstLine.getDescription() : "";
                String lineVendorCode = StringUtils.isNotEmpty(firstLine.getVendorCode()) ? firstLine.getVendorCode() : vendorCode;
                String lineVendorName = StringUtils.isNotEmpty(firstLine.getVendorName()) ? firstLine.getVendorName() : vendorName;

                BigDecimal docPayable = BigDecimal.ZERO;
                BigDecimal docPaid = BigDecimal.ZERO;
                for (ApPurchasePayableItemDetailReportDTO l : docGroup) {
                    if (l.getCreditAmount() != null) docPayable = docPayable.add(l.getCreditAmount());
                    if (l.getDebitAmount() != null) docPaid = docPaid.add(l.getDebitAmount());
                }

                if (docPayable.compareTo(BigDecimal.ZERO) > 0) {
                    // --- 1. CHỨNG TỪ MUA HÀNG: INVOICE_HEADER ---
                    ApPurchasePayableItemDetailReportDTO headerRow = ApPurchasePayableItemDetailReportDTO.builder()
                            .rowType("INVOICE_HEADER")
                            .vendorId(vendorLine)
                            .vendorCode(lineVendorCode)
                            .vendorName(lineVendorName)
                            .postingDate(postingDate)
                            .docDate(docDate)
                            .documentNumber(docNo)
                            .invoiceNumber(invoiceNo)
                            .description(StringUtils.isNotEmpty(docDesc) ? docDesc :
                                    ("Mua hàng " + lineVendorName + " theo hóa đơn số " + (StringUtils.isNotEmpty(invoiceNo) ? invoiceNo : docNo)))
                            .fontStyle("B")
                            .build();
                    vendorResult.add(headerRow);

                    // --- 2. CÁC DÒNG MẶT HÀNG: ITEM_LINE ---
                    Double docQuantity = 0.0;
                    BigDecimal docDiscount = BigDecimal.ZERO;
                    BigDecimal itemsBeforeTaxSum = BigDecimal.ZERO;

                    List<ApPurchasePayableItemDetailReportDTO> itemLines = new ArrayList<>();
                    List<ApPurchasePayableItemDetailReportDTO> taxLines = new ArrayList<>();

                    for (ApPurchasePayableItemDetailReportDTO l : docGroup) {
                        if ((l.getOffsetAccountCode() != null && l.getOffsetAccountCode().startsWith("133")) ||
                            (l.getDescription() != null && l.getDescription().toLowerCase().contains("thuế"))) {
                            taxLines.add(l);
                        } else {
                            itemLines.add(l);
                        }
                    }

                    for (ApPurchasePayableItemDetailReportDTO l : itemLines) {
                        Long refItemId = l.getReferenceItemId();
                        ApTrialBalanceItemDTO it = (refItemId != null) ? itemMap.get(refItemId) : null;

                        if (it != null) {
                            Double itQty = it.getQuantity() != null ? it.getQuantity() : 0.0;
                            docQuantity += itQty;
                            if (it.getDiscountAmount() != null) docDiscount = docDiscount.add(it.getDiscountAmount());
                            BigDecimal itemAmt = it.getAmountBeforeTax() != null ? it.getAmountBeforeTax() : l.getCreditAmount();
                            if (itemAmt != null) itemsBeforeTaxSum = itemsBeforeTaxSum.add(itemAmt);

                            String itemDesc = (StringUtils.isNotEmpty(it.getItemCode()) ? it.getItemCode() + " - " : "") + (it.getItemName() != null ? it.getItemName() : "");
                            if (StringUtils.isBlank(itemDesc)) {
                                itemDesc = StringUtils.isNotEmpty(l.getDescription()) ? l.getDescription() : docDesc;
                            }
                            ApPurchasePayableItemDetailReportDTO itemRow = ApPurchasePayableItemDetailReportDTO.builder()
                                    .rowType("ITEM_LINE")
                                    .vendorId(vendorLine)
                                    .documentNumber(docNo)
                                    .postingDate(postingDate)
                                    .docDate(docDate)
                                    .description(itemDesc)
                                    .accountCode(l.getAccountCode() != null ? l.getAccountCode() : firstLine.getAccountCode())
                                    .offsetAccountId(l.getOffsetAccountId())
                                    .offsetAccountCode(l.getOffsetAccountCode())
                                    .unit(it.getUnit())
                                    .quantity(it.getQuantity())
                                    .unitPrice(it.getUnitPrice())
                                    .payableAmount(itemAmt)
                                    .discountAmount(it.getDiscountAmount())
                                    .referenceItemId(refItemId)
                                    .build();
                            vendorResult.add(itemRow);
                        } else {
                            String itemDesc = StringUtils.isNotEmpty(l.getDescription()) ? l.getDescription() : docDesc;
                            ApPurchasePayableItemDetailReportDTO itemRow = ApPurchasePayableItemDetailReportDTO.builder()
                                    .rowType("ITEM_LINE")
                                    .vendorId(vendorLine)
                                    .documentNumber(docNo)
                                    .postingDate(postingDate)
                                    .docDate(docDate)
                                    .description(itemDesc)
                                    .accountCode(l.getAccountCode() != null ? l.getAccountCode() : firstLine.getAccountCode())
                                    .offsetAccountId(l.getOffsetAccountId())
                                    .offsetAccountCode(l.getOffsetAccountCode())
                                    .payableAmount(l.getCreditAmount())
                                    .referenceItemId(l.getReferenceItemId())
                                    .build();
                            vendorResult.add(itemRow);
                        }
                    }

                    // --- 3. DÒNG THUẾ GTGT: TAX_LINE ---
                    if (!taxLines.isEmpty()) {
                        for (ApPurchasePayableItemDetailReportDTO tLine : taxLines) {
                            ApPurchasePayableItemDetailReportDTO taxRow = ApPurchasePayableItemDetailReportDTO.builder()
                                    .rowType("TAX_LINE")
                                    .vendorId(vendorLine)
                                    .documentNumber(docNo)
                                    .description(StringUtils.isNotEmpty(tLine.getDescription()) ? tLine.getDescription() : "Thuế GTGT")
                                    .accountCode(tLine.getAccountCode() != null ? tLine.getAccountCode() : firstLine.getAccountCode())
                                    .offsetAccountId(tLine.getOffsetAccountId())
                                    .offsetAccountCode(tLine.getOffsetAccountCode())
                                    .quantity(0.0)
                                    .unitPrice(BigDecimal.ZERO)
                                    .payableAmount(tLine.getCreditAmount())
                                    .build();
                            vendorResult.add(taxRow);
                        }
                    } else if (itemsBeforeTaxSum.compareTo(BigDecimal.ZERO) > 0 && docPayable.compareTo(itemsBeforeTaxSum) > 0) {
                        BigDecimal taxAmt = docPayable.subtract(itemsBeforeTaxSum);
                        ApPurchasePayableItemDetailReportDTO taxRow = ApPurchasePayableItemDetailReportDTO.builder()
                                .rowType("TAX_LINE")
                                .vendorId(vendorLine)
                                .documentNumber(docNo)
                                .description("Thuế GTGT")
                                .accountCode(firstLine.getAccountCode())
                                .offsetAccountCode("13311")
                                .quantity(0.0)
                                .unitPrice(BigDecimal.ZERO)
                                .payableAmount(taxAmt)
                                .build();
                        vendorResult.add(taxRow);
                    }

                    // --- 4. CỘNG THEO CHỨNG TỪ: DOC_SUBTOTAL ---
                    runningBalance = runningBalance.add(docPayable).subtract(docPaid);
                    vendorTotalQuantity += docQuantity;
                    vendorTotalPayable = vendorTotalPayable.add(docPayable);
                    vendorTotalDiscount = vendorTotalDiscount.add(docDiscount);
                    vendorTotalPaid = vendorTotalPaid.add(docPaid);

                    ApPurchasePayableItemDetailReportDTO subtotalRow = ApPurchasePayableItemDetailReportDTO.builder()
                            .rowType("DOC_SUBTOTAL")
                            .vendorId(vendorLine)
                            .documentNumber(docNo)
                            .description("Cộng theo chứng từ")
                            .quantity(docQuantity > 0 ? docQuantity : null)
                            .payableAmount(docPayable)
                            .discountAmount(docDiscount.compareTo(BigDecimal.ZERO) > 0 ? docDiscount : null)
                            .paidAmount(docPaid.compareTo(BigDecimal.ZERO) > 0 ? docPaid : null)
                            .balance(runningBalance)
                            .fontStyle("B")
                            .build();
                    vendorResult.add(subtotalRow);

                } else if (docPaid.compareTo(BigDecimal.ZERO) > 0) {
                    // --- CHỨNG TỪ THANH TOÁN: PAYMENT_LINE ---
                    ApPurchasePayableItemDetailReportDTO payRow = ApPurchasePayableItemDetailReportDTO.builder()
                            .rowType("PAYMENT_LINE")
                            .vendorId(vendorLine)
                            .vendorCode(lineVendorCode)
                            .vendorName(lineVendorName)
                            .postingDate(postingDate)
                            .docDate(docDate)
                            .documentNumber(docNo)
                            .invoiceNumber(invoiceNo)
                            .description(StringUtils.isNotEmpty(docDesc) ? docDesc : "Trả tiền Nhà cung cấp")
                            .accountCode(firstLine.getAccountCode())
                            .offsetAccountId(firstLine.getOffsetAccountId())
                            .offsetAccountCode(firstLine.getOffsetAccountCode())
                            .paidAmount(docPaid)
                            .fontStyle("B")
                            .build();
                    vendorResult.add(payRow);

                    runningBalance = runningBalance.subtract(docPaid);
                    vendorTotalPaid = vendorTotalPaid.add(docPaid);

                    ApPurchasePayableItemDetailReportDTO subtotalRow = ApPurchasePayableItemDetailReportDTO.builder()
                            .rowType("DOC_SUBTOTAL")
                            .vendorId(vendorLine)
                            .documentNumber(docNo)
                            .description("Cộng theo chứng từ")
                            .paidAmount(docPaid)
                            .balance(runningBalance)
                            .fontStyle("B")
                            .build();
                    vendorResult.add(subtotalRow);
                }
            }

            if (!vendorResult.isEmpty() || openLine.getBalance().compareTo(BigDecimal.ZERO) != 0 || vendorIdSelected.compareTo(0L) != 0) {
                response.add(openLine);
                response.addAll(vendorResult);
                totalGrandQuantity += vendorTotalQuantity;
                totalGrandPayable = totalGrandPayable.add(vendorTotalPayable);
                totalGrandDiscount = totalGrandDiscount.add(vendorTotalDiscount);
                totalGrandPaid = totalGrandPaid.add(vendorTotalPaid);
                finalGrandBalance = runningBalance;
            }
        }

        // --- DÒNG TỔNG CỘNG: GRAND_TOTAL ---
        if (!response.isEmpty()) {
            ApPurchasePayableItemDetailReportDTO grandTotalRow = ApPurchasePayableItemDetailReportDTO.builder()
                    .rowType("GRAND_TOTAL")
                    .description("Tổng cộng")
                    .quantity(totalGrandQuantity > 0 ? totalGrandQuantity : null)
                    .payableAmount(totalGrandPayable)
                    .discountAmount(totalGrandDiscount.compareTo(BigDecimal.ZERO) > 0 ? totalGrandDiscount : null)
                    .paidAmount(totalGrandPaid)
                    .balance(finalGrandBalance)
                    .fontStyle("B")
                    .build();
            response.add(grandTotalRow);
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

    /**
     * Vế (Nợ/Có) của 1 dòng OffsettingAccountItem đối với tài khoản accountLine của nhà cung cấp — cùng logic
     * xác định vế/tài khoản đối ứng như trialBalanceReport. localAmount/transactionAmount đã mang dấu thật
     * (âm nếu "hạch toán âm"), nguyên tệ lấy dấu theo tiền quy đổi.
     */
    private record ApCurrencyLineSide(boolean debit, Long offsetAccountId, BigDecimal localAmount, BigDecimal transactionAmount) {
    }

    private ApCurrencyLineSide resolveApCurrencyLineSide(OffSettingItemReportAp ap, Long accountLine,
                                                         Map<Long, ApTransDetails> apTransDetailsMap,
                                                         Map<Long, GlTransDetails> glTransDetailsMap,
                                                         Map<String, BigDecimal> apSignedAmountMap,
                                                         Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType) {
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

        if (!isReportTrialBalance(ap, accountLine, vendorDebit, vendorCredit)) return null;

        Long debitAcct = ap.getDebitAcct();
        Long creditAcct = ap.getCreditAcct();
        Boolean debit = null;
        Long offsetAccountId = null;
        if (!debitAcct.equals(creditAcct)) {
            if (creditAcct.equals(accountLine)) {
                debit = false;
                offsetAccountId = debitAcct;
            } else if (debitAcct.equals(accountLine)) {
                debit = true;
                offsetAccountId = creditAcct;
            }
        } else if (vendorCredit != null && creditAcct.equals(accountLine) && vendorCredit.equals(ap.getVendorId())) {
            debit = false;
            offsetAccountId = creditAcct;
        } else if (vendorDebit != null && debitAcct.equals(accountLine) && vendorDebit.equals(ap.getVendorId())) {
            debit = true;
            offsetAccountId = debitAcct;
        }
        if (debit == null) return null;

        BigDecimal localAmount = signedApAmount(apSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                ap.getDocumentNumber(), accountLine,
                debit ? Constants.TRANSACTION_RECORD_TYPE_DEBIT : Constants.TRANSACTION_RECORD_TYPE_CREDIT,
                debit ? ap.getReferenceDebitId() : ap.getReferenceCreditId(), ap.getLocalAmount());
        BigDecimal transactionAmount = ap.getTransactionAmount() == null ? BigDecimal.ZERO : ap.getTransactionAmount().abs();
        if (localAmount.signum() < 0) transactionAmount = transactionAmount.negate();
        return new ApCurrencyLineSide(debit, offsetAccountId, localAmount, transactionAmount);
    }

    /**
     * SỔ CHI TIẾT CÔNG NỢ PHẢI TRẢ THEO NGOẠI TỆ — cùng logic trialBalanceReport (chọn nhà cung cấp/tài khoản,
     * xác định vế Nợ/Có, hạch toán âm, lọc tài khoản đối ứng, search), bổ sung lọc loại tiền và cột số tiền
     * nguyên tệ. Mỗi nhà cung cấp tách thành từng nhóm theo loại tiền (đầu kỳ / chứng từ / phát sinh / cuối kỳ).
     * <p>
     * Số dư đầu kỳ lấy từ account_partner_currency_history (cùng nguồn với account_vendor_history nhưng tách theo
     * loại tiền, có nguyên tệ) — xem PartnerCurrencyHistoryService. Mirror ArTransHeaderService#trialBalanceDetailCurrencyReport.
     */
    public List<ApTrialBalanceDetailCurrencyReportDTO> trialBalanceCurrencyReport(Long cid, String uid, String vendorIds, Long vendorIdSelected, String accountIds, String offsetAccountIds, Long currencyId, String search, Instant fromDate, Instant toDate) {

        String searchLower = (search == null || search.isBlank()) ? null : search.trim().toLowerCase();

        var response = new ArrayList<ApTrialBalanceDetailCurrencyReportDTO>();

        Instant toDateFilter = DateTimeUtils.getLastDayOfMonth(toDate);

        var listVendorIds = new ArrayList<Long>();
        // HashSet (không phải LinkedHashSet) để thứ tự nhà cung cấp trả về giống hệt trialBalanceReport
        var listVendorIdsTemp = new HashSet<Long>();
        var listAccountIds = new ArrayList<Long>();
        var listAccountIdsTemp = new HashSet<Long>();
        var listOffsetAccountIds = new HashSet<Long>();
        if (offsetAccountIds != null && !offsetAccountIds.trim().isEmpty()) {
            for (String offsetAccount : offsetAccountIds.split(",")) {
                if (!offsetAccount.trim().isEmpty()) {
                    listOffsetAccountIds.add(Long.parseLong(offsetAccount.trim()));
                }
            }
        }
        var listPeriodIds = new ArrayList<Long>();

        var listVendor = erpMdModuleService.getAllVendorByCid(cid, uid);

        try {
            if (vendorIds != null && !vendorIds.isBlank()) {
                listVendorIds.addAll(
                        Arrays.stream(vendorIds.split(","))
                                .map(String::trim)
                                .filter(s -> !s.isEmpty())
                                .map(Long::parseLong)
                                .toList()
                );
            }
        } catch (Exception e) {
            listVendorIds.clear();
        }

        if (listVendorIds.isEmpty() && listVendor != null && !listVendor.isEmpty()) {
            listVendorIds.addAll(listVendor.stream().map(VendorDTO::getId).toList());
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

        if (listAccountIds.isEmpty()) {
            listAccountIds.addAll(listAccount.stream().map(ErpAccountDTO::getId).toList());
        }

        var listBeforeToPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, toDate);
        for (var periodBeforeTo : listBeforeToPeriod) {
            listPeriodIds.add(periodBeforeTo.getId());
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

        // Chứng từ trong kỳ
        var listReport = offsettingItemRepo.getListReportByCurrency(cid, listAccountIdsTemp, currencyId, fromDate, toDateFilter)
                .stream().filter(i -> listVendorIdsTemp.contains(i.getVendorId()) && listAccountIdsTemp.contains(i.getAccountId())).toList();

        // Số dư đầu kỳ theo loại tiền = account_partner_currency_history tới đầu kỳ chứa fromDate
        // + chứng từ từ đầu kỳ đó tới trước fromDate (khi fromDate không phải ngày đầu kỳ).
        // Danh sách đối tượng lớn -> truyền 0 (tất cả) rồi lọc trong Java, tránh vượt giới hạn tham số IN.
        Collection<Long> openingVendorIds = listVendorIdsTemp.size() > 1000 ? List.of(0L) : listVendorIdsTemp;
        Map<Long, List<Map.Entry<PartnerCurrencyHistoryService.BalanceKey, BigDecimal[]>>> openingHistoryByVendor =
                partnerCurrencyHistoryService.getOpeningBalances(cid, uid, AccountPartnerCurrencyHistory.PARTNER_TYPE_VENDOR,
                                listAccountIdsTemp, openingVendorIds, currencyId, fromDate)
                        .entrySet().stream()
                        .collect(Collectors.groupingBy(e -> e.getKey().partnerId()));
        Instant openingPeriodStart = partnerCurrencyHistoryService.getOpeningPeriodStart(cid, uid, fromDate);
        List<OffSettingItemReportAp> listOpenReport = openingPeriodStart == null ? List.of()
                : offsettingItemRepo.getListReportByCurrency(cid, listAccountIdsTemp, currencyId, openingPeriodStart, fromDate)
                .stream().filter(i -> listVendorIdsTemp.contains(i.getVendorId()) && listAccountIdsTemp.contains(i.getAccountId())).toList();

        var allItems = new ArrayList<OffSettingItemReportAp>(listReport);
        allItems.addAll(listOpenReport);
        List<Instant> docDates = allItems.stream().map(OffSettingItemReportAp::getDocumentDate).distinct().sorted().toList();
        Set<Long> referenceItemIds = new HashSet<>();
        for (OffSettingItemReportAp item : allItems) {
            referenceItemIds.add(item.getReferenceCreditId());
            referenceItemIds.add(item.getReferenceDebitId());
        }

        Map<Long, ApTransDetails> apTransDetailsMap = docDates.isEmpty() ? Map.of()
                : apTransDetailsRepo.getByReport(cid, listAccountIds, docDates).stream()
                .collect(Collectors.toMap(ApTransDetails::getId, Function.identity()));
        List<GlTransDetails> glTransDetailsList = referenceItemIds.isEmpty() ? List.of()
                : glTransDetailsRepo.findAllByCompanyIdAndStatusAndReferenceItemIdInOrIdIn(cid, Constants.ENTITY_ACTIVE, referenceItemIds, referenceItemIds);
        Map<Long, GlTransDetails> glTransDetailsMap = glTransDetailsList.stream().collect(Collectors.toMap(GlTransDetails::getId, Function.identity()));
        Map<String, BigDecimal> apSignedAmountMap = docDates.isEmpty() ? Map.of()
                : apTransDetailsRepo.getSignedAmountsByReport(cid, listAccountIds, docDates).stream()
                .collect(Collectors.toMap(ApSignedAmountDTO::key, ApSignedAmountDTO::getLocalAmount, (a, b) -> a));
        Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType =
                GlSignedAmountResolver.buildRefItemIdRecordTypeMap(glTransDetailsList);

        Map<Long, List<OffSettingItemReportAp>> reportByVendor = listReport.stream().collect(Collectors.groupingBy(OffSettingItemReportAp::getVendorId));
        Map<Long, List<OffSettingItemReportAp>> openByVendor = listOpenReport.stream().collect(Collectors.groupingBy(OffSettingItemReportAp::getVendorId));

        for (var vendorLine : listVendorIdsTemp) {

            // Số dư đầu kỳ NET (Nợ - Có) theo loại tiền -> tài khoản: [quy đổi, nguyên tệ]
            Map<Long, Map<Long, BigDecimal[]>> openByCurrency = new LinkedHashMap<>();
            for (var opening : openingHistoryByVendor.getOrDefault(vendorLine, List.of())) {
                if (!listAccountIdsTemp.contains(opening.getKey().accountId())) continue;
                addCurrencyOpening(openByCurrency, opening.getKey().currencyId(), opening.getKey().accountId(),
                        opening.getValue()[0], opening.getValue()[1]);
            }
            for (OffSettingItemReportAp ap : openByVendor.getOrDefault(vendorLine, List.of())) {
                var side = resolveApCurrencyLineSide(ap, ap.getAccountId(), apTransDetailsMap, glTransDetailsMap, apSignedAmountMap, mapRefItemIdAndRecordType);
                if (side == null) continue;
                addCurrencyOpening(openByCurrency, ap.getCurrencyId(), ap.getAccountId(),
                        side.debit() ? side.localAmount() : side.localAmount().negate(),
                        side.debit() ? side.transactionAmount() : side.transactionAmount().negate());
            }

            // Dòng chứng từ trong kỳ theo loại tiền — thứ tự theo tài khoản rồi ngày hạch toán như trialBalanceReport
            Map<Long, List<ApTrialBalanceDetailCurrencyReportDTO>> linesByCurrency = new LinkedHashMap<>();
            var vendorItems = reportByVendor.getOrDefault(vendorLine, List.of());
            for (var accountLine : listAccountIdsTemp) {
                for (OffSettingItemReportAp ap : vendorItems) {
                    if (!accountLine.equals(ap.getAccountId())) continue;

                    var side = resolveApCurrencyLineSide(ap, accountLine, apTransDetailsMap, glTransDetailsMap, apSignedAmountMap, mapRefItemIdAndRecordType);
                    if (side == null) continue;
                    if (!listOffsetAccountIds.isEmpty() && !listOffsetAccountIds.contains(side.offsetAccountId())) continue;

                    GlTransDetails glDesc = glTransDetailsMap.getOrDefault(
                            ap.getDebitAcct().equals(accountLine) ? ap.getReferenceCreditId() : ap.getReferenceDebitId(),
                            new GlTransDetails());
                    String description = glDesc.getDescription() == null ? ap.getDescription() : glDesc.getDescription();

                    if (searchLower != null) {
                        boolean matchDescription = description != null && description.toLowerCase().contains(searchLower);
                        boolean matchInvoiceNumber = ap.getInvoiceNumber() != null && ap.getInvoiceNumber().toLowerCase().contains(searchLower);
                        if (!matchDescription && !matchInvoiceNumber) continue;
                    }

                    ApTrialBalanceDetailCurrencyReportDTO line = new ApTrialBalanceDetailCurrencyReportDTO();
                    line.setVendorId(vendorLine);
                    line.setAccountId(accountLine);
                    line.setCurrencyId(ap.getCurrencyId());
                    line.setPostingDate(ap.getPostingDate());
                    line.setDocumentNumber(ap.getDocumentNumber());
                    line.setInvoiceNumber(ap.getInvoiceNumber());
                    line.setTransHeaderId(ap.getTransHeaderId());
                    line.setApDocType(ap.getApDocType());
                    line.setDescription(description);
                    line.setOffsetAccountId(side.offsetAccountId());
                    if (side.debit()) {
                        line.setDebitAmount(side.localAmount());
                        line.setTransactionDebitAmount(side.transactionAmount());
                    } else {
                        line.setCreditAmount(side.localAmount());
                        line.setTransactionCreditAmount(side.transactionAmount());
                    }
                    linesByCurrency.computeIfAbsent(ap.getCurrencyId(), k -> new ArrayList<>()).add(line);
                }
            }

            var currencies = new LinkedHashSet<Long>(openByCurrency.keySet());
            currencies.addAll(linesByCurrency.keySet());

            for (Long currencyLine : currencies) {
                var openByAccount = openByCurrency.getOrDefault(currencyLine, Map.of());
                var lines = linesByCurrency.getOrDefault(currencyLine, List.of());

                // Giống trialBalanceReport: số dư NET của TỪNG tài khoản dương -> cột Nợ, âm -> cột Có
                // (không bù trừ giữa các tài khoản). open = NET tổng, dùng tính số dư cuối kỳ.
                ApTrialBalanceDetailCurrencyReportDTO openLine = new ApTrialBalanceDetailCurrencyReportDTO();
                openLine.setVendorId(vendorLine);
                openLine.setCurrencyId(currencyLine);
                openLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.OPEN_BALANCE.v());
                BigDecimal[] open = {BigDecimal.ZERO, BigDecimal.ZERO};
                for (BigDecimal[] accountOpen : openByAccount.values()) {
                    open[0] = open[0].add(accountOpen[0]);
                    open[1] = open[1].add(accountOpen[1]);
                    if (accountOpen[0].signum() > 0) openLine.setDebitAmount(openLine.getDebitAmount().add(accountOpen[0]));
                    if (accountOpen[0].signum() < 0) openLine.setCreditAmount(openLine.getCreditAmount().add(accountOpen[0].abs()));
                    if (accountOpen[1].signum() > 0) openLine.setTransactionDebitAmount(openLine.getTransactionDebitAmount().add(accountOpen[1]));
                    if (accountOpen[1].signum() < 0) openLine.setTransactionCreditAmount(openLine.getTransactionCreditAmount().add(accountOpen[1].abs()));
                }
                if (lines.isEmpty() && openLine.getDebitAmount().signum() == 0 && openLine.getCreditAmount().signum() == 0
                        && openLine.getTransactionDebitAmount().signum() == 0 && openLine.getTransactionCreditAmount().signum() == 0) continue;

                BigDecimal sumDebit = BigDecimal.ZERO, sumCredit = BigDecimal.ZERO;
                BigDecimal sumTransDebit = BigDecimal.ZERO, sumTransCredit = BigDecimal.ZERO;
                for (var line : lines) {
                    sumDebit = sumDebit.add(line.getDebitAmount());
                    sumCredit = sumCredit.add(line.getCreditAmount());
                    sumTransDebit = sumTransDebit.add(line.getTransactionDebitAmount());
                    sumTransCredit = sumTransCredit.add(line.getTransactionCreditAmount());
                }

                ApTrialBalanceDetailCurrencyReportDTO ariseLine = new ApTrialBalanceDetailCurrencyReportDTO();
                ariseLine.setVendorId(vendorLine);
                ariseLine.setCurrencyId(currencyLine);
                ariseLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v());
                ariseLine.setDebitAmount(sumDebit);
                ariseLine.setCreditAmount(sumCredit);
                ariseLine.setTransactionDebitAmount(sumTransDebit);
                ariseLine.setTransactionCreditAmount(sumTransCredit);

                ApTrialBalanceDetailCurrencyReportDTO endLine = new ApTrialBalanceDetailCurrencyReportDTO();
                endLine.setVendorId(vendorLine);
                endLine.setCurrencyId(currencyLine);
                endLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v());
                setCurrencyBalance(endLine,
                        open[0].add(sumDebit).subtract(sumCredit),
                        open[1].add(sumTransDebit).subtract(sumTransCredit));

                List<ApTrialBalanceDetailCurrencyReportDTO> result = new ArrayList<>();
                result.add(openLine);
                result.addAll(lines);
                result.add(ariseLine);
                result.add(endLine);
                result.forEach(r -> {
                    if (r.getDocumentNumber() == null) r.setDocumentNumber("");
                    if (r.getDescription() == null) r.setDescription("");
                });
                response.addAll(result);
            }
        }

        return response;
    }

    private static void addCurrencyOpening(Map<Long, Map<Long, BigDecimal[]>> openByCurrency, Long currencyId, Long accountId,
                                           BigDecimal localNet, BigDecimal transactionNet) {
        var open = openByCurrency.computeIfAbsent(currencyId, k -> new LinkedHashMap<>())
                .computeIfAbsent(accountId, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
        open[0] = open[0].add(localNet);
        open[1] = open[1].add(transactionNet);
    }

    // Số dư NET >= 0 -> bên Nợ, < 0 -> bên Có (quy đổi và nguyên tệ xét dấu riêng)
    private void setCurrencyBalance(ApTrialBalanceDetailCurrencyReportDTO line, BigDecimal localNet, BigDecimal transactionNet) {
        if (localNet.signum() >= 0) {
            line.setDebitAmount(localNet);
        } else {
            line.setCreditAmount(localNet.abs());
        }
        if (transactionNet.signum() >= 0) {
            line.setTransactionDebitAmount(transactionNet);
        } else {
            line.setTransactionCreditAmount(transactionNet.abs());
        }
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
        } else if (listVendorIds.size() > 0 && listVendorIds.getFirst() != 0) {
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
            throw new BusinessException(Constants.ValidationCode.account_id_is_null);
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
        } else if (listVendorIds.size() > 0 && listVendorIds.getFirst() != 0) {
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
        } else if (listVendorIds.size() > 0 && listVendorIds.getFirst() != 0) {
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
            transDetail.setVendorId(item.getVendorId() != null
                    ? item.getVendorId()
                    : resolveDetailVendorId(cid, item.getReferenceItemId(), null, request.getVendorId()));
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
                    // Không lọc theo loại tài khoản: FE gửi segment là lưu CoElement.
                    if (hasSegment(item)) {
                        coElement.setTransactionItemId(transDetail.getId());
                        coElement = coElementRepo.save(coElement);
                        List<GlTransDetailsSegmentDTO> segments = item.getSegments();
                        if (segments != null && !segments.isEmpty()) {
                            for (GlTransDetailsSegmentDTO segment : segments) {
                                glTransHeaderService.createCoElementDetail(cid, uid, segment, coElement);
                            }
                        }
                    }

                    ApTransDetails finalTransDetail = transDetail;
                    var accountVendor = accountVendorList.stream().filter(x -> Objects.equals(x.getId(), finalTransDetail.getAccountId())).findFirst().orElse(null);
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

                    var accountCustomer = accountCustomerList.stream().filter(x -> Objects.equals(x.getId(), finalTransDetail.getAccountId())).findFirst().orElse(null);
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
        headerClearingService.recalcForDocumentSafely(cid, uid, HeaderClearingService.Module.AP, result.getId());
        return result;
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
        List<Map<String, Object>> idsAPDetail = repo.findAccountIdByTransIdAndCid(cid, request.getTransactionTypeId());
        if (idsAPDetail.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.no_account_for_sob_and_transaction_type);
        }
        Long accountId = null;
        Long debt = null;
        Long credit = null;

        if (idsAPDetail.getFirst().get("get_all").equals(0)) {
            accountId = Long.parseLong(String.valueOf((BigInteger) idsAPDetail.getFirst().get("id")));
        }
        if (idsAPDetail.getFirst().get("get_all").equals(1)) {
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
            if (idsAPDetail.getFirst().get("get_all").equals(0)) {
                apTransDetailDTO.setAccountId(accountId);
            }
            if (i == 0 && idsAPDetail.getFirst().get("get_all").equals(1)) {
                apTransDetailDTO.setAccountId(debt);
            }
            if (i == 1 && idsAPDetail.getFirst().get("get_all").equals(1)) {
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
        createApTransHeaderDTO.setPaymentMethod(request.getPaymentMethod());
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
            throw new BusinessException(Constants.ValidationCode.invalid_isemployee);
        }
        if (request.getVendorGroupId() == null) {
            throw new BusinessException(Constants.ValidationCode.invalid_vendor_group_id);
        }
        if (request.getDocDate() == null) {
            throw new BusinessException(Constants.ValidationCode.invalid_docdate);
        }
        if (request.getPostingDate() == null) {
            throw new BusinessException(Constants.ValidationCode.invalid_posting_date);
        }
        if (request.getPaymentMethod() == null) {
            throw new BusinessException(Constants.ValidationCode.invalid_payment_method);
        }
        if (request.getBaseAmount() == null) {
            throw new BusinessException(Constants.ValidationCode.invalid_base_amount);
        }
        if (request.getDocumentTypeId() == null) {
            throw new BusinessException(Constants.ValidationCode.invalid_document_type_id);
        }
        if (request.getTransactionTypeId() == null) {
            throw new BusinessException(Constants.ValidationCode.invalid_transaction_type_id);
        }
        if (request.getCurrency() == null || request.getCurrency().isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.invalid_currency);
        }
        if (request.getModuleId() == null) {
            throw new BusinessException(Constants.ValidationCode.invalid_module_id);
        }
        if (request.getFuncType() == null) {
            throw new BusinessException(Constants.ValidationCode.invalid_functype);
        }
    }

    public void validVendor(VendorDTO request) {
        if (request == null) {
            throw new BusinessException(Constants.ValidationCode.invalid_vendor);
        }
        if (StringUtils.isEmpty(request.getVendorCode())) {
            throw new BusinessException(Constants.ValidationCode.invalid_vendor_code);
        }
        if (StringUtils.isEmpty(request.getVendorName())) {
            throw new BusinessException(Constants.ValidationCode.invalid_vendor_name);
        }
    }

    public ApTransHeaderDTO changeStatus(Long cid, String uid, Long id, String state) {
        ApTransHeader courseHeader = repo.findByCompanyIdAndId(cid, id)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.transaction_header_not_found));
        courseHeader.setState(state);
        courseHeader.setUpdateBy(uid);
        return ApTransHeader.toDTO(repo.save(courseHeader));
    }


    // NOT_SUPPORTED: mỗi lần repo.save phải commit ngay (xem submitForApproval), không được bọc
    // trong một transaction ngoài kéo dài qua lời gọi workflow.
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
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
        return submitForApproval(cid, uid, form, state, locale);
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public List<ApTransHeader> sendRequest(Long cid, String uid, List<CreateMultiApTransHeaderWfDTO> request, String locale) {
        List<ApTransHeader> result = new ArrayList<>();
        for (CreateMultiApTransHeaderWfDTO dto : request) {
            ApTransHeader form = repo.findByCompanyIdAndId(cid, dto.getHeaderId())
                    .orElseThrow(() -> new EntityNotFoundException(ApTransHeader.class, dto.getHeaderId()));
            if (Objects.equals(dto.getState(), Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
                workflowService.cancelRequest(RequestContext.of(cid, uid), form.getId(), "ap_trans_header", form.getType());
                form.setTransStage(dto.getState());
                form.setLocale(locale);
                treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.AP.v(), form.getId(), Constants.TRANSACTION_HEADER_STATUS.reject.v());
                result.add(repo.save(form));
                continue;
            }
            result.add(submitForApproval(cid, uid, form, dto.getState(), locale));
        }
        return result;
    }

    /**
     * Gửi duyệt một chứng từ AP.
     * <p>
     * Trạng thái mới được lưu (commit) TRƯỚC khi start workflow. Với quy trình duyệt tự động, workflow gọi
     * ngược /finish-request ngay trong lúc start; nếu header chưa được lưu thì cả hai request cùng giữ một
     * version và một bên sẽ lỗi optimistic lock ("Unexpected row count" hoặc "Row was already updated").
     * Sau khi start workflow tuyệt đối không save lại header, vì finish-request có thể đã chuyển nó sang approved.     * <p>
     * Chứng từ đã approved thì bỏ qua: gửi lại sẽ start workflow lần nữa và finish-request lỗi "GL already exists".
     */
    private ApTransHeader submitForApproval(Long cid, String uid, ApTransHeader form, Integer state, String locale) {
        if (Objects.equals(form.getTransStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            log.warn("AP.sendRequest: header {} is already approved, skip starting workflow again", form.getId());
            return form;
        }
        Integer previousStage = form.getTransStage();
        form.setTransStage(state);
        ApTransHeader saved = repo.save(form);
        try {
            startProcess(cid, uid, saved, locale);
        } catch (RuntimeException e) {
            // Workflow không start được: trả header về trạng thái cũ để người dùng gửi lại được.
            repo.findByCompanyIdAndId(cid, saved.getId()).ifPresent(current -> {
                if (Objects.equals(current.getTransStage(), state)) {
                    current.setTransStage(previousStage);
                    repo.save(current);
                    if (previousStage != null) {
                        treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.AP.v(), current.getId(), previousStage);
                    }
                }
            });
            throw e;
        }
        integrateWithFm(cid, uid, saved);
        return saved;
    }

    //tích hợp với FM Service để check ngân sách và các điều kiện kiểm soát (chỉ đọc header, không sửa)
    private void integrateWithFm(Long cid, String uid, ApTransHeader form) {
        try {
            if (cid.equals(properties.getCid()) && form.getDocumentNumber() != null) {
                var listTransactionItem = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, form.getId(), Constants.ENTITY_ACTIVE);
                IntegratedTransactionRequest integratedTransactionRequest = toIntegratedTransactionRequestPending(cid, uid, form, listTransactionItem, new HashSet<>());
                BudgetTransactionResponse valid = checkValidIntegration(cid, uid, integratedTransactionRequest);
                if (valid == null || valid.getCountError() > 0) {
                    throw new BusinessException(Constants.ValidationCode.fm_data_processing_error);
                }
                shareTransactionAPI.create(RequestContext.of(cid, uid), integratedTransactionRequest);
            }
        } catch (Exception e) {
            log.error("Error integrating with FM Service: " + e.getMessage());
        }
    }

    private void startProcess(Long cid, String uid, ApTransHeader apTransHeader, String locale) {
        String entityName = Pattern.compile("(?=\\p{Upper})").splitAsStream(
                ApTransHeader.class.getSimpleName()).map(String::toLowerCase).collect(Collectors.joining("_"));
        Map<String, Object> variables = com.xdp.erp.accounting.utils.MapUtils.processMapperData(JsonObject.mapFrom(apTransHeader).getMap());
        // Đổi treasury sang waiting TRƯỚC khi start workflow: workflow duyệt tự động gọi ngược finish-request,
        // request đó chuyển treasury sang approved; đổi sau sẽ ghi đè approved thành waiting.
        treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.AP.v(), apTransHeader.getId(), Constants.TRANSACTION_HEADER_STATUS.waiting.v());
        workflowService.startRequest(RequestContext.of(cid, uid), apTransHeader.getId(), "ap_trans_header", apTransHeader.getType(), Constants.CLASS_NAME.AP.v(), variables);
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
    @Transactional // check impact requires new
    public void finishRequest(Long cid, String uid, Map<String, Object> payload, Integer state) {
        Long rootId = org.apache.commons.collections.MapUtils.getLong(payload, "rootId", 0L);
        Long processInstanceId = org.apache.commons.collections.MapUtils.getLong(payload, "processInstanceId", 0L);
        if (CompareUtil.compare(rootId, 0L) && CompareUtil.compare(processInstanceId, 0L)) {
            throw new BusinessException(Constants.ValidationCode.invalid_workflow);
        }
        // Serialize duplicate/concurrent workflow callbacks for the same AP document.
        ApTransHeader apTransHeader = repo.findByCompanyIdAndIdForUpdate(cid, rootId)
                .orElseThrow(() -> new EntityNotFoundException(GlTransHeader.class, rootId));
        boolean approving = Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.approved.v()) &&
                !Objects.equals(apTransHeader.getTransStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v());
        // Idempotent: workflow có thể gọi finish-request lặp lại cho cùng chứng từ (gửi lại, retry). Nếu GL của
        // chứng từ này đã được tạo (cùng transaction với các bút toán phụ) thì chỉ đồng bộ lại trạng thái
        // approved, không hạch toán lại và không ném lỗi "GL already exists".
        boolean glAlreadyPosted = approving
                && glTransHeaderRepo.existsByCompanyIdAndFuncIdAndStatus(cid, apTransHeader.getId(), Constants.ENTITY_ACTIVE);
        if (glAlreadyPosted) {
            log.warn("AP.finishRequest: GL already posted for header {}, only syncing approved state", apTransHeader.getId());
            apTransHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
            if (apTransHeader.getApproveBy() == null) {
                apTransHeader.setApproveBy(uid);
                apTransHeader.setApproveDate(Instant.now());
            }
        } else if (approving) {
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

                if (extendPeriod.isEmpty()) {
                    throw new BusinessException(Constants.ValidationCode.period_not_found);
                }
                if (extendPeriod.size() > 1) {
                    throw new BusinessException(Constants.ValidationCode.period_is_invalid);
                }

                if (!extendPeriod.getFirst().getIsOpen()) {
                    throw new BusinessException(Constants.ValidationCode.please_open_period);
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
                            null
                    );
                    if (coElement != null) {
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

                Integer initialCancelStatus = apTransHeader.getCancelStatus();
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
                            // Chỉ đóng khi đã cấn trừ đủ; cấn trừ một phần thì dòng gốc vẫn mở
                            clearingBalanceService.refreshArRoot(cid, uid, arTransDetails.get(), apTransHeader.getId(), null);
                        }

                        if (apTransDetails.isPresent()) {
                            // Chỉ đóng khi đã cấn trừ đủ; cấn trừ một phần thì dòng gốc vẫn mở
                            clearingBalanceService.refreshApRoot(cid, uid, apTransDetails.get(), apTransHeader.getId(), null);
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
                                    // Chứng từ thanh toán bị huỷ: tính lại số còn lại thay vì mở lại toàn bộ
                                    clearingBalanceService.refreshApRoot(cid, uid, apTransDetailsRoot.get(), null, apTransDetails.get().getApTransHeaderId());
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
                                        // Chứng từ thanh toán bị huỷ: tính lại số còn lại thay vì mở lại toàn bộ
                                        clearingBalanceService.refreshArRoot(cid, uid, arTransDetailsRoot.get(), null, arTransHeaderCancel.getId());
                                    }
                                }
                            }
                        }
                    }
                    /**
                     * End process clearing status when cancel transaction
                     **/
                }
                treasuryPaymentService.markCanceledByRootDocument(
                        cid, uid, apTransHeader.getId(), null,
                        apTransHeader.getRootDocumentNumber(), apTransHeader.getPeriodId(), initialCancelStatus);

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
                if (isRealReference(apDetails.getReferenceItemId(), apDetails.getId()) && (Objects.equals(apTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_NORMAL) || apTransHeader.getCancelStatus() == null)) {
                    var arTransDetails = arTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId());
                    var apTransDetails = apTransDetailsRepo.findByCompanyIdAndId(cid, apDetails.getReferenceItemId());

                    if (arTransDetails.isPresent()) {
                        // Bỏ chứng từ bị từ chối ra rồi tính lại: còn lần cấn trừ khác đủ tiền thì vẫn đóng
                        clearingBalanceService.refreshArRoot(cid, uid, arTransDetails.get(), null, apTransHeader.getId());
                    }

                    if (apTransDetails.isPresent()) {
                        // Bỏ chứng từ bị từ chối ra rồi tính lại: còn lần cấn trừ khác đủ tiền thì vẫn đóng
                        clearingBalanceService.refreshApRoot(cid, uid, apTransDetails.get(), null, apTransHeader.getId());
                    }
                }
                /**
                 * process clearing status when cancel transaction
                 **/
                if (Objects.equals(apTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_OPEN) && isRealReference(apDetails.getReferenceItemId(), apDetails.getId())) {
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
        headerClearingService.recalcForDocumentSafely(cid, uid, HeaderClearingService.Module.AP, apTransHeader.getId());
    }

    public CreateApTransHeaderDTO mapRequestSCMToCreateApTransHeaderDTO(Long cid, Map<String, Object> mapper) {
        CreateApTransHeaderDTO createApTransHeaderDTO = objectMapper.convertValue(mapper, CreateApTransHeaderDTO.class);
        String uid = createApTransHeaderDTO.getCreateBy() != null ? createApTransHeaderDTO.getCreateBy() : "system";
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

    /**
     * Ghi đè các trường hạch toán của request bằng giá trị đang lưu, để CoElement và các bước sau dùng đúng dữ liệu
     * đã sinh GL. Số tiền trong DTO là trị tuyệt đối (giống lúc tạo), dấu Nợ/Có nằm ở entity.
     */
    private void lockPostingFields(ApTransDetailDTO dto, ApTransDetails item) {
        dto.setAccountId(item.getAccountId());
        dto.setRecordType(item.getRecordType());
        dto.setLocalAmount(item.getLocalAmount() == null ? null : item.getLocalAmount().abs());
        dto.setBaseAmount(item.getBaseAmount() == null ? null : item.getBaseAmount().abs());
        dto.setTransferAmount(item.getTransferAmount());
        dto.setVendorId(item.getVendorId());
        dto.setCustomerId(item.getCustomerId());
        dto.setCashflowTypeId(item.getCashflowTypeId());
        dto.setTaxId(item.getTaxId());
        dto.setIsTax(item.getIsTax());
        dto.setTaxAmount(item.getTaxAmount());
        dto.setAssetId(item.getAssetId());
        dto.setPurchaseOrderId(item.getPurchaseOrderId());
        dto.setPurchaseOrderItemId(item.getPurchaseOrderItemId());
        dto.setQuantity(item.getQuantity());
        dto.setClearingStatus(item.getClearingStatus());
        dto.setBlockStatus(item.getBlockStatus());
        dto.setReferenceItemId(item.getReferenceItemId());
        dto.setDocumentNumberHeader(item.getDocumentNumberHeader());
        dto.setIsMoney(item.getIsMoney());
        dto.setIsExchangeRateDiff(item.getIsExchangeRateDiff());
        dto.setIndexItem(item.getIndexItem());
        dto.setInvoiceId(item.getInvoiceId());
        dto.setOrgCode(item.getOrgCode());
        dto.setPrintFormatNumberHeader(item.getPrintFormatNumberHeader());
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

            // Không lọc theo loại tài khoản: FE gửi segment là CoElement ACTIVE
            // (kể cả bản ghi trước đây đã bị chuyển INACTIVE do loại tài khoản).
            if (hasSegment(itemDTO)) {
                co.setStatus(Constants.ENTITY_ACTIVE);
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
        return treasuryImportService.validateImportAP(cid, uid, requests);
    }

    public List<CreateApTransHeader> importAp(Long cid, String uid, List<CreateApTransHeader> requests) {
        return treasuryImportService.importAp(cid, uid, requests);
    }

    /**
     * fiscalYearId có thể không được truyền (FE chỉ gửi periodId, hoặc periodId đổi mà
     * fiscalYearId cũ không theo kịp) — derive lại từ periodId trước khi lưu.
     * Best-effort: nếu không tra được period/fiscalYear thì giữ nguyên giá trị hiện có, không throw.
     */
    private void syncFiscalYearId(Long cid, String uid, ApTransHeader apTransHeader) {
        if (apTransHeader.getPeriodId() == null) {
            return;
        }
        var period = erpMdModuleService.getPeriod(cid, uid, apTransHeader.getPeriodId());
        if (period != null && period.getFiscalYearId() != null) {
            apTransHeader.setFiscalYearId(period.getFiscalYearId());
        }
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
        return treasuryImportService.createApByImport(cid, uid, request, postFm, periodFiscalYearMap);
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
