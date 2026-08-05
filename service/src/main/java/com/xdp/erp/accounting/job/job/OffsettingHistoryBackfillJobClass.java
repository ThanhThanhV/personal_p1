package com.xdp.erp.accounting.job.job;

import com.xdp.erp.accounting.job.service.OffsettingAccountHistoryJobService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * Backfill Job — tổng hợp lại dữ liệu vào offsetting_account_history.
 * Gồm 2 hàm, mỗi hàm xử lý theo phạm vi khác nhau.
 *
 * CÁCH DÙNG:
 *   Bỏ comment @Scheduled của hàm muốn chạy → restart service → chạy xong thì comment lại.
 *   Hoặc gọi thẳng service method từ một API endpoint thủ công.
 *
 * Cơ chế upsert (SET, không cộng dồn) → an toàn khi chạy lại nhiều lần.
 */
@Slf4j
@Component
public class OffsettingHistoryBackfillJobClass {

    private final OffsettingAccountHistoryJobService jobService;

    public OffsettingHistoryBackfillJobClass(OffsettingAccountHistoryJobService jobService) {
        this.jobService = jobService;
    }

    /**
     * Tổng hợp TOÀN BỘ tất cả (companyId, fiscalYearId, periodId) có trong offsetting_account_item.
     * Không giới hạn thời gian — xử lý hết tất cả kỳ từ trước tới nay.
     *
     * Dùng khi: cần tính lại toàn bộ từ đầu.
     */
    // @Scheduled(cron = "0 0 1 1 * *")   // ví dụ: 1:00 AM ngày 1 hàng tháng
    // @Scheduled(cron = "0 0 2 * * *")   // ví dụ: 2:00 AM mỗi ngày
//    @Scheduled(fixedDelay = 10000)
//    public void runBackfillAll() {
//        log.info("[OffsettingBackfillJob] Start full backfill at {}", new Date());
//        jobService.computeAllPendingPeriods();
//        log.info("[OffsettingBackfillJob] Full backfill completed at {}", new Date());
//    }

    /**
     * Tổng hợp tất cả kỳ có postingDate trước tháng hiện tại (từ đầu đến hết tháng trước).
     * Không động vào dữ liệu tháng hiện tại đang còn phát sinh.
     *
     * Dùng khi: chỉ muốn backfill các kỳ đã khép lại, bỏ qua tháng đang chạy.
     */
    // @Scheduled(cron = "0 0 1 1 * *")   // ví dụ: 1:00 AM ngày 1 hàng tháng
    // @Scheduled(cron = "0 0 2 * * *")   // ví dụ: 2:00 AM mỗi ngày
    public void runBackfillUpToPreviousMonth() {
        log.info("[OffsettingBackfillJob] Start backfill (up to previous month) at {}", new Date());
        jobService.computeAllUpToPreviousMonth();
        log.info("[OffsettingBackfillJob] Backfill (up to previous month) completed at {}", new Date());
    }
}
