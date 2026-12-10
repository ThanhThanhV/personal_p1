package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.new_feature.dto.TreasuryHeaderDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDTO;
import com.xdp.erp.accounting.new_feature.model.*;
import com.xdp.erp.accounting.new_feature.repo.*;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.CollectionUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryInterestService {

    private final TreasuryProfileRepo treasuryProfileRepo;
    private final TreasuryInterestRepo treasuryInterestRepo;
    private final TreasuryForecastRepo treasuryForecastRepo;
    private final TreasuryTransactionRepo treasuryTransactionRepo;
    private final TreasuryHeaderRepo treasuryHeaderRepo;
    private final TransactionPaymentHistoryRepo transactionPaymentHistoryRepo;
    private final TreasuryRepaymentHistoryRepo treasuryRepaymentHistoryRepo;

    private final TreasuryHeaderService treasuryHeaderService;
    private final TreasuryForecastService treasuryForecastService;
    private final TreasuryTransactionService treasuryTransactionService;
    private final TreasuryCalculator calculator;


    @Transactional
    public void recalculatePaidInterestForecasts(
            Long cid,
            String uid,
            Long treasuryProfileId,
            Instant earliestEffectiveDate,
            Long profileHistoryId,
            Long version
    ) {
        TreasuryProfile profile = treasuryProfileRepo
                .findByIdAndCompanyIdAndStatus(
                        treasuryProfileId, cid, Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException(
                        Constants.ValidationCode.treasury_profile_not_found));

        List<TreasuryInterest> interests =
                treasuryInterestRepo.findByTreasuryProfileIdAndStateOrderByEffectiveDateAsc(
                        treasuryProfileId, "ACTIVE");

        if (CollectionUtils.isEmpty(interests)) {
            throw new BusinessException(
                    Constants.ValidationCode.interest_config_not_found);
        }

        List<TreasuryForecast> forecasts =
                treasuryForecastRepo.findByTreasuryProfileIdOrderByPaymentDateAsc(
                        treasuryProfileId);

        if (CollectionUtils.isEmpty(forecasts)) {
            throw new BusinessException(
                    Constants.ValidationCode.forecast_not_found);
        }

        List<TreasuryForecast> affectedForecasts = forecasts.stream()
                .filter(f -> f.getPeriodFrom() != null && f.getPeriodTo() != null)
                .filter(f -> f.getPeriodTo().isAfter(earliestEffectiveDate))
                .toList();

        if (affectedForecasts.isEmpty()) {
            return;
        }

        List<Instant> principalDates =
                treasuryForecastService.generatePrincipalDates(profile);

        for (TreasuryForecast forecast : affectedForecasts) {

            BigDecimal openingPrincipal = Optional
                    .ofNullable(forecast.getOpeningPrincipalBalance())
                    .orElse(BigDecimal.ZERO);

            BigDecimal interestDue = calculator.calculateInterestDue(
                    profile,
                    forecast.getPeriodFrom(),
                    forecast.getPeriodTo(),
                    interests,
                    principalDates,
                    openingPrincipal,
                    profile.getBaseDays()
            );

            String detail = calculator.buildInterestCalculationDetail(
                    profile,
                    forecast.getPeriodFrom(),
                    forecast.getPeriodTo(),
                    interests,
                    principalDates,
                    openingPrincipal,
                    profile.getBaseDays()
            );

            interestDue = round(interestDue);

            BigDecimal principalDue = Optional
                    .ofNullable(forecast.getPrincipalDue())
                    .orElse(BigDecimal.ZERO);

            BigDecimal feeDue = Optional
                    .ofNullable(forecast.getFeeDue())
                    .orElse(BigDecimal.ZERO);

            BigDecimal paidAmount = Optional
                    .ofNullable(forecast.getPaidAmount())
                    .orElse(BigDecimal.ZERO);

            BigDecimal totalDue = round(
                    principalDue.add(interestDue).add(feeDue));

            forecast.setInterestDue(interestDue);
            forecast.setInterestCalculationDetail(detail);
            forecast.setTotalDue(totalDue);
            forecast.setRemainingAmount(round(totalDue.subtract(paidAmount)));

            // Xử lý transaction cũ, transaction hủy, transaction mới
            // và lưu lịch sử thay đổi
            processTreasuryTransactionInterest(
                    cid,
                    uid,
                    forecast,
                    profile,
                    profileHistoryId,
                    version
            );
        }

        treasuryForecastRepo.saveAll(affectedForecasts);

        BigDecimal totalInterest = forecasts.stream()
                .map(TreasuryForecast::getInterestDue)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        updateProfile(profile, round(totalInterest));
    }

    private void processTreasuryTransactionInterest(
            Long cid,
            String uid,
            TreasuryForecast forecast,
            TreasuryProfile profile,
            Long profileHistoryId,
            Long version
    ) {
        List<TreasuryTransaction> transactions =
                treasuryTransactionRepo.findByForecastIdAndCancelStatus(
                        forecast.getId(),
                        Constants.CANCEL_STATUS_NORMAL
                );

        if (CollectionUtils.isEmpty(transactions)) {
            return;
        }

        List<TreasuryRepaymentHistory> histories = new ArrayList<>();
        List<Long> rootTransactionIdsToSync = new ArrayList<>();

        for (TreasuryTransaction transaction : transactions) {

            if (!Constants.TREASURY_TRANSACTION_TYPE.interest.v()
                    .equals(transaction.getType())) {
                continue;
            }

            Long cancelTransactionId = null;
            Long newTransactionId;

            Map<Long, Long> cancelHeaderMapping = new LinkedHashMap<>();

            if (Constants.WORKFLOW_STATUS.approved.v()
                    .equals(transaction.getTreasuryTransactionState())) {

                // 1. Tạo transaction hủy transaction cũ
                TreasuryTransactionDTO cancel =
                        treasuryTransactionService.getDetail(
                                cid, uid, transaction.getId());

                cancel.setRootDocumentNumber(cancel.getDocumentNumber());
                cancel.setDocumentNumber(null);
                cancel.setCancelFromId(cancel.getId());
                cancel.setId(null);
                cancel.setCancelStatus(Constants.CANCEL_STATUS_OPEN);

                cancel = treasuryTransactionService.create(cid, uid, cancel);

                cancelTransactionId = cancel.getId();
                rootTransactionIdsToSync.add(cancelTransactionId);

                // 2. Tạo transaction lãi mới
                TreasuryTransactionDTO newTransaction =
                        treasuryForecastService.createTreasuryTransactionByUpdateInterest(
                                cid, uid, forecast, profile);

                newTransactionId = newTransaction.getId();
                rootTransactionIdsToSync.add(newTransactionId);

                // 3. Hủy các Header thanh toán của transaction cũ
                cancelHeaderMapping = processCancelPaymentForTransaction(
                        cid, uid, transaction.getId());

            } else if (
                    Constants.WORKFLOW_STATUS.draft.v()
                            .equals(transaction.getTreasuryTransactionState())
                            || Constants.WORKFLOW_STATUS.waiting.v()
                            .equals(transaction.getTreasuryTransactionState())
            ) {

                // 1. Reject transaction cũ
                treasuryTransactionService.sendRequest(
                        cid,
                        transaction.getId(),
                        uid,
                        Constants.WORKFLOW_STATUS.reject.v(),
                        null,
                        null
                );

                // 2. Tạo transaction mới
                TreasuryTransactionDTO newTransaction =
                        treasuryForecastService.createTreasuryTransactionByUpdateInterest(
                                cid, uid, forecast, profile);

                newTransactionId = newTransaction.getId();

            } else {
                continue;
            }

            // 4. Đồng bộ trạng thái transaction hủy và transaction mới
            for (Long rootTransactionId : rootTransactionIdsToSync) {
                Map<String, Object> payload = new HashMap<>();
                payload.put("rootId", rootTransactionId);

                treasuryTransactionService.finishRequest(
                        cid,
                        uid,
                        payload,
                        Constants.WORKFLOW_STATUS.approved.v()
                );
            }

            rootTransactionIdsToSync.clear();

            // 5. Lưu lịch sử
            histories.addAll(buildRepaymentHistories(
                    profile.getId(),
                    profileHistoryId,
                    forecast.getId(),
                    version,
                    transaction.getId(),
                    cancelTransactionId,
                    newTransactionId,
                    cancelHeaderMapping,
                    uid
            ));
        }

        treasuryRepaymentHistoryRepo.saveAll(histories);
    }

    public void cancelPaymentsForDisbursement(Long cid, String uid, Long treasuryProfileId) {
        TreasuryTransaction disbursement = treasuryTransactionRepo
                .findByTreasuryProfileIdAndCompanyIdAndType(
                        treasuryProfileId,
                        cid,
                        Constants.TREASURY_TRANSACTION_TYPE.disbursement.v())
                .orElse(null);

        if (disbursement == null) {
            return;
        }

        // Dùng lại luồng hủy thanh toán hiện có:
        // - Header đã duyệt: tạo chứng từ đảo và finishRequest để đảo GL.
        // - Header nháp/chờ duyệt: từ chối header, không phát sinh GL đảo.
        processCancelPaymentForTransaction(cid, uid, disbursement.getId());
    }

    private Map<Long, Long> processCancelPaymentForTransaction(
            Long cid,
            String uid,
            Long transactionId
    ) {
        List<TransactionPaymentHistory> records =
                transactionPaymentHistoryRepo
                        .findByTreasuryTransactionIdAndCompanyId(
                                transactionId, cid);

        Map<Long, Long> cancelHeaderMapping = new LinkedHashMap<>();

        if (CollectionUtils.isEmpty(records)) {
            return cancelHeaderMapping;
        }

        Set<Long> headerIds = records.stream()
                // Bỏ history của phiếu hủy.
                .filter(record -> record.getReferenceId() == null)
                .map(TransactionPaymentHistory::getTreasuryHeaderId)
                .filter(Objects::nonNull)
                // Chỉ đảo phiếu gốc còn hiệu lực và chưa có phiếu hủy được tạo.
                .filter(headerId -> {
                    TreasuryHeader header = treasuryHeaderRepo
                            .findByCompanyIdAndId(cid, headerId)
                            .orElse(null);
                    if (header == null
                            || !Objects.equals(header.getStatus(), Constants.ENTITY_ACTIVE)
                            || (header.getCancelStatus() != null
                            && !Objects.equals(header.getCancelStatus(), Constants.CANCEL_STATUS_NORMAL))) {
                        return false;
                    }

                    return !treasuryHeaderRepo
                            .existsByCompanyIdAndStatusAndCancelFromIdAndTransactionStageNot(
                                    cid,
                                    Constants.ENTITY_ACTIVE,
                                    headerId,
                                    Constants.TRANSACTION_HEADER_STATUS.reject.v()
                            );
                })
                .collect(Collectors.toCollection(LinkedHashSet::new));

        List<Long> rootHeaderIdsToSync = new ArrayList<>();

        for (Long headerId : headerIds) {

            TreasuryHeaderDTO header =
                    treasuryHeaderService.getDetail(cid, uid, headerId);

            if (Constants.WORKFLOW_STATUS.approved.v()
                    .equals(header.getTransactionStage())) {

                TreasuryHeaderDTO cancel = treasuryHeaderService.getDetail(
                        cid, uid, headerId);

                cancel.setRootDocumentNumber(cancel.getDocumentNumber());
                cancel.setDocumentNumber(null);
                cancel.setCancelFromId(cancel.getId());
                cancel.setId(null);
                cancel.setCancelStatus(Constants.CANCEL_STATUS_OPEN);

                cancel = treasuryHeaderService.create(cid, uid, cancel);

                cancelHeaderMapping.put(headerId, cancel.getId());
                rootHeaderIdsToSync.add(cancel.getId());

            } else if (
                    Constants.WORKFLOW_STATUS.waiting.v()
                            .equals(header.getTransactionStage())
                            || Constants.WORKFLOW_STATUS.draft.v()
                            .equals(header.getTransactionStage())
            ) {

                treasuryHeaderService.sendRequest(
                        cid,
                        headerId,
                        uid,
                        Constants.WORKFLOW_STATUS.reject.v(),
                        null,
                        null
                );

                // Header bị reject, không có Header hủy
                cancelHeaderMapping.put(headerId, null);
            }
        }

        for (Long rootId : rootHeaderIdsToSync) {
            Map<String, Object> payload = new HashMap<>();
            payload.put("rootId", rootId);

            treasuryHeaderService.finishRequest(
                    cid,
                    uid,
                    payload,
                    Constants.WORKFLOW_STATUS.approved.v()
            );
        }

        return cancelHeaderMapping;
    }

    private void updateProfile(TreasuryProfile profile, BigDecimal totalInterest) {
        profile.setTotalInterestLcy(totalInterest.multiply(profile.getExchangeRate()));
        profile.setTotalInterestFcy(totalInterest);
        treasuryProfileRepo.save(profile);
    }

    private BigDecimal round(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value.setScale(0, RoundingMode.HALF_UP);
    }

    private List<TreasuryRepaymentHistory> buildRepaymentHistories(
            Long profileId,
            Long profileHistoryId,
            Long forecastId,
            Long version,
            Long oldTransactionId,
            Long cancelTransactionId,
            Long newTransactionId,
            Map<Long, Long> cancelHeaderMapping,
            String uid
    ) {
        List<TreasuryRepaymentHistory> histories = new ArrayList<>();

        // Transaction cũ chưa có Header thanh toán
        if (cancelHeaderMapping.isEmpty()) {
            histories.add(buildRepaymentHistory(
                    profileId,
                    profileHistoryId,
                    forecastId,
                    version,
                    oldTransactionId,
                    cancelTransactionId,
                    newTransactionId,
                    null,
                    null
            ));

            return histories;
        }

        // Mỗi Header cũ tạo một record lịch sử
        cancelHeaderMapping.forEach((oldHeaderId, cancelHeaderId) ->
                histories.add(buildRepaymentHistory(
                        profileId,
                        profileHistoryId,
                        forecastId,
                        version,
                        oldTransactionId,
                        cancelTransactionId,
                        newTransactionId,
                        oldHeaderId,
                        cancelHeaderId
                ))
        );

        return histories;
    }

    private TreasuryRepaymentHistory buildRepaymentHistory(
            Long profileId,
            Long profileHistoryId,
            Long forecastId,
            Long version,
            Long oldTransactionId,
            Long cancelTransactionId,
            Long newTransactionId,
            Long oldHeaderId,
            Long cancelHeaderId
    ) {
        TreasuryRepaymentHistory history = new TreasuryRepaymentHistory();

        history.setProfileId(profileId);
        history.setProfileHistoryId(profileHistoryId);
        history.setForecastId(forecastId);
        history.setVersion(version);

        history.setOldTransactionId(oldTransactionId);
        history.setCancelTransactionId(cancelTransactionId);
        history.setNewTransactionId(newTransactionId);

        history.setOldHeaderId(oldHeaderId);
        history.setCancelHeaderId(cancelHeaderId);

        return history;
    }

}
