package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.model.ImportLog;
import com.xdp.erp.accounting.repo.ImportLogRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ImportLogService {

    private final ImportLogRepo importLogRepo;

    public ImportLog saveImportLog(Long cid, String uid, Long idTransRoot, Long idTrans, Integer moduleType, String message) {
        ImportLog importLog = new ImportLog();
        importLog.setCompanyId(cid);
        importLog.setCreateBy(uid);
        importLog.setTransRootId(idTransRoot);
        importLog.setTransId(idTrans);
        importLog.setModuleType(moduleType);
        importLog.setMessage(message);
        return importLogRepo.save(importLog);
    }
}
