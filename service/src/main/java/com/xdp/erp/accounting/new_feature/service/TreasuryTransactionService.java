package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.XDPBasePersistModel;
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
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryTransactionService {

    private final TreasuryTransactionRepo transactionRepo;
    private final TreasuryProfileRepo profileRepo;
    private final TreasuryForecastRepo forecastRepo;
    private final TreasuryCalculator calculator;
    private final TreasuryInterestRepo treasuryInterestRepo;

    @Transactional
    public TreasuryTransactionDTO create(Long cid, String uid, TreasuryTransactionDTO dto) {
        validateCreateRequest(dto);
        normalizedCreate(dto);
        TreasuryTransaction transaction = TreasuryTransaction.of(cid, uid, dto);
        updatePeriod(transaction, dto);
        TreasuryTransaction saved = transactionRepo.save(transaction);
        //updateTreasuryProfile(uid, saved);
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
    public List<TreasuryTransactionDTO> updateList(Long cid, String uid, List<TreasuryTransactionDTO> dtos) {
        List<Long> ids = dtos.stream().map(TreasuryTransactionDTO::getId).toList();
        List<TreasuryTransaction> transactions = transactionRepo.findByIdInAndCompanyId(ids, cid).orElse(Collections.emptyList());
        for (TreasuryTransactionDTO dto : dtos) {
            TreasuryTransaction header = transactions.stream().filter(t -> Objects.equals(t.getId(), dto.getId())).findFirst().orElseThrow(() -> new BusinessException("Transaction not found with id: " + dto.getId()));
            header.updateFromDTO(cid, uid, dto);
        }
        List<TreasuryTransaction> savedHeaders = transactionRepo.saveAll(transactions);
        return TreasuryTransaction.toListDTO(savedHeaders);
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
            request.setStates(List.of("PENDING", "PAID"));
        }
        List<TreasuryTransaction> transactions = transactionRepo
                .findByStatusAndTreasuryProfileIdInAndCompanyIdAndStateIn(
                        Constants.ENTITY_ACTIVE,
                        request.getProfileIds(),
                        cid,
                        request.getStates()
                );

        List<TreasuryTransactionDTO> result = new ArrayList<>();
        if (!transactions.isEmpty()){
            for (TreasuryTransaction transaction : transactions) {
                TreasuryTransactionDTO dto = TreasuryTransaction.toDTO(transaction);
                normalizedOutput(cid, uid, dto, transaction);
                result.add(dto);
            }
        }
        return result;
    }

    public TreasuryTransactionDTO getDetail(Long cid, String uid, Long id) {
        TreasuryTransaction transaction = getById(id);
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
        if (Objects.equals("PAID", dto.getState())) {
            throw new BusinessException("Invalid state, PAID not allow");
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

    private void updateTreasuryProfile(String uid, TreasuryTransaction transaction){
        TreasuryProfile profile = profileRepo
                .findByIdAndStatus(transaction.getTreasuryProfileId(), Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException("Treasury Profile not found"));
        // Tổng tiền gốc đã trả (bản tệ)
        BigDecimal totalPrincipalPaidLcy = profile.getTotalPrincipalPaidLcy().add(transaction.getPrincipalDue());
        // Tổng tiền gốc đã trả (nguyên tệ)
        BigDecimal totalPrincipalPaidFcy = profile.getTotalPrincipalPaidLcy().add(transaction.getPrincipalDue());
        // Số dư nợ gốc còn lại (bản tệ)
        BigDecimal remainingPrincipalLcy = profile.getAmount().subtract(transaction.getPrincipalDue());
        // Số dư nợ gốc còn lại (nguyên tệ)
        BigDecimal remainingPrincipalFcy = profile.getAmount().subtract(transaction.getPrincipalDue());
        // Tổng tiền lãi đã trả (bản tệ)
        BigDecimal totalInterestPaidLcy = profile.getTotalInterestPaidLcy().add(transaction.getInterestDue());
        // Tổng tiền lãi đã trả (nguyên tệ)
        BigDecimal totalInterestPaidFcy = profile.getTotalInterestPaidLcy().add(transaction.getInterestDue());
        // Tổng tiền lãi phạt đã trả (bản tệ)
        BigDecimal totalPenaltyInterestPaidLcy = profile.getTotalPenaltyInterestPaidLcy().add(transaction.getFeeDue());
        // Tổng tiền lãi phạt đã trả (nguyên tệ)
        BigDecimal totalPenaltyInterestPaidFcy = profile.getTotalPenaltyInterestPaidLcy().add(transaction.getFeeDue());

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
        profileRepo.save(profile);
    }

    private void normalizedOutput(Long cid, String uid, TreasuryTransactionDTO output, TreasuryTransaction transaction){
        forecastRepo.findByStatusAndCompanyIdAndTreasuryProfileIdAndPeriodFromAndPeriodTo(
                        Constants.ENTITY_ACTIVE,
                        cid,
                        output.getTreasuryProfileId(),
                        output.getPeriodFrom(),
                        output.getPeriodTo()
                ).ifPresent(f -> output.setRefForecastId(f.getId()));

        TreasuryProfile profile = profileRepo
                .findByIdAndStatus(transaction.getTreasuryProfileId(), Constants.ENTITY_ACTIVE).
                orElseThrow(() -> new BusinessException("Treasury Profile not found"));
        List<TreasuryInterest> interests = treasuryInterestRepo
                .findByTreasuryProfileIdAndStateOrderByEffectiveDateAsc(profile.getId(), "ACTIVE");
        BigDecimal feeDue = calculator
                .calculateOverdueInterest(transaction, Instant.now(), interests, profile.getBaseDays());
        output.setFeeDue(feeDue);
    }

}
