package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.repo.ApTransHeaderRepo;
import com.xdp.erp.accounting.repo.ArTransHeaderRepo;
import com.xdp.erp.accounting.repo.TransactionHeaderRepo;
import com.xdp.erp.md.share.utils.Constants;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.stream.Collectors;

@Service
@Transactional
@Log4j2
public class CountService {

    private final TransactionHeaderRepo transactionHeaderRepo;

    private final ArTransHeaderRepo arTransHeaderRepo;

    private final ApTransHeaderRepo apTransHeaderRepo;

    private final ErpMdModuleService  erpMdModuleService;

    public CountService(TransactionHeaderRepo transactionHeaderRepo, ArTransHeaderRepo arTransHeaderRepo, ApTransHeaderRepo apTransHeaderRepo, ErpMdModuleService erpMdModuleService) {
        this.transactionHeaderRepo = transactionHeaderRepo;
        this.arTransHeaderRepo = arTransHeaderRepo;
        this.apTransHeaderRepo = apTransHeaderRepo;
        this.erpMdModuleService = erpMdModuleService;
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


    public String currency(Long cid, String uid) {

        var ar = arTransHeaderRepo.findByTransStage(3);

        var ap = apTransHeaderRepo.findByTransStage(3);

        var gl = transactionHeaderRepo.findByTransactionStage(3);

        var exchangeRate = new HashSet<Long>();

        for (var item : ar ) {
            exchangeRate.add(item.getExchangeRateId());
        }

        for (var item : ap ) {
            exchangeRate.add(item.getExchangeRateId());
        }

        for (var item : gl ) {
            exchangeRate.add(item.getExchangeRateId());
        }

        var exchangeRateDTO = erpMdModuleService.listExchangeRateByIds(cid, uid, new ArrayList<>(exchangeRate));

        for (var item : ar ) {
            var c = exchangeRateDTO.stream().filter(x -> x.getId().equals(item.getExchangeRateId())).findAny().orElse(null);

            if (c != null) {

              item.setFromCurrencyId(c.getFromCurrency());
              arTransHeaderRepo.save(item);
            }
        }


        if (ap.size() != 0) {

            for (var item : ap) {
                var c = exchangeRateDTO.stream().filter(x -> x.getId().equals(item.getExchangeRateId())).findAny().orElse(null);

                if (c != null) {

                    item.setFromCurrencyId(c.getFromCurrency());
                    apTransHeaderRepo.save(item);
                }
            }
        }

        for (var item : gl ) {
            var c = exchangeRateDTO.stream().filter(x -> x.getId().equals(item.getExchangeRateId())).findAny().orElse(null);

            if (c != null) {

                item.setFromCurrencyId(c.getFromCurrency());
                transactionHeaderRepo.save(item);
            }
        }


        return "DONE";

    }


}
