package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.new_feature.constant.SequenceCode;
import com.xdp.erp.accounting.new_feature.dto.*;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryProfileFilter;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryProfileHistoryFilter;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryProfileReportRequest;
import com.xdp.erp.accounting.new_feature.model.TreasuryForecast;
import com.xdp.erp.accounting.new_feature.model.TreasuryInterest;
import com.xdp.erp.accounting.new_feature.model.TreasuryProfile;
import com.xdp.erp.accounting.new_feature.model.TreasuryProfileHistory;
import com.xdp.erp.accounting.new_feature.repo.TreasuryForecastRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryInterestRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryProfileHistoryRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryProfileRepo;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.erp.accounting.utils.excel_helper.ExcelUtils;
import com.xdp.erp.accounting.utils.excel_helper.dto.ExcelHeaderDTO;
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
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryProfileService {

    private final TreasuryProfileRepo treasuryProfileRepo;
    private final WorkflowService workflowService;
    private final TreasuryInterestRepo treasuryInterestRepo;
    private final TreasuryProfileHistoryRepo treasuryProfileHistoryRepo;
    private final TreasuryForecastRepo treasuryForecastRepo;

    private final TreasuryForecastService treasuryForecastService;
    private final SequenceService sequenceService;
    private final ObjectMapper objectMapper;


    @Transactional
    public TreasuryProfileDTO create(Long cid, String uid, TreasuryProfileDTO headerDTO) {
        validateCreateRequest(headerDTO);
        TreasuryProfile header = createHeader(cid, uid, headerDTO);
        InterestProcessResult interests = processInterest(cid, uid, headerDTO);
        TreasuryProfileDTO result = TreasuryProfile.toDTO(header);
        result.setTreasuryInterests(TreasuryInterest.toDTOList(interests.getInterests()));
        return result;
    }

    @Transactional
    public TreasuryProfileDTO update(Long cid, String uid, TreasuryProfileDTO headerDTO) {
        validateUpdateRequest(headerDTO);
        TreasuryProfile header = getHeader(headerDTO.getId(), cid, uid);
        List<TreasuryHistoryChangeDTO> changes = new ArrayList<>();

        // Detect Profile changes
        detectProfileChanges(header, headerDTO, changes);
        // Detect change & save interest DB
        InterestProcessResult interestResult = processInterest(cid, uid, headerDTO);
        changes.addAll(interestResult.getChanges());

        // Không có thay đổi
        if (changes.isEmpty()) {
            TreasuryProfileDTO result = TreasuryProfile.toDTO(header);
            result.setTreasuryInterests(TreasuryInterest.toDTOList(interestResult.getInterests()));
            return result;
        }
        // Có thay đổi -> update Header
        updateHeader(cid, uid, header, headerDTO);
        // Build Snapshot SAU UPDATE
        TreasuryProfileHistorySnapshot snapshot = buildSnapshot(header, interestResult.getInterests());
        // Save History
        saveHistory(header.getId(), cid, uid, snapshot, changes);
        // build response
        TreasuryProfileDTO result = TreasuryProfile.toDTO(header);
        result.setTreasuryInterests(TreasuryInterest.toDTOList(interestResult.getInterests()));
        return result;
    }

    public Page<Map<String, Object>> search(TreasuryProfileFilter filter, Pageable pageable){
        filter.normalize();
        return treasuryProfileRepo.search(filter, pageable);
    }

    public Page<TreasuryProfileHistoryDTO> searchHistory(
            TreasuryProfileHistoryFilter filter,
            Long cid,
            String uid,
            Pageable pageable
    ) {
        Page<TreasuryProfileHistory> histories = treasuryProfileHistoryRepo.searchHistory(filter, cid, uid, pageable);

        return histories.map(history -> {
            TreasuryProfileHistoryDTO result = new TreasuryProfileHistoryDTO();

            try {
                TreasuryProfileHistorySnapshot snapshot = objectMapper.readValue(
                                history.getSnapshotData(),
                                TreasuryProfileHistorySnapshot.class
                        );

                TreasuryHistoryChangeData dataChanges = objectMapper.readValue(
                                history.getChangeData(),
                                TreasuryHistoryChangeData.class
                        );

                result.setSnapshot(snapshot);
                result.setDataChanges(dataChanges);
                result.setCreateBy(history.getCreateBy());
                result.setCreateDate(history.getCreateDate());
                result.setVersion(history.getVersion());

            } catch (Exception e) {
                throw new BusinessException(Constants.ValidationCode.cannot_parse_dto);
            }

            return result;
        });
    }

    public TreasuryProfileHistoryDTO getDetailHistory(Long id) {
        TreasuryProfileHistoryDTO result = new TreasuryProfileHistoryDTO();
        TreasuryProfileHistory header = treasuryProfileHistoryRepo.findById(id)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_header_not_found));
        try {
            TreasuryProfileHistorySnapshot snapshot = objectMapper.readValue(header.getSnapshotData(), TreasuryProfileHistorySnapshot.class);
            result.setSnapshot(snapshot);
            TreasuryHistoryChangeData dataChanges = objectMapper.readValue(header.getChangeData(), TreasuryHistoryChangeData.class);
            result.setDataChanges(dataChanges);
        }catch (Exception e){
            throw new BusinessException(Constants.ValidationCode.cannot_parse_dto);
        }
        return result;
    }

    public TreasuryProfileDTO getDetail(Long id, Long cid, String uid) {
        TreasuryProfile header = getHeader(id, cid, uid);
        List<TreasuryInterest> interest = getInterestsByProfileId(id);
        TreasuryProfileDTO result = TreasuryProfile.toDTO(header);
        result.setTreasuryInterests(TreasuryInterest.toDTOList(interest));
        normalizedOutput(result);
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
        TreasuryProfile header = getHeader(id, cid, uid);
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

    public TaskCountResponse countTask(RequestContext context) {
        return treasuryProfileRepo.countTaskSummary(context.getCompanyId(), context.getRequester());
    }

    @Transactional
    public void finishRequest(Long cid, String uid, Map<String, Object> payload, Integer state) {
        // ? uid TODO
        Long rootId = MapUtils.getLong(payload, "rootId", 0L);
        Long processInstanceId = MapUtils.getLong(payload, "processInstanceId", 0L);
        if (CompareUtil.compare(rootId, 0L) && CompareUtil.compare(processInstanceId, 0L)) {
            throw new BusinessException(Constants.ValidationCode.invalid_workflow);
        }
        TreasuryProfile form = treasuryProfileRepo
                .findByCompanyIdAndId(cid, rootId)
                .orElseThrow(() -> new EntityNotFoundException(TreasuryProfile.class, rootId));
        form.setTreasuryProfileState(state);
        // gen forecast
        List<TreasuryForecast> existingForecasts = treasuryForecastRepo
                .findByTreasuryProfileIdOrderByPaymentDateAsc(form.getId());
        if (existingForecasts.isEmpty()){
            treasuryForecastService.generate(cid, uid, form.getId());
        }else {
            treasuryForecastService.reGenerate(cid, uid, form.getId());
        }
    }

    private void validateUpdateRequest(TreasuryProfileDTO headerDTO) {

        if (headerDTO == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_profile_header_is_required);
        }

        if (headerDTO.getId() == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_profile_header_id_is_required);
        }

        if (headerDTO.getTreasuryInterests() == null || headerDTO.getTreasuryInterests().isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.treasury_interests_is_required);
        }

    }

    private void validateCreateRequest(TreasuryProfileDTO headerDTO) {
        if (headerDTO == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_profile_header_is_required);
        }
        if (headerDTO.getTreasuryInterests() == null || headerDTO.getTreasuryInterests().isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.treasury_interests_is_required);
        }
    }

    private TreasuryProfile getHeader(Long id, Long cid, String uid) {
        return treasuryProfileRepo.findByCompanyIdAndId(cid, id)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_header_not_found));
    }

    private void updateHeader(Long cid, String uid, TreasuryProfile header, TreasuryProfileDTO headerDTO) {
        header.updateFromDTO(cid, uid, headerDTO);
        header.setTreasuryProfileState(Constants.WORKFLOW_STATUS.draft.v());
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
        header = treasuryProfileRepo.save(header);
        headerDTO.setId(header.getId());
        return header;
    }

    private InterestProcessResult processInterest(
            Long cid,
            String uid,
            TreasuryProfileDTO headerDTO
    ) {
        // Load dữ liệu hiện tại
        List<TreasuryInterest> oldInterests = treasuryInterestRepo
                        .findByTreasuryProfileIdOrderByEffectiveDateAsc(
                                headerDTO.getId()
                        );

        List<TreasuryInterestDTO> newInterests = Optional.ofNullable(headerDTO.getTreasuryInterests())
                .orElse(Collections.emptyList());

        // Detect change trước khi update entity
        List<TreasuryHistoryChangeDTO> changes = detectInterestChanges(oldInterests, newInterests);

        // Không có thay đổi -> không save
        if (changes.isEmpty()) {
            return InterestProcessResult.builder()
                    .interests(oldInterests)
                    .changes(Collections.emptyList())
                    .build();
        }

        // Map old interest theo ID
        Map<Long, TreasuryInterest> oldInterestMap =
                oldInterests.stream()
                        .filter(i -> i.getId() != null)
                        .collect(Collectors.toMap(
                                TreasuryInterest::getId,
                                Function.identity()
                        ));

        // UPDATE / ADD
        List<TreasuryInterest> detailsListSave =
                new ArrayList<>();

        Set<Long> requestIds =
                new HashSet<>();

        for (TreasuryInterestDTO interestDTO : newInterests) {

            Long id = interestDTO.getId();

            TreasuryInterest interest;

            // UPDATE
            if (id != null && oldInterestMap.containsKey(id)) {

                requestIds.add(id);

                interest = oldInterestMap.get(id);

                interest.updateFromDTO(
                        cid,
                        uid,
                        interestDTO
                );

            } else {

                // ADD
                interest = TreasuryInterest.of(
                        cid,
                        uid,
                        interestDTO
                );

                interest.setTreasuryProfileId(
                        headerDTO.getId()
                );
            }

            detailsListSave.add(interest);
        }

        // REMOVE
        for (TreasuryInterest oldInterest : oldInterests) {

            Long id = oldInterest.getId();

            if (id != null
                    && "ACTIVE".equals(oldInterest.getState())
                    && !requestIds.contains(id)) {

                oldInterest.setState("INACTIVE");

                detailsListSave.add(oldInterest);
            }
        }

        // SAVE
        List<TreasuryInterest> saved =
                treasuryInterestRepo.saveAll(
                        detailsListSave
                );

        return InterestProcessResult.builder()
                .interests(saved)
                .changes(changes)
                .build();
    }

    private List<TreasuryHistoryChangeDTO> detectInterestChanges(
            List<TreasuryInterest> oldInterests,
            List<TreasuryInterestDTO> newInterests
    ) {

        List<TreasuryHistoryChangeDTO> changes = new ArrayList<>();

        //Old DB data
        Map<Long, TreasuryInterest> oldMap = oldInterests.stream()
                .filter(i -> i.getId() != null)
                .collect(Collectors.toMap(
                        TreasuryInterest::getId,
                        Function.identity()
                ));

        Set<Long> requestIds = new HashSet<>();

        // ADD / UPDATE
        for (TreasuryInterestDTO newInterest : newInterests) {

            Long id = newInterest.getId();

            // ADD
            if (id == null || !oldMap.containsKey(id)) {

                changes.add(TreasuryHistoryChangeDTO.builder()
                        .type(Constants.HISTORY_CHANGE_TYPE.add.v())
                        .entity("INTEREST")
                        .id(id)
                        .data(toInterestSnapshot(newInterest))
                        .build()
                );

                continue;
            }

            requestIds.add(id);

            TreasuryInterest oldInterest = oldMap.get(id);

            //UPDATE

            addInterestFieldChange(
                    changes,
                    id,
                    "effectiveDate",
                    oldInterest.getEffectiveDate(),
                    newInterest.getEffectiveDate()
            );

            addInterestFieldChange(
                    changes,
                    id,
                    "rate",
                    oldInterest.getInterestRate(),
                    newInterest.getInterestRate()
            );

            addInterestFieldChange(
                    changes,
                    id,
                    "overdueRate",
                    oldInterest.getOverdueInterestRate(),
                    newInterest.getOverdueInterestRate()
            );

            addInterestFieldChange(
                    changes,
                    id,
                    "state",
                    oldInterest.getState(),
                    newInterest.getState()
            );

            addInterestFieldChange(
                    changes,
                    id,
                    "interestType",
                    oldInterest.getInterestType(),
                    newInterest.getInterestType()
            );

            addInterestFieldChange(
                    changes,
                    id,
                    "interestCalculationMethod",
                    oldInterest.getInterestCalculationMethod(),
                    newInterest.getInterestCalculationMethod()
            );
        }

        // REMOVE
        for (TreasuryInterest oldInterest : oldInterests) {

            Long id = oldInterest.getId();

            if (id != null && "ACTIVE".equals(oldInterest.getState()) && !requestIds.contains(id)) {

                changes.add(
                        TreasuryHistoryChangeDTO.builder()
                                .type(Constants.HISTORY_CHANGE_TYPE.remove.v())
                                .entity("INTEREST")
                                .id(id)
                                .data(toInterestSnapshot(oldInterest))
                                .build()
                );
            }
        }

        return changes;
    }

    private void addInterestFieldChange(
            List<TreasuryHistoryChangeDTO> changes,
            Long id,
            String field,
            Object oldValue,
            Object newValue
    ) {

        boolean same;

        if (oldValue instanceof BigDecimal oldDecimal && newValue instanceof BigDecimal newDecimal) {
            same = oldDecimal.compareTo(newDecimal) == 0;
        } else {
            same = Objects.equals(oldValue, newValue);
        }

        if (same) {
            return;
        }

        changes.add(TreasuryHistoryChangeDTO.builder()
                        .type(Constants.HISTORY_CHANGE_TYPE.update.v())
                        .entity("INTEREST")
                        .id(id)
                        .field(field)
                        .oldValue(oldValue)
                        .newValue(newValue)
                        .build()
        );
    }

    private InterestSnapshot toInterestSnapshot(
            TreasuryInterestDTO interest
    ) {

        return InterestSnapshot.builder()
                .id(interest.getId())
                .treasuryProfileId(interest.getTreasuryProfileId())
                .effectiveDate(interest.getEffectiveDate())
                .interestType(interest.getInterestType())
                .interestRate(interest.getInterestRate())
                .overdueInterestRate(interest.getOverdueInterestRate())
                .interestCalculationMethod(interest.getInterestCalculationMethod())
                .description(interest.getDescription())
                .state(interest.getState())
                .referenceRate(interest.getReferenceRate())
                .marginRate(interest.getMarginRate())
                .overdueMultiplier(interest.getOverdueMultiplier())
                .dayCountConvention(interest.getDayCountConvention())
                .principalBasis(interest.getPrincipalBasis())
                .compoundFrequency(interest.getCompoundFrequency())
                .build();
    }

    private InterestSnapshot toInterestSnapshot(
            TreasuryInterest interest
    ) {
        return InterestSnapshot.builder()
                .id(interest.getId())
                .treasuryProfileId(interest.getTreasuryProfileId())
                .effectiveDate(interest.getEffectiveDate())
                .interestType(interest.getInterestType())
                .interestRate(interest.getInterestRate())
                .overdueInterestRate(interest.getOverdueInterestRate())
                .interestCalculationMethod(interest.getInterestCalculationMethod())
                .description(interest.getDescription())
                .state(interest.getState())
                .referenceRate(interest.getReferenceRate())
                .marginRate(interest.getMarginRate())
                .overdueMultiplier(interest.getOverdueMultiplier())
                .dayCountConvention(interest.getDayCountConvention())
                .principalBasis(interest.getPrincipalBasis())
                .compoundFrequency(interest.getCompoundFrequency())
                .build();
    }

    private void addChange(
            List<TreasuryHistoryChangeDTO> changes,
            String entity,
            Long id,
            String field,
            Object oldValue,
            Object newValue
    ) {

        boolean same;

        if (oldValue instanceof BigDecimal oldDecimal && newValue instanceof BigDecimal newDecimal) {
            same = oldDecimal.compareTo(newDecimal) == 0;
        } else {
            same = Objects.equals(oldValue, newValue);
        }

        if (same) {
            return;
        }

        changes.add(TreasuryHistoryChangeDTO.builder()
                        .type(Constants.HISTORY_CHANGE_TYPE.update.v())
                        .entity(entity)
                        .id(id)
                        .field(field)
                        .oldValue(oldValue)
                        .newValue(newValue)
                        .build()
        );
    }

    private TreasuryProfileHistorySnapshot buildSnapshot(
            TreasuryProfile profile,
            List<TreasuryInterest> interests
    ) {

        ProfileSnapshot profileSnapshot = ProfileSnapshot.builder()
                .id(profile.getId())

                // -------------- Thông tin chung --------------
                .code(profile.getCode())
                .name(profile.getName())
                .cashFlowTypeId(profile.getCashFlowTypeId())
                .contractCode(profile.getContractCode())
                .productTypeId(profile.getProductTypeId())
                .effectiveDate(profile.getEffectiveDate())
                .disbursementMethod(profile.getDisbursementMethod())
                .term(profile.getTerm())
                .termUnit(profile.getTermUnit())
                .currencyId(profile.getCurrencyId())
                .disbursementDate(profile.getDisbursementDate())
                .exchangeRateType(profile.getExchangeRateType())
                .exchangeRateTypeId(profile.getExchangeRateTypeId())
                .exchangeRateId(profile.getExchangeRateId())
                .maturityDate(profile.getMaturityDate())
                .exchangeRate(profile.getExchangeRate())
                .description(profile.getDescription())
                .amount(profile.getAmount())

                // -------------- Sổ kế toán --------------
                .sobId(profile.getSobId())
                .postingType(profile.getPostingType())
                .taxId(profile.getTaxId())

                // -------------- Thông tin thanh toán --------------
                .principalRepaymentCycle(profile.getPrincipalRepaymentCycle())
                .firstPrincipalPaymentDate(profile.getFirstPrincipalPaymentDate())
                .interestRepaymentCycle(profile.getInterestRepaymentCycle())
                .firstInterestPaymentDate(profile.getFirstInterestPaymentDate())
                .paymentMethod(profile.getPaymentMethod())
                .baseDays(profile.getBaseDays())
                .treasuryType(profile.getTreasuryType())

                // -------------- Trạng thái --------------
                .state(profile.getState())
                .type(profile.getType())
                .documentNumber(profile.getDocumentNumber())
                .treasuryProfileState(profile.getTreasuryProfileState())

                // -------------- Các bên liên quan --------------
                .lenderId(profile.getLenderId())
                .lenderBankAccount(profile.getLenderBankAccount())
                .lenderBank(profile.getLenderBank())
                .borrowerId(profile.getBorrowerId())
                .borrowerBankAccount(profile.getBorrowerBankAccount())
                .borrowerBank(profile.getBorrowerBank())

                // -------------- Tổng tiền --------------
                .loanAmountLcy(profile.getLoanAmountLcy())
                .loanAmountFcy(profile.getLoanAmountFcy())
                .totalPrincipalPaidLcy(profile.getTotalPrincipalPaidLcy())
                .totalPrincipalPaidFcy(profile.getTotalPrincipalPaidFcy())
                .remainingPrincipalLcy(profile.getRemainingPrincipalLcy())
                .remainingPrincipalFcy(profile.getRemainingPrincipalFcy())
                .totalInterestLcy(profile.getTotalInterestLcy())
                .totalInterestFcy(profile.getTotalInterestFcy())
                .totalInterestPaidLcy(profile.getTotalInterestPaidLcy())
                .totalInterestPaidFcy(profile.getTotalInterestPaidFcy())
                .totalPenaltyInterestLcy(profile.getTotalPenaltyInterestLcy())
                .totalPenaltyInterestFcy(profile.getTotalPenaltyInterestFcy())
                .totalPenaltyInterestPaidLcy(profile.getTotalPenaltyInterestPaidLcy())
                .totalPenaltyInterestPaidFcy(profile.getTotalPenaltyInterestPaidFcy())
                .build();

        List<InterestSnapshot> interestSnapshots = Optional.ofNullable(interests)
                        .orElse(Collections.emptyList())
                        .stream()
                        .map(this::toInterestSnapshot)
                        .toList();

        return TreasuryProfileHistorySnapshot.builder()
                .profile(profileSnapshot)
                .interests(interestSnapshots)
                .build();
    }

    private void saveHistory(
            Long profileId,
            Long cid,
            String uid,
            TreasuryProfileHistorySnapshot snapshot,
            List<TreasuryHistoryChangeDTO> changes
    ) {

        // Không thay đổi -> không tạo history
        if (changes == null || changes.isEmpty()) {
            return;
        }

        Long version = treasuryProfileHistoryRepo.findTopByTreasuryProfileIdOrderByVersionDesc(profileId)
                        .map(history -> history.getVersion() + 1L)
                        .orElse(1L);

        TreasuryProfileHistory history = new TreasuryProfileHistory();

        history.setTreasuryProfileId(profileId);
        history.setVersion(version);

        history.setSnapshotData(toJson(
                        TreasuryProfileHistorySnapshot.builder()
                                .profile(snapshot.getProfile())
                                .interests(snapshot.getInterests())
                                .build()
                )
        );

        history.setChangeData(toJson(
                        TreasuryHistoryChangeData.builder()
                                .changes(changes)
                                .build()
                )
        );

        history.setCreateBy(uid);
        history.setCreateDate(Instant.now());
        history.setCompanyId(cid);

        treasuryProfileHistoryRepo.save(history);
    }

    private String toJson(Object data) {
        try {
            return objectMapper.writeValueAsString(data);
        } catch (JsonProcessingException e) {
            throw new BusinessException("Cannot-serialize-history-data", e);
        }
    }

    private List<TreasuryInterest> getInterestsByProfileId(Long id) {
        List<TreasuryInterest> interests = treasuryInterestRepo.findByTreasuryProfileIdOrderByEffectiveDateAsc(id);
        if (interests == null || interests.isEmpty()) {
            throw new EntityNotFoundException(TreasuryInterest.class, id);
        }
        return interests;
    }


    private void startProcess(Long cid, String uid, TreasuryProfile treasuryProfile, String locale) {
        String entityName = Pattern.compile("(?=\\p{Upper})")
                .splitAsStream(TreasuryProfile.class.getSimpleName())
                .map(String::toLowerCase)
                .collect(Collectors.joining("_"));
        // ? requestCode TODO
        Map<String, Object> variables = com.xdp.erp.accounting.utils.MapUtils.processMapperData(JsonObject.mapFrom(treasuryProfile).getMap());
        workflowService.startRequest(RequestContext.of(cid, uid), treasuryProfile.getId(), entityName, treasuryProfile.getType(), Constants.CLASS_NAME.TREASURY_PROFILE.v(), variables);

    }

    private void detectProfileChanges(
            TreasuryProfile header,
            TreasuryProfileDTO dto,
            List<TreasuryHistoryChangeDTO> changes
    ) {
        addChange(changes, "PROFILE", header.getId(), "name", header.getName(), dto.getName());
        addChange(changes, "PROFILE", header.getId(), "cashFlowTypeId", header.getCashFlowTypeId(), dto.getCashFlowTypeId());
        addChange(changes, "PROFILE", header.getId(), "contractCode", header.getContractCode(), dto.getContractCode());
        addChange(changes, "PROFILE", header.getId(), "productTypeId", header.getProductTypeId(), dto.getProductTypeId());
        addChange(changes, "PROFILE", header.getId(), "effectiveDate", header.getEffectiveDate(), dto.getEffectiveDate());
        addChange(changes, "PROFILE", header.getId(), "disbursementMethod", header.getDisbursementMethod(), dto.getDisbursementMethod());
        addChange(changes, "PROFILE", header.getId(), "term", header.getTerm(), dto.getTerm());
        addChange(changes, "PROFILE", header.getId(), "termUnit", header.getTermUnit(), dto.getTermUnit());
        addChange(changes, "PROFILE", header.getId(), "currencyId", header.getCurrencyId(), dto.getCurrencyId());
        addChange(changes, "PROFILE", header.getId(), "disbursementDate", header.getDisbursementDate(), dto.getDisbursementDate());
        addChange(changes, "PROFILE", header.getId(), "exchangeRateType", header.getExchangeRateType(), dto.getExchangeRateType());
        addChange(changes, "PROFILE", header.getId(), "exchangeRateTypeId", header.getExchangeRateTypeId(), dto.getExchangeRateTypeId());
        addChange(changes, "PROFILE", header.getId(), "exchangeRateId", header.getExchangeRateId(), dto.getExchangeRateId());
        addChange(changes, "PROFILE", header.getId(), "maturityDate", header.getMaturityDate(), dto.getMaturityDate());
        addChange(changes, "PROFILE", header.getId(), "exchangeRate", header.getExchangeRate(), dto.getExchangeRate());
        addChange(changes, "PROFILE", header.getId(), "description", header.getDescription(), dto.getDescription());
        addChange(changes, "PROFILE", header.getId(), "amount", header.getAmount(), dto.getAmount());
        addChange(changes, "PROFILE", header.getId(), "sobId", header.getSobId(), dto.getSobId());
        addChange(changes, "PROFILE", header.getId(), "postingType", header.getPostingType(), dto.getPostingType());
        addChange(changes, "PROFILE", header.getId(), "taxId", header.getTaxId(), dto.getTaxId());
        addChange(changes, "PROFILE", header.getId(), "principalRepaymentCycle", header.getPrincipalRepaymentCycle(), dto.getPrincipalRepaymentCycle());
        addChange(changes, "PROFILE", header.getId(), "firstPrincipalPaymentDate", header.getFirstPrincipalPaymentDate(), dto.getFirstPrincipalPaymentDate());
        addChange(changes, "PROFILE", header.getId(), "interestRepaymentCycle", header.getInterestRepaymentCycle(), dto.getInterestRepaymentCycle());
        addChange(changes, "PROFILE", header.getId(), "firstInterestPaymentDate", header.getFirstInterestPaymentDate(), dto.getFirstInterestPaymentDate());
        addChange(changes, "PROFILE", header.getId(), "paymentMethod", header.getPaymentMethod(), dto.getPaymentMethod());
        addChange(changes, "PROFILE", header.getId(), "baseDays", header.getBaseDays(), dto.getBaseDays());
        addChange(changes, "PROFILE", header.getId(), "lenderId", header.getLenderId(), dto.getLenderId());
        addChange(changes, "PROFILE", header.getId(), "lenderBankAccount", header.getLenderBankAccount(), dto.getLenderBankAccount());
        addChange(changes, "PROFILE", header.getId(), "lenderBank", header.getLenderBank(), dto.getLenderBank());
        addChange(changes, "PROFILE", header.getId(), "borrowerId", header.getBorrowerId(), dto.getBorrowerId());
        addChange(changes, "PROFILE", header.getId(), "borrowerBankAccount", header.getBorrowerBankAccount(), dto.getBorrowerBankAccount());
        addChange(changes, "PROFILE", header.getId(), "borrowerBank", header.getBorrowerBank(), dto.getBorrowerBank());
    }

    private void normalizedOutput(TreasuryProfileDTO dto) {
        dto.setLoanAmountLcy(normalize(dto.getLoanAmountLcy()));
        dto.setLoanAmountFcy(normalize(dto.getLoanAmountFcy()));

        dto.setTotalPrincipalPaidLcy(normalize(dto.getTotalPrincipalPaidLcy()));
        dto.setTotalPrincipalPaidFcy(normalize(dto.getTotalPrincipalPaidFcy()));

        dto.setRemainingPrincipalLcy(normalize(dto.getRemainingPrincipalLcy()));
        dto.setRemainingPrincipalFcy(normalize(dto.getRemainingPrincipalFcy()));

        dto.setTotalInterestLcy(normalize(dto.getTotalInterestLcy()));
        dto.setTotalInterestFcy(normalize(dto.getTotalInterestFcy()));

        dto.setTotalInterestPaidLcy(normalize(dto.getTotalInterestPaidLcy()));
        dto.setTotalInterestPaidFcy(normalize(dto.getTotalInterestPaidFcy()));

        dto.setTotalPenaltyInterestLcy(normalize(dto.getTotalPenaltyInterestLcy()));
        dto.setTotalPenaltyInterestFcy(normalize(dto.getTotalPenaltyInterestFcy()));

        dto.setTotalPenaltyInterestPaidLcy(normalize(dto.getTotalPenaltyInterestPaidLcy()));
        dto.setTotalPenaltyInterestPaidFcy(normalize(dto.getTotalPenaltyInterestPaidFcy()));
    }

    private BigDecimal normalize(BigDecimal value) {
        return value == null ? null : value.setScale(0, RoundingMode.HALF_UP);
    }

    public ResponseEntity<?> exportDataTrialBalanceDetail(Long cid,
                                                          String uid,
                                                          MultipartFile file,
                                                          String jsonData) throws Exception {

        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException(Constants.ValidationCode.not_input);
        }

        TreasuryProfileReportRequest reportRequest =convertJsonToRequest(jsonData);

        if (ObjectUtils.isEmpty(reportRequest.getCustomerIds())) {
            reportRequest.setCustomerIds(Set.of(0L));
        }

        if (ObjectUtils.isEmpty(reportRequest.getAccountIds())) {
            reportRequest.setAccountIds(Set.of(0L));
        }

        List<TreasuryProfile> data = treasuryProfileRepo.findAll();

        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY,
                com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        List<ExcelRow> excelRows = new ArrayList<>();

        int rowIndex = 1;

        // body
        for (TreasuryProfile treasuryProfile : data) {

            Map<String, Object> rowData = new LinkedHashMap<>();
            rowData.put("stt", rowIndex++);
            rowData.put("profileName", treasuryProfile.getName());
            rowData.put("profileCode", treasuryProfile.getCode());

            ExcelRow excelRow = new ExcelRow();
            excelRow.setStyle(styleAlignLeft);
            excelRow.setData(rowData);
            excelRows.add(excelRow);
        }

        Map<String, Object> styleWidthRow = new LinkedHashMap<>();
        styleWidthRow.put("stt", 5D);
        styleWidthRow.put("profileName", 40D);
        styleWidthRow.put("profileCode", 35D);


        List<ExcelHeader> excelHeaders = renderExcelHeader(styleWidthRow);

        String companyName = "";
        String address = "";

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();
        listDataFieldsTemplate.put("reportTitle", String.valueOf("Báo cáo hồ sơ vay Tiền gửi").toUpperCase());
        listDataFieldsTemplate.put("companyName", companyName.toUpperCase());
        listDataFieldsTemplate.put("fromDate", ExcelUtils.formatDate(Instant.now()));
        listDataFieldsTemplate.put("toDate", ExcelUtils.formatDate(Instant.now()));
        listDataFieldsTemplate.put("address", address);

        return ExcelUtils.processExportDataV2(file, listDataFieldsTemplate, excelHeaders, excelRows, reportRequest.getExportType());

    }

    private TreasuryProfileReportRequest convertJsonToRequest(String jsonData) {
        TreasuryProfileReportRequest reportRequest;
        try {
            tools.jackson.databind.ObjectMapper objectMapper = new tools.jackson.databind.ObjectMapper();
            jsonData = jsonData.replace("\n", StringUtils.EMPTY).replace(" ", StringUtils.EMPTY);
            reportRequest = objectMapper.readValue(jsonData, TreasuryProfileReportRequest.class);
        } catch (Exception e) {
            log.error(e.getMessage());
            throw new BusinessException(Constants.ValidationCode.error_convert_json);
        }

        if (ObjectUtils.isEmpty(reportRequest.getExportType()) || reportRequest.getExportType().equals(StringUtils.EMPTY)) {
            throw new BusinessException(Constants.ValidationCode.common_export_not_found_file);
        }

        return reportRequest;
    }

    private List<ExcelHeader> renderExcelHeader(Map<String, Object> styleWidthRow) {
        Map<String, ExcelHeaderDTO> renderHeaderExcel = new LinkedHashMap<>();

        // Custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);

        // Style cho cột STT (có width)
        Map<String, Object> styleStt = new HashMap<>(styleAlignLeft);
        if (styleWidthRow.containsKey("stt")) {
            styleStt.put("widthRow", Map.of("stt", styleWidthRow.get("stt")));
        }
        renderHeaderExcel.put("stt", new ExcelHeaderDTO("index", styleStt));

        // Style cho cột Mã hồ sơ vay/tiền gửi
        Map<String, Object> styleProfileCode = new HashMap<>(styleAlignLeft);
        if (styleWidthRow.containsKey("profileCode")) {
            styleProfileCode.put("widthRow", Map.of("profileCode", styleWidthRow.get("profileCode")));
        }
        renderHeaderExcel.put("profileCode", new ExcelHeaderDTO("Mã hồ sơ vay/tiền gửi", styleProfileCode));

        // Style cho cột Tên hồ sơ vay/tiền gửi
        Map<String, Object> styleProfileName = new HashMap<>(styleAlignLeft);
        if (styleWidthRow.containsKey("profileName")) {
            styleProfileName.put("widthRow", Map.of("profileCode", styleWidthRow.get("profileName")));
        }
        renderHeaderExcel.put("profileName", new ExcelHeaderDTO("Tên hồ sơ vay/tiền gửi", styleProfileName));

        // Style cho cột Tên hồ sơ vay/tiền gửi
        Map<String, Object> styleProductType = new HashMap<>(styleAlignLeft);
        if (styleWidthRow.containsKey("profileName")) {
            styleProductType.put("widthRow", Map.of("profileCode", styleWidthRow.get("profileName")));
        }
        renderHeaderExcel.put("profileName", new ExcelHeaderDTO("Loại sản phẩm", styleProductType));



        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }
}
