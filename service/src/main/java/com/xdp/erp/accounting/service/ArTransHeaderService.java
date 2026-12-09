package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ClearingPaymentRefDTO;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.xdp.erp.accounting.config.FmServiceProperties;
import com.xdp.erp.accounting.config.MoonStoneProperties;
import com.xdp.erp.accounting.dto.*;
import com.xdp.erp.accounting.dto.trialBalance.ApSignedAmountDTO;
import com.xdp.erp.accounting.dto.trialBalance.OffSettingItemReportAr;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.new_feature.dto.TreasuryDetailsDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryHeaderDTO;
import com.xdp.erp.accounting.new_feature.model.TreasuryHeader;
import com.xdp.erp.accounting.new_feature.service.TreasuryImportService;
import com.xdp.erp.accounting.new_feature.service.TreasuryPaymentService;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.repo.custom.RunningImportRepo;
import com.xdp.erp.accounting.request.ArTransHeaderFilterReq;
import com.xdp.erp.accounting.request.CancelMultiTransHeaderRequest;
import com.xdp.erp.accounting.request.CreateArTransHeader;
import com.xdp.erp.accounting.request.CreateArTransHeaderDTO;
import com.xdp.erp.accounting.request.importExel.ArTransImport;
import com.xdp.erp.accounting.request.importExel.ImportModelResponse;
import com.xdp.erp.accounting.request.oldMd.ApproveRequest;
import com.xdp.erp.accounting.service.print.VoucherAttachmentBuilder;
import com.xdp.erp.accounting.share.dto.*;
import com.xdp.erp.accounting.utils.*;
import com.xdp.fm.sdk.api.ShareTransactionAPI;
import com.xdp.fm.sdk.dto.BudgetTransactionDTO;
import com.xdp.fm.sdk.payload.request.IntegratedTransactionRequest;
import com.xdp.fm.sdk.payload.response.BudgetTransactionResponse;
import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.service.EventPublish;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.CompareUtil;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.md.sdk.dto.UnitDTO;
import com.xdp.md.sdk.dto.erp.*;
import com.xdp.workflow.sdk.service.WorkflowService;
import io.vertx.core.json.JsonObject;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;


@Service
@Transactional
@AllArgsConstructor
@Slf4j
public class ArTransHeaderService {
    private final ArTransHeaderRepo repo;

    private final ArTransDetailsRepo arTransDetailsRepo;
    private final ClearingBalanceService clearingBalanceService;
    // Công nợ theo hoá đơn (cấp header) - xem docs/thanh-toan-theo-hoa-don.md
    private final HeaderClearingService headerClearingService;

    private final ApTransHeaderRepo apTransHeaderRepo;

    private final ApTransDetailsRepo apTransDetailsRepo;

    private final ErpMdModuleService erpMdModuleService;
    private final VoucherAttachmentBuilder voucherAttachmentBuilder;

    private final CoElementRepo coElementRepo;

    private final InvoiceService invoiceService;

    private final InvoiceRepo invoiceRepo;

    private final GlTransHeaderService glTransHeaderService;

    private final AccountHistoryService accountHistoryService;

    private final AccountCustomerHistoryService accountCustomerHistoryService;

    private final AccountVendorHistoryService accountVendorHistoryService;

    private final PartnerCurrencyHistoryService partnerCurrencyHistoryService;

    private final AccountCustomerHistoryRepo accountCustomerHistoryRepo;

    private final GlTransHeaderRepo glTransHeaderRepo;

    private final GlTransDetailsRepo glTransDetailsRepo;

    private final OffsettingHeaderRepo offsettingHeaderRepo;

    private final OffsettingItemRepo offsettingItemRepo;
    private final com.xdp.erp.accounting.new_feature.client.ScmInvoiceShareService scmInvoiceShareService;

    private final ObjectMapper objectMapper;


    private final ShareTransactionAPI shareTransactionAPI;
    private final static String SOURCE = "erp-accounting-service-v2";
    private final static String TYPE = "ERP-AR";
    private final FmServiceProperties properties;
    private final MoonStoneProperties moonStoneProperties;

    private final WorkflowService workflowService;
    private final CoElementDetailRepo coElementDetailRepo;
    private final RunningImportRepo runningImportRepo;
    private SupportService supportService;
    private final ApplicationContext applicationContext;
    private final AccountHistoryLockService accountHistoryLockService;
    private final TreasuryPaymentService treasuryPaymentService;

    @Autowired
    EventPublish eventPublish;
    @Autowired
    private TreasuryImportService treasuryImportService;

    /**
     * create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/

    public ArTransHeaderDTO createSingleArTransHeader(Long cid, String uid, ArTransHeaderDTO request, SalePersonDTO salePersonDTO) {
        ArTransHeader obj = ArTransHeader.of(cid, uid, request);
        if (!uid.equals("system")) {
            salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);
            obj.setSalePersonId(salePersonDTO.getId());
            obj.setOrganizationId(salePersonDTO.getOrganizationId());
        } else {
            obj.setSalePersonId(1L);
        }
        if (request.getTransStage() == null) {
            request.setTransStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        }
        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj.setType(Constants.CLASS_NAME.AR.v());
        obj = repo.save(obj);
        if (request.getDocumentNumber() == null || request.getDocumentNumber().isEmpty()) {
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

    public Page<Map<String, Object>> search(Long cid, String uid, String search, String transactionTypeIds, String fromCurrencyIds, String transactionStages, Instant fromDate, Instant toDate, Pageable pageable) {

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

        var result = repo.search(cid, StringUtils.lowerCase(search), transactionTypeIdsToQuery, fromCurrencyIdsToQuery, transactionStagesToQuery, fromDate, toDate, pageable);
        return result;
    }

    private boolean hasSegment(ArTransDetailsDTO item) {
        return item.getSegments() != null && !item.getSegments().isEmpty();
    }

    public List<ArTransHeaderDTO> getListApproveCustomerInvoiceByCustomerIdsAndDateRange(Long cid, String uid, ArTransHeaderFilterReq request) {
        List<ArTransHeaderDTO> result = new ArrayList<>();
        List<Long> customerIds = request.getCustomerIds().isEmpty() ? null : request.getCustomerIds();
        List<ArTransHeader> arTransHeaders = repo.listApproveByCustomerIdsAndDateRange(cid, customerIds, request.getFromDate(), request.getToDate());
        if (arTransHeaders.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.ar_trans_headers_not_found);
        }
        List<Long> arTransHeaderIds = arTransHeaders.stream().map(ArTransHeader::getId).collect(Collectors.toList());
        List<ArTransDetails> arTransDetails = new ArrayList<>();
        arTransDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdInAndStatus(cid, arTransHeaderIds, Constants.ENTITY_ACTIVE);
        if (!arTransDetails.isEmpty()) {
            for (ArTransHeader arTransHeader : arTransHeaders) {
                ArTransHeaderDTO arTransHeaderDTO = arTransHeader.toDTO();
                List<ArTransDetailsDTO> arTransDetailsDTO = MapperUtils.map(arTransDetails.stream().filter(arTransDetail -> arTransDetail.getArTransHeaderId().equals(arTransHeader.getId())).collect(Collectors.toList()), ArTransDetailsDTO.class);
                arTransHeaderDTO.setArTransDetails(arTransDetailsDTO);
                result.add(arTransHeaderDTO);
            }
        }


        return result;
    }


    /**
     * update Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/


    /**
     * Công nợ theo hoá đơn (docs/thanh-toan-theo-hoa-don.md): hoá đơn chỉ 1 TK công nợ; dòng thu tiền / cấn trừ không
     * được trả hoá đơn đang bị chứng từ khác giữ và không vượt số còn lại của hoá đơn. Chứng từ huỷ không kiểm tra
     * thanh toán (nó tham chiếu dòng của chứng từ gốc đã đóng).
     */
    private void validateHeaderClearing(Long cid, String uid, Long currentHeaderId, CreateArTransHeaderDTO request) {
        if (request.getItems() == null || request.getItems().isEmpty()) {
            return;
        }
        headerClearingService.validateSinglePayableAccount(cid, uid, HeaderClearingService.Module.AR, request.getArDocType(),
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

    public ArTransHeaderDTO update(Long cid, String uid, Long id, CreateArTransHeaderDTO request) {
        erpMdModuleService.validateLeafAccounts(cid, uid, request.getItems().stream()
                .map(ArTransDetailsDTO::getAccountId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));
        ArTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        var listItem = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdOrderByDescriptionAscRecordTypeAsc(cid, obj.getId());
        // Hoá đơn đang được chứng từ này tham chiếu TRƯỚC khi sửa (dòng cũ có thể bị bỏ) - để tính lại công nợ header
        var clearingBefore = headerClearingService.collectAffected(cid, HeaderClearingService.Module.AR, obj.getId());
        if (!Objects.equals(obj.getTransStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            validateHeaderClearing(cid, uid, obj.getId(), request);
        }

        /**
         * update description in ApTransHeader
         **/
        ApTransHeader apTransHeader = apTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodIdAndStatus(cid, request.getDocumentNumber(), request.getPeriodId(), Constants.ENTITY_ACTIVE).orElse(new ApTransHeader());
        if (!apTransHeader.isNew()) {
            apTransHeader.setDescription(request.getDescription());
            apTransHeader.setUpdateBy(uid);
            apTransHeaderRepo.save(apTransHeader);
        }

        /**
         * update description in ArTransHeaderOther
         **/
        ArTransHeader arTransHeaderOther = repo.findByCompanyIdAndDocumentNumberAndPeriodIdAndIdIsNotAndStatus(cid, request.getDocumentNumber(), request.getPeriodId(), id, Constants.ENTITY_ACTIVE).orElse(new ArTransHeader());
        if (!arTransHeaderOther.isNew()) {
            arTransHeaderOther.setDescription(request.getDescription());
            arTransHeaderOther.setUpdateBy(uid);
            repo.save(arTransHeaderOther);
        }

        /**
         * update description in GlTransHeader
         **/
        // GL sinh từ AR lúc duyệt dùng cùng số chứng từ + kỳ của chính AR — lấy từ bản ghi đã lưu, không
        // phụ thuộc request (request thiếu periodId sẽ truy vấn period_id IS NULL và không tìm thấy GL).

        GlTransHeader glTransHeader = glTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodIdAndStatus(cid, obj.getDocumentNumber(), obj.getPeriodId(), Constants.ENTITY_ACTIVE).orElse(new GlTransHeader());

        if (!glTransHeader.isNew()) {
            glTransHeader.setDescription(request.getDescription());
            glTransHeader.setUpdateBy(uid);
            glTransHeaderRepo.save(glTransHeader);
        }


        // Chứng từ đã gửi duyệt/đã duyệt không cho sửa số tiền (xem nhánh waiting/approved bên dưới) -> bỏ qua kiểm tra Nợ = Có
        boolean isPostedDoc = obj.getTransStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v())
                || obj.getTransStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v());
        if (!isPostedDoc) {
            BigDecimal debit = BigDecimal.ZERO;
            BigDecimal credit = BigDecimal.ZERO;
            for (ArTransDetailsDTO arItem : request.getItems()) {
                BigDecimal amount = Optional.ofNullable(arItem.getLocalAmount())
                        .orElse(BigDecimal.ZERO)
                        .abs();
                //validate credit - debit = 0
                if (arItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    if (arItem.getLocalAmount() != null) {
                        debit = debit.add(amount);
                    }
                } else {
                    if (arItem.getLocalAmount() != null) {
                        credit = credit.add(amount);
                    }
                }
            }
            debit = debit.setScale(0, RoundingMode.HALF_UP);
            credit = credit.setScale(0, RoundingMode.HALF_UP);
            if (debit.compareTo(BigDecimal.ZERO) == 0 || credit.compareTo(BigDecimal.ZERO) == 0) {
                throw new BusinessException(Constants.ValidationCode.debit_or_credit_is_zero);
            }
            if (debit.subtract(credit).compareTo(BigDecimal.ZERO) != 0) {
                throw new BusinessException(Constants.ValidationCode.debit_and_credit_not_equal);
            }
        }

        List<ArTransDetailsDTO> currentItems = new ArrayList<>();

        if (obj.getTransStage().equals(Constants.TRANSACTION_HEADER_STATUS.draft.v())) {

            request.setDocumentNumber(obj.getDocumentNumber());

            Long oldHeaderCustomerId = obj.getCustomerId();
            MapperUtils.copyWithoutAudit(request, obj);
            syncFiscalYearId(cid, uid, obj);
            Long headerCustomerId = obj.getCustomerId() != null ? obj.getCustomerId() : oldHeaderCustomerId;

            //inactive items
            var inactiveIds = new ArrayList<Long>();
            for (var item : request.getItems()) {
                if (item.getId() != null) {
                    inactiveIds.add(item.getId());
                }
            }
            var listInactiveItems = arTransDetailsRepo.getInactiveArdetails(cid, obj.getId(), inactiveIds);
            for (var item : listInactiveItems) {
                item.setStatus(Constants.ENTITY_INACTIVE);
                item.setUpdateBy(uid);
                arTransDetailsRepo.save(item);
            }
            for (var itemDTO : request.getItems()) {
                var existItems = arTransDetailsRepo.findByCompanyIdAndId(cid, itemDTO.getId()).orElse(new ArTransDetails());
                // FE có thể không truyền customerId ở dòng: dòng đang giữ khách hàng riêng (khác header cũ) thì giữ nguyên,
                // còn lại (dòng mới, hoặc trước đó được điền theo header) thì lấy theo dòng tham chiếu / header mới.
                if (Objects.isNull(itemDTO.getCustomerId())) {
                    Long existCustomerId = existItems.getCustomerId();
                    Long referenceItemId = itemDTO.getReferenceItemId() != null ? itemDTO.getReferenceItemId() : existItems.getReferenceItemId();
                    itemDTO.setCustomerId(existCustomerId != null && !existCustomerId.equals(oldHeaderCustomerId)
                            ? existCustomerId
                            : resolveDetailCustomerId(cid, referenceItemId, existItems.getId(), headerCustomerId));
                }
                if (existItems.isNew()) {
                    // clearingStatus/blockStatus có thể không được FE truyền — mặc định 1 (open) khi thiếu.
                    if (Objects.isNull(itemDTO.getClearingStatus())) {
                        itemDTO.setClearingStatus(Constants.CONTRA_STATUS_OPEN);
                    }
                    if (Objects.isNull(itemDTO.getBlockStatus())) {
                        itemDTO.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                    }
                    ArTransDetails item = ArTransDetails.of(cid, uid, itemDTO);
                    item.setArTransHeaderId(obj.getId());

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

                    CoElementDTO coElementDTO = CoElement.toDTOFromArDetailsDTO(cid, uid, itemDTO);
                    CoElement coElement = CoElement.of(cid, uid, coElementDTO);

                    coElement.setCompanyId(cid);
                    coElement.setCreateBy(uid);
                    coElement.setUpdateBy(uid);
                    coElement.setStatus(Constants.ENTITY_ACTIVE);

                    item.setLocalAmount(item.getLocalAmount().setScale(0, RoundingMode.HALF_UP));
                    item = arTransDetailsRepo.save(item);
                    itemDTO.setId(item.getId());
                    if (hasSegment(itemDTO)) {
                        coElement.setTransactionItemId(item.getId());
                    }
                } else {
                    ArTransDetails item = ArTransDetails.of(cid, uid, itemDTO);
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
                    existItems.setLocalAmount(existItems.getLocalAmount().setScale(0, RoundingMode.HALF_UP));
                    existItems = arTransDetailsRepo.save(existItems);
                }
                currentItems.add(itemDTO);
            }
            updateCoElement(cid, uid, currentItems, listItem);
        } else if (obj.getTransStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v()) || obj.getTransStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {

            obj.setReferenceDocument(request.getReferenceDocument());
            obj.setDescription(request.getDescription());

            List<GlTransDetails> glDetailsOfDoc = glTransHeader.isNew()
                    ? List.of()
                    : glTransDetailsRepo.findByCompanyIdAndGlTransHeaderIdAndStatus(cid, glTransHeader.getId(), Constants.ENTITY_ACTIVE);
            Set<Long> usedGlDetailIds = new HashSet<>();

            for (var itemDTO : request.getItems()) {
                for (var item : listItem) {
                    if (item.getId().equals(itemDTO.getId())) {

                        // Chứng từ đã gửi duyệt/đã duyệt đã sinh GL + công nợ: chỉ cho sửa diễn giải, hạn thanh toán
                        // và segment; các trường hạch toán giữ nguyên theo DB để AR không lệch với GL.
                        lockPostingFields(itemDTO, item);
                        if (Objects.isNull(itemDTO.getCustomerId())) {
                            itemDTO.setCustomerId(resolveDetailCustomerId(cid, item.getReferenceItemId(), item.getId(), obj.getCustomerId()));
                        }
                        item.setDescription(itemDTO.getDescription());
                        if (itemDTO.getDueDate() != null) {
                            item.setDueDate(itemDTO.getDueDate());
                        }
                        item.setUpdateBy(uid);
                        item = arTransDetailsRepo.save(item);
                        currentItems.add(itemDTO);

                        CoElementDTO glCoElementDTO = CoElement.toDTOFromArDetailsDTO(cid, uid, itemDTO);
                        List<GlTransDetailsSegmentDTO> glSegments = itemDTO.getSegments();

                        /**
                         * Update GlItem description + segment
                         */
                        GlTransDetails glTransDetails = glTransHeaderService.findGlDetailBySourceItem(cid, glDetailsOfDoc, usedGlDetailIds,
                                item.getId(), item.getReferenceItemId(), item.getAccountId(), item.getRecordType());
                        if (glTransDetails != null) {
                            glTransDetails.setDescription(item.getDescription());
                            glTransDetails.setUpdateBy(uid);
                            glTransDetailsRepo.save(glTransDetails);
                            glTransHeaderService.syncCoElementSegmentToGl(cid, uid, glTransDetails.getId(), glTransDetails.getGlTransHeaderId(), glCoElementDTO, glSegments);
                        }

                        /**
                         * Update ApItem description + segment
                         */
                        ApTransDetails apTransDetails = apTransDetailsRepo.findByCompanyIdAndApTransHeaderIdAndIndexItemAndStatus(cid, apTransHeader.getId(), item.getIndexItem(), Constants.ENTITY_ACTIVE).orElse(null);
                        if (apTransDetails != null) {
                            apTransDetails.setDescription(item.getDescription());
                            apTransDetails.setUpdateBy(uid);
                            apTransDetailsRepo.save(apTransDetails);

                            /**
                             * Update GlItem description + segment
                             */
                            glTransDetails = glTransHeaderService.findGlDetailBySourceItem(cid, glDetailsOfDoc, usedGlDetailIds,
                                    apTransDetails.getId(), apTransDetails.getReferenceItemId(), apTransDetails.getAccountId(), apTransDetails.getRecordType());
                            if (glTransDetails != null) {
                                glTransDetails.setDescription(item.getDescription());
                                glTransDetails.setUpdateBy(uid);
                                glTransDetailsRepo.save(glTransDetails);
                                glTransHeaderService.syncCoElementSegmentToGl(cid, uid, glTransDetails.getId(), glTransDetails.getGlTransHeaderId(), glCoElementDTO, glSegments);
                            }
                        }

                        /**
                         * Update ArItemOther description + segment
                         */
                        ArTransDetails arTransDetailsOther = arTransDetailsRepo.findByCompanyIdAndArTransHeaderIdAndIndexItemAndStatus(cid, arTransHeaderOther.getId(), item.getIndexItem(), Constants.ENTITY_ACTIVE).orElse(null);
                        if (arTransDetailsOther != null) {
                            arTransDetailsOther.setDescription(item.getDescription());
                            arTransDetailsOther.setUpdateBy(uid);
                            arTransDetailsRepo.save(arTransDetailsOther);

                            /**
                             * Update GlItem description + segment
                             */
                            glTransDetails = glTransHeaderService.findGlDetailBySourceItem(cid, glDetailsOfDoc, usedGlDetailIds,
                                    arTransDetailsOther.getId(), arTransDetailsOther.getReferenceItemId(), arTransDetailsOther.getAccountId(), arTransDetailsOther.getRecordType());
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
            invoice.setPartnerIssueId(request.getPartnerIssueId());
            invoice.setInvoiceSign(request.getInvoiceSign());
            invoice.setInvoiceDate(request.getInvoiceDate());
            invoice.setUrl((request.getUrl()));
            invoice.setUpdateBy(uid);
            invoiceRepo.save(invoice);
        } else {
            invoice.setInvoiceFormat(request.getInvoiceFormat());
            invoice.setInvoiceNumber(request.getInvoiceNo());
            invoice.setPartnerIssueId(request.getPartnerIssueId());
            invoice.setInvoiceSign(request.getInvoiceSign());
            invoice.setUrl((request.getUrl()));
            invoice.setTransHeaderId(request.getId());
            invoice.setCompanyId(cid);
            invoice.setCreateBy(uid);
            invoice.setStatus(Constants.ENTITY_ACTIVE);
            invoiceRepo.save(invoice);
        }

        obj.setCompanyId(cid);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj = repo.save(obj);

//        if (obj.getArDocType() != null && obj.getArDocType() == 5 && cid.equals(properties.getCid())) {
//            Set<Long> requestIdSet = request.getItems().parallelStream().filter(x -> x.getId() != null).map(x -> x.getId()).collect(Collectors.toSet());
//            Set<String> deleteIds = listItem.parallelStream().map(x -> x.getId()).filter(Objects::nonNull).filter(existId -> !requestIdSet.contains(existId)).map(x -> x.toString()).collect(Collectors.toSet());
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
//
//        }

        headerClearingService.recalcForDocumentSafely(cid, uid, HeaderClearingService.Module.AR, obj.getId(), clearingBefore);
        return obj.toDTO();
    }

    /**
     * delete Account
     * cid : id of company update
     * uid: id of user update
     * id: id of record
     **/

    @Transactional
    public ArTransHeaderDTO markDelete(Long cid, String uid, Long id) {
        ArTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));

        // Chứng từ bị xóa có thể đã từng khóa (BLOCK_STATUS_CLOSE) dòng AR/AP mà nó tham chiếu tới
        // (referenceItemId) khi được duyệt trước đó. Xóa mà không mở lại sẽ làm dòng đó kẹt CLOSE
        // vĩnh viễn dù chứng từ khóa nó không còn tồn tại - nhất quán với logic reopen ở nhánh reject
        // của changeStage().
        var listArDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatus(cid, obj.getId(), Constants.ENTITY_ACTIVE);
        for (var arDetails : listArDetails) {
            if (isRealReference(arDetails.getReferenceItemId(), arDetails.getId())) {
                var arTransDetailsRef = arTransDetailsRepo.findByCompanyIdAndId(cid, arDetails.getReferenceItemId());
                if (arTransDetailsRef.isPresent()) {
                    arTransDetailsRef.get().setClearingStatus(Constants.CONTRA_STATUS_OPEN);
                    arTransDetailsRef.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                    arTransDetailsRef.get().setUpdateBy(uid);
                    arTransDetailsRepo.save(arTransDetailsRef.get());
                }

                var apTransDetailsRef = apTransDetailsRepo.findByCompanyIdAndId(cid, arDetails.getReferenceItemId());
                if (apTransDetailsRef.isPresent()) {
                    apTransDetailsRef.get().setClearingStatus(Constants.CONTRA_STATUS_OPEN);
                    apTransDetailsRef.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                    apTransDetailsRef.get().setUpdateBy(uid);
                    apTransDetailsRepo.save(apTransDetailsRef.get());
                }
            }
            arDetails.setStatus(Constants.ENTITY_INACTIVE);
            arDetails.setUpdateBy(uid);
            arTransDetailsRepo.save(arDetails);
        }

        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        try {
            if (obj.getArDocType() != null && obj.getArDocType() == 5 && cid.equals(properties.getCid())) {
                shareTransactionAPI.deleteBy(RequestContext.of(cid, uid), SOURCE, obj.getPrintFormatNumber());
            }
        } catch (Exception e) {
            log.error("Error sync cancel fm {} ", e.getMessage());
        }

        headerClearingService.recalcForDocumentSafely(cid, uid, HeaderClearingService.Module.AR, obj.getId());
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
    public ArTransHeaderDTO findByCompanyIdAndId(Long cid, String uid, Long id)
            throws ParseException {
        ArTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElse(new ArTransHeader());
        ArTransHeaderDTO result = obj.toDTO();
        Map<String, Object> workflowConfig = new HashMap<>();
        workflowConfig.put("refType", Constants.CLASS_NAME.AR.v());
        workflowConfig.put("refApp", Constants.APP_NAME);
        workflowConfig.put("refEntity", "ar_trans_header");
        workflowConfig.put("refId", id);
        result.setWorkflowConfig(workflowConfig);
        return result;
    }

    @Transactional
    public List<Map<String, Object>> list(Long cid, String uid, Long customerId) throws ParseException {

        List<Map<String, Object>> result = repo.list(cid, customerId);
        return result;
    }

    // api dùng cho tích hợp POS
    @Transactional
    public ArTransHeaderShareDto createByDo(Long cid, String uid, ArTransHeaderShareDto request) {
        ArTransHeader arTransHeader = repo.findByCompanyIdAndReferenceDocumentAndBillId(cid, request.getReferenceDocument(), request.getBillId());
        if (arTransHeader != null) {
            throw new BusinessException(errorMessage("bill-id-already-exists", request.getBillId(), request.getReferenceDocument()));
        }

        List<Long> accountIds = request.getDetails().stream().map(ArTransDetailShareDto::getAccountId).filter(Objects::nonNull)  // Skip null values
                .collect(Collectors.toList());
        List<Long> longList = repo.checkCreateAPByAccountId(accountIds);
        if (longList == null || longList.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.a_transaction_must_include_at_least_one_customer_account_object);
        }
        validateTransactionRequestV2(cid, uid, request);

        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);
        if (salePersonDTO.getCompanyCodeStatus().equals(Constants.ENTITY_INACTIVE)) {
            throw new BusinessException(Constants.ValidationCode.company_code_is_inactive);
        }


        ArTransHeaderDTO arTransHeaderDTO = MapperUtils.copy(request, new ArTransHeaderDTO());
        arTransHeaderDTO.setCreateBy(uid);
        arTransHeaderDTO.setCompanyId(cid);
        ArTransHeader obj = MapperUtils.copy(request, new ArTransHeader());
        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        if (request.getTransStage() == null) {
            request.setTransStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        }

        obj.setOrganizationId(salePersonDTO.getOrganizationId());
        obj.setSalePersonId(salePersonDTO.getId());
        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj = repo.save(obj);


        //var invoiceFormatLog = createInvoiceFormatService.create(cid, uid, obj.getId(), documentTypeDTO.getInvoiceFormatId());
        //obj.setDocumentNumber(invoiceFormatLog.getNumberRange());
        String documentNumber = generateCode(cid, uid, obj.getPostingDate());
        obj.setDocumentNumber(documentNumber);

        /*
        DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, request.getDocumentTypeId());
        // create printFormatLog
        PrintFormatLogDTO printFormatLogDTO = new PrintFormatLogDTO();
        printFormatLogDTO.setHeaderTransId(obj.getId());
        printFormatLogDTO.setPrintFormatId(documentTypeDTO.getPrintFormatId());
        printFormatLogDTO.setPostingDate(request.getPostingDate());
        var printFormatLog = erpMdModuleService.createPrintFormatLog(cid, uid, printFormatLogDTO);
        obj.setPrintFormatNumber(printFormatLog.getFormat());
         */

        obj.setTransStage(1);

        obj = repo.save(obj);
        InvoiceDTO resultInvoice = new InvoiceDTO();
        if (request.getCreateInvoice() != null && request.getCreateInvoice()) {
            var invoiceDTO = new InvoiceDTO();
            invoiceDTO.setCompanyId(cid);
            invoiceDTO.setCreateBy(uid);
            invoiceDTO.setTransHeaderId(obj.getId());
            invoiceDTO.setInvoiceFormat(request.getInvoiceFormat());
            invoiceDTO.setInvoiceNumber(request.getInvoiceNo());
            invoiceDTO.setPartnerIssueId(request.getPartnerIssueId());
            invoiceDTO.setInvoiceSign(request.getInvoiceSign());
            invoiceDTO.setUrl(request.getUrl());
            invoiceDTO.setInvoiceDate(request.getInvoiceDate());
            invoiceDTO.setTaxType(Constants.TAX_TYPE.output.v());
            invoiceDTO.setPostingDate(request.getPostingDate());
            invoiceDTO.setSrcApp(Constants.MODULE_ID.AR.v());
            resultInvoice = invoiceService.create(cid, uid, invoiceDTO);
        }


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

        for (var item : request.getDetails()) {
            ArTransDetails transDetail = MapperUtils.copy(item, new ArTransDetails());
            transDetail.setArTransHeaderId(obj.getId());
            if (transDetail.getCustomerId() == null) {
                transDetail.setCustomerId(resolveDetailCustomerId(cid, transDetail.getReferenceItemId(), null, obj.getCustomerId()));
            }
            if (item.getInvoiceId() == null && !request.getArDocType().equals(Constants.AP_DOC_TYPE.outGoingPayment.v()) && !request.getArDocType().equals(Constants.AP_DOC_TYPE.downPayment.v()))
                transDetail.setInvoiceId(resultInvoice.getId());
            transDetail.setCompanyId(cid);
            transDetail.setCreateBy(uid);
            transDetail = arTransDetailsRepo.save(transDetail);
            transDetail.setReferenceItemId(transDetail.getId());
            transDetail = arTransDetailsRepo.save(transDetail);
            if (item.getReferenceItemId() == null) {
                item.setReferenceItemId(transDetail.getId());
            }

            // tạo vùng quan trị
            if (!ObjectUtils.isEmpty(item.getSegments())) {
                CoElement coElement = new CoElement();
                coElement.setTransactionHeaderId(obj.getId());
                coElement.setTransactionItemId(transDetail.getId());
                coElement.setAccountId(item.getProfitAccountId());
                coElement.setDescription(transDetail.getDescription());
                coElement.setLocalAmount(transDetail.getLocalAmount());
                coElement.setOriginalAmount(transDetail.getBaseAmount());
                coElement.setRecordType(item.getRecordType());
                coElement.setSegment01(item.getProfitCenter());

                coElement.setCompanyId(cid);
                coElement.setCreateBy(uid);
                coElement.setUpdateBy(uid);
                coElement.setStatus(Constants.ENTITY_ACTIVE);
                coElementRepo.save(coElement);
                List<GlTransDetailsSegmentDTO> segments = item.getSegments();
                if (segments != null && !segments.isEmpty()) {
                    for (GlTransDetailsSegmentDTO segment : segments) {
                        glTransHeaderService.createCoElementDetail(cid, uid, segment, coElement);
                    }
                }
            }
        }
        return MapperUtils.map(obj, ArTransHeaderShareDto.class);
    }

    @Transactional
    public ArTransHeaderDTO create(Long cid, String uid, CreateArTransHeaderDTO request) {
        Integer cancelStatus = request.getCancelStatus();
        if (cancelStatus != null && cancelStatus == 1) {
            request.setProcessInstanceName(null);
            // request.setRootDocumentNumber(null);
        }
        List<Long> accountIds = request.getItems().stream().map(ArTransDetailsDTO::getAccountId).collect(Collectors.toList());
        List<Long> longList = repo.checkCreateAPByAccountId(accountIds);
        if (longList == null || longList.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.a_transaction_must_include_at_least_one_customer_account_object);
        }
        validateTransactionRequest(cid, uid, request);
        validateHeaderClearing(cid, uid, null, request);
        ArTransHeaderDTO arTransHeaderDTO = ArTransHeader.toDTOFromArTransHeader(cid, uid, request);
        var result = createSingleArTransHeader(cid, uid, arTransHeaderDTO, null);
        result.setPrintFormatNumber(result.getPrintFormatNumber());
        var invoiceDTO = new InvoiceDTO();
        invoiceDTO.setTransHeaderId(result.getId());
        invoiceDTO.setInvoiceFormat(request.getInvoiceFormat());
        invoiceDTO.setInvoiceNumber(request.getInvoiceNo());
        invoiceDTO.setPartnerIssueId(request.getPartnerIssueId());
        invoiceDTO.setInvoiceSign(request.getInvoiceSign());
        invoiceDTO.setUrl(request.getUrl());
        invoiceDTO.setInvoiceDate(request.getInvoiceDate());
        invoiceDTO.setTaxType(Constants.TAX_TYPE.output.v());
        invoiceDTO.setPostingDate(request.getPostingDate());
        invoiceDTO.setSrcApp(Constants.MODULE_ID.AR.v());
        var resultInvoice = invoiceService.create(cid, uid, invoiceDTO);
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
            item.setArTransHeaderId(result.getId());
            if (item.getInvoiceId() == null && !request.getArDocType().equals(Constants.AP_DOC_TYPE.outGoingPayment.v()) && !request.getArDocType().equals(Constants.AP_DOC_TYPE.downPayment.v()))
                item.setInvoiceId(resultInvoice.getId());
//            if (item.getReferenceItemId() == null) {
//                item.setReferenceItemId(result.getId());
//            }
            // clearingStatus/blockStatus có thể không được FE truyền — mặc định 1 (open) khi thiếu.
            if (Objects.isNull(item.getClearingStatus())) {
                item.setClearingStatus(Constants.CONTRA_STATUS_OPEN);
            }
            if (Objects.isNull(item.getBlockStatus())) {
                item.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
            }
            ArTransDetails transDetail = ArTransDetails.of(cid, uid, item);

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

            if (request.getArDocType() == Constants.AR_DOC_TYPE.customerInvoice.v()) {
                transDetail.setDueDate(request.getDueDate());
            }
            transDetail.setCustomerId(item.getCustomerId() != null
                    ? item.getCustomerId()
                    : resolveDetailCustomerId(cid, item.getReferenceItemId(), null, request.getCustomerId()));
            transDetail.setCompanyId(cid);
            transDetail.setCreateBy(uid);
            transDetail.setUpdateBy(uid);
            transDetail.setStatus(Constants.ENTITY_ACTIVE);

            CoElementDTO coElementDTO = CoElement.toDTOFromArDetailsDTO(cid, uid, item);
            CoElement coElement = CoElement.of(cid, uid, coElementDTO);

            coElement.setCompanyId(cid);
            coElement.setCreateBy(uid);
            coElement.setUpdateBy(uid);
            coElement.setStatus(Constants.ENTITY_ACTIVE);


            if (transDetail.getLocalAmount() != null) {
                if (transDetail.getLocalAmount().compareTo(BigDecimal.ZERO) != 0 || request.getArDocType() == Constants.AR_DOC_TYPE.postWithClearing.v()) {
                    if ((transDetail.getLocalAmount().compareTo(BigDecimal.ZERO) > 0) && transDetail.getRecordType() == Constants.TRANSACTION_RECORD_TYPE_CREDIT) {
//                        transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                    if (transDetail.getBaseAmount() != null && (transDetail.getBaseAmount().compareTo(BigDecimal.ZERO) > 0) && transDetail.getRecordType() == Constants.TRANSACTION_RECORD_TYPE_CREDIT) {
//                        transDetail.setBaseAmount(transDetail.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                    //round local amount to 0 decimal place
                    transDetail.setLocalAmount(transDetail.getLocalAmount().setScale(0, RoundingMode.HALF_UP));
                    transDetail = arTransDetailsRepo.save(transDetail);
                    if (transDetail.getReferenceItemId() == null) {
                        transDetail.setReferenceItemId(transDetail.getId());
                    }
                    transDetail = arTransDetailsRepo.save(transDetail);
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

        headerClearingService.recalcForDocumentSafely(cid, uid, HeaderClearingService.Module.AR, result.getId());
        return result;
    }

    public BudgetTransactionResponse checkValidIntegration(Long cid, String uid, IntegratedTransactionRequest integratedTransactionRequest) {
        return shareTransactionAPI.checkData(RequestContext.of(cid, uid), integratedTransactionRequest);
    }

    public BudgetTransactionResponse checkIntegration(Long cid, String uid, CreateArTransHeaderDTO payload) {
        if (!cid.equals(properties.getCid())) {
            return new BudgetTransactionResponse();
        }
        IntegratedTransactionRequest integratedTransactionRequest = toIntegratedTransactionRequest(cid, uid, payload, new HashSet<>());
        return shareTransactionAPI.checkData(RequestContext.of(cid, uid), integratedTransactionRequest);
    }

    public BudgetTransactionResponse checkFm(Long cid, String uid, Long arTransHeaderId) {
        try {
            ArTransHeader arTransHeader = repo.findByCompanyIdAndId(cid, arTransHeaderId)
                    .orElseThrow(() -> new EntityNotFoundException("ARTransHeader not found with id: " + arTransHeaderId));
            var listTransactionItem = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, arTransHeaderId, Constants.ENTITY_ACTIVE);
            IntegratedTransactionRequest integratedTransactionRequest = toIntegratedTransactionRequestPending(cid, uid, arTransHeader, listTransactionItem, new HashSet<>());
            return shareTransactionAPI.checkData(RequestContext.of(cid, uid), integratedTransactionRequest);
        } catch (Exception e) {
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
            result = "ERP-AR-INV" + "_" + formattedDate + "_" + number;
        } while (repo.findByCompanyIdAndReferenceDocument(cid, result).isPresent());

        return result;
    }

    IntegratedTransactionRequest toIntegratedTransactionRequest(Long cid, String uid, CreateArTransHeaderDTO payload, Set<String> deleteKeyIds) {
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
        List<ArTransDetailsDTO> items = payload.getItems();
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


        for (ArTransDetailsDTO detailsDTO : payload.getItems()) {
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

    IntegratedTransactionRequest toIntegratedTransactionRequestPending(Long cid, String uid, ArTransHeader payload, List<ArTransDetails> items, Set<String> deleteKeyIds) {
        IntegratedTransactionRequest request = new IntegratedTransactionRequest();
        String documentCode = payload.getPrintFormatNumber();
        if (Objects.isNull(documentCode)) {
            documentCode = randomCode(cid, payload.getPostingDate());
        } else {
            documentCode = "AR_" + documentCode;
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
        List<Long> itemIds = items.stream().map(ArTransDetails::getId).toList();
        List<CoElementDetail> coElementDetails = coElementDetailRepo.findByCompanyIdAndTransactionItemIdIn(cid, itemIds).orElse(new ArrayList<>());

        Map<Long, String> mapIdNameSegment = erpMdModuleService.getAllSegmentValue(cid, uid).stream().collect(Collectors.toMap(SegmentValueDTO::getId, SegmentValueDTO::getSegmentValueCode));

        Map<Long, ErpAccountDTO> mapAccount = erpMdModuleService.listAccountByIds(cid, uid, items.stream().map(a -> a.getAccountId()).collect(Collectors.toSet())).stream().collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity()));
        Map<Long, TaxDTO> taxDTOMap = new HashMap<>();
        List<Long> taxtIds = items.stream().filter(x -> x.getTaxId() != null).map(item -> item.getTaxId()).collect(Collectors.toList());
        if (!taxtIds.isEmpty()) {
            taxDTOMap = erpMdModuleService.getListTaxByIds(cid, uid, taxtIds, Constants.ENTITY_ACTIVE).stream().collect(Collectors.toMap(TaxDTO::getId, Function.identity()));
        }


        for (ArTransDetails detailsDTO : items) {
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


    public ArTransHeaderDTO createForImport(Long cid, String uid, CreateArTransHeaderDTO request, SalePersonDTO salePersonDTO, Set<Long> listAccountIdType1, Set<Long> listAccountIdType3, List<ErpAccountDTO> accountCustomers, List<ErpAccountDTO> accountVendors) {

        ArTransHeaderDTO arTransHeaderDTO = ArTransHeader.toDTOFromArTransHeader(cid, uid, request);
        var result = createSingleArTransHeader(cid, uid, arTransHeaderDTO, salePersonDTO);

        var invoiceDTO = new InvoiceDTO();
        invoiceDTO.setTransHeaderId(result.getId());
        invoiceDTO.setInvoiceFormat(request.getInvoiceFormat());
        invoiceDTO.setInvoiceNumber(request.getInvoiceNo());
        invoiceDTO.setPartnerIssueId(request.getPartnerIssueId());
        invoiceDTO.setInvoiceSign(request.getInvoiceSign());
        invoiceDTO.setUrl(request.getUrl());
        invoiceDTO.setInvoiceDate(request.getInvoiceDate());
        invoiceDTO.setTaxType(Constants.TAX_TYPE.output.v());
        invoiceDTO.setPostingDate(request.getPostingDate());
        invoiceDTO.setSrcApp(Constants.MODULE_ID.AR.v());

        invoiceService.create(cid, uid, invoiceDTO);
        List<ArTransDetails> arTransDetailsList = new ArrayList<>();

        for (var item : request.getItems()) {
            item.setArTransHeaderId(result.getId());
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

            ArTransDetails transDetail = ArTransDetails.of(cid, uid, item);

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

            if (Objects.equals(request.getArDocType(), Constants.AR_DOC_TYPE.customerInvoice.v())) {
                transDetail.setDueDate(request.getDueDate());
            }
            transDetail.setCustomerId(item.getCustomerId() != null
                    ? item.getCustomerId()
                    : resolveDetailCustomerId(cid, item.getReferenceItemId(), null, request.getCustomerId()));
            transDetail.setCompanyId(cid);
            transDetail.setCreateBy(uid);
            transDetail.setUpdateBy(uid);
            transDetail.setStatus(Constants.ENTITY_ACTIVE);

            CoElementDTO coElementDTO = CoElement.toDTOFromArDetailsDTO(cid, uid, item);
            CoElement coElement = CoElement.of(cid, uid, coElementDTO);

            coElement.setCompanyId(cid);
            coElement.setCreateBy(uid);
            coElement.setUpdateBy(uid);
            coElement.setStatus(Constants.ENTITY_ACTIVE);


            if (transDetail.getLocalAmount() != null) {
                if (transDetail.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                    transDetail = arTransDetailsRepo.save(transDetail);
                    arTransDetailsList.add(transDetail);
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
                    ArTransDetails finalTransDetail = transDetail;
                    var accountCustomer = accountCustomers.stream().filter(x -> x.getId().equals(finalTransDetail.getAccountId())).findFirst().orElse(null);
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

                    var accountVendor = accountVendors.stream().filter(x -> x.getId().equals(finalTransDetail.getAccountId())).findFirst().orElse(null);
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
                }
            }
        }
        headerClearingService.recalcForDocumentSafely(cid, uid, HeaderClearingService.Module.AR, result.getId());
        return result;
    }

    public void createGlForImport(Long cid, String uid, ArTransHeaderDTO arTransHeader, ExtendSalePersonDTO salePersonDTO, Set<Long> accountRevenueCost, Set<Long> accountExpense) {
//        String customerCode = "";
//        Long customerId = arTransHeader.getCustomerId();
//        if (customerId != null) {
//            var customer = erpMdModuleService.getCustomerByIdFromCrm(cid, uid, customerId);
//            if (customer != null) {
//                customerCode = Objects.toString(customer.getAccountCode(), "")
//                        + " - " +
//                        Objects.toString(customer.getAccountName(), "");
//            }
//        }
        var transHeaderDTO = ArTransHeaderDTO.toGlTransHeaderDTO(arTransHeader);
//        transHeaderDTO.setObjectCode(customerCode);
        transHeaderDTO.setExchangeRate(arTransHeader.getExchangeRate());
        transHeaderDTO.setFuncId(arTransHeader.getId());

        if (arTransHeader.getArDocType() != null) {
            if (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.incomingPayment.v())) {
                transHeaderDTO.setFuncType(Constants.FUNC_TYPE.customer_incoming_payment.v());
            } else if (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.downPayment.v())) {
                transHeaderDTO.setFuncType(Constants.FUNC_TYPE.customer_down_payment.v());
            } else if (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.customerInvoice.v())) {
                transHeaderDTO.setFuncType(Constants.FUNC_TYPE.customer_invoice.v());
            } else if (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.postWithClearing.v())) {
                transHeaderDTO.setFuncType(Constants.FUNC_TYPE.post_with_clearing.v());
            }
        }

        var listArDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, arTransHeader.getId(), Constants.ENTITY_ACTIVE);
        List<GlTransDetailsDTO> listGlDetails = new ArrayList<>();

        for (var arToGlItem : listArDetails) {
            var itemGL = ArTransDetailsDTO.toGlTransDetailsDTO(arToGlItem, transHeaderDTO);
            if (arToGlItem.getReferenceItemId() != null) {
                itemGL.setReferenceItemId(arToGlItem.getReferenceItemId());
            } else {
                itemGL.setReferenceItemId(arToGlItem.getId());
            }
            itemGL.setTransactionAmount(itemGL.getTransactionAmount());
            itemGL.setLocalAmount(itemGL.getLocalAmount());
            listGlDetails.add(itemGL);
        }

        transHeaderDTO.setItems(listGlDetails);

        var glHeaderDTO = glTransHeaderService.createGLForImport(cid, uid, transHeaderDTO, salePersonDTO, accountRevenueCost, accountExpense);
    }

    private boolean hasCoElement(CoElementDTO coElementDTO) {
        return hasValue(coElementDTO.getSegment01()) || hasValue(coElementDTO.getSegment02()) || hasValue(coElementDTO.getSegment03()) || hasValue(coElementDTO.getSegment04()) || hasValue(coElementDTO.getSegment05()) || hasValue(coElementDTO.getSegment06()) || hasValue(coElementDTO.getSegment07()) || hasValue(coElementDTO.getSegment08()) || hasValue(coElementDTO.getSegment09()) || hasValue(coElementDTO.getSegment10());
    }

    private boolean hasValue(Long segment) {
        return segment != null && segment != 0;
    }

    private void validateTransactionRequest(Long cid, String uid, CreateArTransHeaderDTO request) {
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
        if (Objects.isNull(request.getCustomerId())) {
            throw new BusinessException(Constants.ValidationCode.customer_id_is_null);
        }
        if (Objects.isNull(request.getArDocType())) {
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
            List<ErpAccountDTO> ErpAccountDTO = erpMdModuleService.getAccountBySobIdAndTransTypeId(cid, uid, request.getSobId(), request.getTransactionTypeId());
            List<Long> accountIds = ErpAccountDTO.stream().map(com.xdp.md.sdk.dto.erp.ErpAccountDTO::getId).collect(Collectors.toList());
            request.getItems().forEach(t -> {
                if (Objects.isNull(t.getAccountId())) {
                    throw new BusinessException(Constants.ValidationCode.account_id_is_null);
                }
//                if (!accountIds.contains(t.getAccountId())) {
//                    throw new BusinessException(errorMessage("account_id_is_not_exist_in_sob_and_transaction_type"));
//                }
            });
        }

        //getBaseCurrency
        ExchangeRateDTO baseExchangeRate = erpMdModuleService.getBaseExchangeRate(cid, uid);

        // indexItem có thể không được FE truyền — tự gán cho item còn thiếu (giữ nguyên item đã có).
        CommonUtils.assignMissingIndexItems(request.getItems(), ArTransDetailsDTO::getIndexItem, ArTransDetailsDTO::setIndexItem);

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
            for (ArTransDetailsDTO arItem : request.getItems()) {
                //validate credit - debit = 0
                if (arItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    if (arItem.getLocalAmount() != null) {
                        debit = debit.add(arItem.getLocalAmount());
                    }
                } else {
                    if (arItem.getLocalAmount() != null) {
                        credit = credit.add(arItem.getLocalAmount());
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

    private void validateTransactionRequestV2(Long cid, String uid, ArTransHeaderShareDto request) {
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
        if (Objects.isNull(request.getCustomerId())) {
            throw new BusinessException(Constants.ValidationCode.customer_id_is_null);
        }
        if (Objects.isNull(request.getArDocType())) {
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

        List<TransCoaDTO> transCoaDTOS = erpMdModuleService.getTransCoaById(cid, uid, request.getTransactionTypeId());
        if (ObjectUtils.isEmpty(transCoaDTOS)) {
            throw new BusinessException(errorMessage("transaction-type-not-found-by-code", request.getTransactionTypeId()));
        }

        //getBaseCurrency
        ExchangeRateDTO baseExchangeRate = erpMdModuleService.getBaseExchangeRate(cid, uid);

        // indexItem có thể không được FE truyền — tự gán cho item còn thiếu (giữ nguyên item đã có).
        CommonUtils.assignMissingIndexItems(request.getDetails(), ArTransDetailShareDto::getIndexItem, ArTransDetailShareDto::setIndexItem);

        Set<Long> listAccountIds = new HashSet<Long>();
        for (var item : request.getDetails()) {
            if (item.getAccountId() != null) {
                listAccountIds.add(item.getAccountId());
            } else {
                throw new BusinessException(Constants.ValidationCode.account_id_is_null);
            }

            // clearingStatus/blockStatus có thể không được FE truyền — mặc định 1 khi thiếu.
            if (Objects.isNull(item.getClearingStatus())) {
                item.setClearingStatus(Constants.CONTRA_STATUS_OPEN);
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
        if (request.getDetails().size() > 0) {
            for (ArTransDetailShareDto arItem : request.getDetails()) {
                //validate credit - debit = 0
                if (arItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    if (arItem.getLocalAmount() != null) {
                        debit = debit.add(arItem.getLocalAmount());
                    }
                } else {
                    if (arItem.getLocalAmount() != null) {
                        credit = credit.add(arItem.getLocalAmount());
                    }
                }
            }
        } else {
            throw new BusinessException(Constants.ValidationCode.items_can_not_be_empty);
        }

        debit = debit.setScale(0, RoundingMode.HALF_UP);
        credit = credit.setScale(0, RoundingMode.HALF_UP);
        if (debit.add(credit).compareTo(BigDecimal.ZERO) != 0) {
            throw new BusinessException(Constants.ValidationCode.debit_and_credit_not_equal);
        }
    }


    @Transactional
    public List<ArTransHeaderDTO> createMulti(Long cid, String uid, List<CreateArTransHeaderDTO> requestDTOs) {
//        validateTransactionSequence(cid, request);

        var result = new ArrayList<ArTransHeaderDTO>();

        for (CreateArTransHeaderDTO request : requestDTOs) {
            var arTransHeaderDTO = create(cid, uid, request);

            result.add(arTransHeaderDTO);
        }

        return result;
    }


    public List<ArTransHeaderDTO> massChangeStage(Long cid, String uid, List<ApproveRequest> items) throws ParseException {
        var result = new ArrayList<ArTransHeaderDTO>();

        for (ApproveRequest item : items) {
            var arTransHeaderDTO = changeStage(cid, uid, item);
            result.add(arTransHeaderDTO);
        }

        return result;
    }

    /**
     * Danh sách chứng từ có thể gửi vào cancelMulti: cùng điều kiện với checkCancel, lọc theo postingDate.
     * Lọc toàn bộ trong query để phân trang đúng.
     */
    public Page<ArTransHeaderDTO> listCancelableDocuments(Long cid, Instant fromDate, Instant toDate, Pageable pageable) {
        return repo.listCancelableDocuments(cid,
                        Constants.TRANSACTION_HEADER_STATUS.approved.v(),
                        Constants.TRANSACTION_HEADER_STATUS.reject.v(),
                        Constants.CANCEL_STATUS_NORMAL,
                        Constants.CANCEL_STATUS_OPEN,
                        fromDate, toDate, pageable)
                .map(header -> header.toDTO());
    }

    /**
     * Huỷ hàng loạt chứng từ AR: mỗi chứng từ gốc sinh 1 chứng từ huỷ ở trạng thái NHÁP (cancelStatus = 1,
     * ghi đảo/ghi âm) cùng postingDate/docDate của chứng từ gốc; người dùng tự duyệt / gửi workflow sau.
     * Chứng từ lỗi được bỏ qua, trả về {success: [...], failed: [...]} kèm lý do.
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
        ArTransHeader root = repo.findByCompanyIdAndId(cid, id).orElse(null);
        String documentNumber = root == null ? null : root.getDocumentNumber();
        Constants.ValidationCode reason = checkCancel(cid, root);
        if (reason != null) {
            return TransCancelResult.builder().id(id).success(false).documentNumber(documentNumber)
                    .errorCode(reason.getCode()).errorMessage(ErrorUtil.translate(reason.getMsg())).build();
        }
        try {
            // Go through the Spring proxy so cancelSingle's @Transactional(REQUIRES_NEW) applies.
            ArTransHeaderDTO cancelDoc = applicationContext.getBean(ArTransHeaderService.class)
                    .cancelSingle(cid, uid, id, postingType);
            return TransCancelResult.builder().id(id).success(true).documentNumber(documentNumber)
                    .cancelId(cancelDoc.getId())
                    .cancelDocumentNumber(cancelDoc.getDocumentNumber())
                    .build();
        } catch (Exception e) {
            log.error("Cancel AR transaction {} failed", id, e);
            return TransCancelResult.builder().id(id).success(false).documentNumber(documentNumber)
                    .errorMessage(e.getMessage() != null ? ErrorUtil.translate(e.getMessage()) : e.getClass().getSimpleName())
                    .build();
        }
    }

    // REQUIRES_NEW: one item's failure must never affect another item's already-committed cancel document.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public ArTransHeaderDTO cancelSingle(Long cid, String uid, Long id, Integer postingType) {
        ArTransHeader root = repo.findByCompanyIdAndId(cid, id).orElse(null);
        Constants.ValidationCode reason = checkCancel(cid, root);
        if (reason != null) {
            throw new BusinessException(reason);
        }
        // chỉ tạo nháp, không duyệt / gửi workflow
        return create(cid, uid, toCancelRequest(cid, root, postingType));
    }

    /**
     * Kiểm tra chứng từ AR có đủ điều kiện hủy hay không (null = hợp lệ) — dùng cho Treasury.
     */
    public Constants.ValidationCode checkCancelById(Long cid, Long id) {
        ArTransHeader root = id == null ? null : repo.findByCompanyIdAndId(cid, id).orElse(null);
        return checkCancel(cid, root);
    }

    /**
     * Tạo chứng từ hủy nháp trong transaction hiện tại — dùng cho TreasuryPaymentCancelService.
     */
    @Transactional
    public ArTransHeaderDTO createCancelDraft(Long cid, String uid, Long id, Integer postingType) {
        ArTransHeader root = repo.findByCompanyIdAndId(cid, id).orElse(null);
        Constants.ValidationCode reason = checkCancel(cid, root);
        if (reason != null) {
            throw new BusinessException(reason);
        }
        return create(cid, uid, toCancelRequest(cid, root, postingType));
    }

    // null = được phép huỷ, ngược lại là lý do không huỷ được
    private Constants.ValidationCode checkCancel(Long cid, ArTransHeader root) {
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
        // chứng từ đã được thu tiền/cấn trừ bởi chứng từ khác còn hiệu lực -> phải huỷ chứng từ đó trước
        List<Long> detailIds = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(
                        cid, root.getId(), Constants.ENTITY_ACTIVE)
                .stream().map(ArTransDetails::getId).toList();
        if (!detailIds.isEmpty()
                && (arTransDetailsRepo.countActiveBlockingReferences(cid, detailIds, root.getId()) > 0
                || apTransDetailsRepo.countActiveBlockingReferences(cid, detailIds, root.getId()) > 0)) {
            return Constants.ValidationCode.cancel_document_is_referenced;
        }
        return null;
    }

    // Clone chứng từ gốc thành chứng từ huỷ, giống luồng REPLACEMENT của createGeneralWithoutValid
    private CreateArTransHeaderDTO toCancelRequest(Long cid, ArTransHeader root, Integer postingType) {
        var arDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(
                cid, root.getId(), Constants.ENTITY_ACTIVE);
        var invoiceRoot = invoiceRepo.findByCompanyIdAndTransHeaderIdAndStatus(cid, root.getId(), Constants.ENTITY_ACTIVE)
                .orElse(new Invoice());

        CreateArTransHeaderDTO cancelRequest = new CreateArTransHeaderDTO();
        // postingDate, docDate, periodId giữ nguyên theo chứng từ gốc
        BeanUtils.copyProperties(root, cancelRequest);
        cancelRequest.setId(null);
        cancelRequest.setDocumentNumber(null);
        cancelRequest.setPrintFormatNumber(null);
        cancelRequest.setApprovedBy(null);
        cancelRequest.setApprovedDate(null);
        cancelRequest.setState(null);

        cancelRequest.setInvoiceFormat(invoiceRoot.getInvoiceFormat());
        cancelRequest.setInvoiceSign(invoiceRoot.getInvoiceSign());
        cancelRequest.setInvoiceNo(invoiceRoot.getInvoiceNumber());
        cancelRequest.setPartnerIssueId(invoiceRoot.getPartnerIssueId());
        cancelRequest.setTaxCategory(invoiceRoot.getTaxCategory());
        cancelRequest.setUrl(invoiceRoot.getUrl());
        cancelRequest.setInvoiceDate(invoiceRoot.getInvoiceDate());

        cancelRequest.setTransStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        cancelRequest.setCancelStatus(Constants.CANCEL_STATUS_OPEN);
        cancelRequest.setRootDocumentNumber(root.getDocumentNumber());
        cancelRequest.setPostingType(postingType);
        cancelRequest.setItems(ArTransDetails.toDTOsSyncSCM(arDetails));
        return cancelRequest;
    }


    /**
     * True if refId is a real cross-reference to a different row, not the "no reference" self-id
     * placeholder that some create paths (e.g. createByDo(), create() line ~955) default referenceItemId
     * to when the caller doesn't pass one. Treating a self-reference as a real reference would make a
     * detail row close/reopen itself as soon as its own header is approved/canceled/rejected.
     */
    private static boolean isRealReference(Long refId, Long ownId) {
        return refId != null && !refId.equals(ownId);
    }

    /**
     * customerId cho dòng khi FE không truyền: ưu tiên dòng được tham chiếu (chứng từ bù trừ có thể
     * tham chiếu công nợ của khách hàng khác header), không có mới lấy theo header.
     */
    private Long resolveDetailCustomerId(Long cid, Long referenceItemId, Long ownId, Long headerCustomerId) {
        if (isRealReference(referenceItemId, ownId)) {
            Long refCustomerId = arTransDetailsRepo.findByCompanyIdAndId(cid, referenceItemId)
                    .map(ArTransDetails::getCustomerId)
                    .orElseGet(() -> apTransDetailsRepo.findByCompanyIdAndId(cid, referenceItemId)
                            .map(ApTransDetails::getCustomerId)
                            .orElse(null));
            if (refCustomerId != null) {
                return refCustomerId;
            }
        }
        return headerCustomerId;
    }

    public ArTransHeaderDTO changeStage(Long cid, String uid, ApproveRequest request) throws ParseException {

//        var salePerson = erpMdModuleService.getSalePersonByUid(cid, uid);

        var arTransHeader = repo.findByCompanyIdAndId(cid, request.getHeaderId()).orElse(new ArTransHeader());

        var listAccountCustomer = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.customer.v());

        var listAccountVendor = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.vendor.v());

        if (!request.getStage().equals(arTransHeader.getTransStage())) {

//            var exchangeRate = erpMdModuleService.getExchangeRate(cid, uid, arTransHeader.getExchangeRateId());
//            arTransHeader.setFromCurrencyId(exchangeRate.getFromCurrency());

            var period = erpMdModuleService.getPeriod(cid, uid, arTransHeader.getPeriodId());
            arTransHeader.setFiscalYearId(period.getFiscalYearId());

            //change stage AP
            if (arTransHeader.getArDocType() == Constants.AR_DOC_TYPE.postWithClearing.v()) {
                var apTransHeader = apTransHeaderRepo.findByCompanyIdAndClearingHeaderId(cid, arTransHeader.getClearingHeaderId()).orElse(new ApTransHeader());
                if (apTransHeader.getTransStage() == Constants.TRANSACTION_HEADER_STATUS.waiting.v()) {
                    apTransHeader.setTransStage(request.getStage());
                    apTransHeader.setFiscalYearId(arTransHeader.getFiscalYearId());
                    apTransHeader.setFromCurrencyId(arTransHeader.getFromCurrencyId());
                    apTransHeader.setUpdateBy(uid);
                    apTransHeaderRepo.save(apTransHeader);
                }
            }
            //change stage AR
            if (arTransHeader.getArDocType() == Constants.AR_DOC_TYPE.postWithClearing.v()) {
                var arTransHeaderClearing = repo.findByCompanyIdAndClearingHeaderIdAndIdIsNot(cid, arTransHeader.getClearingHeaderId(), arTransHeader.getId()).orElse(new ArTransHeader());
                if (arTransHeaderClearing.getTransStage() == Constants.TRANSACTION_HEADER_STATUS.waiting.v()) {
                    arTransHeaderClearing.setTransStage(request.getStage());
                    arTransHeaderClearing.setFiscalYearId(arTransHeader.getFiscalYearId());
                    arTransHeaderClearing.setFromCurrencyId(arTransHeader.getFromCurrencyId());
                    arTransHeaderClearing.setUpdateBy(uid);
                    repo.save(arTransHeaderClearing);
                }
            }

            if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v()) &&
                    !Objects.equals(arTransHeader.getTransStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
                // Check credit limit
                var listArDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(
                        cid, arTransHeader.getId(), Constants.ENTITY_ACTIVE);
//                validateCreditLimit(cid, uid, arTransHeader, listArDetails);

                //check period module GL
                var extendPeriod = erpMdModuleService.getPeriodByIdAndModuleId(cid, uid, arTransHeader.getPeriodId(), Constants.MODULE_ID.GL.v());

                if (extendPeriod.size() > 1) {
                    throw new BusinessException(Constants.ValidationCode.period_is_invalid);
                }

                if (!extendPeriod.get(0).getIsOpen()) {
                    throw new BusinessException(Constants.ValidationCode.please_open_period);
                }

                arTransHeader.setApprovedBy(uid);
                arTransHeader.setApprovedDate(Instant.now());

                arTransHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
//                String customerCode = "";
//                Long customerId = arTransHeader.getCustomerId();
//                if (customerId != null) {
//                    var customer = erpMdModuleService.getCustomerByIdFromCrm(cid, uid, customerId);
//                    if (customer != null) {
//                        customerCode = Objects.toString(customer.getAccountCode(), "")
//                                + " - " +
//                                Objects.toString(customer.getAccountName(), "");
//                    }
//                }
                var transHeaderDTO = ArTransHeaderDTO.toGlTransHeaderDTO(arTransHeader.toDTO());
                var invoiceRoot = invoiceRepo.findByCompanyIdAndTransHeaderIdAndStatus(cid, arTransHeader.getId(), Constants.ENTITY_ACTIVE)
                        .orElse(new Invoice());

                //add invoice info to gl header
                transHeaderDTO.setInvoiceFormat(invoiceRoot.getInvoiceFormat());
                transHeaderDTO.setInvoiceSign(invoiceRoot.getInvoiceSign());
                transHeaderDTO.setInvoiceNumber(invoiceRoot.getInvoiceNumber());
                transHeaderDTO.setPartnerIssueId(invoiceRoot.getPartnerIssueId());
                transHeaderDTO.setTaxCategory(invoiceRoot.getTaxCategory());
                transHeaderDTO.setUrl(invoiceRoot.getUrl());
                transHeaderDTO.setInvoiceDate(invoiceRoot.getInvoiceDate());


//                transHeaderDTO.setObjectCode(customerCode);
                transHeaderDTO.setExchangeRate(arTransHeader.getExchangeRate());
                transHeaderDTO.setFuncId(arTransHeader.getId());
                transHeaderDTO.setCancelStatus(arTransHeader.getCancelStatus());

                if (arTransHeader.getArDocType() != null) {
                    if (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.incomingPayment.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.customer_incoming_payment.v());
                    } else if (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.downPayment.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.customer_down_payment.v());
                    } else if (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.customerInvoice.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.customer_invoice.v());
                    } else if (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.postWithClearing.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.post_with_clearing.v());
                    } else if (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.customerInvoiceDo.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.customer_invoice_do.v());
                    }
                }

                List<GlTransDetailsDTO> listGlDetails = new ArrayList<>();
                var itemIds = listArDetails.stream()
                        .map(ArTransDetails::getId)
                        .toList();
                var listCoElements = coElementRepo
                        .findByCompanyIdAndTransactionItemIdIn(cid, itemIds);
                Map<Long, CoElement> coElementMap = listCoElements.stream()
                        .collect(Collectors.toMap(
                                CoElement::getTransactionItemId,
                                x -> x
                        ));

                for (var arToGlItem : listArDetails) {

                    var itemGL = ArTransDetailsDTO.toGlTransDetailsDTO(arToGlItem, transHeaderDTO);
                    itemGL.setReferenceItemId(
                            arToGlItem.getReferenceItemId() != null
                                    ? arToGlItem.getReferenceItemId()
                                    : arToGlItem.getId()
                    );
                    itemGL.setTransactionAmount(itemGL.getTransactionAmount());
                    itemGL.setLocalAmount(itemGL.getLocalAmount());
                    var coElement = coElementMap.getOrDefault(
                            arToGlItem.getId(),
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

                var gl = glTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodIdAndStatus(cid, arTransHeader.getRootDocumentNumber(), arTransHeader.getPeriodId(), Constants.ENTITY_ACTIVE).orElse(new GlTransHeader());
                if (Objects.equals(arTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_OPEN)) {
                    transHeaderDTO.setCancelFromId(gl.getId());
                }

//                var glHeaderDTO = glTransHeaderService.createSingleTransactionHeader(cid, uid, transHeaderDTO);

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
//                if (listArDetails.stream().filter(o -> o.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)).collect(Collectors.toList()).size() == 1 || listArDetails.stream().filter(o -> o.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)).collect(Collectors.toList()).size() == 1) {
//                    offsettingAccountService.autoOffsettingDocument(cid, uid, Arrays.asList(arTransHeader.getId()));
//                }

                if (Objects.equals(arTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_OPEN)) {
                    if (!gl.isNew()) {
                        gl.setCancelStatus(Constants.CANCEL_STATUS_CANCEL);
                        gl.setCancelFromId(glHeaderDTO.getId());
                        gl.setUpdateBy(uid);
                        glTransHeaderRepo.save(gl);
                        glHeaderDTO.setCancelFromId(gl.getId());
                    }
                }

                Integer initialCancelStatus = arTransHeader.getCancelStatus();
                for (var arDetails : listArDetails) {

                    var accountCustomer = listAccountCustomer.stream().filter(x -> x.getId().equals(arDetails.getAccountId())).findFirst().orElse(null);
                    //Save account customer history
                    if (accountCustomer != null) {
                        AccountCustomerHistoryDTO dtoCustomer = new AccountCustomerHistoryDTO();
                        dtoCustomer.setAccountId(arDetails.getAccountId());
                        dtoCustomer.setPeriodId(glHeaderDTO.getPeriodId());
                        dtoCustomer.setCustomerId(arDetails.getCustomerId());
                        if (arDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            dtoCustomer.setDebitAmount(arDetails.getLocalAmount());
                            dtoCustomer.setCreditAmount(BigDecimal.ZERO);
                        }

                        if (arDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            dtoCustomer.setCreditAmount(arDetails.getLocalAmount());
                            dtoCustomer.setDebitAmount(BigDecimal.ZERO);
                        }

                        accountCustomerHistoryService.create(cid, uid, dtoCustomer);
                    }

                    var accountVendor = listAccountVendor.stream().filter(x -> x.getId().equals(arDetails.getAccountId())).findFirst().orElse(null);
                    //Save account vendor history
                    if (accountVendor != null) {
                        AccountVendorHistoryDTO dtoVendor = new AccountVendorHistoryDTO();
                        dtoVendor.setAccountId(arDetails.getAccountId());
                        dtoVendor.setPeriodId(glHeaderDTO.getPeriodId());
                        dtoVendor.setVendorId(arDetails.getVendorId());
                        if (arDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            dtoVendor.setDebitAmount(arDetails.getLocalAmount());
                            dtoVendor.setCreditAmount(BigDecimal.ZERO);
                        }

                        if (arDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            dtoVendor.setCreditAmount(arDetails.getLocalAmount());
                            dtoVendor.setDebitAmount(BigDecimal.ZERO);
                        }

                        accountVendorHistoryService.create(cid, uid, dtoVendor);
                    }

                    if (isRealReference(arDetails.getReferenceItemId(), arDetails.getId()) && Objects.equals(arTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_NORMAL)) {
                        var arTransDetails = arTransDetailsRepo.findByCompanyIdAndId(cid, arDetails.getReferenceItemId());
                        var apTransDetails = apTransDetailsRepo.findByCompanyIdAndId(cid, arDetails.getReferenceItemId());

                        if (arTransDetails.isPresent()) {
                            // Chỉ đóng khi đã cấn trừ đủ; cấn trừ một phần thì dòng gốc vẫn mở
                            clearingBalanceService.refreshArRoot(cid, uid, arTransDetails.get(), arTransHeader.getId(), null);
                        }

                        if (apTransDetails.isPresent()) {
                            // Chỉ đóng khi đã cấn trừ đủ; cấn trừ một phần thì dòng gốc vẫn mở
                            clearingBalanceService.refreshApRoot(cid, uid, apTransDetails.get(), arTransHeader.getId(), null);
                        }
                    }
                    /**
                     * process clearing status when cancel transaction
                     **/
                    if (Objects.equals(arTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_OPEN)) {
                        var arTransDetails = isRealReference(arDetails.getReferenceItemId(), arDetails.getId())
                                ? arTransDetailsRepo.findByCompanyIdAndId(cid, arDetails.getReferenceItemId())
                                : Optional.<ArTransDetails>empty();
                        var arTransHeaderCancels = repo.findByCompanyIdAndDocumentNumberAndPeriodId(cid, arTransHeader.getRootDocumentNumber(), arTransHeader.getPeriodId());
                        for (var arTransHeaderCancel : arTransHeaderCancels) {
                            arTransHeaderCancel.setCancelStatus(Constants.CANCEL_STATUS_CANCEL);
                            arTransHeaderCancel.setRootDocumentNumber(arTransHeader.getDocumentNumber());
                            arTransHeaderCancel.setUpdateBy(uid);
                            repo.save(arTransHeaderCancel);

                            var arTransHeaderCancelsOthers = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, arTransHeaderCancel.getId(), Constants.ENTITY_ACTIVE);
                            for (var arTransHeaderCancelsOther : arTransHeaderCancelsOthers) {
                                arTransHeaderCancelsOther.setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                                arTransHeaderCancelsOther.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                                arTransHeaderCancelsOther.setUpdateBy(uid);
                                arTransDetailsRepo.save(arTransHeaderCancelsOther);
                            }
                        }
                        if (arTransDetails.isPresent()) {
                            arTransDetails.get().setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                            arTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                            arTransDetails.get().setUpdateBy(uid);
                            arTransDetailsRepo.save(arTransDetails.get());
                            var arTransDetailOthers = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, arTransDetails.get().getArTransHeaderId(), Constants.ENTITY_ACTIVE);
                            for (var arTransDetailOther : arTransDetailOthers) {
                                if (arTransDetailOther.getReferenceItemId() == null) {
                                    arTransDetailOther.setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                                    arTransDetailOther.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                                    arTransDetailOther.setUpdateBy(uid);
                                    arTransDetailsRepo.save(arTransDetailOther);
                                }
                            }

                            if (isRealReference(arTransDetails.get().getReferenceItemId(), arTransDetails.get().getId())) {
                                var arTransDetailsRoot = arTransDetailsRepo.findByCompanyIdAndId(cid, arTransDetails.get().getReferenceItemId());
                                if (arTransDetailsRoot.isPresent()) {
                                    // Chứng từ thu tiền bị huỷ: tính lại số còn lại thay vì mở lại toàn bộ
                                    clearingBalanceService.refreshArRoot(cid, uid, arTransDetailsRoot.get(), null, arTransDetails.get().getArTransHeaderId());
                                }
                            }

                            var apTransHeaderCancels = apTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodId(cid, arTransHeader.getRootDocumentNumber(), arTransHeader.getPeriodId());
                            for (var apTransHeaderCancel : apTransHeaderCancels) {
                                apTransHeaderCancel.setCancelStatus(Constants.CANCEL_STATUS_CANCEL);
                                apTransHeaderCancel.setRootDocumentNumber(arTransHeader.getDocumentNumber());
                                apTransHeaderCancel.setUpdateBy(uid);
                                apTransHeaderRepo.save(apTransHeaderCancel);

                                var apTransHeaderCancelsOthers = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, apTransHeaderCancel.getId(), Constants.ENTITY_ACTIVE);
                                for (var apTransHeaderCancelsOther : apTransHeaderCancelsOthers) {
                                    apTransHeaderCancelsOther.setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                                    apTransHeaderCancelsOther.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                                    apTransHeaderCancelsOther.setUpdateBy(uid);
                                    apTransDetailsRepo.save(apTransHeaderCancelsOther);

                                    var apTransDetailsRoot = isRealReference(apTransHeaderCancelsOther.getReferenceItemId(), apTransHeaderCancelsOther.getId())
                                            ? apTransDetailsRepo.findByCompanyIdAndId(cid, apTransHeaderCancelsOther.getReferenceItemId())
                                            : Optional.<ApTransDetails>empty();
                                    if (apTransDetailsRoot.isPresent()) {
                                        // Chứng từ thu tiền bị huỷ: tính lại số còn lại thay vì mở lại toàn bộ
                                        clearingBalanceService.refreshApRoot(cid, uid, apTransDetailsRoot.get(), null, apTransHeaderCancel.getId());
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
                        cid, uid, arTransHeader.getId(), arTransHeader.getDocumentNumber(),
                        arTransHeader.getRootDocumentNumber(), arTransHeader.getPeriodId(), initialCancelStatus);

            } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
                var listArDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, arTransHeader.getId(), Constants.ENTITY_ACTIVE);
                for (var arDetails : listArDetails) {
                    if (isRealReference(arDetails.getReferenceItemId(), arDetails.getId()) && (arTransHeader.getCancelStatus() == Constants.CANCEL_STATUS_NORMAL || arTransHeader.getCancelStatus() == null)) {
                        var arTransDetails = arTransDetailsRepo.findByCompanyIdAndId(cid, arDetails.getReferenceItemId());
                        var apTransDetails = apTransDetailsRepo.findByCompanyIdAndId(cid, arDetails.getReferenceItemId());

                        if (arTransDetails.isPresent()) {
                            // Bỏ chứng từ bị từ chối ra rồi tính lại: còn lần cấn trừ khác đủ tiền thì vẫn đóng
                            clearingBalanceService.refreshArRoot(cid, uid, arTransDetails.get(), null, arTransHeader.getId());
                        }

                        if (apTransDetails.isPresent()) {
                            // Bỏ chứng từ bị từ chối ra rồi tính lại: còn lần cấn trừ khác đủ tiền thì vẫn đóng
                            clearingBalanceService.refreshApRoot(cid, uid, apTransDetails.get(), null, arTransHeader.getId());
                        }
                    }
                    /**
                     * process clearing status when cancel transaction
                     **/
                    if (arTransHeader.getCancelStatus() == Constants.CANCEL_STATUS_OPEN && isRealReference(arDetails.getReferenceItemId(), arDetails.getId())) {
                        var arTransDetails = arTransDetailsRepo.findByCompanyIdAndId(cid, arDetails.getReferenceItemId());
                        if (arTransDetails.isPresent()) {
                            arTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                            arTransDetails.get().setUpdateBy(uid);
                            arTransDetailsRepo.save(arTransDetails.get());
                        }
                        var apTransDetails = apTransDetailsRepo.findByCompanyIdAndId(cid, arDetails.getReferenceItemId());
                        if (apTransDetails.isPresent()) {
                            apTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                            apTransDetails.get().setUpdateBy(uid);
                            apTransDetailsRepo.save(apTransDetails.get());
                        }
                    }
                    arDetails.setStatus(Constants.ENTITY_ACTIVE);
                    arDetails.setUpdateBy(uid);
                    arTransDetailsRepo.save(arDetails);
                }
                arTransHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.reject.v());
            } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
                arTransHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
                //tích hợp với FM Service để check ngân sách và các điều kiện kiểm soát
                try {
                    if (cid.equals(properties.getCid()) && arTransHeader.getDocumentNumber() != null) {
                        var listTransactionItem = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, arTransHeader.getId(), Constants.ENTITY_ACTIVE);
                        IntegratedTransactionRequest integratedTransactionRequest = toIntegratedTransactionRequestPending(cid, uid, arTransHeader, listTransactionItem, new HashSet<>());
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

            arTransHeader.setUpdateBy(uid);

            var result = repo.save(arTransHeader);

            try {
                if (result.getArDocType() != null && result.getArDocType() == 5 && cid.equals(properties.getCid())) {
                    Integer fmSate = MapStateFM.mapPRState(result.getTransStage());
                    if (fmSate != null) {
                        shareTransactionAPI.changeStatusBy(RequestContext.of(cid, uid), SOURCE, result.getPrintFormatNumber(), fmSate);
                    }
                }
            } catch (Exception e) {
                log.error("Error sysn state: {} to fm {} ", request.getStage(), e.getMessage());
            }


            headerClearingService.recalcForDocumentSafely(cid, uid, HeaderClearingService.Module.AR, result.getId());
            return result.toDTO();
        }
        headerClearingService.recalcForDocumentSafely(cid, uid, HeaderClearingService.Module.AR, arTransHeader.getId());
        return arTransHeader.toDTO();

    }

    public List<ArDocDTO> listByCustomerIdAndType(Long cid, String uid, List<Long> customerIds, List<Long> accountIds, Long currencyId, Instant fromDate, Instant toDate, String keyword, BigDecimal maxAmount) throws ParseException {

        var listAccount = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.customer.v());

        var listAccountIds = new ArrayList<Long>();

        if (!CollectionUtils.isEmpty(accountIds)) {
            listAccountIds.addAll(accountIds);
        } else {
            for (var account : listAccount) {
                listAccountIds.add(account.getId());
            }
        }

        var types = new ArrayList<Integer>();
        types.add(Constants.AR_DOC_TYPE.customerInvoice.v());
        types.add(Constants.AR_DOC_TYPE.downPayment.v());
        types.add(Constants.AR_DOC_TYPE.incomingPayment.v());
        types.add(Constants.AR_DOC_TYPE.postWithClearing.v());
        types.add(Constants.AR_DOC_TYPE.customerInvoiceDo.v());

        var customerIdsQuery = new ArrayList<>(customerIds);

        // Escape ký tự wildcard của LIKE (%, _) để giữ đúng ngữ nghĩa "contains" như bản lọc in-memory cũ.
        String keywordParam = null;
        if (StringUtils.isNotBlank(keyword)) {
            keywordParam = keyword.trim()
                    .replace("\\", "\\\\")
                    .replace("%", "\\%")
                    .replace("_", "\\_");
        }

        // Query header+details+invoice, lọc keyword/maxAmount được đẩy xuống DB trong 1 native
        // query duy nhất (xem ArTransHeaderRepo#listByCustomerIdAndType) thay vì load hết
        // header/detail rồi ghép trong Java.
        // Thu tiền theo hoá đơn (docs/thanh-toan-theo-hoa-don.md): mỗi chứng từ còn công nợ mở 1 dòng, trạng thái và số
        // còn lại lấy ở header (HeaderClearingService). Giữ nguyên contract ArDocDTO: itemId = dòng công nợ đại diện,
        // baseAmount/localAmount = số còn lại của cả chứng từ (giữ dấu), original* = tổng công nợ.
        var rows = repo.listOpenInvoicesByCustomer(
                cid, customerIdsQuery, types, listAccountIds, currencyId, fromDate, toDate,
                Constants.ENTITY_ACTIVE, Constants.BLOCK_STATUS_OPEN, Constants.CONTRA_STATUS_OPEN,
                keywordParam, maxAmount
        );

        var customerIdsInPage = rows.stream()
                .map(row -> SqlUtil.toLong(row.get("customer_id")))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        var customers = customerIdsInPage.isEmpty()
                ? new ArrayList<CustomerDTO>()
                : erpMdModuleService.listCustomerByIds(cid, uid, customerIdsInPage);

        var result = rows.stream().map(row -> {

            var arDoc = new ArDocDTO();

            arDoc.setArHeaderId(SqlUtil.toLong(row.get("ar_header_id")));
            arDoc.setTransactionTypeId(SqlUtil.toLong(row.get("transaction_type_id")));
            arDoc.setReferenceDocument((String) row.get("reference_document"));
            arDoc.setDocDate(SqlUtil.toInstant(row.get("doc_date")));
            arDoc.setBaseLineDate(SqlUtil.toInstant(row.get("base_line_date")));
            arDoc.setDocumentTypeId(SqlUtil.toLong(row.get("document_type_id")));
            arDoc.setInvoiceId(SqlUtil.toLong(row.get("invoice_id")));
            arDoc.setInvoiceNumber((String) row.get("invoice_number"));
            arDoc.setTransStage(SqlUtil.toInteger(row.get("trans_stage")));
            arDoc.setDocumentNumber((String) row.get("document_number"));
            arDoc.setPostingDate(SqlUtil.toInstant(row.get("posting_date")));
            arDoc.setDueDate(SqlUtil.toInstant(row.get("due_date")));
            arDoc.setExchangeRateId(SqlUtil.toLong(row.get("exchange_rate_id")));
            arDoc.setTermId(SqlUtil.toLong(row.get("term_id")));
            arDoc.setSobId(SqlUtil.toLong(row.get("sob_id")));
            var amounts = HeaderClearingService.signedAmounts(
                    SqlUtil.toBigDecimal(row.get("signed_base")), SqlUtil.toBigDecimal(row.get("signed_local")),
                    SqlUtil.toBigDecimal(row.get("payable_base_amount")), SqlUtil.toBigDecimal(row.get("payable_local_amount")),
                    SqlUtil.toBigDecimal(row.get("cleared_base_amount")), SqlUtil.toBigDecimal(row.get("cleared_local_amount")));
            arDoc.setOriginalBaseAmount(amounts[0]);
            arDoc.setOriginalLocalAmount(amounts[1]);
            arDoc.setBaseAmount(amounts[2]);
            arDoc.setLocalAmount(amounts[3]);
            arDoc.setDescription((String) row.get("description"));
            arDoc.setArDocType(SqlUtil.toInteger(row.get("ar_doc_type")));
            arDoc.setClearingStatus(SqlUtil.toInteger(row.get("clearing_status")));
            arDoc.setIsClearing((Boolean) row.get("is_clearing"));
            arDoc.setFromCurrencyId(SqlUtil.toLong(row.get("from_currency_id")));
            arDoc.setItemId(SqlUtil.toLong(row.get("item_id")));
            arDoc.setPrintFormatNumber((String) row.get("print_format_number"));
            arDoc.setPrintFormatId(SqlUtil.toLong(row.get("print_format_id")));

            var customerId = SqlUtil.toLong(row.get("customer_id"));
            arDoc.setCustomerId(customerId);
            var customerDTO = customers.stream().filter(x -> x.getId().equals(customerId)).findAny().orElse(null);
            if (customerDTO != null && customerDTO.getAccountName() != null) {
                arDoc.setCustomerName(customerDTO.getAccountName());
                arDoc.setCustomerCode(customerDTO.getAccountCode());
            }

            var accountId = SqlUtil.toLong(row.get("account_id"));
            arDoc.setAccountId(accountId);
            var accountDTO = listAccount.stream().filter(x -> x.getId().equals(accountId)).findAny().orElse(null);
            if (accountDTO != null) {
                arDoc.setAccountCode(accountDTO.getAccountCode());
                arDoc.setAccountName(accountDTO.getAccountName());
            }

            return arDoc;
        }).collect(Collectors.toList());

        return result;
    }

    public Page<ArDocumentDTO> searchAllDocument(Long cid, String uid, Long customerId, Instant fromDate, Instant toDate, String search, String transStageIds, Pageable pageable) {

        var listArDocument = new ArrayList<ArDocumentDTO>();

        var listTransStageIds = new ArrayList<Integer>();

        for (String x : transStageIds.split(",")) {
            listTransStageIds.add(Integer.parseInt(x));
        }

//        if (toDate != null) {
//            toDate = toDate.plus(1, ChronoUnit.DAYS);
//        }
        //var listAccount = erpMdModuleService.listByAccountCode(cid, uid, "131"); //đầu tài khoản
        var listAccount = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.customer.v());
        var listAccountIds = new ArrayList<Long>();
        for (ErpAccountDTO account : listAccount) {
            listAccountIds.add(account.getId());
        }
        var listArTrans = repo.listByCompanyIdAndCustomerId(cid, customerId, fromDate, toDate, search, listTransStageIds);

        var listArTransIds = new ArrayList<Long>();

        for (ArTransHeader arTransHeader : listArTrans) {
            listArTransIds.add(arTransHeader.getId());
        }

        var listInvoice = invoiceRepo.findByCompanyIdAndTransHeaderIdInAndStatus(cid, listArTransIds, Constants.ENTITY_ACTIVE);

        if (!listArTrans.isEmpty()) {
            for (ArTransHeader arTransHeader : listArTrans) {

                var invoice = listInvoice.stream().filter(x -> x.getTransHeaderId().equals(arTransHeader.getId())).findFirst().orElse(new Invoice());

                var arDocument = new ArDocumentDTO();

                var listDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndAccountIdInAndStatus(cid, arTransHeader.getId(), listAccountIds, Constants.ENTITY_ACTIVE);

                var amount = BigDecimal.ZERO;
                var amountPrepaid = BigDecimal.ZERO;
                var amountTotalPayment = BigDecimal.ZERO;

                for (var paymentDetails : listDetails) {
//                    if (paymentDetails.getDocumentNumberHeader() != null) {
                    if (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.postWithClearing.v()) ||
                            (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.incomingPayment.v()) &&
                                    arTransHeader.getIsClearing() != null && arTransHeader.getIsClearing())) {
                        var arTransHeaderRef = repo.findDoctypeFromItem(cid, paymentDetails.getDocumentNumberHeader(), arTransHeader.getCustomerId(), arTransHeader.getPeriodId());
                        if (arTransHeaderRef.isPresent() && !Objects.equals(arTransHeaderRef.get().get("arDocType"), null) &&
                                arTransHeaderRef.get().get("arDocType") == Constants.AR_DOC_TYPE.downPayment.v()) {
                            amountPrepaid = amountPrepaid.add(paymentDetails.getLocalAmount());
                        } else if (arTransHeaderRef.isPresent() && !Objects.equals(arTransHeaderRef.get().get("arDocType"), null) &&
                                arTransHeaderRef.get().get("arDocType") != Constants.AR_DOC_TYPE.downPayment.v()) {
                            amountTotalPayment = amountTotalPayment.add(paymentDetails.getLocalAmount());
                        }
                    } else {
                        if (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.downPayment.v()))
                            amountPrepaid = amountPrepaid.add(paymentDetails.getLocalAmount());
                        else amountTotalPayment = amountTotalPayment.add(paymentDetails.getLocalAmount());
                    }
                }

                arDocument = ArDocumentDTO.toDTOFromArTrans(arTransHeader.toDTO());
                if (!amountPrepaid.equals(BigDecimal.ZERO) || !amountTotalPayment.equals(BigDecimal.ZERO)) {
                    arDocument.setPrepaidAmount(amountPrepaid);
                    arDocument.setTotalPaymentAmount(amountTotalPayment.add(amount));
                    arDocument.setRemainingAmount((amountTotalPayment.add(amountPrepaid)).multiply(BigDecimal.valueOf(-1)));
                }

                if (!invoice.isNew()) {
                    arDocument.setInvoiceId(invoice.getId());
                    arDocument.setInvoiceNumber(invoice.getInvoiceNumber());
                }

                listArDocument.add(arDocument);

            }
        }

        int start = (int) pageable.getOffset();

        final int end = Math.min((start + pageable.getPageSize()), listArDocument.size());

        final Page<ArDocumentDTO> result = new PageImpl<>(listArDocument.subList(start, end), pageable, listArDocument.size());

        return result;
    }

    /**
     * Dữ liệu điền file đính kèm Phiếu (Mẫu 02-TT) cho chứng từ AR. payload: {"rootId": id chứng từ AR}.
     * Người nhận tiền / địa chỉ lấy theo khách hàng (CustomerDTO); số tiền = tổng phát sinh Nợ.
     */
    public Map<String, Object> actionAttachment(Long cid, String uid, Map<String, Object> payload) {
        Long rootId = org.apache.commons.collections.MapUtils.getLong(payload, "rootId", 0L);
        if (CompareUtil.compare(rootId, 0L)) {
            throw new BusinessException(Constants.ValidationCode.data_not_found);
        }
        ArTransHeader header = repo.findByCompanyIdAndId(cid, rootId)
                .orElseThrow(() -> new EntityNotFoundException(ArTransHeader.class, rootId));

        String receiverName = "";
        String receiverAddress = "";
        if (header.getCustomerId() != null) {
            try {
                CustomerDTO customer = erpMdModuleService.findCustomerDTOById(cid, uid, header.getCustomerId());
                if (customer != null) {
                    receiverName = Objects.toString(customer.getAccountName(), "");
                    receiverAddress = Objects.toString(customer.getAccountAddress(), "");
                }
            } catch (Exception e) {
                log.warn("actionAttachment: failed to load customer {} for cid={}", header.getCustomerId(), cid, e);
            }
        }

        List<Long> debitAccountIds = new ArrayList<>();
        List<Long> creditAccountIds = new ArrayList<>();
        BigDecimal debitTotal = BigDecimal.ZERO;
        for (ArTransDetails d : arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(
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

    public Page<ArDocumentDTO> filterDocument(Long cid, String uid, ArTransHeaderFilterReq req, Integer statusWork, Pageable pageable) {

        var listArDocument = new ArrayList<ArDocumentDTO>();
        req.setToDate(req.getToDate() != null ? req.getToDate().plus(1, ChronoUnit.DAYS) : null);
        String search = req.getSearch() != null ? req.getSearch() : "#";

//        var listAccount = erpMdModuleService.listByAccountCode(cid, uid, "131"); //đầu tài khoản
        var listAccount = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.customer.v());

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

        var listArTrans = repo.listByCompanyIdAndCustomerIds(
                cid,
                (req.getCustomerIds() == null || req.getCustomerIds().isEmpty())
                        ? null
                        : req.getCustomerIds(),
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
                req.getArDocType(),
                statusWork,
                uid,
                listAccountIds
        );

        var listArTransIds = new ArrayList<Long>();

        for (ArTransHeader arTransHeader : listArTrans) {
            listArTransIds.add(arTransHeader.getId());
        }

        var listInvoice = invoiceRepo.findByCompanyIdAndTransHeaderIdInAndStatus(cid, listArTransIds, Constants.ENTITY_ACTIVE);
        // index hoa theo transHeaderId de tra O(1) thay vi stream().filter().findFirst() O(n) moi lan lap
        // merge function (a, b) -> a giu dung ngu nghia "lay phan tu dau tien" nhu findFirst() cu neu trung key
        Map<Long, Invoice> invoiceByTransHeaderId = listInvoice.stream()
                .collect(Collectors.toMap(Invoice::getTransHeaderId, Function.identity(), (a, b) -> a));

        List<ArTransDetails> listDetails = new ArrayList<>();
        Map<Long, List<ArTransDetails>> mapDetails = new HashMap<>();
        if (!listArTrans.isEmpty()) {
            listDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdInAndAccountIdInAndStatus(cid, listArTransIds, listAccountIds, Constants.ENTITY_ACTIVE);
            if (listDetails != null && !listDetails.isEmpty()) {
                mapDetails = listDetails.stream().collect(Collectors.groupingBy(ArTransDetails::getArTransHeaderId));
            }
            List<Map<String, Object>> arTransHeaderRefs = repo.listDoctypeFromItem(cid, listArTrans.stream().map(ArTransHeader::getDocumentNumber).collect(Collectors.toList()), listArTrans.stream().map(ArTransHeader::getCustomerId).collect(Collectors.toList()), listArTrans.stream().map(ArTransHeader::getPeriodId).collect(Collectors.toList()));
            // gom nhom truoc theo documentNumber (1 trong 3 dieu kien so khop goc) de thu hep danh sach
            // truoc khi loc theo periodId/customerId - giu nguyen thu tu va dieu kien so sanh cu, chi giam pham vi quet
            Map<String, List<Map<String, Object>>> arTransHeaderRefsByDocNumber = arTransHeaderRefs.stream()
                    .collect(Collectors.groupingBy(x -> (String) x.get("documentNumber")));

            for (ArTransHeader arTransHeader : listArTrans) {

                var invoice = invoiceByTransHeaderId.getOrDefault(arTransHeader.getId(), new Invoice());

                var arDocument = new ArDocumentDTO();

                var amount = BigDecimal.ZERO;
                var amountPrepaid = BigDecimal.ZERO;
                var amountTotalPayment = BigDecimal.ZERO;

                if (mapDetails.containsKey(arTransHeader.getId())) {
                    List<ArTransDetails> details = mapDetails.get(arTransHeader.getId());
                    // Cộng cả dòng Nợ và Có trên TK công nợ theo số tiền có dấu (giống AP), để chứng từ chỉ có
                    // TK công nợ bên Có (thu tiền, giảm công nợ) vẫn có số tiền thay vì bị bỏ qua và ra 0.
                    for (var paymentDetails : details) {
                        if (Objects.equals(arTransHeader.getArDocType(), Constants.AP_DOC_TYPE.postWithClearing.v()) || (Objects.equals(arTransHeader.getArDocType(), Constants.AP_DOC_TYPE.outGoingPayment.v()) && Boolean.TRUE.equals(arTransHeader.getIsClearing()))) {
                            var arTransHeaderRef = arTransHeaderRefsByDocNumber
                                    .getOrDefault(paymentDetails.getDocumentNumberHeader(), Collections.emptyList())
                                    .stream().filter(x -> Objects.equals(x.get("periodId"), arTransHeader.getPeriodId()) && Objects.equals(x.get("customerId"), arTransHeader.getCustomerId())).findFirst().orElse(null);
                            if (arTransHeaderRef != null && Objects.equals(arTransHeaderRef.get("apDocType"), Constants.AP_DOC_TYPE.downPayment.v())) {
                                amountPrepaid = amountPrepaid.add(paymentDetails.getLocalAmount());
                            } else if (arTransHeaderRef != null) {
                                amountTotalPayment = amountTotalPayment.add(paymentDetails.getLocalAmount());
                            }
                        } else {
                            if (Objects.equals(arTransHeader.getArDocType(), Constants.AP_DOC_TYPE.downPayment.v()))
                                amountPrepaid = amountPrepaid.add(paymentDetails.getLocalAmount());
                            else amountTotalPayment = amountTotalPayment.add(paymentDetails.getLocalAmount());
                        }
                    }
                }

                // Trả trước (2) / thu tiền khách hàng (3, không cấn trừ) ghi Có TK công nợ nên tổng mang dấu âm;
                // hiển thị số dương = số tiền đã thu. Đảo dấu trước khi lọc fromAmount/toAmount để lọc đúng số hiển thị.
                boolean isReceiptDoc = Objects.equals(arTransHeader.getArDocType(), Constants.AR_DOC_TYPE.downPayment.v())
                        || (Objects.equals(arTransHeader.getArDocType(), Constants.AR_DOC_TYPE.incomingPayment.v())
                        && !Boolean.TRUE.equals(arTransHeader.getIsClearing()));
                if (isReceiptDoc) {
                    amountPrepaid = amountPrepaid.negate();
                    amountTotalPayment = amountTotalPayment.negate();
                }

                // loc theo totalPaymentAmount (fromAmount/toAmount)
                if (req.getFromAmount() != null && amountTotalPayment.compareTo(req.getFromAmount()) < 0) {
                    continue;
                }
                if (req.getToAmount() != null && amountTotalPayment.compareTo(req.getToAmount()) > 0) {
                    continue;
                }

                arDocument = ArDocumentDTO.toDTOFromArTrans(arTransHeader.toDTO());
                if (amountPrepaid.compareTo(BigDecimal.ZERO) != 0 || amountTotalPayment.compareTo(BigDecimal.ZERO) != 0) {
                    arDocument.setPrepaidAmount(amountPrepaid);
                    arDocument.setTotalPaymentAmount(amountTotalPayment);
                }

                if (!invoice.isNew()) {
                    arDocument.setInvoiceId(invoice.getId());
                    arDocument.setInvoiceNumber(invoice.getInvoiceNumber());
                }

                listArDocument.add(arDocument);

            }
        }

        int start = (int) pageable.getOffset();

        final int end = Math.min((start + pageable.getPageSize()), listArDocument.size());

        final Page<ArDocumentDTO> result = new PageImpl<>(listArDocument.size() > 1 ? listArDocument.subList(start, end) : listArDocument, pageable, listArDocument.size());

        return result;
    }

    public Page<ArCustomerDTO> searchArCustomer(Long cid, String uid, String customerIdStr, String search, Pageable pageable) {
        List<Long> customerIds = new ArrayList<>();
        if (customerIdStr != null && !customerIdStr.isBlank()) {
            customerIds = Arrays.stream(customerIdStr.split(",")).map(Long::parseLong).collect(Collectors.toList());
        }
        List<ArCustomerDTO> arCustomerDTOS = new ArrayList<>();
        List<CustomerDTO> allCustomerDTO = erpMdModuleService.getAllCustomerByCid(cid, uid);
        List<CustomerDTO> customerDTOS = new ArrayList<>();
        for (CustomerDTO customerDTO : allCustomerDTO) {
            boolean isValid = false;
            if (StringUtils.equals(search, "#") || StringUtils.contains(customerDTO.getAccountCode().toLowerCase(), search.toLowerCase()) || StringUtils.contains(customerDTO.getAccountName().toLowerCase(), search.toLowerCase())) {
                isValid = true;
            }
            if (isValid && !ObjectUtils.isEmpty(customerIds) && !customerIds.contains(customerDTO.getId())) {
                isValid = false;
            }
            if (isValid) {
                customerDTOS.add(customerDTO);
            }
        }
        for (CustomerDTO customerDTO : customerDTOS) {
            ArCustomerDTO arCustomerDTO = new ArCustomerDTO();
            arCustomerDTO.setCustomerId(customerDTO.getId());
            arCustomerDTO.setCustomerName(customerDTO.getAccountName());
            arCustomerDTO.setCustomerCode(customerDTO.getAccountCode());
            arCustomerDTO.setAddress1(customerDTO.getAddress1());
            arCustomerDTO.setAddress2(customerDTO.getAddress2());
            arCustomerDTO.setContactName(customerDTO.getContactName());
            arCustomerDTO.setTaxCode(customerDTO.getTaxCode());

            arCustomerDTOS.add(arCustomerDTO);
        }
        calculateArCustomer(arCustomerDTOS, cid, uid);
        int start = (int) pageable.getOffset();

        final int end = Math.min((start + pageable.getPageSize()), arCustomerDTOS.size());

        final Page<ArCustomerDTO> result = new PageImpl<>(arCustomerDTOS.subList(start, end), pageable, arCustomerDTOS.size());

        return result;
    }

    private void calculateArCustomer(List<ArCustomerDTO> arCustomerDTOS, Long cid, String uid) {
        var listAccountIds = new ArrayList<Long>();

        var listAccount = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.customer.v());

        listAccountIds.addAll(listAccount.stream().map(ErpAccountDTO::getId).collect(Collectors.toList()));

        List<ArTransHeader> listArTransHeaders = repo.findByCompanyIdAndCustomerIdInAndStatus(cid, arCustomerDTOS.stream().map(ArCustomerDTO::getCustomerId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);

        List<ArTransDetails> listArTransDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdInAndAccountIdInAndStatus(cid, listArTransHeaders.stream().map(ArTransHeader::getId).collect(Collectors.toList()), listAccountIds, Constants.ENTITY_ACTIVE);

        for (ArCustomerDTO arCustomerDTO : arCustomerDTOS) {

            List<ArTransHeader> arTransHeaders = listArTransHeaders.stream().filter(arTransHeader -> arTransHeader.getCustomerId().equals(arCustomerDTO.getCustomerId())).collect(Collectors.toList());

            for (ArTransHeader arTransHeader : arTransHeaders) {

                List<ArTransDetails> arTransDetails = listArTransDetails.stream().filter(arTransDetail -> arTransDetail.getArTransHeaderId().equals(arTransHeader.getId())).collect(Collectors.toList());

                var amount = BigDecimal.ZERO;
                var amountPrepaid = BigDecimal.ZERO;
                var amountTotalPayment = BigDecimal.ZERO;

                for (var paymentDetails : arTransDetails) {
                    if (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.postWithClearing.v()) ||
                            (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.incomingPayment.v())
                                    && arTransHeader.getIsClearing() != null && arTransHeader.getIsClearing())) {
                        var arTransHeaderRef = repo.findDoctypeFromItem(cid, paymentDetails.getDocumentNumberHeader(), arTransHeader.getCustomerId(), arTransHeader.getPeriodId());
                        if (arTransHeaderRef.isPresent() && !Objects.equals(arTransHeaderRef.get().get("arDocType"), null) &&
                                arTransHeaderRef.get().get("arDocType") == Constants.AR_DOC_TYPE.downPayment.v()) {
                            amountPrepaid = amountPrepaid.add(paymentDetails.getLocalAmount());
                        } else if (arTransHeaderRef.isPresent() && !Objects.equals(arTransHeaderRef.get().get("arDocType"), null) &&
                                arTransHeaderRef.get().get("arDocType") != Constants.AR_DOC_TYPE.downPayment.v()) {
                            amountTotalPayment = amountTotalPayment.add(paymentDetails.getLocalAmount());
                        }
                    } else {
                        if (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.downPayment.v()))
                            amountPrepaid = amountPrepaid.add(paymentDetails.getLocalAmount());
                        else amountTotalPayment = amountTotalPayment.add(paymentDetails.getLocalAmount());
                    }

                    if (paymentDetails.getTransferAmount() != null) {
                        if (arTransHeader.getCustomerId().equals(paymentDetails.getCustomerId()) && paymentDetails.getTransferAmount().compareTo(BigDecimal.ZERO) != 0) {
                            if (paymentDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                                amountTotalPayment = amountTotalPayment.subtract(paymentDetails.getTransferAmount());
                            } else {
                                amountTotalPayment = amountTotalPayment.add(paymentDetails.getTransferAmount());
                            }
                        } else if (!arTransHeader.getCustomerId().equals(paymentDetails.getCustomerId()) && paymentDetails.getTransferAmount().compareTo(BigDecimal.ZERO) != 0) {
                            if (paymentDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                                amountTotalPayment = amountTotalPayment.add(paymentDetails.getTransferAmount());
                            } else {
                                amountTotalPayment = amountTotalPayment.subtract(paymentDetails.getTransferAmount());
                            }
                        }
                    }

                }

                if (Objects.equals(arTransHeader.getTransStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
                    if (!amountPrepaid.equals(BigDecimal.ZERO) || !amountTotalPayment.equals(BigDecimal.ZERO)) {
                        arCustomerDTO.setDownPayment(arCustomerDTO.getDownPayment().add(amountPrepaid));
                        arCustomerDTO.setDept(arCustomerDTO.getDept().add(amountTotalPayment.add(amount)));
                    }
                }
            }
            arCustomerDTO.setDeptRemain(arCustomerDTO.getDownPayment().add(arCustomerDTO.getDept()));
        }
    }

    public List<ArAgedTrialBalanceReportDTO> listAgedTrialBalance(Long cid, String uid, String customerIds, String accountIds, Instant toDate) throws ParseException {
        return listAgedTrialBalance(cid, uid, customerIds, accountIds, toDate, DateTimeUtils.DEFAULT_ZONE);
    }

    /**
     * Báo cáo tuổi nợ phải thu tại ngày toDate. Gồm:
     * <ul>
     *   <li>dòng công nợ còn mở cấn trừ (paymentStatus = UNPAID);</li>
     *   <li>dòng công nợ đã đóng cấn trừ nhưng ngày thanh toán (ngày chứng từ thanh toán, trống thì ngày ghi
     *   sổ; nhiều chứng từ thì lấy ngày muộn nhất) sau ngày đến hạn (paymentStatus = PAID_LATE).</li>
     * </ul>
     * Tuổi nợ của mọi dòng vẫn tính như cũ: số ngày = toDate - ngày đến hạn, xếp vào trong hạn / đến hạn /
     * quá hạn 1-30, 31-60, trên 60 ngày. Ngày được quy đổi theo múi giờ zone (header tz của FE).
     * Dòng có hóa đơn gộp thành 1 dòng theo (hóa đơn, tài khoản, trạng thái thanh toán), mỗi dòng chi tiết
     * xếp vào cột theo ngày đến hạn của chính nó - không phụ thuộc thứ tự dòng.
     */
    public List<ArAgedTrialBalanceReportDTO> listAgedTrialBalance(Long cid, String uid, String customerIds, String accountIds,
                                                                  Instant toDate, ZoneId zone) throws ParseException {
        return listAgedTrialBalance(cid, uid, customerIds, accountIds, toDate, zone, null);
    }

    /**
     * Như trên, lọc theo trạng thái thanh toán: UNPAID / PAID_LATE; trống hoặc ALL = tất cả.
     * Dòng tổng theo khách hàng chỉ cộng các dòng thỏa bộ lọc.
     */
    public List<ArAgedTrialBalanceReportDTO> listAgedTrialBalance(Long cid, String uid, String customerIds, String accountIds,
                                                                  Instant toDate, ZoneId zone, String paymentStatus) throws ParseException {
        ZoneId reportZone = zone != null ? zone : DateTimeUtils.DEFAULT_ZONE;
        String statusFilter = Constants.normalizeAgedPaymentStatus(paymentStatus);
        boolean includeUnpaid = statusFilter == null || Constants.AGED_PAYMENT_STATUS_UNPAID.equals(statusFilter);
        boolean includePaidLate = statusFilter == null || Constants.AGED_PAYMENT_STATUS_PAID_LATE.equals(statusFilter);
        List<ArAgedTrialBalanceReportDTO> result = new ArrayList<>();

        // Lấy chứng từ ghi sổ trước hết ngày toDate (theo múi giờ báo cáo)
        Instant toDateFilter = toDate == null ? null
                : toDate.atZone(reportZone).toLocalDate().plusDays(1).atStartOfDay(reportZone).toInstant();

        var listCustomerIds = new ArrayList<Long>();
        var listAccountIds = new ArrayList<Long>();

        for (String customer : customerIds.split(",")) {
            listCustomerIds.add(Long.parseLong(customer.trim()));
        }

        for (String account : accountIds.split(",")) {
            listAccountIds.add(Long.parseLong(account.trim()));
        }

        var listDocument = repo.listByArReport(cid, listCustomerIds, toDateFilter);
        if (listDocument.isEmpty()) {
            return result;
        }
        List<Long> transHeaderIds = listDocument.stream().map(ArTransHeader::getId).collect(Collectors.toList());
        Map<Long, ArTransHeader> listDocumentMap = listDocument.stream().collect(Collectors.toMap(ArTransHeader::getId, Function.identity()));

        // 1. Dòng còn mở cấn trừ
        List<ArTransDetails> openDetails = !includeUnpaid ? List.of()
                : arTransDetailsRepo.getDetailArAgedTrial(cid, listAccountIds, Constants.CONTRA_STATUS_OPEN, transHeaderIds);

        // 2. Dòng đã đóng cấn trừ nhưng thanh toán sau ngày đến hạn
        List<ArTransDetails> closedDetails = !includePaidLate ? List.of()
                : arTransDetailsRepo.getDetailArAgedTrial(cid, listAccountIds, Constants.CONTRA_STATUS_CLOSE, transHeaderIds)
                .stream().filter(d -> d.getDueDate() != null).toList();
        Map<Long, PaymentInfo> paymentByDetailId = sharePaymentByHeader(closedDetails,
                loadPaymentInfo(cid, closedDetails.stream().map(ArTransDetails::getId).toList()));
        List<ArTransDetails> latePaidDetails = closedDetails.stream()
                .filter(d -> {
                    PaymentInfo payment = paymentByDetailId.get(d.getId());
                    return payment != null && payment.paymentDate() != null
                            && toLocalDate(payment.paymentDate(), reportZone).isAfter(toLocalDate(d.getDueDate(), reportZone));
                })
                .toList();

        List<ArTransDetails> listAccountDetails = new ArrayList<>(openDetails);
        listAccountDetails.addAll(latePaidDetails);
        Set<Long> latePaidIds = latePaidDetails.stream().map(ArTransDetails::getId).collect(Collectors.toSet());

        // Hóa đơn và chứng từ của hóa đơn (ngày lập, diễn giải)
        List<Long> invoiceIds = listAccountDetails.stream().map(ArTransDetails::getInvoiceId).filter(Objects::nonNull).distinct().collect(Collectors.toList());
        List<Invoice> invoices = invoiceIds.isEmpty() ? List.of() : invoiceRepo.findByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, invoiceIds);
        List<Long> arTransHeaderIds = invoices.stream().map(Invoice::getTransHeaderId).filter(Objects::nonNull).collect(Collectors.toList());
        var arTransHeader = arTransHeaderIds.isEmpty() ? List.<ArTransHeader>of()
                : repo.findAllByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, arTransHeaderIds);
        Map<Long, ArTransHeader> invoiceHeaderMap = arTransHeader.stream().collect(Collectors.toMap(ArTransHeader::getId, Function.identity()));
        Map<Long, Invoice> invoiceMap = invoices.stream().collect(Collectors.toMap(Invoice::getId, Function.identity()));

        // Gộp dòng: có hóa đơn -> 1 dòng / (hóa đơn, tài khoản, trạng thái thanh toán); không có hóa đơn -> giữ từng dòng
        Map<String, ArAgedTrialBalanceReportDTO> rowByKey = new LinkedHashMap<>();
        for (var accountDetails : listAccountDetails) {
            var document = listDocumentMap.get(accountDetails.getArTransHeaderId());
            if (document == null) {
                continue;
            }
            boolean latePaid = latePaidIds.contains(accountDetails.getId());
            String lineStatus = latePaid ? Constants.AGED_PAYMENT_STATUS_PAID_LATE : Constants.AGED_PAYMENT_STATUS_UNPAID;
            String key = accountDetails.getInvoiceId() == null
                    ? "D:" + accountDetails.getId()
                    : "I:" + accountDetails.getInvoiceId() + ":" + accountDetails.getAccountId() + ":" + lineStatus;

            ArAgedTrialBalanceReportDTO resultLine = rowByKey.computeIfAbsent(key, k ->
                    newAgedRow(document, accountDetails, lineStatus, invoiceMap, invoiceHeaderMap));

            addToAgingBucket(resultLine, accountDetails, toDate, reportZone);

            if (latePaid) {
                PaymentInfo payment = paymentByDetailId.get(accountDetails.getId());
                if (resultLine.getPaymentDate() == null || payment.paymentDate().isAfter(resultLine.getPaymentDate())) {
                    resultLine.setPaymentDate(payment.paymentDate());
                }
                resultLine.setPaymentDocumentNumber(joinDistinct(resultLine.getPaymentDocumentNumber(), payment.documentNumbers()));
            }
        }

        for (ArAgedTrialBalanceReportDTO resultLine : rowByKey.values()) {
            // tổng nợ quá hạn / tổng nợ
            BigDecimal totalDebitDue = resultLine.getOverDue1_30Amount()
                    .add(resultLine.getOverDue31_60Amount())
                    .add(resultLine.getOverDueOver60Amount());
            resultLine.setTotalDebitDueAmount(totalDebitDue);
            resultLine.setTotalDebitAmount(resultLine.getNonDueAmount()
                    .add(resultLine.getInDueAmount())
                    .add(resultLine.getDueAmount())
                    .add(totalDebitDue));
            // số ngày quá hạn theo ngày đến hạn sớm nhất của dòng (0 nếu không có hạn)
            resultLine.setDueDay(diffDay(resultLine.getInDueDate(), toDate, reportZone));
            result.add(resultLine);
        }

        result.sort(
                Comparator.comparing(
                                ArAgedTrialBalanceReportDTO::getCustomerId,
                                Comparator.nullsLast(Comparator.naturalOrder())
                        )
                        .thenComparing(
                                ArAgedTrialBalanceReportDTO::getBillingDate,
                                Comparator.nullsLast(Comparator.naturalOrder())
                        )
                        .thenComparing(
                                ArAgedTrialBalanceReportDTO::getPostingDate,
                                Comparator.nullsLast(Comparator.naturalOrder())
                        )
                        .thenComparing(
                                ArAgedTrialBalanceReportDTO::getDocumentNumber,
                                Comparator.nullsLast(Comparator.naturalOrder())
                        )
        );        //sum total by CompanyId
        Long _atNewCompanyId = 0L;
        var resultLineTotal = new ArAgedTrialBalanceReportDTO();
        //clone arraylist
        var resultTotal = new ArrayList<ArAgedTrialBalanceReportDTO>();
        resultTotal.addAll(result);

        for (var item : resultTotal) {
            if (!Objects.equals(item.getCustomerId(), _atNewCompanyId)) {
                if (!Objects.equals(_atNewCompanyId, 0L)) {
                    result.add(resultLineTotal);
                    resultLineTotal = new ArAgedTrialBalanceReportDTO();
                }
                _atNewCompanyId = item.getCustomerId();
            }
            resultLineTotal.setCustomerId(item.getCustomerId());
            resultLineTotal.setDocumentNumber("Total");
            resultLineTotal.setNonDueAmount(resultLineTotal.getNonDueAmount().add(item.getNonDueAmount()));
            resultLineTotal.setDueAmount(resultLineTotal.getDueAmount().add(item.getDueAmount()));
            resultLineTotal.setInDueAmount(resultLineTotal.getInDueAmount().add(item.getInDueAmount()));
            resultLineTotal.setTotalDebitAmount(resultLineTotal.getTotalDebitAmount().add(item.getTotalDebitAmount()));
            resultLineTotal.setTotalDebitDueAmount(resultLineTotal.getTotalDebitDueAmount().add(item.getTotalDebitDueAmount()));
            resultLineTotal.setOverDue1_30Amount(resultLineTotal.getOverDue1_30Amount().add(item.getOverDue1_30Amount()));
            resultLineTotal.setOverDue31_60Amount(resultLineTotal.getOverDue31_60Amount().add(item.getOverDue31_60Amount()));
            resultLineTotal.setDueDay(resultLineTotal.getDueDay() + item.getDueDay());
            resultLineTotal.setOverDueOver60Amount(resultLineTotal.getOverDueOver60Amount().add(item.getOverDueOver60Amount()));
        }
        if (resultLineTotal.getCustomerId() != null) {
            result.add(resultLineTotal);
        }

        return result;
    }

    // Ngày thanh toán (muộn nhất) và số chứng từ thanh toán của 1 dòng công nợ đã đóng cấn trừ
    private record PaymentInfo(Instant paymentDate, Set<String> documentNumbers) {
    }

    // Số id mỗi lần truy vấn IN - tránh vượt giới hạn tham số của PostgreSQL
    private static final int AGED_QUERY_BATCH = 1000;

    /**
     * Chứng từ AR / AP đã cấn trừ các dòng công nợ detailIds. Ngày thanh toán = ngày chứng từ, trống thì
     * ngày ghi sổ; dòng được nhiều chứng từ cấn trừ thì lấy ngày muộn nhất (ngày tất toán).
     */
    /**
     * Thu tiền theo hoá đơn (docs/thanh-toan-theo-hoa-don.md): phiếu thu chỉ tham chiếu dòng đại diện của hoá đơn nên
     * các dòng công nợ khác của cùng hoá đơn không có chứng từ thu trỏ tới. Dùng chung thông tin thanh toán (ngày tất
     * toán muộn nhất, số chứng từ) của hoá đơn cho mọi dòng đã đóng của nó.
     */
    private static Map<Long, PaymentInfo> sharePaymentByHeader(List<ArTransDetails> closedDetails,
                                                               Map<Long, PaymentInfo> paymentByDetailId) {
        Map<Long, PaymentInfo> byHeader = new HashMap<>();
        for (ArTransDetails d : closedDetails) {
            PaymentInfo info = paymentByDetailId.get(d.getId());
            if (info != null && d.getArTransHeaderId() != null) {
                byHeader.merge(d.getArTransHeaderId(), info, ArTransHeaderService::mergePayment);
            }
        }
        Map<Long, PaymentInfo> result = new HashMap<>(paymentByDetailId);
        for (ArTransDetails d : closedDetails) {
            PaymentInfo info = d.getArTransHeaderId() == null ? null : byHeader.get(d.getArTransHeaderId());
            if (info != null) {
                result.put(d.getId(), info);
            }
        }
        return result;
    }

    private static PaymentInfo mergePayment(PaymentInfo a, PaymentInfo b) {
        Set<String> numbers = new LinkedHashSet<>(a.documentNumbers());
        numbers.addAll(b.documentNumbers());
        Instant latest = a.paymentDate() == null ? b.paymentDate()
                : b.paymentDate() == null ? a.paymentDate()
                : (b.paymentDate().isAfter(a.paymentDate()) ? b.paymentDate() : a.paymentDate());
        return new PaymentInfo(latest, numbers);
    }

    private Map<Long, PaymentInfo> loadPaymentInfo(Long cid, List<Long> detailIds) {
        Map<Long, PaymentInfo> result = new HashMap<>();
        for (int from = 0; from < detailIds.size(); from += AGED_QUERY_BATCH) {
            List<Long> batch = detailIds.subList(from, Math.min(from + AGED_QUERY_BATCH, detailIds.size()));
            List<ClearingPaymentRefDTO> refs = new ArrayList<>(arTransDetailsRepo.findClearingPaymentRefs(cid, batch));
            refs.addAll(apTransDetailsRepo.findClearingPaymentRefs(cid, batch));
            for (ClearingPaymentRefDTO ref : refs) {
                Instant paymentDate = ref.getDocDate() != null ? ref.getDocDate() : ref.getPostingDate();
                result.merge(ref.getReferenceItemId(),
                        new PaymentInfo(paymentDate, ref.getDocumentNumber() == null ? Set.of() : Set.of(ref.getDocumentNumber())),
                        (a, b) -> {
                            Set<String> numbers = new LinkedHashSet<>(a.documentNumbers());
                            numbers.addAll(b.documentNumbers());
                            Instant latest = a.paymentDate() == null ? b.paymentDate()
                                    : b.paymentDate() == null ? a.paymentDate()
                                    : (b.paymentDate().isAfter(a.paymentDate()) ? b.paymentDate() : a.paymentDate());
                            return new PaymentInfo(latest, numbers);
                        });
            }
        }
        return result;
    }

    private ArAgedTrialBalanceReportDTO newAgedRow(ArTransHeader document, ArTransDetails accountDetails, String paymentStatus,
                                                   Map<Long, Invoice> invoiceMap, Map<Long, ArTransHeader> invoiceHeaderMap) {
        var resultLine = new ArAgedTrialBalanceReportDTO();
        resultLine.setDocumentNumber(document.getDocumentNumber());
        if (accountDetails.getInvoiceId() == null) {
            resultLine.setBillingDate(document.getDocDate());
            resultLine.setDescription(document.getDescription());
        } else {
            Invoice invoice = invoiceMap.get(accountDetails.getInvoiceId());
            if (invoice != null) {
                resultLine.setInvoiceNumber(invoice.getInvoiceNumber());
                ArTransHeader invoiceHeader = invoiceHeaderMap.get(invoice.getTransHeaderId());
                if (invoiceHeader != null) {
                    resultLine.setBillingDate(invoiceHeader.getDocDate());
                    resultLine.setDescription(invoiceHeader.getDescription());
                }
            }
        }
        resultLine.setCustomerId(document.getCustomerId());
        resultLine.setAccountId(accountDetails.getAccountId());
        resultLine.setPostingDate(document.getPostingDate());
        resultLine.setInvoiceId(accountDetails.getInvoiceId());
        resultLine.setPaymentStatus(paymentStatus);
        return resultLine;
    }

    // Xếp số tiền của 1 dòng chi tiết vào cột tuổi nợ theo ngày đến hạn của chính dòng đó
    private void addToAgingBucket(ArAgedTrialBalanceReportDTO row, ArTransDetails detail, Instant toDate, ZoneId zone) {
        BigDecimal amount = detail.getLocalAmount() == null ? BigDecimal.ZERO : detail.getLocalAmount();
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
            row.setInDueAmount(row.getInDueAmount().add(amount));            // nợ trong hạn
        } else if (diffDay == 0) {
            row.setDueAmount(row.getDueAmount().add(amount));                // nợ đến hạn
        } else if (diffDay <= 30) {
            row.setOverDue1_30Amount(row.getOverDue1_30Amount().add(amount)); // quá hạn 1-30 ngày
        } else if (diffDay <= 60) {
            row.setOverDue31_60Amount(row.getOverDue31_60Amount().add(amount)); // quá hạn 31-60 ngày
        } else {
            row.setOverDueOver60Amount(row.getOverDueOver60Amount().add(amount)); // quá hạn trên 60 ngày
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

        return (int) ChronoUnit.DAYS.between(
                toLocalDate(dueDate, zone),
                toLocalDate(toDate, zone)
        );
    }

    public List<SalesInvoiceListReportDTO> listInvoiceReport(Long cid, String uid, Instant fromDate, Instant toDate, Instant fromDateInvoice, Instant toDateInvoice) {
        var company = erpMdModuleService.listCompanyInfo(cid, uid);

        var result = new ArrayList<SalesInvoiceListReportDTO>();

        var listCustomer = erpMdModuleService.listCustomer(cid, uid);

        var listAccount = erpMdModuleService.getAllAccountByCid(cid, uid);

        var listTaxCoa = erpMdModuleService.listTaxCoa(cid, uid);

        var listTax = erpMdModuleService.listTax(cid, uid);

//        if (toDate != null) {
//            toDate = toDate.plus(1, ChronoUnit.DAYS);
//        }

        //remove account null in listTaxCoa
        listTaxCoa.removeIf(x -> x.getSaleAccountId() == null);

        Map<Long, List<TaxCoaDTO>> listTaxCoasMap = listTaxCoa.stream().collect(Collectors.groupingBy(TaxCoaDTO::getTaxId));

        listTax.removeIf(x -> x.getTaxType() != Constants.TAX_TYPE.output.v());

        listTax.sort(Comparator.comparing(TaxDTO::getTaxCode));

        var listTaxIds = new ArrayList<Long>();
        for (var tax : listTax) {
            listTaxIds.add(tax.getId());
        }

        List<Long> srcApp = List.of(Constants.MODULE_ID.AR.v());
        var listDocumentInvoice = invoiceRepo.listByArListOfDocumentReport(cid, fromDate, toDate, fromDateInvoice, toDateInvoice, srcApp);

        if (listDocumentInvoice.size() == 0) {
            throw new BusinessException(Constants.ValidationCode.no_data_in_period);
        }

        List<Long> tranHeaderIdOfAR = listDocumentInvoice.stream().filter(l -> l.getSrcApp().equals(Constants.MODULE_ID.AR.v())).map(Invoice::getTransHeaderId).collect(Collectors.toList());
        List<ArTransHeader> arTransHeaders = repo.findAllByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, tranHeaderIdOfAR);
        Map<Long, ArTransHeader> arTransHeaderMap = arTransHeaders.stream().collect(Collectors.toMap(ArTransHeader::getId, Function.identity()));

        List<ArTransDetails> arTransDetailsList = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdInAndStatus(cid, tranHeaderIdOfAR, Constants.ENTITY_ACTIVE);
        Map<Long, List<ArTransDetails>> apTransDetailsListMap = arTransDetailsList.stream().collect(Collectors.groupingBy(ArTransDetails::getArTransHeaderId));


        List<Long> tranHeaderIdOfGL = listDocumentInvoice.stream().filter(l -> l.getSrcApp().equals(Constants.MODULE_ID.GL.v())).map(Invoice::getTransHeaderId).collect(Collectors.toList());
        List<GlTransHeader> glTransHeaders = glTransHeaderRepo.findAllByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, tranHeaderIdOfGL);
        Map<Long, GlTransHeader> glTransHeaderMap = glTransHeaders.stream().collect(Collectors.toMap(GlTransHeader::getId, Function.identity()));

        List<GlTransDetails> glTransDetailsList = glTransDetailsRepo.findAllByCompanyIdAndGlTransHeaderIdInAndStatus(cid, tranHeaderIdOfGL, Constants.ENTITY_ACTIVE);
        Map<Long, List<GlTransDetails>> glTransDetailsListMap = glTransDetailsList.stream().collect(Collectors.groupingBy(GlTransDetails::getGlTransHeaderId));

        Map<Long, List<SalesInvoiceListReportDTO>> resultByTax = new HashMap<>();

        for (var taxId : listTaxIds) {
            resultByTax.put(taxId, new ArrayList<>());
            for (Invoice invoice : listDocumentInvoice) {
                if (invoice.getSrcApp().equals(Constants.MODULE_ID.GL.v()) && invoice.getTransHeaderId() != null && invoice.getTaxType().equals(Constants.TAX_TYPE.output.v())) {
                    GlTransHeader glTransHeader = glTransHeaderMap.get(invoice.getTransHeaderId());
                    if (glTransHeader != null && glTransHeader.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
                        var listDetails = glTransDetailsListMap.get(invoice.getTransHeaderId());
                        if (ObjectUtils.isEmpty(listDetails)) continue;

                        Map<Long, List<GlTransDetails>> glTransDetailsMap = listDetails.stream().filter(g -> g.getTaxId() != null && g.getTaxId().equals(taxId)).collect(Collectors.groupingBy(GlTransDetails::getTaxId));
                        glTransDetailsMap.forEach((keyTaxId, detailsList) -> {
                            var resultLine = new SalesInvoiceListReportDTO();
                            resultLine.setInvoiceSign(invoice.getInvoiceSign());
                            resultLine.setInvoiceFormat(invoice.getInvoiceFormat());
                            resultLine.setTransHeaderId(glTransHeader.getId());
                            resultLine.setDocumentNumber(glTransHeader.getDocumentNumber());
                            resultLine.setInvoiceNumber(invoice.getInvoiceNumber());
                            resultLine.setInvoiceDate(invoice.getInvoiceDate());
                            resultLine.setNoted(glTransHeader.getDescription());

                            if (glTransHeader.getObjectId() != null) {
                                var customer = listCustomer.stream().filter(x -> x.getId().equals(glTransHeader.getObjectId())).findFirst();
                                resultLine.setCustomerId(glTransHeader.getObjectId());
                                resultLine.setSalesPersonName(customer.get().getAccountName());
                                resultLine.setSalesPersonTaxCode(customer.get().getTaxCode());
                                resultLine.setAddress(customer.get().getAddress1() != null ? customer.get().getAddress1() : customer.get().getAddress2());
                            }
                            resultLine.setTaxId(keyTaxId);

                            BigDecimal revenueNonTax = BigDecimal.ZERO;
                            BigDecimal gtgtHaveDeduct = BigDecimal.ZERO;
                            for (var itemDetail : detailsList) {
                                var revenueAccount = listAccount.stream().filter(x -> x.getId().equals(itemDetail.getAccountId())).findFirst();
                                if (!revenueAccount.isPresent() || itemDetail.getTaxId() == null) {
                                    continue;
                                }

                                Boolean isTax = isTax(listTaxCoasMap, itemDetail.getTaxId(), itemDetail.getAccountId());
                                BigDecimal localAmount = itemDetail.getLocalAmount().negate();

                                if (!isTax && itemDetail.getTaxId() != null) {
                                    revenueNonTax = revenueNonTax.add(localAmount);
                                }

                                if (isTax && itemDetail.getTaxId() != null) {
                                    gtgtHaveDeduct = gtgtHaveDeduct.add(localAmount);
                                }

                                resultLine.setTaxId(itemDetail.getTaxId());

                                if (itemDetail.getTaxId() != null) {
                                    listTax.stream()
                                            .filter(t -> taxId.equals(t.getId()))
                                            .findFirst()
                                            .ifPresent(tax -> {
                                                resultLine.setTaxCode(tax.getTaxCode());
                                                resultLine.setTaxName(tax.getTaxName());
                                                if (tax.getNotTaxable() == null || !tax.getNotTaxable()) {
                                                    resultLine.setTaxRate(tax.getRate());
                                                }
                                            });
                                }
                            }
                            resultLine.setRevenueNonTax(revenueNonTax);
                            resultLine.setGtgtHaveDeducted(gtgtHaveDeduct);
                            resultLine.setTotalAmount(revenueNonTax.add(gtgtHaveDeduct));
                            List<SalesInvoiceListReportDTO> listContain = resultByTax.containsKey(keyTaxId) ? resultByTax.get(keyTaxId) : new ArrayList<>();
                            boolean exists = listContain.stream()
                                    .anyMatch(x -> Objects.equals(x.getInvoiceNumber(), resultLine.getInvoiceNumber())
                                            && Objects.equals(x.getCustomerId(), resultLine.getCustomerId())
                                            && Objects.equals(x.getTaxId(), resultLine.getTaxId())
                                            && Objects.equals(x.getTransHeaderId(), resultLine.getTransHeaderId()));

                            if (!exists) {
                                listContain.add(resultLine);
                            }
                            resultByTax.put(keyTaxId, listContain);
                        });
                    }
                } else if (invoice.getSrcApp().equals(Constants.MODULE_ID.AR.v()) && invoice.getTransHeaderId() != null && invoice.getTaxType().equals(Constants.TAX_TYPE.output.v())) {
                    ArTransHeader arTransHeader = arTransHeaderMap.get(invoice.getTransHeaderId());

                    if (arTransHeader != null && arTransHeader.getTransStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v()) && !arTransHeader.getCancelStatus().equals(Constants.CANCEL_STATUS_CANCEL) && !arTransHeader.getCancelStatus().equals(Constants.CANCEL_STATUS_OPEN)) {
                        var listDetails = apTransDetailsListMap.get(invoice.getTransHeaderId());
                        if (ObjectUtils.isEmpty(listDetails)) continue;

                        Map<Long, List<ArTransDetails>> arTransDetailsMap = listDetails.stream().filter(g -> g.getTaxId() != null && g.getTaxId().equals(taxId)).collect(Collectors.groupingBy(ArTransDetails::getTaxId));

                        arTransDetailsMap.forEach((keyTaxId, detailsList) -> {
                            var resultLine = new SalesInvoiceListReportDTO();
                            resultLine.setTransHeaderId(arTransHeader.getId());
                            resultLine.setDocumentNumber(arTransHeader.getDocumentNumber());
                            resultLine.setInvoiceNumber(invoice.getInvoiceNumber());
                            resultLine.setInvoiceDate(invoice.getInvoiceDate());
                            resultLine.setInvoiceSign(invoice.getInvoiceSign());
                            resultLine.setInvoiceFormat(invoice.getInvoiceFormat());
                            resultLine.setNoted(arTransHeader.getDescription());
                            resultLine.setArDocType(arTransHeader.getArDocType());
                            resultLine.setCustomerId(arTransHeader.getCustomerId());
                            Long customerId = invoice.getPartnerIssueId() != null
                                    ? invoice.getPartnerIssueId()
                                    : arTransHeader.getCustomerId();

                            if (customerId != null) {
                                var customer = listCustomer.stream()
                                        .filter(x -> x.getId().equals(customerId))
                                        .findFirst()
                                        .orElse(new CustomerDTO());

//                                resultLine.setCustomerId(customerId);
                                resultLine.setSalesPersonName(customer.getAccountName());
                                resultLine.setSalesPersonTaxCode(customer.getTaxCode());
                                resultLine.setAddress(customer.getAddress1() != null ? customer.getAddress1() : customer.getAddress2());
                            }

                            BigDecimal revenueNonTax = BigDecimal.ZERO;
                            BigDecimal gtgtHaveDeduct = BigDecimal.ZERO;
                            for (var itemDetail : detailsList) {
                                var revenueAccount = listAccount.stream().filter(x -> x.getId().equals(itemDetail.getAccountId())).findFirst();
                                if (!revenueAccount.isPresent()) {
                                    continue;
                                }

                                Boolean isTax = isTax(listTaxCoasMap, itemDetail.getTaxId(), itemDetail.getAccountId());
                                BigDecimal localAmount = itemDetail.getLocalAmount().negate();
//                                BigDecimal localAmount = itemDetail.getLocalAmount().abs();

                                if (!isTax && itemDetail.getTaxId() != null) {
                                    revenueNonTax = revenueNonTax.add(localAmount);
                                }
                                if (isTax && itemDetail.getTaxId() != null) {
                                    gtgtHaveDeduct = gtgtHaveDeduct.add(localAmount);
                                }

                                resultLine.setTaxId(itemDetail.getTaxId());

                                if (itemDetail.getTaxId() != null) {
                                    listTax.stream()
                                            .filter(t -> taxId.equals(t.getId()))
                                            .findFirst()
                                            .ifPresent(tax -> {
                                                resultLine.setTaxCode(tax.getTaxCode());
                                                resultLine.setTaxName(tax.getTaxName());
                                                if (tax.getNotTaxable() == null || !tax.getNotTaxable()) {
                                                    resultLine.setTaxRate(tax.getRate());
                                                }
                                            });
                                }
                            }

                            resultLine.setTaxId(keyTaxId);
                            resultLine.setRevenueNonTax(revenueNonTax);
                            resultLine.setGtgtHaveDeducted(gtgtHaveDeduct);
                            resultLine.setTotalAmount(revenueNonTax.add(gtgtHaveDeduct));

                            List<SalesInvoiceListReportDTO> listContain = resultByTax.containsKey(keyTaxId) ? resultByTax.get(keyTaxId) : new ArrayList<>();
                            boolean exists = listContain.stream()
                                    .anyMatch(x -> Objects.equals(x.getInvoiceNumber(), resultLine.getInvoiceNumber())
                                            && Objects.equals(x.getCustomerId(), resultLine.getCustomerId())
                                            && Objects.equals(x.getTaxId(), resultLine.getTaxId())
                                            && Objects.equals(x.getTransHeaderId(), resultLine.getTransHeaderId()));

                            if (!exists) {
                                listContain.add(resultLine);
                            }
                            resultByTax.put(keyTaxId, listContain);
                        });

                    }
                }
            }
        }

        resultByTax.forEach((taxId, listResult) -> {
            var sumRevenueAmount = BigDecimal.ZERO;
            var sumGTGTAmount = BigDecimal.ZERO;
            AtomicInteger level = new AtomicInteger();

            listResult.sort(
                    Comparator.comparing(
                            SalesInvoiceListReportDTO::getInvoiceDate,
                            Comparator.nullsLast(Instant::compareTo)
                    )
            );

            for (var resultLine : listResult) {
                level.getAndIncrement();
                resultLine.setLevel(level.get());
                sumRevenueAmount = sumRevenueAmount.add(resultLine.getRevenueNonTax());
                sumGTGTAmount = sumGTGTAmount.add(resultLine.getGtgtHaveDeducted());
                if (!Objects.equals(resultLine.getCustomerId(), null)) {
                    result.add(resultLine);
                }
            }

            if (level.getAndIncrement() == 0) {
                SalesInvoiceListReportDTO resultLine = new SalesInvoiceListReportDTO();
                resultLine.setTaxId(taxId);
                if (!Objects.equals(resultLine.getCustomerId(), null)) {
                    result.add(resultLine);
                }
            }


            SalesInvoiceListReportDTO resultLine = new SalesInvoiceListReportDTO();
            resultLine.setLevel(0);
            resultLine.setRevenueNonTax(sumRevenueAmount);
            resultLine.setGtgtHaveDeducted(sumGTGTAmount);
            resultLine.setTaxId(taxId);
            if (!Objects.equals(resultLine.getCustomerId(), null)) {
                result.add(resultLine);
            }
        });

        return result;
    }

    private Boolean isTax(Map<Long, List<TaxCoaDTO>> listTaxCoasMap, Long taxId, Long accountId) {
        List<Long> accountPurchases = listTaxCoasMap.containsKey(taxId) ? listTaxCoasMap.get(taxId).stream().map(TaxCoaDTO::getSaleAccountId).collect(Collectors.toList()) : new ArrayList<>();
        return !accountPurchases.isEmpty() && accountPurchases.contains(accountId);
    }

    public List<SalesInvoiceListReportDTO> salesInvoiceListReport(Long cid, String uid, Instant fromDate, Instant toDate) {

        var result = new ArrayList<SalesInvoiceListReportDTO>();

        var listCustomer = erpMdModuleService.listCustomer(cid, uid);

        var listAccount = erpMdModuleService.listAccountIds(cid, uid, "1");

        var listTaxCoa = erpMdModuleService.listTaxCoa(cid, uid);

        var listTax = erpMdModuleService.listTax(cid, uid);

        //remove account null in listTaxCoa
        listTaxCoa.removeIf(x -> x.getSaleAccountId() == null);

        listTax.removeIf(x -> x.getTaxType() != Constants.TAX_TYPE.output.v());

        listTax.sort(Comparator.comparing(TaxDTO::getTaxCode));

//        if (toDate != null) {
//            toDate = toDate.plus(1, ChronoUnit.DAYS);
//        }

        var listTaxIds = new ArrayList<Long>();
        for (var tax : listTax) {
            listTaxIds.add(tax.getId());
        }

        var listDocument = repo.SalesInvoiceListReport(cid, fromDate, toDate, listTaxIds);

        if (listDocument.size() == 0) {
            throw new BusinessException(Constants.ValidationCode.no_data_in_period);
        }

        for (var taxId : listTaxIds) {

            var listDocumentReport = listDocument.stream().filter(x -> x.get("taxId").equals(taxId)).collect(Collectors.toList());
            //sort listDocumentReport by invoiceDate then invoiceNumber
            listDocumentReport.sort(Comparator.comparing(x -> x.get("invoiceDate").toString()));
            var level = 0;
            var sumRevenueAmount = BigDecimal.ZERO;

            var sumGTGTAmount = BigDecimal.ZERO;

            for (var document : listDocumentReport) {

                var customer = listCustomer.stream().filter(x -> x.getId().equals(document.get("customerId"))).findFirst();

                Long arTransHeaderId = Long.parseLong(document.get("arTransHeaderId").toString());

                var listDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, arTransHeaderId, Constants.ENTITY_ACTIVE);

                var resultLine = new SalesInvoiceListReportDTO();

                level++;
                resultLine.setLevel(level);
                resultLine.setArTransHeaderId(arTransHeaderId);
                resultLine.setDocumentNumber(document.get("documentNumber").toString());
                if (document.get("invoiceNumber") != null) {
                    resultLine.setInvoiceNumber(document.get("invoiceNumber").toString());
                }
                if (document.get("invoiceFormat") != null) {
                    resultLine.setInvoiceFormat(document.get("invoiceFormat").toString());
                }
                if (document.get("invoiceSign") != null) {
                    resultLine.setInvoiceSign(document.get("invoiceSign").toString());
                }
                resultLine.setInvoiceDate((Instant) document.get("invoiceDate"));
                resultLine.setCustomerId(Long.parseLong(document.get("customerId").toString()));
                resultLine.setSalesPersonName(customer.get().getAccountName());
                resultLine.setSalesPersonTaxCode(customer.get().getTaxCode());
                if (document.get("noted") != null) {
                    resultLine.setNoted(document.get("noted").toString());
                }
                resultLine.setTaxId(Long.parseLong(document.get("taxId").toString()));

                for (var itemDetail : listDetails) {
                    var revenueAccount = listAccount.stream().filter(x -> x.getId().equals(itemDetail.getAccountId())).findFirst();
                    if (revenueAccount.isPresent()) {
                        resultLine.setRevenueNonTax(resultLine.getRevenueNonTax().add(itemDetail.getLocalAmount()));
                        sumRevenueAmount = sumRevenueAmount.add(itemDetail.getLocalAmount());
                    }

                    var taxAccount = listTaxCoa.stream().filter(x -> x.getSaleAccountId().equals(itemDetail.getAccountId())).findFirst();
                    if (taxAccount.isPresent()) {
                        resultLine.setGtgtHaveDeducted(resultLine.getGtgtHaveDeducted().add(itemDetail.getLocalAmount()));
                        sumGTGTAmount = sumGTGTAmount.add(itemDetail.getLocalAmount());
                    }
                }

                resultLine.setRevenueNonTax(resultLine.getRevenueNonTax().multiply(BigDecimal.valueOf(-1)));
                resultLine.setGtgtHaveDeducted(resultLine.getGtgtHaveDeducted().multiply(BigDecimal.valueOf(-1)));
                result.add(resultLine);
            }

            if (listDocumentReport.size() == 0) {
                SalesInvoiceListReportDTO resultLine = new SalesInvoiceListReportDTO();
                resultLine.setTaxId(taxId);
                result.add(resultLine);
            }

            SalesInvoiceListReportDTO resultLine = new SalesInvoiceListReportDTO();
            resultLine.setLevel(0);
            resultLine.setRevenueNonTax(sumRevenueAmount.multiply(BigDecimal.valueOf(-1)));
            resultLine.setGtgtHaveDeducted(sumGTGTAmount.multiply(BigDecimal.valueOf(-1)));
            resultLine.setTaxId(taxId);
            result.add(resultLine);
        }

        return result;
    }

    public List<ArTrialBalanceDetailReportDTO> trialBalanceDetailReport(Long cid, String uid, String customerIds, Long customerIdSlected, String accountIds, Instant fromDate, Instant toDate) {

        var result = new ArrayList<ArTrialBalanceDetailReportDTO>();

        Instant toDateFilter = toDate;

        var listCustomerIds = new ArrayList<Long>();
        var listCustomerIdsTemp = new HashSet<Long>();
        var listAccountIds = new ArrayList<Long>();
        var listAccountIdsTemp = new HashSet<Long>();
        var listPeriodIds = new ArrayList<Long>();
        var listBetweenPeriodIds = new ArrayList<Long>();
        var listBetweenFiscalYearIds = new ArrayList<Long>();

        if (toDateFilter != null) {
            toDateFilter = toDateFilter.plus(1, ChronoUnit.DAYS);
        }

        for (String customer : customerIds.split(",")) {
            listCustomerIds.add(Long.parseLong(customer));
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

        var listAccCusHistoryBefore = accountCustomerHistoryRepo.listTrialBalance(cid, listPeriodIds, listAccountIds, listCustomerIds);

        var listCustomer = erpMdModuleService.listCustomer(cid, uid);

        if (customerIdSlected.compareTo(0L) != 0) {
            listCustomerIdsTemp.add(customerIdSlected);
        } else if (listAccCusHistoryBefore.size() > 0) {
            listCustomerIdsTemp.addAll(listAccCusHistoryBefore.stream().map(AccountCustomerHistory::getCustomerId).collect(Collectors.toList()));
        } else if (listCustomerIds.size() > 0 && listCustomerIds.get(0) != 0) {
            listCustomerIdsTemp.addAll(listCustomerIds);
        } else {
            listCustomerIdsTemp.addAll(listCustomer.stream().map(CustomerDTO::getId).collect(Collectors.toList()));
        }

        if (listAccCusHistoryBefore.size() > 0) {
            listAccountIdsTemp.addAll(listAccCusHistoryBefore.stream().map(AccountCustomerHistory::getAccountId).collect(Collectors.toList()));
        } else {
            listAccountIdsTemp.addAll(listAccountIds);
        }

        var listArDocument = repo.listByArHeaderReport(cid, listCustomerIdsTemp, listBetweenFiscalYearIds, fromDate, toDateFilter);
        listArDocument.sort(Comparator.comparing(ArTransHeader::getDocumentNumber));
        //remove duplicate
        listArDocument = listArDocument.stream().collect(Collectors.collectingAndThen(Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(ArTransHeader::getDocumentNumber))), ArrayList::new));

        if (listAccountIdsTemp.size() == 0) {
            listAccountIdsTemp.addAll(listAccountIds);
        }

        List<ArTransDetails> listArDocumentDetails = arTransDetailsRepo.findAllByCompanyIdAndCustomerIdInAndAccountIdInAndStatus(cid, listCustomerIdsTemp, listAccountIdsTemp, Constants.ENTITY_ACTIVE);

//        for (var customerLine : listCustomerIdsTemp) {
        for (var accountLine : listAccountIdsTemp) {
            ArTrialBalanceDetailReportDTO resultLine = new ArTrialBalanceDetailReportDTO();
            var resultTemp = new ArrayList<ArTrialBalanceDetailReportDTO>();

            var sumDebitAmount = BigDecimal.ZERO;
            var sumCreditAmount = BigDecimal.ZERO;
            var sumOpenDebitAmount = BigDecimal.ZERO;
            var sumOpenCreditAmount = BigDecimal.ZERO;
            var sumCloseDebitAmount = BigDecimal.ZERO;
            var sumCloseCreditAmount = BigDecimal.ZERO;

            for (var customerLine : listCustomerIdsTemp) {
                for (var beforeFromPeriod : listBeforeFromPeriod) {
                    if (fromPeriodDTO.getId() == null || fromPeriodDTO.getId().compareTo(beforeFromPeriod.getId()) != 0) {
                        var lineFromAccountCustomerHistory = accountCustomerHistoryRepo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, accountLine, beforeFromPeriod.getId(), customerLine, Constants.ENTITY_ACTIVE).orElse(null);
                        if (lineFromAccountCustomerHistory != null) {
                            if (lineFromAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                                sumOpenDebitAmount = sumOpenDebitAmount.add(lineFromAccountCustomerHistory.getEndBalance());
                            } else if (lineFromAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                                sumOpenCreditAmount = sumOpenCreditAmount.add(lineFromAccountCustomerHistory.getEndBalance());
                            }
                            break;
                        }
                    }
                }
                for (var beforeToPeriod : listBeforeToPeriod) {
                    var lineToAccountCustomerHistory = accountCustomerHistoryRepo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, accountLine, beforeToPeriod.getId(), customerLine, Constants.ENTITY_ACTIVE).orElse(null);
                    if (lineToAccountCustomerHistory != null) {
                        if (lineToAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                            sumCloseDebitAmount = sumCloseDebitAmount.add(lineToAccountCustomerHistory.getEndBalance());
                        } else if (lineToAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                            sumCloseCreditAmount = sumCloseCreditAmount.add(lineToAccountCustomerHistory.getEndBalance());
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
            listArDocument.sort(Comparator.comparing(ArTransHeader::getPostingDate));
            List<ArTransDetails> arDocumentDetails = listArDocumentDetails.stream().filter(x -> x.getAccountId().compareTo(accountLine) == 0).collect(Collectors.toList());

            for (var arDocument : listArDocument) {
                var glDocument = glTransHeaderRepo.findByCompanyIdAndDocumentNumberAndStatus(cid, arDocument.getDocumentNumber(), Constants.ENTITY_ACTIVE).orElse(null);
                if (glDocument != null) {
                    var offsetDocument = offsettingHeaderRepo.findByCompanyIdAndTransHeaderIdAndStatusAndOffsetStatus(cid, glDocument.getId(), Constants.ENTITY_ACTIVE, Constants.ENTITY_ACTIVE).orElse(null);
                    if (offsetDocument != null) {
                        List<OffsettingAccountItem> listOffsetDebitDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(cid, offsetDocument.getId(), arDocumentDetails.stream().map(ArTransDetails::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);
                        List<OffsettingAccountItem> listOffsetCreditDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(cid, offsetDocument.getId(), arDocumentDetails.stream().map(ArTransDetails::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);

                        //Get another offset document
                        if (listOffsetDebitDocumentDetails.size() == 0 && listOffsetCreditDocumentDetails.size() == 0) {
                            var apDocument = apTransHeaderRepo.findByCompanyIdAndDocumentNumberAndStatus(cid, arDocument.getDocumentNumber(), Constants.ENTITY_ACTIVE).orElse(null);

                            if (apDocument != null) {
                                var apDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, apDocument.getId(), Constants.ENTITY_ACTIVE);

                                List<ApTransDetails> apAccountDetails = apDetails.stream().filter(x -> x.getAccountId().compareTo(accountLine) == 0).collect(Collectors.toList());

                                listOffsetDebitDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(cid, offsetDocument.getId(), apAccountDetails.stream().map(ApTransDetails::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);

                                listOffsetCreditDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(cid, offsetDocument.getId(), apAccountDetails.stream().map(ApTransDetails::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);
                            }

                            if (listOffsetDebitDocumentDetails.size() == 0 && listOffsetCreditDocumentDetails.size() == 0) {
                                var arDocumentOther = repo.findAllByCompanyIdAndDocumentNumberAndStatus(cid, arDocument.getDocumentNumber(), Constants.ENTITY_ACTIVE).stream().findFirst().orElse(null);

                                if (arDocumentOther != null) {
                                    var arDetailsOther = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, arDocumentOther.getId(), Constants.ENTITY_ACTIVE);

                                    List<ArTransDetails> arAccountDetails = arDetailsOther.stream().filter(x -> x.getAccountId().compareTo(accountLine) == 0).collect(Collectors.toList());

                                    listOffsetDebitDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(cid, offsetDocument.getId(), arAccountDetails.stream().map(ArTransDetails::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);

                                    listOffsetCreditDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(cid, offsetDocument.getId(), arAccountDetails.stream().map(ArTransDetails::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);
                                }
                            }
                        }

                        for (var offsetCreditDocumentDetail : listOffsetCreditDocumentDetails) {
                            var descriptionDetail = arDocumentDetails.stream().filter(x -> x.getId().compareTo(offsetCreditDocumentDetail.getReferenceCreditId()) == 0).findFirst().orElse(new ArTransDetails());
                            resultLine = new ArTrialBalanceDetailReportDTO();
                            resultLine.setDocumentNumber(arDocument.getDocumentNumber());
                            resultLine.setPostingDate(arDocument.getPostingDate());
                            resultLine.setDescription(descriptionDetail.getDescription());
                            sumCreditAmount = sumCreditAmount.add(offsetCreditDocumentDetail.getLocalAmount());
                            resultLine.setCreditAmount(offsetCreditDocumentDetail.getLocalAmount());
                            resultLine.setOffsetAccountId(offsetCreditDocumentDetail.getDebitAcct());
                            resultLine.setCustomerId(arDocument.getCustomerId());
                            resultLine.setAccountId(accountLine);
                            resultTemp.add(resultLine);
                        }
                        for (var offsetDebitDocumentDetail : listOffsetDebitDocumentDetails) {
                            var descriptionDetail = arDocumentDetails.stream().filter(x -> x.getId().compareTo(offsetDebitDocumentDetail.getReferenceDebitId()) == 0).findFirst().orElse(new ArTransDetails());
                            resultLine = new ArTrialBalanceDetailReportDTO();
                            resultLine.setDocumentNumber(arDocument.getDocumentNumber());
                            resultLine.setPostingDate(arDocument.getPostingDate());
                            resultLine.setDescription(descriptionDetail.getDescription());
                            sumDebitAmount = sumDebitAmount.add(offsetDebitDocumentDetail.getLocalAmount());
                            resultLine.setDebitAmount(offsetDebitDocumentDetail.getLocalAmount());
                            resultLine.setOffsetAccountId(offsetDebitDocumentDetail.getCreditAcct());
                            resultLine.setCustomerId(arDocument.getCustomerId());
                            resultLine.setAccountId(accountLine);
                            resultTemp.add(resultLine);
                        }
                    }
                }
            }

            //Set Tong so phat sinh
            resultLine = new ArTrialBalanceDetailReportDTO();
            resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v());
            resultLine.setDebitAmount(sumDebitAmount);
            resultLine.setCreditAmount(sumCreditAmount);
            resultLine.setAccountId(accountLine);
            resultTemp.add(resultLine);

            //Set So du cuoi thang
            resultLine = new ArTrialBalanceDetailReportDTO();
            resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v());
            resultLine.setDebitAmount(sumCloseDebitAmount);
            resultLine.setCreditAmount(sumCloseCreditAmount);
            resultLine.setAccountId(accountLine);
            resultTemp.add(resultLine);

            if (sumOpenDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumOpenCreditAmount.compareTo(BigDecimal.ZERO) != 0 || sumDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCreditAmount.compareTo(BigDecimal.ZERO) != 0 || sumCloseDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCloseCreditAmount.compareTo(BigDecimal.ZERO) != 0) {
                result.addAll(resultTemp);
            }
        }
//        }

//        result.sort(Comparator.comparing(ArTrialBalanceDetailReportDTO::getAccountId));
        return result;
    }

    public List<ArTrialBalanceDetailReportDTO> trialBalanceDetailReportV2(Long cid, String uid, String customerIds, Long customerIdSlected, String accountIds, String offsetAccountIds, String search, Instant fromDate, Instant toDate) {

        // search: lọc theo description HOẶC invoiceNumber (chứa chuỗi, không phân biệt hoa/thường).
        // Rỗng/null -> không lọc theo search (giữ hành vi cũ). Mirror
        // ApTransHeaderService.trialBalanceReport (AP).
        String searchLower = (search == null || search.isBlank()) ? null : search.trim().toLowerCase();

        var response = new ArrayList<ArTrialBalanceDetailReportDTO>();

        Instant toDateFilter = DateTimeUtils.getLastDayOfMonth(toDate);

        var listCustomerIds = new ArrayList<Long>();
        var listCustomerIdsTemp = new HashSet<Long>();
        var listAccountIds = new ArrayList<Long>();
        var listAccountIdsTemp = new HashSet<Long>();
        // Danh sách tài khoản đối ứng dùng để lọc: chỉ giữ lại các dòng chứng từ có tài khoản đối
        // ứng (offsetAccountId, xem line.setOffsetAccountId ở dưới) nằm trong list này. Rỗng/không
        // truyền -> không lọc theo tài khoản đối ứng (giữ hành vi cũ). Mirror
        // accountsReceivablePaymentsReportVer3.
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

        var listCustomer = erpMdModuleService.getAllCustomerByCid(cid, uid);

        try {
            if (customerIds != null && !customerIds.isBlank()) {
                listCustomerIds.addAll(
                        Arrays.stream(customerIds.split(","))
                                .map(String::trim)
                                .filter(s -> !s.isEmpty())
                                .map(Long::parseLong)
                                .toList()
                );
            }
        } catch (Exception e) {
            listCustomerIds.clear();
        }

        /* fallback */
        if (listCustomerIds.isEmpty() && listCustomer != null && !listCustomer.isEmpty()) {
            listCustomerIds.addAll(
                    listCustomer.stream()
                            .map(CustomerDTO::getId)
                            .toList()
            );
        }

        var listAccount = erpMdModuleService
                .listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.customer.v());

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

        var listAllPeriod = erpMdModuleService.getAllPeriodDTO(cid, uid);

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

        var listAccCusHistoryBefore = accountCustomerHistoryRepo.listTrialBalance(cid, listPeriodIds, listAccountIds, listCustomerIds);

        if (customerIdSlected.compareTo(0L) != 0) {
            listCustomerIdsTemp.add(customerIdSlected);
        } else if (!listAccCusHistoryBefore.isEmpty()) {
            listCustomerIdsTemp.addAll(listAccCusHistoryBefore.stream().map(AccountCustomerHistory::getCustomerId).toList());
        } else if (!listCustomerIds.isEmpty() && listCustomerIds.getFirst() != 0) {
            listCustomerIdsTemp.addAll(listCustomerIds);
        } else {
            listCustomerIdsTemp.addAll(listCustomer.stream().map(CustomerDTO::getId).toList());
        }

        if (!listAccCusHistoryBefore.isEmpty()) {
            listAccountIdsTemp.addAll(listAccCusHistoryBefore.stream().map(AccountCustomerHistory::getAccountId).toList());
        } else {
            listAccountIdsTemp.addAll(listAccountIds);
        }

        var listReport = offsettingItemRepo.getListReportAr(cid, listCustomerIdsTemp, listAccountIdsTemp, listBetweenFiscalYearIds, fromDate, toDateFilter);
        List<Instant> docDates = listReport.stream().map(OffSettingItemReportAr::getDocumentDate).distinct().sorted().toList();
        Set<Long> referenceItemIds = new HashSet<>();

        for (OffSettingItemReportAr offSettingItemReportAr : listReport) {
            if (Objects.equals(offSettingItemReportAr.getDocumentNumber(), "PKT-202609-00102")) {
                log.info("abc");
            }
            referenceItemIds.add(offSettingItemReportAr.getReferenceCreditId());
            referenceItemIds.add(offSettingItemReportAr.getReferenceDebitId());
        }

        List<ArTransDetails> arTransDetails = arTransDetailsRepo.getByReport(cid, listAccountIds, docDates);
        Map<Long, ArTransDetails> arTransDetailsMap = arTransDetails.stream().collect(Collectors.toMap(ArTransDetails::getId, Function.identity()));

        List<GlTransDetails> glTransDetailsList = glTransDetailsRepo.findAllByCompanyIdAndStatusAndReferenceItemIdInOrIdIn(cid, Constants.ENTITY_ACTIVE, referenceItemIds, referenceItemIds);

        Map<Long, GlTransDetails> glTransDetailsMap = glTransDetailsList.stream().collect(Collectors.toMap(GlTransDetails::getId, Function.identity()));

        Set<Long> transHeaderIds = listReport.stream().map(OffSettingItemReportAr::getTransHeaderId).filter(Objects::nonNull).collect(Collectors.toSet());
        List<ArTransDetails> allDetailsForHeaders = transHeaderIds.isEmpty() ? Collections.emptyList() :
                arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdInAndStatus(cid, new ArrayList<>(transHeaderIds), Constants.ENTITY_ACTIVE);
        Map<Long, ArTransDetails> allDetailsById = allDetailsForHeaders.stream()
                .collect(Collectors.toMap(ArTransDetails::getId, Function.identity(), (a, b) -> a));

        // Map số tiền CÓ DẤU của dòng AR nguồn (documentNumber|accountId|recordType -> localAmount),
        // dùng để biết chứng từ có bị "hạch toán âm" hay không — mirror
        // accountsReceivablePaymentsReportVer3, xem resolveArOrGlSignedAmount()/signedArAmount().
        Map<String, BigDecimal> arSignedAmountMap = arTransDetailsRepo.getSignedAmountsByReport(cid, listAccountIds, docDates)
                .stream()
                .collect(Collectors.toMap(ApSignedAmountDTO::key, ApSignedAmountDTO::getLocalAmount, (a, b) -> a));

        // referenceCreditId/referenceDebitId của OffsettingAccountItem có thể là referenceItemId (bút
        // toán GL thuần, không có dòng ArTransDetails khớp) thay vì trực tiếp id của GlTransDetails —
        // cần map này để resolveArOrGlSignedAmount() tra được cả 2 trường hợp, xem GlSignedAmountResolver.
        Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType =
                GlSignedAmountResolver.buildRefItemIdRecordTypeMap(glTransDetailsList);

        Map<Long, List<OffSettingItemReportAr>> listReportGroupAccountId = listReport.stream().collect(Collectors.groupingBy(OffSettingItemReportAr::getAccountId));

        Map<String, AccountCustomerHistory> lineFromAccountCustomerMap = accountCustomerHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdAndCustomerIdInAndStatus(cid, listAccountIdsTemp.stream().collect(Collectors.toList()), fromPeriodDTO.getId(), listCustomerIdsTemp.stream().collect(Collectors.toList()), Constants.ENTITY_ACTIVE).stream().collect(Collectors.toMap(item -> ConstantsAccounting.genKeyAccount(item.getAccountId(), item.getCustomerId()), Function.identity()));

        // lấy các kỳ khác

        Map<String, List<AccountCustomerHistory>> lineFromAccountCustomerOthersMap = accountCustomerHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdInAndCustomerIdInAndStatus(cid, listAccountIdsTemp.stream().collect(Collectors.toList()), listBeforeFromPeriod.stream().map(p -> p.getId()).collect(Collectors.toList()), listCustomerIdsTemp.stream().collect(Collectors.toList()), Constants.ENTITY_ACTIVE).stream().collect(Collectors.groupingBy(item -> ConstantsAccounting.genKeyAccount(item.getAccountId(), item.getCustomerId())));

        for (var customerLine : listCustomerIdsTemp) {

            List<ArTrialBalanceDetailReportDTO> result = new ArrayList<>();

            BigDecimal openDebit = BigDecimal.ZERO;
            BigDecimal openCredit = BigDecimal.ZERO;

            for (var accountLine : listAccountIdsTemp) {

                var key = ConstantsAccounting.genKeyAccount(accountLine, customerLine);
                AccountCustomerHistory history = null;

                // Cộng dồn NET (debit + credit) rồi mới phân loại dấu — mirror
                // accountsReceivablePaymentsReportVer3 (xem sumOpenDebitAmount/sumOpenCreditAmount).
                // Trước đây openDebitBalance/openCreditBalance được cộng RIÊNG BIỆT vào openDebit/
                // openCredit; nếu 1 trong 2 field mang dấu âm (chứng từ "hạch toán âm" đã đóng vào
                // lịch sử kỳ trước) thì openCredit/openDebit bị âm theo, khiến endBalance tính sai
                // (double-count) ở phía dưới.
                BigDecimal sumAmount = BigDecimal.ZERO;
                if (lineFromAccountCustomerMap.containsKey(key)) {
                    history = lineFromAccountCustomerMap.get(key);
                    if (!history.isNew()) {
                        sumAmount = history.getOpenDebitBalance().add(history.getOpenCreditBalance());
                    }
                } else if (lineFromAccountCustomerOthersMap.containsKey(key)) {

                    var histories = lineFromAccountCustomerOthersMap.get(key);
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

            ArTrialBalanceDetailReportDTO openLine = new ArTrialBalanceDetailReportDTO();
            openLine.setCustomerId(customerLine);
            openLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.OPEN_BALANCE.v());
            openLine.setDebitAmount(openDebit);
            openLine.setCreditAmount(openCredit);
            result.add(openLine);

            BigDecimal sumDebitAmount = BigDecimal.ZERO;
            BigDecimal sumCreditAmount = BigDecimal.ZERO;

            for (var accountLine : listAccountIdsTemp) {

                List<OffSettingItemReportAr> offSettingItemReportArs =
                        listReportGroupAccountId.get(accountLine);
                if (offSettingItemReportArs == null) continue;

                for (OffSettingItemReportAr ar : offSettingItemReportArs) {

                    if (!customerLine.equals(ar.getCustomerId())) continue;

                    Long idTransArDebit = glTransDetailsMap.containsKey(ar.getReferenceDebitId())
                            ? glTransDetailsMap.get(ar.getReferenceDebitId()).getReferenceItemId()
                            : null;
                    Long customerDebit = idTransArDebit != null && arTransDetailsMap.containsKey(idTransArDebit)
                            ? arTransDetailsMap.get(idTransArDebit).getCustomerId()
                            : null;

                    Long idTransArCredit = glTransDetailsMap.containsKey(ar.getReferenceCreditId())
                            ? glTransDetailsMap.get(ar.getReferenceCreditId()).getReferenceItemId()
                            : null;
                    Long customerCredit = idTransArCredit != null && arTransDetailsMap.containsKey(idTransArCredit)
                            ? arTransDetailsMap.get(idTransArCredit).getCustomerId()
                            : null;

                    if (!isReportTrialBalance(ar, accountLine, customerDebit, customerCredit)) continue;
                    Long debitAcct = ar.getDebitAcct();
                    Long creditAcct = ar.getCreditAcct();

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
                        } else if (customerCredit != null && creditAcct.equals(accountLine) && customerCredit.equals(ar.getCustomerId())) {
                            offsetAccountId = creditAcct;
                        } else if (customerDebit != null && debitAcct.equals(accountLine) && customerDebit.equals(ar.getCustomerId())) {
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
                                debitAcct.equals(accountLine) ? ar.getReferenceCreditId() : ar.getReferenceDebitId(),
                                new GlTransDetails());
                        String descriptionCheck = glDescCheck.getDescription() == null ? ar.getDescription() : glDescCheck.getDescription();
                        boolean matchDescription = descriptionCheck != null && descriptionCheck.toLowerCase().contains(searchLower);
                        boolean matchInvoiceNumber = ar.getInvoiceNumber() != null && ar.getInvoiceNumber().toLowerCase().contains(searchLower);
                        if (!matchDescription && !matchInvoiceNumber) continue;
                    }

                    // Cộng dồn magnitude CÓ DẤU thật (không phải luôn cộng abs() như trước) — chứng từ
                    // "hạch toán âm" phải TRỪ khỏi sumCreditAmount/sumDebitAmount, nếu không endBalance
                    // (openDebit - openCredit + sumDebitAmount - sumCreditAmount) sẽ lệch khỏi số dư
                    // thực tế trên sổ chi tiết. Xem signedArAmount().
                    if (!debitAcct.equals(creditAcct)) {
                        if (creditAcct.equals(accountLine)) {
                            sumCreditAmount = sumCreditAmount.add(signedArAmount(arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ar.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_CREDIT,
                                    ar.getReferenceCreditId(), ar.getLocalAmount()));
                        } else if (debitAcct.equals(accountLine)) {
                            sumDebitAmount = sumDebitAmount.add(signedArAmount(arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ar.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_DEBIT,
                                    ar.getReferenceDebitId(), ar.getLocalAmount()));
                        }
                    } else {
                        // Chỉ được cộng vế THUỘC VỀ customerLine hiện tại (else-if loại trừ lẫn nhau) —
                        // trước đây khi customerCredit khớp thì cộng LUÔN CẢ debit theo referenceDebitId dù
                        // customerDebit có thể là customer KHÁC (double-count vào customer sai), đồng thời
                        // case chỉ customerDebit khớp (không có customerCredit) bị bỏ sót hoàn toàn —
                        // mirror fix ở ApTransHeaderService.trialBalanceReport (bug tương tự bên AP).
                        if (customerCredit != null && ar.getCreditAcct().equals(accountLine) && customerCredit.equals(ar.getCustomerId())) {
                            sumCreditAmount = sumCreditAmount.add(signedArAmount(arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ar.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_CREDIT,
                                    ar.getReferenceCreditId(), ar.getLocalAmount()));
                        } else if (customerDebit != null && ar.getDebitAcct().equals(accountLine) && customerDebit.equals(ar.getCustomerId())) {
                            sumDebitAmount = sumDebitAmount.add(signedArAmount(arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ar.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_DEBIT,
                                    ar.getReferenceDebitId(), ar.getLocalAmount()));
                        }
                    }
                }
            }

            // Số dư cuối kỳ đi lũy kế theo TỪNG dòng chứng từ hiển thị bên dưới (bắt đầu từ số dư đầu
            // kỳ đã chuẩn hoá ở trên), thay vì dùng công thức openDebit - openCredit + sumDebitAmount -
            // sumCreditAmount — mirror accountsReceivablePaymentsReportVer3 (sumDebitTopLine/
            // sumCreditTopLine). Công thức cộng dồn riêng chỉ đúng khi mọi chứng từ đều đúng bên Nợ/Có
            // gốc; với chứng từ "hạch toán âm" (dấu bị đảo), sumDebitAmount/sumCreditAmount đã mang dấu
            // thật nên trừ/cộng lại lần nữa vào openDebit/openCredit sẽ cộng dội (mirror bug đã fix ở
            // ApTransHeaderService.trialBalanceReport).
            BigDecimal runningBalance = openDebit.subtract(openCredit);
            for (var accountLine : listAccountIdsTemp) {

                List<OffSettingItemReportAr> offSettingItemReportArs =
                        listReportGroupAccountId.get(accountLine);
                if (offSettingItemReportArs == null) continue;

                for (OffSettingItemReportAr ar : offSettingItemReportArs) {

                    if (!customerLine.equals(ar.getCustomerId())) continue;

                    Long idTransArDebit = glTransDetailsMap.containsKey(ar.getReferenceDebitId())
                            ? glTransDetailsMap.get(ar.getReferenceDebitId()).getReferenceItemId()
                            : null;
                    Long customerDebit = idTransArDebit != null && arTransDetailsMap.containsKey(idTransArDebit)
                            ? arTransDetailsMap.get(idTransArDebit).getCustomerId()
                            : null;

                    Long idTransArCredit = glTransDetailsMap.containsKey(ar.getReferenceCreditId())
                            ? glTransDetailsMap.get(ar.getReferenceCreditId()).getReferenceItemId()
                            : null;
                    Long customerCredit = idTransArCredit != null && arTransDetailsMap.containsKey(idTransArCredit)
                            ? arTransDetailsMap.get(idTransArCredit).getCustomerId()
                            : null;

                    if (!isReportTrialBalance(ar, accountLine, customerDebit, customerCredit)) continue;

                    // Lọc theo tài khoản đối ứng (nếu có truyền listOffsetAccountIds) — xem giải thích
                    // ở vòng lặp tính sumDebitAmount/sumCreditAmount phía trên.
                    if (!listOffsetAccountIds.isEmpty()) {
                        Long debitAcctCheck = ar.getDebitAcct();
                        Long creditAcctCheck = ar.getCreditAcct();
                        Long offsetAccountId = null;
                        if (!debitAcctCheck.equals(creditAcctCheck)) {
                            if (creditAcctCheck.equals(accountLine)) {
                                offsetAccountId = debitAcctCheck;
                            } else if (debitAcctCheck.equals(accountLine)) {
                                offsetAccountId = creditAcctCheck;
                            }
                        } else if (customerCredit != null && creditAcctCheck.equals(accountLine) && customerCredit.equals(ar.getCustomerId())) {
                            offsetAccountId = creditAcctCheck;
                        } else if (customerDebit != null && debitAcctCheck.equals(accountLine) && customerDebit.equals(ar.getCustomerId())) {
                            offsetAccountId = debitAcctCheck;
                        }
                        if (!listOffsetAccountIds.contains(offsetAccountId)) continue;
                    }

                    ArTrialBalanceDetailReportDTO line = new ArTrialBalanceDetailReportDTO();
                    line.setCustomerId(customerLine);
                    line.setAccountId(accountLine);
                    line.setPostingDate(ar.getPostingDate());
                    line.setDocumentNumber(ar.getDocumentNumber());
                    line.setInvoiceNumber(ar.getInvoiceNumber());
                    line.setTransHeaderId(ar.getTransHeaderId());
                    line.setArDocType(ar.getArDocType());
                    Long debitAcct = ar.getDebitAcct();
                    Long offsetDetailId = debitAcct.equals(accountLine) ? idTransArCredit : idTransArDebit;
                    Long primaryDetailId = debitAcct.equals(accountLine) ? idTransArDebit : idTransArCredit;
                    Long resolvedRefId = null;

                    if (offsetDetailId != null) {
                        if (allDetailsById.containsKey(offsetDetailId)) {
                            ArTransDetails arDet = allDetailsById.get(offsetDetailId);
                            if (arDet != null && arDet.getReferenceItemId() != null) {
                                resolvedRefId = arDet.getReferenceItemId();
                            }
                        } else if (arTransDetailsMap.containsKey(offsetDetailId)) {
                            ArTransDetails arDet = arTransDetailsMap.get(offsetDetailId);
                            if (arDet != null && arDet.getReferenceItemId() != null) {
                                resolvedRefId = arDet.getReferenceItemId();
                            }
                        } else {
                            // offsetDetailId vốn đã là SCM transaction ID (referenceItemId) lưu trực tiếp từ GL
                            resolvedRefId = offsetDetailId;
                        }
                    }
                    if (resolvedRefId == null && primaryDetailId != null) {
                        if (allDetailsById.containsKey(primaryDetailId)) {
                            ArTransDetails arDet = allDetailsById.get(primaryDetailId);
                            if (arDet != null && arDet.getReferenceItemId() != null) {
                                resolvedRefId = arDet.getReferenceItemId();
                            }
                        } else if (arTransDetailsMap.containsKey(primaryDetailId)) {
                            ArTransDetails arDet = arTransDetailsMap.get(primaryDetailId);
                            if (arDet != null && arDet.getReferenceItemId() != null) {
                                resolvedRefId = arDet.getReferenceItemId();
                            }
                        } else {
                            resolvedRefId = primaryDetailId;
                        }
                    }
                    // Fallback: nếu vẫn chưa tìm thấy, tìm trong allDetailsForHeaders dòng ArTransDetails có accountId tương ứng
                    if (resolvedRefId == null && ar.getTransHeaderId() != null) {
                        Long targetAcct = debitAcct.equals(accountLine) ? ar.getCreditAcct() : ar.getDebitAcct();
                        for (ArTransDetails arDet : allDetailsForHeaders) {
                            if (Objects.equals(arDet.getArTransHeaderId(), ar.getTransHeaderId())
                                    && Objects.equals(arDet.getAccountId(), targetAcct)
                                    && arDet.getReferenceItemId() != null) {
                                resolvedRefId = arDet.getReferenceItemId();
                                break;
                            }
                        }
                    }

                    if (resolvedRefId != null) {
                        line.setReferenceItemId(resolvedRefId);
                    }
                    Long creditAcct = ar.getCreditAcct();
                    BigDecimal localAmount = ar.getLocalAmount();
                    GlTransDetails glDesc = glTransDetailsMap.getOrDefault(
                            ar.getDebitAcct().equals(accountLine)
                                    ? ar.getReferenceCreditId()
                                    : ar.getReferenceDebitId(),
                            new GlTransDetails()
                    );
                    if (glDesc.getDescription() == null) {
                        line.setDescription(ar.getDescription());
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
                            line.setCreditAmount(signedArAmount(arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ar.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_CREDIT,
                                    ar.getReferenceCreditId(), localAmount));
                        } else if (debitAcct.equals(accountLine)) {
                            line.setOffsetAccountId(creditAcct);
                            line.setDebitAmount(signedArAmount(arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ar.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_DEBIT,
                                    ar.getReferenceDebitId(), localAmount));
                        }
                    } else {
                        // Cùng bug/fix như khối tính sumDebitAmount/sumCreditAmount phía trên: chỉ set vế
                        // THUỘC VỀ customerLine hiện tại, else-if loại trừ lẫn nhau — trước đây khi
                        // customerCredit khớp thì set LUÔN CẢ debitAmount theo referenceDebitId dù customer
                        // của vế Nợ có thể khác, khiến 1 dòng chứng từ hiện cả 2 cột Nợ/Có dù chỉ 1 vế
                        // thuộc customer này.
                        if (customerCredit != null && ar.getCreditAcct().equals(accountLine) && customerCredit.equals(ar.getCustomerId())) {
                            line.setOffsetAccountId(ar.getCreditAcct());
                            line.setCreditAmount(signedArAmount(arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ar.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_CREDIT,
                                    ar.getReferenceCreditId(), ar.getLocalAmount()));
                        } else if (customerDebit != null && ar.getDebitAcct().equals(accountLine) && customerDebit.equals(ar.getCustomerId())) {
                            line.setOffsetAccountId(ar.getDebitAcct());
                            line.setDebitAmount(signedArAmount(arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                                    ar.getDocumentNumber(), accountLine, Constants.TRANSACTION_RECORD_TYPE_DEBIT,
                                    ar.getReferenceDebitId(), ar.getLocalAmount()));
                        }
                    }
                    result.add(line);
                    // debitAmount/creditAmount mặc định ZERO nên chỉ vế thực sự được set (Nợ hoặc Có)
                    // mới đóng góp vào số dư lũy kế — cùng công thức với balance ở
                    // accountsReceivablePaymentsReportVer3.
                    runningBalance = runningBalance.add(line.getDebitAmount()).subtract(line.getCreditAmount());
                }
            }
            ArTrialBalanceDetailReportDTO ariseLine = new ArTrialBalanceDetailReportDTO();
            ariseLine.setCustomerId(customerLine);
            ariseLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v());
            ariseLine.setDebitAmount(sumDebitAmount);
            ariseLine.setCreditAmount(sumCreditAmount);
            result.add(ariseLine);

            BigDecimal endBalance = runningBalance;

            ArTrialBalanceDetailReportDTO endLine = new ArTrialBalanceDetailReportDTO();
            endLine.setCustomerId(customerLine);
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

    private Boolean isReportTrialBalance(OffSettingItemReportAr item, Long accountLine, Long customerDebit, Long customerCredit) {
        Long debitAcc = item.getDebitAcct();
        Long creditAcc = item.getCreditAcct();
        if (!debitAcc.equals(creditAcc)) {
            return debitAcc.equals(accountLine) || creditAcc.equals(accountLine);
        }
        if (debitAcc.equals(accountLine)) {
            if (customerCredit != null || customerDebit != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * Vế (Nợ/Có) của 1 dòng OffsettingAccountItem đối với tài khoản accountLine của khách hàng — cùng logic
     * xác định vế/tài khoản đối ứng như trialBalanceDetailReportV2. localAmount/transactionAmount đã mang dấu
     * thật (âm nếu "hạch toán âm"), nguyên tệ lấy dấu theo tiền quy đổi.
     */
    private record ArCurrencyLineSide(boolean debit, Long offsetAccountId, BigDecimal localAmount, BigDecimal transactionAmount) {
    }

    private ArCurrencyLineSide resolveArCurrencyLineSide(OffSettingItemReportAr ar, Long accountLine,
                                                         Map<Long, ArTransDetails> arTransDetailsMap,
                                                         Map<Long, GlTransDetails> glTransDetailsMap,
                                                         Map<String, BigDecimal> arSignedAmountMap,
                                                         Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType) {
        Long idTransArDebit = glTransDetailsMap.containsKey(ar.getReferenceDebitId())
                ? glTransDetailsMap.get(ar.getReferenceDebitId()).getReferenceItemId()
                : null;
        Long customerDebit = idTransArDebit != null && arTransDetailsMap.containsKey(idTransArDebit)
                ? arTransDetailsMap.get(idTransArDebit).getCustomerId()
                : null;
        Long idTransArCredit = glTransDetailsMap.containsKey(ar.getReferenceCreditId())
                ? glTransDetailsMap.get(ar.getReferenceCreditId()).getReferenceItemId()
                : null;
        Long customerCredit = idTransArCredit != null && arTransDetailsMap.containsKey(idTransArCredit)
                ? arTransDetailsMap.get(idTransArCredit).getCustomerId()
                : null;

        if (!isReportTrialBalance(ar, accountLine, customerDebit, customerCredit)) return null;

        Long debitAcct = ar.getDebitAcct();
        Long creditAcct = ar.getCreditAcct();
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
        } else if (customerCredit != null && creditAcct.equals(accountLine) && customerCredit.equals(ar.getCustomerId())) {
            debit = false;
            offsetAccountId = creditAcct;
        } else if (customerDebit != null && debitAcct.equals(accountLine) && customerDebit.equals(ar.getCustomerId())) {
            debit = true;
            offsetAccountId = debitAcct;
        }
        if (debit == null) return null;

        BigDecimal localAmount = signedArAmount(arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap,
                ar.getDocumentNumber(), accountLine,
                debit ? Constants.TRANSACTION_RECORD_TYPE_DEBIT : Constants.TRANSACTION_RECORD_TYPE_CREDIT,
                debit ? ar.getReferenceDebitId() : ar.getReferenceCreditId(), ar.getLocalAmount());
        BigDecimal transactionAmount = ar.getTransactionAmount() == null ? BigDecimal.ZERO : ar.getTransactionAmount().abs();
        if (localAmount.signum() < 0) transactionAmount = transactionAmount.negate();
        return new ArCurrencyLineSide(debit, offsetAccountId, localAmount, transactionAmount);
    }

    /**
     * SỔ CHI TIẾT CÔNG NỢ PHẢI THU THEO NGOẠI TỆ — cùng logic trialBalanceDetailReportV2 (chọn khách hàng/tài
     * khoản, xác định vế Nợ/Có, hạch toán âm, lọc tài khoản đối ứng, search), bổ sung lọc loại tiền và cột số
     * tiền nguyên tệ. Mỗi khách hàng tách thành từng nhóm theo loại tiền (đầu kỳ / chứng từ / phát sinh / cuối kỳ).
     * <p>
     * Số dư đầu kỳ lấy từ account_partner_currency_history (cùng nguồn với account_customer_history nhưng tách
     * theo loại tiền, có nguyên tệ) — xem PartnerCurrencyHistoryService.
     */
    public List<ArTrialBalanceDetailCurrencyReportDTO> trialBalanceDetailCurrencyReport(Long cid, String uid, String customerIds, Long customerIdSlected, String accountIds, String offsetAccountIds, Long currencyId, String search, Instant fromDate, Instant toDate) {

        String searchLower = (search == null || search.isBlank()) ? null : search.trim().toLowerCase();

        var response = new ArrayList<ArTrialBalanceDetailCurrencyReportDTO>();

        Instant toDateFilter = DateTimeUtils.getLastDayOfMonth(toDate);

        var listCustomerIds = new ArrayList<Long>();
        // HashSet (không phải LinkedHashSet) để thứ tự khách hàng trả về giống hệt trialBalanceDetailReportV2
        var listCustomerIdsTemp = new HashSet<Long>();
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
        var listBetweenFiscalYearIds = new ArrayList<Long>();

        var listCustomer = erpMdModuleService.getAllCustomerByCid(cid, uid);

        try {
            if (customerIds != null && !customerIds.isBlank()) {
                listCustomerIds.addAll(
                        Arrays.stream(customerIds.split(","))
                                .map(String::trim)
                                .filter(s -> !s.isEmpty())
                                .map(Long::parseLong)
                                .toList()
                );
            }
        } catch (Exception e) {
            listCustomerIds.clear();
        }

        if (listCustomerIds.isEmpty() && listCustomer != null && !listCustomer.isEmpty()) {
            listCustomerIds.addAll(listCustomer.stream().map(CustomerDTO::getId).toList());
        }

        var listAccount = erpMdModuleService
                .listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.customer.v());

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

        var fromPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);
        var betweenPeriodDTO = erpMdModuleService.getBetweenPeriod(cid, uid, fromDate, toDate);
        var toPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, toDate);
        var listBeforeToPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, toDate);
        for (var periodBeforeTo : listBeforeToPeriod) {
            listPeriodIds.add(periodBeforeTo.getId());
        }

        if (fromPeriodDTO.getId() != null) {
            listBetweenFiscalYearIds.add(fromPeriodDTO.getFiscalYearId());
        }
        for (var periodBetween : betweenPeriodDTO) {
            listBetweenFiscalYearIds.add(periodBetween.getFiscalYearId());
        }
        if (toPeriodDTO.getId() != null) {
            listBetweenFiscalYearIds.add(toPeriodDTO.getFiscalYearId());
        }

        var listAccCusHistoryBefore = accountCustomerHistoryRepo.listTrialBalance(cid, listPeriodIds, listAccountIds, listCustomerIds);

        if (customerIdSlected.compareTo(0L) != 0) {
            listCustomerIdsTemp.add(customerIdSlected);
        } else if (!listAccCusHistoryBefore.isEmpty()) {
            listCustomerIdsTemp.addAll(listAccCusHistoryBefore.stream().map(AccountCustomerHistory::getCustomerId).toList());
        } else if (!listCustomerIds.isEmpty() && listCustomerIds.getFirst() != 0) {
            listCustomerIdsTemp.addAll(listCustomerIds);
        } else {
            listCustomerIdsTemp.addAll(listCustomer.stream().map(CustomerDTO::getId).toList());
        }

        if (!listAccCusHistoryBefore.isEmpty()) {
            listAccountIdsTemp.addAll(listAccCusHistoryBefore.stream().map(AccountCustomerHistory::getAccountId).toList());
        } else {
            listAccountIdsTemp.addAll(listAccountIds);
        }

        // Chứng từ trong kỳ
        var listReport = offsettingItemRepo.getListReportArByCurrency(cid, listAccountIdsTemp, listBetweenFiscalYearIds, currencyId, fromDate, toDateFilter)
                .stream().filter(i -> listCustomerIdsTemp.contains(i.getCustomerId()) && listAccountIdsTemp.contains(i.getAccountId())).toList();

        // Số dư đầu kỳ theo loại tiền = account_partner_currency_history tới đầu kỳ chứa fromDate
        // + chứng từ từ đầu kỳ đó tới trước fromDate (khi fromDate không phải ngày đầu kỳ).
        // Danh sách đối tượng lớn -> truyền 0 (tất cả) rồi lọc trong Java, tránh vượt giới hạn tham số IN.
        Collection<Long> openingCustomerIds = listCustomerIdsTemp.size() > 1000 ? List.of(0L) : listCustomerIdsTemp;
        Map<Long, List<Map.Entry<PartnerCurrencyHistoryService.BalanceKey, BigDecimal[]>>> openingHistoryByCustomer =
                partnerCurrencyHistoryService.getOpeningBalances(cid, uid, AccountPartnerCurrencyHistory.PARTNER_TYPE_CUSTOMER,
                                listAccountIdsTemp, openingCustomerIds, currencyId, fromDate)
                        .entrySet().stream()
                        .collect(Collectors.groupingBy(e -> e.getKey().partnerId()));
        Instant openingPeriodStart = partnerCurrencyHistoryService.getOpeningPeriodStart(cid, uid, fromDate);
        List<OffSettingItemReportAr> listOpenReport = openingPeriodStart == null ? List.of()
                : offsettingItemRepo.getListReportArByCurrency(cid, listAccountIdsTemp, List.of(0L), currencyId, openingPeriodStart, fromDate)
                .stream().filter(i -> listCustomerIdsTemp.contains(i.getCustomerId()) && listAccountIdsTemp.contains(i.getAccountId())).toList();

        var allItems = new ArrayList<OffSettingItemReportAr>(listReport);
        allItems.addAll(listOpenReport);
        List<Instant> docDates = allItems.stream().map(OffSettingItemReportAr::getDocumentDate).distinct().sorted().toList();
        Set<Long> referenceItemIds = new HashSet<>();
        for (OffSettingItemReportAr item : allItems) {
            referenceItemIds.add(item.getReferenceCreditId());
            referenceItemIds.add(item.getReferenceDebitId());
        }

        Map<Long, ArTransDetails> arTransDetailsMap = docDates.isEmpty() ? Map.of()
                : arTransDetailsRepo.getByReport(cid, listAccountIds, docDates).stream()
                .collect(Collectors.toMap(ArTransDetails::getId, Function.identity()));
        List<GlTransDetails> glTransDetailsList = referenceItemIds.isEmpty() ? List.of()
                : glTransDetailsRepo.findAllByCompanyIdAndStatusAndReferenceItemIdInOrIdIn(cid, Constants.ENTITY_ACTIVE, referenceItemIds, referenceItemIds);
        Map<Long, GlTransDetails> glTransDetailsMap = glTransDetailsList.stream().collect(Collectors.toMap(GlTransDetails::getId, Function.identity()));
        Map<String, BigDecimal> arSignedAmountMap = docDates.isEmpty() ? Map.of()
                : arTransDetailsRepo.getSignedAmountsByReport(cid, listAccountIds, docDates).stream()
                .collect(Collectors.toMap(ApSignedAmountDTO::key, ApSignedAmountDTO::getLocalAmount, (a, b) -> a));
        Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType =
                GlSignedAmountResolver.buildRefItemIdRecordTypeMap(glTransDetailsList);

        Map<Long, List<OffSettingItemReportAr>> reportByCustomer = listReport.stream().collect(Collectors.groupingBy(OffSettingItemReportAr::getCustomerId));
        Map<Long, List<OffSettingItemReportAr>> openByCustomer = listOpenReport.stream().collect(Collectors.groupingBy(OffSettingItemReportAr::getCustomerId));

        for (var customerLine : listCustomerIdsTemp) {

            // Số dư đầu kỳ NET (Nợ - Có) theo loại tiền -> tài khoản: [quy đổi, nguyên tệ]
            Map<Long, Map<Long, BigDecimal[]>> openByCurrency = new LinkedHashMap<>();
            for (var opening : openingHistoryByCustomer.getOrDefault(customerLine, List.of())) {
                if (!listAccountIdsTemp.contains(opening.getKey().accountId())) continue;
                addCurrencyOpening(openByCurrency, opening.getKey().currencyId(), opening.getKey().accountId(),
                        opening.getValue()[0], opening.getValue()[1]);
            }
            for (OffSettingItemReportAr ar : openByCustomer.getOrDefault(customerLine, List.of())) {
                var side = resolveArCurrencyLineSide(ar, ar.getAccountId(), arTransDetailsMap, glTransDetailsMap, arSignedAmountMap, mapRefItemIdAndRecordType);
                if (side == null) continue;
                addCurrencyOpening(openByCurrency, ar.getCurrencyId(), ar.getAccountId(),
                        side.debit() ? side.localAmount() : side.localAmount().negate(),
                        side.debit() ? side.transactionAmount() : side.transactionAmount().negate());
            }

            // Dòng chứng từ trong kỳ theo loại tiền — thứ tự theo tài khoản rồi ngày hạch toán như V2
            Map<Long, List<ArTrialBalanceDetailCurrencyReportDTO>> linesByCurrency = new LinkedHashMap<>();
            var customerItems = reportByCustomer.getOrDefault(customerLine, List.of());
            for (var accountLine : listAccountIdsTemp) {
                for (OffSettingItemReportAr ar : customerItems) {
                    if (!accountLine.equals(ar.getAccountId())) continue;

                    var side = resolveArCurrencyLineSide(ar, accountLine, arTransDetailsMap, glTransDetailsMap, arSignedAmountMap, mapRefItemIdAndRecordType);
                    if (side == null) continue;
                    if (!listOffsetAccountIds.isEmpty() && !listOffsetAccountIds.contains(side.offsetAccountId())) continue;

                    GlTransDetails glDesc = glTransDetailsMap.getOrDefault(
                            ar.getDebitAcct().equals(accountLine) ? ar.getReferenceCreditId() : ar.getReferenceDebitId(),
                            new GlTransDetails());
                    String description = glDesc.getDescription() == null ? ar.getDescription() : glDesc.getDescription();

                    if (searchLower != null) {
                        boolean matchDescription = description != null && description.toLowerCase().contains(searchLower);
                        boolean matchInvoiceNumber = ar.getInvoiceNumber() != null && ar.getInvoiceNumber().toLowerCase().contains(searchLower);
                        if (!matchDescription && !matchInvoiceNumber) continue;
                    }

                    ArTrialBalanceDetailCurrencyReportDTO line = new ArTrialBalanceDetailCurrencyReportDTO();
                    line.setCustomerId(customerLine);
                    line.setAccountId(accountLine);
                    line.setCurrencyId(ar.getCurrencyId());
                    line.setPostingDate(ar.getPostingDate());
                    line.setDocumentNumber(ar.getDocumentNumber());
                    line.setInvoiceNumber(ar.getInvoiceNumber());
                    line.setTransHeaderId(ar.getTransHeaderId());
                    line.setArDocType(ar.getArDocType());
                    line.setDescription(description);
                    line.setOffsetAccountId(side.offsetAccountId());
                    if (side.debit()) {
                        line.setDebitAmount(side.localAmount());
                        line.setTransactionDebitAmount(side.transactionAmount());
                    } else {
                        line.setCreditAmount(side.localAmount());
                        line.setTransactionCreditAmount(side.transactionAmount());
                    }
                    linesByCurrency.computeIfAbsent(ar.getCurrencyId(), k -> new ArrayList<>()).add(line);
                }
            }

            var currencies = new LinkedHashSet<Long>(openByCurrency.keySet());
            currencies.addAll(linesByCurrency.keySet());

            for (Long currencyLine : currencies) {
                var openByAccount = openByCurrency.getOrDefault(currencyLine, Map.of());
                var lines = linesByCurrency.getOrDefault(currencyLine, List.of());

                // Giống trialBalanceDetailReportV2: số dư NET của TỪNG tài khoản dương -> cột Nợ, âm -> cột Có
                // (không bù trừ giữa các tài khoản). open = NET tổng, dùng tính số dư cuối kỳ.
                ArTrialBalanceDetailCurrencyReportDTO openLine = new ArTrialBalanceDetailCurrencyReportDTO();
                openLine.setCustomerId(customerLine);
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

                ArTrialBalanceDetailCurrencyReportDTO ariseLine = new ArTrialBalanceDetailCurrencyReportDTO();
                ariseLine.setCustomerId(customerLine);
                ariseLine.setCurrencyId(currencyLine);
                ariseLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v());
                ariseLine.setDebitAmount(sumDebit);
                ariseLine.setCreditAmount(sumCredit);
                ariseLine.setTransactionDebitAmount(sumTransDebit);
                ariseLine.setTransactionCreditAmount(sumTransCredit);

                ArTrialBalanceDetailCurrencyReportDTO endLine = new ArTrialBalanceDetailCurrencyReportDTO();
                endLine.setCustomerId(customerLine);
                endLine.setCurrencyId(currencyLine);
                endLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v());
                setCurrencyBalance(endLine,
                        open[0].add(sumDebit).subtract(sumCredit),
                        open[1].add(sumTransDebit).subtract(sumTransCredit));

                List<ArTrialBalanceDetailCurrencyReportDTO> result = new ArrayList<>();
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
    private void setCurrencyBalance(ArTrialBalanceDetailCurrencyReportDTO line, BigDecimal localNet, BigDecimal transactionNet) {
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


    public List<ArAccountsReceivablePaymentsReportDTO> accountsReceivablePaymentsReport(Long cid, String uid, String customerIds, String accountIds, Instant fromDate, Instant toDate) {

        List<ArAccountsReceivablePaymentsReportDTO> result = new ArrayList<>();

        Instant toDateFilter = toDate;

        var listCustomerIds = new ArrayList<Long>();
        var listCustomerIdsTemp = new HashSet<Long>();
        var listAccountIds = new ArrayList<Long>();
        var listAccountIdsTemp = new HashSet<Long>();
        var listPeriodIds = new ArrayList<Long>();
        var listBetweenPeriodIds = new ArrayList<Long>();
        var listBetweenFiscalYearIds = new ArrayList<Long>();

        if (toDateFilter != null) {
            toDateFilter = toDateFilter.plus(1, ChronoUnit.DAYS);
        }

        for (String customer : customerIds.split(",")) {
            listCustomerIds.add(Long.parseLong(customer));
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

        var listAccCusHistoryBefore = accountCustomerHistoryRepo.listTrialBalance(cid, listPeriodIds, listAccountIds, listCustomerIds);

        var listCustomer = erpMdModuleService.listCustomer(cid, uid);

        if (listAccCusHistoryBefore.size() > 0) {
            listCustomerIdsTemp.addAll(listAccCusHistoryBefore.stream().map(AccountCustomerHistory::getCustomerId).collect(Collectors.toList()));
        } else if (listCustomerIds.size() > 0) {
            listCustomerIdsTemp.addAll(listCustomerIds);
        } else {
            listCustomerIdsTemp.addAll(listCustomer.stream().map(CustomerDTO::getId).collect(Collectors.toList()));
        }

        if (listAccCusHistoryBefore.size() > 0) {
            listAccountIdsTemp.addAll(listAccCusHistoryBefore.stream().map(AccountCustomerHistory::getAccountId).collect(Collectors.toList()));
        } else {
            listAccountIdsTemp.addAll(listAccountIds);
        }

        var listArDocument = repo.listByArHeaderReport(cid, listCustomerIdsTemp, listBetweenFiscalYearIds, fromDate, toDateFilter);

        if (listAccountIdsTemp.size() == 0) {
            listAccountIdsTemp.addAll(listAccountIds);
        }

        List<ArTransDetails> listArDocumentDetails = arTransDetailsRepo.findAllByCompanyIdAndCustomerIdInAndAccountIdInAndStatus(cid, listCustomerIdsTemp, listAccountIdsTemp, Constants.ENTITY_ACTIVE);

        for (var accountLine : listAccountIdsTemp) {

            ArAccountsReceivablePaymentsReportDTO resultLineAdd = new ArAccountsReceivablePaymentsReportDTO();

            List<ArAccountsReceivablePaymentsReportDTO> resultTemp = new ArrayList<>();

            List<ArAccountsReceivablePaymentsReportDTO> resultAddTemp = new ArrayList<>();

            BigDecimal sumAccountDebitLocalAmount = BigDecimal.ZERO;
            BigDecimal sumAccountCreditLocalAmount = BigDecimal.ZERO;
            BigDecimal sumAccountOpenAccountBalanceDebitAmount = BigDecimal.ZERO;
            BigDecimal sumAccountOpenAccountBalanceCreditAmount = BigDecimal.ZERO;
            BigDecimal sumAccountCloseAccountBalanceDebitAmount = BigDecimal.ZERO;
            BigDecimal sumAccountCloseAccountBalanceCreditAmount = BigDecimal.ZERO;

            for (var customerLine : listCustomerIdsTemp) {
                ArAccountsReceivablePaymentsReportDTO resultLine = new ArAccountsReceivablePaymentsReportDTO();
                List<ArAccountsReceivablePaymentsReportDTO> resultAddTempLine = new ArrayList<>();

                BigDecimal sumCustomerDebitLocalAmount = BigDecimal.ZERO;
                BigDecimal sumCustomerCreditLocalAmount = BigDecimal.ZERO;
                BigDecimal sumCustomerOpenAccountBalanceDebitAmount = BigDecimal.ZERO;
                BigDecimal sumCustomerOpenAccountBalanceCreditAmount = BigDecimal.ZERO;
                BigDecimal sumCustomerCloseAccountBalanceDebitAmount = BigDecimal.ZERO;
                BigDecimal sumCustomerCloseAccountBalanceCreditAmount = BigDecimal.ZERO;

                for (var beforeFromPeriod : listBeforeFromPeriod) {
                    if (fromPeriodDTO.getId() == null || fromPeriodDTO.getId().compareTo(beforeFromPeriod.getId()) != 0) {
                        var lineFromAccountCustomerHistory = accountCustomerHistoryRepo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, accountLine, beforeFromPeriod.getId(), customerLine, Constants.ENTITY_ACTIVE).orElse(null);
                        if (lineFromAccountCustomerHistory != null) {
                            if (lineFromAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                                sumCustomerOpenAccountBalanceDebitAmount = sumCustomerOpenAccountBalanceDebitAmount.add(lineFromAccountCustomerHistory.getEndBalance());
                                sumAccountOpenAccountBalanceDebitAmount = sumAccountOpenAccountBalanceDebitAmount.add(lineFromAccountCustomerHistory.getEndBalance());
                            } else if (lineFromAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                                sumCustomerOpenAccountBalanceCreditAmount = sumCustomerOpenAccountBalanceCreditAmount.add(lineFromAccountCustomerHistory.getEndBalance());
                                sumAccountOpenAccountBalanceCreditAmount = sumAccountOpenAccountBalanceCreditAmount.add(lineFromAccountCustomerHistory.getEndBalance());
                            }
                            break;
                        }
                    }
                }
                for (var beforeToPeriod : listBeforeToPeriod) {
                    var lineToAccountCustomerHistory = accountCustomerHistoryRepo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, accountLine, beforeToPeriod.getId(), customerLine, Constants.ENTITY_ACTIVE).orElse(null);
                    if (lineToAccountCustomerHistory != null) {
                        if (lineToAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                            sumCustomerCloseAccountBalanceDebitAmount = sumCustomerCloseAccountBalanceDebitAmount.add(lineToAccountCustomerHistory.getEndBalance());
                            sumAccountCloseAccountBalanceDebitAmount = sumAccountCloseAccountBalanceDebitAmount.add(lineToAccountCustomerHistory.getEndBalance());
                        } else if (lineToAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                            sumCustomerCloseAccountBalanceCreditAmount = sumCustomerCloseAccountBalanceCreditAmount.add(lineToAccountCustomerHistory.getEndBalance());
                            sumAccountCloseAccountBalanceCreditAmount = sumAccountCloseAccountBalanceCreditAmount.add(lineToAccountCustomerHistory.getEndBalance());
                        }
                        break;
                    }
                }

                //Set So du dau thang
                resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.OPEN_BALANCE.v());
                resultLine.setAccountDebitBalance(sumCustomerOpenAccountBalanceDebitAmount);
                resultLine.setAccountCreditBalance(sumCustomerOpenAccountBalanceCreditAmount);
                resultLine.setAccountId(accountLine);
                resultLine.setCustomerId(customerLine);
                resultLine.setObjectId(customerLine);
                resultAddTempLine.add(resultLine);

                //Set So chung tu phat sinh
                listArDocument.sort(Comparator.comparing(ArTransHeader::getPostingDate));
                List<ArTransHeader> listArDocumentByCustomer = new ArrayList<>();
                listArDocumentByCustomer.addAll(listArDocument.stream().filter(x -> x.getCustomerId().compareTo(customerLine) == 0).collect(Collectors.toList()));
                List<ArTransDetails> arDocumentDetails = listArDocumentDetails.stream().filter(x -> x.getCustomerId().compareTo(customerLine) == 0).collect(Collectors.toList());

                for (var arDocument : listArDocumentByCustomer) {
                    var glDocument = glTransHeaderRepo.findByCompanyIdAndDocumentNumberAndStatus(cid, arDocument.getDocumentNumber(), Constants.ENTITY_ACTIVE).orElse(null);
                    if (glDocument != null) {
                        var offsetDocument = offsettingHeaderRepo.findByCompanyIdAndTransHeaderIdAndStatusAndOffsetStatus(cid, glDocument.getId(), Constants.ENTITY_ACTIVE, Constants.ENTITY_ACTIVE).orElse(null);
                        if (offsetDocument != null) {
                            List<OffsettingAccountItem> listOffsetDebitDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(cid, offsetDocument.getId(), arDocumentDetails.stream().map(ArTransDetails::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);
                            List<OffsettingAccountItem> listOffsetCreditDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(cid, offsetDocument.getId(), arDocumentDetails.stream().map(ArTransDetails::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);

                            //Get another offset document
                            if (listOffsetDebitDocumentDetails.size() == 0 && listOffsetCreditDocumentDetails.size() == 0) {
                                var apDocument = apTransHeaderRepo.findByCompanyIdAndDocumentNumberAndStatus(cid, arDocument.getDocumentNumber(), Constants.ENTITY_ACTIVE).orElse(null);

                                if (apDocument != null) {
                                    var apDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, apDocument.getId(), Constants.ENTITY_ACTIVE);

                                    List<ApTransDetails> apAccountDetails = apDetails.stream().filter(x -> x.getAccountId().compareTo(accountLine) == 0).collect(Collectors.toList());

                                    listOffsetDebitDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(cid, offsetDocument.getId(), apAccountDetails.stream().map(ApTransDetails::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);

                                    listOffsetCreditDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(cid, offsetDocument.getId(), apAccountDetails.stream().map(ApTransDetails::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);
                                }

                                if (listOffsetDebitDocumentDetails.size() == 0 && listOffsetCreditDocumentDetails.size() == 0) {
                                    var arDocumentOther = repo.findByCompanyIdAndDocumentNumberAndStatus(cid, arDocument.getDocumentNumber(), Constants.ENTITY_ACTIVE).orElse(null);

                                    if (arDocumentOther != null) {
                                        var arDetailsOther = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, arDocumentOther.getId(), Constants.ENTITY_ACTIVE);

                                        List<ArTransDetails> arAccountDetails = arDetailsOther.stream().filter(x -> x.getAccountId().compareTo(accountLine) == 0).collect(Collectors.toList());

                                        listOffsetDebitDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(cid, offsetDocument.getId(), arAccountDetails.stream().map(ArTransDetails::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);

                                        listOffsetCreditDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(cid, offsetDocument.getId(), arAccountDetails.stream().map(ArTransDetails::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);
                                    }
                                }
                            }

                            for (var offsetCreditDocumentDetail : listOffsetCreditDocumentDetails) {
                                var descriptionDetail = arDocumentDetails.stream().filter(x -> x.getId().compareTo(offsetCreditDocumentDetail.getReferenceCreditId()) == 0).findFirst().orElse(new ArTransDetails());
                                resultLine = new ArAccountsReceivablePaymentsReportDTO();
                                resultLine.setPostingDate(arDocument.getPostingDate());
                                resultLine.setDocumentNumber(arDocument.getDocumentNumber());
                                resultLine.setDocumentDate(arDocument.getDocDate());
                                resultLine.setDescription(descriptionDetail.getDescription());
                                resultLine.setOffsetAccountId(offsetCreditDocumentDetail.getDebitAcct());
                                resultLine.setBaseCreditAmount(offsetCreditDocumentDetail.getTransactionAmount());
                                resultLine.setCurrencyId(arDocument.getFromCurrencyId());
                                if (offsetCreditDocumentDetail.getTransactionAmount().equals(BigDecimal.ZERO)) {
                                    resultLine.setExchangeRate(BigDecimal.ZERO);
                                } else {
                                    resultLine.setExchangeRate(offsetCreditDocumentDetail.getLocalAmount().divide(offsetCreditDocumentDetail.getTransactionAmount(), 2, RoundingMode.HALF_UP));
                                }
                                resultLine.setLocalCreditAmount(offsetCreditDocumentDetail.getLocalAmount());
                                sumCustomerCreditLocalAmount = sumCustomerCreditLocalAmount.add(offsetCreditDocumentDetail.getLocalAmount());
                                sumAccountCreditLocalAmount = sumAccountCreditLocalAmount.add(offsetCreditDocumentDetail.getLocalAmount());
                                resultLine.setAccountId(accountLine);
                                resultLine.setCustomerId(customerLine);
                                resultLine.setObjectId(customerLine);
                                resultAddTempLine.add(resultLine);
                            }
                            for (var offsetDebitDocumentDetail : listOffsetDebitDocumentDetails) {
                                var descriptionDetail = arDocumentDetails.stream().filter(x -> x.getId().compareTo(offsetDebitDocumentDetail.getReferenceDebitId()) == 0).findFirst().orElse(new ArTransDetails());
                                resultLine = new ArAccountsReceivablePaymentsReportDTO();
                                resultLine.setPostingDate(arDocument.getPostingDate());
                                resultLine.setDocumentNumber(arDocument.getDocumentNumber());
                                resultLine.setDocumentDate(arDocument.getDocDate());
                                resultLine.setDescription(descriptionDetail.getDescription());
                                resultLine.setOffsetAccountId(offsetDebitDocumentDetail.getDebitAcct());
                                resultLine.setBaseDebitAmount(offsetDebitDocumentDetail.getTransactionAmount());
                                resultLine.setCurrencyId(arDocument.getFromCurrencyId());
                                if (offsetDebitDocumentDetail.getTransactionAmount().equals(BigDecimal.ZERO)) {
                                    resultLine.setExchangeRate(BigDecimal.ZERO);
                                } else {
                                    resultLine.setExchangeRate(offsetDebitDocumentDetail.getLocalAmount().divide(offsetDebitDocumentDetail.getTransactionAmount(), 2, RoundingMode.HALF_UP));
                                }
                                resultLine.setLocalDebitAmount(offsetDebitDocumentDetail.getLocalAmount());
                                sumCustomerDebitLocalAmount = sumCustomerDebitLocalAmount.add(offsetDebitDocumentDetail.getLocalAmount());
                                sumAccountDebitLocalAmount = sumAccountDebitLocalAmount.add(offsetDebitDocumentDetail.getLocalAmount());
                                resultLine.setAccountId(accountLine);
                                resultLine.setCustomerId(customerLine);
                                resultLine.setObjectId(customerLine);
                                resultAddTempLine.add(resultLine);
                            }
                        }
                    }
                }

                //Set Tong so phat sinh
                resultLine = new ArAccountsReceivablePaymentsReportDTO();
                resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v());
                resultLine.setLocalDebitAmount(sumCustomerDebitLocalAmount);
                resultLine.setLocalCreditAmount(sumCustomerCreditLocalAmount);
                resultLine.setAccountId(accountLine);
                resultLine.setCustomerId(customerLine);
                resultLine.setObjectId(customerLine);
                resultAddTempLine.add(resultLine);

                //Set So du cuoi thang
                resultLine = new ArAccountsReceivablePaymentsReportDTO();
                resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v());
                resultLine.setAccountDebitBalance(sumCustomerCloseAccountBalanceDebitAmount);
                resultLine.setAccountCreditBalance(sumCustomerCloseAccountBalanceCreditAmount);
                resultLine.setAccountId(accountLine);
                resultLine.setCustomerId(customerLine);
                resultLine.setObjectId(customerLine);
                resultAddTempLine.add(resultLine);

//                if (resultAddTempLine.size() > 3) {
//                    resultTemp.addAll(resultAddTempLine);
//                }
                if (sumCustomerOpenAccountBalanceDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCustomerOpenAccountBalanceCreditAmount.compareTo(BigDecimal.ZERO) != 0 || sumCustomerDebitLocalAmount.compareTo(BigDecimal.ZERO) != 0 || sumCustomerCreditLocalAmount.compareTo(BigDecimal.ZERO) != 0 || sumCustomerCloseAccountBalanceDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCustomerCloseAccountBalanceCreditAmount.compareTo(BigDecimal.ZERO) != 0) {
                    resultTemp.addAll(resultAddTempLine);
                }
            }

            resultLineAdd = new ArAccountsReceivablePaymentsReportDTO();
            resultLineAdd.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.OPEN_BALANCE.v());
            resultLineAdd.setAccountDebitBalance(sumAccountOpenAccountBalanceDebitAmount);
            resultLineAdd.setAccountCreditBalance(sumAccountOpenAccountBalanceCreditAmount);
            resultLineAdd.setAccountId(accountLine);
            resultLineAdd.setCustomerId(0L);
            resultLineAdd.setObjectId(accountLine);
            resultAddTemp.add(resultLineAdd);

            resultLineAdd = new ArAccountsReceivablePaymentsReportDTO();
            resultLineAdd.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v());
            resultLineAdd.setLocalDebitAmount(sumAccountDebitLocalAmount);
            resultLineAdd.setLocalCreditAmount(sumAccountCreditLocalAmount);
            resultLineAdd.setAccountId(accountLine);
            resultLineAdd.setCustomerId(0L);
            resultLineAdd.setObjectId(accountLine);
            resultAddTemp.add(resultLineAdd);

            resultLineAdd = new ArAccountsReceivablePaymentsReportDTO();
            resultLineAdd.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v());
            resultLineAdd.setAccountDebitBalance(sumAccountCloseAccountBalanceDebitAmount);
            resultLineAdd.setAccountCreditBalance(sumAccountCloseAccountBalanceCreditAmount);
            resultLineAdd.setAccountId(accountLine);
            resultLineAdd.setCustomerId(0L);
            resultLineAdd.setObjectId(accountLine);
            resultAddTemp.add(resultLineAdd);

//            if (resultTemp.size() > 3) {
//                result.addAll(resultAddTemp);
//                result.addAll(resultTemp);
//            }
            if (sumAccountOpenAccountBalanceDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumAccountOpenAccountBalanceCreditAmount.compareTo(BigDecimal.ZERO) != 0 || sumAccountDebitLocalAmount.compareTo(BigDecimal.ZERO) != 0 || sumAccountCreditLocalAmount.compareTo(BigDecimal.ZERO) != 0 || sumAccountCloseAccountBalanceDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumAccountCloseAccountBalanceCreditAmount.compareTo(BigDecimal.ZERO) != 0) {
                result.addAll(resultAddTemp);
                result.addAll(resultTemp);
            }
        }

        return result;

    }

    public List<ArAccountsReceivablePaymentsReportDTO> accountsReceivablePaymentsReportVer2(Long cid, String uid, String customerIds, Long customerIdSlected, String accountIds, Instant fromDate, Instant toDate) {

        var result = new ArrayList<ArAccountsReceivablePaymentsReportDTO>();

        Instant toDateFilter = toDate;

        var listCustomerIds = new ArrayList<Long>();
        var listCustomerIdsTemp = new HashSet<Long>();
        var listAccountIds = new ArrayList<Long>();
        var listAccountIdsTemp = new HashSet<Long>();
        var listPeriodIds = new ArrayList<Long>();
        var listBetweenPeriodIds = new ArrayList<Long>();
        var listBetweenFiscalYearIds = new ArrayList<Long>();

        if (toDateFilter != null) {
            toDateFilter = toDateFilter.plus(1, ChronoUnit.DAYS);
        }

        for (String customer : customerIds.split(",")) {
            listCustomerIds.add(Long.parseLong(customer));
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

        var listAccCusHistoryBefore = accountCustomerHistoryRepo.listTrialBalance(cid, listPeriodIds, listAccountIds, listCustomerIds);

        var listCustomer = erpMdModuleService.listCustomer(cid, uid);

        if (customerIdSlected.compareTo(0L) != 0) {
            listCustomerIdsTemp.add(customerIdSlected);
        } else if (listAccCusHistoryBefore.size() > 0) {
            listCustomerIdsTemp.addAll(listAccCusHistoryBefore.stream().map(AccountCustomerHistory::getCustomerId).collect(Collectors.toList()));
        } else if (listCustomerIds.size() > 0 && listCustomerIds.get(0) != 0) {
            listCustomerIdsTemp.addAll(listCustomerIds);
        } else {
            listCustomerIdsTemp.addAll(listCustomer.stream().map(CustomerDTO::getId).collect(Collectors.toList()));
        }

        if (listAccCusHistoryBefore.size() > 0) {
            listAccountIdsTemp.addAll(listAccCusHistoryBefore.stream().map(AccountCustomerHistory::getAccountId).collect(Collectors.toList()));
        } else {
            listAccountIdsTemp.addAll(listAccountIds);
        }

        var listArDocument = repo.listByArHeaderReport(cid, listCustomerIdsTemp, listBetweenFiscalYearIds, fromDate, toDateFilter);
        listArDocument.sort(Comparator.comparing(ArTransHeader::getDocumentNumber));
        //remove duplicate
        listArDocument = listArDocument.stream().collect(Collectors.collectingAndThen(Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(ArTransHeader::getDocumentNumber))), ArrayList::new));

        if (listAccountIdsTemp.size() == 0) {
            listAccountIdsTemp.addAll(listAccountIds);
        }

        List<ArTransDetails> listArDocumentDetails = arTransDetailsRepo.findAllByCompanyIdAndCustomerIdInAndAccountIdInAndStatus(cid, listCustomerIdsTemp, listAccountIdsTemp, Constants.ENTITY_ACTIVE);

//        for (var customerLine : listCustomerIdsTemp) {
        for (var accountLine : listAccountIdsTemp) {
            ArAccountsReceivablePaymentsReportDTO resultLine = new ArAccountsReceivablePaymentsReportDTO();
            var resultTemp = new ArrayList<ArAccountsReceivablePaymentsReportDTO>();

            var sumDebitAmount = BigDecimal.ZERO;
            var sumCreditAmount = BigDecimal.ZERO;
            var sumOpenDebitAmount = BigDecimal.ZERO;
            var sumOpenCreditAmount = BigDecimal.ZERO;
            var sumCloseDebitAmount = BigDecimal.ZERO;
            var sumCloseCreditAmount = BigDecimal.ZERO;

            for (var customerLine : listCustomerIdsTemp) {
                for (var beforeFromPeriod : listBeforeFromPeriod) {
                    if (fromPeriodDTO.getId() == null || fromPeriodDTO.getId().compareTo(beforeFromPeriod.getId()) != 0) {
                        var lineFromAccountCustomerHistory = accountCustomerHistoryRepo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, accountLine, beforeFromPeriod.getId(), customerLine, Constants.ENTITY_ACTIVE).orElse(null);
                        if (lineFromAccountCustomerHistory != null) {
                            if (lineFromAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                                sumOpenDebitAmount = sumOpenDebitAmount.add(lineFromAccountCustomerHistory.getEndBalance());
                            } else if (lineFromAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                                sumOpenCreditAmount = sumOpenCreditAmount.add(lineFromAccountCustomerHistory.getEndBalance());
                            }
                            break;
                        }
                    }
                }
                for (var beforeToPeriod : listBeforeToPeriod) {
                    var lineToAccountCustomerHistory = accountCustomerHistoryRepo.findByCompanyIdAndAccountIdAndPeriodIdAndCustomerIdAndStatus(cid, accountLine, beforeToPeriod.getId(), customerLine, Constants.ENTITY_ACTIVE).orElse(null);
                    if (lineToAccountCustomerHistory != null) {
                        if (lineToAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                            sumCloseDebitAmount = sumCloseDebitAmount.add(lineToAccountCustomerHistory.getEndBalance());
                        } else if (lineToAccountCustomerHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                            sumCloseCreditAmount = sumCloseCreditAmount.add(lineToAccountCustomerHistory.getEndBalance());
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
            listArDocument.sort(Comparator.comparing(ArTransHeader::getPostingDate));
            List<ArTransDetails> arDocumentDetails = listArDocumentDetails.stream().filter(x -> x.getAccountId().compareTo(accountLine) == 0).collect(Collectors.toList());

            for (var arDocument : listArDocument) {
                var glDocument = glTransHeaderRepo.findByCompanyIdAndDocumentNumberAndStatus(cid, arDocument.getDocumentNumber(), Constants.ENTITY_ACTIVE).orElse(null);
                if (glDocument != null) {
                    var offsetDocument = offsettingHeaderRepo.findByCompanyIdAndTransHeaderIdAndStatusAndOffsetStatus(cid, glDocument.getId(), Constants.ENTITY_ACTIVE, Constants.ENTITY_ACTIVE).orElse(null);
                    if (offsetDocument != null) {
                        List<OffsettingAccountItem> listOffsetDebitDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(cid, offsetDocument.getId(), arDocumentDetails.stream().map(ArTransDetails::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);
                        List<OffsettingAccountItem> listOffsetCreditDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(cid, offsetDocument.getId(), arDocumentDetails.stream().map(ArTransDetails::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);

                        //Get another offset document
                        if (listOffsetDebitDocumentDetails.size() == 0 && listOffsetCreditDocumentDetails.size() == 0) {
                            var apDocument = apTransHeaderRepo.findByCompanyIdAndDocumentNumberAndStatus(cid, arDocument.getDocumentNumber(), Constants.ENTITY_ACTIVE).orElse(null);

                            if (apDocument != null) {
                                var apDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, apDocument.getId(), Constants.ENTITY_ACTIVE);

                                List<ApTransDetails> apAccountDetails = apDetails.stream().filter(x -> x.getAccountId().compareTo(accountLine) == 0).collect(Collectors.toList());

                                listOffsetDebitDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(cid, offsetDocument.getId(), apAccountDetails.stream().map(ApTransDetails::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);

                                listOffsetCreditDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(cid, offsetDocument.getId(), apAccountDetails.stream().map(ApTransDetails::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);
                            }

                            if (listOffsetDebitDocumentDetails.size() == 0 && listOffsetCreditDocumentDetails.size() == 0) {
                                var arDocumentOther = repo.findAllByCompanyIdAndDocumentNumberAndStatus(cid, arDocument.getDocumentNumber(), Constants.ENTITY_ACTIVE).stream().findFirst().orElse(null);

                                if (arDocumentOther != null) {
                                    var arDetailsOther = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, arDocumentOther.getId(), Constants.ENTITY_ACTIVE);

                                    List<ArTransDetails> arAccountDetails = arDetailsOther.stream().filter(x -> x.getAccountId().compareTo(accountLine) == 0).collect(Collectors.toList());

                                    listOffsetDebitDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceDebitIdInAndStatus(cid, offsetDocument.getId(), arAccountDetails.stream().map(ArTransDetails::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);

                                    listOffsetCreditDocumentDetails = offsettingItemRepo.findByCompanyIdAndOffsetHeaderIdAndReferenceCreditIdInAndStatus(cid, offsetDocument.getId(), arAccountDetails.stream().map(ArTransDetails::getId).collect(Collectors.toList()), Constants.ENTITY_ACTIVE);
                                }
                            }
                        }

                        for (var offsetCreditDocumentDetail : listOffsetCreditDocumentDetails) {
                            var descriptionDetail = arDocumentDetails.stream().filter(x -> x.getId().compareTo(offsetCreditDocumentDetail.getReferenceCreditId()) == 0).findFirst().orElse(new ArTransDetails());
                            resultLine = new ArAccountsReceivablePaymentsReportDTO();
                            resultLine.setPostingDate(arDocument.getPostingDate());
                            resultLine.setDocumentNumber(arDocument.getDocumentNumber());
                            resultLine.setDocumentDate(arDocument.getDocDate());
                            resultLine.setDescription(descriptionDetail.getDescription());
                            sumCreditAmount = sumCreditAmount.add(offsetCreditDocumentDetail.getLocalAmount());
                            resultLine.setLocalCreditAmount(offsetCreditDocumentDetail.getLocalAmount());
                            resultLine.setOffsetAccountId(offsetCreditDocumentDetail.getDebitAcct());
                            resultLine.setCustomerId(arDocument.getCustomerId());
                            resultLine.setAccountId(accountLine);
                            resultLine.setTransHeaderId(arDocument.getId());
                            resultLine.setArDocType(arDocument.getArDocType());
                            resultTemp.add(resultLine);
                        }
                        for (var offsetDebitDocumentDetail : listOffsetDebitDocumentDetails) {
                            var descriptionDetail = arDocumentDetails.stream().filter(x -> x.getId().compareTo(offsetDebitDocumentDetail.getReferenceDebitId()) == 0).findFirst().orElse(new ArTransDetails());
                            resultLine = new ArAccountsReceivablePaymentsReportDTO();
                            resultLine.setPostingDate(arDocument.getPostingDate());
                            resultLine.setDocumentNumber(arDocument.getDocumentNumber());
                            resultLine.setDocumentDate(arDocument.getDocDate());
                            resultLine.setDescription(descriptionDetail.getDescription());
                            sumDebitAmount = sumDebitAmount.add(offsetDebitDocumentDetail.getLocalAmount());
                            resultLine.setLocalDebitAmount(offsetDebitDocumentDetail.getLocalAmount());
                            resultLine.setOffsetAccountId(offsetDebitDocumentDetail.getCreditAcct());
                            resultLine.setCustomerId(arDocument.getCustomerId());
                            resultLine.setAccountId(accountLine);
                            resultLine.setTransHeaderId(arDocument.getId());
                            resultLine.setArDocType(arDocument.getArDocType());
                            resultTemp.add(resultLine);
                        }
                    }
                }
            }

            //Set Tong so phat sinh
            resultLine = new ArAccountsReceivablePaymentsReportDTO();
            resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v());
            resultLine.setLocalDebitAmount(sumDebitAmount);
            resultLine.setLocalCreditAmount(sumCreditAmount);
            resultLine.setAccountId(accountLine);
            resultTemp.add(resultLine);

            //Set So du cuoi thang
            resultLine = new ArAccountsReceivablePaymentsReportDTO();
            resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v());
            resultLine.setAccountDebitBalance(sumCloseDebitAmount);
            resultLine.setAccountCreditBalance(sumCloseCreditAmount);
            resultLine.setAccountId(accountLine);
            resultTemp.add(resultLine);

            if (sumOpenDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumOpenCreditAmount.compareTo(BigDecimal.ZERO) != 0 || sumDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCreditAmount.compareTo(BigDecimal.ZERO) != 0 || sumCloseDebitAmount.compareTo(BigDecimal.ZERO) != 0 || sumCloseCreditAmount.compareTo(BigDecimal.ZERO) != 0) {
                result.addAll(resultTemp);
            }
        }
//        }

//        result.sort(Comparator.comparing(ArAccountsReceivablePaymentsReportDTO::getAccountId));
        return result;
    }

    public List<ArAccountsReceivablePaymentsReportDTO> accountsReceivablePaymentsReportVer3(Long cid, String uid, String customerIds, Long customerIdSelected, String accountIds, String offsetAccountIds, String search, Instant fromDate, Instant toDate) {
        // search: lọc theo documentNumber HOẶC description (chứa chuỗi, không phân biệt hoa/thường).
        // Rỗng/null -> không lọc theo search (giữ hành vi cũ).
        String searchLower = (search == null || search.isBlank()) ? null : search.trim().toLowerCase();
        var response = new ArrayList<ArAccountsReceivablePaymentsReportDTO>();

        Instant toDateFilter = DateTimeUtils.getLastDayOfMonth(toDate);

        var listCustomerIds = new ArrayList<Long>();
        var listCustomerIdsTemp = new HashSet<Long>();
        var listAccountIds = new ArrayList<Long>();
        var listAccountIdsTemp = new HashSet<Long>();
        // Danh sách tài khoản đối ứng dùng để lọc: chỉ giữ lại các dòng chứng từ có tài khoản
        // đối ứng (offsetAccountId, xem resultLine.setOffsetAccountId ở dưới) nằm trong list này.
        // Rỗng/không truyền -> không lọc theo tài khoản đối ứng (giữ hành vi cũ).
        var listOffsetAccountIds = new HashSet<Long>();
        var listPeriodIds = new ArrayList<Long>();
        var listBetweenPeriodIds = new ArrayList<Long>();
        var listBetweenFiscalYearIds = new ArrayList<Long>();

        for (String customer : customerIds.split(",")) {
            listCustomerIds.add(Long.parseLong(customer));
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

        //sort Date desc in array
        listBeforeFromPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        var betweenPeriodDTO = erpMdModuleService.getBetweenPeriod(cid, uid, fromDate, toDate);

        var toPeriodDTO = erpMdModuleService.getPeriodByDate(cid, uid, toDate);

        var listBeforeToPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, toDate);

        var listAllPeriod = erpMdModuleService.getAllPeriodDTO(cid, uid);

        //sort Date desc in array
        listBeforeToPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

        listAllPeriod.sort(Comparator.comparing(PeriodDTO::getStartDate).reversed());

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

        var listAccCusHistoryBefore = accountCustomerHistoryRepo.listTrialBalance(cid, listPeriodIds, listAccountIds, listCustomerIds);

        var listCustomer = erpMdModuleService.listCustomer(cid, uid);

        if (customerIdSelected.compareTo(0L) != 0) {
            listCustomerIdsTemp.add(customerIdSelected);
        } else if (listAccCusHistoryBefore.size() > 0) {
            listCustomerIdsTemp.addAll(listAccCusHistoryBefore.stream().map(AccountCustomerHistory::getCustomerId).collect(Collectors.toList()));
        } else if (listCustomerIds.size() > 0 && listCustomerIds.get(0) != 0) {
            listCustomerIdsTemp.addAll(listCustomerIds);
        } else {
            listCustomerIdsTemp.addAll(listCustomer.stream().map(CustomerDTO::getId).collect(Collectors.toList()));
        }

        if (listAccCusHistoryBefore.size() > 0) {
            listAccountIdsTemp.addAll(listAccCusHistoryBefore.stream().map(AccountCustomerHistory::getAccountId).collect(Collectors.toList()));
        } else {
            listAccountIdsTemp.addAll(listAccountIds);
        }

        var listReport = offsettingItemRepo.getListReportAr(cid, listCustomerIdsTemp, listAccountIdsTemp, listBetweenFiscalYearIds, fromDate, toDateFilter);
        List<Instant> docDates = listReport.stream().map(OffSettingItemReportAr::getDocumentDate).distinct().sorted().toList();
        Set<Long> referenceItemIds = new HashSet<>();

        for (OffSettingItemReportAr offSettingItemReportAr : listReport) {
            referenceItemIds.add(offSettingItemReportAr.getReferenceCreditId());
            referenceItemIds.add(offSettingItemReportAr.getReferenceDebitId());
        }

        List<ArTransDetails> arTransDetails = arTransDetailsRepo.getByReport(cid, listAccountIds, docDates);
        Map<Long, ArTransDetails> arTransDetailsMap = arTransDetails.stream().collect(Collectors.toMap(ArTransDetails::getId, Function.identity()));

        List<GlTransDetails> glTransDetailsList = glTransDetailsRepo.findAllByCompanyIdAndStatusAndReferenceItemIdInOrIdIn(cid, Constants.ENTITY_ACTIVE, referenceItemIds, referenceItemIds);

        Map<Long, GlTransDetails> glTransDetailsMap = glTransDetailsList.stream().collect(Collectors.toMap(GlTransDetails::getId, Function.identity()));
        Map<Long, GlTransDetails> glTransDetailsMapDescVer1 =
                glTransDetailsList.stream()
                        .collect(Collectors.toMap(
                                GlTransDetails::getReferenceItemId,
                                Function.identity(),
                                (existing, replacement) -> existing
                        ));

        // Map số tiền CÓ DẤU của dòng AR nguồn (documentNumber|accountId|recordType -> localAmount),
        // ưu tiên dùng để hiển thị thay cho abs() từ offsetting — mirror của apSignedAmountMap trên
        // accountsPayablePaymentsReportVer3, xem resolveArOrGlSignedAmount().
        Map<String, BigDecimal> arSignedAmountMap = arTransDetailsRepo.getSignedAmountsByReport(cid, listAccountIds, docDates)
                .stream()
                .collect(Collectors.toMap(ApSignedAmountDTO::key, ApSignedAmountDTO::getLocalAmount, (a, b) -> a));

        // referenceCreditId/referenceDebitId của OffsettingAccountItem có thể là referenceItemId (bút
        // toán GL thuần, không có dòng ArTransDetails khớp) thay vì trực tiếp id của GlTransDetails —
        // cần map này để resolveArOrGlSignedAmount() tra được cả 2 trường hợp, xem GlSignedAmountResolver.
        Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType =
                GlSignedAmountResolver.buildRefItemIdRecordTypeMap(glTransDetailsList);

        Map<Long, List<OffSettingItemReportAr>> listReportGroupAccountId = listReport.stream().collect(Collectors.groupingBy(OffSettingItemReportAr::getAccountId));

        Map<String, AccountCustomerHistory> lineFromAccountCustomerMap = accountCustomerHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdAndCustomerIdInAndStatus(cid, listAccountIdsTemp.stream().collect(Collectors.toList()), fromPeriodDTO.getId(), listCustomerIdsTemp.stream().collect(Collectors.toList()), Constants.ENTITY_ACTIVE).stream().collect(Collectors.toMap(item -> ConstantsAccounting.genKeyAccount(item.getAccountId(), item.getCustomerId()), Function.identity()));

        // lấy các kỳ khác

        Map<String, List<AccountCustomerHistory>> lineFromAccountCustomerOthersMap = accountCustomerHistoryRepo.findByCompanyIdAndAccountIdInAndPeriodIdInAndCustomerIdInAndStatus(cid, listAccountIdsTemp.stream().collect(Collectors.toList()), listBeforeFromPeriod.stream().map(p -> p.getId()).collect(Collectors.toList()), listCustomerIdsTemp.stream().collect(Collectors.toList()), Constants.ENTITY_ACTIVE).stream().collect(Collectors.groupingBy(item -> ConstantsAccounting.genKeyAccount(item.getAccountId(), item.getCustomerId())));


        for (var accountLine : listAccountIdsTemp) {
            List<OffSettingItemReportAr> offSettingItemReportArs = listReportGroupAccountId.get(accountLine);
            var result = new ArrayList<ArAccountsReceivablePaymentsReportDTO>();

            ArAccountsReceivablePaymentsReportDTO resultLine = new ArAccountsReceivablePaymentsReportDTO();

            var sumOpenDebitAmount = BigDecimal.ZERO;
            var sumOpenCreditAmount = BigDecimal.ZERO;


            for (var customerLine : listCustomerIdsTemp) {
                var key = ConstantsAccounting.genKeyAccount(accountLine, customerLine);
                var lineFromAccountCustomerHistory = new AccountCustomerHistory();

                var sumAmount = BigDecimal.ZERO;

                if (!lineFromAccountCustomerMap.containsKey(key)) {
                    if (lineFromAccountCustomerOthersMap.containsKey(key)) {
                        List<AccountCustomerHistory> accountHistories = lineFromAccountCustomerOthersMap.get(key);

                        if (accountHistories != null && !accountHistories.isEmpty()) {
                            Comparator<AccountCustomerHistory> comParseAccount = (f1, f2) -> {
                                PeriodDTO periodDTO1 = listBeforeFromPeriodMap.get(f1.getPeriodId());
                                PeriodDTO periodDTO2 = listBeforeFromPeriodMap.get(f2.getPeriodId());
                                return periodDTO1.getStartDate().compareTo(periodDTO2.getStartDate());
                            };

                            accountHistories.sort(comParseAccount);

                            lineFromAccountCustomerHistory = accountHistories.stream().reduce((first, second) -> second).get();

                            if (lineFromAccountCustomerHistory != null && !lineFromAccountCustomerHistory.isNew()) {
                                sumAmount = lineFromAccountCustomerHistory.getEndBalance();
                            }
                        }
                    }
                } else {
                    lineFromAccountCustomerHistory = lineFromAccountCustomerMap.get(key);
                    if (lineFromAccountCustomerHistory != null && !lineFromAccountCustomerHistory.isNew()) {
                        sumAmount = lineFromAccountCustomerHistory.getOpenDebitBalance().add(lineFromAccountCustomerHistory.getOpenCreditBalance());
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

            var sumDebitAmount = BigDecimal.ZERO;
            var sumCreditAmount = BigDecimal.ZERO;
            // Số dư lũy kế chạy qua từng dòng chứng từ — khai báo ở scope ngoài if để "So du cuoi
            // thang" phía dưới lấy lại được giá trị cuối cùng thay vì tính lại từ đầu (xem chỗ dùng).
            var sumCreditTopLine = sumOpenCreditAmount;
            var sumDebitTopLine = sumOpenDebitAmount;

            if (offSettingItemReportArs != null) {

                for (OffSettingItemReportAr offSettingItemReportAr : offSettingItemReportArs) {

                    var sumCreditTopLineCopy = sumCreditTopLine.abs();
                    var sumDebitTopLineCopy = sumDebitTopLine.abs();

                    Long idTransArDebit = glTransDetailsMap.containsKey(offSettingItemReportAr.getReferenceDebitId()) ? glTransDetailsMap.get(offSettingItemReportAr.getReferenceDebitId()).getReferenceItemId() : null;
                    Long customerDebit = idTransArDebit != null && arTransDetailsMap.containsKey(idTransArDebit) ? arTransDetailsMap.get(idTransArDebit).getCustomerId() : null;

                    Long idTransArCredit = glTransDetailsMap.containsKey(offSettingItemReportAr.getReferenceCreditId()) ? glTransDetailsMap.get(offSettingItemReportAr.getReferenceCreditId()).getReferenceItemId() : null;
                    Long customerCredit = idTransArCredit != null && arTransDetailsMap.containsKey(idTransArCredit) ? arTransDetailsMap.get(idTransArCredit).getCustomerId() : null;

                    // loc custommer (rỗng -> không có khách hàng nào để lọc, bỏ qua điều kiện này)
                    if (isReportTrialBalance(offSettingItemReportAr, accountLine, customerDebit, customerCredit)
                            && (listCustomerIdsTemp.isEmpty() || listCustomerIdsTemp.contains(offSettingItemReportAr.getCustomerId()))) {
                        resultLine = new ArAccountsReceivablePaymentsReportDTO();
                        resultLine.setAccountId(accountLine);
                        resultLine.setDocumentDate(offSettingItemReportAr.getDocumentDate());
                        resultLine.setCustomerId(offSettingItemReportAr.getCustomerId());
                        resultLine.setPostingDate(offSettingItemReportAr.getPostingDate());
                        resultLine.setDocumentNumber(offSettingItemReportAr.getDocumentNumber());
                        resultLine.setTransHeaderId(offSettingItemReportAr.getTransHeaderId());
                        resultLine.setArDocType(offSettingItemReportAr.getArDocType());

                        Long debitAcct = offSettingItemReportAr.getDebitAcct();
                        Long creditAcct = offSettingItemReportAr.getCreditAcct();
                        BigDecimal localAmount = offSettingItemReportAr.getLocalAmount();
                        // Check desc
                        GlTransDetails glTransDetails = glTransDetailsMap.getOrDefault(debitAcct.equals(accountLine) ? offSettingItemReportAr.getReferenceCreditId() : offSettingItemReportAr.getReferenceDebitId(), new GlTransDetails());
                        resultLine.setDescription(glTransDetails.getDescription());
                        if (glTransDetails.getDescription() == null || glTransDetails.getDescription().isEmpty()) {
                            GlTransDetails glTransDetails2 = glTransDetailsMapDescVer1.getOrDefault(debitAcct.equals(accountLine) ? offSettingItemReportAr.getReferenceCreditId() : offSettingItemReportAr.getReferenceDebitId(), new GlTransDetails());
                            resultLine.setDescription(glTransDetails2.getDescription());
                        }

                        // Handle amounts and offset accounts
                        if (!debitAcct.equals(creditAcct)) {
                            if (creditAcct.equals(accountLine)) {
                                resultLine.setOffsetAccountId(debitAcct);
                                resultLine.setLocalCreditAmount(localAmount);
                                resultLine.setLocalCreditAmountSigned(resolveArOrGlSignedAmount(
                                        arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap, offSettingItemReportAr.getDocumentNumber(),
                                        accountLine, Constants.TRANSACTION_RECORD_TYPE_CREDIT, offSettingItemReportAr.getReferenceCreditId()));
                            } else if (debitAcct.equals(accountLine)) {
                                resultLine.setOffsetAccountId(creditAcct);
                                resultLine.setLocalDebitAmount(localAmount);
                                resultLine.setLocalDebitAmountSigned(resolveArOrGlSignedAmount(
                                        arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap, offSettingItemReportAr.getDocumentNumber(),
                                        accountLine, Constants.TRANSACTION_RECORD_TYPE_DEBIT, offSettingItemReportAr.getReferenceDebitId()));
                            }
                        } else {
                            if (customerCredit != null && offSettingItemReportAr.getCreditAcct().equals(accountLine) && customerCredit.equals(offSettingItemReportAr.getCustomerId())) {
                                resultLine.setOffsetAccountId(offSettingItemReportAr.getDebitAcct());

                                resultLine.setLocalCreditAmount(localAmount);
                                resultLine.setLocalCreditAmountSigned(resolveArOrGlSignedAmount(
                                        arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap, offSettingItemReportAr.getDocumentNumber(),
                                        accountLine, Constants.TRANSACTION_RECORD_TYPE_CREDIT, offSettingItemReportAr.getReferenceCreditId()));
                            } else if (customerDebit != null && offSettingItemReportAr.getDebitAcct().equals(accountLine) && customerDebit.equals(offSettingItemReportAr.getCustomerId())) {
                                resultLine.setOffsetAccountId(offSettingItemReportAr.getCreditAcct());

                                resultLine.setLocalDebitAmount(localAmount);
                                resultLine.setLocalDebitAmountSigned(resolveArOrGlSignedAmount(
                                        arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap, offSettingItemReportAr.getDocumentNumber(),
                                        accountLine, Constants.TRANSACTION_RECORD_TYPE_DEBIT, offSettingItemReportAr.getReferenceDebitId()));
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

                        // localCreditAmount/localDebitAmount ở trên dùng giá trị DƯƠNG (từ offsetting,
                        // abs()) — phải đảo dấu ở ĐÂY, TRƯỚC khi dùng để tính balance lũy kế phía dưới
                        // (bản trước đặt khối này SAU balance nên sign-fix không hề ảnh hưởng tới balance,
                        // chỉ sửa giá trị hiển thị cuối — balance vẫn cộng sai chiều cho mọi dòng bị "hạch
                        // toán âm"). Dấu hiển thị lấy NGƯỢC với dấu của localCreditAmountSigned/
                        // localDebitAmountSigned (số tiền có dấu thực tế, đọc thẳng từ ArTransDetails/
                        // GlTransDetails nguồn) để phản ánh đúng bản chất từng chứng từ — kể cả case "hạch
                        // toán âm" bị lệch quy ước dấu — thay vì luôn ép về âm như trước. Nếu không resolve
                        // được (null), fallback về hành vi cũ. Mirror của accountsPayablePaymentsReportVer3 (AP).
                        if (resultLine.getLocalCreditAmount() != null) {
                            BigDecimal creditAbs = resultLine.getLocalCreditAmount().abs();
                            BigDecimal creditSigned = resultLine.getLocalCreditAmountSigned();
                            resultLine.setLocalCreditAmount(
                                    creditSigned != null && creditSigned.signum() < 0 ? creditAbs : creditAbs.negate()
                            );
                        }

                        // Quy ước dấu RAW cho vế Nợ ngược với vế Có (mirror GlSignedAmountResolver.resolvePair):
                        // bình thường raw >=0, hạch toán âm thì raw <0 — nên điều kiện đảo dấu ở đây NGƯỢC
                        // với khối Có ngay trên.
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
                        // âm". Mirror của accountsPayablePaymentsReportVer3 (AP).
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
            }

            //Set Tong so phat sinh
            resultLine = new ArAccountsReceivablePaymentsReportDTO();
            resultLine.setDescription(ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v());
            resultLine.setLocalDebitAmount(sumDebitAmount);
            // Không negate() ở đây — sumCreditAmount đã được cộng dồn từ localCreditAmount của từng
            // dòng chứng từ phía trên (đã set đúng dấu hiển thị theo hạch toán âm/bình thường), nên
            // dòng tổng chỉ cần dùng thẳng, đối xứng với sumDebitAmount ở vế Nợ. Mirror
            // accountsPayablePaymentsReportVer3 (AP) — bên đó không negate(); negate() cũ ở đây làm
            // đảo dấu "Phát sinh Có" so với tổng thực tế (và so với AccountCustomerHistoryService#
            // listTrialBalanceV2 tính trên cùng dữ liệu).
            resultLine.setLocalCreditAmount(sumCreditAmount);
            resultLine.setAccountId(accountLine);
            result.add(resultLine);


            //Set So du cuoi thang — lấy từ số dư LŨY KẾ đã chạy qua từng dòng chứng từ
            // (sumDebitTopLine/sumCreditTopLine, cập nhật ngay sau mỗi dòng ở vòng lặp phía trên),
            // KHÔNG tính lại bằng công thức riêng từ sumOpenDebitAmount/sumOpenCreditAmount/
            // sumDebitAmount/sumCreditAmount. Công thức tính lại chỉ đúng khi mọi offsetting item đều
            // rơi đúng bên debit/credit theo cấu trúc gốc; một khi có chứng từ bị lệch (hạch toán âm /
            // vào sai bên), công thức tính lại có thể lệch khỏi số dư thực tế đã hiển thị ở dòng chứng
            // từ cuối cùng ngay phía trên. Dùng lại sumDebitTopLine/sumCreditTopLine đảm bảo "Số dư
            // cuối kỳ" LUÔN khớp với số dư của dòng chứng từ cuối cùng. Mirror của
            // accountsPayablePaymentsReportVer3 (AP).
            BigDecimal closingBalance = sumDebitTopLine.subtract(sumCreditTopLine);

            resultLine = new ArAccountsReceivablePaymentsReportDTO();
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

            if (!result.isEmpty()) {
                result.stream().filter(a -> a.getDescription() == null || (a.getDescription() != null && !a.getDescription().equals(ConstantsAccounting.TRANSACTION_PERIOD.END_BALANCE.v()) && !a.getDescription().equals(ConstantsAccounting.TRANSACTION_PERIOD.ARISED_AMOUNT.v()) && !a.getDescription().equals(ConstantsAccounting.TRANSACTION_PERIOD.OPEN_BALANCE.v()))).map(a -> {
                    if (a.getDocumentNumber() == null) {
                        a.setDocumentNumber("");
                    }
                    if (a.getDescription() == null) {
                        a.setDescription("");
                    }
                    return a;
                }).collect(Collectors.toList());
                response.addAll(result);
            }
        }
        return response;
    }

    /**
     * Trả về số tiền CÓ DẤU thực sự của 1 dòng report (dùng cho localDebitAmountSigned/
     * localCreditAmountSigned trên accountsReceivablePaymentsReportVer3), ưu tiên lấy từ
     * ArTransDetails nguồn (documentNumber+accountId+recordType); nếu bút toán không xuất phát
     * từ AR (GL thuần, không có dòng AR tương ứng) thì fallback tra GlTransDetails — thử referenceItemId
     * (mapRefItemIdAndRecordType) trước, cuối cùng mới tra trực tiếp theo id (glDetailIdFallback có thể
     * là 1 trong 2 loại tùy nguồn tạo offsetting item, xem GlSignedAmountResolver). Thiếu bước
     * referenceItemId sẽ bỏ sót các bút toán GL thuần (không có ArTransDetails khớp) — dấu vẫn hiện sai
     * dù đã có arSignedAmountMap. Mirror của ApTransHeaderService#resolveApOrGlSignedAmount.
     */
    private BigDecimal resolveArOrGlSignedAmount(Map<String, BigDecimal> arSignedAmountMap,
                                                 Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType,
                                                 Map<Long, GlTransDetails> glTransDetailsMap,
                                                 String documentNumber, Long accountId, Integer recordType,
                                                 Long glDetailIdFallback) {
        String key = documentNumber + "|" + accountId + "|" + recordType;
        BigDecimal fromAr = arSignedAmountMap.get(key);
        if (fromAr != null) {
            return fromAr;
        }
        return GlSignedAmountResolver.resolveSignedAmount(mapRefItemIdAndRecordType, glTransDetailsMap, glDetailIdFallback, recordType, null);
    }

    /**
     * Trả về magnitude (dương) hoặc -magnitude (âm, nếu chứng từ bị "hạch toán âm" — dấu ngược quy
     * ước Nợ/Có bình thường) — dùng cho cả cộng dồn sumDebitAmount/sumCreditAmount lẫn hiển thị
     * từng dòng trên trialBalanceDetailReportV2. Ưu tiên tra dấu THẬT qua resolveArOrGlSignedAmount();
     * không tra được (null) thì fallback giữ nguyên abs() như hành vi cũ (an toàn hơn giả định sai dấu).
     * <p>
     * QUY ƯỚC DẤU RAW không đối xứng theo recordType (mirror GlSignedAmountResolver.resolvePair —
     * verify thực tế qua accounts-payable-payments-ver2/localCreditAmountSigned cho PKT-202607-00040:
     * dòng Có bình thường raw &lt;=0, hạch toán âm thì raw &gt;0; dòng Nợ thì NGƯỢC LẠI — bình thường
     * raw &gt;=0, hạch toán âm thì raw &lt;0). Dùng chung 1 ngưỡng "raw &lt; 0 ⟹ hạch toán âm" cho cả
     * 2 vế (như bản trước) là SAI cho vế Có. Mirror của ApTransHeaderService#signedApAmount.
     */
    private BigDecimal signedArAmount(Map<String, BigDecimal> arSignedAmountMap,
                                      Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType,
                                      Map<Long, GlTransDetails> glTransDetailsMap,
                                      String documentNumber, Long accountId, Integer recordType, Long referenceIdFallback,
                                      BigDecimal magnitudeFallback) {
        BigDecimal signed = resolveArOrGlSignedAmount(arSignedAmountMap, mapRefItemIdAndRecordType, glTransDetailsMap, documentNumber, accountId, recordType, referenceIdFallback);
        BigDecimal magnitude = magnitudeFallback == null ? BigDecimal.ZERO : magnitudeFallback.abs();
        if (signed == null) {
            return magnitude;
        }
        boolean reversed = Constants.TRANSACTION_RECORD_TYPE_CREDIT.equals(recordType)
                ? signed.signum() > 0
                : signed.signum() < 0;
        return reversed ? magnitude.negate() : magnitude;
    }

    public Boolean existsByCoaId(Long cid, String uid, Long sobId) {
        return repo.existsByCoaId(cid, sobId, Constants.ENTITY_ACTIVE);
    }

    public List<String> accountInTransaction(Long cid, String uid, List<Long> headerIds) {
        List<String> response = new ArrayList<>();

        List<ArTransHeader> arTransHeaders = repo.findAllByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, headerIds);

        List<ArTransDetails> arTransDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdInAndStatus(cid, headerIds, Constants.ENTITY_ACTIVE);

        List<Long> accountIds = arTransDetails.stream().map(ArTransDetails::getAccountId).collect(Collectors.toList());

        var accounts = erpMdModuleService.listAccountByIds(cid, uid, new HashSet<>(accountIds));

        var periods = arTransHeaders.stream().map(ArTransHeader::getPeriodId).collect(Collectors.toList());

        Map<Long, List<ArTransDetails>> localAmountOfAccount = arTransDetails.stream().collect(Collectors.groupingBy(ArTransDetails::getAccountId));

        Map<Long, ErpAccountDTO> ErpAccountDTOMap = accounts.stream().collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity()));

        List<AccountHistory> accountHistories = accountHistoryService.getListAccountHistoryByAccountIds(cid, accountIds, periods);

        Map<Long, List<AccountHistory>> accountHistoryMap = accountHistories.stream().collect(Collectors.groupingBy(AccountHistory::getAccountId));

        accountHistoryMap.forEach((accountId, detail) -> {
            BigDecimal endBalance = detail.stream().map(AccountHistory::getEndBalance).reduce(BigDecimal.ZERO, BigDecimal::add);

            List<ArTransDetails> arTransDetailsAccount = localAmountOfAccount.get(accountId);

            BigDecimal localAmount = arTransDetailsAccount.stream().map(ArTransDetails::getLocalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

            if (ErpAccountDTOMap.get(accountId).getAccountType().equals(Constants.RECON_ACCOUNT_TYPE.account.v()) && endBalance.add(localAmount).compareTo(BigDecimal.ZERO) < 0) {
                response.add(ErpAccountDTOMap.get(accountId).getAccountCode());
            }
        });

        return response;
    }

    public Object exportTrialBalanceDetail(Long cid, String uid, String customerIds, Long customerId, String accountIds, String offsetAccountIds, Instant fromDate, Instant toDate, MultipartFile file, String type) throws Exception {
        var result = trialBalanceDetailReportV2(cid, uid, customerIds, customerId, accountIds, offsetAccountIds, "", fromDate, toDate);
        var listAccount = repo.findAllAccountByCompanyId(cid);


        List<Map<String, Object>> mappedResult = new ArrayList<>();
        Long previousAccountId = null;

        for (ArTrialBalanceDetailReportDTO dto : result) {
            Long currentAccountId = dto.getAccountId();
            if (previousAccountId != null && !currentAccountId.equals(previousAccountId)) {
                Map<String, Object> nullMap = new HashMap<>();
                nullMap.put("documentNumber", null);
                nullMap.put("postingDate", null);
                nullMap.put("offsetAccountId", null);
                nullMap.put("debitAmount", null);
                nullMap.put("creditAmount", null);
                nullMap.put("noted", null);
                nullMap.put("customerId", null);
                nullMap.put("accountId", null);
                nullMap.put("invoiceNumber", null);
                nullMap.put("description", null);
                mappedResult.add(nullMap);
            }

            Map<String, Object> map = new HashMap<>();
            map.put("documentNumber", dto.getDocumentNumber());
            map.put("postingDate", dto.getPostingDate());
            map.put("offsetAccountId", dto.getOffsetAccountId());
            map.put("debitAmount", formatAmount(dto.getDebitAmount().abs()));
            map.put("creditAmount", formatAmount(dto.getCreditAmount().abs()));
            map.put("noted", dto.getNoted());
            map.put("customerId", dto.getCustomerId());
            map.put("accountId", dto.getAccountId());
            map.put("invoiceNumber", dto.getInvoiceNumber());
            map.put("description", dto.getDescription());
            mappedResult.add(map);

            previousAccountId = currentAccountId;
        }


        List<Map<String, Object>> modifiedResult = new ArrayList<>();

        for (Map<String, Object> objectMap : mappedResult) {
            Map<String, Object> modifiableMap = new HashMap<>(objectMap);

            Object accountId = modifiableMap.get("accountId");
            for (Map<String, Object> t : listAccount) {
                Object id = t.get("id");

                if (id != null && accountId != null) {
                    if (Long.valueOf(id.toString()).equals(Long.valueOf(accountId.toString()))) {
                        modifiableMap.put("accountCode", t.get("account_code") + "_" + t.get("account_name"));
                        break;
                    }
                }
            }

            Object offsetAccountId = modifiableMap.get("offsetAccountId");
            for (Map<String, Object> t : listAccount) {
                Object id = t.get("id");

                if (id != null && offsetAccountId != null) {
                    if (Long.valueOf(id.toString()).equals(Long.valueOf(offsetAccountId.toString()))) {
                        modifiableMap.put("offsetAccountCode", t.get("account_code"));
                        break;
                    }
                }
            }

            String description = (String) modifiableMap.get("description");
            if (description != null) {
                switch (description) {
                    case "1":
                        modifiableMap.put("description", "Số dư đầu tháng");
                        break;
                    case "2":
                        modifiableMap.put("description", "Tổng số phát sinh");
                        System.out.println("Tổng số phát sinh");
                        break;
                    case "3":
                        modifiableMap.put("description", "Số dư cuối tháng");
                        System.out.println("Số dư cuối tháng");
                        break;
                    default:
                        break;
                }
            }


            modifiedResult.add(modifiableMap);
        }

        for (int i = 0; i < result.size(); i++) {
            mappedResult.set(i, modifiedResult.get(i));
        }

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return TrialBalanceDetailexport(cid, uid, file, listDataFieldsTemplate, mappedResult, type);
    }

    public ResponseEntity TrialBalanceDetailexport(Long cid, String uid, MultipartFile file, Map<String, Object> listDataFieldsTemplate, Object result, String type) throws Exception {
        InputStream inputStream = null;
        if (file != null) {
            try {
                inputStream = file.getInputStream();
            } catch (Exception ex) {
                System.out.println(ex);
            }
        }

        if (inputStream != null) {
            Workbook workbook = new XSSFWorkbook(inputStream);
            Sheet sheet = workbook.getSheetAt(0); // Lấy sheet đầu tiên, bạn có thể thay đổi nếu cần
            for (Row row : sheet) {
                for (Cell cell : row) {
                    if (cell.getCellType() == CellType.STRING) {
                        String cellValue = cell.getStringCellValue();
                        for (Map.Entry<String, Object> entry : listDataFieldsTemplate.entrySet()) {
                            String placeholder = "${" + entry.getKey() + "}";
                            if (cellValue.contains(placeholder)) {
                                cellValue = cellValue.replace(placeholder, entry.getValue().toString());
                            }
                        }
                        cell.setCellValue(cellValue);
                    }
                }
            }

            // Ghi workbook đã cập nhật vào một ByteArrayOutputStream
            ByteArrayOutputStream updatedInputStream = new ByteArrayOutputStream();
            workbook.write(updatedInputStream);
            workbook.close();
            inputStream.close();

            // Đổi inputStream thành updatedInputStream
            inputStream = new ByteArrayInputStream(updatedInputStream.toByteArray());
        }

        List<Map<String, Object>> listResult = (List<Map<String, Object>>) result;
        //tao format ListExcelSheet
        ExcelSheet excelSheet = new ExcelSheet();
        //ten trung voi ten sheet trong template hoac de trong
        excelSheet.setName("Sheet1");
        excelSheet.setCode("Sheet1");
        //tao style cho sheet
        Map<String, Object> styleExcelSheet = new HashMap<>();
        Map<String, Object> paperSetup = new HashMap<>();
        paperSetup.put("orientation", PageOrientationType.LANDSCAPE);
        styleExcelSheet.put("paperSetup", paperSetup);
        excelSheet.setStyle(styleExcelSheet);
        // tao cac cot
        // cai nay tu tao kieu gi ra List<ExcelColumn> tuong ung voi cac cot trong file excel
        List<ExcelHeader> listHeader = new LinkedList<>();

        //custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);
        //custom style align giua
        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_CENTER_KEY);

        ExcelHeader cellDocument1 = new ExcelHeader("document", ConstantsAccounting.getLocalisedText("document"), styleAlignLeft);
        cellDocument1.setChildren(List.of(new ExcelHeader("accountCode", ConstantsAccounting.getLocalisedText("account-code"), styleAlignLeft), new ExcelHeader("documentNumber", ConstantsAccounting.getLocalisedText("document-number"), styleAlignLeft)));
        new ExcelHeader("postingDate", ConstantsAccounting.getLocalisedText("posting-date"), styleAlignLeft);
        listHeader.add(cellDocument1);

        listHeader.add(new ExcelHeader("invoiceNumber", ConstantsAccounting.getLocalisedText("invoice-number"), styleAlignLeft));
        listHeader.add(new ExcelHeader("description", ConstantsAccounting.getLocalisedText("description"), styleAlignLeft));
        listHeader.add(new ExcelHeader("offsetAccountCode", ConstantsAccounting.getLocalisedText("offset-account-code"), styleAlignLeft));

        ExcelHeader cellDocument2 = new ExcelHeader("amount", ConstantsAccounting.getLocalisedText("amount"), styleAlignLeft);
        cellDocument2.setChildren(List.of(new ExcelHeader("debitAmount", ConstantsAccounting.getLocalisedText("debit"), styleAlignLeft), new ExcelHeader("creditAmount", ConstantsAccounting.getLocalisedText("credit"), styleAlignLeft)));
        listHeader.add(cellDocument2);

        listHeader.add(new ExcelHeader("noted", ConstantsAccounting.getLocalisedText("noted"), styleAlignLeft));


        excelSheet.setHeaders(listHeader);
        excelSheet.setBody(listResult.stream().map(r -> {
            ExcelRow row = new ExcelRow();
            row.setData(r);
            return row;
        }).collect(Collectors.toList()));

        List<ExcelSheet> excelSheets = List.of(excelSheet);
        //goi ham xu ly export
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

        if (type.trim().equals("pdf")) {
            processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
        } else if (type.trim().equals("excel")) {
            processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
        } else {
            throw new BusinessException(Constants.ValidationCode.type_not_found);
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        if (type.trim().equals("pdf")) {
            headers.setContentDispositionFormData("attachment", "example.pdf");
        } else if (type.trim().equals("excel")) {
            headers.setContentDispositionFormData("attachment", "example.xlsx");
        }
        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }


    public Object exportAccountsReceivablePayments(Long cid, String uid, String customerIds, Long customerId, String accountIds, String offsetAccountIds, String search, Instant fromDate, Instant toDate, MultipartFile file, String type) throws Exception {
        var result = accountsReceivablePaymentsReportVer3(cid, uid, customerIds, customerId, accountIds, offsetAccountIds, search, fromDate, toDate);
        var listAccount = repo.findAllAccountByCompanyId(cid);
        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        List<Map<String, Object>> modifiedResult = new ArrayList<>();

        List<Map<String, Object>> mappedResult = new ArrayList<>();
        Long previousAccountId = null;

        for (ArAccountsReceivablePaymentsReportDTO dto : result) {
            Long currentAccountId = dto.getAccountId();
            if (previousAccountId != null && !currentAccountId.equals(previousAccountId)) {
                Map<String, Object> nullMap = new HashMap<>();
                nullMap.put("accountId", null);
                nullMap.put("postingDate", null);
                nullMap.put("documentNumber", null);
                nullMap.put("documentDate", null);
                nullMap.put("description", null);
                nullMap.put("offsetAccountId", null);
                nullMap.put("accountDebitBalance", null);
                nullMap.put("accountCreditBalance", null);
                nullMap.put("discountDueDate", null);
                mappedResult.add(nullMap);
            }

            Map<String, Object> map = new HashMap<>();
            map.put("accountId", dto.getAccountId());
            map.put("postingDate", dto.getPostingDate());
            map.put("documentNumber", dto.getDocumentNumber());
            map.put("documentDate", dto.getDocumentDate());
            map.put("description", dto.getDescription());
            map.put("offsetAccountId", dto.getOffsetAccountId());
            map.put("localDebitAmount", formatAmount(dto.getLocalDebitAmount().abs()));
            map.put("localCreditAmount", formatAmount(dto.getLocalCreditAmount().abs()));
            map.put("accountDebitBalance", formatAmount(dto.getAccountDebitBalance().abs()));
            map.put("accountCreditBalance", formatAmount(dto.getAccountCreditBalance().abs()));
            map.put("discountDueDate", dto.getDiscountDueDate());
            mappedResult.add(map);

            previousAccountId = currentAccountId;
        }


        for (Map<String, Object> objectMap : mappedResult) {
            Map<String, Object> modifiableMap = new HashMap<>(objectMap);

            Object accountId = modifiableMap.get("accountId");
            for (Map<String, Object> t : listAccount) {
                Object id = t.get("id");

                if (id != null && accountId != null) {
                    if (Long.valueOf(id.toString()).equals(Long.valueOf(accountId.toString()))) {
                        modifiableMap.put("accountCode", t.get("account_code") + "_" + t.get("account_name"));
                        break;
                    }
                }
            }

            Object offsetAccountId = modifiableMap.get("offsetAccountId");
            for (Map<String, Object> t : listAccount) {
                Object id = t.get("id");

                if (id != null && offsetAccountId != null) {
                    if (Long.valueOf(id.toString()).equals(Long.valueOf(offsetAccountId.toString()))) {
                        modifiableMap.put("offsetAccountCode", t.get("account_code"));
                        break;
                    }
                }
            }

            String description = (String) modifiableMap.get("description");
            if (description != null) {
                switch (description) {
                    case "1":
                        modifiableMap.put("description", "Số dư đầu tháng");
                        break;
                    case "2":
                        modifiableMap.put("description", "Tổng số phát sinh");
                        System.out.println("Tổng số phát sinh");
                        break;
                    case "3":
                        modifiableMap.put("description", "Số dư cuối tháng");
                        System.out.println("Số dư cuối tháng");
                        break;
                    default:
                        break;
                }
            }


            modifiedResult.add(modifiableMap);
        }

        for (int i = 0; i < result.size(); i++) {
            mappedResult.set(i, modifiedResult.get(i));
        }

        return exportAccountsReceivablePayments(cid, uid, file, listDataFieldsTemplate, mappedResult, type);
    }

    public ResponseEntity exportAccountsReceivablePayments(Long cid, String uid, MultipartFile file, Map<String, Object> listDataFieldsTemplate, Object result, String type) throws Exception {
        InputStream inputStream = null;
        if (file != null) {
            try {
                inputStream = file.getInputStream();
            } catch (Exception ex) {
                System.out.println(ex);
            }
        }

        if (inputStream != null) {
            Workbook workbook = new XSSFWorkbook(inputStream);
            Sheet sheet = workbook.getSheetAt(0); // Lấy sheet đầu tiên, bạn có thể thay đổi nếu cần
            for (Row row : sheet) {
                for (Cell cell : row) {
                    if (cell.getCellType() == CellType.STRING) {
                        String cellValue = cell.getStringCellValue();
                        for (Map.Entry<String, Object> entry : listDataFieldsTemplate.entrySet()) {
                            String placeholder = "${" + entry.getKey() + "}";
                            if (cellValue.contains(placeholder)) {
                                cellValue = cellValue.replace(placeholder, entry.getValue().toString());
                            }
                        }
                        cell.setCellValue(cellValue);
                    }
                }
            }

            // Ghi workbook đã cập nhật vào một ByteArrayOutputStream
            ByteArrayOutputStream updatedInputStream = new ByteArrayOutputStream();
            workbook.write(updatedInputStream);
            workbook.close();
            inputStream.close();

            // Đổi inputStream thành updatedInputStream
            inputStream = new ByteArrayInputStream(updatedInputStream.toByteArray());
        }

        List<Map<String, Object>> listResult = (List<Map<String, Object>>) result;
        //tao format ListExcelSheet
        ExcelSheet excelSheet = new ExcelSheet();
        //ten trung voi ten sheet trong template hoac de trong
        excelSheet.setName("Sheet1");
        excelSheet.setCode("Sheet1");
        //tao style cho sheet
        Map<String, Object> styleExcelSheet = new HashMap<>();
        Map<String, Object> paperSetup = new HashMap<>();
        paperSetup.put("orientation", PageOrientationType.LANDSCAPE);
        styleExcelSheet.put("paperSetup", paperSetup);
        excelSheet.setStyle(styleExcelSheet);
        // tao cac cot
        // cai nay tu tao kieu gi ra List<ExcelColumn> tuong ung voi cac cot trong file excel
        List<ExcelHeader> listHeader = new LinkedList<>();

        //custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);
        //custom style align giua
        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_CENTER_KEY);


        listHeader.add(new ExcelHeader("accountCode", ConstantsAccounting.getLocalisedText("account_code"), styleAlignLeft));
        listHeader.add(new ExcelHeader("postingDate", ConstantsAccounting.getLocalisedText("posting-date"), styleAlignLeft));

        ExcelHeader cellDocument1 = new ExcelHeader("document", ConstantsAccounting.getLocalisedText("document"), styleAlignLeft);
        cellDocument1.setChildren(List.of(new ExcelHeader("documentNumber", ConstantsAccounting.getLocalisedText("document-number"), styleAlignLeft), new ExcelHeader("documentDate", ConstantsAccounting.getLocalisedText("document-date"), styleAlignLeft)));
        listHeader.add(cellDocument1);

        listHeader.add(new ExcelHeader("description", ConstantsAccounting.getLocalisedText("description"), styleAlignLeft));
        listHeader.add(new ExcelHeader("offsetAccountCode", ConstantsAccounting.getLocalisedText("offset-account-code"), styleAlignLeft));
        listHeader.add(new ExcelHeader("discountDueDate", ConstantsAccounting.getLocalisedText("discount-due-date"), styleAlignLeft));

        ExcelHeader cellDocument2 = new ExcelHeader("amount", ConstantsAccounting.getLocalisedText("amount"), styleAlignLeft);
        cellDocument2.setChildren(List.of(new ExcelHeader("localDebitAmount", ConstantsAccounting.getLocalisedText("debit"), styleAlignLeft), new ExcelHeader("localCreditAmount", ConstantsAccounting.getLocalisedText("credit"), styleAlignLeft)));
        listHeader.add(cellDocument2);

        ExcelHeader cellDocument3 = new ExcelHeader("amount", ConstantsAccounting.getLocalisedText("amount"), styleAlignLeft);
        cellDocument3.setChildren(List.of(new ExcelHeader("accountDebitBalance", ConstantsAccounting.getLocalisedText("debit"), styleAlignLeft), new ExcelHeader("accountCreditBalance", ConstantsAccounting.getLocalisedText("credit"), styleAlignLeft)));
        listHeader.add(cellDocument3);


        listHeader.add(new ExcelHeader("noted", ConstantsAccounting.getLocalisedText("noted"), styleAlignLeft));


        excelSheet.setHeaders(listHeader);
        excelSheet.setBody(listResult.stream().map(r -> {
            ExcelRow row = new ExcelRow();
            row.setData(r);
            return row;
        }).collect(Collectors.toList()));

        List<ExcelSheet> excelSheets = List.of(excelSheet);
        //goi ham xu ly export
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

        if (type.trim().equals("pdf")) {
            processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
        } else if (type.trim().equals("excel")) {
            processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
        } else {
            throw new BusinessException(Constants.ValidationCode.type_not_found);
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        if (type.trim().equals("pdf")) {
            headers.setContentDispositionFormData("attachment", "example.pdf");
        } else if (type.trim().equals("excel")) {
            headers.setContentDispositionFormData("attachment", "example.xlsx");
        }
        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }


    public Object exportListInvoiceReport(Long cid, String uid, Instant fromDateInvoice, Instant toDateInvoice, Instant fromDate, Instant toDate, MultipartFile file, String type) throws Exception {
        var result = listInvoiceReport(cid, uid, fromDate, toDate, fromDateInvoice, toDateInvoice);

        var listTax = repo.findAllTaxByCompanyId(cid);
        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        List<Map<String, Object>> modifiedResult = new ArrayList<>();

        List<Map<String, Object>> mappedResult = new ArrayList<>();
        Long previousTaxId = null;

        for (SalesInvoiceListReportDTO dto : result) {
            Long currentTaxId = dto.getTaxId();
            if (previousTaxId != null && !currentTaxId.equals(previousTaxId)) {
                Map<String, Object> nullMap = new HashMap<>();
                mappedResult.add(nullMap);
            }

            Map<String, Object> map = new HashMap<>();
            if (dto.getLevel() != null && dto.getLevel() != 0) {
                map.put("level", dto.getLevel());
            }
            if (dto.getLevel() != null && dto.getLevel() == 0) {
                map.put("level", "Tổng Cộng");
            }
            map.put("taxId", dto.getTaxId());
            map.put("invoiceFormat", dto.getInvoiceFormat());
            map.put("invoiceSign", dto.getInvoiceSign());
            map.put("invoiceNumber", dto.getInvoiceNumber());
            map.put("invoiceDate", dto.getInvoiceDate());
            map.put("salesPersonName", dto.getSalesPersonName());
            map.put("salesPersonTaxCode", dto.getSalesPersonTaxCode());
            map.put("revenueNonTax", formatAmount(dto.getRevenueNonTax()));
            map.put("gtgtHaveDeducted", formatAmount(dto.getGtgtHaveDeducted()));
            map.put("noted", dto.getNoted());
            mappedResult.add(map);

            previousTaxId = currentTaxId;
        }


        for (Map<String, Object> objectMap : mappedResult) {
            Map<String, Object> modifiableMap = new HashMap<>(objectMap);

            Object taxId = modifiableMap.get("taxId");
            for (Map<String, Object> t : listTax) {
                Object id = t.get("id");

                if (id != null && taxId != null) {
                    if (Long.valueOf(id.toString()).equals(Long.valueOf(taxId.toString()))) {
                        modifiableMap.put("taxName", t.get("tax_name"));
                        break;
                    }
                }
            }


            modifiedResult.add(modifiableMap);
        }

        for (int i = 0; i < result.size(); i++) {
            mappedResult.set(i, modifiedResult.get(i));
        }

        return listInvoiceReportExport(cid, uid, file, listDataFieldsTemplate, mappedResult, type);

    }


    public ResponseEntity listInvoiceReportExport(Long cid, String uid, MultipartFile file, Map<String, Object> listDataFieldsTemplate, Object result, String type) throws Exception {
        InputStream inputStream = null;
        if (file != null) {
            try {
                inputStream = file.getInputStream();
            } catch (Exception ex) {
                System.out.println(ex);
            }
        }

        if (inputStream != null) {
            Workbook workbook = new XSSFWorkbook(inputStream);
            Sheet sheet = workbook.getSheetAt(0); // Lấy sheet đầu tiên, bạn có thể thay đổi nếu cần
            for (Row row : sheet) {
                for (Cell cell : row) {
                    if (cell.getCellType() == CellType.STRING) {
                        String cellValue = cell.getStringCellValue();
                        for (Map.Entry<String, Object> entry : listDataFieldsTemplate.entrySet()) {
                            String placeholder = "${" + entry.getKey() + "}";
                            if (cellValue.contains(placeholder)) {
                                cellValue = cellValue.replace(placeholder, entry.getValue().toString());
                            }
                        }
                        cell.setCellValue(cellValue);
                    }
                }
            }

            // Ghi workbook đã cập nhật vào một ByteArrayOutputStream
            ByteArrayOutputStream updatedInputStream = new ByteArrayOutputStream();
            workbook.write(updatedInputStream);
            workbook.close();
            inputStream.close();

            // Đổi inputStream thành updatedInputStream
            inputStream = new ByteArrayInputStream(updatedInputStream.toByteArray());
        }

        List<Map<String, Object>> listResult = (List<Map<String, Object>>) result;
        //tao format ListExcelSheet
        ExcelSheet excelSheet = new ExcelSheet();
        //ten trung voi ten sheet trong template hoac de trong
        excelSheet.setName("Sheet1");
        excelSheet.setCode("Sheet1");
        //tao style cho sheet
        Map<String, Object> styleExcelSheet = new HashMap<>();
        Map<String, Object> paperSetup = new HashMap<>();
        paperSetup.put("orientation", PageOrientationType.LANDSCAPE);
        styleExcelSheet.put("paperSetup", paperSetup);
        excelSheet.setStyle(styleExcelSheet);
        // tao cac cot
        // cai nay tu tao kieu gi ra List<ExcelColumn> tuong ung voi cac cot trong file excel
        List<ExcelHeader> listHeader = new LinkedList<>();

        //custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);
        //custom style align giua
        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_CENTER_KEY);


        listHeader.add(new ExcelHeader("level", ConstantsAccounting.getLocalisedText("index"), styleAlignLeft));
        listHeader.add(new ExcelHeader("taxName", ConstantsAccounting.getLocalisedText("tax-name"), styleAlignLeft));

        ExcelHeader cellDocument1 = new ExcelHeader("InvoicesSaleDocuments", ConstantsAccounting.getLocalisedText("invoices-sale-documents"), styleAlignLeft);
        cellDocument1.setChildren(List.of(new ExcelHeader("invoiceFormat", ConstantsAccounting.getLocalisedText("invoice-format"), styleAlignLeft), new ExcelHeader("invoiceSign", ConstantsAccounting.getLocalisedText("invoice-sign"), styleAlignLeft), new ExcelHeader("invoiceNumber", ConstantsAccounting.getLocalisedText("invoice-number"), styleAlignLeft), new ExcelHeader("invoiceDate", ConstantsAccounting.getLocalisedText("invoice-date"), styleAlignLeft)));
        listHeader.add(cellDocument1);

        listHeader.add(new ExcelHeader("salesPersonName", ConstantsAccounting.getLocalisedText("sales-person-name"), styleAlignLeft));
        listHeader.add(new ExcelHeader("salesPersonTaxCode", ConstantsAccounting.getLocalisedText("sales-person-tax-code"), styleAlignLeft));
        listHeader.add(new ExcelHeader("revenueNonTax", ConstantsAccounting.getLocalisedText("revenue-non-tax"), styleAlignLeft));
        listHeader.add(new ExcelHeader("gtgtHaveDeducted", ConstantsAccounting.getLocalisedText("gtgt-have-deducted"), styleAlignLeft));
        listHeader.add(new ExcelHeader("noted", ConstantsAccounting.getLocalisedText("noted"), styleAlignLeft));

        excelSheet.setHeaders(listHeader);
        excelSheet.setBody(listResult.stream().map(r -> {
            ExcelRow row = new ExcelRow();
            row.setData(r);
            return row;
        }).collect(Collectors.toList()));

        List<ExcelSheet> excelSheets = List.of(excelSheet);
        //goi ham xu ly export
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

        if (type.trim().equals("pdf")) {
            processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
        } else if (type.trim().equals("excel")) {
            processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
        } else {
            throw new BusinessException(Constants.ValidationCode.type_not_found);
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        if (type.trim().equals("pdf")) {
            headers.setContentDispositionFormData("attachment", "example.pdf");
        } else if (type.trim().equals("excel")) {
            headers.setContentDispositionFormData("attachment", "example.xlsx");
        }
        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }

    public Object exportListAgedTrialBalance(Long cid, String uid, String customerIds, String accountIds, Instant toDate, MultipartFile file, String type,
                                             ZoneId zone, String paymentStatus) throws Exception {
        var result = listAgedTrialBalance(cid, uid, customerIds, accountIds, toDate, zone, paymentStatus);
        var listCustomerId = repo.findAllCustomerByCompanyId(cid);

        BigDecimal sumTotalDebitAmount = BigDecimal.ZERO;
        BigDecimal sumDueDebt = BigDecimal.ZERO;
        BigDecimal sumOverDue1_30Amount = BigDecimal.ZERO;
        BigDecimal sumOverDue31_60Amount = BigDecimal.ZERO;
        BigDecimal sumOverDueOver60Amount = BigDecimal.ZERO;
        BigDecimal sumTotalDebitDueAmount = BigDecimal.ZERO;
        Integer sumDay = 0;
        result.sort(Comparator.comparing(ArAgedTrialBalanceReportDTO::getCustomerId));
        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
        List<Map<String, Object>> mappedResult = new ArrayList<>();
        List<Map<String, Object>> modifiedResult = new ArrayList<>();
        for (ArAgedTrialBalanceReportDTO dto : result) {
            Long currentId = dto.getAccountId();
            Map<String, Object> map = new HashMap<>();
            if (dto.getDocumentNumber() != null) {
                if (dto.getDocumentNumber().equals("Total")) {
                    map.put("documentNumber", "Tổng Cộng theo đối tượng");
                } else {
                    map.put("documentNumber", dto.getDocumentNumber());
                }
            }
            if (dto.getNonDueAmount() != null && dto.getNonDueAmount().compareTo(BigDecimal.ZERO) != 0) {
                map.put("dueDebt", formatAmount(dto.getNonDueAmount()));
            }
            if (dto.getInDueAmount() != null && dto.getInDueAmount().compareTo(BigDecimal.ZERO) != 0) {
                map.put("dueDebt", formatAmount(dto.getInDueAmount()));
            }
            map.put("customerId", dto.getCustomerId());
            map.put("billingDate", dto.getBillingDate());
            map.put("invoiceNumber", dto.getInvoiceNumber());
            map.put("description", dto.getDescription());
            map.put("totalDebitAmount", formatAmount(dto.getTotalDebitAmount()));
            map.put("paymentStatus", Constants.agedPaymentStatusLabel(dto.getPaymentStatus()));
            map.put("paymentDate", dto.getPaymentDate());
            map.put("paymentDocumentNumber", dto.getPaymentDocumentNumber());
            map.put("inDueDate", dto.getInDueDate());
            if (dto.getDueAmount().compareTo(BigDecimal.ZERO) != 0) {
                map.put("dueAmount", formatAmount(dto.getDueAmount()));
            }
            if (dto.getOverDue1_30Amount().compareTo(BigDecimal.ZERO) != 0) {
                map.put("overDue1_30Amount", formatAmount(dto.getOverDue1_30Amount()));
            }
            if (dto.getOverDue31_60Amount().compareTo(BigDecimal.ZERO) != 0) {
                map.put("overDue31_60Amount", formatAmount(dto.getOverDue31_60Amount()));
            }
            if (dto.getOverDueOver60Amount().compareTo(BigDecimal.ZERO) != 0) {
                map.put("overDueOver60Amount", formatAmount(dto.getOverDueOver60Amount()));
            }
            if (dto.getDueDay() != 0) {
                map.put("dueDay", dto.getDueDay());
            }
            if (dto.getTotalDebitDueAmount().compareTo(BigDecimal.ZERO) != 0) {
                map.put("totalDebitDueAmount", formatAmount(dto.getTotalDebitDueAmount()));
            }
            // Sum calculations
            if (dto.getTotalDebitAmount() != null && dto.getAccountId() == null) {
                sumTotalDebitAmount = sumTotalDebitAmount.add(dto.getTotalDebitAmount());
            }
            if (dto.getNonDueAmount() != null && dto.getAccountId() == null) {
                sumDueDebt = sumDueDebt.add(dto.getNonDueAmount());
            } else if (dto.getInDueAmount() != null && dto.getAccountId() == null) {
                sumDueDebt = sumDueDebt.add(dto.getInDueAmount());
            }
            if (dto.getOverDue1_30Amount() != null && dto.getAccountId() == null) {
                sumOverDue1_30Amount = sumOverDue1_30Amount.add(dto.getOverDue1_30Amount());
            }
            if (dto.getOverDue31_60Amount() != null && dto.getAccountId() == null) {
                sumOverDue31_60Amount = sumOverDue31_60Amount.add(dto.getOverDue31_60Amount());
            }
            if (dto.getOverDueOver60Amount() != null && dto.getAccountId() == null) {
                sumOverDueOver60Amount = sumOverDueOver60Amount.add(dto.getOverDueOver60Amount());
            }
            if (dto.getTotalDebitDueAmount() != null && dto.getAccountId() == null) {
                sumTotalDebitDueAmount = sumTotalDebitDueAmount.add(dto.getTotalDebitDueAmount());
            }
            if (dto.getDueDay() != 0) {
                sumDay = sumDay + dto.getDueDay();
            }
            mappedResult.add(map);
            if (currentId == null) {
                Map<String, Object> nullMap = new HashMap<>();
                mappedResult.add(nullMap);
            }
        }
        for (Map<String, Object> objectMap : mappedResult) {
            Map<String, Object> modifiableMap = new HashMap<>(objectMap);
            Object customerId = modifiableMap.get("customerId");
            for (Map<String, Object> t : listCustomerId) {
                Object id = t.get("id");
                if (id != null && customerId != null) {
                    if (Long.valueOf(id.toString()).equals(Long.valueOf(customerId.toString()))) {
                        modifiableMap.put("customerName", t.get("customer_name"));
                        break;
                    }
                }
            }
            modifiedResult.add(modifiableMap);
        }
        for (int i = 0; i < modifiedResult.size(); i++) {
            mappedResult.set(i, modifiedResult.get(i));
        }
        Map<String, Object> map = new HashMap<>();
        map.put("customerName", "Tổng cộng");
        map.put("totalDebitAmount", sumTotalDebitAmount);
        map.put("dueDebt", sumDueDebt);
        map.put("overDue1_30Amount", sumOverDue1_30Amount);
        map.put("overDue31_60Amount", sumOverDue31_60Amount);
        map.put("overDueOver60Amount", sumOverDueOver60Amount);
        map.put("totalDebitDueAmount", sumTotalDebitDueAmount);
        map.put("dueDay", sumDay);
        mappedResult.add(map);
        return listAgedTrialBalanceExport(cid, uid, file, listDataFieldsTemplate, mappedResult, type);
    }


    public ResponseEntity listAgedTrialBalanceExport(Long cid, String uid, MultipartFile file, Map<String, Object> listDataFieldsTemplate, Object result, String type) throws Exception {
        InputStream inputStream = null;
        if (file != null) {
            try {
                inputStream = file.getInputStream();
            } catch (Exception ex) {
                System.out.println(ex);
            }
        }

        if (inputStream != null) {
            Workbook workbook = new XSSFWorkbook(inputStream);
            Sheet sheet = workbook.getSheetAt(0); // Lấy sheet đầu tiên, bạn có thể thay đổi nếu cần
            for (Row row : sheet) {
                for (Cell cell : row) {
                    if (cell.getCellType() == CellType.STRING) {
                        String cellValue = cell.getStringCellValue();
                        for (Map.Entry<String, Object> entry : listDataFieldsTemplate.entrySet()) {
                            String placeholder = "${" + entry.getKey() + "}";
                            if (cellValue.contains(placeholder)) {
                                cellValue = cellValue.replace(placeholder, entry.getValue().toString());
                            }
                        }
                        cell.setCellValue(cellValue);
                    }
                }
            }
            // Ghi workbook đã cập nhật vào một ByteArrayOutputStream
            ByteArrayOutputStream updatedInputStream = new ByteArrayOutputStream();
            workbook.write(updatedInputStream);
            workbook.close();
            inputStream.close();

            // Đổi inputStream thành updatedInputStream
            inputStream = new ByteArrayInputStream(updatedInputStream.toByteArray());
        }

        List<Map<String, Object>> listResult = (List<Map<String, Object>>) result;
        //tao format ListExcelSheet
        ExcelSheet excelSheet = new ExcelSheet();
        //ten trung voi ten sheet trong template hoac de trong
        excelSheet.setName("Sheet1");
        excelSheet.setCode("Sheet1");
        //tao style cho sheet
        Map<String, Object> styleExcelSheet = new HashMap<>();
        Map<String, Object> paperSetup = new HashMap<>();
        paperSetup.put("orientation", PageOrientationType.LANDSCAPE);
        styleExcelSheet.put("paperSetup", paperSetup);
        excelSheet.setStyle(styleExcelSheet);
        // tao cac cot
        // cai nay tu tao kieu gi ra List<ExcelColumn> tuong ung voi cac cot trong file excel
        List<ExcelHeader> listHeader = new LinkedList<>();

        //custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);
        //custom style align giua
        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_CENTER_KEY);

        listHeader.add(new ExcelHeader("customerName", ConstantsAccounting.getLocalisedText("customer-name"), styleAlignLeft));
        listHeader.add(new ExcelHeader("documentNumber", ConstantsAccounting.getLocalisedText("document-number"), styleAlignLeft));
        listHeader.add(new ExcelHeader("billingDate", ConstantsAccounting.getLocalisedText("billing-date"), styleAlignLeft));
        listHeader.add(new ExcelHeader("invoiceNumber", ConstantsAccounting.getLocalisedText("invoice-number"), styleAlignLeft));
        listHeader.add(new ExcelHeader("description", ConstantsAccounting.getLocalisedText("description"), styleAlignLeft));
        listHeader.add(new ExcelHeader("totalDebitAmount", ConstantsAccounting.getLocalisedText("total-debit-amount"), styleAlignLeft));
        listHeader.add(new ExcelHeader("dueDebt", ConstantsAccounting.getLocalisedText("due-debt"), styleAlignLeft));
        listHeader.add(new ExcelHeader("inDueDate", ConstantsAccounting.getLocalisedText("in-due-date"), styleAlignLeft));
        listHeader.add(new ExcelHeader("dueAmount", ConstantsAccounting.getLocalisedText("due-amount"), styleAlignLeft));
        ExcelHeader cellDocument1 = new ExcelHeader("overdue", ConstantsAccounting.getLocalisedText("overdue"), styleAlignLeft);
        cellDocument1.setChildren(List.of(
                new ExcelHeader("overDue1_30Amount", ConstantsAccounting.getLocalisedText("over-due1-30-amount"), styleAlignLeft),
                new ExcelHeader("overDue31_60Amount", ConstantsAccounting.getLocalisedText("over-due31-60-amount"), styleAlignLeft),
                new ExcelHeader("overDueOver60Amount", ConstantsAccounting.getLocalisedText("over-due-over-60-amount"), styleAlignLeft),
                new ExcelHeader("dueDay", ConstantsAccounting.getLocalisedText("due-day"), styleAlignLeft),
                new ExcelHeader("totalDebitDueAmount", ConstantsAccounting.getLocalisedText("total-debit-due-amount"), styleAlignLeft)
        ));
        listHeader.add(cellDocument1);
        excelSheet.setHeaders(listHeader);
        excelSheet.setBody(listResult.stream().map(r -> {
            ExcelRow row = new ExcelRow();
            row.setData(r);
            return row;
        }).collect(Collectors.toList()));

        List<ExcelSheet> excelSheets = List.of(excelSheet);
        //goi ham xu ly export
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

        if (type.trim().equals("pdf")) {
            processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
        } else if (type.trim().equals("excel")) {
            processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
        } else {
            throw new BusinessException(Constants.ValidationCode.type_not_found);
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        if (type.trim().equals("pdf")) {
            headers.setContentDispositionFormData("attachment", "example.pdf");
        } else if (type.trim().equals("excel")) {
            headers.setContentDispositionFormData("attachment", "example.xlsx");
        }
        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }


    private String formatAmount(BigDecimal amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols();
        symbols.setGroupingSeparator(',');
        symbols.setDecimalSeparator('.');

        String pattern = "#,##0";
        DecimalFormat decimalFormat = new DecimalFormat(pattern, symbols);

        String result = decimalFormat.format(amount);
        return result;
    }

    public Object exportListARCustomer(Long cid, String uid, String attachment, MultipartFile file, String type) throws Exception {
        attachment = attachment.replaceAll("[\\[\\]\\s]", "");
        String[] parts = attachment.split(",");

        List<Long> ids = Arrays.stream(parts).map(Long::parseLong).collect(Collectors.toList());

        if (ids == null || ids.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.id_not_found);
        }
        var customerDTOS = erpMdModuleService.listCustomerByIds(cid, uid, new HashSet<>(ids));

        List<ArCustomerDTO> arCustomerDTOS = new ArrayList<>();

        for (CustomerDTO customerDTO : customerDTOS) {
            ArCustomerDTO arCustomerDTO = new ArCustomerDTO();
            arCustomerDTO.setCustomerId(customerDTO.getId());
            arCustomerDTO.setCustomerName(customerDTO.getAccountName());
            arCustomerDTO.setCustomerCode(customerDTO.getAccountCode());
            arCustomerDTO.setAddress1(customerDTO.getAddress1());
            arCustomerDTO.setAddress2(customerDTO.getAddress2());
            arCustomerDTO.setContactName(customerDTO.getContactName());
            arCustomerDTO.setTaxCode(customerDTO.getTaxCode());
            arCustomerDTO.setContactPhone(customerDTO.getContactPhone());

            arCustomerDTOS.add(arCustomerDTO);
        }
        calculateArCustomer(arCustomerDTOS, cid, uid);


        List<Map<String, Object>> resultMapList = arCustomerDTOS.stream().map(dto -> {
            Map<String, Object> map = new HashMap<>();
            map.put("customerCode", dto.getCustomerCode());
            map.put("customerName", dto.getCustomerName());
            map.put("taxCode", dto.getTaxCode());
            map.put("address1", dto.getAddress1());
            map.put("address2", dto.getAddress2());
            map.put("contactName", dto.getContactName());
            map.put("contactPhone", dto.getContactPhone());
            map.put("contactEmail", dto.getContactEmail());
            map.put("downPayment", formatAmount(dto.getDownPayment()));
            map.put("dept", formatAmount(dto.getDept()));
            map.put("deptRemain", formatAmount(dto.getDeptRemain()));
            return map;
        }).collect(Collectors.toList());

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return listARCustomerExportL(cid, uid, file, listDataFieldsTemplate, resultMapList, type);
    }


    public ResponseEntity listARCustomerExportL(Long cid, String uid, MultipartFile file, Map<String, Object> listDataFieldsTemplate, Object result, String type) throws Exception {
        InputStream inputStream = null;
        if (file != null) {
            try {
                inputStream = file.getInputStream();
            } catch (Exception ex) {
                System.out.println(ex);
            }
        }

        if (inputStream != null) {
            Workbook workbook = new XSSFWorkbook(inputStream);
            Sheet sheet = workbook.getSheetAt(0); // Lấy sheet đầu tiên, bạn có thể thay đổi nếu cần
            for (Row row : sheet) {
                for (Cell cell : row) {
                    if (cell.getCellType() == CellType.STRING) {
                        String cellValue = cell.getStringCellValue();
                        for (Map.Entry<String, Object> entry : listDataFieldsTemplate.entrySet()) {
                            String placeholder = "${" + entry.getKey() + "}";
                            if (cellValue.contains(placeholder)) {
                                cellValue = cellValue.replace(placeholder, entry.getValue().toString());
                            }
                        }
                        cell.setCellValue(cellValue);
                    }
                }
            }

            // Ghi workbook đã cập nhật vào một ByteArrayOutputStream
            ByteArrayOutputStream updatedInputStream = new ByteArrayOutputStream();
            workbook.write(updatedInputStream);
            workbook.close();
            inputStream.close();

            // Đổi inputStream thành updatedInputStream
            inputStream = new ByteArrayInputStream(updatedInputStream.toByteArray());
        }

        List<Map<String, Object>> listResult = (List<Map<String, Object>>) result;
        //tao format ListExcelSheet
        ExcelSheet excelSheet = new ExcelSheet();
        //ten trung voi ten sheet trong template hoac de trong
        excelSheet.setName("Sheet1");
        excelSheet.setCode("Sheet1");
        //tao style cho sheet
        Map<String, Object> styleExcelSheet = new HashMap<>();
        Map<String, Object> paperSetup = new HashMap<>();
        paperSetup.put("orientation", PageOrientationType.LANDSCAPE);
        styleExcelSheet.put("paperSetup", paperSetup);
        excelSheet.setStyle(styleExcelSheet);
        // tao cac cot
        // cai nay tu tao kieu gi ra List<ExcelColumn> tuong ung voi cac cot trong file excel
        List<ExcelHeader> listHeader = new LinkedList<>();

        //custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);
        //custom style align giua
        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_CENTER_KEY);

        listHeader.add(new ExcelHeader("customerCode", ConstantsAccounting.getLocalisedText("customer-code"), styleAlignLeft));
        listHeader.add(new ExcelHeader("taxCode", ConstantsAccounting.getLocalisedText("tax-code"), styleAlignLeft));
        listHeader.add(new ExcelHeader("customerName", ConstantsAccounting.getLocalisedText("customer-name"), styleAlignLeft));
        listHeader.add(new ExcelHeader("address1", ConstantsAccounting.getLocalisedText("address1"), styleAlignLeft));
        listHeader.add(new ExcelHeader("contactName", ConstantsAccounting.getLocalisedText("contact-name"), styleAlignLeft));
        listHeader.add(new ExcelHeader("contactPhone", ConstantsAccounting.getLocalisedText("contact-phone"), styleAlignLeft));
        listHeader.add(new ExcelHeader("downPayment", ConstantsAccounting.getLocalisedText("down-payment"), styleAlignLeft));
        listHeader.add(new ExcelHeader("dept", ConstantsAccounting.getLocalisedText("dept"), styleAlignLeft));
        listHeader.add(new ExcelHeader("deptRemain", ConstantsAccounting.getLocalisedText("dept-remain"), styleAlignLeft));


        excelSheet.setHeaders(listHeader);
        excelSheet.setBody(listResult.stream().map(r -> {
            ExcelRow row = new ExcelRow();
            row.setData(r);
            return row;
        }).collect(Collectors.toList()));

        List<ExcelSheet> excelSheets = List.of(excelSheet);
        //goi ham xu ly export
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

        if (type.trim().equals("pdf")) {
            processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
        } else if (type.trim().equals("excel")) {
            processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
        } else {
            throw new BusinessException(Constants.ValidationCode.type_not_found);
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        if (type.trim().equals("pdf")) {
            headers.setContentDispositionFormData("attachment", "example.pdf");
        } else if (type.trim().equals("excel")) {
            headers.setContentDispositionFormData("attachment", "example.xlsx");
        }
        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }


    public ArTransHeaderDTO changeStatus(Long cid, String uid, Long id, String state) {
        ArTransHeader courseHeader = repo.findByCompanyIdAndId(cid, id)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.transaction_header_not_found));
        courseHeader.setState(state);
        courseHeader.setUpdateBy(uid);
        return ArTransHeader.toDTO(repo.save(courseHeader));
    }

    // NOT_SUPPORTED: ghi đè @Transactional cấp class. Mỗi lần repo.save phải commit ngay (xem
    // submitForApproval), không được bọc trong một transaction ngoài kéo dài qua lời gọi workflow.
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public ArTransHeader sendRequest(Long cid, Long id, String uid, Integer state, Set<String> include, String locale) {
        ArTransHeader form = repo.findByCompanyIdAndId(cid, id)
                .orElseThrow(() -> new EntityNotFoundException(ArTransHeader.class, id));
        if (Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
            workflowService.cancelRequest(RequestContext.of(cid, uid), form.getId(), "ar_trans_header", form.getType());
            form.setTransStage(state);
            treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.AR.v(), form.getId(), Constants.TRANSACTION_HEADER_STATUS.reject.v());
            repo.save(form);
            return form;
        }
        return submitForApproval(cid, uid, form, state, locale);
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public List<ArTransHeader> sendRequest(Long cid, String uid, List<CreateMultiArTransHeaderWfDTO> request, String locale) {
        List<ArTransHeader> result = new ArrayList<>();
        for (CreateMultiArTransHeaderWfDTO dto : request) {
            ArTransHeader form = repo.findByCompanyIdAndId(cid, dto.getHeaderId())
                    .orElseThrow(() -> new EntityNotFoundException(ArTransHeader.class, dto.getHeaderId()));
            if (Objects.equals(dto.getState(), Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
                workflowService.cancelRequest(RequestContext.of(cid, uid), form.getId(), "ar_trans_header", form.getType());
                form.setTransStage(dto.getState());
                form.setLocale(locale);
                treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.AR.v(), form.getId(), Constants.TRANSACTION_HEADER_STATUS.reject.v());
                result.add(repo.save(form));
                continue;
            }
            result.add(submitForApproval(cid, uid, form, dto.getState(), locale));
        }
        return result;
    }

    /**
     * Gửi duyệt một chứng từ AR.
     * <p>
     * Trạng thái mới được lưu (commit) TRƯỚC khi start workflow. Với quy trình duyệt tự động, workflow gọi
     * ngược /finish-request ngay trong lúc start; nếu header chưa được lưu thì cả hai request cùng giữ một
     * version và một bên sẽ lỗi optimistic lock ("Unexpected row count" hoặc "Row was already updated").
     * Sau khi start workflow tuyệt đối không save lại header, vì finish-request có thể đã chuyển nó sang approved.     * <p>
     * Chứng từ đã approved thì bỏ qua: gửi lại sẽ start workflow lần nữa và finish-request lỗi "GL already exists".
     */
    private ArTransHeader submitForApproval(Long cid, String uid, ArTransHeader form, Integer state, String locale) {
        if (Objects.equals(form.getTransStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            log.warn("AR.sendRequest: header {} is already approved, skip starting workflow again", form.getId());
            return form;
        }
        Integer previousStage = form.getTransStage();
        form.setTransStage(state);
        ArTransHeader saved = repo.save(form);
        try {
            startProcess(cid, uid, saved, locale);
        } catch (RuntimeException e) {
            // Workflow không start được: trả header về trạng thái cũ để người dùng gửi lại được.
            repo.findByCompanyIdAndId(cid, saved.getId()).ifPresent(current -> {
                if (Objects.equals(current.getTransStage(), state)) {
                    current.setTransStage(previousStage);
                    repo.save(current);
                    if (previousStage != null) {
                        treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.AR.v(), current.getId(), previousStage);
                    }
                }
            });
            throw e;
        }
        integrateWithFm(cid, uid, saved);
        return saved;
    }

    //tích hợp với FM Service để check ngân sách và các điều kiện kiểm soát (chỉ đọc header, không sửa)
    private void integrateWithFm(Long cid, String uid, ArTransHeader form) {
        try {
            if (cid.equals(properties.getCid()) && form.getDocumentNumber() != null) {
                var listTransactionItem = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, form.getId(), Constants.ENTITY_ACTIVE);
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

    private void startProcess(Long cid, String uid, ArTransHeader arTransHeader, String locale) {
        String entityName = Pattern.compile("(?=\\p{Upper})").splitAsStream(
                ArTransHeader.class.getSimpleName()).map(String::toLowerCase).collect(Collectors.joining("_"));
        Map<String, Object> variables = com.xdp.erp.accounting.utils.MapUtils.processMapperData(JsonObject.mapFrom(arTransHeader).getMap());
        // Đổi treasury sang waiting TRƯỚC khi start workflow: workflow duyệt tự động gọi ngược finish-request,
        // request đó chuyển treasury sang approved; đổi sau sẽ ghi đè approved thành waiting.
        treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.AR.v(), arTransHeader.getId(), Constants.TRANSACTION_HEADER_STATUS.waiting.v());
        workflowService.startRequest(RequestContext.of(cid, uid), arTransHeader.getId(), "ar_trans_header", arTransHeader.getType(), Constants.CLASS_NAME.AR.v(), variables);
    }

    public Map<String, Object> finishRequestMulti(Long cid, String uid, List<Long> rootIds, Integer state) {
        List<Long> successRootIds = new ArrayList<>();
        List<Map<String, Object>> failedItems = new ArrayList<>();

        ArTransHeaderService self = applicationContext.getBean(ArTransHeaderService.class);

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

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void finishRequest(Long cid, String uid, Map<String, Object> payload, Integer state) {
        Long rootId = org.apache.commons.collections.MapUtils.getLong(payload, "rootId", 0L);
        Long processInstanceId = org.apache.commons.collections.MapUtils.getLong(payload, "processInstanceId", 0L);
        if (CompareUtil.compare(rootId, 0L) && CompareUtil.compare(processInstanceId, 0L)) {
            throw new BusinessException(Constants.ValidationCode.invalid_workflow);
        }
        ArTransHeader arTransHeader = repo.findByCompanyIdAndId(cid, rootId)
                .orElseThrow(() -> new EntityNotFoundException(GlTransHeader.class, rootId));

        boolean approving = Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.approved.v()) &&
                !Objects.equals(arTransHeader.getTransStage(), Constants.TRANSACTION_HEADER_STATUS.approved.v());
        // Idempotent: workflow có thể gọi finish-request lặp lại cho cùng chứng từ (gửi lại, retry). Nếu GL của
        // chứng từ này đã được tạo (cùng transaction với các bút toán phụ) thì chỉ đồng bộ lại trạng thái
        // approved, không hạch toán lại và không ném lỗi "GL already exists".
        boolean glAlreadyPosted = approving
                && glTransHeaderRepo.existsByCompanyIdAndFuncIdAndStatus(cid, arTransHeader.getId(), Constants.ENTITY_ACTIVE);
        if (glAlreadyPosted) {
            log.warn("AR.finishRequest: GL already posted for header {}, only syncing approved state", arTransHeader.getId());
            arTransHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
            if (arTransHeader.getApprovedBy() == null) {
                arTransHeader.setApprovedBy(uid);
                arTransHeader.setApprovedDate(Instant.now());
            }
        } else if (approving) {
            try {
                // Check credit limit
                var listArDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(
                        cid, arTransHeader.getId(), Constants.ENTITY_ACTIVE);
                //check period module GL
                var extendPeriod = erpMdModuleService.getPeriodByIdAndModuleId(cid, uid, arTransHeader.getPeriodId(), Constants.MODULE_ID.GL.v());

                var listAccountVendor = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.vendor.v());

                var listAccountCustomer = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.customer.v());

                Set<Long> vendorAccountIds = listAccountVendor.stream().map(ErpAccountDTO::getId).collect(Collectors.toSet());
                Set<Long> customerAccountIds = listAccountCustomer.stream().map(ErpAccountDTO::getId).collect(Collectors.toSet());

                if (extendPeriod.size() > 1) {
                    throw new BusinessException(Constants.ValidationCode.period_is_invalid);
                }

                if (!extendPeriod.get(0).getIsOpen()) {
                    throw new BusinessException(Constants.ValidationCode.please_open_period);
                }

                arTransHeader.setApprovedBy(uid);
                arTransHeader.setApprovedDate(Instant.now());

                arTransHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());

                var transHeaderDTO = ArTransHeaderDTO.toGlTransHeaderDTO(arTransHeader.toDTO());
                var invoiceRoot = invoiceRepo.findByCompanyIdAndTransHeaderIdAndStatus(cid, arTransHeader.getId(), Constants.ENTITY_ACTIVE)
                        .orElse(new Invoice());

                //add invoice info to gl header
                transHeaderDTO.setInvoiceFormat(invoiceRoot.getInvoiceFormat());
                transHeaderDTO.setInvoiceSign(invoiceRoot.getInvoiceSign());
                transHeaderDTO.setInvoiceNumber(invoiceRoot.getInvoiceNumber());
                transHeaderDTO.setPartnerIssueId(invoiceRoot.getPartnerIssueId());
                transHeaderDTO.setTaxCategory(invoiceRoot.getTaxCategory());
                transHeaderDTO.setUrl(invoiceRoot.getUrl());
                transHeaderDTO.setInvoiceDate(invoiceRoot.getInvoiceDate());

                transHeaderDTO.setExchangeRate(arTransHeader.getExchangeRate());
                transHeaderDTO.setFuncId(arTransHeader.getId());
                transHeaderDTO.setCancelStatus(arTransHeader.getCancelStatus());
                transHeaderDTO.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());

                if (arTransHeader.getArDocType() != null) {
                    if (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.incomingPayment.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.customer_incoming_payment.v());
                    } else if (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.downPayment.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.customer_down_payment.v());
                    } else if (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.customerInvoice.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.customer_invoice.v());
                    } else if (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.postWithClearing.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.post_with_clearing.v());
                    } else if (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.customerInvoiceDo.v())) {
                        transHeaderDTO.setFuncType(Constants.FUNC_TYPE.customer_invoice_do.v());
                    }
                }


                List<TreasuryDetailsDTO> listThDetails = new ArrayList<>();
                try {
                    if (arTransHeader.getArDocType() != null) {
                        if (arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.incomingPayment.v()) || arTransHeader.getArDocType().equals(Constants.AR_DOC_TYPE.downPayment.v())) {
                            // treasury module will create gl when payment done, so skip create gl when post with outgoing payment document type
                            TreasuryHeaderDTO treasuryHeaderDTO = TreasuryHeader.toTreasuryHeaderDTO(arTransHeader.toDTO());
                            treasuryHeaderDTO.setBill(invoiceRoot.getInvoiceNumber());
                            for (var apToGlItem : listArDetails) {
                                var itemGL = TreasuryDetailsDTO.toThTransDetailsDTO(apToGlItem, treasuryHeaderDTO);
                                itemGL.setReferenceItemId(
                                        apToGlItem.getReferenceItemId() != null
                                                ? apToGlItem.getReferenceItemId()
                                                : apToGlItem.getId()
                                );

                                listThDetails.add(itemGL);
                            }
                            treasuryHeaderDTO.setTreasuryDetails(listThDetails);
                            BigDecimal transactionAmount = listThDetails.stream()
                                    .filter(x -> Objects.equals(x.getRecordType(), 2)) // CÓ
                                    .map(TreasuryDetailsDTO::getBaseAmount)
                                    .filter(Objects::nonNull)
                                    .map(BigDecimal::abs)
                                    .reduce(BigDecimal.ZERO, BigDecimal::add);

                            if (transactionAmount.compareTo(BigDecimal.ZERO) == 0) {
                                transactionAmount = listThDetails.stream()
                                        .filter(x -> Objects.equals(x.getRecordType(), 1)) // NỢ
                                        .map(TreasuryDetailsDTO::getBaseAmount)
                                        .filter(Objects::nonNull)
                                        .map(BigDecimal::abs)
                                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                            }

                            BigDecimal totalAmount = listThDetails.stream()
                                    .filter(x -> Objects.equals(x.getRecordType(), 2)) // CÓ
                                    .map(TreasuryDetailsDTO::getLocalAmount)
                                    .filter(Objects::nonNull)
                                    .map(BigDecimal::abs)
                                    .reduce(BigDecimal.ZERO, BigDecimal::add);

                            if (totalAmount.compareTo(BigDecimal.ZERO) == 0) {
                                totalAmount = listThDetails.stream()
                                        .filter(x -> Objects.equals(x.getRecordType(), 1)) // NỢ
                                        .map(TreasuryDetailsDTO::getLocalAmount)
                                        .filter(Objects::nonNull)
                                        .map(BigDecimal::abs)
                                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                            }

                            treasuryHeaderDTO.setTransactionAmount(transactionAmount);
                            treasuryHeaderDTO.setTotalAmount(totalAmount);
                            Map<String, Object> data = new HashMap<>();
                            data.put("houseBankId", treasuryHeaderDTO.getHouseBankId());
                            data.put("exchangeRateId", treasuryHeaderDTO.getExchangeRateTypeId());
                            data.put("exchangeRateTypeId", treasuryHeaderDTO.getExchangeRateTypeId());
                            data.put("baseAmount", treasuryHeaderDTO.getTransactionAmount());
                            data.put("localAmount", treasuryHeaderDTO.getTotalAmount());
                            data.put("effectiveDate", treasuryHeaderDTO.getPostingDate());
                            eventPublish.publish(
                                    "md-service",
                                    cid,
                                    EventRequest.builder()
                                            .companyId(cid)
                                            .event("average-exchange-rate") // ERP_GL
                                            .payload(data)
                                            .build()
                            );
                        }
                    }
                } catch (Exception e) {
                    log.error("Error integrating with Treasury Service: " + e.getMessage());
                }


                List<GlTransDetailsDTO> listGlDetails = new ArrayList<>();
                var itemIds = listArDetails.stream()
                        .map(ArTransDetails::getId)
                        .toList();
                var listCoElements = coElementRepo
                        .findByCompanyIdAndTransactionItemIdIn(cid, itemIds);
                Map<Long, CoElement> coElementMap = listCoElements.stream()
                        .collect(Collectors.toMap(
                                CoElement::getTransactionItemId,
                                x -> x
                        ));

                for (var arToGlItem : listArDetails) {

                    var itemGL = ArTransDetailsDTO.toGlTransDetailsDTO(arToGlItem, transHeaderDTO);
                    itemGL.setReferenceItemId(
                            arToGlItem.getReferenceItemId() != null
                                    ? arToGlItem.getReferenceItemId()
                                    : arToGlItem.getId()
                    );
                    itemGL.setTransactionAmount(itemGL.getTransactionAmount());
                    itemGL.setLocalAmount(itemGL.getLocalAmount());
                    var coElement = coElementMap.getOrDefault(
                            arToGlItem.getId(),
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
                var gl = glTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodIdAndStatus(cid, arTransHeader.getRootDocumentNumber(), arTransHeader.getPeriodId(), Constants.ENTITY_ACTIVE).orElse(new GlTransHeader());
                if (Objects.equals(arTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_OPEN)) {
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


                if (Objects.equals(arTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_OPEN)) {
                    if (!gl.isNew()) {
                        gl.setCancelStatus(Constants.CANCEL_STATUS_CANCEL);
                        gl.setCancelFromId(glHeaderDTO.getId());
                        gl.setUpdateBy(uid);
                        glTransHeaderRepo.save(gl);
                        glHeaderDTO.setCancelFromId(gl.getId());
                    }
                }

                Set<Long> historyLockKeys = new TreeSet<>();
                for (var d : listArDetails) {
                    if (customerAccountIds.contains(d.getAccountId())) {
                        historyLockKeys.add(accountHistoryLockService.customerKey(cid, d.getAccountId(), d.getCustomerId()));
                    }
                    if (vendorAccountIds.contains(d.getAccountId())) {
                        historyLockKeys.add(accountHistoryLockService.vendorKey(cid, d.getAccountId(), d.getVendorId()));
                    }
                }
                accountHistoryLockService.acquireAll(historyLockKeys);

                Integer initialCancelStatus = arTransHeader.getCancelStatus();
                for (var arDetails : listArDetails) {

                    boolean isCustomerAccount = customerAccountIds.contains(arDetails.getAccountId());
                    //Save account customer history
                    if (isCustomerAccount) {
                        AccountCustomerHistoryDTO dtoCustomer = new AccountCustomerHistoryDTO();
                        dtoCustomer.setAccountId(arDetails.getAccountId());
                        dtoCustomer.setPeriodId(glHeaderDTO.getPeriodId());
                        dtoCustomer.setCustomerId(arDetails.getCustomerId());
                        if (arDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            dtoCustomer.setDebitAmount(arDetails.getLocalAmount());
                            dtoCustomer.setCreditAmount(BigDecimal.ZERO);
                        }

                        if (arDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            dtoCustomer.setCreditAmount(arDetails.getLocalAmount());
                            dtoCustomer.setDebitAmount(BigDecimal.ZERO);
                        }

                        accountCustomerHistoryService.create(cid, uid, dtoCustomer);
                    }

                    boolean isVendorAccount = vendorAccountIds.contains(arDetails.getAccountId());
                    //Save account vendor history
                    if (isVendorAccount) {
                        AccountVendorHistoryDTO dtoVendor = new AccountVendorHistoryDTO();
                        dtoVendor.setAccountId(arDetails.getAccountId());
                        dtoVendor.setPeriodId(glHeaderDTO.getPeriodId());
                        dtoVendor.setVendorId(arDetails.getVendorId());
                        if (arDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            dtoVendor.setDebitAmount(arDetails.getLocalAmount());
                            dtoVendor.setCreditAmount(BigDecimal.ZERO);
                        }

                        if (arDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            dtoVendor.setCreditAmount(arDetails.getLocalAmount());
                            dtoVendor.setDebitAmount(BigDecimal.ZERO);
                        }

                        accountVendorHistoryService.create(cid, uid, dtoVendor);
                    }

                    if (isRealReference(arDetails.getReferenceItemId(), arDetails.getId()) && Objects.equals(arTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_NORMAL)) {
                        var arTransDetails = arTransDetailsRepo.findByCompanyIdAndId(cid, arDetails.getReferenceItemId());
                        var apTransDetails = apTransDetailsRepo.findByCompanyIdAndId(cid, arDetails.getReferenceItemId());

                        if (arTransDetails.isPresent()) {
                            // Chỉ đóng khi đã cấn trừ đủ; cấn trừ một phần thì dòng gốc vẫn mở
                            clearingBalanceService.refreshArRoot(cid, uid, arTransDetails.get(), arTransHeader.getId(), null);
                        }

                        if (apTransDetails.isPresent()) {
                            // Chỉ đóng khi đã cấn trừ đủ; cấn trừ một phần thì dòng gốc vẫn mở
                            clearingBalanceService.refreshApRoot(cid, uid, apTransDetails.get(), arTransHeader.getId(), null);
                        }
                    }
                    /**
                     * process clearing status when cancel transaction
                     **/
                    if (Objects.equals(arTransHeader.getCancelStatus(), Constants.CANCEL_STATUS_OPEN)) {
                        var arTransDetails = isRealReference(arDetails.getReferenceItemId(), arDetails.getId())
                                ? arTransDetailsRepo.findByCompanyIdAndId(cid, arDetails.getReferenceItemId())
                                : Optional.<ArTransDetails>empty();
                        if (arTransDetails.isPresent()) {
                            arTransDetails.get().setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                            arTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                            arTransDetails.get().setUpdateBy(uid);
                            arTransDetailsRepo.save(arTransDetails.get());
                            var arTransDetailOthers = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, arTransDetails.get().getArTransHeaderId(), Constants.ENTITY_ACTIVE);
                            for (var arTransDetailOther : arTransDetailOthers) {
                                if (arTransDetailOther.getReferenceItemId() == null) {
                                    arTransDetailOther.setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                                    arTransDetailOther.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                                    arTransDetailOther.setUpdateBy(uid);
                                    arTransDetailsRepo.save(arTransDetailOther);
                                }
                            }
                            var arTransHeaderCancels = repo.findByCompanyIdAndDocumentNumberAndPeriodId(cid, arTransHeader.getRootDocumentNumber(), arTransHeader.getPeriodId());
                            for (var arTransHeaderCancel : arTransHeaderCancels) {
                                arTransHeaderCancel.setCancelStatus(Constants.CANCEL_STATUS_CANCEL);
                                arTransHeaderCancel.setRootDocumentNumber(arTransHeader.getDocumentNumber());
                                arTransHeaderCancel.setUpdateBy(uid);
                                repo.save(arTransHeaderCancel);

                                var arTransHeaderCancelsOthers = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, arTransHeaderCancel.getId(), Constants.ENTITY_ACTIVE);
                                for (var arTransHeaderCancelsOther : arTransHeaderCancelsOthers) {
                                    arTransHeaderCancelsOther.setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                                    arTransHeaderCancelsOther.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                                    arTransHeaderCancelsOther.setUpdateBy(uid);
                                    arTransDetailsRepo.save(arTransHeaderCancelsOther);
                                }
                            }

                            if (isRealReference(arTransDetails.get().getReferenceItemId(), arTransDetails.get().getId())) {
                                var arTransDetailsRoot = arTransDetailsRepo.findByCompanyIdAndId(cid, arTransDetails.get().getReferenceItemId());
                                if (arTransDetailsRoot.isPresent()) {
                                    // Chứng từ thu tiền bị huỷ: tính lại số còn lại thay vì mở lại toàn bộ
                                    clearingBalanceService.refreshArRoot(cid, uid, arTransDetailsRoot.get(), null, arTransDetails.get().getArTransHeaderId());
                                }
                            }

                            var apTransHeaderCancels = apTransHeaderRepo.findByCompanyIdAndDocumentNumberAndPeriodId(cid, arTransHeader.getRootDocumentNumber(), arTransHeader.getPeriodId());
                            for (var apTransHeaderCancel : apTransHeaderCancels) {
                                apTransHeaderCancel.setCancelStatus(Constants.CANCEL_STATUS_CANCEL);
                                apTransHeaderCancel.setRootDocumentNumber(arTransHeader.getDocumentNumber());
                                apTransHeaderCancel.setUpdateBy(uid);
                                apTransHeaderRepo.save(apTransHeaderCancel);

                                var apTransHeaderCancelsOthers = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, apTransHeaderCancel.getId(), Constants.ENTITY_ACTIVE);
                                for (var apTransHeaderCancelsOther : apTransHeaderCancelsOthers) {
                                    apTransHeaderCancelsOther.setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
                                    apTransHeaderCancelsOther.setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                                    apTransHeaderCancelsOther.setUpdateBy(uid);
                                    apTransDetailsRepo.save(apTransHeaderCancelsOther);

                                    var apTransDetailsRoot = isRealReference(apTransHeaderCancelsOther.getReferenceItemId(), apTransHeaderCancelsOther.getId())
                                            ? apTransDetailsRepo.findByCompanyIdAndId(cid, apTransHeaderCancelsOther.getReferenceItemId())
                                            : Optional.<ApTransDetails>empty();
                                    if (apTransDetailsRoot.isPresent()) {
                                        // Chứng từ thu tiền bị huỷ: tính lại số còn lại thay vì mở lại toàn bộ
                                        clearingBalanceService.refreshApRoot(cid, uid, apTransDetailsRoot.get(), null, apTransHeaderCancel.getId());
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
                        cid, uid, arTransHeader.getId(), arTransHeader.getDocumentNumber(),
                        arTransHeader.getRootDocumentNumber(), arTransHeader.getPeriodId(), initialCancelStatus);

            } catch (Exception e) {
                log.error("Error while creating integrated transaction request: {}", e.getMessage(), e);
                // Must rethrow: this block creates the GL entry and mutates arTransHeader's approval
                // state. Swallowing the error here would let repo.save(arTransHeader) below persist
                // the header as approved even though the GL was never created.
                throw (e instanceof RuntimeException re) ? re : new BusinessException(e.getMessage());
            }
        } else if (Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
            var listArDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, arTransHeader.getId(), Constants.ENTITY_ACTIVE);
            for (var arDetails : listArDetails) {
                if (isRealReference(arDetails.getReferenceItemId(), arDetails.getId()) && (arTransHeader.getCancelStatus() == Constants.CANCEL_STATUS_NORMAL || arTransHeader.getCancelStatus() == null)) {
                    var arTransDetails = arTransDetailsRepo.findByCompanyIdAndId(cid, arDetails.getReferenceItemId());
                    var apTransDetails = apTransDetailsRepo.findByCompanyIdAndId(cid, arDetails.getReferenceItemId());

                    if (arTransDetails.isPresent()) {
                        // Bỏ chứng từ bị từ chối ra rồi tính lại: còn lần cấn trừ khác đủ tiền thì vẫn đóng
                        clearingBalanceService.refreshArRoot(cid, uid, arTransDetails.get(), null, arTransHeader.getId());
                    }

                    if (apTransDetails.isPresent()) {
                        // Bỏ chứng từ bị từ chối ra rồi tính lại: còn lần cấn trừ khác đủ tiền thì vẫn đóng
                        clearingBalanceService.refreshApRoot(cid, uid, apTransDetails.get(), null, arTransHeader.getId());
                    }
                }
                /**
                 * process clearing status when cancel transaction
                 **/
                if (arTransHeader.getCancelStatus() == Constants.CANCEL_STATUS_OPEN && isRealReference(arDetails.getReferenceItemId(), arDetails.getId())) {
                    var arTransDetails = arTransDetailsRepo.findByCompanyIdAndId(cid, arDetails.getReferenceItemId());
                    if (arTransDetails.isPresent()) {
                        arTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                        arTransDetails.get().setUpdateBy(uid);
                        arTransDetailsRepo.save(arTransDetails.get());
                    }
                    var apTransDetails = apTransDetailsRepo.findByCompanyIdAndId(cid, arDetails.getReferenceItemId());
                    if (apTransDetails.isPresent()) {
                        apTransDetails.get().setBlockStatus(Constants.BLOCK_STATUS_OPEN);
                        apTransDetails.get().setUpdateBy(uid);
                        apTransDetailsRepo.save(apTransDetails.get());
                    }
                }
                arDetails.setStatus(Constants.ENTITY_ACTIVE);
                arDetails.setUpdateBy(uid);
                arTransDetailsRepo.save(arDetails);
            }
            arTransHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.reject.v());
        } else {
//            arTransHeader.setTransStage(state);
//            arTransHeader.setApprovedBy(uid);
//            arTransHeader.setApprovedDate(Instant.now());
        }
        try {
            if (arTransHeader.getDocumentNumber() != null && cid.equals(properties.getCid())) {
                Integer fmSate = MapStateFM.mapPRState(arTransHeader.getTransStage());
                if (fmSate != null) {
                    shareTransactionAPI.changeStatusBy(RequestContext.of(cid, uid), SOURCE, "AR_" + arTransHeader.getPrintFormatNumber(), fmSate);
                }
            }
        } catch (Exception e) {
            log.error("Error sysn state: {} to fm {} ", arTransHeader.getTransStage(), e.getMessage());
        }
        log.info("---> AR.finishRequest() ---> state: {}", state);
        log.info("---> AR.finishRequest() ---> form: {}", arTransHeader);
        repo.save(arTransHeader);
        treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.AR.v(), arTransHeader.getId(), arTransHeader.getTransStage());
        headerClearingService.recalcForDocumentSafely(cid, uid, HeaderClearingService.Module.AR, arTransHeader.getId());
    }

    /**
     * Ghi đè các trường hạch toán của request bằng giá trị đang lưu, để CoElement và các bước sau dùng đúng dữ liệu
     * đã sinh GL. Số tiền trong DTO là trị tuyệt đối (giống lúc tạo), dấu Nợ/Có nằm ở entity.
     */
    private void lockPostingFields(ArTransDetailsDTO dto, ArTransDetails item) {
        dto.setAccountId(item.getAccountId());
        dto.setRecordType(item.getRecordType());
        dto.setLocalAmount(item.getLocalAmount() == null ? null : item.getLocalAmount().abs());
        dto.setBaseAmount(item.getBaseAmount() == null ? null : item.getBaseAmount().abs());
        dto.setTransferAmount(item.getTransferAmount());
        dto.setCustomerId(item.getCustomerId());
        dto.setVendorId(item.getVendorId());
        dto.setCashflowTypeId(item.getCashflowTypeId());
        dto.setTaxId(item.getTaxId());
        dto.setIsTax(item.getIsTax());
        dto.setDeliveryOrderId(item.getDeliveryOrderId());
        dto.setDeliveryOrderItemId(item.getDeliveryOrderItemId());
        dto.setQuantity(item.getQuantity());
        dto.setClearingStatus(item.getClearingStatus());
        dto.setBlockStatus(item.getBlockStatus());
        dto.setReferenceItemId(item.getReferenceItemId());
        dto.setDocumentNumberHeader(item.getDocumentNumberHeader());
        dto.setIsMoney(item.getIsMoney());
        dto.setIsExchangeRateDiff(item.getIsExchangeRateDiff());
        dto.setIndexItem(item.getIndexItem());
        dto.setInvoiceId(item.getInvoiceId());
        dto.setPrintFormatNumberHeader(item.getPrintFormatNumberHeader());
    }

    public void updateCoElement(
            Long cid,
            String uid,
            List<ArTransDetailsDTO> items,
            List<ArTransDetails> oldItems
    ) {
        if (items == null) {
            items = new ArrayList<>();
        }
        if (oldItems == null) {
            oldItems = new ArrayList<>();
        }

        List<Long> itemIds = items.stream()
                .map(ArTransDetailsDTO::getId)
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

        for (ArTransDetailsDTO itemDTO : items) {
            if (itemDTO.getId() == null) {
                continue;
            }

            CoElement co = coByTransactionItemId.getOrDefault(itemDTO.getId(), new CoElement());

            if (co.isNew()) {
                if (!hasSegment(itemDTO)) {
                    continue;
                }

                CoElementDTO coElementDTO = CoElement.toDTOFromArDetailsDTO(cid, uid, itemDTO);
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

        for (ArTransDetailsDTO itemDTO : items) {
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
                .map(ArTransDetails::getId)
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

    public BigDecimal calculateArHeaderAmount(List<ArTransDetails> details) {
        return details.stream()
                .filter(d -> Objects.equals(d.getRecordType(), Constants.TRANSACTION_RECORD_TYPE_DEBIT))
                .map(d -> Optional.ofNullable(d.getLocalAmount()).orElse(BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private boolean isIncreasingExposure(Integer docType) {
        return Objects.equals(docType, Constants.AR_DOC_TYPE.customerInvoice.v())
                || Objects.equals(docType, Constants.AR_DOC_TYPE.customerInvoiceDo.v());
    }

    private boolean isDecreasingExposure(Integer docType) {
        return Objects.equals(docType, Constants.AR_DOC_TYPE.downPayment.v())
                || Objects.equals(docType, Constants.AR_DOC_TYPE.incomingPayment.v())
                || Objects.equals(docType, Constants.AR_DOC_TYPE.postWithClearing.v());
    }

    private void validateCreditLimit(Long cid, String uid, ArTransHeader arTransHeader, List<ArTransDetails> listArDetails) {
        com.xdp.erp.accounting.dto.CustomerDTO customer = erpMdModuleService.getCustomerByIdFromCrm(
                cid, uid, arTransHeader.getCustomerId()
        );

        BigDecimal deltaExposure = calculateArHeaderAmount(listArDetails);
        BigDecimal currentExposure = Optional.ofNullable(customer.getCreditExposure())
                .orElse(BigDecimal.ZERO);
        BigDecimal creditLimit = Optional.ofNullable(customer.getCreditLimit())
                .orElse(BigDecimal.ZERO);

        BigDecimal futureExposure;

        if (isIncreasingExposure(arTransHeader.getArDocType())) {
            futureExposure = currentExposure.add(deltaExposure);
        } else if (isDecreasingExposure(arTransHeader.getArDocType())) {
            futureExposure = currentExposure.subtract(deltaExposure);
        } else {
            futureExposure = currentExposure;
        }

        if (futureExposure.compareTo(creditLimit) > 0) {
            // Policy 1: Block transaction
            if (customer.getCreditLine() == 1) {
                throw new BusinessException(Constants.ValidationCode.credit_limit_exceeded);
            }

            if (customer.getCreditLine() == 2) {
                log.warn("Customer exceeds credit limit but allowed per policy");
            }
        }

        customer.setCreditExposure(futureExposure);
        erpMdModuleService.saveCustomer(cid, uid, customer);
    }

    public CreateArTransHeaderDTO mapRequestSCMToCreateArTransHeaderDTO(Long cid, Map<String, Object> mapper) {
        CreateArTransHeaderDTO createArTransHeaderDTO = objectMapper.convertValue(mapper, CreateArTransHeaderDTO.class);
        String uid = createArTransHeaderDTO.getCreateBy() != null ? createArTransHeaderDTO.getCreateBy() : "system";
        //DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, createArTransHeaderDTO.getDocumentTypeId());
        //createArTransHeaderDTO.setInvoiceFormatId(documentTypeDTO.getInvoiceFormatId());
        //createArTransHeaderDTO.setPrintFormatId(documentTypeDTO.getPrintFormatId());
        createArTransHeaderDTO.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
        createArTransHeaderDTO.setModuleId(Constants.MODULE_ID.AR.v());
        createArTransHeaderDTO.setTransStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
        createArTransHeaderDTO.setCreateBy("system");

        if (Objects.equals(createArTransHeaderDTO.getDescription(), null)) {
            createArTransHeaderDTO.setDescription("Create AR from SCM");
        }
        createArTransHeaderDTO.setApprovedBy(uid);
        createArTransHeaderDTO.setApprovedDate(Instant.now());

        createArTransHeaderDTO.setProcessInstanceName(
                Objects.equals(createArTransHeaderDTO.getProcessInstanceName(), null) ? "Create AR from SCM" : createArTransHeaderDTO.getProcessInstanceName()
        );
        createArTransHeaderDTO.setIsClearing(
                !Objects.equals(createArTransHeaderDTO.getIsClearing(), null) && createArTransHeaderDTO.getIsClearing());
        createArTransHeaderDTO.setCancelStatus(
                Objects.equals(createArTransHeaderDTO.getCancelStatus(), null) ? 0 : createArTransHeaderDTO.getCancelStatus());
        createArTransHeaderDTO.setArDocType(Constants.AR_DOC_TYPE.customerInvoice.v());

        if (createArTransHeaderDTO.getPaymentMethod() == null) {
            createArTransHeaderDTO.setPaymentMethod(Long.valueOf(Constants.AR_PAYMENT_METHOD_CASH));
        }
        createArTransHeaderDTO.setDocDate(Instant.now());

        if (createArTransHeaderDTO.getValid() == null) {
            createArTransHeaderDTO.setValid(1);
        }

        createArTransHeaderDTO.getItems().forEach(detail -> {
            detail.setClearingStatus(Objects.equals(detail.getClearingStatus(), null) ? 1 : detail.getClearingStatus());
            detail.setBlockStatus(Objects.equals(detail.getBlockStatus(), null) ? 1 : detail.getBlockStatus());
            detail.setCustomerId(Objects.equals(detail.getCustomerId(), null) ? createArTransHeaderDTO.getCustomerId() : detail.getCustomerId());
        });
        return createArTransHeaderDTO;
    }

    @Transactional
    public ArTransHeaderDTO createGeneralWithoutValid(Long cid, String uid, CreateArTransHeaderDTO request) {
        ArTransHeader rootArTransHeader = null;
        if (!ObjectUtils.isEmpty(request.getRootDocumentNumber())) {
            String referenceDocument = request.getRootDocumentNumber();
            rootArTransHeader = repo.findFirstByCompanyIdAndStatusAndReferenceDocument(
                    cid, Constants.STATUS_ACTIVE, referenceDocument).orElse(null);

            if (rootArTransHeader == null) {
                log.warn("Root AR transaction not found for referenceDocument: {}", referenceDocument);
            } else {
                request.setRootDocumentNumber(rootArTransHeader.getDocumentNumber());
                log.info("Root AR transaction {} updated to CANCEL status", rootArTransHeader.getId());
            }
        }

        if (Objects.equals(request.getTransChangeType(), ConstantsAccounting.TRANS_CHANGE_TYPE.REPLACEMENT.v()) && rootArTransHeader != null) {
            CreateArTransHeaderDTO clonedRequest = new CreateArTransHeaderDTO();
            var arDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(
                    cid,
                    rootArTransHeader.getId(),
                    Constants.ENTITY_ACTIVE
            );
            var invoiceRoot = invoiceRepo.findByCompanyIdAndTransHeaderIdAndStatus(cid, rootArTransHeader.getId(), Constants.ENTITY_ACTIVE)
                    .orElse(new Invoice());
            BeanUtils.copyProperties(rootArTransHeader, clonedRequest);

            clonedRequest.setDocumentNumber(null);
            clonedRequest.setInvoiceFormat(invoiceRoot.getInvoiceFormat());
            clonedRequest.setInvoiceSign(invoiceRoot.getInvoiceSign());
            clonedRequest.setInvoiceNo(invoiceRoot.getInvoiceNumber());
            clonedRequest.setPartnerIssueId(invoiceRoot.getPartnerIssueId());
            clonedRequest.setTaxCategory(invoiceRoot.getTaxCategory());
            clonedRequest.setTransStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
            clonedRequest.setUrl(invoiceRoot.getUrl());
            clonedRequest.setInvoiceDate(invoiceRoot.getInvoiceDate());

            clonedRequest.setCancelStatus(Constants.CANCEL_STATUS_OPEN);
            clonedRequest.setDocDate(request.getDocDate());
            clonedRequest.setPostingDate(request.getPostingDate());
            clonedRequest.setPostingType(Constants.TRANSACTION_POSTING_TYPE.invert.v());
            clonedRequest.setRootDocumentNumber(rootArTransHeader.getDocumentNumber());
            clonedRequest.setItems(ArTransDetails.toDTOsSyncSCM(arDetails));
            clonedRequest.setValid(request.getValid());
            createAndChangeStage(cid, uid, clonedRequest);
        }

        if (Objects.equals(request.getTransChangeType(), ConstantsAccounting.TRANS_CHANGE_TYPE.ADJUSTMENT_INF0.v()) && rootArTransHeader != null) {
            var invoice = invoiceRepo.findByCompanyIdAndTransHeaderIdAndStatus(cid, rootArTransHeader.getId(), Constants.ENTITY_ACTIVE)
                    .orElse(new Invoice());

            invoice.setInvoiceAdjustmentUrl(request.getUrl());
            invoiceRepo.save(invoice);
            return rootArTransHeader.toDTO();
        }

        return createAndChangeStage(cid, uid, request);
    }

    @Transactional
    public ArTransHeaderDTO createAndChangeStage(Long cid, String uid, CreateArTransHeaderDTO request) {
        ArTransHeaderDTO arTransHeaderDTO = create(cid, uid, request);
        ApproveRequest approveTransactionRequest = new ApproveRequest();
        if (arTransHeaderDTO.getId() != null) {
            approveTransactionRequest.setHeaderId(arTransHeaderDTO.getId());
            approveTransactionRequest.setStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
            try {
                changeStage(cid, uid, approveTransactionRequest);
            } catch (ParseException e) {
                log.error("Error approve transaction header: " + e.getMessage());
            }
        }

        return arTransHeaderDTO;
    }

    @Transactional
    public ArTransHeaderDTO createPublic(Long cid, String uid, CreateArTransHeaderDTO request) {
//        checkPublicPermission(cid, uid);
        mapRequestOdooToCreateArTransHeaderDTO(cid, request);
        Optional<ArTransHeader> existed = repo.findByCompanyIdAndReferenceDocumentAndTransactionTypeIdAndCancelStatusAndCustomerIdAndPeriodId(
                cid, request.getReferenceDocument(), request.getTransactionTypeId(), request.getCancelStatus(),
                request.getCustomerId(), request.getPeriodId()
        );
        if (existed.isPresent()) {
            throw new BusinessException(errorMessage("payment-already-exists", request.getReferenceDocument(), request.getTransactionTypeId()));
        }

        return createGeneralWithoutValid(cid, uid, request);
    }

    private void checkPublicPermission(Long cid, String uid) {
        boolean invalidPermission =
                !Objects.equals(cid, moonStoneProperties.getCid())
                        || !Objects.equals(uid, moonStoneProperties.getUid());

        if (invalidPermission) {
            throw new BusinessException(
                    errorMessage("no-permission-to-action-payment")
            );
        }
    }

    public ImportModelResponse<CreateArTransHeader> validateImport(Long cid, String uid, List<CreateArTransHeader> requests) {
        return treasuryImportService.validateImportAR(cid, uid, requests);
    }

    public List<CreateArTransHeader> importAr(Long cid, String uid, List<CreateArTransHeader> requests) {
        return treasuryImportService.importAr(cid, uid, requests);
    }

    /**
     * fiscalYearId có thể không được truyền (FE chỉ gửi periodId, hoặc periodId đổi mà
     * fiscalYearId cũ không theo kịp) — derive lại từ periodId trước khi lưu.
     * Best-effort: nếu không tra được period/fiscalYear thì giữ nguyên giá trị hiện có, không throw.
     */
    private void syncFiscalYearId(Long cid, String uid, ArTransHeader arTransHeader) {
        if (arTransHeader.getPeriodId() == null) {
            return;
        }
        var period = erpMdModuleService.getPeriod(cid, uid, arTransHeader.getPeriodId());
        if (period != null && period.getFiscalYearId() != null) {
            arTransHeader.setFiscalYearId(period.getFiscalYearId());
        }
    }

    /**
     * fiscalYearId có thể không có trong CreateArTransHeader (DTO import) — derive từ periodId trước khi lưu,
     * tra trong map đã batch-fetch sẵn (xem importAr()) thay vì gọi REST per-row.
     */
    private void syncFiscalYearId(ArTransHeader arTransHeader, Map<Long, Long> periodFiscalYearMap) {
        if (arTransHeader.getPeriodId() == null) {
            return;
        }
        Long fiscalYearId = periodFiscalYearMap.get(arTransHeader.getPeriodId());
        if (fiscalYearId != null) {
            arTransHeader.setFiscalYearId(fiscalYearId);
        }
    }

    @Transactional
    public ArTransImport createArByImport(Long cid, String uid, CreateArTransHeader request, Map<Long, Long> periodFiscalYearMap) {
        ArTransImport mapResult = new ArTransImport();
        List<ArTransDetails> listDetails = new ArrayList<>();
        ArTransHeader arTransHeader = ArTransHeader.of(cid, uid, request);
        arTransHeader.setId(null);
        arTransHeader.setCompanyId(cid);
        arTransHeader.setCreateBy(uid);
        arTransHeader.setUpdateBy(uid);
        arTransHeader.setStatus(Constants.ENTITY_ACTIVE);
        arTransHeader.setType("AR");
        syncFiscalYearId(arTransHeader, periodFiscalYearMap);
        arTransHeader.setId(SnowflakeId.getInstance().nextId());
        if (request.getBaseLineDate() != null) {
            arTransHeader.setBaseLineDate(request.getBaseLineDate());
        }
        if (request.getTermId() != null) {
            arTransHeader.setTermId(request.getTermId());
            // Lay du lieu Dieu khoan thanh toan Map theo ID
            Map<Long, TermDTO> termDTOByMap = CommonDataUtils.getTermDTOByMap(cid, uid, org.apache.commons.lang3.StringUtils.EMPTY);
            TermDTO termDTO = termDTOByMap.getOrDefault(request.getTermId(), new TermDTO());
            if (request.getBaseLineDate() != null) {
                arTransHeader.setBaseLineDate(
                        request.getBaseLineDate()
                );
                Instant baseDate =
                        request.getBaseLineDate();

                Instant newDate = baseDate.plus(
                        Math.toIntExact(termDTO.getTerm()),
                        ChronoUnit.DAYS
                );
                // set due date
                arTransHeader.setDueDate(newDate);
            }
        }
        if (request.getInternalUnit() != null) {
            arTransHeader.setInternalTransaction(1);
            arTransHeader.setInternalUnit(request.getInternalUnit());
        }
        request.setDocumentNumber(arTransHeader.getDocumentNumber());
        //create invoiceFormatLog
        if (request.getDocumentNumber() == null || request.getDocumentNumber().isEmpty()) {
            String documentNumber = generateCode(cid, uid, arTransHeader.getPostingDate());
            arTransHeader.setDocumentNumber(documentNumber);
        }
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
        if (request.getInvoiceDate() != null) {
            var invoiceDTO = new InvoiceDTO();
            invoiceDTO.setTransHeaderId(arTransHeader.getId());
            invoiceDTO.setInvoiceFormat(request.getInvoiceFormat());
            invoiceDTO.setInvoiceNumber(request.getInvoiceNo());
            invoiceDTO.setPartnerIssueId(request.getPartnerIssueId());
            invoiceDTO.setInvoiceSign(request.getInvoiceSign());
            invoiceDTO.setUrl(request.getUrl());
            invoiceDTO.setInvoiceDate(request.getInvoiceDate());
            invoiceDTO.setTaxType(Constants.TAX_TYPE.output.v());
            invoiceDTO.setPostingDate(request.getPostingDate());
            invoiceDTO.setSrcApp(Constants.MODULE_ID.AR.v());
            resultInvoice = invoiceService.create(cid, uid, invoiceDTO);
        }
        List<CoElement> savedCoElements = new ArrayList<>();
        List<CoElementDetail> savedCoElementDetails = new ArrayList<>();
        //end invoice
        for (ArTransDetailsDTO item : request.getItems()) {
            CoElement coElement;
            List<CoElementDetail> savedCoElementDetailList = new ArrayList<>();
            item.setArTransHeaderId(arTransHeader.getId());
            if (resultInvoice != null) {
                item.setInvoiceId(resultInvoice.getId());
            }
            ArTransDetails arTransDetails = createTransDetailImport(cid, uid, request.getPostingType(), item, arTransHeader);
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
        mapResult.setArTransHeader(arTransHeader);
        mapResult.setArTransDetails(listDetails);
        mapResult.setSavedCoElements(savedCoElements);
        mapResult.setSavedCoElementDetails(savedCoElementDetails);
        return mapResult;
    }

    private CoElement createCoElementImport(Long cid, String uid, ArTransDetailsDTO item, List<Long> accountsRevenueCost, List<Long> accountsExpense
            , List<CoElementDetail> savedCoElementDetails) {
        CoElementDTO coElementDTO = CoElement.toDTOFromArDetailsDTO(cid, uid, item);
        CoElement coElement = CoElement.of(cid, uid, coElementDTO);

        coElement.setCompanyId(cid);
        coElement.setCreateBy(uid);
        coElement.setUpdateBy(uid);
        coElement.setStatus(Constants.ENTITY_ACTIVE);
        coElement.setId(SnowflakeId.getInstance().nextId());
        // Không lọc theo loại tài khoản: FE gửi segment nào thì lưu CoElement cho dòng đó.
        coElement.setTransactionItemId(item.getId());
        List<GlTransDetailsSegmentDTO> segments = item.getSegments();
        if (segments != null && !segments.isEmpty()) {
            for (GlTransDetailsSegmentDTO segment : segments) {
                CoElementDetail coElementDetail;
                coElementDetail = createCoElementDetailImport(cid, uid, segment, coElement);
                savedCoElementDetails.add(coElementDetail);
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

    private ArTransDetails createTransDetailImport(Long cid, String uid, Integer postingType,
                                                   ArTransDetailsDTO item, ArTransHeader arTransHeader) {
        ArTransDetails arTransDetails = ArTransDetails.of(cid, uid, item);

        if (postingType == null || postingType.equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) {

            if (arTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {

                if (arTransDetails.getLocalAmount() != null) {
                    if (arTransDetails.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                        arTransDetails.setLocalAmount(arTransDetails.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                }

                if (arTransDetails.getBaseAmount() != null) {
                    arTransDetails.setBaseAmount(arTransDetails.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                }
            }

        } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) { //ghi dao

            arTransDetails.setRecordType(arTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT) ? Constants.TRANSACTION_RECORD_TYPE_DEBIT : Constants.TRANSACTION_RECORD_TYPE_CREDIT);

            if (arTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                arTransDetails.setLocalAmount(arTransDetails.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                arTransDetails.setBaseAmount(arTransDetails.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
            }

        } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am

            if (arTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                arTransDetails.setLocalAmount(arTransDetails.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                arTransDetails.setBaseAmount(arTransDetails.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
            }
        }
        arTransDetails.setId(SnowflakeId.getInstance().nextId());
        arTransDetails.setCompanyId(cid);
        arTransDetails.setCreateBy(uid);
        arTransDetails.setUpdateBy(uid);
        arTransDetails.setStatus(Constants.ENTITY_ACTIVE);
        arTransDetails.setCustomerId(arTransHeader.getCustomerId());
        if (arTransDetails.getReferenceItemId() == null) {
            arTransDetails.setReferenceItemId(arTransDetails.getId());
        }
        return arTransDetails;
    }

    public String generateCode(Long cid, String uid, Instant date) {
        return supportService.generateCode(
                cid, uid,
                ConstantsAccounting.EntityType.gl_trans_header,
                null, date
        );
    }

    private void mapRequestOdooToCreateArTransHeaderDTO(Long cid, CreateArTransHeaderDTO dto) {
        String uid = dto.getCreateBy() != null ? dto.getCreateBy() : "system";

        UnitDTO currency = CommonDataUtils
                .getCurrencyByCode(cid, uid, dto.getFromCurrencyCode())
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Currency not found: " + dto.getFromCurrencyCode()
                        )
                );
        dto.setFromCurrencyId(currency.getId());

        if (dto.getRootDocumentId() != null
                && Constants.CANCEL_STATUS_CANCEL.equals(dto.getCancelStatus())) {

            ArTransHeader rootDocument = repo
                    .findByCompanyIdAndId(cid, dto.getRootDocumentId())
                    .orElseThrow(() -> new BusinessException(errorMessage("root-document-not-found-by-id", dto.getRootDocumentId())));

            dto.setRootDocumentNumber(rootDocument.getDocumentNumber());
        }

        PeriodDTO period = erpMdModuleService.getPeriodByDate(cid, uid, Instant.now());
        if (period == null) {
            throw new IllegalStateException("Accounting period not found for current date");
        }
        dto.setPeriodId(period.getId());

        SetOfBookDTO sob = CommonDataUtils.getLatestSetOfBookRequired(cid, uid);
        dto.setSobId(sob.getId());

        DocumentTypeDTO documentType = Optional.ofNullable(
                CommonDataUtils.getDocumentTypeByCodeFromMap(cid, uid, ConstantsAccounting.MoonstoneTransactionCode.DOCUMENT_TYPE.v())
        ).orElseThrow(() ->
                new IllegalStateException("DocumentType not found: " + ConstantsAccounting.MoonstoneTransactionCode.DOCUMENT_TYPE.v())
        );
        dto.setDocumentTypeId(documentType.getId());
        dto.setInvoiceFormatId(documentType.getInvoiceFormatId());
        dto.setPrintFormatId(documentType.getPrintFormatId());
        dto.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
        dto.setModuleId(Constants.MODULE_ID.AR.v());
        dto.setTransStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
        dto.setType(Constants.CLASS_NAME.AR.v());
        dto.setCreateBy("system");
        dto.setExchangeRate(BigDecimal.ONE);

        if (dto.getDescription() == null) {
            dto.setDescription("Create AR from ODOO");
        }

        dto.setApprovedBy(uid);
        dto.setApprovedDate(Instant.now());
        dto.setProcessInstanceName(
                Objects.equals(dto.getProcessInstanceName(), null) ? "Create AR from ODOO" : dto.getProcessInstanceName()
        );

        dto.setIsClearing(Boolean.TRUE.equals(dto.getIsClearing()));
        dto.setCancelStatus(dto.getCancelStatus() == null ? 0 : dto.getCancelStatus());

        dto.setArDocType(Constants.AR_DOC_TYPE.incomingPayment.v());
        dto.setDocDate(Instant.now());

        TransactionTypeDTO transactionTypeDTO = erpMdModuleService.findTransactionTypeByCode(
                cid, uid, ConstantsAccounting.MoonstoneTransactionCode.AR_DEFAULT.v());
        if (transactionTypeDTO == null) {
            throw new IllegalStateException(
                    "TransactionType not found. code=AR_DEFAULT, cid=" + cid
            );
        }

        dto.setTransactionTypeId(transactionTypeDTO.getId());

        // ===== Accounting Mapping =====
        if (Objects.equals(
                dto.getPaymentMethodCode(), ConstantsAccounting.MoonstonePaymentMethodCode.CASH.v()
        )) {

            mapAccountingByPaymentMethod(
                    cid, uid, dto, ConstantsAccounting.MoonstonePaymentMethodCode.CASH,
                    ConstantsAccounting.MoonstoneAccountCode.CASH_DEBIT,
                    ConstantsAccounting.MoonstoneAccountCode.CASH_CREDIT
            );

        } else if (Objects.equals(
                dto.getPaymentMethodCode(), ConstantsAccounting.MoonstonePaymentMethodCode.TRANSFER.v()
        )) {
            mapAccountingByPaymentMethod(
                    cid, uid, dto, ConstantsAccounting.MoonstonePaymentMethodCode.TRANSFER,
                    ConstantsAccounting.MoonstoneAccountCode.TRANSFER_DEBIT,
                    ConstantsAccounting.MoonstoneAccountCode.TRANSFER_CREDIT
            );
        }

    }

    private void mapAccountingByPaymentMethod(Long cid, String uid, CreateArTransHeaderDTO dto,
                                              ConstantsAccounting.MoonstonePaymentMethodCode paymentMethodCode,
                                              ConstantsAccounting.MoonstoneAccountCode debitAccountCode,
                                              ConstantsAccounting.MoonstoneAccountCode creditAccountCode
    ) {
        PaymentMethodDTO paymentMethod = Optional.ofNullable(
                CommonDataUtils.getPaymentMethodByCodeFromMap(
                        cid, uid, paymentMethodCode.v()
                )
        ).orElseThrow(() ->
                new IllegalStateException(
                        "PaymentMethod not found: " + paymentMethodCode.v()
                )
        );

        dto.setPaymentMethod(paymentMethod.getId());

        if (dto.getItems() == null) {
            return;
        }

        dto.getItems().forEach(detail -> {
            ConstantsAccounting.MoonstoneAccountCode accountCode =
                    Objects.equals(detail.getRecordType(), Constants.TRANSACTION_RECORD_TYPE_DEBIT)
                            ? debitAccountCode : creditAccountCode;

            ErpAccountDTO ErpAccountDTO = Optional.ofNullable(CommonDataUtils.getAccountByCodeFromMap(cid, uid, accountCode.v())).orElseThrow(() -> new IllegalStateException("Account not found: " + accountCode.v()));
            detail.setAccountId(ErpAccountDTO.getId());
            detail.setClearingStatus(detail.getClearingStatus() == null ? 1 : detail.getClearingStatus());
            detail.setBlockStatus(detail.getBlockStatus() == null ? 1 : detail.getBlockStatus());
            detail.setCustomerId(detail.getCustomerId() == null ? dto.getCustomerId() : detail.getCustomerId());
        });
    }

    public ArTransHeaderDTO checkSyncFromScm(Long cid, String uid, EventRequest<Map<String, Object>> request) {
        Map<String, Object> mapper = request.getPayload();
        CreateArTransHeaderDTO createArTransHeaderDTO = mapRequestSCMToCreateArTransHeaderDTO(request.getCompanyId(), mapper);
        return createGeneralWithoutValid(cid, uid, createArTransHeaderDTO);
    }

    public TaskCountResponse countTask(RequestContext context) {
        return repo.countTaskSummary(context.getCompanyId(), context.getRequester());
    }

    public List<ArSalesReceivableItemDetailReportDTO> salesReceivableItemDetailReport(
            Long cid, String uid, String customerIds, Long customerIdSelected,
            String accountIds, String offsetAccountIds, String search,
            Instant fromDate, Instant toDate
    ) {
        List<ArTrialBalanceDetailReportDTO> rawList = trialBalanceDetailReportV2(
                cid, uid, customerIds, customerIdSelected, accountIds, offsetAccountIds, search, fromDate, toDate
        );

        if (rawList == null || rawList.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, com.xdp.md.sdk.dto.erp.ErpAccountDTO> accountMap = Collections.emptyMap();
        try {
            accountMap = CommonDataUtils.getAccountDTOByMap(cid, uid);
        } catch (Exception ignored) {}
        if (accountMap == null || accountMap.isEmpty()) {
            try {
                List<com.xdp.md.sdk.dto.erp.ErpAccountDTO> allAccounts = erpMdModuleService.getAllAccountByCid(cid, uid);
                if (allAccounts != null) {
                    accountMap = allAccounts.stream().filter(a -> a.getId() != null).collect(Collectors.toMap(com.xdp.md.sdk.dto.erp.ErpAccountDTO::getId, Function.identity(), (a, b) -> a));
                }
            } catch (Exception ignored) {}
        }

        Map<Long, com.xdp.erp.accounting.dto.CustomerDTO> customerMap = Collections.emptyMap();
        try {
            List<com.xdp.erp.accounting.dto.CustomerDTO> allCustomers = erpMdModuleService.getAllCustomerByCid(cid, uid);
            if (allCustomers != null) {
                customerMap = allCustomers.stream()
                        .filter(c -> c.getId() != null)
                        .collect(Collectors.toMap(com.xdp.erp.accounting.dto.CustomerDTO::getId, Function.identity(), (a, b) -> a));
            }
        } catch (Exception ignored) {}

        // Collect all referenceItemId (ArInvoiceTransaction IDs) to query from scm-invoice-service
        Set<Long> allRefTransactionIds = rawList.stream()
                .map(ArTrialBalanceDetailReportDTO::getReferenceItemId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Set<Long> rawTransHeaderIds = rawList.stream()
                .map(ArTrialBalanceDetailReportDTO::getTransHeaderId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        List<ArTransDetails> allDetailsForHeaders = rawTransHeaderIds.isEmpty() ? Collections.emptyList() :
                arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdInAndStatus(cid, new ArrayList<>(rawTransHeaderIds), Constants.ENTITY_ACTIVE);
        for (ArTransDetails det : allDetailsForHeaders) {
            if (det.getReferenceItemId() != null) {
                allRefTransactionIds.add(det.getReferenceItemId());
            }
        }

        Map<Long, ArTrialBalanceItemDTO> itemMap = Collections.emptyMap();
        if (!allRefTransactionIds.isEmpty() && scmInvoiceShareService != null) {
            try {
                itemMap = scmInvoiceShareService.fetchArItemsByTransactionIds(cid, uid, allRefTransactionIds);
            } catch (Exception e) {
                log.warn("Error enriching items from scm-invoice for AR: {}", e.getMessage());
            }
        }
        if (itemMap == null) {
            itemMap = Collections.emptyMap();
        }

        Double totalGrandQuantity = 0.0;
        BigDecimal totalGrandReceivable = BigDecimal.ZERO;
        BigDecimal totalGrandDiscount = BigDecimal.ZERO;
        BigDecimal totalGrandPaid = BigDecimal.ZERO;
        BigDecimal finalGrandBalance = BigDecimal.ZERO;

        Map<Long, List<ArTrialBalanceDetailReportDTO>> groupedByCustomer = rawList.stream()
                .collect(Collectors.groupingBy(
                        dto -> dto.getCustomerId() != null ? dto.getCustomerId() : 0L,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        List<ArSalesReceivableItemDetailReportDTO> response = new ArrayList<>();

        for (Map.Entry<Long, List<ArTrialBalanceDetailReportDTO>> entry : groupedByCustomer.entrySet()) {
            Long customerLine = entry.getKey();
            List<ArTrialBalanceDetailReportDTO> customerRows = entry.getValue();

            com.xdp.erp.accounting.dto.CustomerDTO customer = customerMap.get(customerLine);
            String customerCode = customer != null ? customer.getAccountCode() : "";
            String customerName = customer != null ? customer.getAccountName() : "";

            // 1. Số dư đầu kỳ (TK 131: Dư Nợ đầu kỳ = Nợ đầu kỳ - Có đầu kỳ)
            ArTrialBalanceDetailReportDTO openLine = customerRows.stream()
                    .filter(x -> ConstantsAccounting.TRANSACTION_PERIOD.OPEN_BALANCE.v().equals(x.getDescription()))
                    .findFirst()
                    .orElse(null);

            BigDecimal openDebit = openLine != null && openLine.getDebitAmount() != null ? openLine.getDebitAmount() : BigDecimal.ZERO;
            BigDecimal openCredit = openLine != null && openLine.getCreditAmount() != null ? openLine.getCreditAmount() : BigDecimal.ZERO;
            BigDecimal runningBalance = openDebit.subtract(openCredit);

            ArSalesReceivableItemDetailReportDTO openRow = ArSalesReceivableItemDetailReportDTO.builder()
                    .rowType("OPEN_BALANCE")
                    .customerId(customerLine)
                    .customerCode(customerCode)
                    .customerName(customerName)
                    .description("Số dư đầu kỳ")
                    .debitAmount(openDebit)
                    .creditAmount(openCredit)
                    .balance(runningBalance)
                    .fontStyle("B")
                    .build();

            // 2. Gom nhóm các chứng từ phát sinh trong kỳ theo documentNumber
            Map<String, List<ArTrialBalanceDetailReportDTO>> docGroupMap = new LinkedHashMap<>();
            for (ArTrialBalanceDetailReportDTO l : customerRows) {
                if (StringUtils.isNotEmpty(l.getDocumentNumber()) && !ConstantsAccounting.TRANSACTION_PERIOD.OPEN_BALANCE.v().equals(l.getDescription())) {
                    docGroupMap.computeIfAbsent(l.getDocumentNumber(), k -> new ArrayList<>()).add(l);
                }
            }

            Double customerTotalQuantity = 0.0;
            BigDecimal customerTotalReceivable = BigDecimal.ZERO;
            BigDecimal customerTotalDiscount = BigDecimal.ZERO;
            BigDecimal customerTotalPaid = BigDecimal.ZERO;

            List<ArSalesReceivableItemDetailReportDTO> customerResult = new ArrayList<>();

            for (Map.Entry<String, List<ArTrialBalanceDetailReportDTO>> docEntry : docGroupMap.entrySet()) {
                String docNo = docEntry.getKey();
                List<ArTrialBalanceDetailReportDTO> docGroup = docEntry.getValue();
                ArTrialBalanceDetailReportDTO firstLine = docGroup.get(0);

                Instant postingDate = firstLine.getPostingDate();
                Instant docDate = postingDate;
                String invoiceNo = StringUtils.isNotEmpty(firstLine.getInvoiceNumber()) ? firstLine.getInvoiceNumber() : "";
                String docDesc = StringUtils.isNotEmpty(firstLine.getDescription()) ? firstLine.getDescription() : "";
                String lineCustomerCode = customerCode;
                String lineCustomerName = customerName;

                com.xdp.md.sdk.dto.erp.ErpAccountDTO firstAccount = accountMap.get(firstLine.getAccountId());
                com.xdp.md.sdk.dto.erp.ErpAccountDTO firstOffsetAccount = accountMap.get(firstLine.getOffsetAccountId());
                String firstAccountCode = firstAccount != null ? firstAccount.getAccountCode() : "131";
                String firstOffsetAccountCode = firstOffsetAccount != null ? firstOffsetAccount.getAccountCode() : null;

                BigDecimal docReceivable = BigDecimal.ZERO;
                BigDecimal docPaid = BigDecimal.ZERO;
                for (ArTrialBalanceDetailReportDTO l : docGroup) {
                    if (l.getDebitAmount() != null) docReceivable = docReceivable.add(l.getDebitAmount());
                    if (l.getCreditAmount() != null) docPaid = docPaid.add(l.getCreditAmount());
                }

                if (docReceivable.compareTo(BigDecimal.ZERO) > 0) {
                    // --- 1. CHỨNG TỪ BÁN HÀNG: INVOICE_HEADER ---
                    ArSalesReceivableItemDetailReportDTO headerRow = ArSalesReceivableItemDetailReportDTO.builder()
                            .rowType("INVOICE_HEADER")
                            .customerId(customerLine)
                            .customerCode(lineCustomerCode)
                            .customerName(lineCustomerName)
                            .postingDate(postingDate)
                            .docDate(docDate)
                            .documentNumber(docNo)
                            .invoiceNumber(invoiceNo)
                            .description(StringUtils.isNotEmpty(docDesc) ? docDesc :
                                    ("Bán hàng theo hóa đơn số " + (StringUtils.isNotEmpty(invoiceNo) ? invoiceNo : docNo)))
                            .fontStyle("B")
                            .build();
                    customerResult.add(headerRow);

                    // --- 2. CÁC DÒNG MẶT HÀNG: ITEM_LINE ---
                    Double docQuantity = 0.0;
                    BigDecimal docDiscount = BigDecimal.ZERO;
                    BigDecimal itemsBeforeTaxSum = BigDecimal.ZERO;

                    List<ArTrialBalanceDetailReportDTO> itemLines = new ArrayList<>();
                    List<ArTrialBalanceDetailReportDTO> taxLines = new ArrayList<>();

                    for (ArTrialBalanceDetailReportDTO l : docGroup) {
                        com.xdp.md.sdk.dto.erp.ErpAccountDTO offAcc = accountMap.get(l.getOffsetAccountId());
                        String offAccCode = offAcc != null ? offAcc.getAccountCode() : null;
                        if ((offAccCode != null && offAccCode.startsWith("333")) ||
                            (l.getDescription() != null && l.getDescription().toLowerCase().contains("thuế"))) {
                            taxLines.add(l);
                        } else {
                            itemLines.add(l);
                        }
                    }

                    for (ArTrialBalanceDetailReportDTO l : itemLines) {
                        Long refItemId = l.getReferenceItemId();
                        if (refItemId == null && l.getTransHeaderId() != null) {
                            for (ArTransDetails det : allDetailsForHeaders) {
                                if (Objects.equals(det.getArTransHeaderId(), l.getTransHeaderId())
                                        && Objects.equals(det.getAccountId(), l.getOffsetAccountId())
                                        && det.getReferenceItemId() != null) {
                                    refItemId = det.getReferenceItemId();
                                    break;
                                }
                            }
                        }
                        ArTrialBalanceItemDTO it = (refItemId != null) ? itemMap.get(refItemId) : null;

                        com.xdp.md.sdk.dto.erp.ErpAccountDTO acc = accountMap.get(l.getAccountId());
                        com.xdp.md.sdk.dto.erp.ErpAccountDTO offAcc = accountMap.get(l.getOffsetAccountId());

                        if (it != null) {
                            Double itQty = it.getQuantity() != null ? it.getQuantity() : 0.0;
                            docQuantity += itQty;
                            if (it.getDiscountAmount() != null) docDiscount = docDiscount.add(it.getDiscountAmount());
                            BigDecimal itemAmt = it.getAmountBeforeTax() != null ? it.getAmountBeforeTax() : l.getDebitAmount();
                            if (itemAmt != null) itemsBeforeTaxSum = itemsBeforeTaxSum.add(itemAmt);

                            String itemDesc = (StringUtils.isNotEmpty(it.getItemCode()) ? it.getItemCode() + " - " : "") + (it.getItemName() != null ? it.getItemName() : "");
                            if (StringUtils.isBlank(itemDesc)) {
                                itemDesc = StringUtils.isNotEmpty(l.getDescription()) ? l.getDescription() : docDesc;
                            }
                            ArSalesReceivableItemDetailReportDTO itemRow = ArSalesReceivableItemDetailReportDTO.builder()
                                    .rowType("ITEM_LINE")
                                    .customerId(customerLine)
                                    .documentNumber(docNo)
                                    .postingDate(postingDate)
                                    .docDate(docDate)
                                    .description(itemDesc)
                                    .accountCode(acc != null ? acc.getAccountCode() : firstAccountCode)
                                    .offsetAccountId(l.getOffsetAccountId())
                                    .offsetAccountCode(offAcc != null ? offAcc.getAccountCode() : firstOffsetAccountCode)
                                    .unit(it.getUnit())
                                    .quantity(it.getQuantity())
                                    .unitPrice(it.getUnitPrice())
                                    .receivableAmount(itemAmt)
                                    .payableAmount(itemAmt)
                                    .debitAmount(itemAmt)
                                    .discountAmount(it.getDiscountAmount())
                                    .referenceItemId(refItemId)
                                    .build();
                            customerResult.add(itemRow);
                        } else {
                            String itemDesc = StringUtils.isNotEmpty(l.getDescription()) ? l.getDescription() : docDesc;
                            ArSalesReceivableItemDetailReportDTO itemRow = ArSalesReceivableItemDetailReportDTO.builder()
                                    .rowType("ITEM_LINE")
                                    .customerId(customerLine)
                                    .documentNumber(docNo)
                                    .postingDate(postingDate)
                                    .docDate(docDate)
                                    .description(itemDesc)
                                    .accountCode(acc != null ? acc.getAccountCode() : firstAccountCode)
                                    .offsetAccountId(l.getOffsetAccountId())
                                    .offsetAccountCode(offAcc != null ? offAcc.getAccountCode() : firstOffsetAccountCode)
                                    .receivableAmount(l.getDebitAmount())
                                    .payableAmount(l.getDebitAmount())
                                    .debitAmount(l.getDebitAmount())
                                    .referenceItemId(refItemId)
                                    .build();
                            customerResult.add(itemRow);
                        }
                    }

                    // --- 3. DÒNG THUẾ GTGT: TAX_LINE ---
                    if (!taxLines.isEmpty()) {
                        for (ArTrialBalanceDetailReportDTO tLine : taxLines) {
                            com.xdp.md.sdk.dto.erp.ErpAccountDTO acc = accountMap.get(tLine.getAccountId());
                            com.xdp.md.sdk.dto.erp.ErpAccountDTO offAcc = accountMap.get(tLine.getOffsetAccountId());
                            ArSalesReceivableItemDetailReportDTO taxRow = ArSalesReceivableItemDetailReportDTO.builder()
                                    .rowType("TAX_LINE")
                                    .customerId(customerLine)
                                    .documentNumber(docNo)
                                    .postingDate(postingDate)
                                    .docDate(docDate)
                                    .description(StringUtils.isNotEmpty(tLine.getDescription()) ? tLine.getDescription() : "Thuế GTGT")
                                    .accountCode(acc != null ? acc.getAccountCode() : firstAccountCode)
                                    .offsetAccountId(tLine.getOffsetAccountId())
                                    .offsetAccountCode(offAcc != null ? offAcc.getAccountCode() : "33311")
                                    .quantity(0.0)
                                    .unitPrice(BigDecimal.ZERO)
                                    .receivableAmount(tLine.getDebitAmount())
                                    .payableAmount(tLine.getDebitAmount())
                                    .debitAmount(tLine.getDebitAmount())
                                    .build();
                            customerResult.add(taxRow);
                        }
                    } else if (itemsBeforeTaxSum.compareTo(BigDecimal.ZERO) > 0 && docReceivable.compareTo(itemsBeforeTaxSum) > 0) {
                        BigDecimal taxAmt = docReceivable.subtract(itemsBeforeTaxSum);
                        ArSalesReceivableItemDetailReportDTO taxRow = ArSalesReceivableItemDetailReportDTO.builder()
                                .rowType("TAX_LINE")
                                .customerId(customerLine)
                                .documentNumber(docNo)
                                .postingDate(postingDate)
                                .docDate(docDate)
                                .description("Thuế GTGT")
                                .accountCode(firstAccountCode)
                                .offsetAccountCode("33311")
                                .quantity(0.0)
                                .unitPrice(BigDecimal.ZERO)
                                .receivableAmount(taxAmt)
                                .payableAmount(taxAmt)
                                .debitAmount(taxAmt)
                                .build();
                        customerResult.add(taxRow);
                    }

                    // --- 4. CỘNG THEO CHỨNG TỪ: DOC_SUBTOTAL ---
                    runningBalance = runningBalance.add(docReceivable).subtract(docPaid);
                    customerTotalQuantity += docQuantity;
                    customerTotalReceivable = customerTotalReceivable.add(docReceivable);
                    customerTotalDiscount = customerTotalDiscount.add(docDiscount);
                    customerTotalPaid = customerTotalPaid.add(docPaid);

                    ArSalesReceivableItemDetailReportDTO subtotalRow = ArSalesReceivableItemDetailReportDTO.builder()
                            .rowType("DOC_SUBTOTAL")
                            .customerId(customerLine)
                            .documentNumber(docNo)
                            .description("Cộng theo chứng từ")
                            .quantity(docQuantity > 0 ? docQuantity : null)
                            .receivableAmount(docReceivable)
                            .payableAmount(docReceivable)
                            .debitAmount(docReceivable)
                            .discountAmount(docDiscount.compareTo(BigDecimal.ZERO) > 0 ? docDiscount : null)
                            .paidAmount(docPaid.compareTo(BigDecimal.ZERO) > 0 ? docPaid : null)
                            .creditAmount(docPaid.compareTo(BigDecimal.ZERO) > 0 ? docPaid : null)
                            .balance(runningBalance)
                            .fontStyle("B")
                            .build();
                    customerResult.add(subtotalRow);

                } else if (docPaid.compareTo(BigDecimal.ZERO) > 0) {
                    // --- CHỨNG TỪ THU TIỀN: PAYMENT_LINE ---
                    ArSalesReceivableItemDetailReportDTO payRow = ArSalesReceivableItemDetailReportDTO.builder()
                            .rowType("PAYMENT_LINE")
                            .customerId(customerLine)
                            .customerCode(lineCustomerCode)
                            .customerName(lineCustomerName)
                            .postingDate(postingDate)
                            .docDate(docDate)
                            .documentNumber(docNo)
                            .invoiceNumber(invoiceNo)
                            .description(StringUtils.isNotEmpty(docDesc) ? docDesc : "Thu tiền khách hàng")
                            .accountCode(firstAccountCode)
                            .offsetAccountId(firstLine.getOffsetAccountId())
                            .offsetAccountCode(firstOffsetAccountCode)
                            .paidAmount(docPaid)
                            .creditAmount(docPaid)
                            .fontStyle("B")
                            .build();
                    customerResult.add(payRow);

                    runningBalance = runningBalance.subtract(docPaid);
                    customerTotalPaid = customerTotalPaid.add(docPaid);

                    ArSalesReceivableItemDetailReportDTO subtotalRow = ArSalesReceivableItemDetailReportDTO.builder()
                            .rowType("DOC_SUBTOTAL")
                            .customerId(customerLine)
                            .documentNumber(docNo)
                            .description("Cộng theo chứng từ")
                            .paidAmount(docPaid)
                            .creditAmount(docPaid)
                            .balance(runningBalance)
                            .fontStyle("B")
                            .build();
                    customerResult.add(subtotalRow);
                }
            }

            if (!customerResult.isEmpty() || (openRow.getBalance() != null && openRow.getBalance().compareTo(BigDecimal.ZERO) != 0) || (customerIdSelected != null && customerIdSelected.compareTo(0L) != 0)) {
                response.add(openRow);
                response.addAll(customerResult);
                totalGrandQuantity += customerTotalQuantity;
                totalGrandReceivable = totalGrandReceivable.add(customerTotalReceivable);
                totalGrandDiscount = totalGrandDiscount.add(customerTotalDiscount);
                totalGrandPaid = totalGrandPaid.add(customerTotalPaid);
                finalGrandBalance = runningBalance;
            }
        }

        // --- DÒNG TỔNG CỘNG: GRAND_TOTAL ---
        if (!response.isEmpty()) {
            ArSalesReceivableItemDetailReportDTO grandTotalRow = ArSalesReceivableItemDetailReportDTO.builder()
                    .rowType("GRAND_TOTAL")
                    .description("Tổng cộng")
                    .quantity(totalGrandQuantity > 0 ? totalGrandQuantity : null)
                    .receivableAmount(totalGrandReceivable)
                    .payableAmount(totalGrandReceivable)
                    .debitAmount(totalGrandReceivable)
                    .discountAmount(totalGrandDiscount.compareTo(BigDecimal.ZERO) > 0 ? totalGrandDiscount : null)
                    .paidAmount(totalGrandPaid)
                    .creditAmount(totalGrandPaid)
                    .balance(finalGrandBalance)
                    .fontStyle("B")
                    .build();
            response.add(grandTotalRow);
        }

        return response;
    }

}
