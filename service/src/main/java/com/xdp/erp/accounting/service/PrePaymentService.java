package com.xdp.erp.accounting.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.dto.PrePaymentDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.prePayment.CreatePrePaymentRequest;
import com.xdp.erp.accounting.request.prePayment.CreatePrePaymentSettingRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class PrePaymentService {
    private static final String typeKey1 = "Revenue";
    private static final String typeKey2 = "Expense";

    private final ObjectMapper mapper = new ObjectMapper();

    private static final Map<String, Integer> prepaymentType = Map.of(
            typeKey1, 1,
            typeKey2, 2
    );

    private final PrePaymentRepo prePaymentRepo;

    private final PrePaymentSettingRepo prePaymentSettingRepo;

    private final PrePaymentReferenceRepo prePaymentReferenceRepo;

    private final PrePaymentHisRepo prePaymentHisRepo;

    private final PrePaymentAlloRepo prePaymentAlloRepo;

    public PrePaymentService(PrePaymentRepo prePaymentRepo, PrePaymentSettingRepo prePaymentSettingRepo, PrePaymentReferenceRepo prePaymentReferenceRepo, PrePaymentHisRepo prePaymentHisRepo, PrePaymentAlloRepo prePaymentAlloRepo) {
        this.prePaymentRepo = prePaymentRepo;
        this.prePaymentSettingRepo = prePaymentSettingRepo;
        this.prePaymentReferenceRepo = prePaymentReferenceRepo;
        this.prePaymentHisRepo = prePaymentHisRepo;
        this.prePaymentAlloRepo = prePaymentAlloRepo;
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
        prePayment.setCompanyId(cid);
        prePayment.setCreateBy(uid);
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

            prePaymentSetting.setCompanyId(cid);
            prePaymentSetting.setCreateBy(uid);
            PrePaymentSetting savedSetting = prePaymentSettingRepo.save(prePaymentSetting);

            PrePaymentAllo prePaymentAllo = mapper.convertValue(settingRequest.getAllocationRequest(), PrePaymentAllo.class);
            prePaymentAllo.setPrepaymentSettingId(savedSetting.getId());
            prePaymentAlloRepo.save(prePaymentAllo);
        }

        //create prepayment reference
        PrePaymentReference prePaymentReference = new PrePaymentReference();
        prePaymentReference.setReferenceId(request.getReferenceRequest().getReferenceId());
        prePaymentReference.setPrepaymentId(savedPrePayment.getId());
        prePaymentReference.setDescription(request.getReferenceRequest().getDescription());
        prePaymentReference.setCompanyId(cid);
        prePaymentReference.setCreateBy(uid);
        prePaymentReferenceRepo.save(prePaymentReference);

        return null;
    }

    public List<PrePaymentDTO> getPrepaymentList(Long cid, String uid, String searchKey, Date toDate) {
        List<PrePayment> prePayments = prePaymentRepo.searchPrepayment(cid, searchKey, toDate);
        List<PrePaymentDTO> prepayments = new ArrayList<>();
        for (PrePayment prePayment : prePayments) {
            PrePaymentDTO prePaymentDTO = mapper.convertValue(prePayment, PrePaymentDTO.class);

            BigDecimal allocationPerPeriod = prePayment.getPrepaymentSum().divide(BigDecimal.valueOf(prePayment.getNumPeriodAllo()), RoundingMode.UNNECESSARY);
            prePaymentDTO.setAllocationAmt(allocationPerPeriod);

            List<PrePaymentHis> prePaymentHis = prePaymentHisRepo.findByPrePaymentId(prePayment.getId());
            BigDecimal allocatedAmt = BigDecimal.ZERO;
            allocatedAmt = prePaymentHis.stream().map(PrePaymentHis::getAllowcationAmt).reduce(allocatedAmt, BigDecimal::add);
            prePaymentDTO.setAllocationAmt(allocatedAmt);

            prePaymentDTO.setAllocationRemain(prePaymentDTO.getPrepaymentSum().subtract(allocatedAmt));

            prepayments.add(prePaymentDTO);
        }
        return prepayments;
    }
}
