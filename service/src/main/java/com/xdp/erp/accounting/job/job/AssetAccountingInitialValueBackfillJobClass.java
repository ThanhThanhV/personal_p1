package com.xdp.erp.accounting.job.job;

import com.xdp.erp.accounting.job.service.AssetAccountingInitialValueBackfillJobService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * Backfill Job — set lại trường initialValue (nguyên giá) cho toàn bộ bản ghi cũ
 * trong asset_accounting đang bị NULL, do trước đây luồng ghi tăng/đánh giá lại
 * tài sản (FaTransHeaderService, ApTransHeaderService) không set trường này.
 *
 * CÁCH DÙNG:
 *   1) Qua API (khuyến nghị): POST /asset-accounting/backfill-initial-value
 *      (header cid/uid) — chạy backfill cho công ty của request đó, trả về số bản ghi đã cập nhật.
 *      Xem AssetAccountingApi#backfillInitialValue.
 *   2) Qua job nội bộ (dùng cho backfill toàn bộ companies, không qua API):
 *      Bỏ comment @Scheduled bên dưới → restart service → job tự chạy 1 lần.
 *      Sau khi chạy xong: comment lại @Scheduled → restart lại để tắt.
 *
 * LƯU Ý:
 *   - Chỉ xử lý các bản ghi có initialValue IS NULL (chưa được backfill).
 *   - Bản ghi đã có dữ liệu sẽ bị bỏ qua (không overwrite).
 *   - An toàn khi chạy lại nhiều lần.
 *   - Công thức: initialValue = currentValue + accumulatedDepr.
 */
@Slf4j
@Component
public class AssetAccountingInitialValueBackfillJobClass {

    private final AssetAccountingInitialValueBackfillJobService jobService;

    public AssetAccountingInitialValueBackfillJobClass(AssetAccountingInitialValueBackfillJobService jobService) {
        this.jobService = jobService;
    }

    // Bỏ comment dòng @Scheduled bên dưới khi cần chạy backfill.
    // Xong rồi comment lại.
//    @Scheduled(fixedDelay = 10000)
    public void runBackfill() {
        log.info("[AssetInitialValueBackfill] Start at {}", new Date());
        int updated = jobService.backfillAllCompanies();
        log.info("[AssetInitialValueBackfill] Completed at {}. Total updated: {}", new Date(), updated);
    }
}
