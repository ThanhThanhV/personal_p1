package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.new_feature.model.CashflowForecastHistory;
import com.xdp.erp.accounting.new_feature.repo.CashflowForecastHistoryRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class CashflowForecastHistoryService {

    private final CashflowForecastHistoryRepo historyRepo;

    /**
     * Lấy toàn bộ snapshot lịch sử dòng tiền hợp lệ (status = 1) tính lũy kế đến kỳ (year, month).
     */
    public List<CashflowForecastHistory> getActiveHistoryUpToPeriod(Long cid, Integer year, Integer month) {
        if (historyRepo == null || cid == null || year == null || month == null) {
            return Collections.emptyList();
        }
        return historyRepo.findAllActiveUpToPeriod(cid, year, month, 1);
    }

    /**
     * Lấy toàn bộ snapshot lịch sử dòng tiền trong 1 năm tài chính.
     */
    public List<CashflowForecastHistory> getActiveHistoryByYear(Long cid, Integer year) {
        if (historyRepo == null || cid == null || year == null) {
            return Collections.emptyList();
        }
        return historyRepo.findByCompanyIdAndYearAndStatus(cid, year, 1);
    }

    /**
     * Lấy danh sách snapshot lịch sử trong 1 tháng cụ thể.
     */
    public List<CashflowForecastHistory> getActiveHistoryByMonth(Long cid, Integer year, Integer month) {
        if (historyRepo == null || cid == null || year == null || month == null) {
            return Collections.emptyList();
        }
        return historyRepo.findByCompanyIdAndYearAndMonthAndStatus(cid, year, month, 1);
    }

    /**
     * Tìm 1 dòng snapshot theo periodId và rowKey (ví dụ: CLOSING_CASH, CLOSING_BANK...).
     */
    public Optional<CashflowForecastHistory> getHistoryByPeriodAndRowKey(Long cid, Long periodId, String rowKey) {
        if (historyRepo == null || cid == null || periodId == null || rowKey == null) {
            return Optional.empty();
        }
        return historyRepo.findByCompanyIdAndPeriodIdAndRowKeyAndStatus(cid, periodId, rowKey, 1);
    }

    /**
     * Tìm 1 dòng snapshot theo year, month và rowKey.
     */
    public Optional<CashflowForecastHistory> getHistoryByYearAndMonthAndRowKey(Long cid, Integer year, Integer month, String rowKey) {
        if (historyRepo == null || cid == null || year == null || month == null || rowKey == null) {
            return Optional.empty();
        }
        return historyRepo.findByCompanyIdAndYearAndMonthAndRowKeyAndStatus(cid, year, month, rowKey, 1);
    }

    /**
     * Lưu danh sách snapshot cho một Header dự báo (ghi đè snapshot cũ của header nếu có).
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveSnapshotsForHeader(Long cid, Long headerId, List<CashflowForecastHistory> snapshots) {
        if (historyRepo == null || cid == null || headerId == null || CollectionUtils.isEmpty(snapshots)) {
            return;
        }
        historyRepo.deleteByCompanyIdAndForecastHeaderId(cid, headerId);
        Instant now = Instant.now();
        for (CashflowForecastHistory h : snapshots) {
            if (h.getStatus() == null || h.getStatus() == 0) {
                h.setStatus(1);
            }
            if (h.getCreateDate() == null) {
                h.setCreateDate(now);
            }
            h.setModifiedDate(now);
        }
        historyRepo.saveAll(snapshots);
        log.debug("Saved {} snapshots for headerId={} cid={}", snapshots.size(), headerId, cid);
    }

    /**
     * Lưu danh sách snapshot cho một tháng quá khứ (Rebuild past month).
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveSnapshotsForPastMonth(Long cid, Integer year, Integer month, List<CashflowForecastHistory> snapshots) {
        if (historyRepo == null || cid == null || year == null || month == null || CollectionUtils.isEmpty(snapshots)) {
            return;
        }
        historyRepo.deleteByCompanyIdAndYearAndMonth(cid, year, month);
        Instant now = Instant.now();
        for (CashflowForecastHistory h : snapshots) {
            if (h.getStatus() == null || h.getStatus() == 0) {
                h.setStatus(1);
            }
            if (h.getCreateDate() == null) {
                h.setCreateDate(now);
            }
            h.setModifiedDate(now);
        }
        historyRepo.saveAll(snapshots);
        log.debug("Saved {} snapshots for past period {}/{} cid={}", snapshots.size(), month, year, cid);
    }
}
