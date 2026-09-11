package com.xdp.erp.accounting.job.service;

import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDTO;
import com.xdp.erp.accounting.new_feature.model.TreasuryForecast;
import com.xdp.erp.accounting.new_feature.model.TreasuryInterest;
import com.xdp.erp.accounting.new_feature.model.TreasuryProfile;
import com.xdp.erp.accounting.new_feature.model.TreasuryTransaction;
import com.xdp.erp.accounting.new_feature.repo.TreasuryForecastRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryInterestRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryProfileRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryTransactionRepo;
import com.xdp.erp.accounting.new_feature.service.TreasuryCalculator;
import com.xdp.erp.accounting.new_feature.service.TreasuryForecastService;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.scm_inv.sdk.utils.DateUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.CollectionUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
public class TreasuryJobService {

    private final TreasuryTransactionRepo treasuryTransactionRepo;
    private final TreasuryForecastRepo treasuryForecastRepo;
    private final TreasuryInterestRepo treasuryInterestRepo;
    private final TreasuryProfileRepo treasuryProfileRepo;
    private final TreasuryCalculator calculator;
    private final TreasuryForecastService forecastService;

    public TreasuryJobService(TreasuryTransactionRepo treasuryTransactionRepo,
                              TreasuryForecastRepo treasuryForecastRepo,
                              TreasuryInterestRepo treasuryInterestRepo,
                              TreasuryProfileRepo treasuryProfileRepo,
                              TreasuryCalculator calculator,
                              TreasuryForecastService forecastService) {
        this.treasuryTransactionRepo = treasuryTransactionRepo;
        this.treasuryForecastRepo = treasuryForecastRepo;
        this.treasuryInterestRepo = treasuryInterestRepo;
        this.treasuryProfileRepo = treasuryProfileRepo;
        this.calculator = calculator;
        this.forecastService = forecastService;
    }

    public void createTransactionByForecast(){

        Instant tomorrow = LocalDate.now(DateUtils.DEFAULT_ZONE_ID)
                .plusDays(1)
                .atStartOfDay(DateUtils.DEFAULT_ZONE_ID)
                .toInstant();

        List<Long> forecastIds = treasuryForecastRepo.findForCreateTransactionBatch(tomorrow)
                .stream()
                .map(TreasuryForecast::getId)
                .filter(Objects::nonNull)
                .toList();

        if (!forecastIds.isEmpty()) {
            forecastService.createTreasuryTransactions(null, "system", forecastIds);
        }

    }

    public void updateOverdue() {
        Instant today = LocalDate.now(DateUtils.DEFAULT_ZONE_ID)
                .atStartOfDay(DateUtils.DEFAULT_ZONE_ID)
                .toInstant();

        List<TreasuryTransaction> transactions = treasuryTransactionRepo.findOverdueTransactions(today);

        for (TreasuryTransaction transaction : transactions) {
            processOverdueTransaction(transaction);
        }

        treasuryTransactionRepo.saveAll(transactions);

        List<TreasuryForecast> forecasts = treasuryForecastRepo.findOverdueForecasts(today);

        for (TreasuryForecast forecast : forecasts) {
            processOverdueForecast(forecast, Instant.now());
        }

        treasuryForecastRepo.saveAll(forecasts);
    }

    private void processOverdueTransaction(TreasuryTransaction transaction) {
        long overdueDays = calculateOverdueDays(transaction.getPeriodTo());
        transaction.setOverdueDays(overdueDays);
        transaction.setState("OVERDUE");
    }

    private void processOverdueForecast(TreasuryForecast forecast, Instant now) {
        TreasuryProfile profile = treasuryProfileRepo.findByIdAndStatus(
                forecast.getTreasuryProfileId(),
                Constants.ENTITY_ACTIVE
        ).orElseThrow(() -> new BusinessException(Constants.ValidationCode.treasury_profile_not_found));

        List<TreasuryInterest> interests = treasuryInterestRepo.findByTreasuryProfileIdAndStateOrderByEffectiveDateAsc(
                profile.getId(),
                "ACTIVE"
        );

        BigDecimal penaltyDue = calculator.calculateOverdueInterest(
                forecast.getPrincipalDue(),
                forecast.getInterestDue(),
                forecast.getPenaltyDue(),
                forecast.getPaidAmount(),
                forecast.getPeriodTo(),
                now,
                interests,
                profile.getBaseDays()
        );

        forecast.setPenaltyDue(penaltyDue);
        long overdueDays = calculateOverdueDays(forecast.getPeriodTo());
        forecast.setOverdueDays(overdueDays);
        forecast.setState("OVERDUE");
    }

    private long calculateOverdueDays(Instant periodTo){
        ZoneId zone = ZoneId.systemDefault();
        LocalDate fromDate = periodTo
                .atZone(zone)
                .toLocalDate();

        LocalDate toDate = LocalDate.now(zone);
        return ChronoUnit.DAYS.between(fromDate, toDate);
    }

}
