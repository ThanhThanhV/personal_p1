package com.xdp.erp.accounting.job.service;

import com.xdp.erp.accounting.model.AssetAccounting;
import com.xdp.erp.accounting.repo.AssetAccountingRepo;
import com.xdp.erp.accounting.utils.Constants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Backfill trường initialValue (nguyên giá) của AssetAccounting cho dữ liệu cũ.
 *
 * Dùng khi: trước đây luồng ghi tăng/đánh giá lại tài sản (FaTransHeaderService,
 * ApTransHeaderService) không set initialValue (bị comment), khiến toàn bộ
 * bản ghi asset_accounting cũ có initialValue = NULL.
 *
 * Công thức backfill: initialValue = currentValue + accumulatedDepr
 * (đúng với công thức chuẩn: currentValue = initialValue - accumulatedDepr).
 *
 * Cơ chế: chỉ xử lý các bản ghi có initialValue IS NULL (chưa được backfill).
 * Bản ghi đã có initialValue sẽ bị bỏ qua (không overwrite) → an toàn khi chạy lại nhiều lần.
 */
@Slf4j
@Service
public class AssetAccountingInitialValueBackfillJobService {

    private static final int BATCH_SIZE = 200;

    private final AssetAccountingRepo assetAccountingRepo;

    public AssetAccountingInitialValueBackfillJobService(AssetAccountingRepo assetAccountingRepo) {
        this.assetAccountingRepo = assetAccountingRepo;
    }

    /**
     * Backfill toàn bộ: tìm tất cả companyId đang có bản ghi bị thiếu initialValue rồi xử lý từng cái.
     *
     * @return tổng số bản ghi đã được cập nhật trên tất cả các công ty.
     */
    public int backfillAllCompanies() {
        List<Long> companyIds = assetAccountingRepo.findDistinctCompanyIdsWithNullInitialValue(Constants.ENTITY_ACTIVE);
        log.info("[AssetInitialValueBackfill] Found {} company(ies) to backfill.", companyIds.size());
        int totalUpdated = 0;
        for (Long cid : companyIds) {
            totalUpdated += backfillByCompany(cid);
        }
        log.info("[AssetInitialValueBackfill] All companies done. Total updated: {}", totalUpdated);
        return totalUpdated;
    }

    /**
     * Backfill cho một công ty cụ thể.
     * Có thể gọi riêng lẻ nếu chỉ muốn xử lý 1 công ty.
     *
     * @return số bản ghi đã được cập nhật.
     */
    @Transactional
    public int backfillByCompany(Long cid) {
        List<AssetAccounting> rows = assetAccountingRepo
                .findByCompanyIdAndInitialValueIsNullAndStatus(cid, Constants.ENTITY_ACTIVE);

        if (rows.isEmpty()) {
            log.info("[AssetInitialValueBackfill] cid={} — no records needing backfill.", cid);
            return 0;
        }

        log.info("[AssetInitialValueBackfill] cid={} — {} record(s) to backfill.", cid, rows.size());

        List<AssetAccounting> batch = new ArrayList<>(BATCH_SIZE);
        int updated = 0;

        for (AssetAccounting item : rows) {
            BigDecimal currentValue = item.getCurrentValue() == null ? BigDecimal.ZERO : item.getCurrentValue();
            BigDecimal accumulatedDepr = item.getAccumulatedDepr() == null ? BigDecimal.ZERO : item.getAccumulatedDepr();
            item.setInitialValue(currentValue.add(accumulatedDepr));
            batch.add(item);

            if (batch.size() >= BATCH_SIZE) {
                assetAccountingRepo.saveAll(batch);
                updated += batch.size();
                log.info("[AssetInitialValueBackfill] cid={} — flushed batch, total updated so far: {}", cid, updated);
                batch.clear();
            }
        }

        // flush phần còn lại
        if (!batch.isEmpty()) {
            assetAccountingRepo.saveAll(batch);
            updated += batch.size();
        }

        log.info("[AssetInitialValueBackfill] cid={} — completed. Total updated: {}", cid, updated);
        return updated;
    }
}
