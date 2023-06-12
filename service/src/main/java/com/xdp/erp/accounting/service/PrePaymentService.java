package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.PrePaymentDTO;
import com.xdp.erp.accounting.model.PrePayment;
import com.xdp.erp.accounting.model.PrePaymentReference;
import com.xdp.erp.accounting.model.PrePaymentSetting;
import com.xdp.erp.accounting.repo.PrePaymentReferenceRepo;
import com.xdp.erp.accounting.repo.PrePaymentRepo;
import com.xdp.erp.accounting.repo.PrePaymentSettingRepo;
import com.xdp.erp.accounting.request.CreatePrePaymentRequest;
import com.xdp.erp.accounting.request.CreatePrePaymentSettingRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Objects;

@Service
public class PrePaymentService {
    private static final String typeKey1 = "Revenue";
    private static final String typeKey2 = "Expense";

    private static final Map<String, Integer> prepaymentType = Map.of(
            typeKey1, 1,
            typeKey2, 2
    );

    private final PrePaymentRepo prePaymentRepo;

    private final PrePaymentSettingRepo prePaymentSettingRepo;

    private final PrePaymentReferenceRepo prePaymentReferenceRepo;

    public PrePaymentService(PrePaymentRepo prePaymentRepo, PrePaymentSettingRepo prePaymentSettingRepo, PrePaymentReferenceRepo prePaymentReferenceRepo) {
        this.prePaymentRepo = prePaymentRepo;
        this.prePaymentSettingRepo = prePaymentSettingRepo;
        this.prePaymentReferenceRepo = prePaymentReferenceRepo;
    }

    @Transactional
    public PrePaymentDTO createPrepayment(Long cid, String uid, CreatePrePaymentRequest request) {

        //create prepayment
        PrePayment prePayment = new PrePayment();
        prePayment.setPrepaymentName(request.getPrepaymentName());
        prePayment.setPrepaymentCode(request.getPrepaymentCode());
        prePayment.setPrepaymentType(request.getPrepaymentType());
        prePayment.setCoaId(request.getCoaId());
        prePayment.setEndDate(request.getEndDate());
        prePayment.setStartDate(request.getStartDate());
        prePayment.setPrepaymentMethod(request.getPrepaymentMethod());
        prePayment.setExchangeRateId(request.getExchangeRateId());
        prePayment.setPrepaymentAcct(request.getPrepaymentAcct());
        prePayment.setPrepaymentSum(request.getPrepaymentSum());
        prePayment.setAllowStatus(1);
        prePayment.setNumPeriodAllo(request.getNumPeriods());
        PrePayment savedPrePayment = prePaymentRepo.save(prePayment);

        //create prepayment setting
        for (CreatePrePaymentSettingRequest settingRequest : request.getSettingsRequest()) {
            PrePaymentSetting prePaymentSetting = new PrePaymentSetting();
            prePaymentSetting.setPrepaymentId(savedPrePayment.getId());
            if(Objects.nonNull(settingRequest.getAmtReceived())) {
                prePaymentSetting.setAmtReceived(settingRequest.getAmtReceived());
            } else {
                prePaymentSetting.setRateReceived(settingRequest.getRateReceived());
            }
            prePaymentSetting.setAcctReceived(settingRequest.getAcctReceived());
            prePaymentSettingRepo.save(prePaymentSetting);
        }

        //create prepayment reference
        PrePaymentReference prePaymentReference = new PrePaymentReference();
        prePaymentReference.setReferenceId(request.getReferenceRequest().getReferenceId());
        prePaymentReference.setPrepaymentId(savedPrePayment.getId());
        prePaymentReference.setDescription(request.getReferenceRequest().getDescription());
        prePaymentReferenceRepo.save(prePaymentReference);

        return null;
    }
}
