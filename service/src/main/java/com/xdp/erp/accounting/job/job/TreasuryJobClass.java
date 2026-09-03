package com.xdp.erp.accounting.job.job;

import com.xdp.erp.accounting.job.service.TreasuryJobService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
public class TreasuryJobClass {

    private final TreasuryJobService treasuryJobService;

    public TreasuryJobClass(TreasuryJobService treasuryJobService) {
        this.treasuryJobService = treasuryJobService;
    }

    @Scheduled(cron = "0 0 0 * * *")
   /* @SchedulerLock(
            name = "createTransactionByForecast",
            lockAtMostFor = "10m",
            lockAtLeastFor = "10s"
    )*/
    @Transactional
    public void updateStateTreasuryTransactionJob() {
        log.info("start updateStateTreasuryTransactionJob.....");
        treasuryJobService.updateOverdue();
        log.info("end updateStateTreasuryTransactionJob...");
    }

    /*@Scheduled(cron = "0 30 0 * * *")
    *//*@SchedulerLock(
            name = "createTransactionByForecast",
            lockAtMostFor = "10m",
            lockAtLeastFor = "10s"
    )*//*
    @Transactional
    public void createTreasuryTransactionJob() {
        log.info("start createTreasuryTransactionJob.....");
        treasuryJobService.createTransactionByForecast();
        log.info("end createTreasuryTransactionJob...");
    }*/
}
