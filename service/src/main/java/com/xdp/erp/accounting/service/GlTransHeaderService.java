package com.xdp.erp.accounting.service;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.xdp.erp.accounting.config.FmServiceProperties;
import com.xdp.erp.accounting.dto.*;
import com.xdp.erp.accounting.dto.ManagementAccountingDTO;
import com.xdp.erp.accounting.dto.reportDetailAccount.DetailAccountDTO;
import com.xdp.erp.accounting.handler.IntegrationService;
import com.xdp.erp.accounting.job.service.OffsettingAccountHistoryJobService;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.new_feature.service.TreasuryImportService;
import com.xdp.erp.accounting.new_feature.service.TreasuryPaymentService;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.repo.custom.RunningImportRepo;
import com.xdp.erp.accounting.request.CancelMultiTransHeaderRequest;
import com.xdp.erp.accounting.request.GLGeneralLedgerReq;
import com.xdp.erp.accounting.request.importExel.GlTransImport;
import com.xdp.erp.accounting.request.importExel.ImportModelResponse;
import com.xdp.erp.accounting.request.oldMd.ApproveTransactionRequest;
import com.xdp.erp.accounting.share.dto.*;
import com.xdp.erp.accounting.share.dto.GlTransHeaderDTO;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.ENumberUtils;
import com.xdp.erp.accounting.utils.GlSignedAmountResolver;
import com.xdp.erp.accounting.utils.MapStateFM;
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
import com.xdp.erp.accounting.service.print.VoucherAttachmentBuilder;
import com.xdp.lib.utils.*;
import com.xdp.md.sdk.dto.erp.*;
import com.xdp.workflow.sdk.service.WorkflowService;
import io.vertx.core.json.JsonObject;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.MapUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.data.domain.Page;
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
import java.math.BigInteger;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.xdp.erp.accounting.utils.ErrorUtil;
import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;

@Service
@Transactional
@Slf4j
@AllArgsConstructor
public class GlTransHeaderService {

    public static final Integer CANCELED = 2;
    public static final Integer CANCEL = 1;

    private final GlTransHeaderRepo repo;

    private final GlTransDetailsRepo glTransDetailsRepo;
    private final GlTransDetailsService glTransDetailsService;

    private final CoElementRepo coElementRepo;

    private final ErpMdModuleService erpMdModuleService;
    private final VoucherAttachmentBuilder voucherAttachmentBuilder;

    private final AccountHistoryService accountHistoryService;

    private final AccountHistoryLockService accountHistoryLockService;

    private final ApplicationContext applicationContext;

    private final CreateInvoiceFormatService createInvoiceFormatService;


    private final ApTransHeaderRepo apTransHeaderRepo;

    private final ApTransDetailsRepo apTransDetailsRepo;

    private final ArTransHeaderRepo arTransHeaderRepo;

    private final ArTransDetailsRepo arTransDetailsRepo;

    private final InvoiceService invoiceService;

    private final InvoiceRepo invoiceRepo;

    private final OffsettingAccountService offsettingAccountService;

    private final OffsettingItemRepo offsettingItemRepo;
    private final CarryForwardRepo carryForwardRepo;

    private final ShareTransactionAPI shareTransactionAPI;
    private final static String SOURCE = "erp-accounting-service-v2";
    private final static String TYPE = "ERP-GL";
    private final WorkflowService workflowService;
    private final CoElementDetailRepo coElementDetailRepo;
    private final RunningImportRepo runningImportRepo;
    private SupportService supportService;
    private static final String ALL = "#";
    private final OffsettingAccountHistoryJobService offsettingHistoryJobService;

    private final FmServiceProperties properties;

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

    public void updateCancelImportExport(Long cid, String uid, Long cancelId, Long canceledId) {
        var glCanceled = repo.findByCompanyIdAndStatusAndFuncId(cid, Constants.ENTITY_ACTIVE, canceledId);
        var glCancel = repo.findByCompanyIdAndStatusAndFuncId(cid, Constants.ENTITY_ACTIVE, cancelId);

        glCanceled.get().setCancelStatus(CANCELED);
        glCanceled.get().setCancelFromId(glCancel.get().getId());

        glCancel.get().setCancelFromId(glCanceled.get().getId());
        glCancel.get().setCancelStatus(CANCEL);

        repo.save(glCancel.get());
        repo.save(glCanceled.get());

        // Rollback realtime OffsettingAccountHistory: chứng từ glCanceled vừa chuyển sang Bị hủy (CANCELED)
        offsettingHistoryJobService.rollbackHistoryForTransHeader(cid, uid, glCanceled.get().getId());
    }

    public String generateCode(Long cid, String uid, Instant date) {
        return supportService.generateCode(
                cid, uid,
                ConstantsAccounting.EntityType.gl_trans_header,
                null, date
        );
    }

    /**
     * fiscalYearId có thể không được truyền (FE chỉ gửi periodId, hoặc periodId đổi mà
     * fiscalYearId cũ không theo kịp) — derive lại từ periodId trước khi lưu.
     * Best-effort: nếu không tra được period/fiscalYear thì giữ nguyên giá trị hiện có, không throw,
     * để không phá vỡ các luồng tạo/import GL đang chạy.
     */
    private void syncFiscalYearId(Long cid, String uid, GlTransHeader glTransHeader) {
        if (glTransHeader.getPeriodId() == null) {
            return;
        }
        var period = erpMdModuleService.getPeriod(cid, uid, glTransHeader.getPeriodId());
        if (period != null && period.getFiscalYearId() != null) {
            glTransHeader.setFiscalYearId(period.getFiscalYearId());
        }
    }

    /**
     * Overload dùng cho luồng import theo lô (xem importGl()): tra map đã batch-fetch sẵn
     * thay vì gọi REST getPeriod() cho từng dòng (tránh N+1 khi import nhiều dòng cùng kỳ).
     */
    private void syncFiscalYearId(GlTransHeader glTransHeader, Map<Long, Long> periodFiscalYearMap) {
        if (glTransHeader.getPeriodId() == null) {
            return;
        }
        Long fiscalYearId = periodFiscalYearMap.get(glTransHeader.getPeriodId());
        if (fiscalYearId != null) {
            glTransHeader.setFiscalYearId(fiscalYearId);
        }
    }

    public GlTransHeaderDTO createSingleTransactionHeader(Long cid, String uid, GlTransHeaderDTO request) {


        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);

        GlTransHeader obj = GlTransHeader.of(cid, uid, request);

        if (request.getTransactionStage() == null) {
            request.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        }

        obj.setEditFromId(request.getEditFromId());
        obj.setCompanyId(salePersonDTO.getCompanyCodeId());
        obj.setSalePersonId(salePersonDTO.getId());
        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(Constants.ENTITY_ACTIVE);
        obj.setType("GL");
        syncFiscalYearId(cid, uid, obj);
        obj = repo.save(obj);

        // call api create invoiceFormatLog

        if (request.getDocumentNumber() == null || request.getDocumentNumber().isEmpty()) {
//            var invoiceFormatLog = createInvoiceFormatService.create(cid, uid, obj.getId(), request.getInvoiceFormatId());
//            obj.setDocumentNumber(invoiceFormatLog.getNumberRange());
            Map<String, Object> dataReplace = new HashMap<>();
            dataReplace.put("date", obj.getPostingDate());
            String documentNumber = generateCode(cid, uid, obj.getPostingDate());
            obj.setDocumentNumber(documentNumber);

        }
        obj.setFuncId(obj.getId());
        if (request.getModuleId().compareTo(Constants.MODULE_ID.AR.v()) != 0 && request.getModuleId().compareTo(Constants.MODULE_ID.AP.v()) != 0) {
            obj.setFuncType(Constants.FUNC_TYPE.gl.v());
        }

        obj = repo.save(obj);

        return obj.toDTO();
    }

    /**
     * moduleId: null hoặc MODULE_ID.ALL (6) = tất cả phân hệ; giá trị khác = đúng phân hệ đó.
     */
    public Page<Map<String, Object>> search(Long cid, String uid, String search, String transactionTypeIds, String currencyIds, String transactionStages, String cancelStatuses, Instant fromDate, Instant toDate, Integer statusWork, BigDecimal fromAmount, BigDecimal toAmount, Long moduleId, String postingTypes, Pageable pageable) {
        Long moduleIdToQuery = moduleId == null || Constants.MODULE_ID.ALL.v().equals(moduleId) ? null : moduleId;

        var transactionTypeIdsToQuery = new ArrayList<Long>();
        var currencyIdsToQuery = new ArrayList<Long>();
        var transactionStagesToQuery = new ArrayList<Integer>();
        var cancelStatusToQuery = new ArrayList<Integer>();

        for (String x : transactionTypeIds.split(",")) {
            transactionTypeIdsToQuery.add(Long.parseLong(x));
        }

        for (String x : currencyIds.split(",")) {
            currencyIdsToQuery.add(Long.parseLong(x));
        }

        for (String x : transactionStages.split(",")) {
            transactionStagesToQuery.add(Integer.parseInt(x));
        }

        for (String x : cancelStatuses.split(",")) {
            cancelStatusToQuery.add(Integer.parseInt(x));
        }

        // postingType (Constants.TRANSACTION_POSTING_TYPE): 0 = tất cả
        var postingTypesToQuery = new ArrayList<Integer>();
        for (String x : postingTypes.split(",")) {
            if (!x.isBlank()) postingTypesToQuery.add(Integer.parseInt(x.trim()));
        }
        if (postingTypesToQuery.isEmpty()) postingTypesToQuery.add(0);

        var result = repo.search(cid, search, transactionTypeIdsToQuery, currencyIdsToQuery, transactionStagesToQuery, cancelStatusToQuery, fromDate, toDate, statusWork, uid, fromAmount, toAmount, moduleIdToQuery, postingTypesToQuery, pageable);

        return result;
    }

    /**
     * Danh sách chứng từ có thể gửi vào cancelMulti: cùng điều kiện với checkCancelMulti (GL gốc, đã duyệt,
     * cancelStatus bình thường, không bị getCancelBlockReason chặn), funcType thuộc GL / kết chuyển /
     * phân bổ trả trước; lọc theo postingDate. Lọc toàn bộ trong query để phân trang đúng.
     */
    public Page<GlTransHeaderDTO> listCancelableDocuments(Long cid, Instant fromDate, Instant toDate, Pageable pageable) {
        List<Integer> funcTypes = List.of(
                Constants.FUNC_TYPE.gl.v(),
                Constants.FUNC_TYPE.carry_forward.v(),
                Constants.FUNC_TYPE.allocation_of_prepayment.v());
        return repo.listCancelableDocuments(cid,
                        GL_ORIGIN_MODULE_IDS,
                        Constants.TRANSACTION_HEADER_STATUS.approved.v(),
                        Constants.TRANSACTION_HEADER_STATUS.reject.v(),
                        Constants.CANCEL_STATUS_NORMAL,
                        CANCELED,
                        funcTypes, fromDate, toDate, pageable)
                .map(header -> header.toDTO());
    }

    public Page<Map<String, Object>> searchByType(Long cid, String uid, String search, String transactionTypeIds, String exchangeRateIds, String transactionStages, Instant fromDate, Instant toDate, Integer funcType, Pageable pageable) {

        var transactionTypeIdsToQuery = new ArrayList<Long>();
        var exchangeRateIdsToQuery = new ArrayList<Long>();
        var transactionStagesToQuery = new ArrayList<Integer>();

        for (String x : transactionTypeIds.split(",")) {
            transactionTypeIdsToQuery.add(Long.parseLong(x));
        }

        for (String x : exchangeRateIds.split(",")) {
            exchangeRateIdsToQuery.add(Long.parseLong(x));
        }

        for (String x : transactionStages.split(",")) {
            transactionStagesToQuery.add(Integer.parseInt(x));
        }

//        if (toDate != null) {
//            toDate = toDate.plus(1, ChronoUnit.DAYS);
//        }

        var result = repo.searchByType(cid, search, transactionTypeIdsToQuery, exchangeRateIdsToQuery, transactionStagesToQuery, fromDate, toDate, funcType, pageable);

        return result;
    }

    public String checkCancel(Long cid, Long id) {
        Constants.ValidationCode reason = getCancelBlockReason(cid, id);
        if (reason != null) {
            throw new BusinessException(reason);
        }
        return "success";
    }

    // Phân hệ mà bút toán GL được hạch toán như GL gốc: GL nhập tay và GL sinh từ kho (createGlTransSCM).
    // Chuẩn hóa dấu Nợ/Có, tự gán referenceItemId, cho huỷ hàng loạt.
    private static final List<Long> GL_ORIGIN_MODULE_IDS = List.of(Constants.MODULE_ID.GL.v(), Constants.MODULE_ID.INV.v());

    private static boolean isGlOrigin(Long moduleId) {
        return moduleId != null && GL_ORIGIN_MODULE_IDS.contains(moduleId);
    }

    // null = được phép huỷ, ngược lại là lý do không huỷ được (dùng chung cho checkCancel và cancelMulti)
    private Constants.ValidationCode getCancelBlockReason(Long cid, Long id) {
        GlTransHeader canceled = repo.getByCancelFromIdAndTransactionStage(cid, Constants.ENTITY_ACTIVE, id, Constants.TRANSACTION_HEADER_STATUS.reject.v());
        if (canceled != null) {
            return Constants.ValidationCode.cancellation_record_already_exists;
        }

        var listAdjustment = repo.findAllByCompanyIdAndStatusAndEditFromId(cid, Constants.ENTITY_ACTIVE, id);
        for (var item : listAdjustment) {
            if (!item.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.reject.v()) && !Objects.equals(item.getCancelStatus(), CANCELED)) {
                return Constants.ValidationCode.delete_adjustment_records_before_cancel;
            }
        }
        return null;
    }

    /**
     * Huỷ hàng loạt chứng từ GL: mỗi chứng từ gốc sinh 1 chứng từ huỷ ở trạng thái NHÁP (ghi đảo/ghi âm) cùng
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
        GlTransHeader root = repo.findByCompanyIdAndId(cid, id).orElse(null);
        String documentNumber = root == null ? null : root.getDocumentNumber();
        Constants.ValidationCode reason = checkCancelMulti(cid, root);
        if (reason != null) {
            return TransCancelResult.builder().id(id).success(false).documentNumber(documentNumber)
                    .errorCode(reason.getCode()).errorMessage(ErrorUtil.translate(reason.getMsg())).build();
        }
        try {
            // Go through the Spring proxy so cancelSingle's @Transactional(REQUIRES_NEW) applies.
            GlTransHeader cancelDoc = applicationContext.getBean(GlTransHeaderService.class)
                    .cancelSingle(cid, uid, id, postingType);
            return TransCancelResult.builder().id(id).success(true).documentNumber(documentNumber)
                    .cancelId(cancelDoc.getId())
                    .cancelDocumentNumber(cancelDoc.getDocumentNumber())
                    .build();
        } catch (Exception e) {
            log.error("Cancel GL transaction {} failed", id, e);
            return TransCancelResult.builder().id(id).success(false).documentNumber(documentNumber)
                    .errorMessage(e.getMessage() != null ? ErrorUtil.translate(e.getMessage()) : e.getClass().getSimpleName())
                    .build();
        }
    }

    // REQUIRES_NEW: one item's failure must never affect another item's already-committed cancel document.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public GlTransHeader cancelSingle(Long cid, String uid, Long id, Integer postingType) {
        return createCancelDraft(cid, uid, id, postingType);
    }

    /**
     * Tạo chứng từ hủy nháp trong transaction hiện tại (dùng cho cả cancelSingle và TreasuryPaymentCancelService).
     */
    @Transactional
    public GlTransHeader createCancelDraft(Long cid, String uid, Long id, Integer postingType) {
        GlTransHeader root = repo.findByCompanyIdAndId(cid, id).orElse(null);
        Constants.ValidationCode reason = checkCancelMulti(cid, root);
        if (reason != null) {
            throw new BusinessException(reason);
        }
        // chỉ tạo nháp, không duyệt / gửi workflow
        return cancel(cid, uid, id, postingType, Constants.TRANSACTION_HEADER_STATUS.draft.v());
    }

    /**
     * Kiểm tra chứng từ GL có đủ điều kiện hủy hay không (null = hợp lệ).
     */
    public Constants.ValidationCode checkCancelById(Long cid, Long id) {
        GlTransHeader root = id == null ? null : repo.findByCompanyIdAndId(cid, id).orElse(null);
        return checkCancelMulti(cid, root);
    }

    // Điều kiện huỷ hàng loạt: các điều kiện của checkCancel + chứng từ đã duyệt, chưa bị huỷ và phát sinh từ
    // chính phân hệ GL (GL sinh từ AP/AR/FA... phải huỷ ở phân hệ gốc để không lệch chứng từ gốc)
    private Constants.ValidationCode checkCancelMulti(Long cid, GlTransHeader root) {
        if (root == null || !Objects.equals(root.getStatus(), Constants.ENTITY_ACTIVE)) {
            return Constants.ValidationCode.transaction_header_not_found;
        }
        if (!isGlOrigin(root.getModuleId())) {
            return Constants.ValidationCode.cancel_document_from_other_module;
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

    /**
     * update Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/

    @Transactional
    public GlTransHeader cancel(Long cid, String uid, Long id, Integer postingType, Integer stageId) {
        GlTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        var cloneGlTransHeader = new GlTransHeader();
        MapperUtils.copy(obj, cloneGlTransHeader, "createBy", "createDate", "version", "status", "companyId", "id", "postingType", "transactionStage", "documentNumber", "printFormatNumber", "editFromId", "documentNumberRoot");
        cloneGlTransHeader.setCreateBy(uid);
        cloneGlTransHeader.setUpdateBy(uid);
        cloneGlTransHeader.setCompanyId(cid);
        cloneGlTransHeader.setStatus(Constants.ENTITY_ACTIVE);
        cloneGlTransHeader.setCancelStatus(CANCEL);
        cloneGlTransHeader.setPostingType(postingType);
        cloneGlTransHeader.setCancelFromId(obj.getId());
        cloneGlTransHeader.setTransactionStage(stageId);
        var glth = repo.save(cloneGlTransHeader);
        String documentNumber = generateCode(cid, uid, glth.getPostingDate());
        glth.setDocumentNumber(documentNumber);
        glth.setFuncId(glth.getId());
        repo.save(glth);
        // end create invoiceFormatLog and create printFormatLog
        var listItem = glTransDetailsRepo.findAllByCompanyIdAndGlTransHeaderIdAndStatusOrderByDescriptionAscRecordTypeAsc(cid, obj.getId(), Constants.ENTITY_ACTIVE);
        if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) {
            for (var item : listItem) {
                var cloneItem = new GlTransDetails();
                MapperUtils.copy(item, cloneItem, "createBy", "createDate", "version", "status", "companyId", "id");
                moneyIsland(cid, uid, glth, cloneItem, item.getId());
            }
        } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) {
            for (var item : listItem) {
                var cloneItem = new GlTransDetails();
                MapperUtils.copy(item, cloneItem, "createBy", "createDate", "version", "status", "companyId", "id");
                if (cloneItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    cloneItem.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                } else if (cloneItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                    cloneItem.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                }

                moneyIsland(cid, uid, glth, cloneItem, item.getId());
            }
        }
        obj.setCancelStatus(CANCELED);
        obj.setCancelFromId(glth.getId());
        repo.save(obj);
        treasuryPaymentService.markCanceled(cid, uid, Constants.CLASS_NAME.GL.v(), obj.getId(), glth.getId());

        // Rollback realtime OffsettingAccountHistory:
        // 1. Chứng từ bị hủy (obj → cancelStatus = CANCELED = 2)
        offsettingHistoryJobService.rollbackHistoryForTransHeader(cid, uid, obj.getId());
        // 2. Chứng từ hủy (glth → cancelStatus = CANCEL = 1) — trường hợp glth đã từng được tách đối ứng
        offsettingHistoryJobService.rollbackHistoryForTransHeader(cid, uid, glth.getId());
        return glth;
    }

    private void moneyIsland(Long cid, String uid, GlTransHeader glth, GlTransDetails cloneItem, Long itemId) {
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
        cloneItem.setGlTransHeaderId(glth.getId());


        var item = glTransDetailsRepo.save(cloneItem);
        var coElement = coElementRepo.findByCompanyIdAndTransactionItemId(cid, itemId).orElse(new CoElement());
        if (!coElement.isNew()) {
            var cloneCoElement = new CoElement();
            MapperUtils.copy(coElement, cloneCoElement, "createBy", "createDate", "version", "status", "companyId", "id");
            cloneCoElement.setTransactionItemId(item.getId());
            cloneCoElement.setTransactionHeaderId(glth.getId());
            cloneCoElement.setCompanyId(cid);
            cloneCoElement.setUpdateBy(uid);
            cloneCoElement.setCreateBy(uid);
            cloneCoElement.setStatus(Constants.ENTITY_ACTIVE);
            cloneCoElement = coElementRepo.save(cloneCoElement);

            // clone luôn vùng quản trị (co_element_detail) của coElement gốc sang coElement mới
            List<CoElementDetail> oldCoElementDetails = coElementDetailRepo
                    .findByCompanyIdAndCoElementIdAndTypeAndStatus(cid, coElement.getId(),
                            ConstantsAccounting.CO_ELEMENT_TYPE.CO_ELEMENT.v(), Constants.ENTITY_ACTIVE)
                    .orElse(new ArrayList<>());
            if (!oldCoElementDetails.isEmpty()) {
                List<CoElementDetail> cloneCoElementDetails = new ArrayList<>();
                for (var oldDetail : oldCoElementDetails) {
                    var cloneDetail = new CoElementDetail();
                    MapperUtils.copy(oldDetail, cloneDetail, "createBy", "createDate", "version", "status",
                            "companyId", "id", "coElementId", "transactionItemId", "transactionHeaderId");
                    cloneDetail.setCoElementId(cloneCoElement.getId());
                    cloneDetail.setTransactionItemId(item.getId());
                    cloneDetail.setTransactionHeaderId(glth.getId());
                    cloneDetail.setCompanyId(cid);
                    cloneDetail.setCreateBy(uid);
                    cloneDetail.setUpdateBy(uid);
                    cloneDetail.setStatus(Constants.ENTITY_ACTIVE);
                    cloneCoElementDetails.add(cloneDetail);
                }
                coElementDetailRepo.saveAll(cloneCoElementDetails);
            }
        }
        item.setReferenceItemId(item.getId());
        glTransDetailsRepo.save(item);
    }

    public GlTransHeaderDTO create(Long cid, String uid, CreateGlTransHeader request) {
        if (request.getFuncType() == null) {
            request.setFuncType(Constants.FUNC_TYPE.gl.v());
        }
        var result = createGeneralLedger(cid, uid, request, false);
        return result;
    }


    public GLtransHeaderShareDto createOrUpdateBytransHeader(Long cid, String uid, GLtransHeaderShareDto request) {
        GlTransHeader glTransHeader;
        Long salePersonId = null;
        //create transaction header
        if (!uid.equals("system")) {
            ExtendSalePersonDTO salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);
            salePersonId = salePersonDTO.getId();
        } else {
            salePersonId = 1L;
        }

        validateCreateGlTransRequestV2(cid, uid, request);
        // Check if this is an update or create operation
        if (request.getId() != null && request.getId() > 0) {
            // UPDATE: Find existing record
            Optional<GlTransHeader> existingHeader = repo.findById(request.getId());
            if (existingHeader.isPresent()) {
                glTransHeader = existingHeader.get();
                // Map updated fields from request
                MapperUtils.map(request, glTransHeader);
                glTransHeader.setUpdateBy(uid);
                glTransHeader.setUpdateBy(uid); // Assuming you have this field
            } else {
                throw new RuntimeException("GL Transaction Header with ID " + request.getId() + " not found");
            }
            // Save header
            syncFiscalYearId(cid, uid, glTransHeader);
            glTransHeader = repo.save(glTransHeader);
        } else {
            // CREATE: New record
            glTransHeader = MapperUtils.map(request, GlTransHeader.class);
            glTransHeader.setCompanyId(cid);
            glTransHeader.setCreateBy(uid);
            glTransHeader.setSalePersonId(salePersonId);
            glTransHeader.setUpdateBy(uid);
            // Save header
            syncFiscalYearId(cid, uid, glTransHeader);
            glTransHeader = repo.save(glTransHeader);

//            DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, request.getDocumentTypeId());
            //create invoiceFormatLog
//            var invoiceFormatLog = createInvoiceFormatService.create(cid, uid, glTransHeader.getId(), documentTypeDTO.getInvoiceFormatId());
//            glTransHeader.setDocumentNumber(invoiceFormatLog.getNumberRange());
            String documentNumber = generateCode(cid, uid, glTransHeader.getPostingDate());
            glTransHeader.setDocumentNumber(documentNumber);

            // create printFormatLog
            PrintFormatLogDTO printFormatLogDTO = new PrintFormatLogDTO();
            printFormatLogDTO.setHeaderTransId(glTransHeader.getId());
//            printFormatLogDTO.setPrintFormatId(documentTypeDTO.getPrintFormatId());
            printFormatLogDTO.setPostingDate(request.getPostingDate());

            var printFormatLog = erpMdModuleService.createPrintFormatLog(cid, uid, printFormatLogDTO);
            glTransHeader.setPrintFormatNumber(printFormatLog.getFormat());
            glTransHeader = repo.save(glTransHeader);

            if (glTransHeader.getCancelFromId() != null) {
                GlTransHeader glTransHeaderInDb = repo.findById(glTransHeader.getCancelFromId()).orElse(null);
                if (glTransHeaderInDb != null) {
                    glTransHeaderInDb.setCancelFromId(glTransHeader.getId());
                    repo.save(glTransHeaderInDb);
                }
            }
        }

        // Handle details with proper Create/Update/Delete logic
        List<GlTransDetails> detailsToSave = new ArrayList<>();
        List<Long> detailsToDelete = new ArrayList<>();

        if (request.getDetails() != null && !request.getDetails().isEmpty()) {

            // If this is an update operation, get existing details
            List<GlTransDetails> existingDetails = new ArrayList<>();
            if (request.getId() != null && request.getId() > 0) {
                existingDetails = glTransDetailsRepo.findAllByCompanyIdAndGlTransHeaderId(cid, glTransHeader.getId());
            }

            // Process incoming details
            for (GLTransDetailShareDto detailDto : request.getDetails()) {
                if (detailDto.getId() != null && detailDto.getId() > 0) {
                    // UPDATE existing detail
                    Optional<GlTransDetails> existingDetail = existingDetails.stream()
                            .filter(d -> d.getId().equals(detailDto.getId()))
                            .findFirst();

                    if (existingDetail.isPresent()) {
                        GlTransDetails detailToUpdate = existingDetail.get();
                        // Map updated fields, preserving audit info
                        MapperUtils.map(detailDto, detailToUpdate);
                        detailToUpdate.setUpdateBy(uid);
                        detailsToSave.add(detailToUpdate);
                    } else {
                        throw new RuntimeException("Detail with ID " + detailDto.getId() + " not found");
                    }
                } else {
                    // CREATE new detail
                    GlTransDetails newDetail = MapperUtils.map(detailDto, GlTransDetails.class);
                    newDetail.setGlTransHeaderId(glTransHeader.getId());
                    newDetail.setCompanyId(cid);
                    newDetail.setCreateBy(uid);
                    newDetail.setUpdateBy(uid);
//                    detailsToSave.add(newDetail);
                    createTransDetail(cid, uid, request.getPostingType(), MapperUtils.map(newDetail, GlTransDetailsDTO.class), glTransHeader);
                }
            }

            // Find details to DELETE (existing details not in the request)
            if (!existingDetails.isEmpty()) {
                Set<Long> incomingDetailIds = request.getDetails().stream()
                        .map(GLTransDetailShareDto::getId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());

                detailsToDelete = existingDetails.stream()
                        .map(GlTransDetails::getId)
                        .filter(id -> !incomingDetailIds.contains(id))
                        .collect(Collectors.toList());
            }
        }

        // Execute database operations
        // 1. DELETE removed details
        if (!detailsToDelete.isEmpty()) {
            glTransDetailsRepo.deleteAllById(detailsToDelete);
        }

        // 2. SAVE (CREATE/UPDATE) details
        if (!detailsToSave.isEmpty()) {
            glTransDetailsRepo.saveAll(detailsToSave);
        }

        return MapperUtils.map(glTransHeader, GLtransHeaderShareDto.class);
    }


    public BudgetTransactionResponse checkValidIntegration(Long cid, String uid, IntegratedTransactionRequest integratedTransactionRequest) {
        return shareTransactionAPI.checkData(RequestContext.of(cid, uid), integratedTransactionRequest);
    }

    public BudgetTransactionResponse checkIntegration(Long cid, String uid, CreateGlTransHeader payload) {
        return new BudgetTransactionResponse();
    }

    public BudgetTransactionResponse checkFm(Long cid, String uid, Long glTransHeaderId) {
        try {
            GlTransHeader glTransHeader = repo.findByCompanyIdAndId(cid, glTransHeaderId)
                    .orElseThrow(() -> new EntityNotFoundException("GlTransHeader not found with id: " + glTransHeaderId));
            var listTransactionItem = glTransDetailsRepo.findAllByCompanyIdAndGlTransHeaderIdAndStatusOrderByDescriptionAscRecordTypeAsc(cid, glTransHeaderId, Constants.ENTITY_ACTIVE);
            IntegratedTransactionRequest integratedTransactionRequest = toIntegratedTransactionRequestPending(cid, uid, glTransHeader, listTransactionItem, new HashSet<>());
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
            result = "GL_" + formattedDate + "_" + number;
        } while (
                repo.findByCompanyIdAndReferenceDocument(cid, result).isPresent()
        );

        return result;
    }


    IntegratedTransactionRequest toIntegratedTransactionRequest(Long cid, String uid, CreateGlTransHeader payload, Set<String> deleteKeyIds) {
        IntegratedTransactionRequest request = new IntegratedTransactionRequest();
        String documentCode = payload.getDocumentNumber();
        if (Objects.isNull(documentCode)) {
            documentCode = randomCode(cid, payload.getPostingDate());
        } else {
            documentCode = "GL_" + documentCode;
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
        List<GlTransDetailsDTO> items = payload.getItems();
        if (items == null || items.isEmpty()) {
            return request;
        }
        Map<Long, String> mapIdNameSegment = erpMdModuleService.getAllSegmentValue(cid, uid).stream().collect(Collectors.toMap(SegmentValueDTO::getId, SegmentValueDTO::getSegmentValueCode));
        Map<Long, ErpAccountDTO> mapAccount = erpMdModuleService.listAccountByIds(cid, uid, payload.getItems().stream().map(a -> a.getAccountId()).collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(
                        ErpAccountDTO::getId,
                        Function.identity()
                ));

        Map<Long, TaxDTO> taxDTOMap = new HashMap<>();
        List<Long> taxtIds = payload.getItems().stream().filter(x -> x.getTaxId() != null).map(item -> item.getTaxId()).collect(Collectors.toList());
        if (!taxtIds.isEmpty()) {
            taxDTOMap = erpMdModuleService.getListTaxByIds(cid, uid, taxtIds, Constants.ENTITY_ACTIVE)
                    .stream()
                    .collect(Collectors.toMap(
                            TaxDTO::getId,
                            Function.identity()
                    ));
        }
        Long activityCenterId = 0L;
        for (GlTransDetailsDTO detailsDTO : payload.getItems()) {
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

//            if (Objects.isNull(detailsDTO.getActivityCenterId())) continue;
            String accountCode = null;
            ErpAccountDTO accountDTO = mapAccount.get(detailsDTO.getAccountId());
            if (accountDTO == null) continue;
            if (accountDTO.getAccountType() == null || accountDTO.getAccountType() != 1) continue;

            if (Objects.isNull(accountDTO)) {
                throw new BusinessException(errorMessage("account-not-found-by-id", detailsDTO.getAccountId()));
            }
            accountCode = accountDTO.getAccountCode();

            String activityCenterCode = mapIdNameSegment.get(activityCenterId);
            if (Objects.isNull(activityCenterCode)) {
                throw new BusinessException(errorMessage("activity-center-not-found-by-id", detailsDTO.getActivityCenterId()));
            }

            BudgetTransactionDTO budgetTransaction = new BudgetTransactionDTO();
//            budgetTransaction.setFundCode(payload.getFundCode());
            Map<String, Object> conversionField = new HashMap<>();
            conversionField.put("accountCode", accountCode);
            conversionField.put("activityCenterCode", activityCenterCode);
            budgetTransaction.setConversionField(conversionField);
            budgetTransaction.setFundCenterCode(null);
            TaxDTO taxDTO = taxDTOMap.get(detailsDTO.getTaxId());
            budgetTransaction.setTaxRate(taxDTO != null ? taxDTO.getRate() : BigDecimal.ZERO);
            budgetTransaction.setAmount(detailsDTO.getLocalAmount() != null ? detailsDTO.getLocalAmount() : BigDecimal.ZERO);
            budgetTransaction.setAmountBeforeTax(detailsDTO.getLocalAmount() != null ? detailsDTO.getLocalAmount() : BigDecimal.ZERO);
            budgetTransaction.setAmountAfterTax(BigDecimal.ZERO);
            budgetTransaction.setUnit("VND"); //thay day bang baseCurrencyCode
            budgetTransaction.setIntegrationKey(detailsDTO.getId() != null ? detailsDTO.getId().toString() : null);
            budgetTransactions.add(budgetTransaction);
        }
        if (budgetTransactions.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.account_or_activity_center_required);
        }
        request.setBudgetTransactionDTOs(budgetTransactions);

        return request;
    }

    IntegratedTransactionRequest toIntegratedTransactionRequestPending(Long cid, String uid, GlTransHeader payload, List<GlTransDetails> items, Set<String> deleteKeyIds) {
        IntegratedTransactionRequest request = new IntegratedTransactionRequest();
        String documentCode = payload.getDocumentNumber();
        if (Objects.isNull(documentCode)) {
            documentCode = randomCode(cid, payload.getPostingDate());
        } else {
            documentCode = "GL_" + documentCode;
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
        List<Long> itemIds = items.stream().map(GlTransDetails::getId).toList();
        List<CoElementDetail> coElementDetails = coElementDetailRepo.findByCompanyIdAndTransactionItemIdIn(cid, itemIds).orElse(new ArrayList<>());
        Map<Long, String> mapIdNameSegment = erpMdModuleService.getAllSegmentValue(cid, uid).stream().collect(Collectors.toMap(SegmentValueDTO::getId, SegmentValueDTO::getSegmentValueCode));
        Map<Long, ErpAccountDTO> mapAccount = erpMdModuleService.listAccountByIds(cid, uid, items.stream().map(GlTransDetails::getAccountId).collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(
                        ErpAccountDTO::getId,
                        Function.identity()
                ));

        Map<Long, TaxDTO> taxDTOMap = new HashMap<>();
        List<Long> taxtIds = items.stream().map(GlTransDetails::getTaxId).filter(Objects::nonNull).collect(Collectors.toList());
        if (!taxtIds.isEmpty()) {
            taxDTOMap = erpMdModuleService.getListTaxByIds(cid, uid, taxtIds, Constants.ENTITY_ACTIVE)
                    .stream()
                    .collect(Collectors.toMap(
                            TaxDTO::getId,
                            Function.identity()
                    ));
        }

        for (GlTransDetails detailsDTO : items) {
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
            ErpAccountDTO accountDTO = mapAccount.get(detailsDTO.getAccountId());
            if (accountDTO == null) continue;
            if (accountDTO.getAccountType() == null || accountDTO.getAccountType() != 1) continue;

            if (Objects.isNull(accountDTO)) {
                throw new BusinessException(errorMessage("account-not-found-by-id", detailsDTO.getAccountId()));
            }
            accountCode = accountDTO.getAccountCode();

            String activityCenterCode = mapIdNameSegment.get(activityCenterId);
            if (Objects.isNull(activityCenterCode)) {
                throw new BusinessException(errorMessage("activity-center-not-found-by-id", activityCenterId));
            }

            BudgetTransactionDTO budgetTransaction = new BudgetTransactionDTO();
//            budgetTransaction.setFundCode(payload.getFundCode());
            Map<String, Object> conversionField = new HashMap<>();
            conversionField.put("accountCode", accountCode);
            conversionField.put("activityCenterCode", activityCenterCode);
            budgetTransaction.setConversionField(conversionField);
            budgetTransaction.setFundCenterCode(null);
            TaxDTO taxDTO = taxDTOMap.get(detailsDTO.getTaxId());
            budgetTransaction.setTaxRate(taxDTO != null ? taxDTO.getRate() : BigDecimal.ZERO);
            budgetTransaction.setAmount(detailsDTO.getLocalAmount() != null ? detailsDTO.getLocalAmount() : BigDecimal.ZERO);
            budgetTransaction.setAmountBeforeTax(detailsDTO.getLocalAmount() != null ? detailsDTO.getLocalAmount() : BigDecimal.ZERO);
            budgetTransaction.setAmountAfterTax(BigDecimal.ZERO);
            budgetTransaction.setUnit("VND"); //thay day bang baseCurrencyCode
            budgetTransaction.setIntegrationKey(detailsDTO.getId() != null ? detailsDTO.getId().toString() : null);
            budgetTransactions.add(budgetTransaction);
        }
        if (budgetTransactions.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.account_or_activity_center_required);
        }
        request.setBudgetTransactionDTOs(budgetTransactions);

        return request;
    }


    public GlTransHeaderDTO update(Long cid, String uid, Long id, CreateGlTransHeader request) {
        validateCreateGlTransRequest(cid, uid, request);
        GlTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        var listItem = glTransDetailsRepo.findAllByCompanyIdAndGlTransHeaderId(cid, obj.getId());

        // Bút toán ngoại bảng: bỏ qua check Nợ = Có bên dưới (giống validateCreateGlTransRequest ở
        // trên) — check riêng này KHÔNG dùng lại kết quả debit/credit của validateCreateGlTransRequest
        // (hàm đó không trả ra), nên phải lặp lại điều kiện ở đây. Coi là ngoại bảng nếu request gửi
        // funcType = off_balance HOẶC header đang sửa ĐÃ là off_balance (giữ nguyên trạng thái kể cả
        // khi FE không resend funcType lần sửa này) — funcType của obj thì để nguyên logic "chỉ set
        // khi null" bên dưới tự lo, không liên quan biến này.
        boolean isOffBalanceEntry = Constants.FUNC_TYPE.off_balance.v().equals(request.getFuncType())
                || Constants.FUNC_TYPE.off_balance.v().equals(obj.getFuncType());
        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        for (GlTransDetailsDTO glItem : request.getItems()) {
            //validate credit - debit = 0
            if (glItem.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                if (glItem.getTransactionAmount() != null) {
                    debit = debit.add(glItem.getTransactionAmount());
                }
            } else {
                if (glItem.getTransactionAmount() != null) {
                    credit = credit.add(glItem.getTransactionAmount());
                }
            }
        }

        if (!isOffBalanceEntry && debit.subtract(credit).compareTo(BigDecimal.ZERO) != 0) {
            throw new BusinessException(Constants.ValidationCode.debit_and_credit_not_equal);
        }

        List<GlTransDetailsDTO> currentItems = new ArrayList<>();
        if (obj.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.draft.v())) {
            MapperUtils.copyWithoutAudit(request, obj);
            //inactive items
            var inactiveIds = new ArrayList<Long>();
            for (var item : request.getItems()) {
                if (item.getId() != null) {
                    inactiveIds.add(item.getId());
                }
            }
            var listInactiveItems = glTransDetailsRepo.getInactiveGldetails(cid, obj.getId(), inactiveIds);
            for (var item : listInactiveItems) {
                item.setStatus(Constants.ENTITY_INACTIVE);
                item.setUpdateBy(uid);
                glTransDetailsRepo.save(item);
            }
            for (var itemDTO : request.getItems()) {
                var existItems = glTransDetailsRepo.findByCompanyIdAndId(cid, itemDTO.getId()).orElse(new GlTransDetails());
                if (existItems.isNew()) {
                    GlTransDetails item = GlTransDetails.of(cid, uid, itemDTO);
                    item.setGlTransHeaderId(obj.getId());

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


                    CoElementDTO coElementDTO = CoElement.toDTOFromTransDetailsDTO(cid, uid, itemDTO);
                    CoElement coElement = CoElement.of(cid, uid, coElementDTO);

                    coElement.setCompanyId(cid);
                    coElement.setCreateBy(uid);
                    coElement.setUpdateBy(uid);
                    coElement.setStatus(Constants.ENTITY_ACTIVE);
                    item = glTransDetailsRepo.save(item);
                    item.setReferenceItemId(item.getId());
                    item = glTransDetailsRepo.save(item);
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
                    existItems.setCompanyId(cid);
                    existItems = glTransDetailsRepo.save(existItems);
                    itemDTO.setId(existItems.getId());
                }
                currentItems.add(itemDTO);
            }

            updateCoElement(cid, uid, currentItems, listItem);

        } else if (obj.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v()) || obj.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            obj.setAddress(request.getAddress());
            obj.setNamePartner(request.getNamePartner());
            obj.setReferenceDocument(request.getReferenceDocument());
            obj.setDescription(request.getDescription());

            for (var itemDTO : request.getItems()) {
                for (var item : listItem) {
                    if (item.getId().equals(itemDTO.getId())) {

                        MapperUtils.copyWithoutAudit(itemDTO, item);

                        if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            if (item.getLocalAmount() != null) {
                                item.setLocalAmount(item.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                                itemDTO.setLocalAmount(item.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                            if (item.getTransactionAmount() != null) {
                                item.setTransactionAmount(item.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                                itemDTO.setTransactionAmount(item.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                            }
                        }
                        item.setCompanyId(cid);
                        item.setUpdateBy(uid);
                        item = glTransDetailsRepo.save(item);
                        currentItems.add(itemDTO);
                    }
                }
            }

            updateCoElement(cid, uid, currentItems, listItem);

        }

        var invoice = invoiceRepo.findByCompanyIdAndTransHeaderIdAndStatus(cid, request.getId(), Constants.ENTITY_ACTIVE).orElse(new Invoice());

        if (!invoice.isNew()) {
            invoice.setInvoiceFormat(request.getInvoiceFormat());
            invoice.setInvoiceNumber(request.getInvoiceNumber());
            invoice.setInvoiceSign(request.getInvoiceSign());
            invoice.setPartnerIssueId(request.getPartnerIssueId());
            invoice.setTaxCategory(request.getTaxCategory());
            invoice.setInvoiceDate(request.getInvoiceDate());
            invoice.setUpdateBy(uid);
            invoiceRepo.save(invoice);
        } else {
            invoice.setInvoiceFormat(request.getInvoiceFormat());
            invoice.setInvoiceNumber(request.getInvoiceNumber());
            invoice.setInvoiceSign(request.getInvoiceSign());
            invoice.setTransHeaderId(request.getId());
            invoice.setPartnerIssueId(request.getPartnerIssueId());
            invoice.setTaxCategory(request.getTaxCategory());
            invoice.setCompanyId(cid);
            invoice.setInvoiceDate(request.getInvoiceDate());
            invoice.setCreateBy(uid);
            invoice.setUpdateBy(uid);
            invoice.setStatus(Constants.ENTITY_ACTIVE);
            invoiceRepo.save(invoice);
        }

        obj.setFuncId(obj.getId());
        // Chỉ set mặc định funcType = gl khi header CHƯA có funcType (null) — không ép cứng về gl như
        // code cũ nữa, vì sẽ xoá mất funcType hiện có của header đang sửa (off_balance, hoặc bất kỳ
        // funcType nào khác) mỗi khi update, làm hỏng routing offsetting ở các lần duyệt/tách đối ứng
        // sau (xem isOffBalanceTransaction) hoặc mất liên kết với funcType gốc.
        if (obj.getFuncType() == null) {
            obj.setFuncType(Constants.FUNC_TYPE.gl.v());
        }
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj.setCompanyId(cid);
        syncFiscalYearId(cid, uid, obj);
        obj = repo.save(obj);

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
        return obj.toDTO();
    }

    public void updateCoElement(
            Long cid,
            String uid,
            List<GlTransDetailsDTO> items,
            List<GlTransDetails> oldItems
    ) {
        if (items == null) {
            items = new ArrayList<>();
        }
        if (oldItems == null) {
            oldItems = new ArrayList<>();
        }

        List<Long> itemIds = items.stream()
                .map(GlTransDetailsDTO::getId)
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

        for (GlTransDetailsDTO itemDTO : items) {
            if (itemDTO.getId() == null) {
                continue;
            }

            CoElement co = coByTransactionItemId.getOrDefault(itemDTO.getId(), new CoElement());

            if (co.isNew()) {
                if (!hasSegment(itemDTO)) {
                    continue;
                }

                CoElementDTO coElementDTO = CoElement.toDTOFromTransDetailsDTO(cid, uid, itemDTO);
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

        for (GlTransDetailsDTO itemDTO : items) {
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
                .map(GlTransDetails::getId)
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
    /**
     * delete Account
     * cid : id of company update
     * uid: id of user update
     * id: id of record
     **/

    @Transactional
    public GlTransHeaderDTO markDelete(Long cid, String uid, Long id) {
        GlTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);
        try {
            if (cid.equals(properties.getCid())) {
                shareTransactionAPI.deleteBy(RequestContext.of(cid, uid), SOURCE, "GL_" + obj.getDocumentNumber());
            }
        } catch (Exception e) {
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
    public ExtendGlTransHeaderDTO findByCompanyIdAndId(Long cid, Long id) {
        GlTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElse(new GlTransHeader());
        var result = obj.toExtendGlTransHeaderDTO();


        if (obj.getCancelFromId() != null) {
            repo.findByCompanyIdAndId(cid, obj.getCancelFromId()).ifPresent(cancelFrom -> result.setCancelFromDocumentNumber(cancelFrom.getDocumentNumber()));
        }

        if (obj.getEditFromId() != null) {
            repo.findByCompanyIdAndId(cid, obj.getEditFromId()).ifPresent(editFrom -> result.setEditFromDocumentNumber(editFrom.getDocumentNumber()));
        }

        var invoice = invoiceRepo.findByCompanyIdAndTransHeaderIdAndStatus(cid, id, Constants.ENTITY_ACTIVE).orElse(new Invoice());

        if (!invoice.isNew()) {
            result.setInvoiceFormat(invoice.getInvoiceFormat());
            result.setInvoiceSign(invoice.getInvoiceSign());
            result.setInvoiceNumber(invoice.getInvoiceNumber());
            result.setTaxCategory(invoice.getTaxCategory());
            result.setPartnerIssueId(invoice.getPartnerIssueId());
            result.setUrl(invoice.getUrl());
            result.setInvoiceDate(invoice.getInvoiceDate());
        }
        Map<String, Object> workflowConfig = new HashMap<>();
        workflowConfig.put("refType", Constants.CLASS_NAME.GL.v());
        workflowConfig.put("refApp", Constants.APP_NAME);
        workflowConfig.put("refEntity", "gl_trans_header");
        workflowConfig.put("refId", id);
        result.setWorkflowConfig(workflowConfig);
        return result;
    }

    public List<GlTransHeaderDTO> listByReferenceId(Long cid, Long funcId, Integer funcType) {

        var result = new ArrayList<GlTransHeaderDTO>();

        List<GlTransHeader> listTran = repo.findByCompanyIdAndFuncIdAndFuncTypeAndStatus(cid, funcId, funcType, Constants.ENTITY_ACTIVE);

        for (var tran : listTran) {
            result.add(tran.toDTO());
        }

        return result;
    }

    @Transactional
    public GlTransHeaderDTO createGeneralLedger(Long cid, String uid, CreateGlTransHeader request, boolean postFm) {

        //validate trans request
        validateCreateGlTransRequest(cid, uid, request);

        return createGeneralLedgerWithoutValid(cid, uid, request, postFm);
    }

    @Transactional
    public void createGlTransSCM(Long cid, String uid, CreateGlTransHeader request) {
//        DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, request.getDocumentTypeId());
//        request.setInvoiceFormatId(documentTypeDTO.getInvoiceFormatId());
//        request.setPrintFormatId(documentTypeDTO.getPrintFormatId());
        if (request.getPostingType() == null) {
            request.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
        }
        request.setModuleId(Constants.MODULE_ID.INV.v());
        request.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
        request.setDescription("Create GL from SCM");
        if (request.getExchangeRate() == null) {
            request.setExchangeRate(BigDecimal.ONE);
        }
        request.getItems().forEach(item -> {
            if (item.getTransactionAmount() != null) {
                item.setLocalAmount(item.getTransactionAmount().multiply(request.getExchangeRate()));
            }
        });

        GlTransHeaderDTO glTransHeaderDTO = createGeneralLedgerWithoutValid(cid, uid, request, false);
        ApproveTransactionRequest approveTransactionRequest = new ApproveTransactionRequest();
        if (glTransHeaderDTO.getId() != null) {
            approveTransactionRequest.setTransactionHeaderId(glTransHeaderDTO.getId());
            approveTransactionRequest.setTransactionHeaderStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
            try {
                changeStage(cid, uid, approveTransactionRequest);
            } catch (ParseException e) {
                log.error("Error approve transaction header: " + e.getMessage());
            }
        }

        try {
            Map<String, Object> data = new HashMap<>();
            data.put("invHeaderCode", glTransHeaderDTO.getReferenceDocument()); // Ma Kho
            data.put("erpGLCode", glTransHeaderDTO.getDocumentNumber()); //  Ma cua GL
            data.put("erpGLId", glTransHeaderDTO.getId()); // id cua GL

            eventPublish.publish(
                    "scm-inv-service-sync-gl", // scm-inv-service-sync-gl
                    cid,
                    EventRequest.builder()
                            .companyId(cid)
                            .event("ERP_GL") // ERP_GL
                            .payload(data)
                            .build()
            );
        } catch (Exception e) {
            log.error("---> Sync to Inventory error ---> event: {}", "ERP_GL", e);
        }
    }

    @Transactional
    public GlTransHeaderDTO createGeneralLedgerV2(Long cid, String uid, CreateGlTransHeader request) {

        //validate trans request
        validateCreateGlTransRequest(cid, uid, request);
        request.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
        GlTransHeaderDTO glTransHeaderDTO = createGeneralLedgerWithoutValid(cid, uid, request, false);
        ApproveTransactionRequest approveTransactionRequest = new ApproveTransactionRequest();
        if (glTransHeaderDTO.getId() != null) {
            approveTransactionRequest.setTransactionHeaderId(glTransHeaderDTO.getId());
            approveTransactionRequest.setTransactionHeaderStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
            try {
                changeStage(cid, uid, approveTransactionRequest);
            } catch (ParseException e) {
                log.error("Error approve transaction header: " + e.getMessage());
            }
        }
        return glTransHeaderDTO;
    }

    @Transactional
    public GlTransHeaderDTO createGeneralLedgerByFA(Long cid, String uid, CreateGlTransHeader request) {

        //validate trans request
        validateCreateGlTransRequest(cid, uid, request);

        return createGeneralLedgerWithoutValidByFA(cid, uid, request);
    }

    @Transactional
    public GlTransHeaderDTO createGeneralLedgerWithoutValid(Long cid, String uid, CreateGlTransHeader request, boolean postFm) {
        Long salePersonId = null;
        //create transaction header
        if (!uid.equals("system")) {
            ExtendSalePersonDTO salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);
            salePersonId = salePersonDTO.getId();
        } else {
            salePersonId = 1L;
        }
        GlTransHeader glTransHeader = GlTransHeader.of(cid, uid, request);

        if (request.getTransactionStage() == null) {
            request.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        }
        glTransHeader.setId(null);
        glTransHeader.setCompanyId(cid);
        glTransHeader.setCreateBy(uid);
        glTransHeader.setUpdateBy(uid);
        glTransHeader.setSalePersonId(salePersonId);
        glTransHeader.setStatus(Constants.ENTITY_ACTIVE);
        glTransHeader.setType("GL");
        syncFiscalYearId(cid, uid, glTransHeader);
        glTransHeader = repo.save(glTransHeader);
        request.setDocumentNumber(glTransHeader.getDocumentNumber());
        // invoice
        if (request.getInvoiceNumber() != null && !request.getInvoiceNumber().isEmpty()) {
            var invoiceDTO = new InvoiceDTO();
            invoiceDTO.setTransHeaderId(glTransHeader.getId());
            invoiceDTO.setInvoiceFormat(request.getInvoiceFormat());
            invoiceDTO.setInvoiceNumber(request.getInvoiceNumber());
            invoiceDTO.setInvoiceSign(request.getInvoiceSign());
            invoiceDTO.setUrl(request.getUrl());
            invoiceDTO.setInvoiceDate(request.getInvoiceDate());
            invoiceDTO.setPartnerIssueId(request.getPartnerIssueId());
            invoiceDTO.setTaxCategory(request.getTaxCategory());
            invoiceDTO.setTaxType(Constants.TAX_TYPE.input.v());
            invoiceDTO.setPostingDate(request.getPostingDate());
            invoiceDTO.setSrcApp(Constants.MODULE_ID.GL.v());
            var invoice = invoiceService.create(cid, uid, invoiceDTO);
        }

        //funcID
        // off_balance tự self-reference funcId = chính id header, giống gl (không có module/chứng từ
        // gốc nào khác để tham chiếu).
        if (glTransHeader.getFuncType().equals(Constants.FUNC_TYPE.gl.v())
                || glTransHeader.getFuncType().equals(Constants.FUNC_TYPE.off_balance.v())) {
            glTransHeader.setFuncId(glTransHeader.getId());
        }

        //create invoiceFormatLog
        if (request.getDocumentNumber() == null || request.getDocumentNumber().isEmpty()) {
//            var invoiceFormatLog = createInvoiceFormatService.create(cid, uid, glTransHeader.getId(), request.getInvoiceFormatId());
//            glTransHeader.setDocumentNumber(invoiceFormatLog.getNumberRange());
            String documentNumber = generateCode(cid, uid, glTransHeader.getPostingDate());
            glTransHeader.setDocumentNumber(documentNumber);
            glTransHeader = repo.save(glTransHeader);
        }

//        DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, request.getDocumentTypeId());
//        // create printFormatLog
//        if (documentTypeDTO.getPrintFormatId() != null && request.getPrintFormatNumber() == null) {
//            PrintFormatLogDTO printFormatLogDTO = new PrintFormatLogDTO();
//            printFormatLogDTO.setHeaderTransId(glTransHeader.getId());
//            printFormatLogDTO.setPrintFormatId(documentTypeDTO.getPrintFormatId());
//            printFormatLogDTO.setPostingDate(request.getPostingDate());
//
//            var printFormatLog = erpMdModuleService.createPrintFormatLog(cid, uid, printFormatLogDTO);
//            glTransHeader.setPrintFormatNumber(printFormatLog.getFormat());
//        }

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

        for (ErpAccountDTO accountDTO : listAccountByType) {
            if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_REVENUE_COST)) {
                accountsRevenueCost.add(accountDTO.getId());
            }
            if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_BALANCE_SHEET)) {
                accountsBalanceSheet.add(accountDTO.getId());
            }
            if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_EXPENSE_ITEM)) {
                accountsExpense.add(accountDTO.getId());
            }
        }
        for (GlTransDetailsDTO item : request.getItems()) {
            item.setGlTransHeaderId(glTransHeader.getId());
            GlTransDetails glTransDetails = createTransDetail(cid, uid, request.getPostingType(), item, glTransHeader);
            item.setId(glTransDetails.getId());
            if (hasSegment(item)) {
                //create coElement
                item.setId(glTransDetails.getId());
                createCoElement(cid, uid, item, accountsRevenueCost, accountsExpense);
            }
        }

        if (glTransHeader.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v()) && glTransHeader.getId() != null) {
            try {
                offsettingAccountService.checkAndCreateOffsettingDocument(cid, uid, List.of(glTransHeader.getId()));
            } catch (Exception e) {
                log.error("Error auto offsetting document for glTransHeaderId: {} , error: {}", glTransHeader.getId(), e.getMessage());
            }
        }

        return glTransHeader.toDTO();
    }

    @Transactional
    public GlTransImport createGLByImport(Long cid, String uid, CreateGlTransHeader request, boolean postFm, Map<Long, Long> periodFiscalYearMap) {
        GlTransImport mapResult = new GlTransImport();
        List<GlTransDetails> listDetails = new ArrayList<>();
        GlTransHeader glTransHeader = GlTransHeader.of(cid, uid, request);

        if (request.getTransactionStage() == null) {
            request.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        }
        glTransHeader.setId(null);
        glTransHeader.setCompanyId(cid);
        glTransHeader.setCreateBy(uid);
        glTransHeader.setUpdateBy(uid);
        glTransHeader.setStatus(Constants.ENTITY_ACTIVE);
        glTransHeader.setType("GL");
        glTransHeader.setId(SnowflakeId.getInstance().nextId());
        syncFiscalYearId(glTransHeader, periodFiscalYearMap);
        request.setDocumentNumber(glTransHeader.getDocumentNumber());
        //funcID
        // off_balance tự self-reference funcId = chính id header, giống gl (không có module/chứng từ
        // gốc nào khác để tham chiếu).
        if (glTransHeader.getFuncType().equals(Constants.FUNC_TYPE.gl.v())
                || glTransHeader.getFuncType().equals(Constants.FUNC_TYPE.off_balance.v())) {
            glTransHeader.setFuncId(glTransHeader.getId());
        }

        //create invoiceFormatLog
        if (request.getDocumentNumber() == null || request.getDocumentNumber().isEmpty()) {
//            var invoiceFormatLog = createInvoiceFormatService.create(cid, uid, glTransHeader.getId(), request.getInvoiceFormatId());
//            glTransHeader.setDocumentNumber(invoiceFormatLog.getNumberRange());
            String documentNumber = generateCode(cid, uid, glTransHeader.getPostingDate());
            glTransHeader.setDocumentNumber(documentNumber);
        }

//        DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, request.getDocumentTypeId());
//        // create printFormatLog
//        if (documentTypeDTO.getPrintFormatId() != null && request.getPrintFormatNumber() == null) {
//            PrintFormatLogDTO printFormatLogDTO = new PrintFormatLogDTO();
//            printFormatLogDTO.setHeaderTransId(glTransHeader.getId());
//            printFormatLogDTO.setPrintFormatId(documentTypeDTO.getPrintFormatId());
//            printFormatLogDTO.setPostingDate(request.getPostingDate());
//
//            var printFormatLog = erpMdModuleService.createPrintFormatLog(cid, uid, printFormatLogDTO);
//            glTransHeader.setPrintFormatNumber(printFormatLog.getFormat());
//        }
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

        for (ErpAccountDTO accountDTO : listAccountByType) {
            if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_REVENUE_COST)) {
                accountsRevenueCost.add(accountDTO.getId());
            }
            if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_BALANCE_SHEET)) {
                accountsBalanceSheet.add(accountDTO.getId());
            }
            if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_EXPENSE_ITEM)) {
                accountsExpense.add(accountDTO.getId());
            }
        }
        List<CoElement> savedCoElements = new ArrayList<>();
        List<CoElementDetail> savedCoElementDetails = new ArrayList<>();

        for (GlTransDetailsDTO item : request.getItems()) {
            CoElement coElement;
            List<CoElementDetail> savedCoElementDetailList = new ArrayList<>();
            item.setGlTransHeaderId(glTransHeader.getId());
            GlTransDetails glTransDetails = createTransDetailImport(cid, uid, request.getPostingType(), item, glTransHeader);
            item.setId(glTransDetails.getId());
            listDetails.add(glTransDetails);
            if (hasSegment(item)) {
                //create coElement
                item.setId(glTransDetails.getId());
                coElement = createCoElementImport(cid, uid, item, accountsRevenueCost, accountsExpense, savedCoElementDetailList);
                savedCoElements.add(coElement);
                savedCoElementDetails.addAll(savedCoElementDetailList);
            }
        }
        mapResult.setGlTransHeader(glTransHeader);
        mapResult.setGlTransDetails(listDetails);
        mapResult.setSavedCoElements(savedCoElements);
        mapResult.setSavedCoElementDetails(savedCoElementDetails);
        return mapResult;
    }


    @Transactional
    public GlTransHeaderDTO createGeneralLedgerWithoutValidByFA(Long cid, String uid, CreateGlTransHeader request) {
        Long salePersonId = null;
        if (!uid.equals("system")) {
            ExtendSalePersonDTO salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);
            salePersonId = salePersonDTO.getId();
        } else {
            salePersonId = 1L;
        }
        //create transaction header
//        ExtendSalePersonDTO salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);

        GlTransHeader glTransHeader = GlTransHeader.of(cid, uid, request);

        if (request.getTransactionStage() == null) {
            request.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        }
        glTransHeader.setCompanyId(cid);
        glTransHeader.setCreateBy(uid);
        glTransHeader.setUpdateBy(uid);
        glTransHeader.setSalePersonId(salePersonId);
        glTransHeader.setStatus(Constants.ENTITY_ACTIVE);
        glTransHeader.setType("GL");
        syncFiscalYearId(cid, uid, glTransHeader);
        glTransHeader = repo.save(glTransHeader);
        //funcID
        // off_balance tự self-reference funcId = chính id header, giống gl (không có module/chứng từ
        // gốc nào khác để tham chiếu).
        if (glTransHeader.getFuncType().equals(Constants.FUNC_TYPE.gl.v())
                || glTransHeader.getFuncType().equals(Constants.FUNC_TYPE.off_balance.v())) {
            glTransHeader.setFuncId(glTransHeader.getId());
        }

        //create invoiceFormatLog
        if (request.getDocumentNumber() == null || request.getDocumentNumber().isEmpty()) {
            var invoiceFormatLog = createInvoiceFormatService.create(cid, uid, glTransHeader.getId(), request.getInvoiceFormatId());
            glTransHeader.setDocumentNumber(invoiceFormatLog.getNumberRange());
            glTransHeader = repo.save(glTransHeader);
        }

//        DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, request.getDocumentTypeId());
//        // create printFormatLog
//        if (documentTypeDTO.getPrintFormatId() != null && request.getPrintFormatNumber() == null) {
//            PrintFormatLogDTO printFormatLogDTO = new PrintFormatLogDTO();
//            printFormatLogDTO.setHeaderTransId(glTransHeader.getId());
//            printFormatLogDTO.setPrintFormatId(documentTypeDTO.getPrintFormatId());
//            printFormatLogDTO.setPostingDate(request.getPostingDate());
//
//            var printFormatLog = erpMdModuleService.createPrintFormatLog(cid, uid, printFormatLogDTO);
//            glTransHeader.setPrintFormatNumber(printFormatLog.getFormat());
//        }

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

        for (ErpAccountDTO accountDTO : listAccountByType) {
            if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_REVENUE_COST)) {
                accountsRevenueCost.add(accountDTO.getId());
            }
            if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_BALANCE_SHEET)) {
                accountsBalanceSheet.add(accountDTO.getId());
            }
            if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_EXPENSE_ITEM)) {
                accountsExpense.add(accountDTO.getId());
            }
        }
        List<GlTransDetails> listDetails = new ArrayList<>();
        for (GlTransDetailsDTO item : request.getItems()) {
            item.setGlTransHeaderId(glTransHeader.getId());
            GlTransDetails glTransDetails = createTransDetail(cid, uid, request.getPostingType(), item, glTransHeader);

            if (hasSegment(item)) {
                //create coElement
                item.setId(glTransDetails.getId());
                createCoElement(cid, uid, item, accountsRevenueCost, accountsExpense);
            }
            listDetails.add(glTransDetails);
        }

        //Auto doi ung
        if (!listDetails.isEmpty() && glTransHeader.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v()) && glTransHeader.getId() != null) {
            if (isOffBalanceTransaction(glTransHeader)) {
                // Bút toán ngoại bảng: 1..N dòng, không có vế đối ứng thật —
                // checkAndCreateOffsettingDocument đã handle case này (mỗi dòng lưu thẳng 1 offsetting_account_item
                // riêng), không dùng autoOffsettingDocument (luôn cố ghép cặp Nợ/Có theo số dòng, sai với ngoại bảng).
                try {
                    offsettingAccountService.checkAndCreateOffsettingDocument(cid, uid, List.of(glTransHeader.getId()));
                } catch (Exception e) {
                    log.error("Error auto offsetting document for glTransHeaderId: {} , error: {}", glTransHeader.getId(), e.getMessage());
                }
            } else if (listDetails.stream().filter(o -> o.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)).toList().size() == 1 || listDetails.stream().filter(o -> o.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)).toList().size() == 1) {
                offsettingAccountService.autoOffsettingDocument(cid, uid, Collections.singletonList(glTransHeader.getId()));
            } else {
                //check và tạo bút toán đối ứng
                try {
                    offsettingAccountService.checkAndCreateOffsettingDocument(cid, uid, List.of(glTransHeader.getId()));
                } catch (Exception e) {
                    log.error("Error auto offsetting document for glTransHeaderId: {} , error: {}", glTransHeader.getId(), e.getMessage());
                }
            }
        }

        return glTransHeader.toDTO();
    }

    @Transactional
    public GlTransHeaderDTO createGLForImport(Long cid, String uid, CreateGlTransHeader request,
                                              SalePersonDTO salePersonDTO,
                                              Set<Long> accountsRevenueCost,
                                              Set<Long> accountsExpense) {

        GlTransHeader glTransHeader = GlTransHeader.of(cid, uid, request);

        if (request.getTransactionStage() == null) {
            request.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        }
        glTransHeader.setCompanyId(cid);
        glTransHeader.setCreateBy(uid);
        glTransHeader.setUpdateBy(uid);
        glTransHeader.setSalePersonId(salePersonDTO.getId());
        glTransHeader.setStatus(Constants.ENTITY_ACTIVE);
        syncFiscalYearId(cid, uid, glTransHeader);
        glTransHeader = repo.save(glTransHeader);
        //funcID
        // off_balance tự self-reference funcId = chính id header, giống gl (không có module/chứng từ
        // gốc nào khác để tham chiếu).
        if (glTransHeader.getFuncType().equals(Constants.FUNC_TYPE.gl.v())
                || glTransHeader.getFuncType().equals(Constants.FUNC_TYPE.off_balance.v())) {
            glTransHeader.setFuncId(glTransHeader.getId());
        }
        //create invoiceFormatLog
        if (request.getDocumentNumber() == null || request.getDocumentNumber().isEmpty()) {
//            var invoiceFormatLog = createInvoiceFormatService.create(cid, uid, glTransHeader.getId(), request.getInvoiceFormatId());
//            glTransHeader.setDocumentNumber(invoiceFormatLog.getNumberRange());
            String documentNumber = generateCode(cid, uid, glTransHeader.getPostingDate());
            glTransHeader.setDocumentNumber(documentNumber);
            glTransHeader = repo.save(glTransHeader);
        }
        for (GlTransDetailsDTO item : request.getItems()) {
            item.setGlTransHeaderId(glTransHeader.getId());
            GlTransDetails glTransDetails = createTransDetail(cid, uid, request.getPostingType(), item, glTransHeader);
            if (hasSegment(item)) {
                //create coElement
                item.setId(glTransDetails.getId());
                createCoElement(cid, uid, item, new ArrayList<>(accountsRevenueCost), new ArrayList<>(accountsExpense));
            }
        }
        return glTransHeader.toDTO();
    }

    private boolean hasSegment(GlTransDetailsDTO item) {
//        return hasValue(item.getSegment01()) || hasValue(item.getSegment02()) || hasValue(item.getSegment03())
//                || hasValue(item.getSegment04()) || hasValue(item.getSegment05()) || hasValue(item.getSegment06())
//                || hasValue(item.getSegment07()) || hasValue(item.getSegment08()) || hasValue(item.getSegment09())
//                || hasValue(item.getSegment10());
        return item.getSegments() != null && !item.getSegments().isEmpty();
    }

    private boolean hasValue(Long segment) {
        return segment != null && segment != 0;
    }

    private GlTransDetails createTransDetail(Long cid, String uid, Integer postingType,
                                             GlTransDetailsDTO item, GlTransHeader glTransHeader) {
        GlTransDetails glTransDetails = GlTransDetails.of(cid, uid, item);

        if ((postingType == null || postingType.equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) && isGlOrigin(glTransHeader.getModuleId())) {
            if (glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                if (glTransDetails.getLocalAmount() != null && glTransDetails.getLocalAmount().compareTo(BigDecimal.ZERO) > 0) {
                    glTransDetails.setLocalAmount(glTransDetails.getLocalAmount().negate());
                }
                if (glTransDetails.getTransactionAmount() != null && glTransDetails.getTransactionAmount().compareTo(BigDecimal.ZERO) > 0) {
                    glTransDetails.setTransactionAmount(glTransDetails.getTransactionAmount().negate());
                }
            } else if (glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                if (glTransDetails.getLocalAmount() != null && glTransDetails.getLocalAmount().compareTo(BigDecimal.ZERO) < 0) {
                    glTransDetails.setLocalAmount(glTransDetails.getLocalAmount().negate());
                }
                if (glTransDetails.getTransactionAmount() != null && glTransDetails.getTransactionAmount().compareTo(BigDecimal.ZERO) < 0) {
                    glTransDetails.setTransactionAmount(glTransDetails.getTransactionAmount().negate());
                }
            }
        } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.invert.v()) && isGlOrigin(glTransHeader.getModuleId())) { //ghi dao
            //RecordType 1 -> 2 || RecordType 2 -> 1
            if (glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                glTransDetails.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                glTransDetails.setLocalAmount(glTransDetails.getLocalAmount().negate());
                glTransDetails.setTransactionAmount(glTransDetails.getTransactionAmount().negate());
            } else if (glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                glTransDetails.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
            }

        } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am
            //RecordType 1 -> - || RecordType 2 -> +
            if (glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                if (glTransDetails.getLocalAmount() != null && glTransDetails.getLocalAmount().compareTo(BigDecimal.ZERO) > 0)
                    glTransDetails.setLocalAmount(glTransDetails.getLocalAmount().negate());
                if (glTransDetails.getTransactionAmount() != null && glTransDetails.getTransactionAmount().compareTo(BigDecimal.ZERO) > 0)
                    glTransDetails.setTransactionAmount(glTransDetails.getTransactionAmount().negate());
            }

        }

        glTransDetails.setId(null);
        glTransDetails.setCompanyId(cid);
        glTransDetails.setCreateBy(uid);
        glTransDetails.setUpdateBy(uid);
        glTransDetails.setStatus(Constants.ENTITY_ACTIVE);
        glTransDetails = glTransDetailsRepo.save(glTransDetails);

        //create account history
        if (glTransHeader.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            AccountHistoryDTO accHistoryDTO = new AccountHistoryDTO();
            accHistoryDTO.setAccountId(glTransDetails.getAccountId());
            accHistoryDTO.setPeriodId(glTransHeader.getPeriodId());
            if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                accHistoryDTO.setDebitAmount(glTransDetails.getLocalAmount());
                accHistoryDTO.setCreditAmount(BigDecimal.ZERO);
            }
            if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                accHistoryDTO.setCreditAmount(glTransDetails.getLocalAmount());
                accHistoryDTO.setDebitAmount(BigDecimal.ZERO);
            }
            accountHistoryService.create(cid, uid, accHistoryDTO);
        }

        if (isGlOrigin(glTransHeader.getModuleId()) && glTransDetails.getReferenceItemId() == null) {
            glTransDetails.setReferenceItemId(glTransDetails.getId());
        } else {
            if (item.getReferenceItemId() == null) {
                throw new BusinessException(Constants.ValidationCode.edit_from_id_is_null);
            } else {
                glTransDetails.setReferenceItemId(item.getReferenceItemId());
            }
        }
        return glTransDetails;
    }

    private GlTransDetails createTransDetailImport(Long cid, String uid, Integer postingType,
                                                   GlTransDetailsDTO item, GlTransHeader glTransHeader) {
        GlTransDetails glTransDetails = GlTransDetails.of(cid, uid, item);

        if ((postingType == null || postingType.equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) && isGlOrigin(glTransHeader.getModuleId())) {
            if (glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                if (glTransDetails.getLocalAmount() != null && glTransDetails.getLocalAmount().compareTo(BigDecimal.ZERO) > 0) {
                    glTransDetails.setLocalAmount(glTransDetails.getLocalAmount().negate());
                }
                if (glTransDetails.getTransactionAmount() != null && glTransDetails.getTransactionAmount().compareTo(BigDecimal.ZERO) > 0) {
                    glTransDetails.setTransactionAmount(glTransDetails.getTransactionAmount().negate());
                }
            } else if (glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                if (glTransDetails.getLocalAmount() != null && glTransDetails.getLocalAmount().compareTo(BigDecimal.ZERO) < 0) {
                    glTransDetails.setLocalAmount(glTransDetails.getLocalAmount().negate());
                }
                if (glTransDetails.getTransactionAmount() != null && glTransDetails.getTransactionAmount().compareTo(BigDecimal.ZERO) < 0) {
                    glTransDetails.setTransactionAmount(glTransDetails.getTransactionAmount().negate());
                }
            }
        } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.invert.v()) && isGlOrigin(glTransHeader.getModuleId())) { //ghi dao
            //RecordType 1 -> 2 || RecordType 2 -> 1
            if (glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                glTransDetails.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                glTransDetails.setLocalAmount(glTransDetails.getLocalAmount().negate());
                glTransDetails.setTransactionAmount(glTransDetails.getTransactionAmount().negate());
            } else if (glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                glTransDetails.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
            }

        } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am
            //RecordType 1 -> - || RecordType 2 -> +
            if (glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                if (glTransDetails.getLocalAmount() != null && glTransDetails.getLocalAmount().compareTo(BigDecimal.ZERO) > 0)
                    glTransDetails.setLocalAmount(glTransDetails.getLocalAmount().negate());
                if (glTransDetails.getTransactionAmount() != null && glTransDetails.getTransactionAmount().compareTo(BigDecimal.ZERO) > 0)
                    glTransDetails.setTransactionAmount(glTransDetails.getTransactionAmount().negate());
            }

        }

        glTransDetails.setId(SnowflakeId.getInstance().nextId());
        glTransDetails.setCompanyId(cid);
        glTransDetails.setCreateBy(uid);
        glTransDetails.setUpdateBy(uid);
        glTransDetails.setStatus(Constants.ENTITY_ACTIVE);
        if (isGlOrigin(glTransHeader.getModuleId())) {
            glTransDetails.setReferenceItemId(glTransDetails.getId());
        } else {
            if (item.getReferenceItemId() == null) {
                throw new BusinessException(Constants.ValidationCode.edit_from_id_is_null);
            } else {
                glTransDetails.setReferenceItemId(item.getReferenceItemId());
            }
        }
        return glTransDetails;
    }

    private void createCoElement(Long cid, String uid, GlTransDetailsDTO item, List<Long> accountsRevenueCost, List<Long> accountsExpense) {
        CoElementDTO coElementDTO = CoElement.toDTOFromTransDetailsDTO(cid, uid, item);
        CoElement coElement = CoElement.of(cid, uid, coElementDTO);

        coElement.setCompanyId(cid);
        coElement.setCreateBy(uid);
        coElement.setUpdateBy(uid);
        coElement.setStatus(Constants.ENTITY_ACTIVE);

        // Không lọc theo loại tài khoản: FE gửi segment nào thì lưu CoElement cho dòng đó.
        coElement.setTransactionItemId(item.getId());
        coElement = coElementRepo.save(coElement);
        List<GlTransDetailsSegmentDTO> segments = item.getSegments();
        if (segments != null && !segments.isEmpty()) {
            for (GlTransDetailsSegmentDTO segment : segments) {
                createCoElementDetail(cid, uid, segment, coElement);
            }
        }
    }

    private CoElement createCoElementImport(Long cid, String uid, GlTransDetailsDTO item, List<Long> accountsRevenueCost, List<Long> accountsExpense
            , List<CoElementDetail> savedCoElementDetails) {
        CoElementDTO coElementDTO = CoElement.toDTOFromTransDetailsDTO(cid, uid, item);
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

    public void createCoElementDetail(Long cid, String uid, GlTransDetailsSegmentDTO segment, CoElement coElement) {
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
        coElementDetailRepo.save(coElementDetail);
    }

    /**
     * Tìm dòng GL được sinh ra từ 1 dòng AP/AR lúc duyệt. Khi sinh GL, referenceItemId của dòng GL = referenceItemId
     * của dòng nguồn (nếu có, VD dòng sinh từ PO/SO/hoá đơn/treasury) hoặc id dòng nguồn, nên phải tìm theo đúng khoá đó.
     * glDetails: các dòng GL của chứng từ GL cùng số chứng từ + kỳ; nhiều dòng trùng khoá thì khớp thêm tài khoản + Nợ/Có,
     * usedGlDetailIds để 2 dòng nguồn trùng khoá không cùng trỏ vào 1 dòng GL.
     */
    public GlTransDetails findGlDetailBySourceItem(Long cid, List<GlTransDetails> glDetails, Set<Long> usedGlDetailIds,
                                                   Long sourceItemId, Long sourceReferenceItemId,
                                                   Long accountId, Integer recordType) {
        if (sourceItemId == null) {
            return null;
        }
        List<GlTransDetails> candidates = glDetails == null ? List.of() : glDetails.stream()
                .filter(d -> !usedGlDetailIds.contains(d.getId()))
                .toList();

        Long key = sourceReferenceItemId != null ? sourceReferenceItemId : sourceItemId;
        List<GlTransDetails> matches = candidates.stream()
                .filter(d -> Objects.equals(d.getReferenceItemId(), key))
                .toList();
        if (matches.isEmpty() && sourceReferenceItemId != null) {
            // dữ liệu cũ: GL lưu referenceItemId = id dòng nguồn
            matches = candidates.stream()
                    .filter(d -> Objects.equals(d.getReferenceItemId(), sourceItemId))
                    .toList();
        }
        if (matches.size() > 1) {
            List<GlTransDetails> narrowed = matches.stream()
                    .filter(d -> Objects.equals(d.getAccountId(), accountId) && Objects.equals(d.getRecordType(), recordType))
                    .toList();
            if (!narrowed.isEmpty()) {
                matches = narrowed;
            }
        }

        GlTransDetails result = matches.isEmpty() ? null : matches.getFirst();
        if (result == null) {
            // GL nằm ở chứng từ khác (không cùng số chứng từ + kỳ): chỉ nhận khi tra theo id dòng nguồn ra đúng 1 dòng
            List<GlTransDetails> byItemId = glTransDetailsRepo.findAllByCompanyIdAndReferenceItemIdAndStatus(
                    cid, sourceItemId, Constants.ENTITY_ACTIVE);
            if (byItemId.size() == 1 && !usedGlDetailIds.contains(byItemId.getFirst().getId())) {
                result = byItemId.getFirst();
            }
        }
        if (result != null) {
            usedGlDetailIds.add(result.getId());
        }
        return result;
    }

    /**
     * Sync segment (CoElement/CoElementDetail) từ 1 item nguồn (AR/AP) sang bản ghi GL đã được sinh ra
     * (transactionItemId = glTransDetailsId). Dùng khi update chứng từ AR/AP đang ở trạng thái waiting/approved,
     * nên GL đã tồn tại và có 1 CoElement riêng gắn với glTransDetailsId (không dùng chung với CoElement của item nguồn).
     */
    public void syncCoElementSegmentToGl(Long cid, String uid, Long glTransDetailsId, Long glTransHeaderId,
                                         CoElementDTO coElementDTO, List<GlTransDetailsSegmentDTO> segments) {
        if (glTransDetailsId == null || segments == null) {
            // segments == null nghĩa là request update không đụng tới field segment -> giữ nguyên, không xoá dữ liệu cũ
            return;
        }

        boolean hasAnySegment = !segments.isEmpty();

        CoElement coElement = coElementRepo.findByCompanyIdAndTransactionItemId(cid, glTransDetailsId).orElse(new CoElement());

        if (coElement.isNew() && !hasAnySegment) {
            return;
        }

        if (coElement.isNew()) {
            coElement = CoElement.of(cid, uid, coElementDTO);
            coElement.setCreateBy(uid);
        } else {
            MapperUtils.copy(coElementDTO, coElement, "createBy", "createDate", "version", "status", "companyId", "id", "transactionItemId", "transactionHeaderId");
        }
        coElement.setCompanyId(cid);
        coElement.setUpdateBy(uid);
        coElement.setStatus(Constants.ENTITY_ACTIVE);
        coElement.setTransactionItemId(glTransDetailsId);
        coElement.setTransactionHeaderId(glTransHeaderId);
        coElement = coElementRepo.save(coElement);

        List<CoElementDetail> oldDetails = coElementDetailRepo
                .findByCompanyIdAndCoElementIdAndTypeAndStatus(cid, coElement.getId(), ConstantsAccounting.CO_ELEMENT_TYPE.CO_ELEMENT.v(), Constants.ENTITY_ACTIVE)
                .orElseGet(ArrayList::new);

        if (!oldDetails.isEmpty()) {
            for (CoElementDetail oldDetail : oldDetails) {
                oldDetail.setStatus(Constants.ENTITY_INACTIVE);
                oldDetail.setUpdateBy(uid);
            }
            coElementDetailRepo.saveAll(oldDetails);
        }

        if (hasAnySegment) {
            for (GlTransDetailsSegmentDTO segment : segments) {
                createCoElementDetail(cid, uid, segment, coElement);
            }
        }
    }


    /**
     * Xác định 1 chứng từ có phải bút toán ngoại bảng hay không. Nguồn xác định DUY NHẤT:
     * GlTransHeader.funcType = off_balance (client/FE tự gửi thẳng khi tạo/sửa chứng từ, xem
     * Constants.FUNC_TYPE) — KHÔNG suy theo số dòng/số vế Nợ-Có hay account.nonReport, để không phụ
     * thuộc I/O tra account và tránh nhầm với voucher N-N thường tình cờ trùng số dòng.
     * Dùng ở các điểm duyệt chứng từ để chọn checkAndCreateOffsettingDocument (xử lý đúng từng dòng
     * độc lập, không cần vế đối ứng) thay vì autoOffsettingDocument (luôn cố ghép cặp Nợ/Có).
     */
    private boolean isOffBalanceTransaction(GlTransHeader glTransHeader) {
        return glTransHeader != null && Constants.FUNC_TYPE.off_balance.v().equals(glTransHeader.getFuncType());
    }

    public void validateCreateGlTransRequest(Long cid, String uid, CreateGlTransHeader request) {
        if (Objects.isNull(request.getTransactionTypeId())) {
            throw new BusinessException(Constants.ValidationCode.transaction_type_id_is_null);
        }
        if (Objects.isNull(request.getCurrencyId())) {
            throw new BusinessException(Constants.ValidationCode.currency_id_is_null);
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
        //funcTypeId
        if (Objects.isNull(request.getFuncType())) {
            throw new BusinessException(Constants.ValidationCode.func_type_id_is_null);
        }
        // Bút toán ngoại bảng: FE tự gửi funcType = off_balance thẳng lên (không qua field riêng nào
        // khác) — funcType này tự self-reference funcId = transHeaderId giống gl (xem
        // createGeneralLedgerWithoutValid và các anh em), nên loại trừ khỏi check funcId bắt buộc dưới.
        boolean isOffBalanceEntry = Constants.FUNC_TYPE.off_balance.v().equals(request.getFuncType());
        if (!isOffBalanceEntry && !request.getFuncType().equals(Constants.FUNC_TYPE.gl.v()) && Objects.isNull(request.getFuncId())) {
            throw new BusinessException(Constants.ValidationCode.func_id_is_not_null);
        }
        //moduleId
        if (Objects.isNull(request.getModuleId())) {
            throw new BusinessException(Constants.ValidationCode.module_id_is_null);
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
        //DocumentNumberRoot
        if (Objects.nonNull(request.getDocumentNumberRoot())) {
            if (Objects.isNull(request.getEditFromId())) {
                throw new BusinessException(Constants.ValidationCode.edit_from_id_is_null);
            }
        }
        if (request.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            if (Objects.isNull(request.getFiscalYearId())) {
                throw new BusinessException(Constants.ValidationCode.fiscal_year_is_null);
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
        erpMdModuleService.validateLeafAccounts(cid, uid, listAccountIds);
        List<ErpAccountDTO> accountIds = erpMdModuleService.listAccountByIds(cid, uid, listAccountIds);

        var exchangeRateIds = new HashSet<Long>();
        exchangeRateIds.add(request.getExchangeRateId());


        for (var accountId : accountIds) {
            if (accountId.getReconAccountType() != null && request.getFuncType() == 0) {
                throw new BusinessException(Constants.ValidationCode.recon_account_is_not_posting);
            }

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

        // Bút toán ngoại bảng: cho phép 1..N dòng chi tiết, mỗi dòng chỉ 1 vế Nợ HOẶC Có (luôn đúng
        // vì GlTransDetails chỉ có 1 recordType/dòng — không cần check riêng), không có vế đối ứng
        // thật, bỏ qua check tổng Nợ = tổng Có (xem dưới). Nguồn xác định DUY NHẤT: funcType (đọc ở
        // trên) — KHÔNG check account.nonReport.
        if (isOffBalanceEntry && request.getItems().isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.off_balance_entry_must_have_at_least_one_detail);
        }

        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        for (GlTransDetailsDTO glItem : request.getItems()) {
            if (Objects.isNull(glItem.getReferenceItemId())) {
                if (request.getModuleId() != Constants.MODULE_ID.GL.v()) {
                    throw new BusinessException(Constants.ValidationCode.reference_item_id_is_null);
                }
            }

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
        }
        if (!isOffBalanceEntry && debit.abs().subtract(credit.abs()).compareTo(BigDecimal.ZERO) != 0) {
            throw new BusinessException(Constants.ValidationCode.debit_and_credit_not_equal);
        }
    }

    private void validateCreateGlTransRequestV2(Long cid, String uid, GLtransHeaderShareDto request) {
        if (Objects.isNull(request.getTransactionTypeId())) {
            throw new BusinessException(Constants.ValidationCode.transaction_type_id_is_null);
        }
        if (Objects.isNull(request.getCurrencyId())) {
            throw new BusinessException(Constants.ValidationCode.currency_id_is_null);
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
        //funcTypeId
        if (Objects.isNull(request.getFuncType())) {
            throw new BusinessException(Constants.ValidationCode.func_type_id_is_null);
        } else {
            if (!request.getFuncType().equals(Constants.FUNC_TYPE.gl.v()) && Objects.isNull(request.getFuncId())) {
                throw new BusinessException(Constants.ValidationCode.func_id_is_not_null);
            }
        }
        //moduleId
        if (Objects.isNull(request.getModuleId())) {
            throw new BusinessException(Constants.ValidationCode.module_id_is_null);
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
        if (request.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            if (Objects.isNull(request.getFiscalYearId())) {
                throw new BusinessException(Constants.ValidationCode.fiscal_year_is_null);
            }
        }

        if (request.getDetails() != null && !request.getDetails().isEmpty()) {
            Set<Long> listAccountIds = request.getDetails().stream()
                    .map(GLTransDetailShareDto::getAccountId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            erpMdModuleService.validateLeafAccounts(cid, uid, listAccountIds);
        }
    }


    public List<GlTransHeaderDTO> createMulti(Long cid, String uid, List<CreateGlTransHeader> requestDTOs) {
        var result = new ArrayList<GlTransHeaderDTO>();

        for (CreateGlTransHeader request : requestDTOs) {

            var transactionHeader = create(cid, uid != null ? uid : request.getCreateBy(), request);

            result.add(transactionHeader);
        }

        return result;
    }

    public ImportModelResponse<CreateGlTransHeader> validateImport(Long cid, String uid, List<CreateGlTransHeader> requests) {
        return treasuryImportService.validateImportGL(cid, uid, requests);
    }

    public List<CreateGlTransHeader> importGl(Long cid, String uid, List<CreateGlTransHeader> requests) {
        ImportModelResponse<CreateGlTransHeader> result = validateImport(cid, uid, requests);
        if (result.getListInvalid() != null && !result.getListInvalid().isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.data_invalid);
        }
        List<GlTransHeaderDTO> results = new ArrayList<>();
        List<GlTransHeader> savedHeaders = new ArrayList<>();
        List<GlTransDetails> savedDetails = new ArrayList<>();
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
                .map(CreateGlTransHeader::getPeriodId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, Long> periodFiscalYearMap = periodIds.isEmpty() ? Collections.emptyMap()
                : erpMdModuleService.listPeriodByIds(cid, uid, periodIds).stream()
                .filter(p -> p.getId() != null && p.getFiscalYearId() != null)
                .collect(Collectors.toMap(PeriodDTO::getId, PeriodDTO::getFiscalYearId, (a, b) -> a));
        for (CreateGlTransHeader request : requests) {
            request.setSalePersonId(salePersonId);
            GlTransImport glByImport = createGLByImport(cid, uid, request, false, periodFiscalYearMap);
            GlTransHeader glTransHeader = glByImport.getGlTransHeader();
            if (glTransHeader != null) {
                savedHeaders.add(glTransHeader);
            }
            List<GlTransDetails> glTransDetails = glByImport.getGlTransDetails();
            if (glTransDetails != null && !glTransDetails.isEmpty()) {
                savedDetails.addAll(glTransDetails);
            }
            List<CoElement> coElements = glByImport.getSavedCoElements();
            if (coElements != null && !coElements.isEmpty()) {
                savedCoElements.addAll(coElements);
            }
            List<CoElementDetail> coElementDetails = glByImport.getSavedCoElementDetails();
            if (coElementDetails != null && !coElementDetails.isEmpty()) {
                savedCoElementDetails.addAll(coElementDetails);
            }
        }
        List<GlTransHeader> glTransHeaders = runningImportRepo.insertOrUpdateGlTrans(cid, uid, savedHeaders);
        List<GlTransDetails> glTransDetails = runningImportRepo.insertOrUpdateGlTransDetails(cid, uid, savedDetails);
        List<CoElement> coElements = runningImportRepo.insertOrUpdateCoElement(cid, uid, savedCoElements);
        List<CoElementDetail> coElementDetails = runningImportRepo.insertOrUpdateCoElementDetail(cid, uid, savedCoElementDetails);
        return requests;
    }

    @Transactional
    public GlTransHeaderDTO editFrom(Long cid, String uid, CreateGlTransHeader request) {

        var transactionHeader = repo.findByCompanyIdAndId(cid, request.getEditFromId()).orElse(new GlTransHeader());
        validEditFromTransHeader(cid, uid, request, transactionHeader);
        if (transactionHeader.getEditFromId() != null) {
            throw new BusinessException(Constants.ValidationCode.cant_edit_from_this_transaction);
        }

        var result = create(cid, uid, request);

        return result;
    }

    private void validEditFromTransHeader(Long cid, String uid, CreateGlTransHeader request,
                                          GlTransHeader transactionHeader) {
        BigDecimal localAmountEdit = BigDecimal.ZERO;
        for (GlTransDetailsDTO item : request.getItems()) {
            if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                localAmountEdit = localAmountEdit.add(item.getLocalAmount());
            }
        }
        List<GlTransDetails> glTransDetails = glTransDetailsRepo.findAllByCompanyIdAndGlTransHeaderIdAndStatusOrderByDescriptionAscRecordTypeAsc(cid, transactionHeader.getId(), Constants.ENTITY_ACTIVE);
        BigDecimal localAmount = BigDecimal.ZERO;
        for (GlTransDetails item : glTransDetails) {
            if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                localAmount = localAmount.add(item.getLocalAmount());
            }
        }
        if (localAmountEdit.compareTo(localAmount) != 0) {
            throw new BusinessException(Constants.ValidationCode.local_amount_edit_not_equal_local_amount);
        }
        if (!request.getCurrencyId().equals(transactionHeader.getCurrencyId())) {
            throw new BusinessException(Constants.ValidationCode.from_currency_id_not_equal_from_currency_id);
        }
    }

    public List<GlTransHeaderDTO> massChangeStage(Long cid, String uid, List<ApproveTransactionRequest> items) throws ParseException {
        var result = new ArrayList<GlTransHeaderDTO>();

        for (ApproveTransactionRequest item : items) {
            var transactionHeader = changeStage(cid, uid, item);
            result.add(transactionHeader);
        }

        return result;
    }


    public GlTransHeaderDTO changeStage(Long cid, String uid, ApproveTransactionRequest request) throws ParseException {
        if (!uid.equals("system")) {
            try {
                erpMdModuleService.getSalePersonByUid(cid, uid);
            } catch (Exception e) {
                throw new BusinessException(Constants.ValidationCode.sale_person_user_id_not_existed);
            }
        }

//        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);

        var transactionHeader = repo.findByCompanyIdAndId(cid, request.getTransactionHeaderId()).orElse(new GlTransHeader());

        if (!request.getTransactionHeaderStage().equals(transactionHeader.getTransactionStage())) {

            if (request.getTransactionHeaderStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
                if (transactionHeader.getCancelStatus() != null && transactionHeader.getCancelStatus().equals(CANCEL)) {
                    var th = repo.findByCompanyIdAndId(cid, transactionHeader.getCancelFromId()).orElse(null);
                    if (th != null) {
                        th.setCancelStatus(CANCELED);
                        th.setUpdateBy(uid);
                        //update cancelto
                        th.setCancelFromId(transactionHeader.getId());
                        repo.save(th);
                        treasuryPaymentService.markCanceled(cid, uid, Constants.CLASS_NAME.GL.v(), th.getId(), transactionHeader.getId());
                        if (th.getFuncType().equals(Constants.FUNC_TYPE.carry_forward.v())) {
                            CarryForward carry = carryForwardRepo.findByCompanyIdAndIdAndStatus(cid, th.getFuncId(), Constants.ENTITY_ACTIVE).orElse(null);
                            if (carry != null) {
                                carry.setStatus(Constants.ENTITY_INACTIVE);
                                carry.setUpdateBy(uid);
                                carryForwardRepo.save(carry);
                            }
                        }

                        // Rollback realtime OffsettingAccountHistory: chứng từ gốc (th) vừa chuyển
                        // sang Bị hủy (CANCELED) khi chứng từ hủy (transactionHeader) được duyệt.
                        offsettingHistoryJobService.rollbackHistoryForTransHeader(cid, uid, th.getId());
                    } else {
                        throw new BusinessException(Constants.ValidationCode.cancelled_record_not_found);
                    }
                }

                transactionHeader.setApprovedBy(uid);
                transactionHeader.setApprovedDate(Instant.now());

                transactionHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());

                var period = erpMdModuleService.getPeriod(cid, uid, transactionHeader.getPeriodId());
                transactionHeader.setFiscalYearId(period.getFiscalYearId());
                //update AccountHistory

                var listTransactionItem = glTransDetailsRepo.findAllByCompanyIdAndGlTransHeaderIdAndStatusOrderByDescriptionAscRecordTypeAsc(cid, request.getTransactionHeaderId(), Constants.ENTITY_ACTIVE);

                //Auto doi ung
                if (isOffBalanceTransaction(transactionHeader)) {
                    // Bút toán ngoại bảng: 1..N dòng, không có vế đối ứng thật —
                    // checkAndCreateOffsettingDocument đã handle case này (mỗi dòng lưu thẳng 1 offsetting_account_item
                    // riêng), không dùng autoOffsettingDocument (luôn cố ghép cặp Nợ/Có theo số dòng, sai với ngoại bảng).
                    try {
                        offsettingAccountService.checkAndCreateOffsettingDocument(cid, uid, List.of(transactionHeader.getId()));
                    } catch (Exception e) {
                        log.error("Error auto offsetting document for glTransHeaderId: {} , error: {}", transactionHeader.getId(), e.getMessage());
                    }
                } else if (listTransactionItem.stream().filter(o -> o.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)).collect(Collectors.toList()).size() == 1 || listTransactionItem.stream().filter(o -> o.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)).collect(Collectors.toList()).size() == 1) {
                    offsettingAccountService.autoOffsettingDocument(cid, uid, Arrays.asList(transactionHeader.getId()));
                } else {
                    //check và tạo bút toán đối ứng
                    try {
                        offsettingAccountService.checkAndCreateOffsettingDocument(cid, uid, List.of(transactionHeader.getId()));
                    } catch (Exception e) {
                        log.error("Error auto offsetting document for glTransHeaderId: {} , error: {}", transactionHeader.getId(), e.getMessage());
                    }
                }

                for (var item : listTransactionItem) {

                    //Save account history
                    AccountHistoryDTO dto = new AccountHistoryDTO();
                    dto.setAccountId(item.getAccountId());
                    dto.setPeriodId(transactionHeader.getPeriodId());

                    if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                        dto.setDebitAmount(item.getLocalAmount());
                        dto.setCreditAmount(BigDecimal.ZERO);
                    }

                    if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                        dto.setCreditAmount(item.getLocalAmount());
                        dto.setDebitAmount(BigDecimal.ZERO);
                    }

                    accountHistoryService.create(cid, uid, dto);
                }
            } else if (request.getTransactionHeaderStage().equals(Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
                transactionHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.reject.v());
            } else if (request.getTransactionHeaderStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
                transactionHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
                //tích hợp với FM Service để check ngân sách và các điều kiện kiểm soát
                try {
                    if (cid.equals(properties.getCid()) && transactionHeader.getDocumentNumber() != null) {
                        var listTransactionItem = glTransDetailsRepo.findAllByCompanyIdAndGlTransHeaderIdAndStatusOrderByDescriptionAscRecordTypeAsc(cid, request.getTransactionHeaderId(), Constants.ENTITY_ACTIVE);
                        IntegratedTransactionRequest integratedTransactionRequest = toIntegratedTransactionRequestPending(cid, uid, transactionHeader, listTransactionItem, new HashSet<>());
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

            transactionHeader.setUpdateBy(uid);

            var result = repo.save(transactionHeader);

            try {
                if (cid.equals(properties.getCid()) && result.getDocumentNumber() != null) {
                    Integer fmSate = MapStateFM.mapPRState(result.getTransactionStage());
                    if (fmSate != null) {
                        shareTransactionAPI.changeStatusBy(RequestContext.of(cid, uid), SOURCE, "GL_" + result.getDocumentNumber(), fmSate);
                    }
                }
            } catch (Exception e) {
                log.error("Error sysn state: {} to fm {} ", result.getTransactionStage(), e.getMessage());
            }


            return result.toDTO();
        }

        return transactionHeader.toDTO();
    }

    public List<GlTransHeaderDTO> getAll(Long cid, Integer status) {

        var result = new ArrayList<GlTransHeaderDTO>();

        var listTransactionHeader = repo.getAll(cid, status);

        for (var item : listTransactionHeader) {
            result.add(item.toDTO());
        }

        return result;

    }

    public List<GlTransPrepaymentDTO> getTransGLForPrepayment(Long cid, String uid) {
        List<GlTransHeader> listTransactionHeader = repo.getForPrepayment(cid, Constants.TRANSACTION_HEADER_STATUS.approved.v(), Constants.ENTITY_ACTIVE);
        List<GlTransPrepaymentDTO> glTransPrepaymentDTOS = MapperUtils.map(listTransactionHeader, GlTransPrepaymentDTO.class);
        for (GlTransPrepaymentDTO glTransPrepaymentDTO : glTransPrepaymentDTOS) {
            List<GlTransDetails> items = glTransDetailsRepo.findAllByCompanyIdAndGlTransHeaderIdAndStatusOrderByDescriptionAscRecordTypeAsc(cid, glTransPrepaymentDTO.getId(), Constants.ENTITY_ACTIVE);
            glTransPrepaymentDTO.setTotalLocalAmount(items.stream().reduce(BigDecimal.ZERO, (a, b) -> a.add(b.getLocalAmount().abs()), BigDecimal::add));
            glTransPrepaymentDTO.setTotalTransactionAmount(items.stream().reduce(BigDecimal.ZERO, (a, b) -> a.add(b.getTransactionAmount().abs()), BigDecimal::add));
        }
        List<GlTransPrepaymentDTO> validGlTransPrepaymentDTOS = new ArrayList<>(glTransPrepaymentDTOS);

        for (GlTransPrepaymentDTO glTransPrepaymentDTO : glTransPrepaymentDTOS) {
            if (glTransPrepaymentDTO.getEditFromId() != null) {
                GlTransPrepaymentDTO glPrepaymentDTO = validGlTransPrepaymentDTOS.stream()
                        .filter(x -> x.getId().equals(glTransPrepaymentDTO.getEditFromId())).findFirst().orElse(null);
                if (glPrepaymentDTO != null) {
                    glPrepaymentDTO.setTotalLocalAmount(glPrepaymentDTO.getTotalLocalAmount().abs().subtract(glPrepaymentDTO.getTotalLocalAmount().abs()));
                    glPrepaymentDTO.setTotalTransactionAmount(glPrepaymentDTO.getTotalTransactionAmount().abs().subtract(glPrepaymentDTO.getTotalTransactionAmount().abs()));
                    validGlTransPrepaymentDTOS.remove(glTransPrepaymentDTO);
                }
            }
        }
        return validGlTransPrepaymentDTOS;
    }

    public List<GlTransHeader> getByListIds(Set<Long> createdGlIds) {
        return repo.getByListId(createdGlIds);
    }

    public TransHeaderPrintDTO transPrintFormat(Long cid, String uid, Long glTransHeaderId) {
        GlTransHeader glTransHeader = repo.findByCompanyIdAndId(cid, glTransHeaderId)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));

        if (glTransHeader.getFuncId() != null && glTransHeader.getModuleId() != null) {
            TransHeaderPrintDTO response;

            if (glTransHeader.getModuleId().equals(Constants.MODULE_ID.AP.v())) {
                response = transPrintFormatAP(cid, uid, glTransHeader.getFuncId());
            } else if (glTransHeader.getModuleId().equals(Constants.MODULE_ID.AR.v())) {
                response = transPrintFormatAR(cid, uid, glTransHeader.getFuncId());
            } else {
                response = transPrintFormatGL(cid, uid, glTransHeader.getId());
            }

            response.setPrintFormatId(glTransHeader.getPrintFormatId());
            response.setPrintFormat(glTransHeader.getPrintFormatNumber());
            return response;
        } else {
            throw new BusinessException(Constants.ValidationCode.func_id_can_not_null);
        }
    }

    /**
     * @param cid
     * @param uid
     * @param transHeaderId
     * @return
     */
    public TransHeaderPrintDTO transPrintFormatAP(Long cid, String uid, Long transHeaderId) {
        Optional<ApTransHeader> apTransHeaderOptional = apTransHeaderRepo.findByCompanyIdAndId(cid, transHeaderId);
        if (apTransHeaderOptional.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.data_not_found);
        }
        ApTransHeader apTransHeader = apTransHeaderOptional.get();

        List<ApTransDetails> details = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, transHeaderId, Constants.ENTITY_ACTIVE);

        Map<Boolean, List<ApTransDetails>> detailsMap = details.stream()
                .collect(Collectors.partitioningBy(d -> d.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)));

        List<ApTransDetails> detailsDebit = detailsMap.get(true);
        List<ApTransDetails> detailsCredit = detailsMap.get(false);

        BigDecimal sumPaymentBase = detailsCredit.stream()
                .map(ApTransDetails::getBaseAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal sumPaymentLocal = detailsCredit.stream()
                .map(ApTransDetails::getLocalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal sumReceiptBase = detailsDebit.stream()
                .map(ApTransDetails::getBaseAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal sumReceiptLocal = detailsDebit.stream()
                .map(ApTransDetails::getLocalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<Long> accountIds = details.stream().map(ApTransDetails::getAccountId).filter(Objects::nonNull).distinct().collect(Collectors.toList());

        List<ErpAccountDTO> accountDTOS = erpMdModuleService.listAccountByIds(cid, uid, new HashSet<>(accountIds));
        Map<Long, ErpAccountDTO> accountDTOMap = accountDTOS.stream().collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity()));

        TransHeaderPrintDTO transHeaderPrintDTO = new TransHeaderPrintDTO();

        transHeaderPrintDTO.setDocumentNumber(Objects.requireNonNull(apTransHeader.getDocumentNumber()));
        transHeaderPrintDTO.setDocDate(Objects.requireNonNull(apTransHeader.getDocDate()));

        if (!detailsDebit.isEmpty()) {
            List<ErpAccountDTO> accountDTOList = detailsDebit.stream()
                    .filter(d -> d.getAccountId() != null)
                    .map(d -> {
                        ErpAccountDTO accountDTO = accountDTOMap.get(d.getAccountId());
                        return accountDTO;
                    })
                    .collect(Collectors.toList());
            transHeaderPrintDTO.setAccountDebit(accountDTOList);
        }

        if (!detailsCredit.isEmpty()) {
            List<ErpAccountDTO> accountDTOList = detailsCredit.stream()
                    .filter(d -> d.getAccountId() != null)
                    .map(d -> {
                        ErpAccountDTO accountDTO = accountDTOMap.get(d.getAccountId());
                        return accountDTO;
                    })
                    .collect(Collectors.toList());
            transHeaderPrintDTO.setAccountCredit(accountDTOList);
        }

        if (apTransHeader.getVendorId() != null) {
            List<VendorDTO> vendorDTOS = erpMdModuleService.findByVendorIds(cid, uid, Set.of(apTransHeader.getVendorId()));
            transHeaderPrintDTO.setVendorId(apTransHeader.getVendorId());

            if (!vendorDTOS.isEmpty()) {
                VendorDTO vendorDTO = vendorDTOS.get(0);
                transHeaderPrintDTO.setVendorName(vendorDTO.getVendorName());
                transHeaderPrintDTO.setAddress(vendorDTO.getAddress1());
            }
        }

        transHeaderPrintDTO.setDescription(apTransHeader.getDescription());
        transHeaderPrintDTO.setSumPaymentBase(sumPaymentBase);
        transHeaderPrintDTO.setSumPaymentLocal(sumPaymentLocal);
        transHeaderPrintDTO.setSumReceiptBase(sumReceiptBase);
        transHeaderPrintDTO.setSumReceiptLocal(sumReceiptLocal);
        transHeaderPrintDTO.setExchangeRate(apTransHeader.getExchangeRate());
        transHeaderPrintDTO.setCurrencyId(apTransHeader.getFromCurrencyId());
        transHeaderPrintDTO.setPostingDate(apTransHeader.getPostingDate());

        return transHeaderPrintDTO;
    }

    /**
     * @param accountId
     * @param details
     * @return
     */
    private Boolean hasAccountId(Long accountId, List<ApTransDetails> details) {
        List<Long> accountIds = details.stream().map(ApTransDetails::getAccountId).filter(Objects::nonNull).distinct().collect(Collectors.toList());
        Optional<Long> accountIdOptional = accountIds.stream().filter(a -> a.equals(accountId)).findFirst();
        return accountIdOptional.isPresent();
    }

    /**
     * @param cid
     * @param uid
     * @param transHeaderId
     * @return
     */
    public TransHeaderPrintDTO transPrintFormatAR(Long cid, String uid, Long transHeaderId) {
        Optional<ArTransHeader> arTransHeaderOptional = arTransHeaderRepo.findByCompanyIdAndId(cid, transHeaderId);
        if (arTransHeaderOptional.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.data_not_found);
        }
        ArTransHeader arTransHeader = arTransHeaderOptional.get();

        List<ArTransDetails> details = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndStatusOrderByReferenceItemIdAscDescriptionAscRecordTypeAsc(cid, transHeaderId, Constants.ENTITY_ACTIVE);

        Map<Boolean, List<ArTransDetails>> detailsMap = details.stream()
                .collect(Collectors.partitioningBy(d -> d.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)));

        List<ArTransDetails> detailsDebit = detailsMap.get(true);
        List<ArTransDetails> detailsCredit = detailsMap.get(false);

        BigDecimal sumPaymentBase = detailsCredit.stream()
                .map(ArTransDetails::getBaseAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal sumPaymentLocal = detailsCredit.stream()
                .map(ArTransDetails::getLocalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal sumReceiptBase = detailsDebit.stream()
                .map(ArTransDetails::getBaseAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal sumReceiptLocal = detailsDebit.stream()
                .map(ArTransDetails::getLocalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<Long> accountIds = details.stream().map(ArTransDetails::getAccountId).filter(Objects::nonNull).distinct().collect(Collectors.toList());

        List<ErpAccountDTO> accountDTOS = erpMdModuleService.listAccountByIds(cid, uid, new HashSet<>(accountIds));
        Map<Long, ErpAccountDTO> accountDTOMap = accountDTOS.stream().collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity()));

        TransHeaderPrintDTO transHeaderPrintDTO = new TransHeaderPrintDTO();

        transHeaderPrintDTO.setDocumentNumber(Objects.requireNonNull(arTransHeader.getDocumentNumber()));
        transHeaderPrintDTO.setDocDate(Objects.requireNonNull(arTransHeader.getDocDate()));

        if (!detailsDebit.isEmpty()) {
            List<ErpAccountDTO> accountDTOList = detailsDebit.stream()
                    .filter(d -> d.getAccountId() != null)
                    .map(d -> {
                        ErpAccountDTO accountDTO = accountDTOMap.get(d.getAccountId());
                        return accountDTO;
                    })
                    .collect(Collectors.toList());
            transHeaderPrintDTO.setAccountDebit(accountDTOList);
        }

        if (!detailsCredit.isEmpty()) {
            List<ErpAccountDTO> accountDTOList = detailsCredit.stream()
                    .filter(d -> d.getAccountId() != null)
                    .map(d -> {
                        ErpAccountDTO accountDTO = accountDTOMap.get(d.getAccountId());
                        return accountDTO;
                    })
                    .collect(Collectors.toList());
            transHeaderPrintDTO.setAccountCredit(accountDTOList);
        }

        if (arTransHeader.getCustomerId() != null) {
            List<CustomerDTO> customerDTOS = erpMdModuleService.listCustomerByIds(cid, uid, Set.of(arTransHeader.getCustomerId()));
            transHeaderPrintDTO.setVendorId(arTransHeader.getCustomerId());

            if (!customerDTOS.isEmpty()) {
                CustomerDTO customerDTO = customerDTOS.get(0);
                transHeaderPrintDTO.setVendorName(customerDTO.getAccountName());
                transHeaderPrintDTO.setAddress(customerDTO.getAddress1());
            }
        }

        transHeaderPrintDTO.setDescription(arTransHeader.getDescription());
        transHeaderPrintDTO.setSumPaymentBase(sumPaymentBase);
        transHeaderPrintDTO.setSumPaymentLocal(sumPaymentLocal);
        transHeaderPrintDTO.setSumReceiptBase(sumReceiptBase);
        transHeaderPrintDTO.setSumReceiptLocal(sumReceiptLocal);
        transHeaderPrintDTO.setExchangeRate(arTransHeader.getExchangeRate());
        transHeaderPrintDTO.setCurrencyId(arTransHeader.getFromCurrencyId());
        transHeaderPrintDTO.setPostingDate(arTransHeader.getPostingDate());

        return transHeaderPrintDTO;
    }

    /**
     * @param cid
     * @param uid
     * @param transHeaderId
     * @return
     */
    public TransHeaderPrintDTO transPrintFormatGL(Long cid, String uid, Long transHeaderId) {
        Optional<GlTransHeader> glTransHeaderOptional = repo.findByCompanyIdAndId(cid, transHeaderId);
        if (glTransHeaderOptional.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.data_not_found);
        }
        GlTransHeader glTransHeader = glTransHeaderOptional.get();

        List<GlTransDetails> details = glTransDetailsRepo.findAllByCompanyIdAndGlTransHeaderIdAndStatusOrderByDescriptionAscRecordTypeAsc(cid, transHeaderId, Constants.ENTITY_ACTIVE);

        Map<Boolean, List<GlTransDetails>> detailsMap = details.stream()
                .collect(Collectors.partitioningBy(d -> d.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)));

        List<GlTransDetails> detailsDebit = detailsMap.get(true);
        List<GlTransDetails> detailsCredit = detailsMap.get(false);

        BigDecimal sumPaymentBase = detailsCredit.stream()
                .map(GlTransDetails::getTransactionAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal sumPaymentLocal = detailsCredit.stream()
                .map(GlTransDetails::getLocalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal sumReceiptBase = detailsDebit.stream()
                .map(GlTransDetails::getTransactionAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal sumReceiptLocal = detailsDebit.stream()
                .map(GlTransDetails::getLocalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<Long> accountIds = details.stream().map(GlTransDetails::getAccountId).filter(Objects::nonNull).distinct().collect(Collectors.toList());

        List<ErpAccountDTO> accountDTOS = erpMdModuleService.listAccountByIds(cid, uid, new HashSet<>(accountIds));
        Map<Long, ErpAccountDTO> accountDTOMap = accountDTOS.stream().collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity()));

        TransHeaderPrintDTO transHeaderPrintDTO = new TransHeaderPrintDTO();

        transHeaderPrintDTO.setDocumentNumber(Objects.requireNonNull(glTransHeader.getDocumentNumber()));
        transHeaderPrintDTO.setDocDate(Objects.requireNonNull(glTransHeader.getDocDate()));

        if (!detailsDebit.isEmpty()) {
            List<ErpAccountDTO> accountDTOList = detailsDebit.stream()
                    .filter(d -> d.getAccountId() != null)
                    .map(d -> {
                        ErpAccountDTO accountDTO = accountDTOMap.get(d.getAccountId());
                        return accountDTO;
                    })
                    .collect(Collectors.toList());
            transHeaderPrintDTO.setAccountDebit(accountDTOList);
        }

        if (!detailsCredit.isEmpty()) {
            List<ErpAccountDTO> accountDTOList = detailsCredit.stream()
                    .filter(d -> d.getAccountId() != null)
                    .map(d -> {
                        ErpAccountDTO accountDTO = accountDTOMap.get(d.getAccountId());
                        return accountDTO;
                    })
                    .collect(Collectors.toList());
            transHeaderPrintDTO.setAccountCredit(accountDTOList);
        }
        transHeaderPrintDTO.setVendorName(glTransHeader.getNamePartner());
        transHeaderPrintDTO.setAddress(glTransHeader.getAddress());
        transHeaderPrintDTO.setDescription(glTransHeader.getDescription());
        transHeaderPrintDTO.setSumPaymentBase(sumPaymentBase);
        transHeaderPrintDTO.setSumPaymentLocal(sumPaymentLocal);
        transHeaderPrintDTO.setSumReceiptBase(sumReceiptBase);
        transHeaderPrintDTO.setSumReceiptLocal(sumReceiptLocal);
        transHeaderPrintDTO.setExchangeRate(glTransHeader.getExchangeRate());
        transHeaderPrintDTO.setCurrencyId(glTransHeader.getCurrencyId());
        transHeaderPrintDTO.setPostingDate(glTransHeader.getPostingDate());

        return transHeaderPrintDTO;
    }

    public Boolean checkTaxInTransaction(Long cid, Long taxId) {
        List<GlTransDetails> glTransHeaders = glTransDetailsRepo.findAllByCompanyIdAndStatusAndTaxId(cid, com.xdp.lib.utils.Constants.ENTITY_ACTIVE, taxId);
        if (!glTransHeaders.isEmpty()) return true;

        List<ArTransDetails> arTransDetails = arTransDetailsRepo.findAllByCompanyIdAndStatusAndTaxId(cid, com.xdp.lib.utils.Constants.ENTITY_ACTIVE, taxId);
        if (!arTransDetails.isEmpty()) return true;

        List<ApTransDetails> apTransDetails = apTransDetailsRepo.findAllByCompanyIdAndStatusAndTaxId(cid, com.xdp.lib.utils.Constants.ENTITY_ACTIVE, taxId);
        return !apTransDetails.isEmpty();
    }

    public Boolean checkAccountInTransaction(Long cid, List<Long> accountIds, Long transactionId) {
        List<GlTransDetails> glTransHeaders = glTransDetailsRepo.getByAccountIdAndTransactionId(cid, com.xdp.lib.utils.Constants.ENTITY_ACTIVE, accountIds, transactionId);
        if (!glTransHeaders.isEmpty()) return true;

        List<ArTransDetails> arTransDetails = arTransDetailsRepo.getByAccountIdAndTransactionId(cid, com.xdp.lib.utils.Constants.ENTITY_ACTIVE, accountIds, transactionId);
        if (!arTransDetails.isEmpty()) return true;

        List<ApTransDetails> apTransDetails = apTransDetailsRepo.getByAccountIdAndTransactionId(cid, com.xdp.lib.utils.Constants.ENTITY_ACTIVE, accountIds, transactionId);
        return !apTransDetails.isEmpty();
    }

    public List<String> accountInTransaction(Long cid, String uid, List<Long> headerIds) {
        List<String> response = new ArrayList<>();

        List<GlTransHeader> glTransHeaders = repo.findAllByCompanyIdAndStatusAndIdIn(cid, Constants.ENTITY_ACTIVE, headerIds);

        List<GlTransDetails> glTransDetails = glTransDetailsRepo.findAllByCompanyIdAndGlTransHeaderIdInAndStatus(cid, headerIds, Constants.ENTITY_ACTIVE);

        List<Long> accountIds = glTransDetails.stream().map(GlTransDetails::getAccountId).collect(Collectors.toList());

        var accounts = erpMdModuleService.listAccountByIds(cid, uid, new HashSet<>(accountIds));

        var accountPricing = accounts.stream()
                .filter(a -> a.getAccountType().equals(Constants.RECON_ACCOUNT_TYPE.account.v()));

        var periods = glTransHeaders.stream().map(GlTransHeader::getPeriodId).collect(Collectors.toList());

        Map<Long, List<GlTransDetails>> localAmountOfAccount = glTransDetails.stream()
                .collect(Collectors.groupingBy(GlTransDetails::getAccountId));

        Map<Long, ErpAccountDTO> accountDTOMap = accounts.stream().collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity()));

        List<AccountHistory> accountHistories = accountHistoryService.getListAccountHistoryByAccountIds(cid, accountIds, periods);

        Map<Long, List<AccountHistory>> accountHistoryMap = accountHistories.stream().collect(Collectors.groupingBy(AccountHistory::getAccountId));

        accountHistoryMap.forEach((accountId, detail) -> {
            BigDecimal endBalance = detail.stream()
                    .map(AccountHistory::getEndBalance)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            List<GlTransDetails> glTransDetailsAccount = localAmountOfAccount.get(accountId);

            BigDecimal localAmount = glTransDetailsAccount.stream()
                    .map(GlTransDetails::getLocalAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            if (accountDTOMap.get(accountId).getAccountType().equals(Constants.RECON_ACCOUNT_TYPE.account.v()) && endBalance.add(localAmount).compareTo(BigDecimal.ZERO) < 0) {
                response.add(accountDTOMap.get(accountId).getAccountCode());
            }
        });

        return response;
    }

    public Boolean existsByCoaId(Long cid, String uid, Long sobId) {
        return repo.existsByCoaId(cid, sobId, Constants.ENTITY_ACTIVE);
    }

    private boolean isSegmentValueInvalid(List<CoElementDetail> coElementDetailList,
                                          CoElement coElement,
                                          List<Long> segmentValues) {

        if (coElement == null || coElementDetailList == null || coElementDetailList.isEmpty()) {
            return true;
        }

        boolean foundValid = coElementDetailList.stream()
                .anyMatch(detail ->
                        Objects.equals(detail.getCoElementId(), coElement.getId()) &&
                                detail.getSegmentValueId() != null &&
                                segmentValues.contains(detail.getSegmentValueId())
                );

        return !foundValid;  // nếu không tìm thấy bất kỳ segment hợp lệ nào → invalid
    }

    /**
     * SCR: SharedGlCostEntryApi (erp-accounting-share) - danh sach chung tu GL DA DUYET cac TK
     * 621/622/627 theo khoang [fromDate,toDate), dung boi mrp-service (productCost B3.2) de thay the
     * input thu cong costEntries. Xem javadoc {@link GlTransDetailsRepo#searchCostEntries}.
     */
    public List<GlCostEntryLineShareDto> searchCostEntries(Long cid, String uid, GlCostEntrySearchShareDto request) {
        List<GlCostEntryProjection> rows = glTransDetailsRepo.searchCostEntries(cid, request.getFromDate(), request.getToDate());
        Map<Long, String> documentTypeNameById = Objects.requireNonNullElse(resolveDocumentTypeNames(cid, uid, rows), Map.of());
        return rows.stream()
                .map(row -> GlCostEntryLineShareDto.builder()
                        .glTransHeaderId(row.getGlTransHeaderId())
                        .glTransDetailId(row.getGlTransDetailId())
                        .documentNumber(row.getDocumentNumber())
                        .documentTypeId(row.getDocumentTypeId())
                        .documentTypeName(!documentTypeNameById.isEmpty()? documentTypeNameById.getOrDefault(row.getDocumentTypeId(), "") : "")
                        .description(row.getDescription())
                        .accountCode(row.getAccountCode())
                        .amount(row.getAmount())
                        .recordType(row.getRecordType())
                        .build())
                .toList();
    }

    /**
     * "Loai nguon" (SCR-GT-08) - resolve documentTypeId -> ten qua md-service (toan bo danh muc loai
     * chung tu cua company, giong cach GLTransHeaderService export dang dung documentTypeDTO.getTypeName()).
     * Bao ve bang try/catch rieng (KHONG nem loi) - day chi la du lieu hien thi them, md-service loi/
     * cham KHONG duoc lam chan ca API cost-entries/search ma B3.2 dang phu thuoc.
     */
    private Map<Long, String> resolveDocumentTypeNames(Long cid, String uid, List<GlCostEntryProjection> rows) {
        boolean hasDocumentType = rows.stream().anyMatch(row -> row.getDocumentTypeId() != null);
        if (!hasDocumentType) {
            return Map.of();
        }
        try {
            List<DocumentTypeDTO> documentTypes = erpMdModuleService.getAllDocumentType(cid, uid);
            if (documentTypes == null) {
                return Map.of();
            }
            return documentTypes.stream()
                    .filter(dt -> dt.getId() != null)
                    .collect(Collectors.toMap(DocumentTypeDTO::getId, DocumentTypeDTO::getTypeName, (a, b) -> a));
        } catch (Exception ex) {
            log.error("---> resolveDocumentTypeNames loi khi goi md-service: {}", ex.getMessage(), ex);
            return Map.of();
        }
    }

    public List<Map<String, Object>> GLGeneralLedger(Long cid, String uid, GLGeneralLedgerReq req) {
        validateGLGeneralLedgerReq(req);

        Set<Integer> validSet = buildValidSet(req.getListValid());
        Set<String> accountCodeSet = buildStringFilterSet(req.getAccountCodes(), ALL);
        Set<String> offsetAccountCodeSet = buildStringFilterSet(req.getAccountCodeOffsetS(), ALL);

        Instant fromDate = req.getFromDate();
        Instant toDate = req.getToDate();
        String search = req.getSearch() == null ? "#" : req.getSearch().toLowerCase();

        List<ErpAccountDTO> listAccount = erpMdModuleService.getAllAccountByCid(cid, uid).stream()
                .filter(acc -> acc.getNonReport() == null || acc.getNonReport() == 0)
                .toList();
        Map<Long, ErpAccountDTO> mapAccount = listAccount.stream()
                .collect(Collectors.toMap(ErpAccountDTO::getId, Function.identity(), (a, b) -> a));

        List<Integer> cancelStatuses = buildCancelStatuses(req.getCancelDoc());

        List<GlTransHeader> listGlTransHeader = repo.getForGLGeneralLedger(
                cid,
                cancelStatuses,
                req.getSobId(),
                fromDate,
                toDate,
                new ArrayList<>(validSet),
                search
        );

        if (listGlTransHeader == null || listGlTransHeader.isEmpty()) {
            return buildResultWithTotal(BigDecimal.ZERO, BigDecimal.ZERO, new ArrayList<>());
        }

        // customerIds/vendorIds null hoặc rỗng => không lọc, lấy tất cả.
        Set<Long> customerIdFilter = buildLongFilterSet(req.getCustomerIds());
        Set<Long> vendorIdFilter = buildLongFilterSet(req.getVendorIds());
        if (!customerIdFilter.isEmpty() || !vendorIdFilter.isEmpty()) {
            listGlTransHeader = listGlTransHeader.stream()
                    .filter(h -> isObjectMatched(h, customerIdFilter, vendorIdFilter))
                    .toList();
        }

        if (listGlTransHeader.isEmpty()) {
            return buildResultWithTotal(BigDecimal.ZERO, BigDecimal.ZERO, new ArrayList<>());
        }

        List<Long> glTransHeaderIds = listGlTransHeader.stream()
                .map(GlTransHeader::getId)
                .filter(Objects::nonNull)
                .toList();

        // invoiceNumber hiển thị trên từng dòng lấy từ bảng invoice, join theo trans_header_id = id của
        // gl_trans_header hiện tại. Bỏ qua bản ghi thiếu transHeaderId hoặc invoiceNumber (Collectors.toMap
        // ném NullPointerException nếu value null); trùng transHeaderId thì lấy bản ghi đầu tiên.
        Map<Long, String> mapInvoiceNumberByTransHeaderId = invoiceRepo
                .findByCompanyIdAndTransHeaderIdInAndStatus(cid, glTransHeaderIds, Constants.ENTITY_ACTIVE)
                .stream()
                .filter(invoice -> invoice.getTransHeaderId() != null && invoice.getInvoiceNumber() != null)
                .collect(Collectors.toMap(Invoice::getTransHeaderId, Invoice::getInvoiceNumber, (a, b) -> a));

        Set<String> documentNumbers = listGlTransHeader.stream()
                .map(GlTransHeader::getDocumentNumber)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<DetailAccountDTO> offsettingDetails = offsettingAccountService.getListByListTransHeaderId(cid, glTransHeaderIds);
        if (offsettingDetails == null) {
            offsettingDetails = new ArrayList<>();
        }

        Map<Long, List<DetailAccountDTO>> mapOffSetting = offsettingDetails.stream()
                .collect(Collectors.groupingBy(DetailAccountDTO::getTransHeaderId));

        Set<Long> referenceItemIds = new HashSet<>();
        for (DetailAccountDTO dto : offsettingDetails) {
            if (dto.getReferenceDebitId() != null) {
                referenceItemIds.add(dto.getReferenceDebitId());
            }
            if (dto.getReferenceCreditId() != null) {
                referenceItemIds.add(dto.getReferenceCreditId());
            }
        }

        List<GlTransDetails> glTransDetailsList = glTransDetailsRepo.findByCompanyIdAndGlTransHeaderIdInAndStatus(
                cid,
                glTransHeaderIds,
                Constants.STATUS_ACTIVE
        );

        // Dùng chung GlSignedAmountResolver (mirror ArTransHeaderService/ApTransHeaderService) để vừa
        // build map tra cứu, vừa lấy DẤU THẬT của GlTransDetails cho từng vế Nợ/Có bên dưới.
        Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType =
                GlSignedAmountResolver.buildRefItemIdRecordTypeMap(glTransDetailsList);
        Map<Long, GlTransDetails> mapGlDetailsById =
                GlSignedAmountResolver.buildGlDetailsByIdMap(glTransDetailsList);

        Map<Long, String> mapDocTypeName = erpMdModuleService.getAllDocumentType(cid, uid).stream()
                .collect(Collectors.toMap(DocumentTypeDTO::getId, DocumentTypeDTO::getTypeName, (a, b) -> a));

        // objectId trên GlTransHeader là id khách hàng/nhà cung cấp, objectCode chỉ lưu LOẠI đối tượng
        // ("VENDOR"/"CUSTOMER" - xem ApTransHeaderDTO/ArTransHeaderDTO#toGlTransHeader), không phải mã.
        // Suy ra mã/tên đối tượng thật (vendorCode/vendorName hoặc accountCode/accountName) bằng cách
        // tra objectId theo loại tương ứng.
        Set<Long> objectIds = listGlTransHeader.stream()
                .map(GlTransHeader::getObjectId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, VendorDTO> mapVendorByObjectId = objectIds.isEmpty()
                ? new HashMap<>()
                : erpMdModuleService.findByVendorIds(cid, uid, objectIds).stream()
                        .filter(v -> v.getId() != null)
                        .collect(Collectors.toMap(VendorDTO::getId, Function.identity(), (a, b) -> a));

        Map<Long, CustomerDTO> mapCustomerByObjectId = objectIds.isEmpty()
                ? new HashMap<>()
                : erpMdModuleService.listCustomerByIds(cid, uid, objectIds).stream()
                        .filter(c -> c.getId() != null)
                        .collect(Collectors.toMap(CustomerDTO::getId, Function.identity(), (a, b) -> a));

        Map<String, Long> mapVendorIdByDocNo = new HashMap<>();
        Map<String, Long> mapCustomerIdByDocNo = new HashMap<>();

        if (!documentNumbers.isEmpty()) {
            List<ApTransHeader> apTransHeaders = apTransHeaderRepo.findByCompanyIdAndDocumentNumberIn(cid, documentNumbers);
            if (apTransHeaders != null) {
                mapVendorIdByDocNo = apTransHeaders.stream()
                        .filter(x -> x.getDocumentNumber() != null)
                        .collect(Collectors.toMap(
                                ApTransHeader::getDocumentNumber,
                                ApTransHeader::getVendorId,
                                (a, b) -> a
                        ));
            }

            List<ArTransHeader> arTransHeaders = arTransHeaderRepo.findByCompanyIdAndDocumentNumberIn(cid, documentNumbers);
            if (arTransHeaders != null) {
                mapCustomerIdByDocNo = arTransHeaders.stream()
                        .filter(x -> x.getDocumentNumber() != null)
                        .collect(Collectors.toMap(
                                ArTransHeader::getDocumentNumber,
                                ArTransHeader::getCustomerId,
                                (a, b) -> a
                        ));
            }
        }

        List<CoElement> listCoElement = referenceItemIds.isEmpty()
                ? new ArrayList<>()
                : coElementRepo.findByCompanyIdAndTransactionItemIdIn(
                cid,
                new ArrayList<>(referenceItemIds));

        Map<Long, CoElement> mapCoElementByTransactionItemId = listCoElement.stream()
                .collect(Collectors.toMap(CoElement::getTransactionItemId, Function.identity(), (a, b) -> a));

        List<Long> coElementIds = listCoElement.stream()
                .map(CoElement::getId)
                .filter(Objects::nonNull)
                .toList();

        List<CoElementDetail> coElementDetails = coElementIds.isEmpty()
                ? new ArrayList<>()
                : coElementDetailRepo.findByCompanyIdAndCoElementIdInAndStatusAndType(
                cid,
                coElementIds,
                Constants.ENTITY_ACTIVE,
                ConstantsAccounting.CO_ELEMENT_TYPE.CO_ELEMENT.v()
        ).orElse(new ArrayList<>());

        Map<Long, List<CoElementDetail>> mapCoElementDetails = coElementDetails.stream()
                .collect(Collectors.groupingBy(CoElementDetail::getCoElementId));

        Map<Long, SegmentValueDTO> mapIdNameSegment = erpMdModuleService.getAllSegmentValue(cid, uid)
                .stream()
                .collect(Collectors.toMap(SegmentValueDTO::getId, Function.identity(), (a, b) -> a));
        List<Map<String, Object>> listResult = new ArrayList<>();
        BigDecimal totalDebit = BigDecimal.ZERO;
        BigDecimal totalCredit = BigDecimal.ZERO;
        int count = 1;

        for (GlTransHeader glTransHeader : listGlTransHeader) {
            List<DetailAccountDTO> listDetailAccountDTO = mapOffSetting.get(glTransHeader.getId());
            if (listDetailAccountDTO == null || listDetailAccountDTO.isEmpty()) {
                continue;
            }

            for (DetailAccountDTO detailAccountDTO : listDetailAccountDTO) {
                CoElement coElementDebit = mapCoElementByTransactionItemId.get(detailAccountDTO.getReferenceDebitId());
                CoElement coElementCredit = mapCoElementByTransactionItemId.get(detailAccountDTO.getReferenceCreditId());

                List<CoElementDetail> coElementDetailDebits = coElementDebit == null
                        ? null
                        : mapCoElementDetails.get(coElementDebit.getId());

                List<CoElementDetail> coElementDetailCredits = coElementCredit == null
                        ? null
                        : mapCoElementDetails.get(coElementCredit.getId());

                // Filter segment values
                if (req.getSegmentValues() != null && !req.getSegmentValues().isEmpty()) {
                    if (coElementCredit == null && coElementDebit == null) {
                        continue;
                    }
                    if (isSegmentValueInvalid(coElementDetailCredits, coElementCredit, req.getSegmentValues())
                            && isSegmentValueInvalid(coElementDetailDebits, coElementDebit, req.getSegmentValues())) {
                        continue;
                    }
                }

                // Skip trường hợp account debit = credit và condition reconcile
                if (shouldSkipSameAccount(detailAccountDTO, mapAccount)) {
                    continue;
                }

                ErpAccountDTO debitAccount = mapAccount.get(detailAccountDTO.getDebitAccountId());
                ErpAccountDTO creditAccount = mapAccount.get(detailAccountDTO.getCreditAccountId());

                String codeDebitAccount = debitAccount != null ? defaultString(debitAccount.getAccountCode()) : "";
                String codeCreditAccount = creditAccount != null ? defaultString(creditAccount.getAccountCode()) : "";

                // OffsettingAccountItem.localAmount luôn dương (xem OffsettingAccountService#buildOffsetItems
                // abs() khi tạo) nên không tự phản ánh được case "hạch toán âm" (dấu ngược quy ước). GIÁ TRỊ
                // (magnitude) vẫn giữ nguyên như cũ — chỉ tra DẤU THẬT qua GlTransDetails nguồn
                // (referenceDebitId/referenceCreditId) rồi áp lại cho amount; không tra được thì fallback
                // đúng dấu cũ (theo postingType, an toàn hơn giả định sai dấu). Chỉ lấy resolvedPair.reversed(),
                // KHÔNG lấy resolvedPair.magnitude() — magnitude ở đây chỉ để tính fallback, không dùng để ghi đè.
                BigDecimal amount = calculateAmount(detailAccountDTO);
                boolean reversed = GlSignedAmountResolver.resolvePair(
                        mapRefItemIdAndRecordType,
                        mapGlDetailsById,
                        detailAccountDTO.getReferenceDebitId(),
                        detailAccountDTO.getReferenceCreditId(),
                        amount,
                        amount.signum() < 0
                ).reversed();
                amount = reversed ? amount.abs().negate() : amount.abs();
                // Làm tròn về số nguyên (VND) ở bước hiển thị cuối cùng — không đụng vào local_amount
                // gốc trong DB. totalDebit/totalCredit cộng dồn TỪ amount đã làm tròn nên = tổng các
                // dòng hiển thị (xem cùng cách làm ở TrialBalanceService).
                amount = ENumberUtils.roundUp(0, amount);

                Map<String, Object> baseMap = buildBaseMap(
                        glTransHeader,
                        detailAccountDTO,
                        mapDocTypeName,
                        mapVendorByObjectId,
                        mapCustomerByObjectId,
                        mapInvoiceNumberByTransHeaderId
                );

                // ===== Debit record =====
                boolean validDebitRecord = isAccountMatched(accountCodeSet, codeDebitAccount)
                        && isAccountMatched(offsetAccountCodeSet, codeCreditAccount);

                if (validDebitRecord) {
                    Map<String, Object> debitMap = new LinkedHashMap<>(baseMap);

                    GlTransDetails debitDetail = getGlDetailByRefAndType(
                            mapRefItemIdAndRecordType,
                            detailAccountDTO.getReferenceDebitId(),
                            2
                    );

                    enrichDetailInfo(
                            debitMap,
                            debitDetail,
                            glTransHeader.getDocumentNumber(),
                            mapVendorIdByDocNo,
                            mapCustomerIdByDocNo
                    );

                    debitMap.put("account", codeDebitAccount);
                    debitMap.put("offsetAccount", codeCreditAccount);
                    debitMap.put("amountOwed", amount);
                    debitMap.put("amountOwned", null);

                    if (coElementDebit != null) {
                        putManagementEntityFields(
                                debitMap,
                                coElementDebit,
                                mapCoElementDetails,
                                mapIdNameSegment,
                                Constants.TRANSACTION_RECORD_TYPE_DEBIT
                        );
                    }

                    debitMap.put("count", count++);
                    listResult.add(debitMap);
                    totalDebit = totalDebit.add(amount);
                }

                // ===== Credit record =====
                boolean validCreditRecord = isAccountMatched(accountCodeSet, codeCreditAccount)
                        && isAccountMatched(offsetAccountCodeSet, codeDebitAccount);

                if (validCreditRecord) {
                    Map<String, Object> creditMap = new LinkedHashMap<>(baseMap);

                    GlTransDetails creditDetail = getGlDetailByRefAndType(
                            mapRefItemIdAndRecordType,
                            detailAccountDTO.getReferenceCreditId(),
                            1
                    );

                    enrichDetailInfo(
                            creditMap,
                            creditDetail,
                            glTransHeader.getDocumentNumber(),
                            mapVendorIdByDocNo,
                            mapCustomerIdByDocNo
                    );

                    creditMap.put("account", codeCreditAccount);
                    creditMap.put("offsetAccount", codeDebitAccount);
                    creditMap.put("amountOwed", null);
                    creditMap.put("amountOwned", amount);

                    if (coElementCredit != null) {
                        putManagementEntityFields(
                                creditMap,
                                coElementCredit,
                                mapCoElementDetails,
                                mapIdNameSegment,
                                Constants.TRANSACTION_RECORD_TYPE_CREDIT
                        );
                    }

                    creditMap.put("count", count++);
                    listResult.add(creditMap);
                    totalCredit = totalCredit.add(amount);
                }
            }
        }

        return buildResultWithTotal(totalDebit, totalCredit, listResult);
    }

    private void validateGLGeneralLedgerReq(GLGeneralLedgerReq req) {
        if (req.getFromDate() == null) {
            throw new BusinessException(Constants.ValidationCode.from_date_is_empty);
        }
        if (req.getToDate() == null) {
            throw new BusinessException(Constants.ValidationCode.to_date_is_empty);
        }
        if (req.getSobId() == null) {
            throw new BusinessException(Constants.ValidationCode.sob_id_is_null);
        }
    }

    private Set<Integer> buildValidSet(List<Integer> validList) {
        if (validList == null || validList.isEmpty()) {
            return new HashSet<>(Collections.singletonList(-1));
        }
        return new HashSet<>(validList);
    }

    private Set<String> buildStringFilterSet(List<String> values, String defaultValue) {
        if (values == null || values.isEmpty()) {
            return new HashSet<>(Collections.singletonList(defaultValue));
        }
        return new HashSet<>(values);
    }

    private Set<Long> buildLongFilterSet(List<Long> values) {
        return values == null || values.isEmpty() ? new HashSet<>() : new HashSet<>(values);
    }

    // GlTransHeader.objectCode lưu LOẠI đối tượng ("VENDOR"/"CUSTOMER"), objectId là id khách hàng/nhà
    // cung cấp tương ứng. Header khớp filter nếu là khách hàng nằm trong customerIds, hoặc nhà cung cấp
    // nằm trong vendorIds (chỉ gọi khi ít nhất 1 trong 2 set không rỗng).
    private boolean isObjectMatched(GlTransHeader glTransHeader, Set<Long> customerIds, Set<Long> vendorIds) {
        Long objectId = glTransHeader.getObjectId();
        if (objectId == null) {
            return false;
        }

        String objectType = glTransHeader.getObjectCode();
        if (!customerIds.isEmpty() && "CUSTOMER".equalsIgnoreCase(objectType) && customerIds.contains(objectId)) {
            return true;
        }
        return !vendorIds.isEmpty() && "VENDOR".equalsIgnoreCase(objectType) && vendorIds.contains(objectId);
    }

    private List<Integer> buildCancelStatuses(Boolean cancelDoc) {
        List<Integer> listCancelStatus = new ArrayList<>(List.of(
                Constants.CANCEL_STATUS_NORMAL,
                Constants.CANCEL_STATUS_ADJUSTED
        ));
        if (Boolean.TRUE.equals(cancelDoc)) {
            listCancelStatus.add(Constants.CANCEL_STATUS_OPEN);
            listCancelStatus.add(Constants.CANCEL_STATUS_CANCEL);
        }
        return listCancelStatus;
    }

    private boolean shouldSkipSameAccount(DetailAccountDTO detailAccountDTO, Map<Long, ErpAccountDTO> mapAccount) {
        Long creditAccountId = detailAccountDTO.getCreditAccountId();
        Long debitAccountId = detailAccountDTO.getDebitAccountId();

        if (creditAccountId == null || debitAccountId == null || !creditAccountId.equals(debitAccountId)) {
            return false;
        }

        ErpAccountDTO accountDTO = mapAccount.get(creditAccountId);
        // mapAccount đã lọc nonReport — TK debit=credit là nonReport thì không có trong map. Trước đây
        // throw BusinessException ở đây làm crash cả report chỉ vì 1 dòng có TK nonReport; giờ coi như
        // "không match điều kiện reconcile" (an toàn, không loại dòng khỏi tổng Nợ/Có) thay vì throw.
        if (accountDTO == null) {
            return false;
        }

        if (accountDTO.getReconAccountType() != null && accountDTO.getReconAccountType().equals(2)) {
            return Boolean.TRUE.equals(detailAccountDTO.getArTransCustomerEqual());
        }

        if (accountDTO.getReconAccountType() != null && accountDTO.getReconAccountType().equals(3)) {
            return Boolean.TRUE.equals(detailAccountDTO.getApTransVendorEqual());
        }

        return false;
    }

    private BigDecimal calculateAmount(DetailAccountDTO detailAccountDTO) {
        BigDecimal localAmount = detailAccountDTO.getLocalAmount() == null
                ? BigDecimal.ZERO
                : detailAccountDTO.getLocalAmount();

        if (Objects.equals(detailAccountDTO.getPostingType(), 3)) {
            return localAmount.negate();
        }
        return localAmount;
    }

    private Map<String, Object> buildBaseMap(
            GlTransHeader glTransHeader,
            DetailAccountDTO detailAccountDTO,
            Map<Long, String> mapDocTypeName,
            Map<Long, VendorDTO> mapVendorByObjectId,
            Map<Long, CustomerDTO> mapCustomerByObjectId,
            Map<Long, String> mapInvoiceNumberByTransHeaderId
    ) {
        Map<String, Object> mapDetail = new LinkedHashMap<>();
        mapDetail.put("valid", glTransHeader.getValid());
        mapDetail.put("transHeaderId", glTransHeader.getId());
        mapDetail.put("invoiceNumber", mapInvoiceNumberByTransHeaderId.get(glTransHeader.getId()));
        mapDetail.put("referenceDocument", glTransHeader.getReferenceDocument());
        mapDetail.put("ledgerRecorded", "x");
        mapDetail.put("accountingDate", detailAccountDTO.getPostingDate());
        mapDetail.put("documentDate", detailAccountDTO.getDocDate());

        if (detailAccountDTO.getDocTypeId() != null) {
            mapDetail.put("documentType", mapDocTypeName.get(detailAccountDTO.getDocTypeId()));
        }

        mapDetail.put("documentNumber", glTransHeader.getDocumentNumber());
        mapDetail.put("generalDescription", detailAccountDTO.getDescription());

        // objectType: "VENDOR"/"CUSTOMER" lưu sẵn ở GlTransHeader.objectCode; objectCode/objectName: mã
        // và tên thật (vendorCode/vendorName hoặc accountCode/accountName) suy ra từ GlTransHeader.objectId
        // theo objectType tương ứng.
        mapDetail.put("objectType", glTransHeader.getObjectCode());
        mapDetail.put("objectCode", resolveObjectField(glTransHeader, mapVendorByObjectId, mapCustomerByObjectId, VendorDTO::getVendorCode, CustomerDTO::getAccountCode));
        mapDetail.put("objectName", resolveObjectField(glTransHeader, mapVendorByObjectId, mapCustomerByObjectId, VendorDTO::getVendorName, CustomerDTO::getAccountName));

        return mapDetail;
    }

    private String resolveObjectField(
            GlTransHeader glTransHeader,
            Map<Long, VendorDTO> mapVendorByObjectId,
            Map<Long, CustomerDTO> mapCustomerByObjectId,
            Function<VendorDTO, String> vendorFieldGetter,
            Function<CustomerDTO, String> customerFieldGetter
    ) {
        Long objectId = glTransHeader.getObjectId();
        if (objectId == null) {
            return null;
        }

        VendorDTO vendor = mapVendorByObjectId.get(objectId);
        CustomerDTO customer = mapCustomerByObjectId.get(objectId);

        String objectType = glTransHeader.getObjectCode();
        if ("VENDOR".equalsIgnoreCase(objectType)) {
            return vendor != null ? vendorFieldGetter.apply(vendor) : null;
        }
        if ("CUSTOMER".equalsIgnoreCase(objectType)) {
            return customer != null ? customerFieldGetter.apply(customer) : null;
        }

        if (vendor != null) {
            return vendorFieldGetter.apply(vendor);
        }
        return customer != null ? customerFieldGetter.apply(customer) : null;
    }

    private GlTransDetails getGlDetailByRefAndType(
            Map<Long, Map<Integer, GlTransDetails>> mapRefItemIdAndRecordType,
            Long referenceItemId,
            Integer recordType
    ) {
        if (referenceItemId == null || recordType == null) {
            return null;
        }

        Map<Integer, GlTransDetails> byType = mapRefItemIdAndRecordType.get(referenceItemId);
        if (byType == null) {
            return null;
        }

        return byType.get(recordType);
    }

    private void enrichDetailInfo(
            Map<String, Object> target,
            GlTransDetails details,
            String documentNumber,
            Map<String, Long> mapVendorIdByDocNo,
            Map<String, Long> mapCustomerIdByDocNo
    ) {
        if (details != null) {
            target.put("description", details.getDescription());
            target.put("orgCode", details.getOrgCode());
        }

        Long vendorId = mapVendorIdByDocNo.get(documentNumber);
        if (vendorId != null) {
            target.put("vendorId", vendorId);
            return;
        }

        Long customerId = mapCustomerIdByDocNo.get(documentNumber);
        if (customerId != null) {
            target.put("customerId", customerId);
        }
    }

    private boolean isAccountMatched(Set<String> filterSet, String accountCode) {
        return filterSet.contains(ALL) || filterSet.contains(accountCode);
    }

    private void putManagementEntityFields(
            Map<String, Object> resultMap,
            CoElement coElement,
            Map<Long, List<CoElementDetail>> mapCoElementDetails,
            Map<Long, SegmentValueDTO> mapIdNameSegment,
            Integer type
    ) {
        if (resultMap == null || coElement == null || coElement.getId() == null) {
            return;
        }

        List<CoElementDetail> details = new ArrayList<>();
        if (type != null && Constants.TRANSACTION_RECORD_TYPE_DEBIT.equals(type)) {
            details = mapCoElementDetails.get(coElement.getId());
        } else if (type != null && Constants.TRANSACTION_RECORD_TYPE_CREDIT.equals(type)) {
            details = mapCoElementDetails.get(coElement.getId());
        }
        if (details == null || details.isEmpty()) {
            return;
        }

        for (CoElementDetail detail : details) {
            if (detail == null || detail.getSegmentValueId() == null) {
                continue;
            }

            Long segmentValueId = detail.getSegmentValueId();
            SegmentValueDTO segmentValueDTO = mapIdNameSegment.get(segmentValueId);
            if (segmentValueDTO == null) {
                continue;
            }
            String segmentName = segmentValueDTO.getSegmentValueName();
            Long segmentId = segmentValueDTO.getSegmentId();

            if (segmentName != null && !segmentName.isBlank()) {
                resultMap.put(String.valueOf(segmentId), segmentName);
            }
        }
    }

    private List<Map<String, Object>> buildResultWithTotal(
            BigDecimal totalDebit,
            BigDecimal totalCredit,
            List<Map<String, Object>> listResult
    ) {
        Map<String, Object> mapTotal = new LinkedHashMap<>();
        mapTotal.put("documentType", ConstantsAccounting.getLocalisedText("total"));
        mapTotal.put("amountOwed", totalDebit);
        mapTotal.put("amountOwned", totalCredit);
        mapTotal.put("description", ConstantsAccounting.getLocalisedText("total"));
        listResult.add(mapTotal);
        return listResult;
    }

    private String defaultString(String value) {
        return value == null ? "" : value;
    }

    private String getNameManagementEntity(CoElement coElement, Map<Long, String> mapIdName, List<CoElementDetail> coElementDetailList) {
        if (coElement == null || coElementDetailList == null || coElementDetailList.isEmpty()) return "";
        StringBuilder name = new StringBuilder();
        for (CoElementDetail detail : coElementDetailList) {
            appendCoNameIfPresent(detail.getSegmentValueId(), mapIdName, name);
        }
        if (name.length() > 0) {
            return name.substring(2);
        }
        return "";
    }

    private void appendCoNameIfPresent(Long segmentValueId, Map<Long, String> mapIdName, StringBuilder name) {
        if (segmentValueId != null && !segmentValueId.equals(0L)) {
            String coName = mapIdName.get(segmentValueId);
            if (coName != null) {
                name.append(", ").append(coName);
            }
        }
    }


    private PrintDebitAndCreditDTO mapToPrintDebtDTO(Map<String, Object> map) {
        PrintDebitAndCreditDTO printDebtDTO = new PrintDebitAndCreditDTO();
        printDebtDTO.setId(((BigInteger) map.get("id")).longValue());
        printDebtDTO.setDescription((String) map.get("description"));
        printDebtDTO.setCurrencyId(((BigInteger) map.get("currency_id")).longValue());
        printDebtDTO.setPrintFormatNumber((String) map.get("print_format_number"));
        printDebtDTO.setPostingDate((Instant) map.get("posting_date"));
        printDebtDTO.setAccountCode((String) map.get("account_code"));
        printDebtDTO.setPayerName((String) map.get("payerName"));
        printDebtDTO.setPayerAddress((String) map.get("payerAddress"));
        return printDebtDTO;
    }


    public Object ExportGL(Long cid, String uid, GLGeneralLedgerReq req, MultipartFile file, String type) throws Exception {
        var result = GLGeneralLedger(cid, uid, req);

        // Giữ nguyên dấu khi format: GLGeneralLedger() trả amount âm cho bút toán đỏ
        // (hạch toán âm/reversed) - không được abs() ở đây vì sẽ làm mất thông tin đó khi xuất Excel.
        for (Map<String, Object> map : result) {
            if (map.containsKey("amountOwed")) {
                if (map.get("amountOwed") != null) {
                    String totalLocalAmountStr = map.get("amountOwed").toString();
                    try {
                        BigDecimal totalValue = new BigDecimal(totalLocalAmountStr);
                        map.put("amountOwed", formatAmount(totalValue));
                    } catch (NumberFormatException e) {
                        e.printStackTrace();
                    }
                }

            }
            if (map.containsKey("amountOwned")) {
                if (map.get("amountOwned") != null) {
                    String totalLocalAmountStr = map.get("amountOwned").toString();
                    try {
                        BigDecimal totalValue = new BigDecimal(totalLocalAmountStr);
                        map.put("amountOwned", formatAmount(totalValue));
                    } catch (NumberFormatException e) {
                        e.printStackTrace();
                    }

                }
            }
        }

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return GLExport(cid, uid, file, listDataFieldsTemplate, result, type);
    }


    public ResponseEntity GLExport(Long cid, String uid, MultipartFile file, Map<String, Object> listDataFieldsTemplate, Object result, String type) throws Exception {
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

        listHeader.add(new ExcelHeader("accountingDate", ConstantsAccounting.getLocalisedText("accounting-date"), styleAlignLeft));
        listHeader.add(new ExcelHeader("documentDate", ConstantsAccounting.getLocalisedText("document-date"), styleAlignLeft));
        listHeader.add(new ExcelHeader("documentType", ConstantsAccounting.getLocalisedText("document-type"), styleAlignLeft));
        listHeader.add(new ExcelHeader("documentNumber", ConstantsAccounting.getLocalisedText("document-number"), styleAlignLeft));
        listHeader.add(new ExcelHeader("generalDescription", ConstantsAccounting.getLocalisedText("general-description"), styleAlignLeft));
        listHeader.add(new ExcelHeader("account", ConstantsAccounting.getLocalisedText("account"), styleAlignLeft));
        listHeader.add(new ExcelHeader("offsetAccount", ConstantsAccounting.getLocalisedText("offset-account"), styleAlignLeft));
        listHeader.add(new ExcelHeader("amountOwed", ConstantsAccounting.getLocalisedText("amount-owed"), styleAlignLeft));
        listHeader.add(new ExcelHeader("amountOwned", ConstantsAccounting.getLocalisedText("amount-owned"), styleAlignLeft));
        listHeader.add(new ExcelHeader("managementEntity", ConstantsAccounting.getLocalisedText("management-entity"), styleAlignLeft));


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

    public Object exportTransPrintAP(Long cid, String uid, Long id, MultipartFile file, String type) throws Exception {
        var result = transPrintFormat(cid, uid, id);
        Map<String, Object> listDataFieldsTemplate = new HashMap<>();


        List<TransHeaderPrintDTO> data = new ArrayList<>();
        data.add(result);

        List<TransHeaderPrintDTO> flatList = new ArrayList<>();
        List<ErpAccountDTO> accountDebit = new ArrayList<>();
        List<ErpAccountDTO> accountCredit = new ArrayList<>();


        for (TransHeaderPrintDTO dto : data) {
            flattenReportCashFlowDTO(dto, flatList, accountDebit, accountCredit);
        }

        List<Map<String, Object>> resultMapList = flatList.stream()
                .map(dto -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("criteriaName", dto.getDocDate());
                    map.put("documentNumber", dto.getDocumentNumber());
                    map.put("printFormatId", dto.getPrintFormatId());
                    map.put("accountDebit", accountDebit);
                    map.put("accountCredit", accountCredit);
                    map.put("vendorId", dto.getVendorId());
                    map.put("vendorName", dto.getVendorName());
                    map.put("address", dto.getAddress());
                    map.put("description", dto.getDescription());
                    map.put("currencyPay", dto.getCurrencyPay());
                    map.put("sumReceiptLocal", formatAmount(dto.getSumReceiptLocal().abs()));
                    map.put("sumReceiptBase", formatAmount(dto.getSumReceiptBase().abs()));
                    map.put("exchangeRate", dto.getExchangeRate());
                    map.put("currencyId", dto.getCurrencyId());
                    map.put("postingDate", dto.getPostingDate());

                    listDataFieldsTemplate.put("criteriaName", dto.getDocDate());
                    listDataFieldsTemplate.put("documentNumber", dto.getDocumentNumber());
                    listDataFieldsTemplate.put("vendorName", dto.getVendorName());
                    listDataFieldsTemplate.put("address", dto.getAddress());
                    listDataFieldsTemplate.put("description", dto.getDescription());
                    listDataFieldsTemplate.put("sumReceiptLocal", formatAmount(dto.getSumReceiptLocal().abs()));
                    listDataFieldsTemplate.put("sumReceiptBase", formatAmount(dto.getSumReceiptBase().abs()));
                    listDataFieldsTemplate.put("exchangeRate", dto.getExchangeRate());
                    listDataFieldsTemplate.put("postingDate", dto.getPostingDate());

                    return map;
                })
                .collect(Collectors.toList());


        return transPrintAPXport(cid, uid, file, resultMapList, listDataFieldsTemplate, type);
    }

    private static void flattenReportCashFlowDTO(TransHeaderPrintDTO dto, List<TransHeaderPrintDTO> flatList, List<ErpAccountDTO> accountDebit, List<ErpAccountDTO> accountCredit) {
        flatList.add(dto);
        if (dto.getAccountDebit() != null) {
            for (ErpAccountDTO child : dto.getAccountDebit()) {
                accountDebit.add(child);
            }
        }
        if (dto.getAccountCredit() != null) {
            for (ErpAccountDTO child : dto.getAccountCredit()) {
                accountCredit.add(child);
            }
        }
    }

    public ResponseEntity transPrintAPXport(Long cid, String uid, MultipartFile file, List<Map<String, Object>> resultMapList, Map<String, Object> listDataFieldsTemplate, String type) throws Exception {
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
            Sheet sheet = workbook.getSheetAt(0);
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

            ByteArrayOutputStream updatedInputStream = new ByteArrayOutputStream();
            workbook.write(updatedInputStream);
            workbook.close();
            inputStream.close();

            inputStream = new ByteArrayInputStream(updatedInputStream.toByteArray());
        }

        List<Map<String, Object>> listResult = resultMapList;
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

        listHeader.add(new ExcelHeader("vendorName", ConstantsAccounting.getLocalisedText("vendor-name")));
        listHeader.add(new ExcelHeader("address", ConstantsAccounting.getLocalisedText("address")));
        listHeader.add(new ExcelHeader("description", ConstantsAccounting.getLocalisedText("description")));
        listHeader.add(new ExcelHeader("currencyPay", ConstantsAccounting.getLocalisedText("currency-pay")));
        listHeader.add(new ExcelHeader("sumReceiptLocal", ConstantsAccounting.getLocalisedText("sum-receipt-local")));
        listHeader.add(new ExcelHeader("sumReceiptBase", ConstantsAccounting.getLocalisedText("sum-receipt-base")));
        listHeader.add(new ExcelHeader("exchangeRate", ConstantsAccounting.getLocalisedText("exchange-rate")));
        listHeader.add(new ExcelHeader("postingDate", ConstantsAccounting.getLocalisedText("posting-date")));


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

//    public Object exportDebitAndCredit(Long cid, String uid, Long id, MultipartFile file, String type) throws Exception {
//        var result = PrintDebitAndCredit(cid, uid, id);
//
//        var listAccount = repo.findAllAccountByCompanyId(cid);
//        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
//
//        List<OffsettingAccountItemPrintDTO> data = result.getOffsettingAccountItemPrintDTO();
//
//
//        List<Map<String, Object>> resultMapList = data.stream()
//                .map(dto -> {
//                    Map<String, Object> map = new HashMap<>();
//                    map.put("localAmount", formatAmount(dto.getLocalAmount()));
//                    map.put("transactionAmount", formatAmount(dto.getTransactionAmount()));
//                    map.put("postingType", dto.getPostingType());
//                    map.put("amountOfMoney2", formatAmount(dto.getAmountOfMoney2()));
//                    map.put("amountOfMoney3", formatAmount(dto.getAmountOfMoney3()));
//                    map.put("description", result.getDescription());
//
//
//                    listDataFieldsTemplate.put("payerName", result.getPayerName());
//                    listDataFieldsTemplate.put("payerAddress", result.getPayerAddress());
//                    listDataFieldsTemplate.put("description", result.getDescription());
//                    listDataFieldsTemplate.put("printFormatNumber", result.getPrintFormatNumber());
//                    listDataFieldsTemplate.put("documentNumber", result.getDocumentNumber());
//                    listDataFieldsTemplate.put("postingDate", result.getPostingDate());
//                    listDataFieldsTemplate.put("accountCode", result.getAccountCode());
//                    listDataFieldsTemplate.put("bankAccountId", result.getBankAccountId());
//                    listDataFieldsTemplate.put("bankName", result.getBankName());
//                    listDataFieldsTemplate.put("amountOfMoney1", formatAmount(result.getAmountOfMoney1()));
//                    listDataFieldsTemplate.put("amountInWords", result.getAmountInWords());
//                    listDataFieldsTemplate.put("currencyId", result.getCurrencyId());
//                    listDataFieldsTemplate.put("currencyLocalId", result.getCurrencyLocalId());
//
//                    for (Map<String, Object> account : listAccount) {
//                        if (dto.getDebitAcct().equals(Long.valueOf(account.get("id").toString()))) {
//                            map.put("debitAcct", account.get("account_code"));
//                        }
//                        if (dto.getCreditAcct().equals(Long.valueOf(account.get("id").toString()))) {
//                            map.put("creditAcct", account.get("account_code"));
//                        }
//                    }
//                    return map;
//                })
//                .collect(Collectors.toList());
//
//
//        return listByGlTransHeaderIdExport(cid, uid, file, resultMapList, listDataFieldsTemplate, type);
//    }

    public ResponseEntity listByGlTransHeaderIdExport(Long cid, String uid, MultipartFile file, List<Map<String, Object>> resultMapList, Map<String, Object> listDataFieldsTemplate, String type) throws Exception {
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

        List<Map<String, Object>> listResult = resultMapList;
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


        listHeader.add(new ExcelHeader("description", ConstantsAccounting.getLocalisedText("description")));
        listHeader.add(new ExcelHeader("transactionAmount", ConstantsAccounting.getLocalisedText("transaction-amount")));
        listHeader.add(new ExcelHeader("localAmount", ConstantsAccounting.getLocalisedText("local-amount")));
        listHeader.add(new ExcelHeader("creditAcct", ConstantsAccounting.getLocalisedText("credit-acct")));
        listHeader.add(new ExcelHeader("debitAcct", ConstantsAccounting.getLocalisedText("debit-acct")));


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

//    public Object ExportListGL(Long cid, String uid, String attachment, MultipartFile file, String type) throws Exception {
//        attachment = attachment.replaceAll("[\\[\\]\\s]", "");
//        String[] parts = attachment.split(",");
//
//        List<Long> ids = Arrays.stream(parts)
//                .map(Long::parseLong)
//                .collect(Collectors.toList());
//
//        if (ids == null || ids.isEmpty()) {
//            throw new BusinessException("id-not-found");
//        }
//
//        var result = repo.exportListGL(cid, ids);
//        var listTransactionType = repo.findAllTransactionTypeByCompanyId(cid);
//        var listCurrency = repo.findAllCurrencyByCompanyId(cid);
//        List<Map<String, Object>> modifiedResult = new ArrayList<>();
//
//        for (Map<String, Object> objectMap : result) {
//            Map<String, Object> modifiableMap = new HashMap<>(objectMap);
//
//            Object transactionTypeId = modifiableMap.get("transactionTypeId");
//            for (Map<String, Object> t : listTransactionType) {
//                Object id = t.get("id");
//
//                if (id != null && transactionTypeId != null) {
//                    if (Long.valueOf(id.toString()).equals(Long.valueOf(transactionTypeId.toString()))) {
//                        modifiableMap.put("transactionTypeName", t.get("transaction_type_name"));
//                        break;
//                    }
//                }
//            }
//
//            Object currencyId = modifiableMap.get("currencyId");
//            for (Map<String, Object> t : listCurrency) {
//                Object id = t.get("id");
//
//                if (id != null && currencyId != null) {
//                    if (Long.valueOf(id.toString()).equals(Long.valueOf(currencyId.toString()))) {
//                        modifiableMap.put("currencyCode", t.get("currency_code"));
//                        break;
//                    }
//                }
//            }
//
//
//            Integer transactionStage = (Integer) modifiableMap.get("transactionStage");
//            if (transactionStage != null) {
//                if (transactionStage.equals(3)) {
//                    modifiableMap.put("transactionStageText", "Duyệt");
//                } else if (transactionStage.equals(2)) {
//                    modifiableMap.put("transactionStageText", "Chờ phê duyệt");
//                } else if (transactionStage.equals(1)) {
//                    modifiableMap.put("transactionStageText", "Nháp");
//                }
//            }
//
//            Integer cancelStatus = (Integer) modifiableMap.get("cancelStatus");
//            if (cancelStatus != null) {
//                if (cancelStatus.equals(0)) {
//                    modifiableMap.put("cancelStatusText", "Bình thường");
//                } else if (cancelStatus.equals(1)) {
//                    modifiableMap.put("cancelStatusText", "Huỷ");
//                } else if (cancelStatus.equals(1)) {
//                    modifiableMap.put("cancelStatusText", "Bị huỷ");
//                }
//            }
//
//            modifiedResult.add(modifiableMap);
//        }
//
//        for (int i = 0; i < result.size(); i++) {
//            result.set(i, modifiedResult.get(i));
//        }
//
//        for (Map<String, Object> map : result) {
//            if (map.containsKey("totalLocalAmount")) {
//                String totalLocalAmountStr = map.get("totalLocalAmount").toString();
//                try {
//                    BigDecimal totalValue = new BigDecimal(totalLocalAmountStr);
//                    map.put("totalLocalAmount", formatAmount(totalValue.abs()));
//                } catch (NumberFormatException e) {
//                }
//            }
//        }
//
//
//        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
//
//        return ListGLExport(cid, uid, file, listDataFieldsTemplate, result, type);
//    }

    public ResponseEntity ListGLExport(Long cid, String uid, MultipartFile file, Map<String, Object> listDataFieldsTemplate, Object result, String type) throws Exception {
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

        listHeader.add(new ExcelHeader("transactionStageText", ConstantsAccounting.getLocalisedText("transaction-stage-text"), styleAlignLeft));
        listHeader.add(new ExcelHeader("documentNumber", ConstantsAccounting.getLocalisedText("document-number"), styleAlignLeft));
        listHeader.add(new ExcelHeader("printFormatNumber", ConstantsAccounting.getLocalisedText("print-format-number"), styleAlignLeft));
        listHeader.add(new ExcelHeader("postingDate", ConstantsAccounting.getLocalisedText("posting-date"), styleAlignLeft));
        listHeader.add(new ExcelHeader("transactionTypeName", ConstantsAccounting.getLocalisedText("transaction-type-name"), styleAlignLeft));
        listHeader.add(new ExcelHeader("description", ConstantsAccounting.getLocalisedText("description"), styleAlignLeft));
        listHeader.add(new ExcelHeader("totalLocalAmount", ConstantsAccounting.getLocalisedText("total-local-amount"), styleAlignLeft));
        listHeader.add(new ExcelHeader("currencyCode", ConstantsAccounting.getLocalisedText("currency-code"), styleAlignLeft));
        listHeader.add(new ExcelHeader("cancelFromDocNumber", ConstantsAccounting.getLocalisedText("cancel-from-doc-number"), styleAlignLeft));
        listHeader.add(new ExcelHeader("cancelStatusText", ConstantsAccounting.getLocalisedText("cancel-status-text"), styleAlignLeft));
        listHeader.add(new ExcelHeader("referenceDocument", ConstantsAccounting.getLocalisedText("reference-document"), styleAlignLeft));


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

    public GLtransHeaderShareDto getDetail(Long cid, String uid, Long funcId) {
        GlTransHeader gl = repo.findByCompanyIdAndFuncIdAndCancelStatusIsNot(cid, funcId, 2).stream().findFirst().orElse(null);
        if (gl == null) {
            return null;
        }
        GLtransHeaderShareDto dto = MapperUtils.map(gl, GLtransHeaderShareDto.class);
        List<GLTransDetailShareDto> details = glTransDetailsRepo.findByCompanyIdAndGlTransHeaderIdAndStatus(cid, gl.getId(), Constants.ENTITY_ACTIVE)
                .stream()
                .map(glTransDetails -> {
                    GLTransDetailShareDto glTransDetail = MapperUtils.map(glTransDetails, GLTransDetailShareDto.class);
                    return glTransDetail;
                })
                .toList();
        dto.setDetails(details);
        return dto;
    }

    public CreateGlTransHeader getDetailShare(RequestContext requestContext, GlTransHeader gl) {
        CreateGlTransHeader dto = MapperUtils.map(gl, CreateGlTransHeader.class);
        List<GlTransDetailsDTO> details = glTransDetailsService.listByGlTransHeaderId(requestContext.getCompanyId(), gl.getId());
        dto.setItems(details);
        return dto;
    }

    public GLtransHeaderShareDto syncCancel(Long cid, String uid, GLtransHeaderShareDto payload) {
        GlTransHeader glTransHeader = repo.findById(payload.getId())
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.gl_id_not_found));
        glTransHeader.setCancelStatus(2);
        repo.save(glTransHeader);
        return MapperUtils.map(glTransHeader, GLtransHeaderShareDto.class);
    }


    /**
     * Dữ liệu điền file đính kèm Phiếu kế toán cho chứng từ GL. payload: {"rootId": id chứng từ GL}.
     * Bảng chi tiết (detailTable): mỗi dòng bút toán, dòng Nợ trước - dòng Có sau; số tiền quy đổi (local).
     */
    public Map<String, Object> actionAttachment(Long cid, String uid, Map<String, Object> payload) {
        Long rootId = org.apache.commons.collections.MapUtils.getLong(payload, "rootId", 0L);
        if (CompareUtil.compare(rootId, 0L)) {
            throw new BusinessException(Constants.ValidationCode.data_not_found);
        }
        GlTransHeader header = repo.findByCompanyIdAndId(cid, rootId)
                .orElseThrow(() -> new EntityNotFoundException(GlTransHeader.class, rootId));

        List<GlTransDetails> details = new ArrayList<>(glTransDetailsRepo.findByCompanyIdAndGlTransHeaderIdAndStatus(cid, header.getId(), Constants.ENTITY_ACTIVE));
        details.sort(Comparator
                .comparing((GlTransDetails d) -> Constants.TRANSACTION_RECORD_TYPE_DEBIT.equals(d.getRecordType()) ? 0 : 1)
                .thenComparing(GlTransDetails::getId, Comparator.nullsLast(Comparator.naturalOrder())));

        Map<Long, ErpAccountDTO> accountById = new HashMap<>();
        Set<Long> accountIds = details.stream().map(GlTransDetails::getAccountId).filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
        if (!accountIds.isEmpty()) {
            try {
                List<ErpAccountDTO> accounts = erpMdModuleService.listAccountByIds(cid, uid, accountIds);
                if (accounts != null) {
                    accounts.stream().filter(a -> a.getId() != null).forEach(a -> accountById.putIfAbsent(a.getId(), a));
                }
            } catch (Exception e) {
                log.warn("actionAttachment: failed to load accounts for cid={}", cid, e);
            }
        }

        // Bảng chi tiết bút toán. Nợ: localAmount (dương), Có: -localAmount (Có lưu âm) -> giữ dấu khi hạch toán âm
        List<Map<String, Object>> detailTable = new ArrayList<>();
        BigDecimal totalDebit = BigDecimal.ZERO;
        BigDecimal totalCredit = BigDecimal.ZERO;
        int count = 0;
        for (GlTransDetails d : details) {
            boolean isDebit = Constants.TRANSACTION_RECORD_TYPE_DEBIT.equals(d.getRecordType());
            BigDecimal local = d.getLocalAmount() != null ? d.getLocalAmount() : BigDecimal.ZERO;
            BigDecimal amount = isDebit ? local : local.negate();
            ErpAccountDTO account = accountById.get(d.getAccountId());
            String code = account != null ? Objects.toString(account.getAccountCode(), "") : Objects.toString(d.getAccountId(), "");
            String name = account != null ? Objects.toString(account.getAccountName(), "") : "";

            Map<String, Object> row = new HashMap<>();
            row.put("count", ++count);
            row.put("accountCode", code);
            row.put("accountName", name);
            row.put("account", name.isEmpty() ? code : code + " - " + name);
            row.put("accountType", account != null ? accountTypeName(account.getAccountType()) : "");
            row.put("reconAccountType", account != null ? reconAccountTypeName(account.getReconAccountType()) : "");
            row.put("description", Objects.toString(d.getDescription(), ""));
            row.put("recordType", isDebit ? "Nợ" : "Có");
            row.put("debitAmount", isDebit ? VoucherAttachmentBuilder.formatAmount(amount) : "");
            row.put("creditAmount", isDebit ? "" : VoucherAttachmentBuilder.formatAmount(amount));
            detailTable.add(row);
            if (isDebit) {
                totalDebit = totalDebit.add(amount);
            } else {
                totalCredit = totalCredit.add(amount);
            }
        }

        // Số chứng từ gốc: chứng từ bị hủy mà chứng từ này hủy từ (cancelFromId)
        String originalDocumentNumber = "";
        if (header.getCancelFromId() != null) {
            originalDocumentNumber = repo.findByCompanyIdAndId(cid, header.getCancelFromId())
                    .map(g -> Objects.toString(g.getDocumentNumber(), ""))
                    .orElse("");
        }

        CompanyCodeDTO companyCode = voucherAttachmentBuilder.resolveCompanyCode(cid, uid, header.getCurrencyId());

        Map<String, Object> props = new HashMap<>();
        props.put("org", companyCode != null ? Objects.toString(companyCode.getCompanyName(), "") : "");
        props.put("address", companyCode != null ? Objects.toString(companyCode.getAddress(), "") : "");
        if (header.getPostingDate() != null) {
            LocalDate date = header.getPostingDate().atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate();
            props.put("day", String.format("%02d", date.getDayOfMonth()));
            props.put("month", String.format("%02d", date.getMonthValue()));
            props.put("year", String.valueOf(date.getYear()));
            props.put("postingDate", String.format("%02d/%02d/%d", date.getDayOfMonth(), date.getMonthValue(), date.getYear()));
        } else {
            props.put("day", "");
            props.put("month", "");
            props.put("year", "");
            props.put("postingDate", "");
        }
        props.put("documentNumber", Objects.toString(header.getDocumentNumber(), ""));
        props.put("originalDocumentNumber", originalDocumentNumber);
        props.put("exchangeRate", header.getExchangeRate() != null ? VoucherAttachmentBuilder.formatAmount(header.getExchangeRate()) : "");
        props.put("description", Objects.toString(header.getDescription(), ""));
        props.put("detailTable", detailTable);
        props.put("totalDebit", VoucherAttachmentBuilder.formatAmount(totalDebit));
        props.put("totalCredit", VoucherAttachmentBuilder.formatAmount(totalCredit));
        props.put("amountInWords", NumberToVietnameseWords.convert(totalDebit.abs()));
        return props;
    }

    // Loại tài khoản theo Constants.ACCOUNT_TYPE_* của erp-accounting
    private static String accountTypeName(Integer accountType) {
        if (accountType == null) {
            return "";
        }
        return switch (accountType) {
            case 1 -> "Doanh thu/Chi phí";
            case 2 -> "Bảng cân đối kế toán";
            case 3 -> "Khoản mục chi phí";
            case 4 -> "Tiền";
            default -> "";
        };
    }

    // Loại tài khoản đối chiếu theo Constants.RECON_ACCOUNT_TYPE
    private static String reconAccountTypeName(Integer reconAccountType) {
        if (reconAccountType == null) {
            return "";
        }
        return switch (reconAccountType) {
            case 1 -> "Tài sản";
            case 2 -> "Khách hàng";
            case 3 -> "Nhà cung cấp";
            case 4 -> "Tài khoản";
            case 5 -> "Tài khoản thường";
            default -> "";
        };
    }

    public static class NumberToVietnameseWords {

        private static final String[] UNITS = {"", "Một", "Hai", "Ba", "Bốn", "Năm", "Sáu", "Bảy", "Tám", "Chín"};
        private static final String[] TEENS = {"Mười", "Mười Một", "Mười Hai", "Mười Ba", "Mười Bốn", "Mười Lăm", "Mười Sáu", "Mười Bảy", "Mười Tám", "Mười Chín"};
        private static final String[] TENS = {"", "", "Hai Mươi", "Ba Mươi", "Bốn Mươi", "Năm Mươi", "Sáu Mươi", "Bảy Mươi", "Tám Mươi", "Chín Mươi"};
        private static final String[] BIG_UNITS = {"", "Nghìn", "Triệu", "Tỷ"};

        public static String convert(BigDecimal number) {
            if (number.compareTo(BigDecimal.ZERO) == 0) return "Không";
            if (number.compareTo(BigDecimal.ZERO) < 0) return "Âm " + convert(number.abs());

            StringBuilder words = new StringBuilder();
            int bigUnitIndex = 0;

            BigDecimal thousand = BigDecimal.valueOf(1000);
            while (number.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal n = number.remainder(thousand);
                number = number.divideToIntegralValue(thousand);

                if (n.compareTo(BigDecimal.ZERO) != 0) {
                    StringBuilder part = new StringBuilder();
                    int nInt = n.intValue();
                    if (nInt >= 100) {
                        part.append(UNITS[nInt / 100]).append(" Trăm ");
                        nInt %= 100;
                    }
                    if (nInt >= 20) {
                        part.append(TENS[nInt / 10]);
                        if (nInt % 10 != 0) {
                            part.append(" ").append(UNITS[nInt % 10]);
                        }
                    } else if (nInt >= 10) {
                        part.append(TEENS[nInt - 10]);
                    } else if (nInt > 0) {
                        part.append(UNITS[nInt]);
                    }
                    words.insert(0, part.append(" ").append(BIG_UNITS[bigUnitIndex]).append(" "));
                }
                bigUnitIndex++;
            }

            return words.toString().trim();
        }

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

    public List<GlTransHeaderDTO> findAll(Long cid) {

        var result = new ArrayList<GlTransHeaderDTO>();

        var listTransactionHeader = repo.findAllByCompanyId(cid);

        for (var item : listTransactionHeader) {
            result.add(item.toDTO());
        }

        return result;

    }

    public GlTransHeaderDTO changeStatus(Long cid, String uid, Long id, String state) {
        GlTransHeader courseHeader = repo.findById(id)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.transaction_header_not_found));
        courseHeader.setState(state);
        courseHeader.setUpdateBy(uid);
        return GlTransHeader.toDTO(repo.save(courseHeader));
    }

    @Transactional
    public GlTransHeader sendRequest(Long cid, Long id, String uid, Integer state, GlTransHeaderDTO req, Set<String> include) {
        GlTransHeader form = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(GlTransHeader.class, id));
        try {
            if (cid.equals(properties.getCid()) && form.getDocumentNumber() != null) {
                var listTransactionItem = glTransDetailsRepo.findAllByCompanyIdAndGlTransHeaderIdAndStatusOrderByDescriptionAscRecordTypeAsc(cid, form.getId(), Constants.ENTITY_ACTIVE);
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
        if (Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
            workflowService.cancelRequest(RequestContext.of(cid, uid), form.getId(), "gl_trans_header", form.getType());
            form.setTransactionStage(state);
            treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.GL.v(), form.getId(), Constants.TRANSACTION_HEADER_STATUS.reject.v());
            repo.save(form);
            return form;
        }
        startProcess(cid, uid, form, req.getLocale());
        form.setTransactionStage(state);
        repo.save(form);
        return form;
    }

    public List<GlTransHeader> sendRequest(Long cid, String uid, List<CreateMultiApTransHeaderWfDTO> request, String locale) {
        List<GlTransHeader> glTransHeaders = request.stream()
                .map(dto -> {
                    GlTransHeader form = repo.findByCompanyIdAndId(cid, dto.getHeaderId())
                            .orElseThrow(() -> new EntityNotFoundException(ApTransHeader.class, dto.getHeaderId()));
                    if (Objects.equals(dto.getState(), Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
                        workflowService.cancelRequest(RequestContext.of(cid, uid), form.getId(), "gl_trans_header", form.getType());
                        form.setTransactionStage(dto.getState());
                        treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.GL.v(), form.getId(), Constants.TRANSACTION_HEADER_STATUS.reject.v());
                        return form;
                    }
                    startProcess(cid, uid, form, locale);
                    form.setTransactionStage(dto.getState());
                    //tích hợp với FM Service để check ngân sách và các điều kiện kiểm soát
                    try {
                        if (cid.equals(properties.getCid()) && form.getDocumentNumber() != null) {
                            var listTransactionItem = glTransDetailsRepo.findAllByCompanyIdAndGlTransHeaderIdAndStatusOrderByDescriptionAscRecordTypeAsc(cid, form.getId(), Constants.ENTITY_ACTIVE);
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
                    return form;
                })
                .collect(Collectors.toCollection(ArrayList::new));

        return repo.saveAll(glTransHeaders);
    }


    private void startProcess(Long cid, String uid, GlTransHeader glTransHeader, String locale) {
        String entityName = Pattern.compile("(?=\\p{Upper})").splitAsStream(GlTransHeader.class.getSimpleName()).map(String::toLowerCase).collect(Collectors.joining("_"));
        RequestContext requestContext = RequestContext.of(cid, uid);
        Map<String, Object> variables = com.xdp.erp.accounting.utils.MapUtils.processMapperData(JsonObject.mapFrom(glTransHeader).getMap());
        workflowService.startRequest(requestContext, glTransHeader.getId(), "gl_trans_header", glTransHeader.getType(), Constants.CLASS_NAME.GL.v(), variables);
        treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.GL.v(), glTransHeader.getId(), Constants.TRANSACTION_HEADER_STATUS.waiting.v());
    }

    // No @Transactional here: each rootId must commit/rollback independently (see finishRequest's
    // REQUIRES_NEW), so this method must not hold an outer transaction spanning the whole batch.
    public Map<String, Object> finishRequestMulti(Long cid, String uid, List<Long> rootIds, Integer state) {
        List<Long> successRootIds = new ArrayList<>();
        List<Map<String, Object>> failedItems = new ArrayList<>();

        // Go through the Spring proxy (not a plain `this` call) so finishRequest's own
        // @Transactional(REQUIRES_NEW) actually applies per item.
        GlTransHeaderService self = applicationContext.getBean(GlTransHeaderService.class);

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
    // unit of work — AccountHistory creation and the header state change must commit or roll back
    // together, and one item's failure must never affect another item's already-committed transaction.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void finishRequest(Long cid, String uid, Map<String, Object> payload, Integer state) {
        log.info("---> GL.finishRequest() ---> payload: {}", payload);
        Long rootId = MapUtils.getLong(payload, "rootId", 0L);
        Long processInstanceId = MapUtils.getLong(payload, "processInstanceId", 0L);
        if (CompareUtil.compare(rootId, 0L) && CompareUtil.compare(processInstanceId, 0L)) {
            throw new BusinessException(Constants.ValidationCode.invalid_workflow);
        }
        GlTransHeader form = repo.findByCompanyIdAndId(cid, rootId).orElseThrow(() -> new EntityNotFoundException(GlTransHeader.class, rootId));
        form.setTransactionStage(state);
        if (Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            try {
                form.setApprovedBy(uid);
                form.setApprovedDate(Instant.now());

                form.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());

                if (Objects.equals(form.getCancelStatus(), CANCEL) && form.getCancelFromId() != null) {
                    repo.findByCompanyIdAndId(cid, form.getCancelFromId()).ifPresent(rootGl -> {
                        rootGl.setCancelStatus(CANCELED);
                        rootGl.setCancelFromId(form.getId());
                        rootGl.setUpdateBy(uid);
                        repo.save(rootGl);
                    });
                    treasuryPaymentService.markCanceled(cid, uid, Constants.CLASS_NAME.GL.v(), form.getCancelFromId(), form.getId());
                }

                var period = erpMdModuleService.getPeriod(cid, uid, form.getPeriodId());
                form.setFiscalYearId(period.getFiscalYearId());
                //update AccountHistory

                var listTransactionItem = glTransDetailsRepo.findAllByCompanyIdAndGlTransHeaderIdAndStatusOrderByDescriptionAscRecordTypeAsc(cid, form.getId(), Constants.ENTITY_ACTIVE);

                //Auto doi ung
                if (isOffBalanceTransaction(form)) {
                    // Bút toán ngoại bảng: 1..N dòng, không có vế đối ứng thật —
                    // checkAndCreateOffsettingDocument đã handle case này (mỗi dòng lưu thẳng 1 offsetting_account_item
                    // riêng), không dùng autoOffsettingDocument (luôn cố ghép cặp Nợ/Có theo số dòng, sai với ngoại bảng).
                    try {
                        offsettingAccountService.checkAndCreateOffsettingDocument(cid, uid, List.of(form.getId()));
                    } catch (Exception e) {
                        log.error("Error auto offsetting document for glTransHeaderId: {} , error: {}", form.getId(), e.getMessage());
                    }
                } else if (listTransactionItem.stream().filter(o -> o.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)).count() == 1 || listTransactionItem.stream().filter(o -> o.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)).count() == 1) {
                    offsettingAccountService.autoOffsettingDocument(cid, uid, Arrays.asList(form.getId()));
                }

                // Pre-acquire every AccountHistory lock this transaction will need, in one fixed
                // ascending order, before touching any of them below. This is what prevents a deadlock
                // between two concurrent finishRequest calls whose detail lines reference the same
                // accounts in a different order.
                Set<Long> historyLockKeys = new TreeSet<>();
                for (var item : listTransactionItem) {
                    historyLockKeys.add(accountHistoryLockService.glKey(cid, item.getAccountId()));
                }
                accountHistoryLockService.acquireAll(historyLockKeys);

                for (var item : listTransactionItem) {

                    //Save account history
                    AccountHistoryDTO dto = new AccountHistoryDTO();
                    dto.setAccountId(item.getAccountId());
                    dto.setPeriodId(form.getPeriodId());

                    if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                        dto.setDebitAmount(item.getLocalAmount());
                        dto.setCreditAmount(BigDecimal.ZERO);
                    }

                    if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                        dto.setCreditAmount(item.getLocalAmount());
                        dto.setDebitAmount(BigDecimal.ZERO);
                    }

                    accountHistoryService.create(cid, uid, dto);
                }
            } catch (Exception e) {
                log.error("Error while creating integrated transaction request: {}", e.getMessage(), e);
                // Must rethrow: this block mutates form's approval state and creates AccountHistory rows.
                // Swallowing the error here would let repo.save(form) below persist the header as
                // approved even though the AccountHistory update never completed.
                throw (e instanceof RuntimeException re) ? re : new BusinessException(e.getMessage());
            }
        }
        try {
            if (cid.equals(properties.getCid()) && form.getDocumentNumber() != null) {
                Integer fmSate = MapStateFM.mapPRState(form.getTransactionStage());
                if (fmSate != null) {
                    shareTransactionAPI.changeStatusBy(RequestContext.of(cid, uid), SOURCE, "GL_" + form.getDocumentNumber(), fmSate);
                }
            }
        } catch (Exception e) {
            log.error("Error sysn state: {} to fm {} ", form.getTransactionStage(), e.getMessage());
        }
        log.info("---> GL.finishRequest() ---> state: {}", state);
        log.info("---> GL.finishRequest() ---> form: {}", form);
        repo.save(form);
        treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.GL.v(), form.getId(), form.getTransactionStage());
        IntegrationService integrationService = StaticContextAccessor.getBean(IntegrationService.class);
        integrationService.syncCo(RequestContext.of(cid, uid), "CO", form);
    }

    @Transactional(readOnly = true)
    public void mirageRequest(RequestContext context, Long id) {
        GlTransHeader exist = findById(context, id);
        StaticContextAccessor.getBean(IntegrationService.class).syncCo(context, "CO", exist);
    }

    @Transactional(readOnly = true)
    public GlTransHeader findById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(GlTransHeader.class, id));
    }


    public List<Map<String, Object>> findByAccountPrepayment(Long cid, String uid, GlTransDetailsDTO detailsDTO, String search) {
        Integer type = detailsDTO.getRecordType();
        Long accountId = detailsDTO.getAccountId();
        return repo.searchByTransDetail(cid, type, accountId, search);
    }

    public TaskCountResponse countTask(RequestContext context) {
        return repo.countTaskSummary(context.getCompanyId(), context.getRequester());
    }

    public PrintDebitAndCreditDTO PrintDebitAndCredit(Long cid, String uid, Long id) {
        Map<String, Object> result = repo.findPrintDebit(cid, id);

        if (ObjectUtils.isEmpty(result)) {
            throw new BusinessException(Constants.ValidationCode.data_not_found);
        }

        result = MapperUtils.underscoreToCamelcase(result);
        PrintDebitAndCreditDTO printDebtDTO = MapperUtils.map(result, PrintDebitAndCreditDTO.class);

        // PrintDebitAndCreditDTO printDebtDTO = mapToPrintDebtDTO(result);
        Long localCurrencyId = repo.findLocalCurrencyIdByGlTransHeaderId(id, cid);
        printDebtDTO.setCurrencyLocalId(localCurrencyId);

        String accountCode = MapUtils.getString(result, "accountCode", StringUtils.EMPTY);
        String currencyName = repo.findCurrencyByIdAndCompanyId(printDebtDTO.getCurrencyId(), cid);
        BigDecimal money = BigDecimal.ZERO;
        if (ObjectUtils.isNotEmpty(accountCode)) {
            money = glTransDetailsRepo.findAllTransactionAmountByGlTransHeaderIdAndStatus(printDebtDTO.getId(), accountCode, cid, Constants.ENTITY_ACTIVE);
            if (ObjectUtils.isNotEmpty(money) && money.compareTo(BigDecimal.ZERO) < 0) {
                money = money.multiply(BigDecimal.valueOf(-1));
            }
        }

        /*if (accountCode == null) {
            money = BigDecimal.valueOf(0);
        } else {
            money = glTransDetailsRepo.findAllTransactionAmountByGlTransHeaderIdAndStatus(printDebtDTO.getId(), accountCode, cid, Constants.ENTITY_ACTIVE);
            if (money.compareTo(BigDecimal.ZERO) < 0) {
                money = money.multiply(BigDecimal.valueOf(-1));
            }
        }*/
        printDebtDTO.setAmountOfMoney1(money);
        printDebtDTO.setAmountInWords(NumberToVietnameseWords.convert(money) + " " + currencyName);
        if (printDebtDTO.getAccountCode() != null && !printDebtDTO.getAccountCode().isEmpty()) {
            Long bankAccountId = repo.findBankAccountIdByAccountCode(printDebtDTO.getAccountCode(), cid);
            String bankName = repo.findBankNameByAccountCode(printDebtDTO.getAccountCode(), cid);
            printDebtDTO.setBankAccountId(bankAccountId);
            printDebtDTO.setBankName(bankName);
        }

        List<OffsettingAccountItem> offsettingAccountItemPrintDTO = offsettingItemRepo.findAllByTransHeaderIdAndCompanyIdAndStatus(id, cid, Constants.ENTITY_ACTIVE);
        List<OffsettingAccountItemPrintDTO> list = MapperUtils.map(offsettingAccountItemPrintDTO, OffsettingAccountItemPrintDTO.class);
        for (OffsettingAccountItemPrintDTO dto : list) {
            if (dto.getPostingType() == 1 || dto.getPostingType() == 2) {
                dto.setAmountOfMoney2(dto.getTransactionAmount());
                dto.setAmountOfMoney3(dto.getLocalAmount());
            }
            if (dto.getPostingType() == 3) {
                BigDecimal transactionAmount = dto.getTransactionAmount();
                BigDecimal negativeAmount = transactionAmount.multiply(BigDecimal.valueOf(-1));
                dto.setAmountOfMoney2(negativeAmount);
                dto.setAmountOfMoney3(dto.getLocalAmount());
            }
        }
        printDebtDTO.setOffsettingAccountItemPrintDTO(list);

        return printDebtDTO;
    }


}

