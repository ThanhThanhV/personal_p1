package com.xdp.erp.accounting.job.service;

import com.xdp.erp.accounting.model.OahJobLog;
import com.xdp.erp.accounting.repo.OahJobLogRepo;
import com.xdp.erp.accounting.utils.Constants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;

/**
 * Ghi nhật ký các lần chạy Compute / Rollback vào bảng oah_job_log.
 *
 * <p>Mỗi method đều dùng {@code REQUIRES_NEW} để tạo transaction riêng biệt,
 * đảm bảo log entry được commit ngay cả khi transaction cha bị rollback do lỗi.</p>
 */
@Slf4j
@Service
public class OahJobLogService {

    private final OahJobLogRepo repo;

    public OahJobLogService(OahJobLogRepo repo) {
        this.repo = repo;
    }

    /**
     * Tạo log entry ở trạng thái PROCESSING ngay trước khi bắt đầu xử lý.
     * Commit ngay lập tức (REQUIRES_NEW) — không phụ thuộc transaction cha.
     *
     * @param transHeaderId source GL header for realtime COMPUTE/ROLLBACK; null for jobs/backfills
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public OahJobLog startLog(Long cid, String uid, String actionType,
                              Long periodId, Long fiscalYearId, Long transHeaderId) {
        OahJobLog jobLog = new OahJobLog();
        jobLog.setCompanyId(cid);
        jobLog.setCreateBy(uid);
        jobLog.setUpdateBy(uid);
        jobLog.setStatus(Constants.ENTITY_ACTIVE);
        jobLog.setActionType(actionType);
        jobLog.setJobStatus(OahJobLog.STATUS_PROCESSING);
        jobLog.setPeriodId(periodId);
        jobLog.setFiscalYearId(fiscalYearId);
        jobLog.setTransHeaderId(transHeaderId);
        return repo.save(jobLog);
    }

    /**
     * Cập nhật log entry thành SUCCESS sau khi xử lý hoàn tất.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markSuccess(Long logId, String uid) {
        repo.findById(logId).ifPresentOrElse(jobLog -> {
            jobLog.setJobStatus(OahJobLog.STATUS_SUCCESS);
            jobLog.setFinishedAt(new Date());
            jobLog.setUpdateBy(uid);
            repo.save(jobLog);
        }, () -> log.warn("[OahJobLog] markSuccess – log not found for id={}", logId));
    }

    /**
     * Cập nhật log entry thành FAILED khi có ngoại lệ xảy ra.
     * errorMessage được cắt tối đa 2000 ký tự để tránh tràn column.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(Long logId, String uid, String errorMessage) {
        repo.findById(logId).ifPresentOrElse(jobLog -> {
            jobLog.setJobStatus(OahJobLog.STATUS_FAILED);
            jobLog.setFinishedAt(new Date());
            jobLog.setUpdateBy(uid);
            jobLog.setErrorMessage(truncate(errorMessage, 2000));
            repo.save(jobLog);
        }, () -> log.warn("[OahJobLog] markFailed – log not found for id={}", logId));
    }

    private String truncate(String s, int maxLen) {
        if (s == null) return null;
        return s.length() <= maxLen ? s : s.substring(0, maxLen);
    }
}
