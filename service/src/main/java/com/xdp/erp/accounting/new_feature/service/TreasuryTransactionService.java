package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.new_feature.constant.SequenceCode;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDTO;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryTransactionFilter;
import com.xdp.erp.accounting.new_feature.dto.request.TreasuryTransactionRequest;
import com.xdp.erp.accounting.new_feature.model.TreasuryForecast;
import com.xdp.erp.accounting.new_feature.model.TreasuryInterest;
import com.xdp.erp.accounting.new_feature.model.TreasuryProfile;
import com.xdp.erp.accounting.new_feature.model.TreasuryTransaction;
import com.xdp.erp.accounting.new_feature.repo.TreasuryForecastRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryInterestRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryProfileRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryTransactionRepo;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryTransactionService {

    private final TreasuryTransactionRepo transactionRepo;
    private final TreasuryProfileRepo profileRepo;
    private final TreasuryForecastRepo forecastRepo;
    private final TreasuryCalculator calculator;
    private final TreasuryInterestRepo treasuryInterestRepo;
    private final SequenceService sequenceService;
    private final TreasuryProfileRepo treasuryProfileRepo;

    @Transactional
    public TreasuryTransactionDTO create(Long cid, String uid, TreasuryTransactionDTO dto) {
        validateCreateRequest(dto);
        normalizedCreate(dto);
        TreasuryTransaction transaction = TreasuryTransaction.of(cid, uid, dto);
        updatePeriod(transaction, dto);
        transaction.setCode(sequenceService.nextTreasuryProfileCode(cid, SequenceCode.TREASURY_TRANSACTION));
        TreasuryTransaction saved = transactionRepo.save(transaction);
        return TreasuryTransaction.toDTO(saved);
    }

    @Transactional
    public TreasuryTransactionDTO update(Long cid, String uid, TreasuryTransactionDTO dto) {
        validateUpdateRequest(dto);
        TreasuryTransaction header = getById(dto.getId());
        normalizedUpdate(dto, header);
        updateHeader(cid, uid, header, dto);
        return TreasuryTransaction.toDTO(header);
    }

    @Transactional
    public List<TreasuryTransactionDTO> updateList(Long cid, String uid, List<TreasuryTransactionDTO> dtos,
                                                   Long treasuryProfileId) {

        TreasuryProfile profile = profileRepo.findByIdAndStatus(treasuryProfileId, Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException("Treasury Profile not found"));

        List<Long> transactionIds = dtos.stream().map(TreasuryTransactionDTO::getId).toList();

        List<TreasuryTransaction> transactions = transactionRepo.findByIdInAndCompanyId(transactionIds, cid)
                .orElse(Collections.emptyList());

        Map<Long, TreasuryTransaction> transactionMap = transactions.stream()
                .collect(Collectors.toMap(TreasuryTransaction::getId, Function.identity()));

        Set<Long> forecastIds = transactions.stream()
                .map(TreasuryTransaction::getForecastId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        // Validate period
        validatePaymentOrder(treasuryProfileId, forecastIds);

        Map<Long, TreasuryForecast> forecastMap = forecastRepo
                .findByIdIn(forecastIds)
                .stream()
                .collect(Collectors.toMap(TreasuryForecast::getId, Function.identity()));

        for (TreasuryTransactionDTO dto : dtos) {
            TreasuryTransaction transaction = Optional.ofNullable(transactionMap.get(dto.getId()))
                    .orElseThrow(() -> new BusinessException("Transaction not found with id: " + dto.getId()));

            if (transaction.getState().equals("PAID")){
                continue;
            }

            BigDecimal currentPaidAmount = Optional.ofNullable(transaction.getPaidAmount()).orElse(BigDecimal.ZERO);
            BigDecimal paymentAmount = Optional.ofNullable(dto.getPaidAmount()).orElse(BigDecimal.ZERO);
            BigDecimal totalDue = Optional.ofNullable(transaction.getTotalDue()).orElse(BigDecimal.ZERO);
            // update transaction
            transaction.updateFromDTO(cid, uid, dto);
            BigDecimal paidAmount = currentPaidAmount.add(paymentAmount);
            transaction.setPaidAmount(paidAmount);

            boolean isPaid = transaction.getTotalDue() != null && paidAmount.compareTo(transaction.getTotalDue()) >= 0;

            if (isPaid) {
                transaction.setState("PAID");
            }

            // update profile
            updateTreasuryProfile(uid, transaction, profile);

            // update forecast
            if (transaction.getForecastId() != null) {
                TreasuryForecast forecast = Optional.ofNullable(forecastMap.get(transaction.getForecastId()))
                        .orElseThrow(() ->
                                new BusinessException("Forecast not found with id: "
                                        + transaction.getForecastId()));

                if (isPaid) {
                    forecast.setState("PAID");
                }
                forecast.setFeeDue(transaction.getFeeDue());
                forecast.setTotalDue(transaction.getTotalDue());
                forecast.setPaidAmount(transaction.getPaidAmount());
                forecast.setRemainingAmount(totalDue.subtract(paidAmount).max(BigDecimal.ZERO));
            }
        }

        transactionRepo.saveAll(transactions);
        forecastRepo.saveAll(forecastMap.values());
        treasuryProfileRepo.save(profile);

        return TreasuryTransaction.toListDTO(transactions);
    }

    @Transactional
    public TreasuryTransactionDTO delete(Long cid, String uid, Long id) {
        log.info("delete treasury tran cid={}, uid={}", cid, uid);
        TreasuryTransaction header = getById(id);
        softDelete(uid, header);
        TreasuryTransaction savedHeader = transactionRepo.save(header);
        return TreasuryTransaction.toDTO(savedHeader);
    }

    public List<TreasuryTransactionDTO> getByProfileIds(Long cid, String uid, TreasuryTransactionRequest request) {
        // normalized states
        if (request.getStates() == null || request.getStates().isEmpty()) {
            request.setStates(List.of("PENDING", "PARTIAL", "PAID", "OVERDUE"));
        }
        List<TreasuryTransaction> transactions = transactionRepo
                .findByStatusAndTreasuryProfileIdInAndCompanyIdAndStateInOrderByPeriodFromAsc(
                        Constants.ENTITY_ACTIVE,
                        request.getProfileIds(),
                        cid,
                        request.getStates()
                );

        return TreasuryTransaction.toListDTO(transactions);
    }

    public TreasuryTransactionDTO getDetail(Long cid, String uid, Long id) {
        TreasuryTransaction transaction = getById(id);
        TreasuryTransactionDTO result = TreasuryTransaction.toDTO(transaction);
        normalizedOutput(cid, uid, result, transaction);
        return result;
    }

    public TreasuryTransactionDTO getDetailByForecast(Long cid, String uid, Long forecastId) {
        TreasuryTransaction transaction = transactionRepo.findByCompanyIdAndForecastId(cid, forecastId)
                .orElseThrow(() -> new BusinessException(
                        "Transaction not found for forecast " + forecastId
                ));

        TreasuryTransactionDTO result = TreasuryTransaction.toDTO(transaction);
        normalizedOutput(cid, uid, result, transaction);

        return result;
    }

    public Page<Map<String, Object>> search(TreasuryTransactionFilter filter, Pageable pageable){
        filter.normalize();
        return transactionRepo.search(filter, pageable);
    }

    private void validateUpdateRequest(TreasuryTransactionDTO dto) {

        if (dto == null) {
            throw new BusinessException("Treasury Transaction is required");
        }

        TreasuryProfile profile = profileRepo
                .findByIdAndStatus(dto.getTreasuryProfileId(), Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException("Treasury Profile not found"));
    }

    private void validateCreateRequest(TreasuryTransactionDTO dto) {

        if (dto == null) {
            throw new BusinessException("Treasury Transaction is required");
        }

        if (dto.getPeriodFrom() == null && dto.getPeriodTo() == null && dto.getRefForecastId() == null) {
            throw new BusinessException("Period is required");
        }

        if (Objects.requireNonNull(dto.getPeriodFrom()).isAfter(dto.getPeriodTo())) {
            throw new BusinessException("periodFrom must be before periodTo");
        }

        TreasuryProfile profile = profileRepo
                .findByIdAndStatus(dto.getTreasuryProfileId(), Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException("Treasury Profile not found"));

    }

    private void normalizedCreate(TreasuryTransactionDTO dto) {
        BigDecimal totalDue = BigDecimal.ZERO;
        totalDue = totalDue.add(dto.getPrincipalDue());
        totalDue = totalDue.add(dto.getInterestDue());
        totalDue = totalDue.add(dto.getFeeDue());
        dto.setTotalDue(totalDue);
        dto.setState("PENDING");
        dto.setForecastId(null);
        dto.setTreasuryPaymentId(null);
    }

    private void normalizedUpdate(TreasuryTransactionDTO dto, TreasuryTransaction header) {
        BigDecimal totalDue = BigDecimal.ZERO;
        totalDue = totalDue.add(dto.getPrincipalDue());
        totalDue = totalDue.add(dto.getInterestDue());
        totalDue = totalDue.add(dto.getFeeDue());
        dto.setTotalDue(totalDue);
        dto.setState(header.getState());
        dto.setForecastId(header.getForecastId());
        dto.setTreasuryPaymentId(header.getTreasuryPaymentId());
    }

    private void updateHeader(Long cid, String uid, TreasuryTransaction header, TreasuryTransactionDTO dto) {
        if (!Objects.equals("PENDING", dto.getState())) {
            throw new BusinessException("Invalid state, expected PENDING");
        }
        header.updateFromDTO(cid, uid, dto);
        updatePeriod(header, dto);
        transactionRepo.save(header);
    }

    private void updatePeriod(TreasuryTransaction header, TreasuryTransactionDTO dto) {
        if (dto.getRefForecastId() == null) {
            return;
        }
        TreasuryForecast forecast = forecastRepo.findByIdForUpdate(dto.getRefForecastId())
                .orElseThrow(() -> new BusinessException("Treasury Forecast not found"));
        header.setPeriodFrom(forecast.getPeriodFrom());
        header.setPeriodTo(forecast.getPeriodTo());
    }

    private TreasuryTransaction getById(Long id) {
        TreasuryTransaction transaction = transactionRepo.findByIdAndStatus(id, Constants.ENTITY_ACTIVE);
        if (transaction == null) {
            throw new BusinessException("TreasuryTransaction not found");
        }
        return transaction;
    }

    private void softDelete(String uid, XDPBasePersistModel<?> entity) {
        entity.setStatus(Constants.ENTITY_INACTIVE);
        entity.setUpdateBy(uid);
        entity.setModifiedDate(Instant.now());
    }

    private void updateTreasuryProfile(String uid, TreasuryTransaction transaction, TreasuryProfile profile){
        BigDecimal exchangeRate = profile.getExchangeRate();
        // Tổng tiền gốc đã trả (nguyên tệ)
        BigDecimal totalPrincipalPaidFcy = profile.getTotalPrincipalPaidFcy().add(transaction.getPrincipalDue());
        // Tổng tiền gốc đã trả (bản tệ)
        BigDecimal totalPrincipalPaidLcy = totalPrincipalPaidFcy.multiply(exchangeRate);
        // Số dư nợ gốc còn lại (nguyên tệ)
        BigDecimal remainingPrincipalFcy = profile.getAmount().subtract(transaction.getPrincipalDue());
        // Số dư nợ gốc còn lại (bản tệ)
        BigDecimal remainingPrincipalLcy = remainingPrincipalFcy.multiply(exchangeRate);
        // Tổng tiền lãi đã trả (nguyên tệ)
        BigDecimal totalInterestPaidFcy = profile.getTotalInterestPaidFcy().add(transaction.getInterestDue());
        // Tổng tiền lãi đã trả (bản tệ)
        BigDecimal totalInterestPaidLcy = totalInterestPaidFcy.multiply(exchangeRate);
        // Tổng tiền lãi phạt đã trả (nguyên tệ)
        BigDecimal totalPenaltyInterestPaidFcy = profile.getTotalPenaltyInterestPaidLcy().add(transaction.getFeeDue());
        // Tổng tiền lãi phạt đã trả (bản tệ)
        BigDecimal totalPenaltyInterestPaidLcy = totalPenaltyInterestPaidFcy.multiply(exchangeRate);

        profile.setTotalPrincipalPaidLcy(totalPrincipalPaidLcy);
        profile.setTotalPrincipalPaidFcy(totalPrincipalPaidFcy);
        profile.setRemainingPrincipalLcy(remainingPrincipalLcy);
        profile.setRemainingPrincipalFcy(remainingPrincipalFcy);
        profile.setTotalInterestPaidLcy(totalInterestPaidLcy);
        profile.setTotalInterestPaidFcy(totalInterestPaidFcy);
        profile.setTotalPenaltyInterestLcy(totalPenaltyInterestPaidLcy);
        profile.setTotalPenaltyInterestFcy(totalPenaltyInterestPaidFcy);
        profile.setUpdateBy(uid);
        profile.setModifiedDate(Instant.now());
    }

    private void normalizedOutput(Long cid, String uid, TreasuryTransactionDTO output, TreasuryTransaction transaction){
        forecastRepo.findByStatusAndCompanyIdAndTreasuryProfileIdAndPeriodFromAndPeriodTo(
                        Constants.ENTITY_ACTIVE,
                        cid,
                        output.getTreasuryProfileId(),
                        output.getPeriodFrom(),
                        output.getPeriodTo()
                ).ifPresent(f -> output.setRefForecastId(f.getId()));


        // Normalized feeDue
        TreasuryProfile profile = profileRepo
                .findByIdAndStatus(transaction.getTreasuryProfileId(), Constants.ENTITY_ACTIVE).
                orElseThrow(() -> new BusinessException("Treasury Profile not found"));
        List<TreasuryInterest> interests = treasuryInterestRepo
                .findByTreasuryProfileIdAndStateOrderByEffectiveDateAsc(profile.getId(), "ACTIVE");
        BigDecimal feeDue = calculator
                .calculateOverdueInterest(transaction, Instant.now(), interests, profile.getBaseDays());
        output.setFeeDue(feeDue);
        BigDecimal totalDue = output.getTotalDue().add(feeDue);
        output.setTotalDue(totalDue);

        // Normalized overdueDays
        ZoneId zone = ZoneId.systemDefault();
        LocalDate fromDate = transaction.getPeriodTo().atZone(zone).toLocalDate();
        LocalDate toDate = LocalDate.now();
        long days = ChronoUnit.DAYS.between(fromDate, toDate);
        output.setOverdueDays(days);
        if (days < 0) {
            transaction.setState("OVERDUE");
        }

    }

    private void validatePaymentOrder(Long treasuryProfileId, Set<Long> selectedForecastIds) {
        List<TreasuryForecast> forecasts =
                forecastRepo.findByTreasuryProfileIdOrderByPaymentDateAsc(
                        treasuryProfileId);

        for (TreasuryForecast forecast : forecasts) {
            if ("PAID".equals(forecast.getState())) {
                continue;
            }

            if (!selectedForecastIds.contains(forecast.getId())) {
                // Gặp kỳ unpaid đầu tiên không được chọn
                // => tất cả kỳ phía sau cũng không được chọn
                boolean hasLaterSelected = forecasts.stream()
                        .filter(f -> f.getPaymentDate().isAfter(forecast.getPaymentDate()))
                        .anyMatch(f -> selectedForecastIds.contains(f.getId()));

                if (hasLaterSelected) {
                    throw new BusinessException("Please pay installment no " + forecast.getInstallmentNo() + " first");
                }

                break;
            }
        }
    }

}
