package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.new_feature.dto.TreasuryPaymentDTO;
import com.xdp.erp.accounting.new_feature.dto.request.CreateApTransHeaderPayment;
import com.xdp.erp.accounting.new_feature.dto.request.CreateArTransHeaderPayment;
import com.xdp.erp.accounting.new_feature.dto.request.CreateGlTransHeaderPayment;
import com.xdp.erp.accounting.new_feature.dto.request.CreateTreasuryHeaderPayment;
import com.xdp.erp.accounting.new_feature.model.TreasuryPayment;
import com.xdp.erp.accounting.new_feature.repo.TreasuryDetailsRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryHeaderRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryPaymentRepo;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.importExel.ImportModelResponse;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.service.EventPublish;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.CompareUtil;
import com.xdp.workflow.sdk.service.WorkflowService;
import io.vertx.core.json.JsonObject;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.MapUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryPaymentService {

    private final CommonErrorLogService commonErrorLogService;
    private final WorkflowService workflowService;
    private final TreasuryImportService treasuryImportService;

    private final TreasuryPaymentRepo treasuryPaymentRepo;
    private final ApTransHeaderRepo apTransHeaderRepo;
    private final ApTransDetailsRepo apTransDetailsRepo;
    private final ArTransHeaderRepo arTransHeaderRepo;
    private final ArTransDetailsRepo arTransDetailsRepo;
    private final GlTransHeaderRepo glTransHeaderRepo;
    private final GlTransDetailsRepo glTransDetailsRepo;
    private final TreasuryHeaderRepo treasuryHeaderRepo;
    private final TreasuryDetailsRepo treasuryDetailsRepo;
    private final BankTransactionLinker bankTransactionLinker;


    @Autowired
    EventPublish eventPublish;

    @Transactional
    public TreasuryPaymentDTO create(Long cid, String uid, TreasuryPaymentDTO request) {
        validateCreateRequest(request);
        TreasuryPayment header = createHeader(cid, uid, request);
        TreasuryPaymentDTO result = TreasuryPayment.toDTO(header);
        if (request.getBankTransactionId() != null) {
            bankTransactionLinker.link(cid, request.getBankTransactionId(), header.getId(), header.getTreasuryType());
            result.setBankTransactionId(request.getBankTransactionId());
        }
        return result;
    }

    @Transactional
    public TreasuryPaymentDTO update(Long cid, String uid, TreasuryPaymentDTO headerDTO) {
        validateUpdateRequest(headerDTO);
        TreasuryPayment oldHeader = getHeader(headerDTO.getId());
        TreasuryPayment newHeader = updateHeader(cid, uid, oldHeader, headerDTO);
        TreasuryPaymentDTO result = TreasuryPayment.toDTO(newHeader);
        result.setBankTransactionId(syncBankTransactionLink(cid, newHeader, headerDTO.getBankTransactionId()));
        return result;
    }

    /**
     * Cập nhật liên kết giao dịch ngân hàng khi sửa chứng từ.
     * - Không truyền bankTransactionId: giữ nguyên liên kết hiện tại (các luồng sửa khác không gửi trường này).
     * - Trùng giao dịch đang liên kết: không làm gì.
     * - Khác: trả giao dịch cũ về pool rồi liên kết giao dịch mới; liên kết lỗi thì rollback cả việc trả về pool.
     *
     * @return id giao dịch ngân hàng đang liên kết sau khi cập nhật
     */
    private Long syncBankTransactionLink(Long cid, TreasuryPayment header, Long requestedBankTransactionId) {
        Long currentBankTransactionId = bankTransactionLinker.findLinkedTransactionId(cid, header.getId());
        if (requestedBankTransactionId == null || requestedBankTransactionId.equals(currentBankTransactionId)) {
            return currentBankTransactionId;
        }
        if (currentBankTransactionId != null) {
            bankTransactionLinker.unlink(cid, header.getId());
        }
        bankTransactionLinker.link(cid, requestedBankTransactionId, header.getId(), header.getTreasuryType());
        log.info("update treasury payment bank link cid={}, treasuryPaymentId={}, bankTransactionId {} -> {}",
                cid, header.getId(), currentBankTransactionId, requestedBankTransactionId);
        return requestedBankTransactionId;
    }

    @Transactional
    public TreasuryPaymentDTO delete(Long cid, String uid, Long id) {
        if (cid == null || uid == null || id == null) {
            throw new BusinessException(Constants.ValidationCode.data_not_found);
        }

        log.info("delete treasury payment cid={}, uid={}, id={}", cid, uid, id);
        TreasuryPayment header = treasuryPaymentRepo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_payment_not_found));

        if (header.getTransactionStage() != null && !Objects.equals(header.getTransactionStage(), Constants.TRANSACTION_HEADER_STATUS.draft.v())) {
            throw new BusinessException("Chỉ được xóa chứng từ ở trạng thái nháp");
        }

        if(header.getReferenceTransaction() != null && header.getReferenceTransactionId() != null) {
            Constants.CLASS_NAME refType = Constants.CLASS_NAME.valueOf(header.getReferenceTransaction());
            switch (refType) {
                case Constants.CLASS_NAME.AP:
                    apTransHeaderRepo.deleteById((header.getReferenceTransactionId()));
                    apTransDetailsRepo.deleteByApTransHeaderId(header.getReferenceTransactionId());
                    break;
                case Constants.CLASS_NAME.AR:
                    arTransHeaderRepo.deleteById((header.getReferenceTransactionId()));
                    arTransDetailsRepo.deleteByArTransHeaderId(header.getReferenceTransactionId());
                    break;
                case Constants.CLASS_NAME.GL:
                    glTransHeaderRepo.deleteById((header.getReferenceTransactionId()));
                    glTransDetailsRepo.deleteByGlTransHeaderId(header.getReferenceTransactionId());
                    break;
                case Constants.CLASS_NAME.TREASURY_HEADER:
                    treasuryHeaderRepo.deleteById((header.getReferenceTransactionId()));
                    treasuryDetailsRepo.deleteByTreasuryHeaderId(header.getReferenceTransactionId());
                    break;
                default:
                    throw new BusinessException("Loại giao dịch tham chiếu không hợp lệ");
            }
        }

        treasuryPaymentRepo.deleteById((header.getId()));
        bankTransactionLinker.unlink(cid, id);
        return TreasuryPayment.toDTO(header);
    }

    public TreasuryPaymentDTO getDetail(Long id) {
        TreasuryPayment header = getHeader(id);
        TreasuryPaymentDTO result = TreasuryPayment.toDTO(header);
        result.setBankTransactionId(bankTransactionLinker.findLinkedTransactionId(header.getCompanyId(), header.getId()));
        result.buildConfigWorkflow();
        return result;
    }

    public Page<Map<String, Object>> search(Long cid, String uid, String search, String transactionTypeIds,
                                            String currencyIds, Integer statusWork, String typeCreate, Integer treasuryType, Integer status, Pageable pageable) {
        var transactionTypeIdsToQuery = new ArrayList<Long>();
        var fromCurrencyIdsToQuery = new ArrayList<Long>();
        var typeCreatesToQuery = new ArrayList<Integer>();
        for (String x : transactionTypeIds.split(",")) {
            transactionTypeIdsToQuery.add(Long.parseLong(x));
        }
        for (String x : currencyIds.split(",")) {
            fromCurrencyIdsToQuery.add(Long.parseLong(x));
        }
        for (String x : typeCreate.split(",")) {
            if (!x.isBlank()) typeCreatesToQuery.add(Integer.parseInt(x.trim()));
        }
        if (typeCreatesToQuery.isEmpty()) typeCreatesToQuery.add(-1);

        Integer statusToQuery = (status != null) ? status : 1;
        return treasuryPaymentRepo.search(cid, uid, search, transactionTypeIdsToQuery,
                fromCurrencyIdsToQuery, statusWork, typeCreatesToQuery, treasuryType, statusToQuery, pageable);
    }

    public Page<Map<String, Object>> searchPage(Long cid, String uid, String search, String transactionTypeIds,
                                            String currencyIds, Integer status, Pageable pageable) {
        var transactionTypeIdsToQuery = new ArrayList<Long>();
        var fromCurrencyIdsToQuery = new ArrayList<Long>();
        for (String x : transactionTypeIds.split(",")) {
            transactionTypeIdsToQuery.add(Long.parseLong(x));
        }
        for (String x : currencyIds.split(",")) {
            fromCurrencyIdsToQuery.add(Long.parseLong(x));
        }

        Integer statusToQuery = (status != null) ? status : 1;
        return treasuryPaymentRepo.searchAll(cid, uid, search, transactionTypeIdsToQuery,
                fromCurrencyIdsToQuery, statusToQuery, pageable);
    }

    @Transactional
    public TreasuryPayment sendRequest(Long cid, Long id, String uid, Integer state, TreasuryPaymentDTO req, Set<String> include) {
        TreasuryPayment form = treasuryPaymentRepo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(GlTransHeader.class, id));
        if (Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
            workflowService.cancelRequest(RequestContext.of(cid, uid), form.getId(), "treasury_payment", form.getType());
            form.setTransactionStage(state);
            treasuryPaymentRepo.save(form);
            return form;
        }
        startProcess(cid, uid, form, req.getLocale());
        form.setTransactionStage(state);
        treasuryPaymentRepo.save(form);
        return form;
    }

    private void startProcess(Long cid, String uid, TreasuryPayment treasuryPayment, String locale) {
        String entityName = Pattern.compile("(?=\\p{Upper})").splitAsStream(TreasuryPayment.class.getSimpleName()).map(String::toLowerCase).collect(Collectors.joining("_"));
        Map<String, Object> variables = com.xdp.erp.accounting.utils.MapUtils.processMapperData(JsonObject.mapFrom(treasuryPayment).getMap());
        workflowService.startRequest(RequestContext.of(cid, uid), treasuryPayment.getId(), "treasury_payment", treasuryPayment.getType(), Constants.CLASS_NAME.TREASURY_PAYMENT.v(), variables);
    }

    @Transactional
    public void finishRequest(Long cid, String uid, Map<String, Object> payload, Integer state) {
        log.info("---> TP.finishRequest() ---> payload: {}, uid {}", payload, uid);
        Long rootId = MapUtils.getLong(payload, "rootId", 0L);
        String logType = Constants.COMMON_ERR_TYPE.finish_request_treasury_payment.v();
        try {
            Long processInstanceId = MapUtils.getLong(payload, "processInstanceId", 0L);
            if (CompareUtil.compare(rootId, 0L) && CompareUtil.compare(processInstanceId, 0L)) {
                throw new BusinessException(Constants.ValidationCode.invalid_workflow);
            }
            TreasuryPayment form = treasuryPaymentRepo.findByCompanyIdAndId(cid, rootId).orElseThrow(() -> new EntityNotFoundException(TreasuryPayment.class, rootId));
            form.setTransactionStage(state);
            commonErrorLogService.afterSuccess(cid, rootId, logType);
        } catch (Exception e){
            // Create err log
            commonErrorLogService.createLog(cid, uid, logType, rootId, e);
            if (e instanceof BusinessException) {
                throw (BusinessException) e;
            }
            throw new BusinessException(Constants.ValidationCode.finish_request_failed);
        }

    }

    public TaskCountResponse countTask(RequestContext context) {
        return treasuryPaymentRepo.countTaskSummary(context.getCompanyId(), context.getRequester());
    }

    @Transactional
    public List<CreateApTransHeaderPayment> importPaymentAp(
            Long cid,
            String uid,
            List<CreateApTransHeaderPayment> requests) {

        return treasuryImportService.importPaymentAp(cid, uid, requests);
    }

    public ImportModelResponse<CreateApTransHeaderPayment> validateImportPaymentAP(
            Long cid,
            String uid,
            List<CreateApTransHeaderPayment> requests) {

        return treasuryImportService.validateImportPaymentAP(cid, uid, requests);
    }

    @Transactional
    public List<CreateArTransHeaderPayment> importPaymentAr(
            Long cid,
            String uid,
            List<CreateArTransHeaderPayment> requests) {

        return treasuryImportService.importPaymentAr(cid, uid, requests);
    }

    public ImportModelResponse<CreateArTransHeaderPayment> validateImportPaymentAR(
            Long cid,
            String uid,
            List<CreateArTransHeaderPayment> requests) {

        return treasuryImportService.validateImportPaymentAR(cid, uid, requests);
    }

    @Transactional
    public List<CreateGlTransHeaderPayment> importPaymentGl(
            Long cid,
            String uid,
            List<CreateGlTransHeaderPayment> requests) {

        return treasuryImportService.importPaymentGl(cid, uid, requests);
    }

    public ImportModelResponse<CreateGlTransHeaderPayment> validateImportPaymentGL(
            Long cid,
            String uid,
            List<CreateGlTransHeaderPayment> requests) {

        return treasuryImportService.validateImportPaymentGL(cid, uid, requests);
    }

    @Transactional
    public List<CreateTreasuryHeaderPayment> importPaymentBorrow(
            Long cid,
            String uid,
            List<CreateTreasuryHeaderPayment> requests) {

        return treasuryImportService.importPaymentBorrow(cid, uid, requests);
    }

    public ImportModelResponse<CreateTreasuryHeaderPayment> validateImportPaymentBorrow(
            Long cid,
            String uid,
            List<CreateTreasuryHeaderPayment> requests) {

        return treasuryImportService.validateImportPaymentBorrow(cid, uid, requests);
    }

    private void validateCreateRequest(TreasuryPaymentDTO createRequest) {
        if (createRequest == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_payment_is_required);
        }
    }

    private void validateUpdateRequest(TreasuryPaymentDTO updateRequest) {
        if (updateRequest == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_payment_is_required);
        }
    }

    private TreasuryPayment createHeader(Long cid, String uid, TreasuryPaymentDTO headerDTO) {
        TreasuryPayment header = TreasuryPayment.of(cid, uid, headerDTO);
        header.setType("TREASURY_HEADER");
        header.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        header.setStatus(Constants.ENTITY_ACTIVE);
        return treasuryPaymentRepo.save(header);
    }
    private TreasuryPayment getHeader(Long id) {
        return treasuryPaymentRepo.findById(id)
                .orElseThrow(() ->
                        new BusinessException(Constants.ValidationCode.treasury_payment_not_found)
                );
    }

    private TreasuryPayment updateHeader(Long cid, String uid, TreasuryPayment header, TreasuryPaymentDTO headerDTO) {
        header.updateFromDTO(cid, uid, headerDTO);
        return treasuryPaymentRepo.save(header);
    }
    public List<TreasuryPaymentDTO> syncCreate(Long cid, String uid, List<TreasuryPaymentDTO> requestList) {
        List<TreasuryPaymentDTO> resultList = new ArrayList<>();
        for (TreasuryPaymentDTO request : requestList) {
            validateCreateRequest(request);
            TreasuryPayment header = createHeader(cid, uid, request);
            TreasuryPaymentDTO result = TreasuryPayment.toDTO(header);
            resultList.add(result);
        }
        return resultList;
    }

    /**
     * @param referenceTransaction one of Constants.CLASS_NAME.AP/AR/GL/TREASURY_HEADER
     * @param referenceTransactionId id of the AP/AR/GL/TreasuryHeader record being approved
     * @param state final transState of the record being approved (approved/reject)
     */
    @Transactional
    public void changeState(Long cid, String uid, String referenceTransaction, Long referenceTransactionId, Integer state) {
        TreasuryPayment treasuryPayment = treasuryPaymentRepo
                .findByCompanyIdAndReferenceTransactionAndReferenceTransactionId(
                        cid, referenceTransaction, referenceTransactionId)
                .orElse(null);
        if (treasuryPayment == null) {
            return;
        }
        treasuryPayment.setTransactionStage(state);
        if (Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.approved.v()) && Objects.equals(treasuryPayment.getTreasuryType(), 1)) {
            Map<String, Object> data = new HashMap<>();
            data.put("baseAmount", treasuryPayment.getTransactionAmount());
            data.put("localAmount", treasuryPayment.getLocalAmount());
            data.put("effectiveDate", treasuryPayment.getPostingDate());
            eventPublish.publish(
                    "md-service-v2",
                    cid,
                    EventRequest.builder()
                            .companyId(cid)
                            .event("average-exchange-rate") // ERP_GL
                            .payload(data)
                            .build()
            );
        }
        treasuryPaymentRepo.save(treasuryPayment);
    }
}
