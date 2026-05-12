package com.xdp.erp.accounting.job.service;

//import com.xdp.erp.accounting.job.model.JobHistoryBackdateLog;
//import com.xdp.erp.accounting.job.repo.JobHistoryBackdateLogRepo;
import com.xdp.erp.accounting.repo.AccountHistoryRepo;
import com.xdp.erp.accounting.service.AccountHistoryService;
import com.xdp.erp.accounting.service.ErpMdModuleService;


import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;

//@Service
//public class HistoryBackdateJobService {
//    private final JobHistoryBackdateLogRepo jobHistoryBackdateLogRepo;
//
//    private final AccountHistoryBackdateRepo accountHistoryBackdateRepo;
//
//    private final AccountHistoryRepo accountHistoryRepo;
//
//    private final AccountHistoryService accountHistoryService;
//
//    private final ErpMdModuleService erpMdModuleService;
//
//    public HistoryBackdateJobService(JobHistoryBackdateLogRepo jobHistoryBackdateLogRepo, AccountHistoryBackdateRepo accountHistoryBackdateRepo, AccountHistoryRepo accountHistoryRepo, AccountHistoryService accountHistoryService, ErpMdModuleService erpMdModuleService) {
//        this.jobHistoryBackdateLogRepo = jobHistoryBackdateLogRepo;
//        this.accountHistoryBackdateRepo = accountHistoryBackdateRepo;
//        this.accountHistoryRepo = accountHistoryRepo;
//        this.accountHistoryService = accountHistoryService;
//        this.erpMdModuleService = erpMdModuleService;
//    }

//    public void updateAccountHistory() {

//        JobHistoryBackdateLog jobHistoryBackdateLog = new JobHistoryBackdateLog();
//        jobHistoryBackdateLog.setTimeStart(Instant.now());
//
//        try {
//
//            var listHistoryBackdate = accountHistoryBackdateRepo.findByStatus(Constants.ENTITY_ACTIVE);
//
//            for(var historyBackdate : listHistoryBackdate) {
//
//                AccountHistoryDTO dto = new AccountHistoryDTO();
//
//                dto.setAccountId(historyBackdate.getAccountId());
//                dto.setPeriodId(historyBackdate.getPeriodId());
//
//                if (historyBackdate.getDebitAmount() != null && historyBackdate.getDebitAmount() != BigDecimal.ZERO) {
//                    dto.setDebitAmount(historyBackdate.getDebitAmount());
//                    dto.setCreditAmount(BigDecimal.ZERO);
//                }
//
//                if (historyBackdate.getCreditAmount() != null && historyBackdate.getCreditAmount() != BigDecimal.ZERO) {
//                    dto.setCreditAmount(historyBackdate.getCreditAmount());
//                    dto.setDebitAmount(BigDecimal.ZERO);
//                }
//
//                accountHistoryService.create(historyBackdate.getCompanyId(), historyBackdate.getUpdateBy(), dto);
//
//                historyBackdate.setStatus(Constants.ENTITY_INACTIVE);
//                accountHistoryBackdateRepo.save(historyBackdate);
//
//            }
//
//        } catch (Exception ex) {
//
//            jobHistoryBackdateLog.setSuccess(false);
//            jobHistoryBackdateLog.setException(ex.getMessage());
//
//        }
//
//        jobHistoryBackdateLog.setTimeEnd(Instant.now());
//        jobHistoryBackdateLogRepo.save(jobHistoryBackdateLog);
//
//    }

//}
