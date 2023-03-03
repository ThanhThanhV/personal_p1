package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ResultAccountForwardDTO;
import com.xdp.erp.accounting.dto.ResultForwardDTO;
import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.repo.AccountHistoryRepo;
import com.xdp.erp.md.share.dto.AccountHistoryDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional
@Log4j2
public class AccountHistoryService {

    private final AccountHistoryRepo repo;

    private final ErpMdModuleService erpMdModuleService;


    public AccountHistoryService(AccountHistoryRepo repo, ErpMdModuleService erpMdModuleService) {
        this.repo = repo;
        this.erpMdModuleService = erpMdModuleService;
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
        AccountHistory exists = repo.findByCompanyIdAndAccountIdAndOrganizationIdAndPeriodIdAndStatus(cid, request.getAccountId(), request.getOrganizationId(), request.getPeriodId(), Constants.ENTITY_ACTIVE).orElse(new AccountHistory());
        if (!exists.isNew()) {

            var originalCreditAmount = Math.abs(Double.parseDouble(request.getCreditAmount().toString()));
            var originalDebitAmount = Math.abs(Double.parseDouble(request.getDebitAmount().toString()));

            if(exists.getCreditAmount() != null) {
                exists.setCreditAmount(exists.getCreditAmount().add(BigDecimal.valueOf(originalCreditAmount).multiply(BigDecimal.valueOf(-1))));
            } else {
                exists.setCreditAmount(BigDecimal.ZERO);
            }
            if(exists.getDebitAmount() != null) {
                exists.setDebitAmount(exists.getDebitAmount().add(BigDecimal.valueOf(originalDebitAmount)));
            } else {
                exists.setDebitAmount(BigDecimal.ZERO);
            }

            var endBalance = exists.getEndBalance().add(exists.getDebitAmount()).subtract(exists.getDebitAmount());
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


            var lastAccountHistory = repo.getAccountHistoryByCreateDate(cid, request.getOrganizationId(), request.getAccountId()).orElse(new AccountHistory());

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

        var listAccount = repo.listAccountHistoryByPeriod(cid, salePersonDTO.getOrganizationId(), periodId,  listAccountId);
        return listAccount;
    }

    public AccountHistory findByCompanyIdAndId(Long cid, Long id){

        return repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(AccountHistory.class, id));

    }

    public List<AccountHistoryDTO> getByAccountIdAndPeriodId(Long cid, Long organizationId, String accountIds, Long periodId){

        var result = new ArrayList<AccountHistoryDTO>();

        var accountIdsToQuery = new ArrayList<Long>();
        for (String x : accountIds.split(",")) {
            accountIdsToQuery.add(Long.parseLong(x));
        }

        var listAccHistory = repo.findByCompanyIdAndAccountIdInAndOrganizationIdAndPeriodIdAndStatus(cid, accountIdsToQuery, organizationId, periodId, Constants.ENTITY_ACTIVE);

        for (var accountHistory : listAccHistory){

            result.add(accountHistory.toDTO());

        }

        return result;

    }

    public List<ResultAccountForwardDTO> getEndBalance(Long cid, String uid, Long periodId){

        var result = new ArrayList<ResultAccountForwardDTO>();

        var listAccountForwards = erpMdModuleService.getListAccountForward(cid, uid);

        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);

        var listAccountIds = new ArrayList<Long>();

        for (var accountForward : listAccountForwards){

            listAccountIds.add(Long.parseLong(accountForward.get("accountIdSend").toString()));
            listAccountIds.add(Long.parseLong(accountForward.get("accountIdReceived").toString()));

            }

        var listAccountHistory = repo.findByCompanyIdAndAccountIdInAndOrganizationIdAndPeriodIdAndStatus(cid, listAccountIds, salePersonDTO.getOrganizationId(), periodId, Constants.ENTITY_ACTIVE);

        for (var accountForward : listAccountForwards){

            var resultAccountForwardDTO = new ResultAccountForwardDTO();

            resultAccountForwardDTO.setId(Long.parseLong(accountForward.get("id").toString()));
            resultAccountForwardDTO.setAccountIdSender(Long.parseLong(accountForward.get("accountIdSend").toString()));
            resultAccountForwardDTO.setAccountIdReceiver(Long.parseLong(accountForward.get("accountIdReceived").toString()));
            resultAccountForwardDTO.setAccountForwardType(Integer.parseInt(accountForward.get("accountForwardType").toString()));

            if (accountForward.get("description") != null){
                resultAccountForwardDTO.setDescription(accountForward.get("description").toString());
            }
            resultAccountForwardDTO.setSequence(Integer.parseInt(accountForward.get("sequence").toString()));

            for (var accountHistory : listAccountHistory){

                if (accountHistory.getAccountId().equals(resultAccountForwardDTO.getAccountIdSender())){

                    resultAccountForwardDTO.setEndBalanceSender(accountHistory.getEndBalance());

                }

                if (accountHistory.getAccountId().equals(resultAccountForwardDTO.getAccountIdReceiver())){

                    resultAccountForwardDTO.setEndBalanceReceiver(accountHistory.getEndBalance());

                }

            }

            result.add(resultAccountForwardDTO);

        }

       return result;

    }




    public Map<String, Object > updateAmount(Long cid, Long organizationId, Long accountIdSender, Long accountIdReceiver, Long periodId){

        var mapAmount = new HashMap<String, Object>();

        var accountHistorySender = repo.findByCompanyIdAndAccountIdAndOrganizationIdAndPeriodIdAndStatus( cid, accountIdSender, organizationId, periodId, Constants.ENTITY_ACTIVE).orElseThrow(() -> new EntityNotFoundException(AccountHistory.class, accountIdSender));
        mapAmount.put("lastEndBalanceSender", accountHistorySender.getEndBalance());

        var accountHistoryReceiver = repo.findByCompanyIdAndAccountIdAndOrganizationIdAndPeriodIdAndStatus( cid, accountIdReceiver, organizationId, periodId, Constants.ENTITY_ACTIVE).orElseThrow(() -> new EntityNotFoundException(AccountHistory.class, accountIdReceiver));
        mapAmount.put("lastEndBalanceReceiver", accountHistoryReceiver.getEndBalance());

        var amount = accountHistorySender.getEndBalance().add(accountHistoryReceiver.getEndBalance());
        mapAmount.put("amount", amount);

        var amountForward = accountHistorySender.getEndBalance();
        mapAmount.put("amountForward", amountForward);

        accountHistorySender.setEndBalance(BigDecimal.ZERO);
        accountHistoryReceiver.setEndBalance(amount);

        repo.save(accountHistorySender);
        repo.save(accountHistoryReceiver);

        return mapAmount;

    }
}
