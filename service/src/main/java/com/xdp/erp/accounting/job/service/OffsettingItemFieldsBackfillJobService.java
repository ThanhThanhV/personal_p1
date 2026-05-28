package com.xdp.erp.accounting.job.service;

import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.model.OffsettingAccountItem;
import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.repo.OffsettingItemRepo;
import com.xdp.erp.accounting.utils.Constants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Backfill các trường mới của OffsettingAccountItem từ GlTransHeader.
 *
 * Dùng khi: đã thêm các cột fiscalYearId, periodId, postingDate, partnerType, partnerId
 * vào bảng offsetting_account_item nhưng dữ liệu cũ chưa có giá trị.
 *
 * Cơ chế: scan các bản ghi có periodId IS NULL (chưa được map),
 * JOIN với GlTransHeader để lấy thông tin, rồi UPDATE.
 */
@Slf4j
@Service
public class OffsettingItemFieldsBackfillJobService {

    private static final int BATCH_SIZE = 200;

    private final OffsettingItemRepo offsettingItemRepo;
    private final ArTransHeaderRepo arTransHeaderRepo;
    private final ApTransHeaderRepo apTransHeaderRepo;

    public OffsettingItemFieldsBackfillJobService(OffsettingItemRepo offsettingItemRepo, ArTransHeaderRepo arTransHeaderRepo, ApTransHeaderRepo apTransHeaderRepo) {
        this.offsettingItemRepo = offsettingItemRepo;
        this.arTransHeaderRepo = arTransHeaderRepo;
        this.apTransHeaderRepo = apTransHeaderRepo;
    }

    // =========================================================================
    // Entry point
    // =========================================================================

    /**
     * Backfill toàn bộ: tìm tất cả companyId có dữ liệu rồi xử lý từng cái.
     */
    public void backfillAllCompanies() {
        List<Long> companyIds = offsettingItemRepo.findDistinctCompanyIdsV2(Constants.ENTITY_ACTIVE);
        log.info("[OffsettingBackfill] Found {} company(ies) to backfill.", companyIds.size());
        for (Long cid : companyIds) {
            backfillByCompany(cid);
        }
        log.info("[OffsettingBackfill] All companies done.");
    }

    /**
     * Backfill cho một công ty cụ thể.
     * Có thể gọi riêng lẻ nếu chỉ muốn xử lý 1 công ty.
     */
    @Transactional
    public void backfillByCompany(Long cid) {
        List<Object[]> rows = offsettingItemRepo
                .findItemsWithGlNeedingBackfill(cid, Constants.ENTITY_ACTIVE);

        if (rows.isEmpty()) {
            log.info("[OffsettingBackfill] cid={} — no items needing backfill.", cid);
            return;
        }

        log.info("[OffsettingBackfill] cid={} — {} item(s) to backfill.", cid, rows.size());

        List<OffsettingAccountItem> batch = new ArrayList<>(BATCH_SIZE);
        int updated = 0;

        for (Object[] row : rows) {
            OffsettingAccountItem item = (OffsettingAccountItem) row[0];
            GlTransHeader gl          = (GlTransHeader) row[1];

            mapFieldsFromGl(cid, item, gl);
            batch.add(item);

            if (batch.size() >= BATCH_SIZE) {
                offsettingItemRepo.saveAll(batch);
                updated += batch.size();
                log.info("[OffsettingBackfill] cid={} — flushed batch, total updated so far: {}", cid, updated);
                batch.clear();
            }
        }

        // flush phần còn lại
        if (!batch.isEmpty()) {
            offsettingItemRepo.saveAll(batch);
            updated += batch.size();
        }

        log.info("[OffsettingBackfill] cid={} — completed. Total updated: {}", cid, updated);
    }

    // =========================================================================
    // Core mapping
    // =========================================================================

    /**
     * Map các trường mới từ GlTransHeader vào OffsettingAccountItem.
     *
     * fiscalYearId  ← gl.fiscalYearId
     * periodId      ← gl.periodId
     * postingDate   ← gl.postingDate
     * partnerType   ← "CUSTOMER" nếu moduleId=5, "VENDOR" nếu moduleId=2
     * partnerId     ← customerId (AR) hoặc vendorId (AP)
     */
    private void mapFieldsFromGl(Long cid, OffsettingAccountItem item, GlTransHeader gl) {
        item.setFiscalYearId(gl.getFiscalYearId());
        item.setPeriodId(gl.getPeriodId());
        item.setPostingDate(gl.getPostingDate());
        if (Long.valueOf(5L).equals(gl.getModuleId())) {
            arTransHeaderRepo.findByCompanyIdAndDocumentNumberAndStatus(cid, gl.getDocumentNumber(), Constants.ENTITY_ACTIVE)
                    .ifPresent(ar -> {
                        item.setPartnerType("CUSTOMER");
                        item.setPartnerId(ar.getCustomerId());
                    });
        } else if (Long.valueOf(2L).equals(gl.getModuleId())) {
            apTransHeaderRepo.findByCompanyIdAndDocumentNumberAndStatus(cid, gl.getDocumentNumber(), Constants.ENTITY_ACTIVE)
                    .ifPresent(ap -> {
                        item.setPartnerType("VENDOR");
                        item.setPartnerId(ap.getVendorId());
                    });
        }
    }
}
