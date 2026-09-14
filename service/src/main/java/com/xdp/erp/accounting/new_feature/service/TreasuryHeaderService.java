package com.xdp.erp.accounting.new_feature.service;


import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.CoElementDetail;
import com.xdp.erp.accounting.new_feature.dto.TreasuryDetailsDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryHeaderDTO;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDTO;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryHeaderFilter;
import com.xdp.erp.accounting.new_feature.model.TreasuryDetails;
import com.xdp.erp.accounting.new_feature.model.TreasuryHeader;
import com.xdp.erp.accounting.new_feature.repo.TreasuryDetailsRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryHeaderRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryProfileRepo;
import com.xdp.erp.accounting.repo.CoElementDetailRepo;
import com.xdp.erp.accounting.repo.CoElementRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.service.GlTransHeaderService;
import com.xdp.erp.accounting.service.SupportService;
import com.xdp.erp.accounting.share.dto.*;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.CompareUtil;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import com.xdp.md.sdk.dto.erp.PeriodDTO;
import com.xdp.workflow.sdk.service.WorkflowService;
import io.vertx.core.json.JsonObject;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.MapUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;


import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryHeaderService {

    private final TreasuryHeaderRepo treasuryHeaderRepo;
    private final TreasuryDetailsRepo treasuryDetailsRepo;
    private final CoElementRepo coElementRepo;
    private final CoElementDetailRepo coElementDetailRepo;
    private final WorkflowService workflowService;
    private final TreasuryTransactionService treasuryTransactionService;
    private final GlTransHeaderService glTransHeaderService;
    private final SupportService supportService;
    private final ErpMdModuleService erpMdModuleService;
    private final TreasuryProfileRepo treasuryProfileRepo;
    private final TreasuryPaymentService treasuryPaymentService;
    private final AccountTreasuryHistoryService accountTreasuryHistoryService;

    @Transactional
    public TreasuryHeaderDTO create(Long cid, String uid, TreasuryHeaderDTO request) {
        // create header
        validateCreateRequest(request);
        TreasuryHeader header = createHeader(cid, uid, request);
        applyPostingType(request.getTreasuryDetails(), header.getPostingType());
        // create details
        List<TreasuryDetails> details = createDetails(cid, uid, header, request);
        // save segments
        processSegments(cid, uid, request.getTreasuryDetails(), details);
        TreasuryHeaderDTO result = TreasuryHeader.toDTO(header);
        result.setTreasuryDetails(TreasuryDetails.toDTOList(details));
        // Create histories
        treasuryTransactionService.createTreasuryHistories(
                cid,
                uid,
                request.getTreasuryTransactionDTOS(),
                header.getTreasuryProfileId(),
                header.getId(),
                header.getTransDocType());

        return result;
    }

    @Transactional
    public TreasuryHeaderDTO update(Long cid, String uid, TreasuryHeaderDTO headerDTO) {
        validateUpdateRequest(headerDTO);
        TreasuryHeader oldHeader = getHeader(headerDTO.getId());
        // Update header
        TreasuryHeader newHeader = updateHeader(cid, uid, oldHeader, headerDTO);
        for (TreasuryDetailsDTO item : headerDTO.getTreasuryDetails()) {
            if (item.getId() != null) {
                coElementDetailRepo.deleteByTransactionItemId(item.getId());
                coElementRepo.deleteByTransactionItemId(item.getId());
            }
        }
        applyPostingType(headerDTO.getTreasuryDetails(), newHeader.getPostingType());
        // Update details
        List<TreasuryDetails> newDetails = processDetails(cid, uid, newHeader, headerDTO);
        processSegments(cid, uid, headerDTO.getTreasuryDetails(), newDetails);
        TreasuryHeaderDTO result = TreasuryHeader.toDTO(newHeader);
        // Update histories
        treasuryTransactionService.updateTreasuryHistories(cid,
                uid,
                headerDTO.getTreasuryTransactionDTOS(),
                headerDTO.getTreasuryProfileId(),
                headerDTO.getId(),
                headerDTO.getTransDocType());
        result.setTreasuryDetails(TreasuryDetails.toDTOList(newDetails));

        return result;
    }

    public TreasuryHeaderDTO getDetail(Long cid, String uid, Long id) {
        TreasuryHeader header = getHeader(id);
        List<TreasuryDetails> details = getDetails(id);
        TreasuryHeaderDTO dto = TreasuryHeader.toDTO(header);
        List<TreasuryDetailsDTO> detailsDTOS = TreasuryDetails.toDTOList(details);
        detailsDTOS = setSegments(detailsDTOS, cid);
        normalizedDetail(detailsDTOS);
        dto.setTreasuryDetails(detailsDTOS);
        dto.setTreasuryTransactionDTOS(treasuryTransactionService.getTransactionByTreasuryHeaderId(id, cid, uid));
        Map<String, Object> workflowConfig = getWorkflowConfig(id);
        dto.setWorkflowConfig(workflowConfig);
        return dto;
    }

    public Page<Map<String, Object>> search(Long cid, String uid, TreasuryHeaderFilter filter, Pageable pageable) {
        filter.normalize();
        return treasuryHeaderRepo.searchList(filter, cid, uid, pageable);
    }

    @Transactional
    public TreasuryHeader sendRequest(Long cid, Long id, String uid, Integer state, TreasuryHeaderDTO req, Set<String> include) {
        log.info("Send request include {}", include);
        TreasuryHeader form = treasuryHeaderRepo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(GlTransHeader.class, id));
        if (Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
            workflowService.cancelRequest(RequestContext.of(cid, uid), form.getId(), "treasury_header", form.getType());
            form.setTransactionStage(state);
            treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.TREASURY_HEADER.v(), form.getId(), Constants.TRANSACTION_HEADER_STATUS.reject.v());
            treasuryHeaderRepo.save(form);
            return form;
        }
        startProcess(cid, uid, form, req.getLocale());
        form.setTransactionStage(state);
        treasuryHeaderRepo.save(form);
        return form;
    }

    @Transactional
    public void finishRequest(Long cid, String uid, Map<String, Object> payload, Integer state) {
        log.info("---> TH.finishRequest() ---> payload: {}, uid {}", payload, uid);
        Long rootId = MapUtils.getLong(payload, "rootId", 0L);
        Long processInstanceId = MapUtils.getLong(payload, "processInstanceId", 0L);
        if (CompareUtil.compare(rootId, 0L) && CompareUtil.compare(processInstanceId, 0L)) {
            throw new BusinessException(Constants.ValidationCode.invalid_workflow);
        }
        TreasuryHeader form = treasuryHeaderRepo.findByCompanyIdAndId(cid, rootId).orElseThrow(() -> new EntityNotFoundException(TreasuryHeader.class, rootId));
        form.setTransactionStage(state);
        treasuryTransactionService.updatePaidAmountByHeaderId(cid, uid, form.getId(), form.getTreasuryProfileId());
        List<TreasuryDetails> details = getDetails(form.getId());
        GlTransHeaderDTO syncGl = createTreasuryGeneralLedger(cid, uid, form, details);
        log.info("---> TH.finishRequest() ---> syncGl");

        // Chỉ cập nhật số dư đầu kỳ/cuối kỳ theo hồ sơ vay (AccountTreasuryHistory) khi chứng từ
        // THỰC SỰ được duyệt. Nếu bị từ chối/huỷ giữa chừng (state != approved) thì không có phát sinh
        // thật nào trên tài khoản tiền -> bỏ qua, không được cộng vào lịch sử. Mirror đúng cách
        // GlTransHeaderService.finishRequest() chỉ gọi accountHistoryService.create() khi approved.
        // Trường hợp "huỷ chứng từ đã duyệt" trong hệ thống này là tạo một TreasuryHeader ghi đảo/ghi âm
        // (postingType invert/negative - xem applyPostingType()) rồi duyệt như chứng từ bình thường; khi
        // đó nó cũng đi qua nhánh approved này và tự triệt tiêu số dư đã cộng trước đó, không cần xử lý riêng.
        if (Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            updateAccountTreasuryHistory(cid, uid, form, details);
        }

        treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.TREASURY_HEADER.v(), form.getId(), form.getTransactionStage());
    }

    /**
     * Cộng phát sinh Nợ/Có của các dòng TreasuryDetails thuộc tài khoản "tiền" (accountType = 4) vào
     * AccountTreasuryHistory của hồ sơ vay/tiền gửi tương ứng, phục vụ báo cáo chi tiết thanh
     * toán vay/tiền gửi (Số dư đầu kỳ/cuối kỳ). Gom theo accountId trước khi upsert để 1 chứng từ có
     * nhiều dòng trên cùng 1 TK tiền chỉ tạo/cập nhật đúng 1 lần thay vì lặp theo từng dòng.
     */
    private void updateAccountTreasuryHistory(Long cid, String uid, TreasuryHeader form, List<TreasuryDetails> details) {
        if (form.getTreasuryProfileId() == null) {
            return;
        }

        Set<Long> cashAccountIds = erpMdModuleService
                .listAccountIds(cid, uid, String.valueOf(Constants.ACCOUNT_TYPE_CASH))
                .stream()
                .map(ErpAccountDTO::getId)
                .collect(Collectors.toSet());
        if (cashAccountIds.isEmpty()) {
            return;
        }

        // accountId -> {debitDelta, creditDelta}, cả hai không âm - đúng contract của
        // AccountTreasuryHistoryService#upsert (tự quy ước dấu khi lưu).
        Map<Long, BigDecimal[]> deltaByAccount = new HashMap<>();
        for (TreasuryDetails detail : details) {
            if (!cashAccountIds.contains(detail.getAccountId())) {
                continue;
            }
            BigDecimal[] delta = deltaByAccount.computeIfAbsent(detail.getAccountId(), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            BigDecimal amount = detail.getLocalAmount() == null ? BigDecimal.ZERO : detail.getLocalAmount().abs();
            if (Constants.TRANSACTION_RECORD_TYPE_DEBIT.equals(detail.getRecordType())) {
                delta[0] = delta[0].add(amount);
            } else {
                delta[1] = delta[1].add(amount);
            }
        }

        for (var entry : deltaByAccount.entrySet()) {
            accountTreasuryHistoryService.upsert(
                    cid, uid, form.getTreasuryProfileId(), entry.getKey(),
                    form.getPostingDate(), entry.getValue()[0], entry.getValue()[1]);
        }
    }


    public TaskCountResponse countTask(RequestContext context) {
        return treasuryHeaderRepo.countTaskSummary(context.getCompanyId(), context.getRequester());
    }

    private void validateCreateRequest(TreasuryHeaderDTO createRequest) {
        if (createRequest == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_header_is_required);
        }

        if (createRequest.getTreasuryDetails() == null || createRequest.getTreasuryDetails().isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.treasury_details_is_required);
        }

        if (createRequest.getTreasuryTransactionDTOS() == null || createRequest.getTreasuryTransactionDTOS().isEmpty()){
            throw new BusinessException(Constants.ValidationCode.treasury_transaction_dto_is_required);
        }

        if (createRequest.getTransDocType() == null){
            throw new BusinessException(Constants.ValidationCode.treasury_transaction_dto_is_required);
        }

        treasuryProfileRepo.findByIdAndStatus(createRequest.getTreasuryProfileId(), Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_not_found));

    }

    private void validateUpdateRequest(TreasuryHeaderDTO updateRequest) {
        if (updateRequest == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_header_is_required);
        }

        if (updateRequest.getTreasuryDetails() == null || updateRequest.getTreasuryDetails().isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.treasury_details_is_required);
        }

        if (updateRequest.getTreasuryTransactionDTOS() == null || updateRequest.getTreasuryTransactionDTOS().isEmpty()){
            throw new BusinessException(Constants.ValidationCode.treasury_transaction_dtos_is_required);
        }
    }

    private TreasuryHeader createHeader(Long cid, String uid, TreasuryHeaderDTO headerDTO) {
        if (headerDTO.getPostingType() == null) {
            // Chứng từ bình thường -> lưu rõ postingType = common (1), không để null
            headerDTO.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
        }
        TreasuryHeader header = TreasuryHeader.of(cid, uid, headerDTO);
        header.setType("TREASURY_HEADER");
        header.setTransactionStage(Constants.WORKFLOW_STATUS.draft.v());
        header.setStatus(Constants.ENTITY_ACTIVE);
        header.setDocumentNumber(generateCode(cid, uid, header.getPostingDate()));
        header.setFiscalYearId(getFiscalYearId(cid, uid, header.getPeriodId()));
        updateTotalAmount(header, headerDTO);
        return treasuryHeaderRepo.save(header);
    }

    private List<TreasuryDetails> createDetails(Long cid, String uid, TreasuryHeader header, TreasuryHeaderDTO dto) {
        List<TreasuryDetails> detailsListSave = new ArrayList<>();
        List<TreasuryDetailsDTO> detailsDTOs = dto.getTreasuryDetails();
        detailsDTOs. forEach(detailsDTO -> {
            TreasuryDetails treasuryDetails = TreasuryDetails.of(cid, uid, detailsDTO);
            treasuryDetails.setTransactionAmount(detailsDTO.getTransactionAmount());
            treasuryDetails.setTreasuryHeaderId(header.getId());
            detailsListSave.add(treasuryDetails);
        });
        return treasuryDetailsRepo.saveAll(detailsListSave);
    }

    private TreasuryHeader getHeader(Long id) {
        return treasuryHeaderRepo.findById(id)
                .orElseThrow(() ->
                        new BusinessException(Constants.ValidationCode.treasury_header_not_found)
                );
    }

    private List<TreasuryDetails> getDetails(Long treasuryHeaderId) {
        List<TreasuryDetails> details = treasuryDetailsRepo.findAllByTreasuryHeaderId(treasuryHeaderId);
        if (details == null || details.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.treasury_details_not_found);
        }
        return details;
    }

    private void normalizedDetail(List<TreasuryDetailsDTO> dtos){
        if(!dtos.isEmpty()){
            for(TreasuryDetailsDTO dto : dtos){
                if (dto.getRecordType() == 2){
                    dto.setBaseAmount(dto.getBaseAmount().negate());
                    dto.setTransactionAmount(dto.getTransactionAmount().negate());
                    dto.setLocalAmount(dto.getLocalAmount().negate());
                }
            }
        }
    }


    private void applyPostingType(List<TreasuryDetailsDTO> dtos, Integer postingType) {
        if (dtos == null || dtos.isEmpty()) {
            return;
        }
        for (TreasuryDetailsDTO dto : dtos) {
            if (postingType == null || postingType.equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) {
                if (Constants.TRANSACTION_RECORD_TYPE_CREDIT.equals(dto.getRecordType())) {
                    negateAmounts(dto);
                }
            } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) { //ghi dao
                if (Constants.TRANSACTION_RECORD_TYPE_DEBIT.equals(dto.getRecordType())) {
                    dto.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                    negateAmounts(dto);
                } else if (Constants.TRANSACTION_RECORD_TYPE_CREDIT.equals(dto.getRecordType())) {
                    dto.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                }
            } else if (postingType.equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am
                if (Constants.TRANSACTION_RECORD_TYPE_DEBIT.equals(dto.getRecordType())) {
                    negateAmounts(dto);
                }
            }
        }
    }

    private void negateAmounts(TreasuryDetailsDTO dto) {
        if (dto.getLocalAmount() != null) {
            dto.setLocalAmount(dto.getLocalAmount().negate());
        }
        if (dto.getBaseAmount() != null) {
            dto.setBaseAmount(dto.getBaseAmount().negate());
        }
        if (dto.getTransactionAmount() != null) {
            dto.setTransactionAmount(dto.getTransactionAmount().negate());
        }
    }

    private TreasuryHeader updateHeader(Long cid, String uid, TreasuryHeader header, TreasuryHeaderDTO headerDTO) {
        if (headerDTO.getPostingType() == null) {
            // Chứng từ bình thường -> lưu rõ postingType = common (1), không để null
            headerDTO.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
        }
        header.updateFromDTO(cid, uid, headerDTO);
        header.setFiscalYearId(getFiscalYearId(cid, uid, header.getPeriodId()));
        updateTotalAmount(header, headerDTO);
        return treasuryHeaderRepo.save(header);
    }

    private List<TreasuryDetails> processDetails(Long cid, String uid, TreasuryHeader header, TreasuryHeaderDTO headerDTO) {
        // Lấy danh sách details cũ
        List<TreasuryDetails> oldDetails = getDetails(header.getId());
        // Map id -> TreasuryDetails
        Map<Long, TreasuryDetails> oldDetailsMap = new java.util.HashMap<>();
        for (TreasuryDetails d : oldDetails) {
            oldDetailsMap.put(d.getId(), d);
        }
        Set<Long> newDetailIds = new java.util.HashSet<>();
        List<TreasuryDetails> detailsListSave = new ArrayList<>();
        for (TreasuryDetailsDTO detailsDTO : headerDTO.getTreasuryDetails()) {
            if (detailsDTO.getId() != null && oldDetailsMap.containsKey(detailsDTO.getId())) {
                // Update bản ghi cũ
                TreasuryDetails details = oldDetailsMap.get(detailsDTO.getId());
                details.updateFromDTO(cid, uid, detailsDTO);
                detailsListSave.add(details);
                newDetailIds.add(details.getId());
            } else {
                // Thêm mới
                TreasuryDetails details = TreasuryDetails.of(cid, uid, detailsDTO);
                details.setTreasuryHeaderId(header.getId());
                detailsListSave.add(details);
            }
        }

        // Xóa các bản ghi cũ không còn trong danh sách mới
        List<TreasuryDetails> detailsListDelete = new ArrayList<>();
        for (TreasuryDetails oldDetail : oldDetails) {
            if (!newDetailIds.contains(oldDetail.getId())) {
                detailsListDelete.add(oldDetail);
            }
        }
        if (!detailsListDelete.isEmpty()) {
            treasuryDetailsRepo.deleteAll(detailsListDelete);
        }
        return treasuryDetailsRepo.saveAll(detailsListSave);
    }

    private Map<String, Object> getWorkflowConfig(Long id) {
        Map<String, Object> workflowConfig = new HashMap<>();
        workflowConfig.put("refType", Constants.CLASS_NAME.TREASURY_HEADER.v());
        workflowConfig.put("refApp", Constants.APP_NAME);
        workflowConfig.put("refEntity", "treasury_header");
        workflowConfig.put("refId", id);
        return workflowConfig;
    }

    private CreateGlTransHeader buildCreateGlRequest(
            Long cid,
            TreasuryHeader header,
            List<TreasuryDetails> details
    ) {
        CreateGlTransHeader request = new CreateGlTransHeader();

        request.setDocumentNumber(header.getDocumentNumber());
        request.setDocDate(header.getDocDate());
        request.setPostingDate(header.getPostingDate());
        request.setPeriodId(header.getPeriodId());
        request.setSobId(header.getSobId());
        request.setPostingType(header.getPostingType());
        request.setTransactionStage(header.getTransactionStage());
        request.setFiscalYearId(header.getFiscalYearId());

        request.setDescription(header.getDescription());

        request.setTransactionTypeId(header.getTransactionTypeId());

        request.setCurrencyId(header.getCurrencyId());
        request.setPaymentMethod(header.getPaymentMethod());

        request.setExchangeRateType(header.getExchangeRateType());
        request.setExchangeRate(header.getExchangeRate());
        request.setExchangeRateId(header.getExchangeRateId());

        request.setFuncId(header.getId());

        request.setTaxId(header.getTaxId());

        request.setType(header.getType());
        request.setState(header.getState());

        request.setFuncType(Constants.FUNC_TYPE.TREASURY_PAYMENT.v());
        request.setModuleId(Constants.MODULE_ID.TREASURY.v());

        request.setCancelStatus(Constants.CANCEL_STATUS_NORMAL);

        // Load CoElement for build segments
        List<Long> detailIds = details.stream()
                .map(TreasuryDetails::getId)
                .filter(Objects::nonNull)
                .toList();

        List<CoElement> listCoElements = detailIds.isEmpty()
                ? Collections.emptyList()
                : coElementRepo.findByCompanyIdAndTransactionItemIdIn(cid, detailIds);

        Map<Long, CoElement> coElementMap = listCoElements.stream()
                .collect(Collectors.toMap(
                        CoElement::getTransactionItemId,
                        Function.identity()
                ));

        List<GlTransDetailsDTO> items = details.stream()
                .sorted(Comparator.comparing(TreasuryDetails::getIndexItem, Comparator.nullsLast(Integer::compareTo)))
                .map(detail -> buildGlDetail(cid, detail, coElementMap))
                .toList();

        request.setItems(items);

        return request;
    }

    private GlTransDetailsDTO buildGlDetail(
            Long cid,
            TreasuryDetails detail,
            Map<Long, CoElement> coElementMap
    ) {
        GlTransDetailsDTO item = new GlTransDetailsDTO();

        item.setAccountId(detail.getAccountId());
        item.setRecordType(detail.getRecordType());
        item.setTransactionAmount(detail.getTransactionAmount());
        item.setLocalAmount(detail.getLocalAmount());
        item.setDescription(detail.getDescription());
        item.setReferenceItemId(detail.getReferenceItemId() != null ? detail.getReferenceItemId() : detail.getId());
        item.setTaxId(detail.getTaxId());
        item.setIsTax(detail.getIsTax());
        // Build segments
        item.setSegments(buildSegments(cid, detail.getId(), coElementMap));

        return item;
    }

    private List<GlTransDetailsSegmentDTO> buildSegments(
            Long cid,
            Long transactionItemId,
            Map<Long, CoElement> coElementMap
    ) {
        CoElement coElement = coElementMap.get(transactionItemId);

        if (coElement == null || coElement.isNew()) {
            return Collections.emptyList();
        }

        List<CoElementDetail> coElementDetails = coElementDetailRepo.findByCompanyIdAndCoElementIdAndTypeAndStatus(
                                cid,
                                coElement.getId(),
                                ConstantsAccounting.CO_ELEMENT_TYPE.CO_ELEMENT.v(),
                                Constants.STATUS_ACTIVE
                        ).orElse(Collections.emptyList());

        return coElementDetails.stream()
                .map(CoElementDetail::toDTOTrans)
                .toList();
    }

    public GlTransHeaderDTO createTreasuryGeneralLedger(
            Long cid,
            String uid,
            TreasuryHeader treasuryHeader,
            List<TreasuryDetails> treasuryDetails
    ) {
        if (treasuryHeader == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_header_obj_not_found);
        }

        if (treasuryDetails == null || treasuryDetails.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.treasury_details_obj_not_found);
        }

        CreateGlTransHeader request = buildCreateGlRequest(cid, treasuryHeader, treasuryDetails);

        return glTransHeaderService.createGeneralLedgerV2(cid, uid, request);
    }

    private Long getFiscalYearId(Long cid, String uid, Long periodId) {
        PeriodDTO periodDTO = erpMdModuleService.getPeriod(cid, uid, periodId);
        if (periodDTO == null) {
            throw new BusinessException(errorMessage("period-not-found-with-id", periodId));
        }
        return periodDTO.getFiscalYearId();
    }

    private void processSegments(
            Long cid,
            String uid,
            List<TreasuryDetailsDTO> detailDTOs,
            List<TreasuryDetails> detailsSaved
    ) {
        for (int i = 0; i < detailDTOs.size(); i++) {

            TreasuryDetailsDTO item = detailDTOs.get(i);
            TreasuryDetails detail = detailsSaved.get(i);

            if (detail.getId() == null || item.getLocalAmount() == null || !hasSegment(item)) {
                continue;
            }

            CoElementDTO coElementDTO = CoElement.toDTOFromTreasuryTransactionDetailsDTO(cid, uid, item);

            CoElement coElement = CoElement.of(cid, uid, coElementDTO);

            coElement.setCompanyId(cid);
            coElement.setCreateBy(uid);
            coElement.setUpdateBy(uid);
            coElement.setStatus(Constants.ENTITY_ACTIVE);
            coElement.setTransactionItemId(detail.getId());

            coElement = coElementRepo.save(coElement);

            for (GlTransDetailsSegmentDTO segment : item.getSegments()) {
                glTransHeaderService.createCoElementDetail(
                        cid,
                        uid,
                        segment,
                        coElement
                );
            }
        }
    }

    private boolean hasSegment(TreasuryDetailsDTO item) {
        return item.getSegments() != null && !item.getSegments().isEmpty();
    }

    private List<TreasuryDetailsDTO> setSegments(
            List<TreasuryDetailsDTO> items,
            Long cid
    ) {
        if (items == null || items.isEmpty()) {
            return items;
        }

        List<TreasuryDetailsDTO> result = new ArrayList<>();

        List<Long> itemIds = items.stream()
                .map(TreasuryDetailsDTO::getId)
                .filter(Objects::nonNull)
                .toList();

        if (itemIds.isEmpty()) {
            return items;
        }

        var listCoElements = coElementRepo.findByCompanyIdAndTransactionItemIdIn(cid, itemIds);

        for (var item : items) {
            var coElement = listCoElements.stream()
                    .filter(x -> Objects.equals(
                            x.getTransactionItemId(),
                            item.getId()
                    ))
                    .findFirst()
                    .orElse(null);

            if (coElement == null || coElement.isNew()) {
                result.add(item);
                continue;
            }

            List<CoElementDetail> coElementDetails = coElementDetailRepo
                    .findByCompanyIdAndCoElementIdAndTypeAndStatus(
                            cid,
                            coElement.getId(),
                            ConstantsAccounting.CO_ELEMENT_TYPE.CO_ELEMENT.v(),
                            Constants.STATUS_ACTIVE
                    ).orElse(new ArrayList<>());

            List<GlTransDetailsSegmentDTO> coElementDetailDTOS = coElementDetails.stream()
                    .map(CoElementDetail::toDTOTrans)
                    .toList();

            result.add(TreasuryDetailsDTO.setSegment(item, coElement, coElementDetailDTOS));
        }

        return result;
    }

    private String generateCode(Long cid, String uid, Instant date) {
        return supportService.generateCode(
                cid, uid,
                ConstantsAccounting.EntityType.gl_trans_header,
                null, date
        );
    }

    private void startProcess(Long cid, String uid, TreasuryHeader treasuryHeader, String locale) {
        log.info("Start process with locacle {}", locale);
        Map<String, Object> variables = com.xdp.erp.accounting.utils.MapUtils.processMapperData(JsonObject.mapFrom(treasuryHeader).getMap());
        workflowService.startRequest(RequestContext.of(cid, uid), treasuryHeader.getId(), "treasury_header", treasuryHeader.getType(), Constants.CLASS_NAME.TREASURY_HEADER.v(), variables);
        treasuryPaymentService.changeState(cid, uid, Constants.CLASS_NAME.TREASURY_HEADER.v(), treasuryHeader.getId(), Constants.TRANSACTION_HEADER_STATUS.waiting.v());
    }

    private void updateTotalAmount(TreasuryHeader header, TreasuryHeaderDTO headerDTO){
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (TreasuryTransactionDTO transactionDTO : headerDTO.getTreasuryTransactionDTOS()) {
            totalAmount = totalAmount.add(transactionDTO.getPayAmount());
        }
        header.setTotalAmount(totalAmount);
    }

}