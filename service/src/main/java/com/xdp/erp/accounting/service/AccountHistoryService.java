package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ResultAccountForwardDTO;
import com.xdp.erp.accounting.dto.UpdateAccountHistoryDTO;
import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.model.CFEndBalance;
import com.xdp.erp.accounting.model.CarryForward;
import com.xdp.erp.accounting.repo.AccountHistoryRepo;
import com.xdp.erp.accounting.repo.CFEndBalanceRepo;
import com.xdp.erp.accounting.repo.CarryForwardItemRepo;
import com.xdp.erp.accounting.repo.CarryForwardRepo;
import com.xdp.erp.md.share.dto.AccountHistoryDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
@Log4j2
public class AccountHistoryService {

    private final AccountHistoryRepo repo;

    private final ErpMdModuleService erpMdModuleService;

    private final CFEndBalanceRepo cfEndBalanceRepo;

    private final CarryForwardItemRepo carryForwardItemRepo;

    private final CarryForwardRepo  carryForwardRepo;


    public AccountHistoryService(AccountHistoryRepo repo, ErpMdModuleService erpMdModuleService, CFEndBalanceRepo cfEndBalanceRepo, CarryForwardItemRepo carryForwardItemRepo, CarryForwardRepo carryForwardRepo) {
        this.repo = repo;
        this.erpMdModuleService = erpMdModuleService;
        this.cfEndBalanceRepo = cfEndBalanceRepo;
        this.carryForwardItemRepo = carryForwardItemRepo;
        this.carryForwardRepo = carryForwardRepo;
    }


    /**
     * common validate
     **/
    public void valid(AccountHistoryDTO request) {

        if (request.getPeriodId() == null || request.getPeriodId() == 0l) {
            throw new BusinessException("invalid-period-id");
        }
    }

    /**
     * create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/

    public AccountHistoryDTO create(Long cid, String uid, AccountHistoryDTO request) {
        valid(request);
        AccountHistory exists = repo.findByCompanyIdAndAccountIdAndCompanyCodeIdAndPeriodIdAndStatus(cid, request.getAccountId(), request.getCompanyCodeId(), request.getPeriodId(), Constants.ENTITY_ACTIVE).orElse(new AccountHistory());
        if (!exists.isNew()) {

            var originalCreditAmount = Math.abs(Double.parseDouble(request.getCreditAmount().toString()));
            var originalDebitAmount = Math.abs(Double.parseDouble(request.getDebitAmount().toString()));

            if (exists.getCreditAmount() != null) {
                exists.setCreditAmount(exists.getCreditAmount().add(BigDecimal.valueOf(originalCreditAmount).multiply(BigDecimal.valueOf(-1))));
            } else {
                exists.setCreditAmount(BigDecimal.ZERO);
            }
            if (exists.getDebitAmount() != null) {
                exists.setDebitAmount(exists.getDebitAmount().add(BigDecimal.valueOf(originalDebitAmount)));
            } else {
                exists.setDebitAmount(BigDecimal.ZERO);
            }

            var endBalance = ((exists.getPtdCreditBalance().add(exists.getPtdDebitBalance())).add(exists.getDebitAmount())).subtract(BigDecimal.valueOf(Math.abs(Double.parseDouble(exists.getCreditAmount().toString()))));
            exists.setEndBalance(endBalance);

            repo.save(exists);

            return exists.toDTO();
        } else {

            AccountHistory obj = AccountHistory.of(cid, uid, request);


            if (request.getCreditAmount() == null) {
                obj.setCreditAmount(BigDecimal.ZERO);
            }

            if (request.getDebitAmount() == null) {
                obj.setDebitAmount(BigDecimal.ZERO);
            }


            var lastAccountHistory = repo.getAccountHistoryByCreateDate(cid, request.getCompanyCodeId(), request.getAccountId()).orElse(new AccountHistory());

            if (!lastAccountHistory.isNew()) {
                if (lastAccountHistory.getEndBalance().compareTo(BigDecimal.ZERO) == 1) {
                    obj.setPtdDebitBalance(lastAccountHistory.getEndBalance());
                    obj.setPtdCreditBalance(BigDecimal.ZERO);
                } else if (lastAccountHistory.getEndBalance().compareTo(BigDecimal.ZERO) == -1) {
                    obj.setPtdCreditBalance(lastAccountHistory.getEndBalance());
                    obj.setPtdDebitBalance(BigDecimal.ZERO);
                } else {
                    obj.setPtdCreditBalance(BigDecimal.ZERO);
                    obj.setPtdDebitBalance(BigDecimal.ZERO);
                }
            } else {
                obj.setPtdCreditBalance(BigDecimal.ZERO);
                obj.setPtdDebitBalance(BigDecimal.ZERO);
            }

            var endBalance = ((obj.getPtdCreditBalance().add(obj.getPtdDebitBalance())).add(obj.getDebitAmount())).subtract(BigDecimal.valueOf(Math.abs(Double.parseDouble(obj.getCreditAmount().toString()))));
            obj.setEndBalance(endBalance);

            obj.setCompanyId(cid);
            obj.setCreateBy(uid);
            obj.setUpdateBy(uid);
            obj.setStatus(Constants.ENTITY_ACTIVE);
            obj = repo.save(obj);

            var sequence = repo.countByCompanyIdAndAccountIdAndCompanyCodeIdAndStatusLessThanEqual(cid, request.getAccountId(), request.getCompanyCodeId(), Constants.ENTITY_ACTIVE);
            obj.setSequence(sequence);
            obj = repo.save(obj);

            return obj.toDTO();
        }
    }


    /**
     * delete Account
     * cid : id of company update
     * uid: id of user update
     * id: id of record
     **/

    public AccountHistoryDTO markDelete(Long cid, String uid, Long id) {
        AccountHistory obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(AccountHistory.class, id));
        obj.setStatus(Constants.ENTITY_ACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        return obj.toDTO();
    }


    /**
     * find AccountClass by id
     * cid : id of company update
     * search: String searchText
     **/
    public List<AccountHistory> listAccountHistory(Long cid, String uid, Long periodId, String accountIds) {

        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);

        var listAccountId = new ArrayList<Long>();

        for (String x : accountIds.split(",")) {
            listAccountId.add(Long.parseLong(x));
        }

        var listAccount = repo.listAccountHistoryByPeriod(cid, salePersonDTO.getOrganizationId(), periodId, listAccountId);
        return listAccount;
    }

    public AccountHistory findByCompanyIdAndId(Long cid, Long id) {

        return repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(AccountHistory.class, id));

    }

    public List<AccountHistoryDTO> getByAccountIdAndPeriodId(Long cid, Long organizationId, String accountIds, Long periodId) {

        var result = new ArrayList<AccountHistoryDTO>();

        var accountIdsToQuery = new ArrayList<Long>();
        for (String x : accountIds.split(",")) {
            accountIdsToQuery.add(Long.parseLong(x));
        }

        var listAccHistory = repo.findByCompanyIdAndAccountIdInAndCompanyCodeIdAndPeriodIdAndStatus(cid, accountIdsToQuery, organizationId, periodId, Constants.ENTITY_ACTIVE);

        for (var accountHistory : listAccHistory) {

            result.add(accountHistory.toDTO());

        }

        return result;

    }

    public List<ResultAccountForwardDTO> getEndBalance(Long cid, String uid, Long carryForwardId) {

        var carryForward = carryForwardRepo.findByCompanyIdAndIdAndStatus(cid, carryForwardId, Constants.ENTITY_ACTIVE).orElseThrow(() -> new EntityNotFoundException(CarryForward.class, carryForwardId));

        var result = new ArrayList<ResultAccountForwardDTO>();

        var listCarryForwardItem = carryForwardItemRepo.findByCompanyIdAndCarryForwardIdAndStatus(cid, carryForward.getId(), Constants.ENTITY_ACTIVE);

        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);

        var listAccountIds = new HashSet<Long>();

        for (var carryForwardItem : listCarryForwardItem) {

            listAccountIds.add(carryForwardItem.getAccountIdSender());
            listAccountIds.add(carryForwardItem.getAccountIdReceiver());

        }

        var listAccountHistory = repo.findByCompanyIdAndAccountIdInAndCompanyCodeIdAndPeriodIdAndStatus(cid, listAccountIds.stream().collect(Collectors.toList()), salePersonDTO.getCompanyCodeId(), carryForward.getPeriodId(), Constants.ENTITY_ACTIVE);

        for (var carryForwardItem : listCarryForwardItem) {

            var resultAccountForwardDTO = new ResultAccountForwardDTO();

            resultAccountForwardDTO.setCarryForwardItemId(carryForwardItem.getId());
            resultAccountForwardDTO.setSequence(carryForwardItem.getSequence());
            resultAccountForwardDTO.setAccountForwardType(carryForwardItem.getAccountForwardType());

            for (var accountHistory : listAccountHistory) {

                if (accountHistory.getAccountId().equals(carryForwardItem.getAccountIdSender())) {

                    resultAccountForwardDTO.setEndBalanceSender(accountHistory.getEndBalance());
                    resultAccountForwardDTO.setAccountIdSender(accountHistory.getAccountId());
                    resultAccountForwardDTO.setLocalAmount(accountHistory.getEndBalance());

                }

                if (accountHistory.getAccountId().equals(carryForwardItem.getAccountIdReceiver())) {

                    resultAccountForwardDTO.setEndBalanceReceiver(accountHistory.getEndBalance());
                    resultAccountForwardDTO.setAccountIdReceiver(accountHistory.getAccountId());

                }

            }

            result.add(resultAccountForwardDTO);

        }

        return result;

    }


    public List<CFEndBalance> saveAmount(Long cid, String uid, Long carryForwardId, List<UpdateAccountHistoryDTO> dtos) {


        var result = new ArrayList<CFEndBalance>();

        for (var dto : dtos) {

            var cfEndBalance = CFEndBalance.of(cid, uid, dto);
            cfEndBalance.setCarryForwardId(carryForwardId);
            cfEndBalance.setStatus(Constants.ENTITY_ACTIVE);
            cfEndBalance = cfEndBalanceRepo.save(cfEndBalance);
            result.add(cfEndBalance);

        }

        return result;

    }
}
