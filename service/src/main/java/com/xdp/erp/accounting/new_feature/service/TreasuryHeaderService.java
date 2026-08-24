package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.new_feature.dto.TreasuryDetailsDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryHeaderDTO;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.new_feature.model.TreasuryDetails;
import com.xdp.erp.accounting.new_feature.model.TreasuryHeader;
import com.xdp.erp.accounting.new_feature.repo.TreasuryDetailsRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryHeaderRepo;
import com.xdp.erp.accounting.utils.Constants;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryHeaderService {

    private final TreasuryHeaderRepo treasuryHeaderRepo;
    private final TreasuryDetailsRepo treasuryDetailsRepo;
    private final WorkflowService workflowService;
    private final TreasuryTransactionService treasuryTransactionService;

    @Transactional
    public TreasuryHeaderDTO create(Long cid, String uid, TreasuryHeaderDTO request) {
        // create header
        validateCreateRequest(request);
        TreasuryHeader header = createHeader(cid, uid, request);
        // create details
        List<TreasuryDetails> details = createDetails(cid, uid, header, request);
        TreasuryHeaderDTO result = TreasuryHeader.toDTO(header);
        result.setTreasuryDetails(TreasuryDetails.toDTOList(details));
        // Create histories
        treasuryTransactionService.createTreasuryHistories(
                cid,
                uid,
                request.getTreasuryTransactionDTOS(),
                header.getTreasuryProfileId(),
                header.getId());

        return result;
    }

    @Transactional
    public TreasuryHeaderDTO update(Long cid, String uid, TreasuryHeaderDTO headerDTO) {
        validateUpdateRequest(headerDTO);
        TreasuryHeader oldHeader = getHeader(headerDTO.getId());
        // Update header
        TreasuryHeader newHeader = updateHeader(cid, uid, oldHeader, headerDTO);
        // Update details
        List<TreasuryDetails> newDetails = processDetails(cid, uid, newHeader, headerDTO);
        TreasuryHeaderDTO result = TreasuryHeader.toDTO(newHeader);
        // Update histories
        treasuryTransactionService.updateTreasuryHistories(cid,
                uid,
                headerDTO.getTreasuryTransactionDTOS(),
                headerDTO.getTreasuryProfileId(),
                headerDTO.getId());
        result.setTreasuryDetails(TreasuryDetails.toDTOList(newDetails));

        return result;
    }

    public TreasuryHeaderDTO getDetail(Long cid, String uid, Long id) {
        TreasuryHeader header = getHeader(id);
        List<TreasuryDetails> details = getDetails(id);
        TreasuryHeaderDTO dto = TreasuryHeader.toDTO(header);
        dto.setTreasuryDetails(TreasuryDetails.toDTOList(details));
        dto.setTreasuryTransactionDTOS(treasuryTransactionService.getTransactionByTreasuryHeaderId(id, cid, uid));
        Map<String, Object> workflowConfig = getWorkflowConfig(id);
        dto.setWorkflowConfig(workflowConfig);
        return dto;
    }

    public Page<Map<String, Object>> search(Long cid, String uid, String search, String transactionTypeIds,
                                            String currencyIds, Integer statusWork, Pageable pageable) {
        // need to modify TODO
        var transactionTypeIdsToQuery = new ArrayList<Long>();
        var fromCurrencyIdsToQuery = new ArrayList<Long>();
        for (String x : transactionTypeIds.split(",")) {
            transactionTypeIdsToQuery.add(Long.parseLong(x));
        }
        for (String x : currencyIds.split(",")) {
            fromCurrencyIdsToQuery.add(Long.parseLong(x));
        }

        return treasuryHeaderRepo.search(cid, uid, search, transactionTypeIdsToQuery,
                fromCurrencyIdsToQuery, statusWork, pageable);
    }

    @Transactional
    public TreasuryHeader sendRequest(Long cid, Long id, String uid, Integer state, TreasuryHeaderDTO req, Set<String> include) {
        // include ? TODO
        TreasuryHeader form = treasuryHeaderRepo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(GlTransHeader.class, id));
        if (Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
            workflowService.cancelRequest(RequestContext.of(cid, uid), form.getId(), "treasury_header", form.getType());
            form.setTransactionStage(state);
            treasuryHeaderRepo.save(form);
            return form;
        }
        startProcess(cid, uid, form, req.getLocale());
        form.setTransactionStage(state);
        treasuryHeaderRepo.save(form);
        return form;
    }

    private void startProcess(Long cid, String uid, TreasuryHeader treasuryHeader, String locale) {
        String entityName = Pattern.compile("(?=\\p{Upper})").splitAsStream(TreasuryHeader.class.getSimpleName()).map(String::toLowerCase).collect(Collectors.joining("_"));
        Map<String, Object> variables = com.xdp.erp.accounting.utils.MapUtils.processMapperData(JsonObject.mapFrom(treasuryHeader).getMap());
        workflowService.startRequest(RequestContext.of(cid, uid), treasuryHeader.getId(), "treasury_header", treasuryHeader.getType(), Constants.CLASS_NAME.TREASURY_HEADER.v(), variables);
    }

    @Transactional
    public void finishRequest(Long cid, String uid, Map<String, Object> payload, Integer state) {
        log.info("---> TH.finishRequest() ---> payload: {}, uid {}", payload, uid);
        Long rootId = MapUtils.getLong(payload, "rootId", 0L);
        Long processInstanceId = MapUtils.getLong(payload, "processInstanceId", 0L);
        if (CompareUtil.compare(rootId, 0L) && CompareUtil.compare(processInstanceId, 0L)) {
            throw new BusinessException("invalid-workflow");
        }
        TreasuryHeader form = treasuryHeaderRepo.findByCompanyIdAndId(cid, rootId).orElseThrow(() -> new EntityNotFoundException(TreasuryHeader.class, rootId));
        form.setTransactionStage(state);
        treasuryTransactionService.updatePaidAmountByHeaderId(cid, uid, form.getId(), form.getTreasuryProfileId());
    }

//    public Long getByProcessInstance(Long cid, String uid, Long processInstanceId) {
//        return treasuryHeaderRepo.findByCompanyIdAndProcessInstanceId(cid, processInstanceId)
//                .map(TreasuryHeader::getId)
//                .orElse(null);
//    }

    public TaskCountResponse countTask(RequestContext context) {
        return treasuryHeaderRepo.countTaskSummary(context.getCompanyId(), context.getRequester());
    }

    private void validateCreateRequest(TreasuryHeaderDTO createRequest) {
        if (createRequest == null) {
            throw new BusinessException("treasury-header-is-required");
        }

        if (createRequest.getTreasuryDetails() == null || createRequest.getTreasuryDetails().isEmpty()) {
            throw new BusinessException("treasury-details-is-required");
        }
    }

    private void validateUpdateRequest(TreasuryHeaderDTO updateRequest) {
        if (updateRequest == null) {
            throw new BusinessException("treasury-header-is-required");
        }

        if (updateRequest.getTreasuryDetails() == null || updateRequest.getTreasuryDetails().isEmpty()) {
            throw new BusinessException("treasury-details-is-required");
        }
    }

    private TreasuryHeader createHeader(Long cid, String uid, TreasuryHeaderDTO headerDTO) {
        TreasuryHeader header = TreasuryHeader.of(cid, uid, headerDTO);
        header.setType("TREASURY_HEADER");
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
                        new BusinessException("treasury-header-not-found")
                );
    }

    private List<TreasuryDetails> getDetails(Long treasuryHeaderId) {
        List<TreasuryDetails> details = treasuryDetailsRepo.findAllByTreasuryHeaderId(treasuryHeaderId);
        if (details == null || details.isEmpty()) {
            throw new BusinessException("treasury-details-not-found");
        }
        return details;
    }

    private TreasuryHeader updateHeader(Long cid, String uid, TreasuryHeader header, TreasuryHeaderDTO headerDTO) {
        header.updateFromDTO(cid, uid, headerDTO);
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

}