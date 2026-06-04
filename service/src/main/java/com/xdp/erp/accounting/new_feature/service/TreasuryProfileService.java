package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.new_feature.constant.SequenceCode;
import com.xdp.erp.accounting.new_feature.dto.TreasuryInterestDTO;
import com.xdp.erp.accounting.model.WorkflowConfig;
import com.xdp.erp.accounting.new_feature.dto.TreasuryProfileDTO;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryProfileFilter;
import com.xdp.erp.accounting.new_feature.model.TreasuryInterest;
import com.xdp.erp.accounting.new_feature.model.TreasuryProfile;
import com.xdp.erp.accounting.new_feature.repo.TreasuryInterestRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryProfileRepo;
import com.xdp.erp.accounting.repo.WorkflowConfigRepo;
import com.xdp.erp.accounting.service.ErpMdModuleService;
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

import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryProfileService {

    private final TreasuryProfileRepo treasuryProfileRepo;
    private final WorkflowService workflowService;
    private final WorkflowConfigRepo workflowConfigRepo;
    private final TreasuryInterestRepo treasuryInterestRepo;

    private final TreasuryForecastService treasuryForecastService;
    private final SequenceService sequenceService;
    private final ErpMdModuleService erpMdModuleService;


    @Transactional
    public TreasuryProfileDTO create(Long cid, String uid, TreasuryProfileDTO headerDTO) {
        validateCreateRequest(headerDTO);
        TreasuryProfile header = createHeader(cid, uid, headerDTO);
        List<TreasuryInterest> interests = processInterest(cid, uid, headerDTO);
        TreasuryProfileDTO result = TreasuryProfile.toDTO(header);
        result.setTreasuryInterests(TreasuryInterest.toDTOList(interests));
        return result;
    }

    @Transactional
    public TreasuryProfileDTO update(Long cid, String uid, TreasuryProfileDTO headerDTO) {
        validateUpdateRequest(headerDTO);
        TreasuryProfile header = getHeader(headerDTO.getId());
        updateHeader(cid, uid, header, headerDTO);
        // Update interest
        List<TreasuryInterest> interests = processInterest(cid, uid, headerDTO);
        reGenerateForecast(cid, uid, header);
        TreasuryProfileDTO result = TreasuryProfile.toDTO(header);
        result.setTreasuryInterests(TreasuryInterest.toDTOList(interests));
        return result;
    }

    public Page<Map<String, Object>> search(TreasuryProfileFilter filter, Pageable pageable){
        filter.normalize();
        return treasuryProfileRepo.search(filter, pageable);
    }

    public TreasuryProfileDTO getDetail(Long id) {
        TreasuryProfile header = getHeader(id);
        List<TreasuryInterest> interest = getInterestsByProfileId(id);
        TreasuryProfileDTO result = TreasuryProfile.toDTO(header);
        result.setTreasuryInterests(TreasuryInterest.toDTOList(interest));
        Map<String, Object> workflowConfig = new HashMap<>();
        workflowConfig.put("refType", Constants.CLASS_NAME.TREASURY_PROFILE.v());
        workflowConfig.put("refApp", Constants.APP_NAME);
        workflowConfig.put("refEntity", "treasury_profile");
        workflowConfig.put("refId", id);
        result.setWorkflowConfig(workflowConfig);
        return result;
    }

    @Transactional
    public TreasuryProfileDTO delete(Long cid, String uid, Long id) {
        log.info("delete treasury profile header cid={}, uid={}", cid, uid);
        // delete header
        TreasuryProfile header = getHeader(id);
        softDelete(uid, header);
        TreasuryProfile savedHeader = treasuryProfileRepo.save(header);
        return TreasuryProfile.toDTO(savedHeader);
    }

    @Transactional
    public TreasuryProfile sendRequest(Long cid, Long id, String uid, Integer state,
                                       TreasuryProfileDTO req, Set<String> include) {
        // ? include TODO
        TreasuryProfile form = treasuryProfileRepo.findByCompanyIdAndId(cid, id).
                orElseThrow(() -> new EntityNotFoundException(TreasuryProfile.class, id));
        if (Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
            workflowService.cancelRequest(RequestContext.of(cid, uid), form.getId(), "treasury_profile", form.getType());
            form.setTreasuryProfileState(state);
            treasuryProfileRepo.save(form);
            return form;
        }
        startProcess(cid, uid, form, req.getLocale());
        form.setTreasuryProfileState(state);
        treasuryProfileRepo.save(form);
        return form;
    }

//    public Long getByProcessInstance(Long cid, String uid, Long processInstanceId) {
//        log.info("get treasury profile cid={}, uid={}", cid, uid);
//        return treasuryProfileRepo.findByCompanyIdAndProcessInstanceId(cid, processInstanceId)
//                .map(TreasuryProfile::getId)
//                .orElse(null);
//    }

    public TaskCountResponse countTask(RequestContext context) {
        return treasuryProfileRepo.countTaskSummary(context.getCompanyId(), context.getRequester());
    }

    @Transactional
    public void finishRequest(Long cid, String uid, Map<String, Object> payload, Integer state) {
        // ? uid TODO
        Long rootId = MapUtils.getLong(payload, "rootId", 0L);
        Long processInstanceId = MapUtils.getLong(payload, "processInstanceId", 0L);
        if (CompareUtil.compare(rootId, 0L) && CompareUtil.compare(processInstanceId, 0L)) {
            throw new BusinessException("invalid-workflow");
        }
        TreasuryProfile form = treasuryProfileRepo
                .findByCompanyIdAndId(cid, rootId)
                .orElseThrow(() -> new EntityNotFoundException(TreasuryProfile.class, rootId));
        form.setTreasuryProfileState(state);
        // gen forecast
        treasuryForecastService.generate(cid, uid, form.getId());
    }

    private void validateUpdateRequest(TreasuryProfileDTO headerDTO) {

        if (headerDTO == null) {
            throw new BusinessException("TreasuryProfileHeader is required");
        }

        if (headerDTO.getId() == null) {
            throw new BusinessException("TreasuryProfileHeader id is required");
        }

        if (headerDTO.getTreasuryInterests() == null || headerDTO.getTreasuryInterests().isEmpty()) {
            throw new BusinessException("TreasuryInterests is required");
        }

    }

    private void validateCreateRequest(TreasuryProfileDTO headerDTO) {
        if (headerDTO == null) {
            throw new BusinessException("TreasuryProfileHeader is required");
        }
        if (headerDTO.getTreasuryInterests() == null || headerDTO.getTreasuryInterests().isEmpty()) {
            throw new BusinessException("TreasuryInterests is required");
        }
    }

    private TreasuryProfile getHeader(Long id) {
        return treasuryProfileRepo.findById(id)
                .orElseThrow(() ->
                        new BusinessException("TreasuryProfileHeader not found")
                );
    }

    private void updateHeader(Long cid, String uid, TreasuryProfile header, TreasuryProfileDTO headerDTO) {
        if (Objects.equals(header.getTreasuryProfileState(), Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            throw new BusinessException("Invalid treasury profile state");
        }
        header.updateFromDTO(cid, uid, headerDTO);
        treasuryProfileRepo.save(header);
    }

    private void softDelete(String uid, XDPBasePersistModel<?> entity) {
        entity.setStatus(Constants.ENTITY_INACTIVE);
        entity.setUpdateBy(uid);
        entity.setModifiedDate(Instant.now());
    }

    private TreasuryProfile createHeader(Long cid, String uid, TreasuryProfileDTO headerDTO) {
        TreasuryProfile header = TreasuryProfile.of(cid, uid, headerDTO);
        header.setType("TREASURY_PROFILE");
        header.setTreasuryProfileState(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        header.setCode(sequenceService.nextTreasuryProfileCode(cid, SequenceCode.TREASURY_PROFILE));
        // ? documentNumber TODO
        header = treasuryProfileRepo.save(header);
        headerDTO.setId(header.getId());
        return header;
    }

    private List<TreasuryInterest> processInterest(Long cid, String uid, TreasuryProfileDTO headerDTO) {
        // Lấy danh sách interest cũ
        List<TreasuryInterest> oldInterests = treasuryInterestRepo
                .findByTreasuryProfileIdOrderByEffectiveDateAsc(headerDTO.getId());
        // Map id -> TreasuryInterest
        Map<Long, TreasuryInterest> oldDetailsMap = new java.util.HashMap<>();
        for (TreasuryInterest t : oldInterests) {
            oldDetailsMap.put(t.getId(), t);
        }
        List<TreasuryInterestDTO> treasuryInterests = headerDTO.getTreasuryInterests();
        List<TreasuryInterest> detailsListSave = new ArrayList<>();
        for (TreasuryInterestDTO interestDTO : treasuryInterests) {
            if (interestDTO.getId() != null && oldDetailsMap.containsKey(interestDTO.getId())) {
                // Update bản ghi cũ
                TreasuryInterest interest = oldDetailsMap.get(interestDTO.getId());
                interest.updateFromDTO(cid, uid, interestDTO);
                detailsListSave.add(interest);
            }else {
                // Thêm mới
                TreasuryInterest interest = TreasuryInterest.of(cid, uid, interestDTO);
                interest.setTreasuryProfileId(headerDTO.getId());
                detailsListSave.add(interest);
            }
        }

        return treasuryInterestRepo.saveAll(detailsListSave);
    }

    private List<TreasuryInterest> getInterestsByProfileId(Long id) {
        List<TreasuryInterest> interests = treasuryInterestRepo.findByTreasuryProfileIdOrderByEffectiveDateAsc(id);
        if (interests == null || interests.isEmpty()) {
            throw new EntityNotFoundException(TreasuryInterest.class, id);
        }
        return interests;
    }

    private void reGenerateForecast(Long cid, String uid, TreasuryProfile header){
        if (Objects.equals(header.getTreasuryProfileState(), Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            treasuryForecastService.reGenerate(cid, uid, header.getId());
        }
    }

    private void startProcess(Long cid, String uid, TreasuryProfile treasuryProfile, String locale) {
        String entityName = Pattern.compile("(?=\\p{Upper})")
                .splitAsStream(TreasuryProfile.class.getSimpleName())
                .map(String::toLowerCase)
                .collect(Collectors.joining("_"));
        WorkflowConfig workflowConfig = workflowConfigRepo.findByCompanyIdAndEntityAndEntityTypeAndStatus(
                        cid, entityName, treasuryProfile.getType(), Constants.STATUS_ACTIVE)
                .orElseThrow(() -> new BusinessException("not-found-config-workflow"));
        String workFlowCode = workflowConfig.getWorkflowCode();
        // ? requestCode TODO
        String requestCode = treasuryProfile.getDocumentNumber();
        Map<String, Object> variables = com.xdp.erp.accounting.utils.MapUtils.processMapperData(JsonObject.mapFrom(treasuryProfile).getMap());
        workflowService.startRequest(RequestContext.of(cid, uid), treasuryProfile.getId(), entityName, treasuryProfile.getType(), Constants.CLASS_NAME.TREASURY_PROFILE.v(), variables);

    }

}
