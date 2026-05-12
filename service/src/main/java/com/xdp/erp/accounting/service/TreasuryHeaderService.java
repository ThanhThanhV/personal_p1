package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.config.FmServiceProperties;
import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.dto.TreasuryDetailsDTO;
import com.xdp.erp.accounting.dto.TreasuryHeaderDTO;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.model.TreasuryDetails;
import com.xdp.erp.accounting.model.TreasuryHeader;
import com.xdp.erp.accounting.model.WorkflowConfig;
import com.xdp.erp.accounting.repo.TreasuryDetailsRepo;
import com.xdp.erp.accounting.repo.TreasuryHeaderRepo;
import com.xdp.erp.accounting.repo.WorkflowConfigRepo;

import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.CompareUtil;
import com.xdp.workflow.sdk.service.WorkflowService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.MapUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*; 
import java.time.*;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryHeaderService {

    private final TreasuryHeaderRepo treasuryHeaderRepo;
    private final TreasuryDetailsRepo treasuryDetailsRepo;
    private final FmServiceProperties properties;
    private final WorkflowService<TreasuryHeader> workflowService;
    private final WorkflowConfigRepo workflowConfigRepo;

    @Transactional
    public TreasuryHeaderDTO create(Long cid, String uid, TreasuryHeaderDTO headerDTO) {
        TreasuryHeader header = TreasuryHeader.of(cid, uid, headerDTO);
        header.setType("TREASURY_HEADER");
        header = treasuryHeaderRepo.save(header);
        List<TreasuryDetailsDTO> detailsDTOs = headerDTO.getTreasuryDetails();
        if (detailsDTOs == null || detailsDTOs.isEmpty()) {
            return TreasuryHeader.toDTO(header);
        }
        List<TreasuryDetails> detailsListSave = new ArrayList<>();
        TreasuryHeader finalHeader = header;
        detailsDTOs. forEach(detailsDTO -> {
            TreasuryDetails treasuryDetails = TreasuryDetails.of(cid, uid, detailsDTO);
            treasuryDetails.setTransactionAmount(detailsDTO.getTransactionAmount());
            treasuryDetails.setTreasuryHeaderId(finalHeader.getId());
            detailsListSave.add(treasuryDetails);
        });
        treasuryDetailsRepo.saveAll(detailsListSave);
        return TreasuryHeader.toDTO(header);
    }

    @Transactional
    public TreasuryHeaderDTO update(Long cid, String uid, TreasuryHeaderDTO headerDTO) {
        Optional<TreasuryHeader> optHeader = treasuryHeaderRepo.findById(headerDTO.getId());
        if (optHeader.isEmpty()) {
            throw new RuntimeException("TreasuryHeader not found");
        }
        List<TreasuryDetailsDTO> detailsDTOs = headerDTO.getTreasuryDetails();
        if (detailsDTOs == null) {
            throw new RuntimeException("TreasuryDetails is required");
        }

        TreasuryHeader header = optHeader.get();
        header.updateFromDTO(cid, uid, headerDTO);
        treasuryHeaderRepo.save(header);

        // Lấy danh sách details cũ
        List<TreasuryDetails> oldDetails = treasuryDetailsRepo.findAllByTreasuryHeaderId(header.getId());
        // Map id -> TreasuryDetails
        Map<Long, TreasuryDetails> oldDetailsMap = new java.util.HashMap<>();
        for (TreasuryDetails d : oldDetails) {
            oldDetailsMap.put(d.getId(), d);
        }
        Set<Long> newDetailIds = new java.util.HashSet<>();
        List<TreasuryDetails> detailsListSave = new ArrayList<>();
        for (TreasuryDetailsDTO detailsDTO : detailsDTOs) {
            if (detailsDTO.getId() != null && oldDetailsMap.containsKey(detailsDTO.getId())) {
                // Update bản ghi cũ
                TreasuryDetails details = oldDetailsMap.get(detailsDTO.getId());
                details.setAccountId(detailsDTO.getAccountId());
                details.setDescription(detailsDTO.getDescription());
                details.setRecordType(detailsDTO.getRecordType());
                details.setTransactionAmount(detailsDTO.getTransactionAmount());
                details.setBaseAmount(detailsDTO.getBaseAmount());
                details.setLocalAmount(detailsDTO.getLocalAmount());
                details.setIsAuto(detailsDTO.getIsAuto());
                details.setIndexItem(detailsDTO.getIndexItem());
                details.setUpdateBy(uid);
                details.setModifiedDate(Instant.now());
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
        treasuryDetailsRepo.saveAll(detailsListSave);

        return TreasuryHeader.toDTO(header);
    }

    public TreasuryHeaderDTO getDetail(Long id) {
        TreasuryHeader header = treasuryHeaderRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("TreasuryHeader not found"));
        List<TreasuryDetails> details = treasuryDetailsRepo.findAllByTreasuryHeaderId(header.getId());
        TreasuryHeaderDTO dto = TreasuryHeader.toDTO(header);
        dto.setTreasuryDetails(TreasuryDetails.toDTOList(details));
        return dto;
    }

    public Page<Map<String, Object>> search(Long cid, String uid, String search, String transactionTypeIds, String currencyIds, Integer statusWork, Pageable pageable) {
        var transactionTypeIdsToQuery = new ArrayList<Long>();
        var fromCurrencyIdsToQuery = new ArrayList<Long>();
        for (String x : transactionTypeIds.split(",")) {
            transactionTypeIdsToQuery.add(Long.parseLong(x));
        }
        for (String x : currencyIds.split(",")) {
            fromCurrencyIdsToQuery.add(Long.parseLong(x));
        }

        Page<Map<String, Object>> result = treasuryHeaderRepo.search(cid, uid, search, transactionTypeIdsToQuery, fromCurrencyIdsToQuery, statusWork, pageable);
        return result;
    }

    @Transactional
    public TreasuryHeader sendRequest(Long cid, Long id, String uid, Integer state, TreasuryHeaderDTO req, Set<String> include) {
        TreasuryHeader form = treasuryHeaderRepo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(GlTransHeader.class, id));
        if (Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
            workflowService.cancelRequest(form, cid, uid);
            form.setTransactionStage(state);
            treasuryHeaderRepo.save(form);
            return form;
        }
        startProcess(cid, uid, form, req.getLocale());
        form.setTransactionStage(state);
        treasuryHeaderRepo.save(form);
        return form;
    }

    private TreasuryHeader startProcess(Long cid, String uid, TreasuryHeader divingHour, String locale) {
        String entityName = Pattern.compile("(?=\\p{Upper})").splitAsStream(TreasuryHeader.class.getSimpleName()).map(String::toLowerCase).collect(Collectors.joining("_"));
        WorkflowConfig workflowConfig = workflowConfigRepo.findByCompanyIdAndEntityAndEntityTypeAndStatus(cid, entityName, divingHour.getType(), Constants.ENTITY_ACTIVE).orElseThrow(() -> new BusinessException("not-found-config-workflow"));
        String workFlowCode = workflowConfig.getWorkflowCode();
        String requestCode = divingHour.getDocumentNumber();
        String customerName = divingHour.getType();
        return workflowService.startRequest(divingHour, cid, uid, "treasury_header", divingHour.getType(), workFlowCode, requestCode , locale);
    }

    @Transactional
    public void finishRequest(Long cid, String uid, Map<String, Object> payload, Integer state) {
        log.info("---> TH.finishRequest() ---> payload: {}", payload);
        Long rootId = MapUtils.getLong(payload, "rootId", 0L);
        Long processInstanceId = MapUtils.getLong(payload, "processInstanceId", 0L);
        if (CompareUtil.compare(rootId, 0L) && CompareUtil.compare(processInstanceId, 0L)) {
            throw new BusinessException("invalid-workflow");
        }
        TreasuryHeader form = treasuryHeaderRepo.findByCompanyIdAndIdOrProcessInstanceId(cid, rootId, processInstanceId).orElseThrow(() -> new EntityNotFoundException(TreasuryHeader.class, rootId));
        form.setTransactionStage(state);
    }

    public Long getByProcessInstance(Long cid, String uid, Long processInstanceId) {
        return treasuryHeaderRepo.findByCompanyIdAndProcessInstanceId(cid, processInstanceId)
                .map(TreasuryHeader::getId)
                .orElse(null);
    }

    public TaskCountResponse countTask(RequestContext context) {
        return treasuryHeaderRepo.countTaskSummary(context.getCompanyId(), context.getRequester());
    }
}