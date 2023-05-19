package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.AccountBalanceDTO;
import com.xdp.erp.accounting.dto.AccountBalanceDetailDTO;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.repo.AccountBalanceRepo;

import com.xdp.erp.md.share.dto.AccountDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.utils.MapperUtils;
import lombok.extern.log4j.Log4j2;
import org.apache.catalina.mapper.Mapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional
@Log4j2
public class AccountBalanceService {

    private final AccountBalanceRepo repo;

    private final ErpMdModuleService erpMdModuleService;

    public AccountBalanceService(AccountBalanceRepo repo, ErpMdModuleService erpMdModuleService) {
        this.repo = repo;

        this.erpMdModuleService = erpMdModuleService;
    }

    public List<AccountBalanceDTO> getDataAccountBalance(Long cid, String uid, Date fromDate, Date toDate, Long sobId, AccountBalanceDetailDTO request) {

        var result = new ArrayList<AccountBalanceDTO>();

        // lay danh sach tai khoan theo sob
        var listAccount = erpMdModuleService.listAccountBySobId(cid, uid, sobId);
        var listAccountIds = new ArrayList<Long>();
        for (var account : listAccount) {
            listAccountIds.add(account.getId());
        }
        // lay ky ke toan theo ngay fromDate
        var periodDTO = erpMdModuleService.getPeriodByDate(cid, uid, fromDate);

        // lay so du cuoi ky
        var transactionAmount = repo.transactionAmount(cid, listAccountIds, sobId, fromDate, toDate);
        // lay so du dau ky
        var beginningBalance = repo.beginningBalance(cid, periodDTO.getId(), listAccountIds);

        for (var account : listAccount) {

            var accountBalanceDTO = new AccountBalanceDTO();

            double transactionDrAmount = 0.0;
            double transactionCrAmount = 0.0;
            double openingBalance = 0.0;
            var obType = 0;
            var cbType = 0;
            for (var transaction : transactionAmount) {
                if (transaction.get("accountId").equals(account.getId())) {
                    transactionDrAmount = Double.valueOf(transaction.get("transactionDrAmount").toString()) ;
                    transactionCrAmount = Double.valueOf(transaction.get("transactionCrAmount").toString());
                }
            }
            for (var beginning : beginningBalance) {
                if (beginning.get("accountId").equals(account.getId())) {
                    openingBalance = Double.valueOf(beginning.get("OpeningBalance").toString());
                    obType = (int) beginning.get("obType");
                }
            }
            //du cuoi ky
            double closingBalance = 0.0;
            closingBalance = openingBalance + transactionDrAmount - Math.abs(transactionCrAmount);

            //no/co cuoi ky
            if (closingBalance > 0) {
                cbType = 1;
            } else if (closingBalance < 0){
                cbType = 2;
            }
            
            accountBalanceDTO.setAccountId(account.getId());
            accountBalanceDTO.setAccountCode(account.getAccountCode());
            accountBalanceDTO.setAccountName(account.getAccountName());
            accountBalanceDTO.setOpeningBalance(BigDecimal.valueOf(openingBalance));
            accountBalanceDTO.setTransactionDrAmount(BigDecimal.valueOf(transactionDrAmount));
            accountBalanceDTO.setTransactionCrAmount(BigDecimal.valueOf(transactionCrAmount));
            accountBalanceDTO.setClosingBalance(BigDecimal.valueOf(closingBalance));
            accountBalanceDTO.setObType(obType);
            accountBalanceDTO.setCbType(cbType);
            result.add(accountBalanceDTO);
        }
        if(request.hasTrueProperty()){
            var resultAdditions = new ArrayList<AccountBalanceDTO>();
            if(request.getAccountIdAdd() != null){
                var listAccountId = request.getAccountIdAdd().split(",");
                if(listAccountId.length > 0){
                    for (String accountId : listAccountId){
                        var resultAddition = result.stream()
                                .filter(x -> x.getAccountId().equals(Long.parseLong(accountId)))
                                .collect(Collectors.toList());
                        resultAdditions.addAll(resultAddition);
                    }
                }
            }
            var resultAddition = (resultAdditions.size() > 0 ? resultAdditions : result).stream()
                    .filter(x ->
                    (request.getObTypeId() != null ? x.getObType().equals(request.getObTypeId()) : true) &&
                    (request.getCbTypeId() != null ? x.getCbType().equals(request.getCbTypeId()) : true) &&
                    (request.getOpeningBalanceAddFrom() != null ? (x.getOpeningBalance().compareTo(request.getOpeningBalanceAddFrom()) >= 0) : true) &&
                    (request.getOpeningBalanceAddTo() != null ? (x.getOpeningBalance().compareTo(request.getOpeningBalanceAddTo()) <= 0) : true) &&
                    (request.getClosingBalanceAddFrom() != null ? (x.getClosingBalance().compareTo(request.getClosingBalanceAddFrom()) >= 0) : true) &&
                    (request.getClosingBalanceAddTo() != null ? (x.getClosingBalance().compareTo(request.getClosingBalanceAddTo()) <= 0) : true) &&
                    (request.getDebtIncurredAddFrom() != null ? (x.getTransactionDrAmount().compareTo(request.getDebtIncurredAddFrom()) >= 0) : true) &&
                    (request.getDebtIncurredAddTo() != null ? (x.getTransactionDrAmount().compareTo(request.getDebtIncurredAddTo()) <= 0) :true) &&
                    (request.getCreIncurredAddFrom() != null ? (x.getTransactionCrAmount().compareTo(request.getCreIncurredAddFrom()) >= 0 ) : true) &&
                    (request.getCreIncurredAddTo() != null ? (x.getTransactionCrAmount().compareTo(request.getCreIncurredAddTo()) <=0 ) : true)
            ).collect(Collectors.toList());

            return resultAddition;
        }
        else {
            return result;
        }
    }
}
