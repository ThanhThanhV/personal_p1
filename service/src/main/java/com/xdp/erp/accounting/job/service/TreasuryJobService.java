package com.xdp.erp.accounting.job.service;

import com.xdp.erp.accounting.new_feature.model.TreasuryInterest;
import com.xdp.erp.accounting.new_feature.model.TreasuryProfile;
import com.xdp.erp.accounting.new_feature.model.TreasuryTransaction;
import com.xdp.erp.accounting.new_feature.repo.TreasuryForecastRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryInterestRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryProfileRepo;
import com.xdp.erp.accounting.new_feature.repo.TreasuryTransactionRepo;
import com.xdp.erp.accounting.new_feature.service.TreasuryCalculator;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Slf4j
@Service
public class TreasuryJobService {

    private final TreasuryTransactionRepo treasuryTransactionRepo;
    private final TreasuryForecastRepo treasuryForecastRepo;
    private final TreasuryInterestRepo treasuryInterestRepo;
    private final TreasuryProfileRepo treasuryProfileRepo;
    private final TreasuryCalculator calculator;

    public TreasuryJobService(TreasuryTransactionRepo treasuryTransactionRepo,
                              TreasuryForecastRepo treasuryForecastRepo,
                              TreasuryInterestRepo treasuryInterestRepo,
                              TreasuryProfileRepo treasuryProfileRepo,
                              TreasuryCalculator calculator) {
        this.treasuryTransactionRepo = treasuryTransactionRepo;
        this.treasuryForecastRepo = treasuryForecastRepo;
        this.treasuryInterestRepo = treasuryInterestRepo;
        this.treasuryProfileRepo = treasuryProfileRepo;
        this.calculator = calculator;
    }

    public void updateOverdue() {
        Instant now = Instant.now();

        List<TreasuryTransaction> transactions = treasuryTransactionRepo.findOverdueTransactions();

        for (TreasuryTransaction transaction : transactions) {
            processOverdueTransaction(transaction, now);
        }

        treasuryTransactionRepo.saveAll(transactions);

        int totalFrs = treasuryForecastRepo.updateOverdueForecasts();

        log.info("Updated overdue transactions: {}, overdue forecasts: {}", transactions.size(), totalFrs);
    }

    private void processOverdueTransaction(TreasuryTransaction transaction, Instant now) {
        TreasuryProfile profile = treasuryProfileRepo.findByIdAndStatus(
                        transaction.getTreasuryProfileId(),
                        Constants.ENTITY_ACTIVE
                ).orElseThrow(() -> new BusinessException("Treasury Profile not found"));

        List<TreasuryInterest> interests = treasuryInterestRepo.findByTreasuryProfileIdAndStateOrderByEffectiveDateAsc(
                        profile.getId(),
                        "ACTIVE"
                );

        BigDecimal feeDue = calculator.calculateOverdueInterest(
                transaction,
                now,
                interests,
                profile.getBaseDays()
        );

        transaction.setFeeDue(feeDue);

        transaction.setTotalDue(transaction.getPrincipalDue().add(transaction.getInterestDue()).add(feeDue));

        ZoneId zone = ZoneId.systemDefault();

        LocalDate fromDate = transaction
                .getPeriodTo()
                .atZone(zone)
                .toLocalDate();

        LocalDate toDate = LocalDate.now(zone);

        long overdueDays = ChronoUnit.DAYS.between(fromDate, toDate);

        transaction.setOverdueDays(overdueDays);
        transaction.setState("OVERDUE");
    }
}
