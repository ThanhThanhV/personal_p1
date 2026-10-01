package com.xdp.erp.accounting.job.job;

import com.xdp.erp.accounting.new_feature.service.CashflowForecastService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Cron Job định kỳ tự động quét và đồng bộ cả số tiền dự báo và số tiền thực tế (Forecast & Actual Amount)
 * cho các bảng dự báo dòng tiền đang active trong hệ thống.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CashflowForecastSyncJobClass {

    private final CashflowForecastService cashflowForecastService;

    /**
     * Chạy định kỳ vào 01:00 AM hàng ngày (hoặc cấu hình qua cron expression).
     */
    @Scheduled(cron = "${accounting.job.cashflow-forecast-sync-actual.cron:0 0 1 * * ?}")
    public void syncActualAmountsJob() {
        log.info("Start CashflowForecastSyncJobClass.syncActualAmountsJob (sync forecast and actual).....");
        cashflowForecastService.syncAllActiveForecastActualAmounts();
        log.info("End CashflowForecastSyncJobClass.syncActualAmountsJob...");
    }
}
