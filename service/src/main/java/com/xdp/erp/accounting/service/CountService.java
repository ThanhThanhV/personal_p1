package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.repo.TransactionHeaderRepo;
import com.xdp.erp.md.share.utils.Constants;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
@Log4j2
public class CountService {

    private final TransactionHeaderRepo transactionHeaderRepo;

    private final ArTransHeaderRepo arTransHeaderRepo;

    public CountService(TransactionHeaderRepo transactionHeaderRepo, ArTransHeaderRepo arTransHeaderRepo) {
        this.transactionHeaderRepo = transactionHeaderRepo;
        this.arTransHeaderRepo = arTransHeaderRepo;
    }


    public Long countSalePerson(Long cid, String personIds) {

        var salePersonIds = new ArrayList<Long>();

        for (String personId : personIds.split(",")) {
            salePersonIds.add(Long.parseLong(personId));
        }

        long isUsed = 0L;

        var countGL = transactionHeaderRepo.countByCompanyIdAndSalePersonIdInAndStatus(cid, salePersonIds, Constants.ENTITY_ACTIVE);

        if (countGL > 0) {
            isUsed = 1L;
        }

        var countAr = arTransHeaderRepo.countByCompanyIdAndSalePersonIdInAndStatus(cid, salePersonIds, Constants.ENTITY_ACTIVE);

        if (countAr > 0) {
            isUsed = 1L;
        }

        return isUsed;
    }

    public Long countExchangeRate(Long cid, String exchangeRateIds) {

        var exRateIds = new ArrayList<Long>();

        for (String personId : exchangeRateIds.split(",")) {
            exRateIds.add(Long.parseLong(personId));
        }

        long isUsed = 0L;

        var countGL = transactionHeaderRepo.countByCompanyIdAndExchangeRateIdInAndStatus(cid, exRateIds, Constants.ENTITY_ACTIVE);

        if (countGL > 0) {
            isUsed = 1L;
        }

        var countAr = arTransHeaderRepo.countByCompanyIdAndExchangeRateIdInAndStatus(cid, exRateIds, Constants.ENTITY_ACTIVE);

        if (countAr > 0) {
            isUsed = 1L;
        }

        return isUsed;
    }




}
