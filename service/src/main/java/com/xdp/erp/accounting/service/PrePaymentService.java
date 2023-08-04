package com.xdp.erp.accounting.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.dto.*;
import com.xdp.erp.accounting.dto.oldMd.GlTransDetailsDTO;
import com.xdp.erp.accounting.dto.oldMd.GlTransHeaderDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.oldMd.CreateGlTransHeader;
import com.xdp.erp.accounting.request.prePayment.*;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.md.share.dto.CoElementDTO;
import com.xdp.erp.md.share.dto.ExchangeRateDTO;
import com.xdp.erp.md.share.dto.ExtendPeriodDTO;
import com.xdp.erp.md.share.dto.PeriodDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
public class PrePaymentService {

    private final ObjectMapper mapper;

    private final PrePaymentRepo prePaymentRepo;

    private final PrePaymentSettingRepo prePaymentSettingRepo;

    private final PrePaymentReferenceRepo prePaymentReferenceRepo;

    private final PrePaymentHisRepo prePaymentHisRepo;

    private final PrePaymentAlloRepo prePaymentAlloRepo;

    private final ErpMdModuleService mdModuleService;

    private final GlTransHeaderService glTransHeaderService;

    private final CoElementService coElementService;

    public PrePaymentService(ObjectMapper mapper, PrePaymentRepo prePaymentRepo, PrePaymentSettingRepo prePaymentSettingRepo,
                             PrePaymentReferenceRepo prePaymentReferenceRepo, PrePaymentHisRepo prePaymentHisRepo,
                             PrePaymentAlloRepo prePaymentAlloRepo, ErpMdModuleService mdModuleService,
                             GlTransHeaderService glTransHeaderService, CoElementService coElementService) {
        this.mapper = mapper;
        this.prePaymentRepo = prePaymentRepo;
        this.prePaymentSettingRepo = prePaymentSettingRepo;
        this.prePaymentReferenceRepo = prePaymentReferenceRepo;
        this.prePaymentHisRepo = prePaymentHisRepo;
        this.prePaymentAlloRepo = prePaymentAlloRepo;
        this.mdModuleService = mdModuleService;
        this.glTransHeaderService = glTransHeaderService;
        this.coElementService = coElementService;
    }

    @Transactional
    public PrePaymentDTO createPrepayment(Long cid, String uid, PrePaymentRequest request) {
        if (prePaymentRepo.existsByCode(cid, request.getPrepaymentCode())){
            throw new BusinessException(errorMessage("Prepayment-code-already-exists"));
        };
        validatePrepayment(cid,request);
        //create prepayment
        PrePayment prePayment = new PrePayment();
        prePayment.setPrepaymentName(request.getPrepaymentName());
        prePayment.setPrepaymentCode(request.getPrepaymentCode());
        prePayment.setPrepaymentType(request.getPrepaymentType());
        prePayment.setCoaId(request.getCoaId());
        prePayment.setSobId(request.getSobId());
        prePayment.setStartDate(request.getStartDate());
        prePayment.setEndDate(request.getEndDate());
        prePayment.setPrepaymentMethod(request.getPrepaymentMethod());
        prePayment.setExchangeRateId(request.getExchangeRateId());
        prePayment.setPrepaymentAcct(request.getPrepaymentAcct());
        prePayment.setPrepaymentSum(request.getPrepaymentSum());
        prePayment.setAllowStatus(ConstantsAccounting.ALLOW_STATUS.OPEN.v());
        prePayment.setNumPeriodAllo(request.getNumPeriods());
        prePayment.setNumDayAllo(request.getNumDays());
        prePayment.setCompanyId(cid);
        prePayment.setCreateBy(uid);
        prePayment.setUpdateBy(uid);
        PrePayment savedPrePayment = prePaymentRepo.save(prePayment);

        //create prepayment setting
        for (PrePaymentSettingRequest settingRequest : request.getSettingsRequest()) {
            PrePaymentSetting prePaymentSetting = new PrePaymentSetting();
            prePaymentSetting.setPrepaymentId(savedPrePayment.getId());
            prePaymentSetting.setAmtReceived(settingRequest.getAmtReceived());
            prePaymentSetting.setRateReceived(settingRequest.getRateReceived());
            prePaymentSetting.setDaysAllotted(settingRequest.getDaysAllotted());
            prePaymentSetting.setAcctReceived(settingRequest.getAcctReceived());

            prePaymentSetting.setCompanyId(cid);
            prePaymentSetting.setCreateBy(uid);
            prePaymentSetting.setUpdateBy(uid);
            PrePaymentSetting savedSetting = prePaymentSettingRepo.save(prePaymentSetting);

            if (settingRequest.getAllocationRequest() != null) {
                PrePaymentAllo prePaymentAllo = mapper.convertValue(settingRequest.getAllocationRequest(), PrePaymentAllo.class);
                if (prePaymentAllo != null) {
                    prePaymentAllo.setPrepaymentSettingId(savedSetting.getId());
                    prePaymentAllo.setCreateBy(uid);
                    prePaymentAllo.setUpdateBy(uid);
                    prePaymentAllo.setCompanyId(cid);
                    prePaymentAlloRepo.save(prePaymentAllo);
                }
            }
        }

        //create prepayment reference
        if (request.getReferenceRequest() != null) {
            PrePaymentReference prePaymentReference = new PrePaymentReference();
            prePaymentReference.setReferenceId(request.getReferenceRequest().getReferenceId());
            prePaymentReference.setPrepaymentId(savedPrePayment.getId());
            prePaymentReference.setDescription(request.getReferenceRequest().getDescription());
            prePaymentReference.setCompanyId(cid);
            prePaymentReference.setCreateBy(uid);
            prePaymentReference.setUpdateBy(uid);
            prePaymentReferenceRepo.save(prePaymentReference);
        }
        return mapper.convertValue(savedPrePayment, PrePaymentDTO.class);
    }

    private void validatePrepayment(Long cid, PrePaymentRequest request) {

        if (request.getReferenceRequest() != null) {
            Long referenceId = request.getReferenceRequest().getReferenceId();
            PrePayment prePayment = prePaymentRepo.getByReferenceId(cid, referenceId);
            if (Objects.nonNull(prePayment)) {
                throw new BusinessException(errorMessage("Reference-id-already-exists",
                                prePayment.getPrepaymentCode()));
            }
        }
        BigDecimal amtPerSetting = BigDecimal.ZERO;
        amtPerSetting = request.getSettingsRequest().stream()
                .map(PrePaymentSettingRequest::getAmtReceived).reduce(amtPerSetting, BigDecimal::add);
        if(request.getPrepaymentMethod() == ConstantsAccounting.PREPAYMENT_METHOD.FULL_MONTH.v()) {
            BigDecimal amtPerPeriod = request.getPrepaymentSum().divide(BigDecimal.valueOf(request.getNumPeriods()), 0, RoundingMode.UP);
            if(amtPerSetting.compareTo(amtPerPeriod) > 0) {
                throw new BusinessException(errorMessage("Total-amount-per-setting-must-be-less-than-prepayment-per-period"));
            }
        } else if (request.getPrepaymentMethod() == ConstantsAccounting.PREPAYMENT_METHOD.START_DATE.v()){
            if(amtPerSetting.compareTo(request.getPrepaymentSum()) > 0) {
                throw new BusinessException(errorMessage("Total-amount-per-setting-must-be-less-than-sum-prepayment"));
            }
        }
    }

    public Page<PrePaymentDTO> getPrepaymentList(Long cid, String uid, String searchKey, Date toDate, Pageable pageable) {
        Page<PrePayment> prePayments = prePaymentRepo.searchPrepayment(cid, searchKey, toDate, pageable);
        List<PrePaymentDTO> prepaymentDTOs = new ArrayList<>();
        for (PrePayment prePayment : prePayments) {
            PrePaymentDTO prePaymentDTO = mapper.convertValue(prePayment, PrePaymentDTO.class);
            //so tien phan bo theo ky
            if (Objects.equals(prePayment.getPrepaymentMethod(), ConstantsAccounting.PREPAYMENT_METHOD.FULL_MONTH.v())) {
                BigDecimal allocationPerPeriod = prePayment.getPrepaymentSum().divide(BigDecimal.valueOf(prePayment.getNumPeriodAllo()), 0, RoundingMode.UP);
                prePaymentDTO.setAllocationPerPeriod(allocationPerPeriod);
            } else if (Objects.equals(prePayment.getPrepaymentMethod(), ConstantsAccounting.PREPAYMENT_METHOD.START_DATE.v())) {
                BigDecimal allocationPerDay = prePayment.getPrepaymentSum().divide(BigDecimal.valueOf(prePayment.getNumDayAllo()), 0, RoundingMode.UP);
                prePaymentDTO.setAllocationPerDay(allocationPerDay);
            }

            //so tien da phan bo
            List<PrePaymentHis> prePaymentHis = prePaymentHisRepo.findByPrePaymentId(prePayment.getId());
            BigDecimal allocatedAmt = BigDecimal.ZERO;
            allocatedAmt = prePaymentHis.stream().map(PrePaymentHis::getAllowcationAmt).reduce(allocatedAmt, BigDecimal::add);
            prePaymentDTO.setAllocationAmt(allocatedAmt);

            //so tien con lai
            prePaymentDTO.setAllocationRemain(prePaymentDTO.getPrepaymentSum().subtract(allocatedAmt));

            boolean isAllocated = prePaymentHisRepo.existByPrepaymentId(prePayment.getId());
            prePaymentDTO.setAllocated(isAllocated);
            prepaymentDTOs.add(prePaymentDTO);
        }
        return new PageImpl<>(prepaymentDTOs, pageable, prePayments.getTotalElements());
    }

    public List<PrePaymentSettingDTO> viewAllocationPeriod(Long cid, String uid, AllocatePeriodRequest request) {
        List<ExtendPeriodDTO> periodDTOS = mdModuleService.getPeriodByFiscalYearId(cid, uid, request.getFiscalYearId());
        PeriodDTO periodDTO = periodDTOS.stream().filter(p -> p.getId().equals(request.getPeriodId())).findFirst().orElse(null);
        if (periodDTO == null) {
            throw new BusinessException(errorMessage("Period not found or not open yet"));
        }
        Date startDate = periodDTO.getStartDate();
        Calendar calendar = constructDate(startDate);
        Date date = calendar.getTime();
        List<PrePaymentSettingDTO> prePaymentSettingDTOList = prePaymentSettingRepo
                .findByDateBetweenStartAndEndDate(cid, date, periodDTO.getId(), request.getPrepaymentId());
        Set<Long> prePaymentIds = prePaymentSettingDTOList.stream().map(PrePaymentSettingDTO::getPrePaymentId).collect(Collectors.toSet());
        List<PrePayment> prePayments = prePaymentRepo.findByIds(cid, prePaymentIds);
        for (PrePaymentSettingDTO prePaymentSettingDTO : prePaymentSettingDTOList) {
            PrePayment prePayment = prePayments.stream().filter(p -> p.getId().equals(prePaymentSettingDTO.getPrePaymentId())).findFirst().orElse(null);
            if(prePayment != null) {
                if(Objects.equals(prePayment.getPrepaymentMethod(), ConstantsAccounting.PREPAYMENT_METHOD.START_DATE.v())) {
                    BigDecimal allocationPerPeriod = calculateAllocationPerPeriod(prePayment, calendar, prePaymentSettingDTO);
                    prePaymentSettingDTO.setAmtReceived(allocationPerPeriod);
                }
            }
            PrePaymentAllo prePaymentAllo = prePaymentAlloRepo.findByPrepaymentSettingId(prePaymentSettingDTO.getPrePaymentSettingId());

            prePaymentSettingDTO.setPrePaymentAllo(mapper.convertValue(prePaymentAllo, PrePaymentAlloDTO.class));

            calendar.set(Calendar.DAY_OF_MONTH, calendar.getActualMaximum(Calendar.DAY_OF_MONTH));
            Date lastDayOfMonth = calendar.getTime();
            prePaymentSettingDTO.setPostingDate(lastDayOfMonth);
        }
        return prePaymentSettingDTOList;
    }

    private Calendar constructDate(Date date) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(date);
        return calendar;
    }
    @Transactional
    public void writeAllocationPeriod(Long cid, String uid, RecordPeriodicAllocationRequest request) {
        List<ExtendPeriodDTO> periodDTOS = mdModuleService.getPeriodByFiscalYearId(cid, uid, request.getFiscalYearId());
        PeriodDTO periodDTO = periodDTOS.stream().filter(p -> p.getId().equals(request.getPeriodId())).findFirst().orElse(null);
        if (periodDTO == null) {
            throw new BusinessException(errorMessage("Period-not-found-or-not-open-yet"));
        }
        List<PrePaymentSettingDTO> settingDTOS = request.getPrePaymentSettings();
        Set<Long> prePaymentIds = settingDTOS.stream().map(PrePaymentSettingDTO::getPrePaymentId).collect(Collectors.toSet());
        List<PrePayment> prePayments = prePaymentRepo.findByIds(cid, prePaymentIds);
        prePayments = validateWritePrepaymentRequest(prePayments, settingDTOS);
        ExchangeRateDTO exchangeRateDTO = mdModuleService.getBaseExchangeRate(cid, uid);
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
            prePaymentHis.setUpdateBy(uid);
            prePaymentHis.setCreateBy(uid);

            List<PrePaymentHis> prePaymentsHis = prePaymentHisRepo.findByPrePaymentId(prePayment.getId());
            BigDecimal allocatedAmt = BigDecimal.ZERO;
            allocatedAmt = prePaymentsHis.stream().map(PrePaymentHis::getAllowcationAmt).reduce(allocatedAmt, BigDecimal::add);

            prePaymentHis.setAllowcationRemain(prePayment.getPrepaymentSum().subtract(allocatedAmt).subtract(amtSetting));
            prePaymentHis.setCompanyId(cid);

            prePaymentHisRepo.save(prePaymentHis);

            GlTransHeaderDTO transHeaderDTO = createGlTransHeader(cid, uid, request, prePayment, amtSetting, settingDTOS, periodDTO, exchangeRateDTO);
        }
    }

    private GlTransHeaderDTO createGlTransHeader(Long cid, String uid, RecordPeriodicAllocationRequest request,
                                                 PrePayment prePayment, BigDecimal amtSetting,
                                                 List<PrePaymentSettingDTO> settingDTOS, PeriodDTO periodDTO, ExchangeRateDTO exchangeRateDTO) {
        CreateGlTransHeader createGlTransHeader = new CreateGlTransHeader();
        createGlTransHeader.setTransactionTypeId(request.getTransactionTypeId());
        createGlTransHeader.setDocumentTypeId(request.getDocumentTypeId());
        createGlTransHeader.setExchangeRateId(exchangeRateDTO.getId());
        createGlTransHeader.setDescription(prePayment.getPrepaymentName());
        createGlTransHeader.setReferenceDocument(prePayment.getPrepaymentCode());
        createGlTransHeader.setModuleId(Constants.MODULE_ID.GL.v());
        createGlTransHeader.setExchangeRate(exchangeRateDTO.getExchangeRate());

        PrePaymentSettingDTO settingDTO = settingDTOS
                .stream().filter(ps -> ps.getPrePaymentId().equals(prePayment.getId())).findFirst().orElse(null);
        createGlTransHeader.setDocDate(settingDTO.getPostingDate()); //
        createGlTransHeader.setPostingDate(settingDTO.getPostingDate());
        createGlTransHeader.setPeriodId(periodDTO.getId());
        createGlTransHeader.setSobId(prePayment.getSobId());
        createGlTransHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
        createGlTransHeader.setInvoiceFormatId(request.getInvoiceFormatId());
        createGlTransHeader.setFuncType(Constants.FUNC_TYPE.allocation_of_prepayment.v());
        createGlTransHeader.setFuncId(prePayment.getId());
        createGlTransHeader.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());

        List<GlTransDetailsDTO> transDetailsDTOS = new ArrayList<>();
        GlTransDetailsDTO glTransDetailsDTO = new GlTransDetailsDTO();
        glTransDetailsDTO.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
        glTransDetailsDTO.setAccountId(prePayment.getPrepaymentAcct());
        glTransDetailsDTO.setLocalAmount(amtSetting);
        glTransDetailsDTO.setTransactionAmount(amtSetting);
        transDetailsDTOS.add(glTransDetailsDTO);

        List<PrePaymentSettingDTO> prePaymentSettingDTOs = settingDTOS.stream()
                .filter(st -> st.getPrePaymentId().equals(prePayment.getId())).collect(Collectors.toList());
        for(PrePaymentSettingDTO prePaymentSettingDTO : prePaymentSettingDTOs) {
            glTransDetailsDTO = new GlTransDetailsDTO();
            glTransDetailsDTO.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
            glTransDetailsDTO.setAccountId(prePaymentSettingDTO.getAcctReceived());
            glTransDetailsDTO.setLocalAmount(prePaymentSettingDTO.getAmtReceived());
            glTransDetailsDTO.setTransactionAmount(prePaymentSettingDTO.getAmtReceived());
            glTransDetailsDTO.setDescription(prePayment.getPrepaymentName());
            PrePaymentAlloDTO prePaymentAllo = prePaymentSettingDTO.getPrePaymentAllo();
            if (prePaymentAllo != null) {
                glTransDetailsDTO.setSegment01(prePaymentAllo.getSegment1ObjectId());
                glTransDetailsDTO.setSegment02(prePaymentAllo.getSegment2ObjectId());
                glTransDetailsDTO.setSegment03(prePaymentAllo.getSegment3ObjectId());
                glTransDetailsDTO.setSegment04(prePaymentAllo.getSegment4ObjectId());
                glTransDetailsDTO.setSegment05(prePaymentAllo.getSegment5ObjectId());
                glTransDetailsDTO.setSegment06(prePaymentAllo.getSegment6ObjectId());
                glTransDetailsDTO.setSegment07(prePaymentAllo.getSegment7ObjectId());
                glTransDetailsDTO.setSegment08(prePaymentAllo.getSegment8ObjectId());
                glTransDetailsDTO.setSegment09(prePaymentAllo.getSegment9ObjectId());
                glTransDetailsDTO.setSegment10(prePaymentAllo.getSegment10ObjectId());
            }
            transDetailsDTOS.add(glTransDetailsDTO);

            createCoElement(cid, uid, prePaymentSettingDTO);
        }
        createGlTransHeader.setItems(transDetailsDTOS);
        GlTransHeaderDTO transHeaderDTO = glTransHeaderService.createGeneralLedger(cid, uid, createGlTransHeader);

        return transHeaderDTO;
    }

    private void createCoElement(Long cid, String uid, PrePaymentSettingDTO prePaymentSettingDTO) {
        if (prePaymentSettingDTO.getPrePaymentAllo() != null) {
            CoElementDTO coElementDTO = new CoElementDTO();
            coElementDTO.setAccountId(prePaymentSettingDTO.getAcctReceived());
            coElementDTO.setLocalAmount(prePaymentSettingDTO.getAmtReceived());
            coElementDTO.setOriginalAmount(prePaymentSettingDTO.getAmtReceived());
            coElementDTO.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
            PrePaymentAlloDTO prePaymentAllo = prePaymentSettingDTO.getPrePaymentAllo();
            coElementDTO.setSegment01(prePaymentAllo.getSegment1ObjectId());
            coElementDTO.setSegment02(prePaymentAllo.getSegment2ObjectId());
            coElementDTO.setSegment03(prePaymentAllo.getSegment3ObjectId());
            coElementDTO.setSegment04(prePaymentAllo.getSegment4ObjectId());
            coElementDTO.setSegment05(prePaymentAllo.getSegment5ObjectId());
            coElementDTO.setSegment06(prePaymentAllo.getSegment6ObjectId());
            coElementDTO.setSegment07(prePaymentAllo.getSegment7ObjectId());
            coElementDTO.setSegment08(prePaymentAllo.getSegment8ObjectId());
            coElementDTO.setSegment09(prePaymentAllo.getSegment9ObjectId());
            coElementDTO.setSegment10(prePaymentAllo.getSegment10ObjectId());

            coElementService.create(cid, uid, coElementDTO);
        }
    }
    private List<PrePayment> validateWritePrepaymentRequest(List<PrePayment> prePayments, List<PrePaymentSettingDTO> settingDTOS) {
        List<PrePayment> prePaymentsValid = new ArrayList<>();
        //validate so tien phan bo
        for (PrePayment prePayment : prePayments) {
            //so tien da phan bo
            List<PrePaymentHis> prePaymentHis = prePaymentHisRepo.findByPrePaymentId(prePayment.getId());
            BigDecimal allocatedAmt = BigDecimal.ZERO;
            allocatedAmt = prePaymentHis.stream().map(PrePaymentHis::getAllowcationAmt).reduce(allocatedAmt, BigDecimal::add);
            //so tien con lai
            BigDecimal allocatedRemain = prePayment.getPrepaymentSum().subtract(allocatedAmt);
            if (allocatedRemain.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal amtSetting = BigDecimal.ZERO;
                amtSetting = settingDTOS.stream()
                        .filter(settingDTO -> settingDTO.getPrePaymentId().equals(prePayment.getId()))
                        .map(PrePaymentSettingDTO::getAmtReceived).reduce(amtSetting, BigDecimal::add);
                if (amtSetting.compareTo(allocatedRemain) > 0) {
                    throw new BusinessException(errorMessage("Total-amount-per-setting-must-be-less-than-remaining-prepayment-sum"));
                }
                prePaymentsValid.add(prePayment);
            }
        }
        return prePaymentsValid;
    }

    private BigDecimal calculateAllocationPerPeriod(PrePayment prePayment, Calendar calendar, PrePaymentSettingDTO prePaymentSettingDTO) {
        int allocationDays = calendar.getActualMaximum(Calendar.DAY_OF_MONTH);
        Date date = calendar.getTime();
        BigDecimal allocationPerDay = prePaymentSettingDTO.getAmtReceived().divide(BigDecimal.valueOf(prePaymentSettingDTO.getDaysAllotted()), 0, RoundingMode.HALF_UP);
        if (prePayment.getStartDate().getMonth() == date.getMonth() && prePayment.getStartDate().getYear() == date.getYear()) {
            Date prepaymentDate = prePayment.getStartDate();
            calendar.setTime(prepaymentDate);
            int currentDay = calendar.get(Calendar.DAY_OF_MONTH);
            allocationDays = (allocationDays - currentDay) + 1;
        } else if (prePayment.getEndDate().getMonth() == date.getMonth() && prePayment.getEndDate().getYear() == date.getYear()) {
            Date prepaymentDate = prePayment.getEndDate();
            calendar.setTime(prepaymentDate);
            allocationDays = calendar.get(Calendar.DAY_OF_MONTH);
        }
        BigDecimal result = allocationPerDay.multiply(BigDecimal.valueOf(allocationDays));
        return result;
    }

    @Transactional
    public void deletePrepayment(Long cid, String uid, Long prepaymentId) {
        PrePayment prePayment = prePaymentRepo.findByIdAndStatus(cid,prepaymentId).orElseThrow(() -> new BusinessException("Prepayment not found"));
        if (prePaymentHisRepo.existByPrepaymentId(prepaymentId)) {
            throw new BusinessException(errorMessage("Cannot-delete-because-prepayment-has-been-allocated"));
        };
        prePayment.setStatus(Constants.ENTITY_INACTIVE);
        prePaymentRepo.save(prePayment);
        List<PrePaymentSetting> prePaymentSettings = prePaymentSettingRepo.findAllByPrePaymentId(prepaymentId);
        for(PrePaymentSetting prePaymentSetting : prePaymentSettings) {
            prePaymentSetting.setStatus(Constants.ENTITY_INACTIVE);
            prePaymentSettingRepo.save(prePaymentSetting);
        }
    }

    public void changeAllowStatus(Long cid, String uid, Long prepaymentId, Integer allowStatus) {
        PrePayment prePayment = prePaymentRepo.findByIdAndStatus(cid,prepaymentId).orElseThrow(() -> new BusinessException("Prepayment not found"));
        prePayment.setAllowStatus(allowStatus);
        prePaymentRepo.save(prePayment);
    }

    @Transactional
    public PrePaymentDTO updatePrepayment(Long cid, String uid, PrePaymentRequest request) {
        PrePayment prePayment = prePaymentRepo.findByIdAndStatus(cid, request.getId())
                .orElseThrow(() -> new BusinessException("Prepayment not found"));
        if (prePaymentHisRepo.existByPrepaymentId(request.getId())) {
            prePayment.setPrepaymentName(request.getPrepaymentName());
        } else {
            validatePrepayment(cid, request);
            if (!request.getPrepaymentCode().equals(prePayment.getPrepaymentCode())) {
                if(prePaymentRepo.existsByCode(cid, request.getPrepaymentCode())) {
                    throw new BusinessException(errorMessage("Prepayment-code-already-exists"));
                }
            }
            prePayment.setPrepaymentName(request.getPrepaymentName());
            prePayment.setPrepaymentCode(request.getPrepaymentCode());
            prePayment.setPrepaymentType(request.getPrepaymentType());
            prePayment.setCoaId(request.getCoaId());
            prePayment.setSobId(request.getSobId());
            prePayment.setStartDate(request.getStartDate());
            prePayment.setEndDate(request.getEndDate());
            prePayment.setPrepaymentMethod(request.getPrepaymentMethod());
            prePayment.setExchangeRateId(request.getExchangeRateId());
            prePayment.setPrepaymentAcct(request.getPrepaymentAcct());
            prePayment.setPrepaymentSum(request.getPrepaymentSum());
            prePayment.setAllowStatus(ConstantsAccounting.ALLOW_STATUS.OPEN.v());
            prePayment.setNumPeriodAllo(request.getNumPeriods());
            prePayment.setNumDayAllo(request.getNumDays());
            prePayment.setUpdateBy(uid);
            PrePayment savedPrePayment = prePaymentRepo.save(prePayment);
            List<Long> oldSettingIds = prePaymentSettingRepo.findAllByPrePaymentId(request.getId()).stream()
                    .map(PrePaymentSetting::getId).collect(Collectors.toList());
            if (request.getSettingsRequest() != null) {
                for (PrePaymentSettingRequest settingRequest : request.getSettingsRequest()) {
                    PrePaymentSetting prePaymentSetting;
                    if (settingRequest.getId() == null) {
                        prePaymentSetting = new PrePaymentSetting();
                        prePaymentSetting.setCreateBy(uid);
                        prePaymentSetting.setUpdateBy(uid);
                        prePaymentSetting.setCompanyId(cid);
                    } else {
                        prePaymentSetting = prePaymentSettingRepo.findByIdAndCid(settingRequest.getId(), cid)
                                .orElseThrow(() -> new BusinessException("Prepayment setting not found"));
                        oldSettingIds.remove(prePaymentSetting.getId());
                    }
                    prePaymentSetting.setPrepaymentId(savedPrePayment.getId());
                    prePaymentSetting.setAmtReceived(settingRequest.getAmtReceived());
                    prePaymentSetting.setRateReceived(settingRequest.getRateReceived());
                    prePaymentSetting.setDaysAllotted(settingRequest.getDaysAllotted());
                    prePaymentSetting.setAcctReceived(settingRequest.getAcctReceived());
                    prePaymentSetting.setUpdateBy(uid);
                    PrePaymentSetting savedSetting = prePaymentSettingRepo.save(prePaymentSetting);
                    PrePaymentAlloRequest alloRequest = settingRequest.getAllocationRequest();
                    PrePaymentAllo prePaymentAllo;
                    if (alloRequest != null) {
                        prePaymentAllo = mapper.convertValue(settingRequest.getAllocationRequest(), PrePaymentAllo.class);
                        if (alloRequest.getId() == null) {
                            PrePaymentAllo existedAllo = prePaymentAlloRepo.findByPrepaymentSettingId(savedSetting.getId());
                            if(existedAllo != null) {
                                existedAllo.setStatus(Constants.ENTITY_INACTIVE);
                                existedAllo.setUpdateBy(uid);
                                prePaymentAlloRepo.save(existedAllo);
                            }
                            prePaymentAllo.setPrepaymentSettingId(savedSetting.getId());
                            prePaymentAllo.setCreateBy(uid);
                            prePaymentAllo.setUpdateBy(uid);
                            prePaymentAllo.setCompanyId(cid);
                        } else {
                            prePaymentAllo = prePaymentAlloRepo.findByIdAndCid(alloRequest.getId(), cid)
                                    .orElseThrow(() -> new BusinessException("Prepayment allocation not found"));
                            prePaymentAllo.setPrepaymentSettingId(savedSetting.getId());
                            prePaymentAllo.setUpdateBy(uid);
                        }
                        prePaymentAlloRepo.save(prePaymentAllo);

                    } else {
                        prePaymentAlloRepo.updateStatusBySettingIds(Collections.singletonList(savedSetting.getId()), Constants.ENTITY_INACTIVE);
                    }
                }
            }
            prePaymentSettingRepo.updateStatusByIds(oldSettingIds, Constants.ENTITY_INACTIVE);
            prePaymentAlloRepo.updateStatusBySettingIds(oldSettingIds, Constants.ENTITY_INACTIVE);

            if(request.getReferenceRequest() != null) {
                Long referenceId = request.getReferenceRequest().getId();
                PrePaymentReference prePaymentReference;
                if (referenceId != null) {
                    prePaymentReference = prePaymentReferenceRepo.findByCidAndId(cid, request.getReferenceRequest().getId())
                            .orElseThrow(() -> new BusinessException("Prepayment reference not found"));
                    prePaymentReference.setUpdateBy(uid);
                    prePaymentReference.setReferenceId(request.getReferenceRequest().getReferenceId());
                    prePaymentReference.setDescription(request.getReferenceRequest().getDescription());
                    prePaymentReferenceRepo.save(prePaymentReference);

                } else {
                    PrePaymentReference existedReference = prePaymentReferenceRepo.findByCidAndPrepaymentId(cid,savedPrePayment.getId()).orElse(null);

                    prePaymentReference = mapper.convertValue(request.getReferenceRequest(), PrePaymentReference.class);
                    prePaymentReference.setCreateBy(uid);
                    prePaymentReference.setUpdateBy(uid);
                    prePaymentReference.setReferenceId(request.getReferenceRequest().getReferenceId());
                    prePaymentReference.setPrepaymentId(prePayment.getId());
                    prePaymentReference.setDescription(request.getReferenceRequest().getDescription());
                    prePaymentReference.setCompanyId(cid);

                    prePaymentReferenceRepo.save(prePaymentReference);
                    if (existedReference != null) {
                        existedReference.setStatus(Constants.ENTITY_INACTIVE);
                        existedReference.setUpdateBy(uid);
                        prePaymentReferenceRepo.save(existedReference);
                    }
                }
            } else {
                prePaymentReferenceRepo.deleteByPrepaymentId(prePayment.getId(), Constants.ENTITY_INACTIVE);
            }
        }

        return null;

    }

    public PrepaymentDetailDTO getDetail(Long cid, String uid, Long prepaymentId) {
        PrepaymentDetailDTO prepaymentDetailDTO;
        PrePayment prePayment = prePaymentRepo.findByIdAndStatus(cid, prepaymentId)
                .orElseThrow(() -> new BusinessException("Prepayment not found"));
        prepaymentDetailDTO = mapper.convertValue(prePayment, PrepaymentDetailDTO.class);
        prepaymentDetailDTO.setAllocated(prePaymentHisRepo.existByPrepaymentId(prepaymentId));

        List<PrePaymentSettingDetailDTO> prePaymentSettingDTOs = prePaymentSettingRepo.findAllByPrePaymentId(prepaymentId).stream()
                .map(prePaymentSetting -> mapper.convertValue(prePaymentSetting, PrePaymentSettingDetailDTO.class))
                .collect(Collectors.toList());
        for (PrePaymentSettingDetailDTO prePaymentSettingDTO : prePaymentSettingDTOs) {
            PrePaymentAllo prePaymentAllo = prePaymentAlloRepo.findByPrepaymentSettingId(prePaymentSettingDTO.getId());
            if (prePaymentAllo != null) {
                prePaymentSettingDTO.setPrePaymentAlloDTO(mapper.convertValue(prePaymentAllo, PrePaymentAlloDTO.class));
            }
        }
        prepaymentDetailDTO.setSettingDTOS(prePaymentSettingDTOs);
        Optional<PrePaymentReference> prePaymentReference = prePaymentReferenceRepo.findByCidAndPrepaymentId(cid, prepaymentId);
        prePaymentReference.ifPresent(paymentReference -> prepaymentDetailDTO.setReferenceDTO(mapper.convertValue(paymentReference, PrePaymentReferenceDTO.class)));
        return prepaymentDetailDTO;
    }

}
