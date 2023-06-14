package com.xdp.erp.accounting.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.dto.PrePaymentDTO;
import com.xdp.erp.accounting.dto.PrePaymentSettingDTO;
import com.xdp.erp.accounting.dto.RecordPeriodicAllocationRequest;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.prePayment.AllocatePeriodRequest;
import com.xdp.erp.accounting.request.prePayment.CreatePrePaymentRequest;
import com.xdp.erp.accounting.request.prePayment.CreatePrePaymentSettingRequest;
import com.xdp.erp.md.share.dto.PeriodDTO;
import com.xdp.lib.exceptions.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
public class PrePaymentService {

    private final ObjectMapper mapper;

    private final PrePaymentRepo prePaymentRepo;

    private final PrePaymentSettingRepo prePaymentSettingRepo;

    private final PrePaymentReferenceRepo prePaymentReferenceRepo;

    private final PrePaymentHisRepo prePaymentHisRepo;

    private final PrePaymentAlloRepo prePaymentAlloRepo;

    private final ErpMdModuleService mdModuleService;

    public PrePaymentService(ObjectMapper mapper, PrePaymentRepo prePaymentRepo, PrePaymentSettingRepo prePaymentSettingRepo,
                             PrePaymentReferenceRepo prePaymentReferenceRepo, PrePaymentHisRepo prePaymentHisRepo,
                             PrePaymentAlloRepo prePaymentAlloRepo, ErpMdModuleService mdModuleService) {
        this.mapper = mapper;
        this.prePaymentRepo = prePaymentRepo;
        this.prePaymentSettingRepo = prePaymentSettingRepo;
        this.prePaymentReferenceRepo = prePaymentReferenceRepo;
        this.prePaymentHisRepo = prePaymentHisRepo;
        this.prePaymentAlloRepo = prePaymentAlloRepo;
        this.mdModuleService = mdModuleService;
    }

    @Transactional
    public PrePaymentDTO createPrepayment(Long cid, String uid, CreatePrePaymentRequest request) {
        validatePrepayment(request);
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
            prePaymentSetting.setAmtReceived(settingRequest.getAmtReceived());
            prePaymentSetting.setRateReceived(settingRequest.getRateReceived());
            prePaymentSetting.setDaysAllotted(settingRequest.getDaysAllotted());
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

    private void validatePrepayment(CreatePrePaymentRequest request) {
        BigDecimal amtPerSetting = BigDecimal.ZERO;
        amtPerSetting = request.getSettingsRequest().stream()
                .map(CreatePrePaymentSettingRequest::getAmtReceived).reduce(amtPerSetting, BigDecimal::add);
        if(request.getPrepaymentMethod() == 1) {
            BigDecimal amtPerPeriod = request.getPrepaymentSum().divide(BigDecimal.valueOf(request.getNumPeriods()), 0, RoundingMode.UP);
            if(amtPerSetting.compareTo(amtPerPeriod) > 0) {
                throw new BusinessException("Total amount per setting must be less than prepayment per period");
            }
        } else if (request.getPrepaymentMethod() == 2) {
            if(amtPerSetting.compareTo(request.getPrepaymentSum()) > 0) {
                throw new BusinessException("Total amount per setting must be less than sum prepayment");
            }
        }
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

    public List<PrePaymentSettingDTO> viewAllocationPeriod(Long cid, String uid, AllocatePeriodRequest request) {
        Calendar calendar = constructDate(request.getYear(), request.getMonth());
        Date date = calendar.getTime();
        PeriodDTO periodDTO = mdModuleService.getPeriodByDate(cid, uid, date);
        List<PrePaymentSettingDTO> prePaymentSettingDTOList = prePaymentSettingRepo.findByDateBetweenStartAndEndDate(cid, date, periodDTO.getId());
        Set<Long> prePaymentIds = prePaymentSettingDTOList.stream().map(PrePaymentSettingDTO::getPrePaymentId).collect(Collectors.toSet());
        List<PrePayment> prePayments = prePaymentRepo.findByIds(prePaymentIds);
        for (PrePaymentSettingDTO prePaymentSettingDTO : prePaymentSettingDTOList) {
            PrePayment prePayment = prePayments.stream().filter(p -> p.getId().equals(prePaymentSettingDTO.getPrePaymentId())).findFirst().orElse(null);
            if(prePayment != null) {
                if(prePayment.getPrepaymentMethod() == 2) {
                    BigDecimal allocationPerPeriod = calculateAllocationPerPeriod(prePayment, calendar, prePaymentSettingDTO);
                    prePaymentSettingDTO.setAmtReceived(allocationPerPeriod);
                }
            }
        }
        return prePaymentSettingDTOList;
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

    public void writeAllocationPeriod(Long cid, String uid, RecordPeriodicAllocationRequest request) {
        Calendar calendar = constructDate(request.getYear(), request.getMonth());
        Date date = calendar.getTime();
        PeriodDTO periodDTO = mdModuleService.getPeriodByDate(cid, uid, date);
        if (periodDTO == null) {
            throw new BusinessException("Period not found or not open yet");
        }
        List<PrePaymentSettingDTO> settingDTOS = request.getPrePaymentSettings();
        Set<Long> prePaymentIds = settingDTOS.stream().map(PrePaymentSettingDTO::getPrePaymentId).collect(Collectors.toSet());
        List<PrePayment> prePayments = prePaymentRepo.findByIds(prePaymentIds);
        validateWritePrepaymentRequest(prePayments, settingDTOS);
        for (PrePayment prePayment : prePayments) {
            BigDecimal amtSetting = BigDecimal.ZERO;
            amtSetting = settingDTOS.stream()
                    .filter(settingDTO -> settingDTO.getPrePaymentId().equals(prePayment.getId()))
                    .map(PrePaymentSettingDTO::getAmtReceived).reduce(amtSetting, BigDecimal::add);
            PrePaymentHis prePaymentHis = new PrePaymentHis();
            prePaymentHis.setPeriodId(periodDTO.getId());
            prePaymentHis.setPrepaymentId(prePayment.getId());
            prePaymentHis.setAllowcationInit(prePayment.getPrepaymentSum());
            prePaymentHis.setAllowcationAmt(amtSetting);
            prePaymentHis.setAllowcationRemain(prePayment.getPrepaymentSum().subtract(amtSetting));
            prePaymentHis.setCompanyId(cid);
            prePaymentHis.setUpdateBy(uid);

            prePaymentHisRepo.save(prePaymentHis);
        }
    }

    private void validateWritePrepaymentRequest(List<PrePayment> prePayments, List<PrePaymentSettingDTO> settingDTOS) {
        for (PrePayment prePayment : prePayments) {
            //so tien da phan bo
            List<PrePaymentHis> prePaymentHis = prePaymentHisRepo.findByPrePaymentId(prePayment.getId());
            BigDecimal allocatedAmt = BigDecimal.ZERO;
            allocatedAmt = prePaymentHis.stream().map(PrePaymentHis::getAllowcationAmt).reduce(allocatedAmt, BigDecimal::add);

            //so tien con lai
            BigDecimal allocatedRemain = prePayment.getPrepaymentSum().subtract(allocatedAmt);

            BigDecimal amtSetting = BigDecimal.ZERO;
            amtSetting = settingDTOS.stream()
                    .filter(settingDTO -> settingDTO.getPrePaymentId().equals(prePayment.getId()))
                    .map(PrePaymentSettingDTO::getAmtReceived).reduce(amtSetting, BigDecimal::add);
            if (amtSetting.compareTo(allocatedRemain) > 0) {
                throw new BusinessException("Total amount per setting must be less than prepayment sum remain");
            }
        }
    }

    private BigDecimal calculateAllocationPerPeriod(PrePayment prePayment, Calendar calendar, PrePaymentSettingDTO prePaymentSettingDTO) {
        int allocationDays = calendar.getActualMaximum(Calendar.DAY_OF_MONTH);
        Date date = calendar.getTime();
        BigDecimal allocationPerDay = prePaymentSettingDTO.getAmtReceived().divide(BigDecimal.valueOf(prePaymentSettingDTO.getDaysAllotted()), 0, RoundingMode.UP);
        if (prePayment.getStartDate().getMonth() == date.getMonth() && prePayment.getStartDate().getYear() == date.getYear()) {
            Date prepaymentDate = prePayment.getStartDate();
            calendar.setTime(prepaymentDate);
            int currentDay = calendar.get(Calendar.DAY_OF_MONTH);
            allocationDays = allocationDays - currentDay;
        } else if (prePayment.getEndDate().getMonth() == date.getMonth() && prePayment.getEndDate().getYear() == date.getYear()) {
            Date prepaymentDate = prePayment.getEndDate();
            calendar.setTime(prepaymentDate);
            int currentDay = calendar.get(Calendar.DAY_OF_MONTH);
            allocationDays = currentDay;
        }
        BigDecimal result = allocationPerDay.multiply(BigDecimal.valueOf(allocationDays));
        return result;
    }
}
