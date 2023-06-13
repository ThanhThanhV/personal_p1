package com.xdp.erp.accounting.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.dto.AllocationPrepaymentPeriodDTO;
import com.xdp.erp.accounting.dto.PrePaymentDTO;
import com.xdp.erp.accounting.dto.PrePaymentSettingDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.prePayment.AllocatePeriodRequest;
import com.xdp.erp.accounting.request.prePayment.CreatePrePaymentRequest;
import com.xdp.erp.accounting.request.prePayment.CreatePrePaymentSettingRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.ZoneId;
import java.util.*;

@Service
public class PrePaymentService {

    private final ObjectMapper mapper;

    private final PrePaymentRepo prePaymentRepo;

    private final PrePaymentSettingRepo prePaymentSettingRepo;

    private final PrePaymentReferenceRepo prePaymentReferenceRepo;

    private final PrePaymentHisRepo prePaymentHisRepo;

    private final PrePaymentAlloRepo prePaymentAlloRepo;

    public PrePaymentService(ObjectMapper mapper, PrePaymentRepo prePaymentRepo, PrePaymentSettingRepo prePaymentSettingRepo,
                             PrePaymentReferenceRepo prePaymentReferenceRepo, PrePaymentHisRepo prePaymentHisRepo,
                             PrePaymentAlloRepo prePaymentAlloRepo) {
        this.mapper = mapper;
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
        prePayment.setEndDate(formatStringToDate(request.getEndDate()));
        prePayment.setStartDate(formatStringToDate(request.getStartDate()));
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

        return mapper.convertValue(savedPrePayment, PrePaymentDTO.class);
    }

    public List<PrePaymentDTO> getPrepaymentList(Long cid, String uid, String searchKey, Date toDate) {
        List<PrePayment> prePayments = prePaymentRepo.searchPrepayment(cid, searchKey, toDate);
        List<PrePaymentDTO> prepayments = new ArrayList<>();
        for (PrePayment prePayment : prePayments) {
            PrePaymentDTO prePaymentDTO = mapper.convertValue(prePayment, PrePaymentDTO.class);
            //so tien phan bo theo ky
            BigDecimal allocationPerPeriod = prePayment.getPrepaymentSum().divide(BigDecimal.valueOf(prePayment.getNumPeriodAllo()), 0, RoundingMode.UP);
            prePaymentDTO.setAllocationPerPeriod(allocationPerPeriod);

            //so tien da phan bo
            List<PrePaymentHis> prePaymentHis = prePaymentHisRepo.findByPrePaymentId(prePayment.getId());
            BigDecimal allocatedAmt = BigDecimal.ZERO;
            allocatedAmt = prePaymentHis.stream().map(PrePaymentHis::getAllowcationAmt).reduce(allocatedAmt, BigDecimal::add);
            prePaymentDTO.setAllocationAmt(allocatedAmt);

            //so tien con lai
            prePaymentDTO.setAllocationRemain(prePaymentDTO.getPrepaymentSum().subtract(allocatedAmt));

            prepayments.add(prePaymentDTO);
        }
        return prepayments;
    }

    public List<AllocationPrepaymentPeriodDTO> viewAllocationPeriod(Long cid, String uid, AllocatePeriodRequest request) {
        Calendar calendar = constructDate(request.getYear(), request.getMonth());
        Date date = calendar.getTime();
        List<AllocationPrepaymentPeriodDTO> allocationPeriodDTOs = prePaymentRepo.findByDateBetweenStartAndEndDate(cid, date);
        for (AllocationPrepaymentPeriodDTO allocationPeriodDTO : allocationPeriodDTOs) {
            List<PrePaymentSettingDTO> prePaymentSettingDTOList = prePaymentSettingRepo.findByPrePaymentId(allocationPeriodDTO.getPrePaymentId());
            allocationPeriodDTO.setPrePaymentSettingDTOList(prePaymentSettingDTOList);

            BigDecimal allocationPerPeriod = BigDecimal.ZERO;
            if (allocationPeriodDTO.getPrepaymentMethod() == 1) {
                //tron thang
                allocationPerPeriod = allocationPeriodDTO.getPrepaymentSum().divide(BigDecimal.valueOf(allocationPeriodDTO.getNumPeriodAllo()), 0, RoundingMode.UP);
            } else if (allocationPeriodDTO.getPrepaymentMethod() == 2) {
                //tron ngay
                int maximumDays = calendar.getActualMaximum(Calendar.DAY_OF_MONTH);
                int allocationDays = calendar.getActualMaximum(Calendar.DAY_OF_MONTH);
                allocationPerPeriod = allocationPeriodDTO.getPrepaymentSum().divide(BigDecimal.valueOf(allocationPeriodDTO.getNumPeriodAllo()), 0, RoundingMode.UP);
                if (allocationPeriodDTO.getStartDate().getMonth() == date.getMonth() && allocationPeriodDTO.getStartDate().getYear() == date.getYear()) {
                    Date prepaymentDate = allocationPeriodDTO.getStartDate();
                    calendar.setTime(prepaymentDate);
                    int currentDay = calendar.get(Calendar.DAY_OF_MONTH);
                    allocationDays = maximumDays - currentDay;
                } else if (allocationPeriodDTO.getEndDate().getMonth() == date.getMonth() && allocationPeriodDTO.getEndDate().getYear() == date.getYear()) {
                    Date prepaymentDate = allocationPeriodDTO.getEndDate();
                    calendar.setTime(prepaymentDate);
                    int currentDay = calendar.get(Calendar.DAY_OF_MONTH);
                    allocationDays = currentDay;
                }
                allocationPerPeriod = allocationPerPeriod.divide(BigDecimal.valueOf(maximumDays), 0, RoundingMode.UP)
                        .multiply(BigDecimal.valueOf(allocationDays));
            }
            int prepaymentSettingSize = allocationPeriodDTO.getPrePaymentSettingDTOList().size();
            BigDecimal totalAllocated = BigDecimal.ZERO;
            for (int i = 0; i < prepaymentSettingSize; i++) {
                PrePaymentSettingDTO prePaymentSettingDTO = allocationPeriodDTO.getPrePaymentSettingDTOList().get(i);
                BigDecimal allocationPerPrepaymentSetting;
                if (i != (allocationPeriodDTO.getPrePaymentSettingDTOList().size() - 1)){
                    prePaymentSettingDTO.setAllocationPerPrepaymentSetting(allocationPerPeriod.subtract(totalAllocated));
                } else {
                    if (prePaymentSettingDTO.getRateReceived() != null && !Objects.equals(prePaymentSettingDTO.getRateReceived(), BigDecimal.ZERO)) {
                        allocationPerPrepaymentSetting = allocationPerPeriod.divide(BigDecimal.valueOf(100), 0, RoundingMode.UP)
                                .multiply(prePaymentSettingDTO.getRateReceived());
                    } else {
                        allocationPerPrepaymentSetting = prePaymentSettingDTO.getAmtReceived();
                    }
                    prePaymentSettingDTO.setAllocationPerPrepaymentSetting(allocationPerPrepaymentSetting);
                    totalAllocated = totalAllocated.add(allocationPerPrepaymentSetting);
                }
            }
        }
        return allocationPeriodDTOs;
    }

    private Calendar constructDate(int year, int month) {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(Calendar.YEAR, year);
        calendar.set(Calendar.MONTH, month - 1);

        return calendar;
    }

    public Date formatStringToDate(String dateString) {
        SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy/MM/dd");
        SimpleDateFormat outputFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

        try {
            Date date = inputFormat.parse(dateString);
            String formattedDate = outputFormat.format(date);

            return outputFormat.parse(formattedDate);
        } catch (ParseException e) {
            e.printStackTrace();
            return null;
        }
    }
}
