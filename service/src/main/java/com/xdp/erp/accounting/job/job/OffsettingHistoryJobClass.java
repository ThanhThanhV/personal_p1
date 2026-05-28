package com.xdp.erp.accounting.job.job;

import com.xdp.erp.accounting.job.service.OffsettingAccountHistoryJobService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * Scheduled Job tổng hợp số dư tài khoản vào offsetting_account_history.
 *
 * <h3>Lịch chạy mặc định</h3>
 * <pre>0 0 0 1 * *</pre>
 * Chạy lúc 00:00:00 ngày 1 hàng tháng → tự động tổng hợp dữ liệu của tháng vừa kết thúc.
 * Ghi đè bằng property: {@code accounting.job.offsetting-history.cron}
 *
 * <h3>Kích hoạt thủ công (chốt sổ)</h3>
 * Inject {@link OffsettingAccountHistoryJobService} và gọi:
 * <pre>
 *   jobService.computeAndSaveHistory(cid, uid, periodId, fiscalYearId); // 1 kỳ cụ thể
 *   jobService.computeAllPendingPeriods();                               // backfill toàn bộ
 * </pre>
 *
 * <h3>Cơ chế upsert — KHÔNG cộng dồn</h3>
 * Mỗi lần chạy, số dư trong {@code offsetting_account_history} được tính lại từ đầu
 * (SET, không ADD). Chạy lại nhiều lần vẫn cho cùng kết quả (idempotent).
 */
@Slf4j
@Component
public class OffsettingHistoryJobClass {

    private final OffsettingAccountHistoryJobService jobService;

    public OffsettingHistoryJobClass(OffsettingAccountHistoryJobService jobService) {
        this.jobService = jobService;
    }

    /**
     * Chạy lúc 00:00:00 ngày 1 hàng tháng.
     * Chỉ xử lý các nhóm (companyId, periodId, fiscalYearId) có postingDate trong THÁNG TRƯỚC.
     *
     * <pre>
     * Job chạy ngày 1/2 → window: [1/1 00:00, 1/2 00:00) → tổng hợp tháng 1
     * Job chạy ngày 1/3 → window: [1/2 00:00, 1/3 00:00) → tổng hợp tháng 2
     * </pre>
     */
//    @Scheduled(cron = "${accounting.job.offsetting-history.cron:0 0 0 1 * *}")
    public void runMonthlyAggregation() {
        log.info("[OffsettingHistoryJob] Triggered at {}", new Date());
        jobService.computePreviousMonthForAllCompanies();
        log.info("[OffsettingHistoryJob] Completed at {}", new Date());
    }
}
