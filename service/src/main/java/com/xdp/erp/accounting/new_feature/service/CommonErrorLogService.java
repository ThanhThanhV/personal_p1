package com.xdp.erp.accounting.new_feature.service;


import com.xdp.erp.accounting.new_feature.dto.CommonErrorLogDTO;
import com.xdp.erp.accounting.new_feature.model.CommonErrorLog;
import com.xdp.erp.accounting.new_feature.repo.CommonErrorLogRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Instant;

@Service
@RequiredArgsConstructor
@Slf4j
public class CommonErrorLogService {

    private final CommonErrorLogRepo commonErrorLogRepo;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void createLog(Long cid, String uid, String type, Long referenceId, Exception e) {
        // delete old err log
        deleteOldErrorLog(cid, referenceId, type);
        // create new err log
        CommonErrorLog log = new CommonErrorLog();
        log.setType(type);
        log.setReferenceId(referenceId);
        log.setErrorMessage(e.getMessage());
        log.setStackTrace(getStackTrace(e));
        log.setCompanyId(cid);
        log.setCreateBy(uid);
        log.setCreateDate(Instant.now());
        commonErrorLogRepo.save(log);
    }

    // Duyệt thành công thì xóa log gây lỗi trước đó
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void afterSuccess(Long cid, Long referenceId, String type){
        deleteOldErrorLog(cid, referenceId, type);
    }

    public CommonErrorLogDTO getErrLogByForecastId(Long cid, Long forecastId, String type) {
        CommonErrorLog errorLog = commonErrorLogRepo
                .findFirstByCompanyIdAndReferenceIdAndTypeOrderByCreateDateDesc(cid,
                        forecastId, type);
        return CommonErrorLog.toDTO(errorLog);
    }

    private void deleteOldErrorLog(Long cid, Long referenceId, String type){
        commonErrorLogRepo.deleteByCompanyIdAndReferenceIdAndType(
                cid,
                referenceId,
                type);
    }

    private String getStackTrace(Exception e) {
        StringWriter sw = new StringWriter();
        e.printStackTrace(new PrintWriter(sw));
        return sw.toString();
    }
}
