//package com.xdp.erp.accounting.service;
//
//import com.xdp.erp.accounting.model.AccountHistory;
//import com.xdp.erp.accounting.model.AccountHistoryBackdate;
//import com.xdp.erp.accounting.repo.AccountHistoryBackdateRepo;
//import com.xdp.erp.md.share.dto.AccountHistoryBackdateDTO;
//import com.xdp.erp.md.share.dto.AccountHistoryDTO;
//import com.xdp.erp.md.share.utils.Constants;
//import com.xdp.lib.exceptions.BusinessException;
//import com.xdp.lib.exceptions.EntityNotFoundException;
//import lombok.extern.log4j.Log4j2;
//import org.springframework.stereotype.Service;
//import org.springframework.transaction.annotation.Transactional;
//
//import java.math.BigDecimal;
//import java.text.ParseException;
//import java.text.SimpleDateFormat;
//import java.util.Date;
//
//@Service
//@Transactional
//@Log4j2
//public class AccountHistoryBackdateService {
//
//    private final AccountHistoryBackdateRepo repo;
//
//    private final ErpMdModuleService erpMdModuleService;
//
//    private final AccountHistoryService accountHistoryService;
//
//    public AccountHistoryBackdateService(AccountHistoryBackdateRepo repo, ErpMdModuleService erpMdModuleService, AccountHistoryService accountHistoryService) {
//        this.repo = repo;
//        this.erpMdModuleService = erpMdModuleService;
//        this.accountHistoryService = accountHistoryService;
//    }
//
//    /**
//     * common validate
//     **/
//    public void valid(AccountHistoryBackdateDTO request) {
//
//        if (request.getPeriodId() == null || request.getPeriodId() == 0l) {
//            throw new BusinessException("invalid-period-id");
//        }
//
//        if (request.getAccountId() == null || request.getAccountId() == 0l) {
//            throw new BusinessException("invalid-account-id");
//        }
//    }
//
//    public AccountHistoryBackdateDTO create(Long cid, String uid, AccountHistoryBackdateDTO request) throws ParseException {
//        valid(request);
//
//        SimpleDateFormat sdformat = new SimpleDateFormat("yyyy-MM-dd");
//
//        AccountHistoryBackdate result = repo.findByCompanyIdAndAccountIdAndPeriodIdAndStatus(cid, request.getAccountId(), request.getPeriodId(), Constants.STATUS_ACTIVE).orElse(new AccountHistoryBackdate());
//
//        if (result.isNew()) {
//
//            //Check current period
//            var period = erpMdModuleService.getPeriod(cid, uid, request.getPeriodId());
//            if (period != null) {
//                Date startDate = sdformat.parse(sdformat.format(period.getStartDate()));
//                Date endDate = sdformat.parse(sdformat.format(period.getEndDate()));
//                Date currentDate = sdformat.parse(sdformat.format(new Date()));
//                if (currentDate.before(startDate)) {
//                    AccountHistoryBackdate obj = AccountHistoryBackdate.of(cid, uid, request);
//
//                    if (request.getCreditAmount() == null) {
//                        obj.setCreditAmount(BigDecimal.ZERO);
//                    }
//
//                    if (request.getDebitAmount() == null) {
//                        obj.setDebitAmount(BigDecimal.ZERO);
//                    }
//                    obj.setCompanyId(cid);
//                    obj.setCreateBy(uid);
//                    obj.setUpdateBy(uid);
//                    obj.setStatus(Constants.ENTITY_ACTIVE);
//                    obj = repo.save(obj);
//                } else {
//                    AccountHistoryDTO dto = new AccountHistoryDTO();
//
//                    dto.setAccountId(request.getAccountId());
//                    dto.setPeriodId(request.getPeriodId());
//
//                    if (request.getDebitAmount() != null && request.getDebitAmount() != BigDecimal.ZERO) {
//                        dto.setDebitAmount(request.getDebitAmount());
//                        dto.setCreditAmount(BigDecimal.ZERO);
//                    }
//
//                    if (request.getCreditAmount() != null && request.getCreditAmount() != BigDecimal.ZERO) {
//                        dto.setCreditAmount(request.getCreditAmount());
//                        dto.setDebitAmount(BigDecimal.ZERO);
//                    }
//
//                    accountHistoryService.create(cid, uid, dto);
//                }
//            }
//        }
//        return request;
//    }
//
//    public AccountHistoryBackdate findByCompanyIdAndId(Long cid, Long id) {
//
//        return repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(AccountHistory.class, id));
//
//    }
//}
