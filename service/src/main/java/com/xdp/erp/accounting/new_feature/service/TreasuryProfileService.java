package com.xdp.erp.accounting.new_feature.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.dto.TaskCountResponse;
import com.xdp.erp.accounting.dto.CustomerDTO;
import com.xdp.erp.accounting.share.dto.VendorDTO;
import com.xdp.erp.accounting.service.ErpMdModuleService;
import com.xdp.erp.accounting.new_feature.constant.SequenceCode;
import com.xdp.erp.accounting.new_feature.dto.*;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryProfileFilter;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryProfileHistoryFilter;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryProfileReportRequest;
import com.xdp.erp.accounting.new_feature.model.*;
import com.xdp.erp.accounting.new_feature.repo.*;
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
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryProfileService {

    private final CommonErrorLogService commonErrorLogService;
    private final SequenceService sequenceService;
    private final WorkflowService workflowService;
    private final TreasuryTransactionService treasuryTransactionService;
    private final TreasuryForecastService treasuryForecastService;
    private final TreasuryInterestService treasuryInterestService;
    private final ErpMdModuleService erpMdModuleService;

    private final TreasuryInterestRepo treasuryInterestRepo;
    private final TreasuryProfileHistoryRepo treasuryProfileHistoryRepo;
    private final TreasuryProfileRepo treasuryProfileRepo;
    private final ContractCreditGuard contractCreditGuard;
    private final ErpContractBalanceRepo erpContractBalanceRepo;
    private final ErpContractRepo erpContractRepo;

    private final ObjectMapper objectMapper;

    @Transactional
    public TreasuryProfileDTO create(Long cid, String uid, TreasuryProfileDTO headerDTO) {
        // validate
        validateCreateRequest(cid, uid, headerDTO);
        // create profile
        TreasuryProfile header = createHeader(cid, uid, headerDTO);
        // create interests
        InterestProcessResult interests = processInterest(cid, uid, headerDTO);
        // build response
        TreasuryProfileDTO result = TreasuryProfile.toDTO(header);
        result.setTreasuryInterests(TreasuryInterest.toDTOList(interests.getInterests()));
        return result;
    }

    @Transactional
    public TreasuryProfileDTO update(Long cid, String uid, TreasuryProfileDTO headerDTO) {
        TreasuryProfile header = getHeader(headerDTO.getId(), cid);
        // Xác định tháng đầu tiên mà lịch lãi ACTIVE thay đổi
        // Phải thực hiện trước processInterest() vì processInterest sẽ cập nhật entity cũ.
        Instant earliestEffectiveDate = getEarliestAffectedInterestEffectiveDate(
                headerDTO,
                header.getId()
        );
        // validate
        validateUpdateRequest(cid, uid, headerDTO, header.getAmount());
        // changes data old -> new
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
        // Có thay đổi -> kiểm hạn mức (trước khi ghi đè entity) -> update Header
        //checkCreditOnUpdate(cid, uid, header, headerDTO);
        // save Header
        updateHeader(cid, uid, header, headerDTO);
        // Build Snapshot SAU UPDATE phuc vu Save History
        TreasuryProfileHistorySnapshot snapshot = buildSnapshot(header, interestResult.getInterests());
        // Save History
        TreasuryProfileHistory history = saveHistory(header.getId(), cid, uid, snapshot, changes);
        // build response
        TreasuryProfileDTO result = TreasuryProfile.toDTO(header);
        result.setTreasuryInterests(TreasuryInterest.toDTOList(interestResult.getInterests()));
        // Chạy lại dự phóng nếu có thay đổi lãi suất
        if (!changes.isEmpty()
                && headerDTO.getUseForecast()
                && changes.stream().anyMatch(change -> "INTEREST".equals(change.getEntity()))
                && header.getTotalDisbursedAmountFcy().compareTo(BigDecimal.ZERO) > 0) {

            if (Boolean.TRUE.equals(header.getAllowInterestEffect()) && earliestEffectiveDate != null) {
                treasuryInterestService.recalculatePaidInterestForecasts(cid, uid, header.getId(),
                        earliestEffectiveDate, history.getId(), history.getVersion());
            } else {
                treasuryForecastService.reGenerate(cid, uid, header.getId());
            }
        }
        return result;
    }

    public Page<Map<String, Object>> search(TreasuryProfileFilter filter, Pageable pageable) {
        filter.normalize();
        return normalizedOutput(treasuryProfileRepo.search(filter, pageable), filter);
    }

    private Page<Map<String, Object>> normalizedOutput(
            Page<Map<String, Object>> page,
            TreasuryProfileFilter filter
    ) {
        if (page.isEmpty()) {
            return page;
        }

        Set<Long> customerIds = page.getContent().stream()
                .map(row -> toLong(row.get("customerId")))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<Long> vendorIds = page.getContent().stream()
                .map(row -> toLong(row.get("vendorId")))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, CustomerDTO> customers = customerIds.isEmpty()
                ? Collections.emptyMap()
                : erpMdModuleService.listCustomerByIds(filter.getCid(), filter.getUid(), customerIds)
                .stream()
                .collect(Collectors.toMap(CustomerDTO::getId, Function.identity(), (a, b) -> a));

        Map<Long, VendorDTO> vendors = vendorIds.isEmpty()
                ? Collections.emptyMap()
                : erpMdModuleService.findByVendorIds(filter.getCid(), filter.getUid(), vendorIds)
                .stream()
                .collect(Collectors.toMap(VendorDTO::getId, Function.identity(), (a, b) -> a));

        return page.map(row -> {
            Map<String, Object> result = new LinkedHashMap<>(row);
            CustomerDTO customer = customers.get(toLong(result.get("customerId")));
            VendorDTO vendor = vendors.get(toLong(result.get("vendorId")));

            result.put("customerName", customer == null ? null : customer.getAccountName());
            result.put("vendorName", vendor == null ? null : vendor.getVendorName());
            return result;
        });
    }

    private Long toLong(Object value) {
        return value == null ? null : Long.valueOf(value.toString());
    }

    public Page<TreasuryProfileReportDTO> summary(TreasuryProfileReportRequest filter, Long cid, Pageable pageable){
        filter.normalized();
        return treasuryProfileRepo.getTreasuryProfileSummary(filter, cid, pageable);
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

    public TreasuryProfileDTO getDetail(Long id, Long cid) {
        TreasuryProfile header = getHeader(id, cid);
        TreasuryProfileDTO result = TreasuryProfile.toDTO(header);
        // normalized contract balance info
        //ErpContractBalance balance = erpContractBalanceRepo.findByCompanyIdAndContractId(cid, result.getContractId());
        //result.setLimitAmount(balance.getLimitAmount());
        //result.setBalance(balance.getBalance());

        if (header.getUseForecast()){
            List<TreasuryInterest> interest = getInterestsByProfileId(id);
            result.setTreasuryInterests(TreasuryInterest.toDTOList(interest));
        }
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
        TreasuryProfile header = treasuryProfileRepo.findByCompanyIdAndIdForUpdate(cid, id)
                .filter(profile -> Objects.equals(profile.getStatus(), Constants.ENTITY_ACTIVE))
                .orElseThrow(() -> new EntityNotFoundException(TreasuryProfile.class, id));

        Integer currentState = header.getTreasuryProfileState();
        boolean draft = Objects.equals(currentState, Constants.TRANSACTION_HEADER_STATUS.draft.v());
        boolean rejected = Objects.equals(currentState, Constants.TRANSACTION_HEADER_STATUS.reject.v());
        if (!draft && !rejected) {
            throw new BusinessException(Constants.ValidationCode.invalid_workflow);
        }

        // DRAFT đã giữ hạn mức khi tạo hồ sơ; hoàn đúng một lần trước khi xóa.
        // REJECTED không hoàn lại vì hạn mức đã được giải phóng tại thời điểm hủy/từ chối.
        if (draft) {
            releaseContractBalance(cid, header);
        }

        softDelete(uid, header);
        TreasuryProfile savedHeader = treasuryProfileRepo.save(header);
        return TreasuryProfile.toDTO(savedHeader);
    }

    @Transactional
    public TreasuryProfile sendRequest(Long cid, Long id, String uid, Integer state) {
        TreasuryProfile form = treasuryProfileRepo.findByCompanyIdAndIdForUpdate(cid, id)
                .orElseThrow(() -> new EntityNotFoundException(TreasuryProfile.class, id));

        Integer currentState = form.getTreasuryProfileState();
        boolean capitalContribution = Constants.PROFILE_TYPE.CAPITAL_CONTRIBUTION.v().equals(form.getProfileType())
                || Constants.PROFILE_TYPE.CAPITAL_CONTRIBUTION_RECEIVED.v().equals(form.getProfileType());

        if (Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.draft.v())) {
            // Hủy hồ sơ đang chờ duyệt: thu hồi workflow và đưa hồ sơ về DRAFT.
            if (Objects.equals(currentState, Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
                workflowService.cancelRequest(
                        RequestContext.of(cid, uid), form.getId(), "treasury_profile", form.getType());
                form.setTreasuryProfileState(Constants.TRANSACTION_HEADER_STATUS.draft.v());
                return treasuryProfileRepo.save(form);
            }

            // Hủy hồ sơ nháp: giải phóng hạn mức đã giữ khi tạo hồ sơ, sau đó chuyển REJECT.
            if (Objects.equals(currentState, Constants.TRANSACTION_HEADER_STATUS.draft.v())) {
                releaseContractBalance(cid, form);
                form.setTreasuryProfileState(Constants.TRANSACTION_HEADER_STATUS.reject.v());
                return treasuryProfileRepo.save(form);
            }

            // Chỉ hồ sơ góp vốn/nhận vốn góp được hủy sau khi duyệt.
            // Hai loại hồ sơ này chỉ có giao dịch DISBURSEMENT nên chỉ đảo các phiếu thanh toán của giao dịch đó.
            if (Objects.equals(currentState, Constants.TRANSACTION_HEADER_STATUS.approved.v())
                    && capitalContribution) {
                treasuryInterestService.cancelPaymentsForDisbursement(cid, uid, form.getId());
                form.setTreasuryProfileState(Constants.TRANSACTION_HEADER_STATUS.reject.v());
                return treasuryProfileRepo.save(form);
            }

            // LOAN/DEPOSIT đã APPROVED và mọi trạng thái không hợp lệ đều không được hủy.
            throw new BusinessException(Constants.ValidationCode.invalid_workflow);
        }

        // Chỉ cho phép gửi duyệt từ DRAFT sang WAITING.
        if (Objects.equals(state, Constants.TRANSACTION_HEADER_STATUS.waiting.v())
                && Objects.equals(currentState, Constants.TRANSACTION_HEADER_STATUS.draft.v())) {
            startProcess(cid, uid, form);
            form.setTreasuryProfileState(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
            return treasuryProfileRepo.save(form);
        }

        throw new BusinessException(Constants.ValidationCode.invalid_workflow);
    }

    public TaskCountResponse countTask(RequestContext context) {
        return treasuryProfileRepo.countTaskSummary(context.getCompanyId(), context.getRequester());
    }

    @Transactional
    public void finishRequest(Long cid, String uid, Map<String, Object> payload, Integer state) {
        // ? uid TODO
        Long rootId = MapUtils.getLong(payload, "rootId", 0L);
        String logType = Constants.COMMON_ERR_TYPE.finish_request_treasury_profile.v();
        try {
            Long processInstanceId = MapUtils.getLong(payload, "processInstanceId", 0L);
            if (CompareUtil.compare(rootId, 0L) && CompareUtil.compare(processInstanceId, 0L)) {
                throw new BusinessException(Constants.ValidationCode.invalid_workflow);
            }
            TreasuryProfile form = treasuryProfileRepo.findByCompanyIdAndIdForUpdate(cid, rootId)
                    .orElseThrow(() -> new EntityNotFoundException(TreasuryProfile.class, rootId));

            boolean approved = Objects.equals(state, Constants.WORKFLOW_STATUS.approved.v());
            boolean rejected = Objects.equals(state, Constants.WORKFLOW_STATUS.reject.v());
            if (!approved && !rejected) {
                throw new BusinessException(Constants.ValidationCode.invalid_workflow);
            }

            Integer previousState = form.getTreasuryProfileState();
            // Callback lặp lại cùng kết quả là idempotent; không tạo lại giao dịch/hoàn hạn mức.
            if (Objects.equals(previousState, state)) {
                commonErrorLogService.afterSuccess(cid, rootId, logType);
                return;
            }
            // Chỉ hồ sơ đang WAITING mới được nhận kết quả workflow. Không cho callback cũ
            // ghi đè trạng thái cuối cùng (ví dụ APPROVED -> REJECT).
            if (!Objects.equals(previousState, Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
                throw new BusinessException(Constants.ValidationCode.invalid_workflow);
            }

            if (approved) {
                treasuryTransactionService.createDisbursement(cid, uid, form.getId());
            } else {
                // Chỉ LOAN/DEPOSIT có giữ hạn mức hợp đồng; góp vốn không có khoản hạn mức để hoàn.
                releaseContractBalance(cid, form);
            }

            form.setTreasuryProfileState(state);
            // Duyệt thành công thì xóa log gây lỗi trước đó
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

    public ResponseEntity<?> exportReportTreasuryProfile(Long cid, MultipartFile file, String jsonData)
            throws Exception {

        validateExportInput(file, jsonData);
        TreasuryProfileReportRequest reportRequest = convertJsonToRequest(jsonData);
        // data body
        List<TreasuryProfileReportDTO> data = getDataReport(reportRequest, cid);

        List<ExcelRow> excelRows = new ArrayList<>();

        appendBodyRowsGroupedByCurrency(data, excelRows);

        Map<String, Object> styleWidthRow = createStyleWidthRow();
        // create header
        List<ExcelHeader> excelHeaders = renderExcelHeader(styleWidthRow);

        Map<String, Object> template = createReportTemplate(reportRequest, data, cid);

        return ExcelUtils.processExportDataV2(file, template, excelHeaders, excelRows, reportRequest.getExportType());
    }

    private void validateUpdateRequest(Long cid, String uid, TreasuryProfileDTO headerDTO, BigDecimal oldProfileAmount) {
        if (isCapitalContributionProfile(headerDTO)) {
            validateCapitalContributionUpdateRequest(headerDTO);
            return;
        }
        validateLoanDepositUpdateRequest(cid, uid, headerDTO, oldProfileAmount);
    }

    private void validateCreateRequest(Long cid, String uid, TreasuryProfileDTO headerDTO) {
        // gop von/nhan von gop
        if (isCapitalContributionProfile(headerDTO)) {
            validateCapitalContributionCreateRequest(headerDTO);
            return;
        }
        // vay/tien gui
        validateLoanDepositCreateRequest(cid, uid, headerDTO);
    }

    private boolean isCapitalContributionProfile(TreasuryProfileDTO headerDTO) {
        return headerDTO != null
                && (Constants.PROFILE_TYPE.CAPITAL_CONTRIBUTION.v().equals(headerDTO.getProfileType())
                || Constants.PROFILE_TYPE.CAPITAL_CONTRIBUTION_RECEIVED.v().equals(headerDTO.getProfileType()));
    }

    // Validation dành riêng cho hồ sơ vay/tiền gửi.
    private void validateLoanDepositCreateRequest(Long cid, String uid, TreasuryProfileDTO headerDTO) {
        if (headerDTO == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_profile_header_is_required);
        }

        validateLoanDepositCommonFields(headerDTO);

        // Validate hạn mức hợp đồng
        validateErpContract(cid, uid, headerDTO, BigDecimal.ZERO);

        if (headerDTO.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(Constants.ValidationCode.profile_amount_invalid);
        }

        if (headerDTO.getContractCode() == null || headerDTO.getContractCode().isEmpty()){
            throw new BusinessException(Constants.ValidationCode.contract_name_invalid);
        }

        if (headerDTO.getContractId() == null){
            throw new BusinessException(Constants.ValidationCode.contract_id_invalid);
        }

        if (headerDTO.getEffectiveDate() == null) {
            throw new BusinessException(Constants.ValidationCode.effective_date_invalid);
        }

        if (headerDTO.getTerm() == null){
            throw new BusinessException(Constants.ValidationCode.term_invalid);
        }

        if (headerDTO.getTermUnit() == null){
            throw new BusinessException(Constants.ValidationCode.term_unit_invalid);
        }

        if (headerDTO.getMaturityDate() == null){
            throw new BusinessException(Constants.ValidationCode.maturity_date_invalid);
        }

        if (headerDTO.getUseForecast() == null) {
            throw new BusinessException(Constants.ValidationCode.use_forecast_invalid);
        }
    }

    // Validation dành riêng cho cập nhật hồ sơ vay/tiền gửi.
    private void validateLoanDepositUpdateRequest(
            Long cid,
            String uid,
            TreasuryProfileDTO headerDTO,
            BigDecimal oldProfileAmount
    ) {
        if (headerDTO == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_profile_header_is_required);
        }

        if (headerDTO.getId() == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_profile_header_id_is_required);
        }

        validateLoanDepositCommonFields(headerDTO);

        if (headerDTO.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(Constants.ValidationCode.profile_amount_invalid);
        }

        validateErpContract(cid, uid, headerDTO, oldProfileAmount);
    }

    private void validateLoanDepositCommonFields(TreasuryProfileDTO headerDTO) {
        // Validate kỳ thanh toán
        switch (headerDTO.getTermUnit()) {
            case "DAY":
            case "MONTH":
            case "YEAR":
                break;
            default:
                throw new BusinessException(Constants.ValidationCode.unsupported_term_unit);
        }

        // Validate lãi suất và thông tin thanh toán khi sử dụng dự báo.
        if (headerDTO.getUseForecast()) {
            validateTreasuryInterests(headerDTO);
            validatePaymentInfo(headerDTO);
        }
    }

    private void validateCapitalContributionCreateRequest(TreasuryProfileDTO headerDTO) {
    }

    private void validateCapitalContributionUpdateRequest(TreasuryProfileDTO headerDTO) {
    }

    private void validateErpContract(
            Long cid,
            String uid,
            TreasuryProfileDTO headerDTO,
            BigDecimal oldAmount
    ) {
        // Validate amount
        BigDecimal newAmount = headerDTO.getAmount();

        if (newAmount == null || newAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(Constants.ValidationCode.treasury_profile_amount_invalid);
        }

        // Get contract
        ErpContract contract = erpContractRepo.findByCompanyIdAndId(cid, headerDTO.getContractId());

        if (contract == null) {
            throw new BusinessException(Constants.ValidationCode.contract_not_found);
        }

        // LOAN/DEPOSIT lấy đối tượng trực tiếp từ hợp đồng, không dùng customerId/vendorId từ request.
        syncContractObject(headerDTO, contract);

        // Get existing balance
        ErpContractBalance balance = erpContractBalanceRepo.findByCompanyIdAndContractId(cid, headerDTO.getContractId());

        // Initialize balance if not exists
        if (balance == null) {
            balance = ErpContractBalance.of(cid, uid, contract);
        }

        // Calculate difference
        BigDecimal difference = newAmount.subtract(oldAmount != null ? oldAmount : BigDecimal.ZERO);

        // Validate and update balance when contract has a limit
        BigDecimal currentBalance = balance.getBalance();

        if (currentBalance != null && difference.compareTo(BigDecimal.ZERO) != 0) {

            // Only validate when amount increases
            if (difference.compareTo(BigDecimal.ZERO) > 0 && difference.compareTo(currentBalance) > 0) {
                throw new BusinessException(Constants.ValidationCode.contract_balance_not_enough);
            }

            // Deduct or refund the difference
            balance.setBalance(currentBalance.subtract(difference));

            erpContractBalanceRepo.save(balance);
        }
    }

    private void syncContractObject(TreasuryProfileDTO headerDTO, ErpContract contract) {
        if (!Constants.PROFILE_TYPE.LOAN.v().equals(headerDTO.getProfileType())
                && !Constants.PROFILE_TYPE.DEPOSIT.v().equals(headerDTO.getProfileType())) {
            return;
        }

        String objectType = contract.getObjectType();
        Long objectId = contract.getObjectId();

        if ("CUSTOMER".equalsIgnoreCase(objectType)) {
            headerDTO.setCustomerId(objectId);
            headerDTO.setVendorId(null);
        } else if ("VENDOR".equalsIgnoreCase(objectType)) {
            headerDTO.setVendorId(objectId);
            headerDTO.setCustomerId(null);
        } else {
            headerDTO.setCustomerId(null);
            headerDTO.setVendorId(null);
        }
    }


    // Phải có ít nhất một interest ACTIVE có hiệu lực bằng hoặc trước ngày hiệu lực của profile.
    private void validateTreasuryInterests(TreasuryProfileDTO headerDTO) {

        if (headerDTO.getTreasuryInterests() == null || headerDTO.getTreasuryInterests().isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.treasury_interests_is_required);
        }

        Instant profileEffectiveDate = headerDTO.getEffectiveDate();
        List<TreasuryInterestDTO> interests = headerDTO.getTreasuryInterests();

        boolean hasActiveInterestAtStart = false;

        for (TreasuryInterestDTO interest : interests) {
            validateRequiredInterest(interest);
            Instant effectiveDate = interest.getEffectiveDate();
            if ("ACTIVE".equals(interest.getState()) && !effectiveDate.isAfter(profileEffectiveDate)) {
                hasActiveInterestAtStart = true;
            }
        }

        if (!hasActiveInterestAtStart) {
            throw new BusinessException(Constants.ValidationCode.treasury_interest_active_is_required);
        }
    }

    private void validatePaymentInfo(TreasuryProfileDTO headerDTO){
        // Thong tin thanh toan
        if (headerDTO.getPrincipalRepaymentCycle() == null || headerDTO.getInterestRepaymentCycle() == null) {
            throw new BusinessException(Constants.ValidationCode.repayment_cycle_cannot_be_null);
        }
        if (headerDTO.getFirstPrincipalPaymentDate() == null || headerDTO.getFirstInterestPaymentDate() == null) {
            throw new BusinessException(Constants.ValidationCode.first_repayment_date_cannot_be_null);
        }
        if (headerDTO.getInterestRepaymentUnit() == null || headerDTO.getPrincipalRepaymentUnit() == null) {
            throw new BusinessException(Constants.ValidationCode.repayment_unit_cannot_be_null);
        }
        // Loai giao dich
        if (headerDTO.getTransactionTypeId() == null){
            throw new BusinessException(Constants.ValidationCode.invalid_treasury_transaction_type);
        }
        if (headerDTO.getBaseDays() == null){
            throw new BusinessException(Constants.ValidationCode.base_days_cannot_be_null);
        }
        if (headerDTO.getExchangeRate() == null){
            throw new BusinessException(Constants.ValidationCode.exchange_rate_is_null);
        }
        if(headerDTO.getCurrencyId() == null){
            throw new BusinessException(Constants.ValidationCode.currency_id_is_null);
        }
        /*if (headerDTO.getTermUnit() == null || headerDTO.getTerm() == null){
            throw new BusinessException(Constants.ValidationCode.term_unit_cannot_be_null);
        }*/
        /*if(headerDTO.getMaturityDate() == null){
            throw new BusinessException(Constants.ValidationCode.maturity_date_cannot_be_null);
        }*/
        /*if (headerDTO.getDisbursementDate() == null){
            throw new BusinessException(Constants.ValidationCode.disbursement_date_cannot_be_null);
        }*/
    }

    private void validateRequiredInterest(TreasuryInterestDTO interest) {
        if (interest == null || interest.getState() == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_interest_state_invalid);
        }

        String state = interest.getState();

        if (!"ACTIVE".equals(state) && !"INACTIVE".equals(state)) {
            throw new BusinessException(Constants.ValidationCode.treasury_interest_state_invalid);
        }

        if ("INACTIVE".equals(state)) {
            return;
        }

        // Ngày hiệu lực
        if (interest.getEffectiveDate() == null) {
            throw new BusinessException(Constants.ValidationCode.treasury_interest_state_invalid);
        }

        // Loại lãi suất
        if (interest.getInterestType() == null
                || interest.getInterestTypeCode() == null
                || interest.getInterestTypeCode().isBlank()) {
            throw new BusinessException(Constants.ValidationCode.treasury_interest_type_invalid);
        }

        // Lãi suất
        if (interest.getInterestRate() == null
                || interest.getInterestRate().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(Constants.ValidationCode.treasury_interest_rate_invalid);
        }

        // Phương pháp tính lãi
        if (interest.getInterestCalculationMethod() == null
                || interest.getCalcMethodCode() == null
                || interest.getCalcMethodCode().isBlank()) {
            throw new BusinessException(Constants.ValidationCode.treasury_interest_calc_method_invalid);
        }

        if ("FLOATING".equals(interest.getInterestTypeCode())){
            // Lãi suất tham chiếu
            if (interest.getReferenceRate() != null
                    && interest.getReferenceRate().compareTo(BigDecimal.ZERO) < 0) {
                throw new BusinessException(Constants.ValidationCode.treasury_interest_state_invalid);
            }

            // Biên độ lãi suất
            if (interest.getMarginRate() != null
                    && interest.getMarginRate().compareTo(BigDecimal.ZERO) < 0) {
                throw new BusinessException(Constants.ValidationCode.treasury_interest_state_invalid);
            }
        }
    }

    private TreasuryProfile getHeader(Long id, Long cid) {
        return treasuryProfileRepo.findByCompanyIdAndId(cid, id)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_header_not_found));
    }

    private void updateHeader(Long cid, String uid,
                              TreasuryProfile header,
                              TreasuryProfileDTO headerDTO) {

        BigDecimal oldAmount = Optional.ofNullable(header.getAmount()).orElse(BigDecimal.ZERO);
        BigDecimal currentBalance = Optional.ofNullable(header.getBalance()).orElse(BigDecimal.ZERO);

        header.updateFromDTO(cid, uid, headerDTO);

        BigDecimal newAmount = Optional.ofNullable(header.getAmount()).orElse(BigDecimal.ZERO);
        BigDecimal amountDifference = newAmount.subtract(oldAmount);
        if (headerDTO.getProfileType().equals(Constants.PROFILE_TYPE.LOAN.v())
                ||headerDTO.getProfileType().equals(Constants.PROFILE_TYPE.DEPOSIT.v())){
            header.setBalance(currentBalance.subtract(amountDifference));
        }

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
        header.setCode(sequenceService.nextTreasuryProfileCode(cid, getProfilePrefix(headerDTO.getProfileType())));
        if (headerDTO.getProfileType().equals(Constants.PROFILE_TYPE.LOAN.v())
                ||headerDTO.getProfileType().equals(Constants.PROFILE_TYPE.DEPOSIT.v())){
            header.setBalance(headerDTO.getBalance().subtract(headerDTO.getAmount()));
        }
        header = treasuryProfileRepo.save(header);
        headerDTO.setId(header.getId());
        if (!headerDTO.getUseForecast() && headerDTO.getTreasuryType() == null){
            header.setTreasuryType(0); // default di vay neu khong dung du bao
        }
        return header;
    }

    private String getProfilePrefix(String profileType){
        if (Constants.PROFILE_TYPE.LOAN.v().equals(profileType)){ // vay
            return SequenceCode.TREASURY_PROFILE_LOAN;
        }else if (Constants.PROFILE_TYPE.DEPOSIT.v().equals(profileType)){ // tien gui
            return SequenceCode.TREASURY_PROFILE_DEPOSIT;
        }else if (Constants.PROFILE_TYPE.CAPITAL_CONTRIBUTION.v().equals(profileType)){ // gop von
            return SequenceCode.TREASURY_PROFILE_CAPITAL_CONTRIBUTION;
        }else if (Constants.PROFILE_TYPE.CAPITAL_CONTRIBUTION_RECEIVED.v().equals(profileType)){ // nhan von
            return SequenceCode.TREASURY_PROFILE_CAPITAL_CONTRIBUTION_RECEIVED;
        }else {
            throw new BusinessException("Invalid profile type");
        }
    }

    private InterestProcessResult processInterest(
            Long cid,
            String uid,
            TreasuryProfileDTO headerDTO
    ) {
        // 1. Load dữ liệu hiện tại
        List<TreasuryInterest> oldInterests = treasuryInterestRepo
                .findByTreasuryProfileIdOrderByEffectiveDateAsc(headerDTO.getId());

        List<TreasuryInterestDTO> newInterests = Optional.ofNullable(headerDTO.getTreasuryInterests())
                .orElse(Collections.emptyList());

        // 2. Detect change trước khi update entity
        List<TreasuryHistoryChangeDTO> changes = detectInterestChanges(oldInterests, newInterests);

        if (changes.isEmpty()) {
            return InterestProcessResult.builder()
                    .interests(oldInterests)
                    .changes(Collections.emptyList())
                    .build();
        }

        // 3. Map cấu hình cũ theo ID
        Map<Long, TreasuryInterest> oldInterestMap = oldInterests.stream()
                .filter(i -> i.getId() != null)
                .collect(Collectors.toMap(
                        TreasuryInterest::getId,
                        Function.identity()
                ));

        List<TreasuryInterest> detailsListSave = new ArrayList<>();
        Set<Long> requestIds = new HashSet<>();

        // 4. UPDATE / ADD
        for (TreasuryInterestDTO interestDTO : newInterests) {
            Long id = interestDTO.getId();
            TreasuryInterest interest;

            if (id != null) {
                // UPDATE
                interest = oldInterestMap.get(id);

                if (interest == null) {
                    throw new BusinessException(Constants.ValidationCode.interest_config_not_found);
                }

                requestIds.add(id);
                interest.updateFromDTO(cid, uid, interestDTO);

            } else {
                // ADD: bản ghi mới bắt buộc không có ID
                interest = TreasuryInterest.of(cid, uid, interestDTO);
                interest.setTreasuryProfileId(headerDTO.getId());
            }

            detailsListSave.add(interest);
        }

        // 5. REMOVE: ACTIVE bị loại khỏi request chuyển thành INACTIVE
        for (TreasuryInterest oldInterest : oldInterests) {
            Long id = oldInterest.getId();

            if (id != null && "ACTIVE".equals(oldInterest.getState()) && !requestIds.contains(id)) {
                oldInterest.setState("INACTIVE");
                detailsListSave.add(oldInterest);
            }
        }

        // 6. Tạo danh sách cấu hình sau khi áp dụng request
        List<TreasuryInterest> resultingInterests = new ArrayList<>(oldInterests);

        // Bổ sung các cấu hình mới chưa có ID
        detailsListSave.stream().filter(i -> i.getId() == null).forEach(resultingInterests::add);

        // 7. Validate timeline trước khi lưu
        validateInterestTimeline(resultingInterests, headerDTO.getEffectiveDate());

        // 8. SAVE
        List<TreasuryInterest> saved = treasuryInterestRepo.saveAll(detailsListSave);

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

            addChange(changes, "INTEREST", id, "effectiveDate", oldInterest.getEffectiveDate(), newInterest.getEffectiveDate());

            addChange(changes, "INTEREST", id, "rate", oldInterest.getInterestRate(), newInterest.getInterestRate());

            addChange(changes, "INTEREST", id, "overdueRate", oldInterest.getOverdueInterestRate(), newInterest.getOverdueInterestRate());

            addChange(changes, "INTEREST", id, "state", oldInterest.getState(), newInterest.getState());

            addChange(changes, "INTEREST", id, "interestType", oldInterest.getInterestType(), newInterest.getInterestType());

            addChange(changes, "INTEREST", id, "interestCalculationMethod", oldInterest.getInterestCalculationMethod(), newInterest.getInterestCalculationMethod());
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

        if (oldValue instanceof BigDecimal oldDecimal
                && newValue instanceof BigDecimal newDecimal) {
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
                .profileType(profile.getProfileType())
                .cashflowTypeId(profile.getCashflowTypeId())
                .contractCode(profile.getContractCode())
                .productTypeId(profile.getProductTypeId())
                .effectiveDate(profile.getEffectiveDate())
                .disbursementMethod(profile.getDisbursementMethod())
                .term(profile.getTerm())
                .termUnit(profile.getTermUnit())
                .currencyId(profile.getCurrencyId())
                .disbursementDate(profile.getDisbursementDate())
                .exchangeRateTypeId(profile.getExchangeRateTypeId())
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

    private TreasuryProfileHistory saveHistory(
            Long profileId,
            Long cid,
            String uid,
            TreasuryProfileHistorySnapshot snapshot,
            List<TreasuryHistoryChangeDTO> changes
    ) {

        // Không thay đổi -> không tạo history
        if (changes == null || changes.isEmpty()) {
            return null;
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

        return treasuryProfileHistoryRepo.save(history);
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


    private void startProcess(Long cid, String uid, TreasuryProfile treasuryProfile) {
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
        addChange(changes, "PROFILE", header.getId(), "profileType", header.getProfileType(), dto.getProfileType());
        addChange(changes, "PROFILE", header.getId(), "cashflowTypeId", header.getCashflowTypeId(), dto.getCashflowTypeId());
        addChange(changes, "PROFILE", header.getId(), "contractCode", header.getContractCode(), dto.getContractCode());
        addChange(changes, "PROFILE", header.getId(), "productTypeId", header.getProductTypeId(), dto.getProductTypeId());
        addChange(changes, "PROFILE", header.getId(), "effectiveDate", header.getEffectiveDate(), dto.getEffectiveDate());
        addChange(changes, "PROFILE", header.getId(), "disbursementMethod", header.getDisbursementMethod(), dto.getDisbursementMethod());
        addChange(changes, "PROFILE", header.getId(), "term", header.getTerm(), dto.getTerm());
        addChange(changes, "PROFILE", header.getId(), "termUnit", header.getTermUnit(), dto.getTermUnit());
        addChange(changes, "PROFILE", header.getId(), "currencyId", header.getCurrencyId(), dto.getCurrencyId());
        addChange(changes, "PROFILE", header.getId(), "disbursementDate", header.getDisbursementDate(), dto.getDisbursementDate());
        addChange(changes, "PROFILE", header.getId(), "exchangeRateTypeId", header.getExchangeRateTypeId(), dto.getExchangeRateTypeId());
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
        addChange(changes, "PROFILE", header.getId(), "transactionTypeId", header.getTransactionTypeId(), dto.getTransactionTypeId());
        addChange(changes, "PROFILE", header.getId(), "customerId", header.getCustomerId(), dto.getCustomerId());
        addChange(changes, "PROFILE", header.getId(), "vendorId", header.getVendorId(), dto.getVendorId());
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

    private List<TreasuryProfileReportDTO> getDataReport(TreasuryProfileReportRequest reportRequest, Long cid){
        reportRequest.normalized();
        return treasuryProfileRepo.getTreasuryProfileSummary(reportRequest, cid, Pageable.unpaged()).getContent();
        // enrich data TODO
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

        Map<String, Object> styleAlignLeft = Map.of(
                com.xdp.document.utils.Constants.ALIGN_KEY,
                com.xdp.document.utils.Constants.ALIGN_LEFT_KEY
        );

        Map<String, Object> styleWidthAlignRight = Map.of(
                com.xdp.document.utils.Constants.ALIGN_KEY,
                com.xdp.document.utils.Constants.ALIGN_RIGHT_KEY,
                "format", "#,##0",
                "isWrapText", false,
                "width", 20d
        );

        addHeader(renderHeaderExcel, "stt", "index", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "lender", "Ngân hàng", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "contractCode", "Mã hợp đồng tín dụng", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "profileCode", "Mã hồ sơ vay/tiền gửi", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "profileName", "Tên hồ sơ vay/tiền gửi", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "currency", "Loại tiền", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "exchangeRate", "Tỷ giá", styleWidthAlignRight, styleWidthRow);
        addHeader(renderHeaderExcel, "loanAmountFcy", "Giá trị khoản vay (nguyên tệ)", styleWidthAlignRight, styleWidthRow);
        addHeader(renderHeaderExcel, "loanAmountLcy", "Giá trị khoản vay (quy đổi)", styleWidthAlignRight, styleWidthRow);
        addHeader(renderHeaderExcel, "limitAmount", "Hạn mức hợp đồng", styleWidthAlignRight, styleWidthRow);
        addHeader(renderHeaderExcel, "totalDisbursedAmountFcy", "Tổng tiền đã giải ngân (nguyên tệ)", styleWidthAlignRight, styleWidthRow);
        addHeader(renderHeaderExcel, "totalDisbursedAmountLcy", "Tổng tiền đã giải ngân (quy đổi)", styleWidthAlignRight, styleWidthRow);
        addHeader(renderHeaderExcel, "balance", "Hạn mức khả dụng", styleWidthAlignRight, styleWidthRow);

        /*addHeader(renderHeaderExcel, "productType", "Loại sản phẩm tài chính", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "term", "Thời hạn", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "effectiveDate", "Thời gian gửi", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "maturityDate", "Ngày đáo hạn", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "disbursementDate", "Ngày giải ngân", styleAlignLeft, styleWidthRow);
        addHeader(renderHeaderExcel, "totalPrincipalPaidFcy", "Tổng tiền gốc đã trả (nguyên tệ)", styleWidthAlignRight, styleWidthRow);
        addHeader(renderHeaderExcel, "totalPrincipalPaidLcy", "Tổng tiền gốc đã trả (quy đổi)", styleWidthAlignRight, styleWidthRow);
        addHeader(renderHeaderExcel, "totalInterestFcy", "Tổng tiền lãi (nguyên tệ)", styleWidthAlignRight, styleWidthRow);
        addHeader(renderHeaderExcel, "totalInterestLcy", "Tổng tiền lãi (quy đổi)", styleWidthAlignRight, styleWidthRow);
        addHeader(renderHeaderExcel, "totalInterestPaidFcy", "Tổng tiền lãi đã trả (nguyên tệ)", styleWidthAlignRight, styleWidthRow);
        addHeader(renderHeaderExcel, "totalInterestPaidLcy", "Tổng tiền lãi đã trả (quy đổi)", styleWidthAlignRight, styleWidthRow);
        addHeader(renderHeaderExcel, "remainingPrincipalFcy", "Số dư nợ gốc còn lại (nguyên tệ)", styleWidthAlignRight, styleWidthRow);
        addHeader(renderHeaderExcel, "remainingPrincipalLcy", "Số dư nợ gốc còn lại (quy đổi)", styleWidthAlignRight, styleWidthRow);
        addHeader(renderHeaderExcel, "interestRate", "Lãi suất (%)", styleWidthAlignRight, styleWidthRow);*/

        return ExcelUtils.convertToHeaders(renderHeaderExcel);
    }

    private Map<String, Object> createColumnStyle(
            Map<String, Object> baseStyle,
            String key,
            Map<String, Object> styleWidthRow
    ) {
        Map<String, Object> style = new HashMap<>(baseStyle);

        if (styleWidthRow.containsKey(key)) {
            style.put("widthRow", Map.of(key, styleWidthRow.get(key)));
        }

        return style;
    }

    private void addHeader(
            Map<String, ExcelHeaderDTO> headers,
            String key,
            String title,
            Map<String, Object> baseStyle,
            Map<String, Object> styleWidthRow
    ) {
        headers.put(key, new ExcelHeaderDTO(title, createColumnStyle(baseStyle, key, styleWidthRow)));
    }

    private void validateExportInput(MultipartFile file, String jsonData) {
        if (ObjectUtils.isEmpty(jsonData) && (file == null || file.isEmpty())) {
            throw new BusinessException("treasury-profile-not-input");
        }
    }

    private void appendBodyRows(
            List<TreasuryProfileReportDTO> data,
            List<ExcelRow> excelRows
    ) {
        Map<String, Object> styleAlignLeft = createStyleAlignLeft();

        int rowIndex = 1;

        for (TreasuryProfileReportDTO treasuryProfile : data) {
            Map<String, Object> rowData = new LinkedHashMap<>();

            rowData.put("stt", rowIndex++);
            rowData.put("lender", treasuryProfile.getLender());
            rowData.put("contractCode", treasuryProfile.getContractCode());
            rowData.put("profileCode", treasuryProfile.getCode());
            rowData.put("profileName", treasuryProfile.getName());
            rowData.put("currency", treasuryProfile.getCurrency());
            rowData.put("exchangeRate", treasuryProfile.getExchangeRate());
            rowData.put("loanAmountLcy", treasuryProfile.getLoanAmountLcy());
            rowData.put("loanAmountFcy", treasuryProfile.getLoanAmountFcy());
            rowData.put("limitAmount", treasuryProfile.getLimitAmount());
            rowData.put("totalDisbursedAmountLcy", treasuryProfile.getTotalDisbursedAmountLcy());
            rowData.put("totalDisbursedAmountFcy", treasuryProfile.getTotalDisbursedAmountFcy());
            rowData.put("balance", treasuryProfile.getBalance());

            /*rowData.put("productType", treasuryProfile.getProductType());
            rowData.put("disbursementDate", treasuryProfile.getDisbursementDate());
            rowData.put("maturityDate", treasuryProfile.getMaturityDate());
            rowData.put("totalPrincipalPaidLcy", treasuryProfile.getTotalPrincipalPaidLcy());
            rowData.put("totalPrincipalPaidFcy", treasuryProfile.getTotalPrincipalPaidFcy());
            rowData.put("totalInterestLcy", treasuryProfile.getTotalInterestLcy());
            rowData.put("totalInterestFcy", treasuryProfile.getTotalInterestFcy());
            rowData.put("totalInterestPaidLcy", treasuryProfile.getTotalInterestPaidLcy());
            rowData.put("totalInterestPaidFcy", treasuryProfile.getTotalInterestPaidFcy());
            rowData.put("remainingPrincipalLcy", treasuryProfile.getRemainingPrincipalLcy());
            rowData.put("remainingPrincipalFcy", treasuryProfile.getRemainingPrincipalFcy());
            rowData.put("interestRate", treasuryProfile.getInterestRate());
            rowData.put("borrower", treasuryProfile.getBorrower());
            rowData.put("term", getTerm(treasuryProfile.getTerm(), treasuryProfile.getTermUnit()));
            rowData.put("effectiveDate", treasuryProfile.getEffectiveDate());*/

            ExcelRow excelRow = new ExcelRow();
            excelRow.setStyle(styleAlignLeft);
            excelRow.setData(rowData);

            excelRows.add(excelRow);
        }
    }

    private void appendSumRow(List<TreasuryProfileReportDTO> data, List<ExcelRow> excelRows) {

        BigDecimal totalLoanAmountFcy = sum(data, TreasuryProfileReportDTO::getLoanAmountFcy);
        BigDecimal totalLoanAmountLcy = sum(data, TreasuryProfileReportDTO::getLoanAmountLcy);
        BigDecimal totalLimitAmount = sum(data, TreasuryProfileReportDTO::getLimitAmount);
        BigDecimal totalDisbursedAmountLcy = sum(data, TreasuryProfileReportDTO::getTotalDisbursedAmountLcy);
        BigDecimal totalDisbursedAmountFcy = sum(data, TreasuryProfileReportDTO::getTotalDisbursedAmountFcy);
        BigDecimal totalBalance = sum(data, TreasuryProfileReportDTO::getBalance);

        /*BigDecimal totalPrincipalPaidFcy = sum(data, TreasuryProfileReportDTO::getTotalPrincipalPaidFcy);
        BigDecimal totalInterestFcy = sum(data, TreasuryProfileReportDTO::getTotalInterestFcy);
        BigDecimal totalInterestPaidFcy = sum(data, TreasuryProfileReportDTO::getTotalInterestPaidFcy);
        BigDecimal remainingPrincipalFcy = sum(data, TreasuryProfileReportDTO::getRemainingPrincipalFcy);*/

        Map<String, Object> sumRow = new LinkedHashMap<>();

        sumRow.put("stt", "Tổng cộng");
        sumRow.put("loanAmountFcy", totalLoanAmountFcy);
        sumRow.put("loanAmountLcy", totalLoanAmountLcy);
        sumRow.put("limitAmount", totalLimitAmount);
        sumRow.put("totalDisbursedAmountLcy", totalDisbursedAmountLcy);
        sumRow.put("totalDisbursedAmountFcy", totalDisbursedAmountFcy);
        sumRow.put("balance", totalBalance);

        /*sumRow.put("totalPrincipalPaidFcy", totalPrincipalPaidFcy);
        sumRow.put("totalInterestFcy", totalInterestFcy);
        sumRow.put("totalInterestPaidFcy", totalInterestPaidFcy);
        sumRow.put("remainingPrincipalFcy", totalBalance);*/

        // Style Column Row Sum
        Map<String, Object> style = Map.of(
                "mergeColumn", 7,
                com.xdp.document.utils.Constants.FONT_STYLE_KEY, List.of("B"),
                com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_CENTER_KEY
        );

        ExcelRow excelRow = new ExcelRow();
        excelRow.setData(sumRow);
        excelRow.setStyle(Map.of("stt", style));
        excelRows.add(excelRow);
    }

    private void appendBodyRowsGroupedByCurrency(
            List<TreasuryProfileReportDTO> data,
            List<ExcelRow> excelRows
    ) {
        Map<String, List<TreasuryProfileReportDTO>> groupedData =
                data.stream().collect(Collectors.groupingBy(
                        TreasuryProfileReportDTO::getCurrency,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        int rowIndex = 1;

        for (Map.Entry<String, List<TreasuryProfileReportDTO>> entry : groupedData.entrySet()) {

            List<TreasuryProfileReportDTO> currencyData = entry.getValue();

            // Append detail rows
            List<ExcelRow> bodyRows = new ArrayList<>();
            appendBodyRows(currencyData, bodyRows);

            // Reset STT according to entire report
            for (ExcelRow row : bodyRows) {
                row.getData().put("stt", rowIndex++);
                excelRows.add(row);
            }

            // Append subtotal immediately after currency group
            appendSumRow(currencyData, excelRows);
        }
    }

    private BigDecimal sum(List<TreasuryProfileReportDTO> data, Function<TreasuryProfileReportDTO, BigDecimal> mapper) {
        return data.stream()
                .map(mapper)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private Map<String, Object> createStyleAlignLeft() {
        return Map.of(
                com.xdp.document.utils.Constants.ALIGN_KEY,
                com.xdp.document.utils.Constants.ALIGN_LEFT_KEY
        );
    }

    private Map<String, Object> createReportTemplate(TreasuryProfileReportRequest reportRequest,
                                                     List<TreasuryProfileReportDTO> data,
                                                     Long cid) {
        List<Object[]> resultList = treasuryProfileRepo.getCompanyInfo(cid);

        String companyName = "";
        String address = "";

        if (!resultList.isEmpty()) {
            Object[] row = resultList.getFirst();

            companyName = row.length > 0 && row[0] != null
                    ? (String) row[0]
                    : "";

            address = row.length > 1 && row[1] != null
                    ? (String) row[1]
                    : "";
        }

        Instant fromDate = reportRequest.getDisbursementDateFrom();
        Instant toDate = reportRequest.getDisbursementDateTo();

        if (fromDate == null && data != null && !data.isEmpty()) {
            fromDate = data.getFirst().getDisbursementDate();
        }

        if (toDate == null && data != null && !data.isEmpty()) {
            toDate = data.getLast().getDisbursementDate();
        }

        Map<String, Object> template = new HashMap<>();

        template.put("reportTitle", "Báo cáo hồ sơ vay Tiền gửi".toUpperCase());
        template.put("companyName", companyName.toUpperCase());
        template.put("fromDate", ExcelUtils.formatDate(fromDate));
        template.put("toDate", ExcelUtils.formatDate(toDate));
        template.put("address", address);

        return template;
    }

    private Map<String, Object> createStyleWidthRow() {
        Map<String, Object> styleWidthRow = new LinkedHashMap<>();

        styleWidthRow.put("stt", 5D);
        styleWidthRow.put("profileName", 40D);
        styleWidthRow.put("profileCode", 20D);
        styleWidthRow.put("contractCode", 20D);
        styleWidthRow.put("productType", 40D);
        styleWidthRow.put("lender", 40D);
        styleWidthRow.put("borrower", 40D);

        return styleWidthRow;
    }

    /*private String getTerm(Integer term, String termUnit) {
        if (term == null || termUnit == null) {
            return "";
        }

        String unit = switch (termUnit.toLowerCase()) {
            case "day" -> "ngày";
            case "month" -> "tháng";
            case "year" -> "năm";
            default -> "";
        };

        return unit.isEmpty() ? "" : term + " " + unit;
    }*/

    /**
     * "Hạn mức hợp đồng" + "Hạn mức khả dụng" cho màn HSV khi chọn hợp đồng. Tính tại chỗ (tổng hạn mức
     * từ contract-service, đã giải ngân từ DB kế toán) — không còn đọc/ghi bảng EContractBalance.
     */
    public EContractBalanceDTO getByContractId(Long cid, String uid, Long contractId) {
        //ContractCreditGuard.Snapshot s = contractCreditGuard.snapshot(cid, uid, contractId);
        ErpContract contract = erpContractRepo.findByCompanyIdAndId(cid, contractId);
        if (contract == null) {
            throw new BusinessException(Constants.ValidationCode.contract_not_found);
        }

        ErpContractBalance balance = erpContractBalanceRepo.findByCompanyIdAndContractId(cid, contractId);
        // chua co balance thi tao moi
        if (balance == null) {
            balance = ErpContractBalance.of(cid, uid, contract);
            balance = erpContractBalanceRepo.save(balance);
        }

        return ErpContractBalance.toDTO(balance);
    }

    /** HSV còn hiệu lực gắn hợp đồng, kèm số đã giải ngân thực tế — contract-service hiển thị ở tab Hợp đồng tín dụng. */
    public List<ContractLoanProfileDTO> getLoanProfilesByContract(Long cid, Long contractId) {
        return treasuryProfileRepo
                .findByCompanyIdAndContractIdAndStatusOrderByEffectiveDateAscIdAsc(cid, contractId, Constants.ENTITY_ACTIVE)
                .stream().map(ContractLoanProfileDTO::of).toList();
    }

    private static BigDecimal lcyOf(BigDecimal amount, BigDecimal exchangeRate) {
        BigDecimal a = Optional.ofNullable(amount).orElse(BigDecimal.ZERO);
        return a.multiply(Optional.ofNullable(exchangeRate).orElse(BigDecimal.ONE));
    }

    private static void applyCreditSnapshot(TreasuryProfileDTO dto, ContractCreditGuard.Snapshot s) {
        if (s == null) return;
        dto.setLimitAmount(s.totalLimit());
        dto.setBalance(s.available());
    }

    /**
     * Sửa HSV đổi số tiền / tỷ giá / hợp đồng ⇒ kiểm lại như lúc tạo, trên phần CHƯA giải ngân của
     * chính HSV này (phần đã giải ngân đã nằm trong Σ đã giải ngân của hợp đồng).
     */
    private void checkCreditOnUpdate(Long cid, String uid, TreasuryProfile current, TreasuryProfileDTO dto) {
        Long newContractId = dto.getContractId();
        if (newContractId == null) return;
        BigDecimal newLcy = lcyOf(dto.getAmount(), dto.getExchangeRate());
        boolean sameContract = Objects.equals(newContractId, current.getContractId());
        boolean amountChanged = newLcy.compareTo(lcyOf(current.getAmount(), current.getExchangeRate())) != 0;
        if (sameContract && !amountChanged) return;
        // Đổi sang hợp đồng khác thì phần đã giải ngân của HSV này cũng chuyển theo ⇒ tính cả số tiền.
        BigDecimal ownDisbursed = Optional.ofNullable(current.getTotalDisbursedAmountLcy()).orElse(BigDecimal.ZERO);
        BigDecimal requested = sameContract ? newLcy.subtract(ownDisbursed) : newLcy;
        applyCreditSnapshot(dto, contractCreditGuard.assertCanCreateProfile(cid, uid, newContractId, requested));
    }

    private void releaseContractBalance(Long cid, TreasuryProfile profile){
        if (profile == null
                || Constants.PROFILE_TYPE.CAPITAL_CONTRIBUTION.v().equals(profile.getProfileType())
                || Constants.PROFILE_TYPE.CAPITAL_CONTRIBUTION_RECEIVED.v().equals(profile.getProfileType())
                || profile.getContractId() == null
                || profile.getAmount() == null) {
            return;
        }

        // profileType = null là dữ liệu LOAN/DEPOSIT cũ trước khi bổ sung phân loại hồ sơ.
        ErpContractBalance balance = erpContractBalanceRepo.findByCompanyIdAndContractIdForUpdate(
                cid, profile.getContractId()).orElse(null);
        if (balance == null || balance.getBalance() == null) {
            return;
        }

        balance.setBalance(balance.getBalance().add(profile.getAmount()));
        erpContractBalanceRepo.save(balance);
    }


    private Instant getEarliestAffectedInterestEffectiveDate(
            TreasuryProfileDTO headerDTO,
            Long treasuryProfileId
    ) {
        // 1. Lấy cấu hình lãi suất hiện tại trong DB
        List<TreasuryInterest> oldInterests =
                treasuryInterestRepo.findByTreasuryProfileIdOrderByEffectiveDateAsc(
                        treasuryProfileId
                );

        // 2. Lấy cấu hình lãi suất gửi lên
        List<TreasuryInterestDTO> newInterestDTOs =
                Optional.ofNullable(headerDTO.getTreasuryInterests())
                        .orElse(Collections.emptyList());

        // 3. Chỉ xét các cấu hình ACTIVE
        List<InterestRateConfig> oldConfigs = oldInterests.stream()
                .filter(i -> "ACTIVE".equals(i.getState()))
                .filter(i -> i.getEffectiveDate() != null)
                .map(this::toInterestRateConfig)
                .toList();

        List<InterestRateConfig> newConfigs = newInterestDTOs.stream()
                .filter(i -> "ACTIVE".equals(i.getState()))
                .filter(i -> i.getEffectiveDate() != null)
                .map(this::toInterestRateConfig)
                .toList();

        // 4. Tập hợp tất cả các mốc ngày hiệu lực của lịch cũ và lịch mới
        // Chỉ cần so sánh tại các mốc này vì giữa hai mốc,
        // cấu hình lãi suất áp dụng không thay đổi.
        SortedSet<Instant> effectiveDates = new TreeSet<>();

        oldConfigs.stream()
                .map(InterestRateConfig::effectiveDate)
                .forEach(effectiveDates::add);

        newConfigs.stream()
                .map(InterestRateConfig::effectiveDate)
                .forEach(effectiveDates::add);

        // 5. Tìm mốc đầu tiên mà cấu hình lãi suất áp dụng khác nhau
        for (Instant effectiveDate : effectiveDates) {

            InterestRateConfig oldConfig =
                    findApplicableInterestConfig(oldConfigs, effectiveDate);

            InterestRateConfig newConfig =
                    findApplicableInterestConfig(newConfigs, effectiveDate);

            if (!sameInterestRateConfig(oldConfig, newConfig)) {
                return effectiveDate;
            }
        }

        // Lịch lãi trước và sau không có khác biệt
        return null;
    }

    /**
     * Tìm cấu hình lãi suất ACTIVE có ngày hiệu lực gần nhất
     * nhưng không vượt quá ngày cần kiểm tra.
     */
    private InterestRateConfig findApplicableInterestConfig(
            List<InterestRateConfig> configs,
            Instant targetDate
    ) {
        return configs.stream()
                .filter(config -> !config.effectiveDate().isAfter(targetDate))
                .max(Comparator.comparing(InterestRateConfig::effectiveDate))
                .orElse(null);
    }

    /**
     * So sánh hai cấu hình lãi suất.
     * Không so sánh effectiveDate vì ngày hiệu lực đã được dùng
     * để xác định cấu hình nào đang được áp dụng tại từng mốc.
     */
    private boolean sameInterestRateConfig(
            InterestRateConfig oldConfig,
            InterestRateConfig newConfig
    ) {
        if (oldConfig == null || newConfig == null) {
            return oldConfig == newConfig;
        }

        List<Object> oldValues = oldConfig.values();
        List<Object> newValues = newConfig.values();

        if (oldValues.size() != newValues.size()) {
            return false;
        }

        for (int i = 0; i < oldValues.size(); i++) {
            if (!sameInterestValue(oldValues.get(i), newValues.get(i))) {
                return false;
            }
        }

        return true;
    }

    /**
     * So sánh giá trị, xử lý BigDecimal bằng compareTo
     * để tránh khác biệt do scale (8.0 và 8.00).
     */
    private boolean sameInterestValue(Object oldValue, Object newValue) {
        if (oldValue instanceof BigDecimal oldDecimal
                && newValue instanceof BigDecimal newDecimal) {
            return oldDecimal.compareTo(newDecimal) == 0;
        }

        return Objects.equals(oldValue, newValue);
    }

    /**
     * Chuyển entity sang cấu hình dùng để so sánh.
     */
    private InterestRateConfig toInterestRateConfig(TreasuryInterest interest) {
        return new InterestRateConfig(
                interest.getEffectiveDate(),
                Arrays.asList(
                        interest.getInterestType(),
                        interest.getInterestRate(),
                        interest.getOverdueInterestRate(),
                        interest.getInterestCalculationMethod(),
                        interest.getReferenceRate(),
                        interest.getMarginRate(),
                        interest.getOverdueMultiplier(),
                        interest.getDayCountConvention(),
                        interest.getPrincipalBasis(),
                        interest.getCompoundFrequency()
                )
        );
    }

    //Chuyển DTO sang cấu hình dùng để so sánh
    private InterestRateConfig toInterestRateConfig(TreasuryInterestDTO interest) {
        return new InterestRateConfig(
                interest.getEffectiveDate(),
                Arrays.asList(
                        interest.getInterestType(),
                        interest.getInterestRate(),
                        interest.getOverdueInterestRate(),
                        interest.getInterestCalculationMethod(),
                        interest.getReferenceRate(),
                        interest.getMarginRate(),
                        interest.getOverdueMultiplier(),
                        interest.getDayCountConvention(),
                        interest.getPrincipalBasis(),
                        interest.getCompoundFrequency()
                )
        );
    }

    //Cấu hình lãi suất tại một mốc thời gian
    private record InterestRateConfig(
            Instant effectiveDate,
            List<Object> values
    ) {
    }

    private void validateInterestTimeline(
            List<TreasuryInterest> interests,
            Instant contractEffectiveDate
    ) {
        ZoneId zoneId = ZoneId.systemDefault();

        // Chỉ xét các cấu hình ACTIVE
        List<TreasuryInterest> activeInterests = interests.stream()
                .filter(i -> "ACTIVE".equals(i.getState()))
                .toList();

        if (activeInterests.isEmpty() || contractEffectiveDate == null) {
            throw new BusinessException(Constants.ValidationCode.interest_config_not_found);
        }

        // 1. Tất cả cấu hình phải có ngày hiệu lực
        // và ngày hiệu lực phải là ngày đầu tháng
        for (TreasuryInterest interest : interests) {
            if (interest.getEffectiveDate() == null) {
                throw new BusinessException(Constants.ValidationCode.invalid_interest_config);
            }

            LocalDate effectiveDate = interest.getEffectiveDate()
                    .atZone(zoneId)
                    .toLocalDate();

            if (effectiveDate.getDayOfMonth() != 1) {
                throw new BusinessException(Constants.ValidationCode.invalid_interest_config);
            }
        }

        // 2. Không được có hai cấu hình ACTIVE trùng ngày hiệu lực
        Set<LocalDate> activeEffectiveDates = new HashSet<>();

        for (TreasuryInterest interest : activeInterests) {
            LocalDate effectiveDate = interest.getEffectiveDate()
                    .atZone(zoneId)
                    .toLocalDate();

            if (!activeEffectiveDates.add(effectiveDate)) {
                throw new BusinessException(Constants.ValidationCode.invalid_interest_config);
            }
        }

        // 3. Phải có ít nhất một cấu hình ACTIVE
        // áp dụng được từ tháng hiệu lực hợp đồng
        LocalDate contractStart = contractEffectiveDate
                .atZone(zoneId)
                .toLocalDate()
                .withDayOfMonth(1);

        boolean hasContractInterest = activeInterests.stream()
                .anyMatch(interest -> {
                    LocalDate effectiveDate = interest.getEffectiveDate()
                            .atZone(zoneId)
                            .toLocalDate();

                    return !effectiveDate.isAfter(contractStart);
                });

        if (!hasContractInterest) {
            throw new BusinessException(Constants.ValidationCode.invalid_interest_config);
        }
    }


}
