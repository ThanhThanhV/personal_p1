package com.xdp.erp.accounting.job.job;

import com.xdp.erp.accounting.job.service.OffsettingItemFieldsBackfillJobService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * Backfill Job — map lại các trường mới (fiscalYearId, periodId, postingDate,
 * partnerType, partnerId) cho toàn bộ bản ghi cũ trong offsetting_account_item
 * bằng cách đọc dữ liệu từ GlTransHeader tương ứng.
 *
 * CÁCH DÙNG:
 *   Bỏ comment @Scheduled bên dưới → restart service → job tự chạy.
 *   Sau khi chạy xong: comment lại @Scheduled → restart lại để tắt.
 *
 *   Hoặc inject OffsettingItemFieldsBackfillJobService vào bất kỳ API nào và gọi:
 *     jobService.backfillAllCompanies();              // toàn bộ
 *     jobService.backfillByCompany(cid);              // 1 công ty cụ thể
 *
 * LƯU Ý:
 *   - Chỉ xử lý các bản ghi có periodId IS NULL (chưa được map).
 *   - Bản ghi đã có dữ liệu sẽ bị bỏ qua (không overwrite).
 *   - An toàn khi chạy lại nhiều lần.
 */
@Slf4j
@Component
public class OffsettingItemFieldsBackfillJobClass {

    private final OffsettingItemFieldsBackfillJobService jobService;

    public OffsettingItemFieldsBackfillJobClass(OffsettingItemFieldsBackfillJobService jobService) {
        this.jobService = jobService;
    }

    // Bỏ comment dòng @Scheduled bên dưới khi cần chạy backfill.
    // Xong rồi comment lại.
//    @Scheduled(fixedDelay = 10000)
    // @Scheduled(cron = "0 30 1 * * *")  // 1:30 AM mỗi ngày (tùy chọn)
    public void runBackfill() {
        log.info("[OffsettingFieldsBackfill] Start at {}", new Date());
        jobService.backfillAllCompanies();
        log.info("[OffsettingFieldsBackfill] Completed at {}", new Date());
    }
}
