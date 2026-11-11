package com.xdp.erp.accounting.service;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import tools.jackson.databind.ObjectMapper;
import com.xdp.erp.accounting.dto.*;
import com.xdp.erp.accounting.dto.ManagementAccountingDTO;
import com.xdp.erp.accounting.repo.custom.RunningImportRepo;
import com.xdp.erp.accounting.request.PrePaymentImport;
import com.xdp.erp.accounting.request.importExel.ImportModelResponse;
import com.xdp.erp.accounting.share.dto.*;
import com.xdp.erp.accounting.share.dto.GlTransHeaderDTO;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.md.sdk.dto.erp.*;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.PrepaidExpenseAllocationReportRequest;
import com.xdp.erp.accounting.request.ViewAllocationPeriodDTO;
import com.xdp.erp.accounting.request.prePayment.*;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.accounting.utils.DateTimeUtils;


import com.xdp.md.sdk.dto.UnitDTO;import com.xdp.fm.sdk.utils.AppConstants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.lib.utils.MessageContext;
import com.xdp.lib.utils.SnowflakeId;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.jetbrains.annotations.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*; 
import java.time.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static com.xdp.erp.accounting.utils.ErrorUtil.errorMessage;


@Service
public class PrePaymentService {

    private final ObjectMapper mapper;

    private final PrePaymentRepo prePaymentRepo;

    private final PrePaymentSettingRepo prePaymentSettingRepo;

    private final PrePaymentHisRepo prePaymentHisRepo;

    private final PrePaymentAlloRepo prePaymentAlloRepo;

    private final ErpMdModuleService mdModuleService;

    private final GlTransHeaderService glTransHeaderService;

    private final CoElementService coElementService;

    private final PrepaymentSettingHisRepo prepaymentSettingHisRepo;

    private final CoElementDetailRepo coElementDetailRepo;

    private final RunningImportRepo runningImportRepo;

    private SupportService supportService;
    public PrePaymentService(ObjectMapper mapper, PrePaymentRepo prePaymentRepo, PrePaymentSettingRepo prePaymentSettingRepo,
                             PrePaymentHisRepo prePaymentHisRepo,
                             PrePaymentAlloRepo prePaymentAlloRepo, ErpMdModuleService mdModuleService,
                             GlTransHeaderService glTransHeaderService, CoElementService coElementService, PrepaymentSettingHisRepo prepaymentSettingHisRepo, CoElementDetailRepo coElementDetailRepo, RunningImportRepo runningImportRepo, SupportService supportService) {
        this.mapper = mapper;
        this.prePaymentRepo = prePaymentRepo;
        this.prePaymentSettingRepo = prePaymentSettingRepo;
        this.prePaymentHisRepo = prePaymentHisRepo;
        this.prePaymentAlloRepo = prePaymentAlloRepo;
        this.mdModuleService = mdModuleService;
        this.glTransHeaderService = glTransHeaderService;
        this.coElementService = coElementService;
        this.prepaymentSettingHisRepo = prepaymentSettingHisRepo;
        this.coElementDetailRepo = coElementDetailRepo;
        this.runningImportRepo = runningImportRepo;
        this.supportService = supportService;
    }

    public void sync(Long cid, String uid) {
        List<PrePayment> prePayments = prePaymentRepo.findByCompanyIdAndStatus(cid, Constants.STATUS_ACTIVE);
        List<CoElementDetail> coElementDetailsSave = new ArrayList<>();
        List<SegmentValueDTO> segmentValueDTOS = mdModuleService.getAllSegmentValue(cid, uid);
        for (PrePayment prePayment : prePayments) {
            List<Long> segments = Arrays.asList(
                    prePayment.getSegment1ObjectId(),
                    prePayment.getSegment2ObjectId(),
                    prePayment.getSegment3ObjectId(),
                    prePayment.getSegment4ObjectId(),
                    prePayment.getSegment5ObjectId(),
                    prePayment.getSegment6ObjectId(),
                    prePayment.getSegment7ObjectId(),
                    prePayment.getSegment8ObjectId(),
                    prePayment.getSegment9ObjectId(),
                    prePayment.getSegment10ObjectId()
            );
            for (int i = 0; i < segments.size(); i++) {
                CoElementDetail detail = new CoElementDetail();
                Long segmentValue = segments.get(i);
                detail.setCompanyId(cid);
                detail.setCreateBy(uid);
                detail.setCoElementId(prePayment.getId());
                detail.setSegmentValueId(segmentValue);
                detail.setSegmentId(i+1L);
                detail.setType("PRE_PAYMENT");
                coElementDetailsSave.add(detail);
            }
        }
        coElementDetailRepo.saveAll(coElementDetailsSave);
    }

    public void syncAloo(Long cid, String uid) {
        List<PrePaymentAllo> prePayments = prePaymentAlloRepo.findByCompanyIdAndStatus(cid, Constants.STATUS_ACTIVE);
        List<CoElementDetail> coElementDetailsSave = new ArrayList<>();
        List<SegmentValueDTO> segmentValueDTOS = mdModuleService.getAllSegmentValue(cid, uid);
        for (PrePaymentAllo prePayment : prePayments) {
            List<Long> segments = Arrays.asList(
                    prePayment.getSegment1ObjectId(),
                    prePayment.getSegment2ObjectId(),
                    prePayment.getSegment3ObjectId(),
                    prePayment.getSegment4ObjectId(),
                    prePayment.getSegment5ObjectId(),
                    prePayment.getSegment6ObjectId(),
                    prePayment.getSegment7ObjectId(),
                    prePayment.getSegment8ObjectId(),
                    prePayment.getSegment9ObjectId(),
                    prePayment.getSegment10ObjectId()
            );
            for (int i = 0; i < segments.size(); i++) {
                Long segmentValue = segments.get(i);
                CoElementDetail detail = new CoElementDetail();
                detail.setCompanyId(cid);
                detail.setCreateBy(uid);
                detail.setCoElementId(prePayment.getPrepaymentSettingId());
                detail.setSegmentValueId(segmentValue);
                detail.setSegmentId(i+1L);
                detail.setType("PRE_PAYMENT_ALLO");
                coElementDetailsSave.add(detail);
            }
        }
        coElementDetailRepo.saveAll(coElementDetailsSave);
    }

    public ImportModelResponse<PrePaymentRequest> validateImport(Long cid, String uid, List<PrePaymentRequest> requests) {
        if (CollectionUtils.isEmpty(requests)) throw new BusinessException(AppConstants.ValidationCode.data_not_found);
        int line = 1;
        int duplicate = 0;
        List<ManagementAccountingDTO> managementAccountingDTOS = mdModuleService.getAccountManagementDTOs(cid, uid);
        List<Long> accountIdList = managementAccountingDTOS.stream()
                .map(ManagementAccountingDTO::getAccountId)
                .filter(Objects::nonNull)
                .toList();
        List<PrePaymentRequest> listValid = new ArrayList<>();
        List<PrePaymentRequest> listInValid = new ArrayList<>();
        List<PrePaymentRequest> listDuplicate = new ArrayList<>();
        List<String> fkeys = requests.stream()
                .map(PrePaymentRequest::getPrepaymentCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        List<PrePayment> existingPrePayments = prePaymentRepo.findByCompanyIdAndPrepaymentCodeInAndStatus(cid, fkeys, Constants.STATUS_ACTIVE);
        Map<String, List<PrePayment>> existingMap = existingPrePayments.stream()
                .collect(Collectors.groupingBy(PrePayment::getPrepaymentCode));
//        Set<String> inputSeenCodes = new HashSet<>();
        for (PrePaymentRequest request : requests) {
            boolean valid = true;
            List<String> fieldErrs = new ArrayList<>();
            List<String> errMessages = new ArrayList<>();
            if (request.getPrepaymentObject() == null) {
                valid = false;
                fieldErrs.add("prepaymentObject");
                errMessages.add(errorMessage("Prepayment-object-is-required"));
            }

//            String code = request.getPrepaymentCode();
//            if (code == null) {
//                valid = false;
//                fieldErrs.add("prepaymentCode");
//                errMessages.add(MessageContext.getMessage("prepayment-code-required", new Object[]{line}));
//            } else if (!inputSeenCodes.add(code)) {
//                valid = false;
//                fieldErrs.add("prepaymentCode");
//                errMessages.add(MessageContext.getMessage("prepaymentCode-invalid-exist", new Object[]{line}));
//                errMessages.add("fkey-exist");
//            }
//
//            List<PrePayment> existPrePayments = existingMap.get(code);
//            if (existPrePayments != null && !existPrePayments.isEmpty()) {
//                boolean isConflict = existPrePayments.stream()
//                        .anyMatch(dbRecord -> dbRecord.getId() != null && !dbRecord.getId().equals(request.getId()));
//                if (isConflict) {
//                    valid = false;
//                    fieldErrs.add("prepaymentCode");
//                    errMessages.add(MessageContext.getMessage("prepaymentCode-invalid-exist", new Object[]{line}));
//                }
//            }
            BigDecimal amtPerSetting = BigDecimal.ZERO;
            BigDecimal sumRequest = request.getPrepaymentObject().getPrepaymentSum();
            amtPerSetting = request.getSettingsRequest().stream()
                    .map(PrePaymentSettingRequest::getAmtReceived).reduce(amtPerSetting, BigDecimal::add);
            if (amtPerSetting.compareTo(sumRequest) > 0) {
                valid = false;
                fieldErrs.add("settingsRequest");
            }
            request.setFieldErrors(fieldErrs);
            request.setErrorMessage(errMessages);
            PrepaymentAccountDTO prepaymentAccountDTO = request.getPrepaymentObject();
            if (prepaymentAccountDTO == null) {
                valid = false;
                fieldErrs.add("prepaymentObject.prepaymentAcct");
            }
            if (prepaymentAccountDTO != null && prepaymentAccountDTO.getPrepaymentAcct() != null) {
                if (accountIdList.contains(prepaymentAccountDTO.getPrepaymentAcct())) {
                    if (Objects.isNull(prepaymentAccountDTO.getCoElementDetailDTOS()) || prepaymentAccountDTO.getCoElementDetailDTOS().isEmpty()) {
                        valid = false;
                        fieldErrs.add("items");
                        errMessages.add(MessageContext.getMessage("segment_is_null", new Object[]{line}));
                    }
                }
            }
            List<PrePaymentSettingRequest> settingsRequest = request.getSettingsRequest();
            if (settingsRequest == null || settingsRequest.isEmpty()) {
                valid = false;
                fieldErrs.add("settingsRequest");
                errMessages.add(MessageContext.getMessage("prepayment-setting-is-required", new Object[]{line}));
            }
            if (settingsRequest != null && !settingsRequest.isEmpty()) {
                for (PrePaymentSettingRequest settingRequest : settingsRequest) {
                    if (settingRequest.getAcctReceived() != null) {
                        PrePaymentAlloRequest alloRequest = settingRequest.getAllocationRequest();
                        if (Objects.isNull(alloRequest.getCoElementDetailDTOS()) || alloRequest.getCoElementDetailDTOS().isEmpty()) {
                            valid = false;
                            fieldErrs.add("items");
                            errMessages.add(MessageContext.getMessage("segment_is_null", new Object[]{line}));
                        }
                    }
                }
            }
            line++;
            if (valid) {
                listValid.add(request);
            } else {
                listInValid.add(request);
            }
        }
        ImportModelResponse<PrePaymentRequest> response = new ImportModelResponse<>();
        response.setListInvalid(listInValid);
        response.setListValid(listValid);
        response.setListDuplicate(listDuplicate);
        response.setCountDuplicate(duplicate);
        return response;
    }


    @Transactional
    public List<PrePaymentRequest> importPre(Long cid, String uid, List<PrePaymentRequest> requests) {
        List<PrePayment> savePrePayments = new ArrayList<>();
        List<PrePaymentSetting> savePrePaymentSettings = new ArrayList<>();
        List<PrePaymentAllo> savePrePaymentAllos = new ArrayList<>();
        List<CoElementDetail> saveCoElementDetails = new ArrayList<>();
        Long salePersonId = null;
        for (PrePaymentRequest request : requests) {
            PrePaymentImport prePaymentImport = createPreByImport(cid, uid, request, false);
            PrePayment prePayment = prePaymentImport.getPrePayment();
            if (prePayment != null) {
                savePrePayments.add(prePayment);
            }
            List<PrePaymentSetting> prePaymentSettings = prePaymentImport.getPrePaymentSettings();
            if (prePaymentSettings != null && !prePaymentSettings.isEmpty()) {
                savePrePaymentSettings.addAll(prePaymentSettings);
            }
            List<PrePaymentAllo> prePaymentAllos = prePaymentImport.getPrePaymentAllos();
            if (prePaymentAllos != null && !prePaymentAllos.isEmpty()) {
                savePrePaymentAllos.addAll(prePaymentAllos);
            }

            List<CoElementDetail> coElementDetails = prePaymentImport.getCoElementDetails();
            if (coElementDetails != null && !coElementDetails.isEmpty()) {
                saveCoElementDetails.addAll(coElementDetails);
            }
        }
        List<PrePayment> prePayments = runningImportRepo.insertOrUpdatePrePayment(cid, uid, savePrePayments);
        List<PrePaymentSetting> prePaymentSettings = runningImportRepo.insertOrUpdatePrePaymentSetting(cid, uid, savePrePaymentSettings);
        List<PrePaymentAllo> prePaymentAllos = runningImportRepo.insertOrUpdatePrePaymentAllo(cid, uid, savePrePaymentAllos);
        List<CoElementDetail> coElementDetails = runningImportRepo.insertOrUpdateCoElementDetail(cid, uid, saveCoElementDetails);
        return requests;
    }

    public PrePaymentImport createPreByImport(Long cid, String uid, PrePaymentRequest request, boolean postFm) {
        if (request.getPrepaymentCode() == null) {
            String code = generateCode(cid, uid, request);
            request.setPrepaymentCode(code);
        }
        PrePaymentImport prePaymentImport = new PrePaymentImport();
        List<PrePaymentSetting> prePaymentSettings = new ArrayList<>();
        List<PrePaymentAllo> prePaymentAllos = new ArrayList<>();
        //create prepayment
        PrePayment prePayment = MapperUtils.map(request.getPrepaymentObject(), PrePayment.class);
        prePayment.setPrepaymentName(request.getPrepaymentName());
        prePayment.setPrepaymentCode(request.getPrepaymentCode());
        prePayment.setPrepaymentType(request.getPrepaymentType());
        prePayment.setDocumentTypeId(request.getDocumentTypeId());
        prePayment.setTransactionTypeId(request.getTransactionTypeId());
        prePayment.setCoaId(request.getCoaId());
        prePayment.setSobId(request.getSobId());
        prePayment.setStartDate(request.getStartDate());
        prePayment.setEndDate(request.getEndDate());
        prePayment.setPrepaymentMethod(request.getPrepaymentMethod());
        prePayment.setCurrencyId(request.getCurrencyId());
        prePayment.setAllowStatus(ConstantsAccounting.ALLOW_STATUS.OPEN.v());
        prePayment.setNumPeriodAllo(request.getNumPeriods());
        prePayment.setActionAllo(request.getActionAllo());
        prePayment.setDescription(request.getDescription());
        prePayment.setCompanyId(cid);
        prePayment.setCreateBy(uid);
        prePayment.setUpdateBy(uid);
        prePayment.setId(SnowflakeId.getInstance().nextId());

        List<CoElementDetail> coElementDetails = new ArrayList<>();
        List<CoElementDetailDTO> coElementDetailDTOS = request.getPrepaymentObject().getCoElementDetailDTOS();
        if (coElementDetailDTOS != null) {
            for (CoElementDetailDTO coElementDetailDTO : coElementDetailDTOS) {
                CoElementDetail coElementDetail = mapper.convertValue(coElementDetailDTO, CoElementDetail.class);
                coElementDetail.setCompanyId(cid);
                coElementDetail.setCoElementId(prePayment.getId());
                coElementDetail.setType(ConstantsAccounting.CO_ELEMENT_TYPE.PRE_PAYMENT.v());
                coElementDetail.setId(SnowflakeId.getInstance().nextId());
                coElementDetails.add(coElementDetail);
            }
        }

        //create prepayment setting
        for (PrePaymentSettingRequest settingRequest : request.getSettingsRequest()) {
            PrePaymentSetting prePaymentSetting = new PrePaymentSetting();
            prePaymentSetting.setPrepaymentId(prePayment.getId());
            prePaymentSetting.setAmtReceived(settingRequest.getAmtReceived());
            prePaymentSetting.setRateReceived(settingRequest.getRateReceived());
            prePaymentSetting.setDaysAllotted(settingRequest.getDaysAllotted());
            prePaymentSetting.setAcctReceived(settingRequest.getAcctReceived());

            prePaymentSetting.setCompanyId(cid);
            prePaymentSetting.setCreateBy(uid);
            prePaymentSetting.setUpdateBy(uid);
            prePaymentSetting.setId(SnowflakeId.getInstance().nextId());
            prePaymentSettings.add(prePaymentSetting);

            if (settingRequest.getAllocationRequest() != null) {
                PrePaymentAllo prePaymentAllo = mapper.convertValue(settingRequest.getAllocationRequest(), PrePaymentAllo.class);
                if (prePaymentAllo != null) {
                    prePaymentAllo.setPrepaymentSettingId(prePaymentSetting.getId());
                    prePaymentAllo.setCreateBy(uid);
                    prePaymentAllo.setUpdateBy(uid);
                    prePaymentAllo.setCompanyId(cid);
                    prePaymentAllo.setId(SnowflakeId.getInstance().nextId());
                    prePaymentAllos.add(prePaymentAllo);
                }
                List<CoElementDetailDTO> coElementDetailDTOS1 = settingRequest.getAllocationRequest().getCoElementDetailDTOS();
                if (coElementDetailDTOS1 != null) {
                    for (CoElementDetailDTO coElementDetailDTO : coElementDetailDTOS1) {
                        CoElementDetail coElementDetail = mapper.convertValue(coElementDetailDTO, CoElementDetail.class);
                        coElementDetail.setCompanyId(cid);
                        coElementDetail.setCoElementId(prePaymentSetting.getId());
                        coElementDetail.setType(ConstantsAccounting.CO_ELEMENT_TYPE.PRE_PAYMENT_ALLO.v());
                        coElementDetail.setId(SnowflakeId.getInstance().nextId());
                        coElementDetails.add(coElementDetail);
                    }
                }
            }
        }
        prePaymentImport.setPrePayment(prePayment);
        prePaymentImport.setPrePaymentSettings(prePaymentSettings);
        prePaymentImport.setPrePaymentAllos(prePaymentAllos);
        prePaymentImport.setCoElementDetails(coElementDetails);
        return prePaymentImport;
    }

    public String generateCode(Long cid, String uid, PrePaymentRequest dto) {
        return supportService.generateCode(
                cid, uid,
                ConstantsAccounting.EntityType.pre_payment,
                null, null
        );
    }


    @Transactional
    public PrePaymentDTO createPrepayment(Long cid, String uid, PrePaymentRequest request) {
        String code = request.getPrepaymentCode();
        if (code == null) {
            code = generateCode(cid, uid, request);
            request.setPrepaymentCode(code);
        }
        if (prePaymentRepo.existsByCode(cid, request.getPrepaymentCode())) {
            throw new BusinessException(Constants.ValidationCode.prepayment_code_already_exists);
        }
        List<CoElementDetail> coElementDetails = new ArrayList<>();
        validatePrepayment(cid, request);
        //create prepayment
        PrePayment prePayment = MapperUtils.map(request.getPrepaymentObject(), PrePayment.class);
        prePayment.setPrepaymentName(request.getPrepaymentName());
        prePayment.setPrepaymentCode(request.getPrepaymentCode());
        prePayment.setPrepaymentType(request.getPrepaymentType());
        prePayment.setDocumentTypeId(request.getDocumentTypeId());
        prePayment.setTransactionTypeId(request.getTransactionTypeId());
        prePayment.setCoaId(request.getCoaId());
        prePayment.setSobId(request.getSobId());
        prePayment.setStartDate(request.getStartDate());
        prePayment.setEndDate(request.getEndDate());
        prePayment.setPrepaymentMethod(request.getPrepaymentMethod());
        prePayment.setCurrencyId(request.getCurrencyId());
        prePayment.setAllowStatus(ConstantsAccounting.ALLOW_STATUS.OPEN.v());
        prePayment.setNumPeriodAllo(request.getNumPeriods());
        prePayment.setActionAllo(request.getActionAllo());
        prePayment.setDescription(request.getDescription());
        prePayment.setCompanyId(cid);
        prePayment.setCreateBy(uid);
        prePayment.setUpdateBy(uid);
        PrePayment savedPrePayment = prePaymentRepo.save(prePayment);
        List<CoElementDetailDTO> coElementDetailDTOS = request.getPrepaymentObject().getCoElementDetailDTOS();
        if (coElementDetailDTOS != null) {
            for (CoElementDetailDTO coElementDetailDTO : coElementDetailDTOS) {
                CoElementDetail coElementDetail = mapper.convertValue(coElementDetailDTO, CoElementDetail.class);
                coElementDetail.setCompanyId(cid);
                coElementDetail.setCoElementId(savedPrePayment.getId());
                coElementDetail.setType(ConstantsAccounting.CO_ELEMENT_TYPE.PRE_PAYMENT.v());
                coElementDetails.add(coElementDetail);
            }
        }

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
                List<CoElementDetailDTO> coElementDetailDTOS1 = settingRequest.getAllocationRequest().getCoElementDetailDTOS();
                if (coElementDetailDTOS1 != null) {
                    for (CoElementDetailDTO coElementDetailDTO : coElementDetailDTOS1) {
                        CoElementDetail coElementDetail = mapper.convertValue(coElementDetailDTO, CoElementDetail.class);
                        coElementDetail.setCompanyId(cid);
                        coElementDetail.setCoElementId(savedSetting.getId());
                        coElementDetail.setType(ConstantsAccounting.CO_ELEMENT_TYPE.PRE_PAYMENT_ALLO.v());
                        coElementDetails.add(coElementDetail);
                    }
                }
            }
        }
        coElementDetailRepo.saveAll(coElementDetails);
        return mapper.convertValue(savedPrePayment, PrePaymentDTO.class);
    }

    private void validatePrepayment(Long cid, PrePaymentRequest request) {
        if (request.getPrepaymentObject() == null) {
            throw new BusinessException(Constants.ValidationCode.prepayment_object_is_required);
        }

        BigDecimal amtPerSetting = BigDecimal.ZERO;
        BigDecimal sumRequest = request.getPrepaymentObject().getPrepaymentSum();
        amtPerSetting = request.getSettingsRequest().stream()
                .map(PrePaymentSettingRequest::getAmtReceived).reduce(amtPerSetting, BigDecimal::add);
        if (amtPerSetting.compareTo(sumRequest) > 0) {
            throw new BusinessException(Constants.ValidationCode.total_amount_per_setting_must_be_less_than_sum_prepayment);
        }
    }

    public Page<PrePaymentDTO> getPrepaymentList(Long cid, String uid, String searchKey, Instant toDate, List<Integer> status, List<Integer> types, Pageable pageable) {
        Page<PrePayment> prePayments = prePaymentRepo.searchPrepayment(cid, searchKey, toDate, status, types, pageable);
        List<PrePaymentDTO> prepaymentDTOs = toPrepaymentDTOs(prePayments.getContent());
        return new PageImpl<>(prepaymentDTOs, pageable, prePayments.getTotalElements());
    }

    // same filter as getPrepaymentList nhưng trả về toàn bộ, không phân trang
    public List<PrePaymentDTO> getPrepaymentListAll(Long cid, String uid, String searchKey, Instant toDate, List<Integer> status, List<Integer> types) {
        Page<PrePayment> prePayments = prePaymentRepo.searchPrepayment(cid, searchKey, toDate, status, types, Pageable.unpaged());
        return toPrepaymentDTOs(prePayments.getContent());
    }

    private List<PrePaymentDTO> toPrepaymentDTOs(List<PrePayment> prePayments) {
        List<PrePaymentDTO> prepaymentDTOs = new ArrayList<>();
        for (PrePayment prePayment : prePayments) {
            PrePaymentDTO prePaymentDTO = mapper.convertValue(prePayment, PrePaymentDTO.class);
            //so tien phan bo theo ky
            BigDecimal allocationPerPeriod = prePayment.getPrepaymentSum().divide(BigDecimal.valueOf(prePayment.getNumPeriodAllo()), 2, RoundingMode.HALF_UP);
            prePaymentDTO.setAllocationPerPeriod(allocationPerPeriod);

            //so tien da phan bo
            List<PrePaymentHis> prePaymentHis = prePaymentHisRepo.findByPrePaymentId(prePayment.getId());
            BigDecimal allocatedAmt = BigDecimal.ZERO;
            allocatedAmt = prePaymentHis.stream().map(PrePaymentHis::getAllowcationAmt).reduce(allocatedAmt, BigDecimal::add);
            prePaymentDTO.setAllocationAmt(allocatedAmt);

            //so tien con lai
            prePaymentDTO.setAllocationRemain(prePaymentDTO.getPrepaymentSum().subtract(allocatedAmt));

            boolean isAllocated = prePaymentHisRepo.existByPrepaymentId(prePayment.getId());
            prePaymentDTO.setIsAllocated(isAllocated);
            prepaymentDTOs.add(prePaymentDTO);
        }
        return prepaymentDTOs;
    }

    public List<ViewAllocationPeriodDTO> viewAllocationPeriod(Long cid, String uid, AllocatePeriodRequest request) {
        List<ViewAllocationPeriodDTO> allocationPeriodDTOS = new ArrayList<>();
        Set<Long> prepaymentIds = new HashSet<>(request.getPrepaymentIds());
        List<ExtendPeriodDTO> allPeriod = mdModuleService.getAllPeriod(cid, uid, Constants.MODULE_ID.GL.v());
        PeriodDTO periodDTOChoose = allPeriod.stream().filter(p -> p.getId().equals(request.getPeriodId())).findFirst().orElse(null);
        if (periodDTOChoose == null) throw new BusinessException(Constants.ValidationCode.period_is_not_open);
        List<PrePayment> prePayments = prePaymentRepo.viewAllocationByStartDateAndCreateDate(cid, prepaymentIds, periodDTOChoose.getStartDate(), periodDTOChoose.getEndDate());
        if (prePayments.isEmpty()) {
            return allocationPeriodDTOS;
        }
        List<Long> prePaymentIds = prePayments.stream().map(PrePayment::getId).toList();
        List<CoElementDetail> coElementDetails =
                coElementDetailRepo.findByCompanyIdAndCoElementIdInAndStatusAndType(cid, prePaymentIds, Constants.STATUS_ACTIVE, ConstantsAccounting.CO_ELEMENT_TYPE.PRE_PAYMENT.v()).orElse(new ArrayList<>());
        Map<Long, List<CoElementDetail>> coElementDetailMap = coElementDetails.stream().collect(Collectors.groupingBy(CoElementDetail::getCoElementId));
        //mdModuleService.getPeriod(cid,uid,request.getPeriodId());
        for (PrePayment prePayment : prePayments) {
            List<CoElementDetail> coElementDetailList = coElementDetailMap.get(prePayment.getId());
            List<ExtendPeriodDTO> periodPayments = allPeriod.stream().filter(p ->
                    //request.getFiscalYearId().equals(p.getFiscalYearId()) &&
                    ((DateTimeUtils.truncMonth(prePayment.getStartDate()).isBefore(p.getStartDate()) || DateTimeUtils.truncMonth(prePayment.getStartDate()).equals(p.getStartDate())) &&
                            (DateTimeUtils.getLastDayOfMonth(prePayment.getEndDate()).isAfter(p.getEndDate()) || DateTimeUtils.getLastDayOfMonth(prePayment.getEndDate()).equals(p.getEndDate())))).collect(Collectors.toList());

            PeriodDTO periodDTO = periodPayments.stream().filter(p -> p.getId().equals(request.getPeriodId())).findFirst().orElse(null);
            if (periodDTO == null) {
                continue;
            }
            //validate: allocate period by sequence
            periodPayments = periodPayments.stream().sorted(Comparator.comparing(PeriodDTO::getStartDate)).collect(Collectors.toList());
            PeriodDTO firstPeriod = periodPayments.get(0);
            PeriodDTO lastPeriod = periodPayments.get(periodPayments.size() - 1);

            List<PeriodDTO> beforeRequestPeriod = periodPayments.stream().filter(p -> p.getStartDate().isBefore(periodDTO.getStartDate())).collect(Collectors.toList());

            List listHis = prePaymentHisRepo.findByPrepaymentIdAndPeriodIdIn(prePayment.getId(), beforeRequestPeriod.stream().map(p -> p.getId()).collect(Collectors.toList()));
            if (beforeRequestPeriod.size() != listHis.size())
                throw new BusinessException(Constants.ValidationCode.before_periods_have_not_allocated_yet);
            //use for start date -> update later
            Instant startDate = periodDTO.getStartDate();

            ZonedDateTime calendar = startDate.atZone(ZoneId.systemDefault());

            Instant lastDayOfMonth = calendar
                    .withDayOfMonth(calendar.toLocalDate().lengthOfMonth())
                    .with(LocalTime.of(23, 59, 59, 0))
                    .toInstant();
            //end

            int status = 0;
            PrePaymentHis prePaymentHis = prePaymentHisRepo.findByPrepaymentIdAndPeriodId(prePayment.getId(), periodDTO.getId());
            if (prePaymentHis != null) {
                status = 1;
            }

            List<ViewAllocationPeriodDTO> itemPrepayment = new ArrayList<>();
            List<PrePaymentSetting> prePaymentSettingDTOList = prePaymentSettingRepo
                    .findAllByPrePaymentId(prePayment.getId());
            for (PrePaymentSetting prePaymentSetting : prePaymentSettingDTOList) {
                ViewAllocationPeriodDTO itemDTO = new ViewAllocationPeriodDTO();
                itemDTO.setPrePaymentId(prePayment.getId());
                itemDTO.setPrePaymentSettingId(prePaymentSetting.getId());
                itemDTO.setPrepaymentCode(prePayment.getPrepaymentCode());
                itemDTO.setPrepaymentName(prePayment.getPrepaymentName());
                itemDTO.setAccount(prePaymentSetting.getAcctReceived());
                itemDTO.setPostingDate(lastDayOfMonth);
                itemDTO.setStatus(status);
                itemDTO.setAccountPrepayment(false);
                if (prePayment.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    itemDTO.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                } else {
                    itemDTO.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                }
                BigDecimal allocationPerPeriod = calculateAllocationPerPeriod(
                        prePayment,
                        prePaymentSetting,
                        periodDTO,
                        firstPeriod,
                        lastPeriod,
                        calendar
                );
                itemDTO.setAmount(allocationPerPeriod);
                PrePaymentAllo prePaymentAllo = prePaymentAlloRepo.findByPrepaymentSettingId(prePaymentSetting.getId());
                List<CoElementDetail> coElementDetailList1 = coElementDetailRepo
                        .findByCompanyIdAndCoElementIdInAndStatusAndType(cid,
                                Collections.singletonList(prePaymentSetting.getId()),
                                Constants.STATUS_ACTIVE,
                                ConstantsAccounting.CO_ELEMENT_TYPE.PRE_PAYMENT_ALLO.v()).orElse(new ArrayList<>());
                List<CoElementDetailDTO> coElementDetailDTOS = new ArrayList<>();
                if (!coElementDetailList1.isEmpty()) {
                    coElementDetailDTOS = coElementDetailList1.stream()
                            .map(coElementDetail -> MapperUtils.map(coElementDetail, CoElementDetailDTO.class))
                            .toList();
                }
                if (prePaymentAllo != null) {
                    PrePaymentAlloDTO prePaymentAlloDTO = MapperUtils.map(prePaymentAllo, PrePaymentAlloDTO.class);
                    prePaymentAlloDTO.setCoElementDetailDTOS(coElementDetailDTOS);
                    itemDTO.setPrePaymentAllo(prePaymentAlloDTO);
                }
                itemPrepayment.add(itemDTO);
            }
            BigDecimal totalAmtReceived = itemPrepayment.stream().map(ViewAllocationPeriodDTO::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            PrePaymentAlloDTO prePaymentAlloDTO = null;
            PrePaymentAllo alloPaymentAccount = MapperUtils.map(prePayment, PrePaymentAllo.class);
            if (checkAccountHasSegment(alloPaymentAccount, coElementDetailList)) {
                List<CoElementDetailDTO> coElementDetailDTOS = coElementDetailList.stream()
                        .map(coElementDetail -> MapperUtils.map(coElementDetail, CoElementDetailDTO.class))
                        .toList();
                prePaymentAlloDTO = MapperUtils.map(alloPaymentAccount, PrePaymentAlloDTO.class);
                prePaymentAlloDTO.setCoElementDetailDTOS(coElementDetailDTOS);
            }
            ViewAllocationPeriodDTO paymentAccount = ViewAllocationPeriodDTO.builder()
                    .account(prePayment.getPrepaymentAcct())
                    .prePaymentId(prePayment.getId())
                    .amount(totalAmtReceived)
                    .recordType(prePayment.getRecordType())
                    .prepaymentCode(prePayment.getPrepaymentCode())
                    .prepaymentName(prePayment.getPrepaymentName())
                    .postingDate(lastDayOfMonth)
                    .isAccountPrepayment(true)
                    .prePaymentAllo(prePaymentAlloDTO)
                    .status(status)
                    .build();
            allocationPeriodDTOS.add(paymentAccount);
            allocationPeriodDTOS.addAll(itemPrepayment);
        }
        return allocationPeriodDTOS;
    }

    private BigDecimal calculateAllocationPerPeriod(
            PrePayment prePayment,
            PrePaymentSetting prePaymentSetting,
            PeriodDTO currentPeriod,
            PeriodDTO firstPeriod,
            PeriodDTO lastPeriod,
            ZonedDateTime calendar
    ) {
        Integer numPeriodAllo = prePayment.getNumPeriodAllo();
        BigDecimal amtReceived = prePaymentSetting.getAmtReceived();

        if (numPeriodAllo == null || numPeriodAllo <= 0) {
            throw new BusinessException(Constants.ValidationCode.num_period_allo_invalid);
        }

        boolean isFirstPeriod = Objects.equals(currentPeriod.getId(), firstPeriod.getId());
        boolean isLastPeriod = Objects.equals(currentPeriod.getId(), lastPeriod.getId());
        boolean isStartDateMethod = Objects.equals(
                prePayment.getPrepaymentMethod(),
                ConstantsAccounting.PREPAYMENT_METHOD.START_DATE.v()
        );

        if (numPeriodAllo == 1) {
            return amtReceived;
        }

        if (isStartDateMethod) {
            if (isFirstPeriod) {
                return calculateAllocationFirstPeriod(
                        prePayment,
                        calendar,
                        prePaymentSetting
                );
            }

            if (isLastPeriod) {
                return calculateLastPeriod(prePayment, prePaymentSetting);
            }

            return amtReceived.divide(
                    BigDecimal.valueOf(numPeriodAllo - 1),
                    0,
                    RoundingMode.HALF_UP
            );
        }

        if (isLastPeriod) {
            return calculateLastPeriod(prePayment, prePaymentSetting);
        }

        return amtReceived.divide(
                BigDecimal.valueOf(numPeriodAllo),
                0,
                RoundingMode.HALF_UP
        );
    }

    @NotNull
    private BigDecimal calculateLastPeriod(PrePayment prePayment, PrePaymentSetting prePaymentSetting) {
        Integer numPeriodAllo = prePayment.getNumPeriodAllo();
        BigDecimal amtReceived = prePaymentSetting.getAmtReceived();

        if (numPeriodAllo == null || numPeriodAllo <= 0) {
            throw new BusinessException(Constants.ValidationCode.num_period_allo_invalid);
        }

        if (amtReceived == null) {
            return BigDecimal.ZERO;
        }
        if (numPeriodAllo == 1) {
            return amtReceived;
        }

        List<PrePaymentHis> prePaymentHisList = prePaymentHisRepo.findByPrePaymentId(prePayment.getId());
        BigDecimal allocatedAmt = BigDecimal.ZERO;

        for (PrePaymentHis his : prePaymentHisList) {
            PrePaymentSettingHis prePaymentSettingHis = prepaymentSettingHisRepo
                    .findByHisIdAndPrepaymentSettingId(his.getId(), prePaymentSetting.getId());

            if (prePaymentSettingHis != null && prePaymentSettingHis.getAllowcationAmt() != null) {
                allocatedAmt = allocatedAmt.add(prePaymentSettingHis.getAllowcationAmt());
            }
        }
        return amtReceived.subtract(allocatedAmt);
    }

    @Transactional
    public void writeAllocationPeriod(Long cid, String uid, AllocatePeriodRequest request) {
        List<ViewAllocationPeriodDTO> viewAllocationPeriodDTOS = viewAllocationPeriod(cid, uid, request);
        if (viewAllocationPeriodDTOS == null) {
            return;
        }
        Set<Long> prepaymentIds = viewAllocationPeriodDTOS.stream()
                .filter(ViewAllocationPeriodDTO::isAccountPrepayment)
                .map(ViewAllocationPeriodDTO::getPrePaymentId)
                .collect(Collectors.toSet());
        List<PrePayment> prePayments = prePaymentRepo.viewAllocation(cid, prepaymentIds);
        for (PrePayment prePayment : prePayments) {
            ViewAllocationPeriodDTO accountPrepayment = viewAllocationPeriodDTOS.stream()
                    .filter(v -> v.isAccountPrepayment() && v.getPrePaymentId().equals(prePayment.getId()))
                    .findFirst().orElse(null);
            if (accountPrepayment == null) {
                throw new BusinessException(Constants.ValidationCode.unexpected_error);
            }
            if (accountPrepayment.getStatus() == 1) {
                continue;
            }
            ExchangeRateDTO exchangeRateDTO = mdModuleService.getBaseExchangeRate(cid, uid);
            BigDecimal amtSetting = BigDecimal.ZERO;

            List<ViewAllocationPeriodDTO> items = viewAllocationPeriodDTOS.stream()
                    .filter(v -> !v.isAccountPrepayment() && v.getPrePaymentId().equals(prePayment.getId()))
                    .collect(Collectors.toList());

            amtSetting = items.stream().map(ViewAllocationPeriodDTO::getAmount).reduce(amtSetting, BigDecimal::add);

            PrePaymentHis prePaymentHis = new PrePaymentHis();
            prePaymentHis.setPeriodId(request.getPeriodId());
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

            prePaymentHis = prePaymentHisRepo.save(prePaymentHis);

            List<PrePaymentSettingHis> prePaymentSettingHisList = new ArrayList<>();
            for (ViewAllocationPeriodDTO item : items) {
                PrePaymentSettingHis his = new PrePaymentSettingHis();
                his.setPrepaymentHisId(prePaymentHis.getId());
                his.setPrepaymentItemId(item.getPrePaymentSettingId());
                his.setAllowcationAmt(item.getAmount());
                his.setCompanyId(cid);
                his.setCreateBy(uid);
                his.setUpdateBy(uid);
                prePaymentSettingHisList.add(his);
            }
            prepaymentSettingHisRepo.saveAll(prePaymentSettingHisList);
            List<ViewAllocationPeriodDTO> itemPrepayment = viewAllocationPeriodDTOS.stream()
                    .filter(v -> v.getPrePaymentId().equals(prePayment.getId()))
                    .collect(Collectors.toList());
            GlTransHeaderDTO transHeaderDTO = createGlTransHeader(cid, uid, prePayment, itemPrepayment,
                    request.getFiscalYearId(), request.getPeriodId(), exchangeRateDTO);
        }
    }

    private GlTransHeaderDTO createGlTransHeader(Long cid, String uid,
                                                 PrePayment prePayment,
                                                 List<ViewAllocationPeriodDTO> viewAllocationPeriodDTOS, Long fiscalYearId, Long periodId, ExchangeRateDTO exchangeRateDTO) {
        CreateGlTransHeader createGlTransHeader = new CreateGlTransHeader();
        createGlTransHeader.setTransactionTypeId(prePayment.getTransactionTypeId());
        createGlTransHeader.setDocumentTypeId(prePayment.getDocumentTypeId());
        createGlTransHeader.setExchangeRateId(exchangeRateDTO.getId());
        createGlTransHeader.setDescription(prePayment.getDescription());
        createGlTransHeader.setReferenceDocument(prePayment.getPrepaymentCode());
        createGlTransHeader.setModuleId(Constants.MODULE_ID.GL.v());
        createGlTransHeader.setExchangeRate(exchangeRateDTO.getExchangeRate());
        createGlTransHeader.setCurrencyId(exchangeRateDTO.getFromCurrency());

        ViewAllocationPeriodDTO viewAllocationPeriodDTO = viewAllocationPeriodDTOS
                .stream().filter(ps -> !ps.isAccountPrepayment()).findFirst().orElse(null);
        createGlTransHeader.setDocDate(viewAllocationPeriodDTO.getPostingDate()); //
        createGlTransHeader.setPostingDate(viewAllocationPeriodDTO.getPostingDate());
        createGlTransHeader.setPeriodId(periodId);
        createGlTransHeader.setSobId(prePayment.getSobId());
        createGlTransHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
//        DocumentTypeDTO documentTypeDTO = mdModuleService.getDocumentTypeById(cid, uid, prePayment.getDocumentTypeId());
//        createGlTransHeader.setInvoiceFormatId(documentTypeDTO.getInvoiceFormatId());
        createGlTransHeader.setFuncType(Constants.FUNC_TYPE.allocation_of_prepayment.v());
        createGlTransHeader.setFuncId(prePayment.getId());
        createGlTransHeader.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
        createGlTransHeader.setFiscalYearId(fiscalYearId);

        List<GlTransDetailsDTO> transDetailsDTOS = new ArrayList<>();
        List<Long> segmentIds = mdModuleService.getSegmentIdsByControllingArea(cid, uid);
        if (segmentIds == null) {
            segmentIds = new ArrayList<>();
        }

        for (ViewAllocationPeriodDTO allocationPeriodDTO : viewAllocationPeriodDTOS) {
            GlTransDetailsDTO glTransDetailsDTO = new GlTransDetailsDTO();
            glTransDetailsDTO.setRecordType(allocationPeriodDTO.getRecordType());
            glTransDetailsDTO.setAccountId(allocationPeriodDTO.getAccount());
            glTransDetailsDTO.setLocalAmount(allocationPeriodDTO.getAmount());
            glTransDetailsDTO.setTransactionAmount(allocationPeriodDTO.getAmount());
            glTransDetailsDTO.setDescription(prePayment.getPrepaymentName());
            glTransDetailsDTO.setControllingAreaId(prePayment.getControllingAreaId());
            if (allocationPeriodDTO.isAccountPrepayment()) {
                glTransDetailsDTO.setReferenceItemId(allocationPeriodDTO.getPrePaymentId());
            } else {
                glTransDetailsDTO.setReferenceItemId(allocationPeriodDTO.getPrePaymentSettingId());
            }
            PrePaymentAlloDTO prePaymentAllo = allocationPeriodDTO.getPrePaymentAllo();
            if (prePaymentAllo != null) {
                glTransDetailsDTO.setActivityCenterId(prePaymentAllo.getActivityCenterObjectId());
                if (prePaymentAllo.getControllingAreaId() != null) {
                    glTransDetailsDTO.setControllingAreaId(prePaymentAllo.getControllingAreaId());
                }
                List<CoElementDetailDTO> coElementDetailDTOS = prePaymentAllo.getCoElementDetailDTOS();
                if (coElementDetailDTOS != null && !coElementDetailDTOS.isEmpty()) {
                    List<GlTransDetailsSegmentDTO> glTransDetailsSegmentDTOS = new ArrayList<>();
                    for (CoElementDetailDTO detail : coElementDetailDTOS) {
                        GlTransDetailsSegmentDTO segmentDto = GlTransDetailsSegmentDTO.builder()
                                .id(detail.getId())
                                .segmentId(detail.getSegmentId())
                                .segmentValueId(detail.getSegmentValueId())
                                .segmentValueName(detail.getSegmentValueName())
                                .status(detail.getStatus() != null ? detail.getStatus() : Constants.STATUS_ACTIVE)
                                .companyId(cid)
                                .build();
                        glTransDetailsSegmentDTOS.add(segmentDto);

                        int index = -1;
                        if (detail.getSegmentId() != null) {
                            if (segmentIds.contains(detail.getSegmentId())) {
                                index = segmentIds.indexOf(detail.getSegmentId()) + 1;
                            } else if (detail.getSegmentId() >= 1 && detail.getSegmentId() <= 10) {
                                index = detail.getSegmentId().intValue();
                            }
                        }
                        if (index >= 1 && index <= 10) {
                            setSegmentValueOnDTO(glTransDetailsDTO, index, detail.getSegmentValueId());
                        }
                    }
                    glTransDetailsDTO.setSegments(glTransDetailsSegmentDTOS);
                } else {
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
                    glTransDetailsDTO.setActivityCenterId(prePaymentAllo.getActivityCenterObjectId());
                }
            }
            transDetailsDTOS.add(glTransDetailsDTO);
            if (hasSegment(glTransDetailsDTO)) {
                createCoElement(cid, uid, allocationPeriodDTO, glTransDetailsDTO.getRecordType(), glTransDetailsDTO);
            }
        }
        createGlTransHeader.setItems(transDetailsDTOS);
        GlTransHeaderDTO transHeaderDTO = glTransHeaderService.createGeneralLedgerV2(cid, uid, createGlTransHeader);

        return transHeaderDTO;
    }

    private void setSegmentValueOnDTO(GlTransDetailsDTO dto, int index, Long valueId) {
        if (valueId == null) {
            valueId = 0L;
        }
        switch (index) {
            case 1 -> dto.setSegment01(valueId);
            case 2 -> dto.setSegment02(valueId);
            case 3 -> dto.setSegment03(valueId);
            case 4 -> dto.setSegment04(valueId);
            case 5 -> dto.setSegment05(valueId);
            case 6 -> dto.setSegment06(valueId);
            case 7 -> dto.setSegment07(valueId);
            case 8 -> dto.setSegment08(valueId);
            case 9 -> dto.setSegment09(valueId);
            case 10 -> dto.setSegment10(valueId);
        }
    }

    private void createCoElement(Long cid, String uid, ViewAllocationPeriodDTO allocationPeriodDTO, Integer recordType, GlTransDetailsDTO glTransDetailsDTO) {
        if (allocationPeriodDTO.getPrePaymentAllo() != null) {
            CoElementDTO coElementDTO = new CoElementDTO();
            coElementDTO.setAccountId(allocationPeriodDTO.getAccount());
            coElementDTO.setLocalAmount(allocationPeriodDTO.getAmount());
            coElementDTO.setOriginalAmount(allocationPeriodDTO.getAmount());
            coElementDTO.setRecordType(recordType);
            coElementDTO.setControllingAreaId(glTransDetailsDTO.getControllingAreaId());

            coElementDTO.setSegment01(glTransDetailsDTO.getSegment01());
            coElementDTO.setSegment02(glTransDetailsDTO.getSegment02());
            coElementDTO.setSegment03(glTransDetailsDTO.getSegment03());
            coElementDTO.setSegment04(glTransDetailsDTO.getSegment04());
            coElementDTO.setSegment05(glTransDetailsDTO.getSegment05());
            coElementDTO.setSegment06(glTransDetailsDTO.getSegment06());
            coElementDTO.setSegment07(glTransDetailsDTO.getSegment07());
            coElementDTO.setSegment08(glTransDetailsDTO.getSegment08());
            coElementDTO.setSegment09(glTransDetailsDTO.getSegment09());
            coElementDTO.setSegment10(glTransDetailsDTO.getSegment10());

            coElementService.create(cid, uid, coElementDTO);
        }
    }

    private boolean hasSegment(GlTransDetailsDTO item) {
        if (item.getSegments() != null && !item.getSegments().isEmpty()) {
            return true;
        }
        return hasValue(item.getSegment01()) || hasValue(item.getSegment02()) || hasValue(item.getSegment03())
                || hasValue(item.getSegment04()) || hasValue(item.getSegment05()) || hasValue(item.getSegment06())
                || hasValue(item.getSegment07()) || hasValue(item.getSegment08()) || hasValue(item.getSegment09())
                || hasValue(item.getSegment10());
    }

    private boolean hasValue(Long segment) {
        return segment != null && segment != 0;
    }

    private boolean checkAccountHasSegment(PrePaymentAllo item, List<CoElementDetail> coElementDetails) {
//        return hasValue(item.getSegment1ObjectId()) || hasValue(item.getSegment2ObjectId()) || hasValue(item.getSegment3ObjectId())
//                || hasValue(item.getSegment4ObjectId()) || hasValue(item.getSegment5ObjectId()) || hasValue(item.getSegment6ObjectId())
//                || hasValue(item.getSegment7ObjectId()) || hasValue(item.getSegment8ObjectId()) || hasValue(item.getSegment9ObjectId())
//                || hasValue(item.getSegment10ObjectId());
        return coElementDetails != null && !coElementDetails.isEmpty();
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
                    throw new BusinessException(Constants.ValidationCode.total_amount_per_setting_must_be_less_than_remaining_prepayment_sum);
                }
                prePaymentsValid.add(prePayment);
            }
        }
        return prePaymentsValid;
    }

    private BigDecimal calculateAllocationFirstPeriod(
            PrePayment prePayment,
            ZonedDateTime calendar,
            PrePaymentSetting prePaymentSetting
    ) {

        int numPeriodAllo = prePayment.getNumPeriodAllo();

        BigDecimal amtReceived =
                prePaymentSetting.getAmtReceived();

        if (numPeriodAllo <= 1) {
            return amtReceived;
        }

        Instant prepaymentDate = prePayment.getStartDate();

        ZonedDateTime prepaymentDateTime =
                prepaymentDate.atZone(ZoneId.systemDefault());

        int dayOfMonth =
                prepaymentDateTime.toLocalDate().lengthOfMonth();

        int currentDay =
                prepaymentDateTime.getDayOfMonth();

        int allocationDays =
                (dayOfMonth - currentDay) + 1;

        BigDecimal allocationPerDay = amtReceived
                .divide(
                        BigDecimal.valueOf(numPeriodAllo - 1),
                        0,
                        RoundingMode.HALF_UP
                )
                .divide(
                        BigDecimal.valueOf(dayOfMonth),
                        0,
                        RoundingMode.HALF_UP
                );

        return allocationPerDay.multiply(
                BigDecimal.valueOf(allocationDays)
        );
    }
    @Transactional
    public void deletePrepayment(Long cid, String uid, Long prepaymentId) {
        PrePayment prePayment = prePaymentRepo.findByIdAndStatus(cid, prepaymentId).orElseThrow(() -> new BusinessException(Constants.ValidationCode.prepayment_not_found));
        if (prePaymentHisRepo.existByPrepaymentId(prepaymentId)) {
            throw new BusinessException(Constants.ValidationCode.cannot_delete_because_prepayment_has_been_allocated);
        }
        prePayment.setStatus(Constants.ENTITY_INACTIVE);
        prePaymentRepo.save(prePayment);
        List<PrePaymentSetting> prePaymentSettings = prePaymentSettingRepo.findAllByPrePaymentId(prepaymentId);
        for (PrePaymentSetting prePaymentSetting : prePaymentSettings) {
            prePaymentSetting.setStatus(Constants.ENTITY_INACTIVE);
            prePaymentSettingRepo.save(prePaymentSetting);
        }
    }

    public void changeAllowStatus(Long cid, String uid, Long prepaymentId, Integer status) {
        PrePayment prePayment = prePaymentRepo.findByIdAndStatus(cid, prepaymentId).orElseThrow(() -> new BusinessException(Constants.ValidationCode.prepayment_not_found));
        prePayment.setAllowStatus(status);
        prePaymentRepo.save(prePayment);
    }

    @Transactional
    public PrePaymentDTO updatePrepayment(Long cid, String uid, PrePaymentRequest request) {
        PrePayment prePayment = prePaymentRepo.findByIdAndStatus(cid, request.getId())
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.prepayment_not_found));
        if (prePaymentHisRepo.existByPrepaymentId(request.getId())) {
            // Đã phân bổ: chỉ cho sửa các trường mô tả, không ảnh hưởng số liệu
            prePayment.setPrepaymentName(request.getPrepaymentName());
            prePayment.setDescription(request.getDescription());
        } else {
            validatePrepayment(cid, request);
            if (!request.getPrepaymentCode().equals(prePayment.getPrepaymentCode())) {
                if (prePaymentRepo.existsByCode(cid, request.getPrepaymentCode())) {
                    throw new BusinessException(Constants.ValidationCode.prepayment_code_already_exists);
                }
            }
            MapperUtils.copyWithoutAudit(request.getPrepaymentObject(), prePayment);
            prePayment.setPrepaymentName(request.getPrepaymentName());
            prePayment.setDescription(request.getDescription());
            prePayment.setPrepaymentCode(request.getPrepaymentCode());
            prePayment.setPrepaymentType(request.getPrepaymentType());
            prePayment.setDocumentTypeId(request.getDocumentTypeId());
            prePayment.setTransactionTypeId(request.getTransactionTypeId());
            prePayment.setCoaId(request.getCoaId());
            prePayment.setSobId(request.getSobId());
            prePayment.setStartDate(request.getStartDate());
            prePayment.setEndDate(request.getEndDate());
            prePayment.setPrepaymentMethod(request.getPrepaymentMethod());
            prePayment.setCurrencyId(request.getCurrencyId());
            prePayment.setAllowStatus(ConstantsAccounting.ALLOW_STATUS.OPEN.v());
            prePayment.setNumPeriodAllo(request.getNumPeriods());
            prePayment.setUpdateBy(uid);
            PrePayment savedPrePayment = prePaymentRepo.save(prePayment);
            List<CoElementDetail> saved = new ArrayList<>();
            List<CoElementDetail> coElementDetails = coElementDetailRepo.findByCompanyIdAndCoElementIdAndTypeAndStatus(
                    cid, savedPrePayment.getId(), ConstantsAccounting.CO_ELEMENT_TYPE.PRE_PAYMENT.v(), Constants.STATUS_ACTIVE
            ).orElse(new ArrayList<>());
            List<CoElementDetailDTO> coElementDetailDTOS = request.getPrepaymentObject().getCoElementDetailDTOS();
            if (coElementDetailDTOS != null) {
                for (CoElementDetailDTO coElementDetailDTO : coElementDetailDTOS) {
                    CoElementDetail coElementDetail;
                    if (coElementDetailDTO.getId() == null) {
                        coElementDetail = mapper.convertValue(coElementDetailDTO, CoElementDetail.class);
                        coElementDetail.setCompanyId(cid);
                        coElementDetail.setCoElementId(savedPrePayment.getId());
                        coElementDetail.setType(ConstantsAccounting.CO_ELEMENT_TYPE.PRE_PAYMENT.v());
                        saved.add(coElementDetail);
                    } else {
                        coElementDetail = coElementDetails.stream()
                                .filter(c -> c.getId().equals(coElementDetailDTO.getId()))
                                .findFirst()
                                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.co_element_detail_not_found));
                        MapperUtils.copyWithoutAudit(coElementDetailDTO, coElementDetail);
                        coElementDetailDTO.setCompanyId(cid);
                        saved.add(coElementDetail);
                    }
                }
            }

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
                                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.prepayment_setting_not_found));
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
                            if (existedAllo != null) {
                                existedAllo.setStatus(Constants.ENTITY_INACTIVE);
                                existedAllo.setUpdateBy(uid);
                                prePaymentAlloRepo.save(existedAllo);
                                List<CoElementDetailDTO> coElementDetailDTOList = alloRequest.getCoElementDetailDTOS();
                                if (coElementDetailDTOList != null) {
                                    for (CoElementDetailDTO coElementDetailDTO : coElementDetailDTOList) {
                                        CoElementDetail coElementDetail = mapper.convertValue(coElementDetailDTO, CoElementDetail.class);
                                        coElementDetail.setCompanyId(cid);
                                        coElementDetail.setCoElementId(savedPrePayment.getId());
                                        coElementDetail.setType(ConstantsAccounting.CO_ELEMENT_TYPE.PRE_PAYMENT_ALLO.v());
                                        saved.add(coElementDetail);
                                    }
                                }
                            }
                            prePaymentAllo.setPrepaymentSettingId(savedSetting.getId());
                            prePaymentAllo.setCreateBy(uid);
                            prePaymentAllo.setUpdateBy(uid);
                            prePaymentAllo.setCompanyId(cid);
                        } else {
                            prePaymentAllo = prePaymentAlloRepo.findByIdAndCid(alloRequest.getId(), cid)
                                    .orElseThrow(() -> new BusinessException(Constants.ValidationCode.prepayment_allocation_not_found));
                            prePaymentAllo.setPrepaymentSettingId(savedSetting.getId());
                            prePaymentAllo.setUpdateBy(uid);
                            List<CoElementDetail> coElementDetailList = coElementDetailRepo.findByCompanyIdAndCoElementIdAndTypeAndStatus(
                                    cid, prePaymentAllo.getId(), ConstantsAccounting.CO_ELEMENT_TYPE.PRE_PAYMENT_ALLO.v(), Constants.STATUS_ACTIVE
                            ).orElse(new ArrayList<>());
                            List<CoElementDetailDTO> coElementDetailDTOList = alloRequest.getCoElementDetailDTOS();
                            if (coElementDetailDTOList != null) {
                                for (CoElementDetailDTO coElementDetailDTO : coElementDetailDTOList) {
                                    CoElementDetail coElementDetail;
                                    if (coElementDetailDTO.getId() == null) {
                                        coElementDetail = mapper.convertValue(coElementDetailDTO, CoElementDetail.class);
                                        coElementDetail.setCompanyId(cid);
                                        coElementDetail.setCoElementId(savedPrePayment.getId());
                                        coElementDetail.setType(ConstantsAccounting.CO_ELEMENT_TYPE.PRE_PAYMENT_ALLO.v());
                                        saved.add(coElementDetail);
                                    } else {
                                        coElementDetail = coElementDetailList.stream()
                                                .filter(c -> c.getId().equals(coElementDetailDTO.getId()))
                                                .findFirst()
                                                .orElse(new CoElementDetail());
                                        if (coElementDetail.getId() == null) {
                                            MapperUtils.copyWithoutAudit(coElementDetailDTO, coElementDetail);
                                            coElementDetailDTO.setCompanyId(cid);
                                            saved.add(coElementDetail);
                                        }
                                    }
                                }
                            }
                        }
                        prePaymentAlloRepo.save(prePaymentAllo);

                    } else {
                        prePaymentAlloRepo.updateStatusBySettingIds(Collections.singletonList(savedSetting.getId()), Constants.ENTITY_INACTIVE);
                    }
                }
            }
            coElementDetailRepo.saveAll(saved);
            prePaymentSettingRepo.updateStatusByIds(oldSettingIds, Constants.ENTITY_INACTIVE);
            prePaymentAlloRepo.updateStatusBySettingIds(oldSettingIds, Constants.ENTITY_INACTIVE);
        }

        return null;

    }

    public PrepaymentDetailDTO getDetail(Long cid, String uid, Long prepaymentId) {
        PrepaymentDetailDTO prepaymentDetailDTO;
        PrePayment prePayment = prePaymentRepo.findByIdAndStatus(cid, prepaymentId)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.prepayment_not_found));
        List<CoElementDetail> coElementDetails = coElementDetailRepo.findByCompanyIdAndCoElementIdAndTypeAndStatus(
                cid, prepaymentId, ConstantsAccounting.CO_ELEMENT_TYPE.PRE_PAYMENT.v(), Constants.STATUS_ACTIVE
        ).orElse(new ArrayList<>());
        List<CoElementDetailDTO> coElementDetailDTOS = coElementDetails.stream()
                .map(coElementDetail -> mapper.convertValue(coElementDetail, CoElementDetailDTO.class))
                .toList();
        prepaymentDetailDTO = mapper.convertValue(prePayment, PrepaymentDetailDTO.class);
        PrepaymentAccountDTO prepaymentAccountDTO = mapper.convertValue(prePayment, PrepaymentAccountDTO.class);
        prepaymentAccountDTO.setCoElementDetailDTOS(coElementDetailDTOS);
        prepaymentDetailDTO.setPrepaymentObject(prepaymentAccountDTO);
        prepaymentDetailDTO.setIsAllocated(prePaymentHisRepo.existByPrepaymentId(prepaymentId));

        List<PrePaymentSettingDetailDTO> prePaymentSettingDTOs = prePaymentSettingRepo.findAllByPrePaymentId(prepaymentId).stream()
                .map(prePaymentSetting -> mapper.convertValue(prePaymentSetting, PrePaymentSettingDetailDTO.class))
                .collect(Collectors.toList());
        List<PrePaymentAllo> prePaymentAllos = new ArrayList<>();
        if (!prePaymentSettingDTOs.isEmpty()) {
            prePaymentAllos =
                    prePaymentAlloRepo.findByPrepaymentSettingIdInAndStatus(
                            prePaymentSettingDTOs.stream().map(PrePaymentSettingDetailDTO::getId).collect(Collectors.toList()), Constants.STATUS_ACTIVE
                    ).orElse(new ArrayList<>());
        }

        List<Long> prePaymentIds = prePaymentSettingDTOs.stream()
                .map(PrePaymentSettingDetailDTO::getId)
                .toList();
        List<CoElementDetail> coElementDetailList = coElementDetailRepo.findByCompanyIdAndCoElementIdInAndStatusAndType(
                cid, prePaymentIds, Constants.STATUS_ACTIVE, ConstantsAccounting.CO_ELEMENT_TYPE.PRE_PAYMENT_ALLO.v()).orElse(new ArrayList<>());
        List<CoElementDetailDTO> coElementDetailDTOList = coElementDetailList.stream()
                .map(coElementDetail -> mapper.convertValue(coElementDetail, CoElementDetailDTO.class))
                .toList();
        Map<Long, List<CoElementDetailDTO>> coElementDetailMap = coElementDetailDTOList.stream().collect(Collectors.groupingBy(CoElementDetailDTO::getCoElementId));
        for (PrePaymentSettingDetailDTO prePaymentSettingDTO : prePaymentSettingDTOs) {
            PrePaymentAllo prePaymentAllo = prePaymentAllos.stream()
                    .filter(allo -> allo.getPrepaymentSettingId().equals(prePaymentSettingDTO.getId()))
                    .findFirst()
                    .orElse(null);
            List<CoElementDetailDTO> coElementDetailsForSetting = coElementDetailMap.get(prePaymentSettingDTO.getId());
            if (prePaymentAllo != null) {
                PrePaymentAlloDTO prePaymentAlloDTO = mapper.convertValue(prePaymentAllo, PrePaymentAlloDTO.class);
                prePaymentAlloDTO.setCoElementDetailDTOS(coElementDetailsForSetting);
                prePaymentSettingDTO.setPrePaymentAlloDTO(prePaymentAlloDTO);
            }
        }
        prepaymentDetailDTO.setSettingDTOS(prePaymentSettingDTOs);
        return prepaymentDetailDTO;
    }

    public Boolean existsByCoaId(Long cid, String uid, Long coaId) {
        return prePaymentRepo.existsByCoaId(cid, coaId, Constants.ENTITY_ACTIVE);
    }

    public List<Map<String, Object>> prepaidExpenseAllocationReport(Long cid, String uid, PrepaidExpenseAllocationReportRequest request) {
        validReport(request);
        List<Integer> prepaymentTypes = request.getPrepaymentTypes();
        if (prepaymentTypes == null || prepaymentTypes.isEmpty()) {
            prepaymentTypes = new ArrayList<>();
            prepaymentTypes.add(-1);
        }

        List<Long> prepaymentAccS = request.getPrepaymentAccS();
        if (prepaymentAccS == null || prepaymentAccS.isEmpty()) {
            prepaymentAccS = new ArrayList<>();
            prepaymentAccS.add(-1L);
        }

        List<Long> acctReceivedIdList = request.getAcctReceivedIds();
        if (acctReceivedIdList == null || acctReceivedIdList.isEmpty()) {
            acctReceivedIdList = new ArrayList<>();
            acctReceivedIdList.add(-1L);
        }

        PeriodDTO fromDatePeriodDTO = mdModuleService.getPeriodByDate(cid, uid, request.getFromDate());
        if (fromDatePeriodDTO.getId() == null) throw new BusinessException(Constants.ValidationCode.from_date_period_id_not_found);
        PeriodDTO toDatePeriodDTO = mdModuleService.getPeriodByDate(cid, uid, request.getToDate());
        if (toDatePeriodDTO.getId() == null) throw new BusinessException(Constants.ValidationCode.to_date_period_id_not_found);
        List<PeriodDTO> listPeriod = mdModuleService.getBeforePeriod(cid, uid, toDatePeriodDTO.getId());
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM/yyyy").withZone(ZoneId.of("Asia/Ho_Chi_Minh"));
        Map<String, Long> mapFormatIdPeriod = new HashMap<>();
        Map<Long, Instant> mapIdDatePeriod = new HashMap<>();
        listPeriod.forEach(p -> {
            String formatDatePeriod = formatter.format(p.getStartDate());
            mapFormatIdPeriod.put(formatDatePeriod, p.getId());
            mapIdDatePeriod.put(p.getId(), p.getStartDate());
        });
        List<String> listMonths = getMonthsBetweenDates(fromDatePeriodDTO.getStartDate(), toDatePeriodDTO.getStartDate());
        List<PrePayment> prePayments = prePaymentRepo.getPreByStartDateAndEndDateAndSobId(cid, fromDatePeriodDTO.getStartDate(), toDatePeriodDTO.getEndDate(), request.getSobId(), prepaymentTypes, prepaymentAccS);
        if (prePayments.isEmpty()) return new ArrayList<>();
        List<Long> prePaymentIds = prePayments.stream().map(PrePayment::getId).collect(Collectors.toList());
        List<PrePaymentSetting> prePaymentSettingDTOList = prePaymentSettingRepo
                .findAllByPrePaymentIdIn(prePaymentIds, cid, acctReceivedIdList);

        Map<Long, Map<Long, BigDecimal>> mapPaymentHis = prePaymentHisRepo.findByPrepaymentIdInAndStatus(prePaymentIds, Constants.ENTITY_ACTIVE).stream().collect(Collectors.groupingBy(PrePaymentHis::getPrepaymentId, Collectors.toMap(PrePaymentHis::getPeriodId, PrePaymentHis::getAllowcationAmt)));
        Map<Long, String> mapUnitName = mdModuleService.getListUnitDTOByIds(cid, uid, new ArrayList<>(prePayments.stream().filter(p -> p.getCurrencyId() != null).map(PrePayment::getCurrencyId).collect(Collectors.toSet())))
                .stream().collect(Collectors.toMap(UnitDTO::getId, UnitDTO::getName));
        AtomicReference<BigDecimal> totalPrepaymentSum = new AtomicReference<>(BigDecimal.ZERO);
        AtomicReference<BigDecimal> totalPreValue = new AtomicReference<>(BigDecimal.ZERO);
        AtomicReference<BigDecimal> totalValueEachMonth = new AtomicReference<>(BigDecimal.ZERO);
        AtomicReference<BigDecimal> totalValueTotalMonth = new AtomicReference<>(BigDecimal.ZERO);
        AtomicReference<BigDecimal> totalValueEndMonth = new AtomicReference<>(BigDecimal.ZERO);
        AtomicReference<BigDecimal> totalResidualValue = new AtomicReference<>(BigDecimal.ZERO);
        Map<String, Map<String, Object>> mapMonthTotal = listMonths.stream().map(m -> {
            Map<String, Object> map = new HashMap<>();
            map.put("name", m);
            map.put("value", BigDecimal.ZERO);
            return map;
        }).collect(Collectors.toMap(m -> m.get("name").toString(), m -> m, (m1, m2) -> m1, LinkedHashMap::new));



        List<Map<String, Object>> listResult = prePayments.stream().map(p -> {
            Map<String, Object> map = new LinkedHashMap<>();

            List<PrePaymentSettingDetailDTO> prePaymentSettingDTOs = prePaymentSettingRepo.findAllByPrePaymentId(p.getId()).stream()
                    .map(prePaymentSetting -> mapper.convertValue(prePaymentSetting, PrePaymentSettingDetailDTO.class))
                    .collect(Collectors.toList());
            List<Long> prePaymentSettingIds = prePaymentSettingDTOs.stream()
                    .map(PrePaymentSettingDetailDTO::getId)
                    .toList();
            List<CoElementDetail> coElementDetailList = coElementDetailRepo.findByCompanyIdAndCoElementIdInAndStatusAndType(
                    cid, prePaymentSettingIds, Constants.STATUS_ACTIVE, ConstantsAccounting.CO_ELEMENT_TYPE.PRE_PAYMENT_ALLO.v()).orElse(new ArrayList<>());
            map.put("segment", coElementDetailList);
            map.put("code", p.getPrepaymentCode());
            map.put("name", p.getPrepaymentName());
            map.put("unitName", mapUnitName.get(p.getCurrencyId() != null ? p.getCurrencyId() : 0L));
            map.put("prepaymentSum", p.getPrepaymentSum());
            totalPrepaymentSum.set(totalPrepaymentSum.get().add(p.getPrepaymentSum()));
            map.put("startDate", p.getStartDate());
            map.put("endDate", p.getEndDate());
            map.put("numPeriod", p.getNumPeriodAllo());
            map.put("prepaymentAcc", p.getPrepaymentAcct());
            List<PrePaymentSetting> prePaymentSettings = prePaymentSettingDTOList.stream()
                    .filter(s -> s.getPrepaymentId().equals(p.getId()))
                    .toList();
            if (!prePaymentSettings.isEmpty()){
                List<Long> acctReceivedIds = prePaymentSettings.stream()
                        .map(PrePaymentSetting::getAcctReceived)
                        .filter(Objects::nonNull)
                        .distinct()
                        .toList();
                map.put("acctReceivedIds", acctReceivedIds);
            }

            Map<Long, BigDecimal> paymentHis = mapPaymentHis.get(p.getId());
            if (paymentHis == null) paymentHis = new HashMap<>();
            AtomicReference<BigDecimal> preValue = new AtomicReference<>(BigDecimal.ZERO);
            paymentHis.forEach((periodId, v) -> {
                Instant date = mapIdDatePeriod.get(periodId);
                if (date != null && date.isBefore(fromDatePeriodDTO.getStartDate())) preValue.set(preValue.get().add(v));
            });
            map.put("preValue", preValue.get());
            totalPreValue.set(totalPreValue.get().add(preValue.get()));
            BigDecimal valueEachMonth = p.getPrepaymentSum().divide(new BigDecimal(p.getNumPeriodAllo()), 2, RoundingMode.HALF_UP);
            map.put("valueEachMonth", valueEachMonth);
            totalValueEachMonth.set(totalValueEachMonth.get().add(valueEachMonth));
            Map<Long, BigDecimal> finalPaymentHis = paymentHis;
            AtomicReference<BigDecimal> valueTotalMonths = new AtomicReference<>(BigDecimal.ZERO);
            List<Map<String, Object>> listMonthPayment = listMonths.stream().map(m -> {
                Map<String, Object> mapMonth = new HashMap<>();
                mapMonth.put("name", m);
                Long periodId = mapFormatIdPeriod.get(m);
                if (periodId != null && finalPaymentHis.get(periodId) != null) {
                    BigDecimal value = finalPaymentHis.get(periodId);
                    valueTotalMonths.set(valueTotalMonths.get().add(value));
                    mapMonth.put("value", value);
                    Map<String, Object> monthTotal = mapMonthTotal.get(m);
                    monthTotal.put("value", value.add((BigDecimal) monthTotal.get("value")));
                    mapMonthTotal.put(m, monthTotal);
                }
                return mapMonth;
            }).collect(Collectors.toList());
            map.put("months", listMonthPayment);
            map.put("totalValueMonths", valueTotalMonths.get());
            totalValueTotalMonth.set(totalValueTotalMonth.get().add(valueTotalMonths.get()));
            BigDecimal valueEndMonth = preValue.get().add(valueTotalMonths.get());
            map.put("endValue", valueEndMonth);
            totalValueEndMonth.set(totalValueEndMonth.get().add(valueEndMonth));
            BigDecimal residualValue = p.getPrepaymentSum().subtract(valueEndMonth);
            map.put("residualValue", residualValue);
            totalResidualValue.set(totalResidualValue.get().add(residualValue));
            ConstantsAccounting.PREPAYMENT_TYPE_NAME name =
                    ConstantsAccounting.PREPAYMENT_TYPE_NAME.fromValue(p.getPrepaymentType());
            if (name != null) {
                map.put("prepaymentType", name.getDescription());
            }

            return map;
        }).collect(Collectors.toList());
        Map<String, Object> mapTotal = new LinkedHashMap<>();
        mapTotal.put("total", ConstantsAccounting.getLocalisedText("total"));
        mapTotal.put("prepaymentSum", totalPrepaymentSum.get());
        mapTotal.put("preValue", totalPreValue);
        mapTotal.put("valueEachMonth", totalValueEachMonth.get());
        mapTotal.put("months", List.copyOf(mapMonthTotal.values()));
        mapTotal.put("totalValueMonths", totalValueTotalMonth.get());
        mapTotal.put("endValue", totalValueEndMonth.get());
        mapTotal.put("residualValue", totalResidualValue.get());
        listResult.add(mapTotal);
        return listResult;
    }

    private void validReport(PrepaidExpenseAllocationReportRequest request) {
        if (request.getFromDate() == null) throw new BusinessException(Constants.ValidationCode.from_date_is_null);
        if (request.getToDate() == null) throw new BusinessException(Constants.ValidationCode.to_date_is_null);
        if (request.getSobId() == null) throw new BusinessException(Constants.ValidationCode.sob_id_is_null);
    }

    public static List<String> getMonthsBetweenDates(Instant startDate, Instant endDate) {
        List<String> months = new LinkedList<>();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM/YYYY");
        LocalDate startDateLocal = DateTimeUtils.convertToLocalDate(startDate);
        LocalDate endDateLocal = DateTimeUtils.convertToLocalDate(endDate);
        while (!startDateLocal.isAfter(endDateLocal)) {
            months.add(startDateLocal.format(formatter));
            startDateLocal = startDateLocal.plusMonths(1); // Tăng tháng lên 1
        }
        return months;
    }

    public Object exportPrepaidExpenseAllocationReport(Long cid, String uid, PrepaidExpenseAllocationReportRequest request, MultipartFile file, String type) throws Exception {
        var result = prepaidExpenseAllocationReport(cid, uid, request);
        List<String> Listmonth = new ArrayList<>();
        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        List<Map<String, Object>> separatedList = new ArrayList<>();
       for (Map<String,Object> objectMap :result){
           flatten(separatedList,objectMap,Listmonth);
        }


        Set<String> uniqueMonths = new LinkedHashSet<>(Listmonth);
        Listmonth.clear();
        Listmonth.addAll(uniqueMonths);

        for (Map<String, Object> map : separatedList) {
            if (map.containsKey("prepaymentSum")) {
                if (map.get("prepaymentSum") != null) {
                    String totalLocalAmountStr = map.get("prepaymentSum").toString();
                    try {
                        BigDecimal totalValue = new BigDecimal(totalLocalAmountStr);
                        map.put("prepaymentSum", formatAmount(totalValue.abs()));
                    } catch (NumberFormatException e) {
                    }
                }
            }

            if (map.containsKey("valueEachMonth")) {
                if (map.get("valueEachMonth") != null) {
                    String totalLocalAmountStr = map.get("valueEachMonth").toString();
                    try {
                        BigDecimal totalValue = new BigDecimal(totalLocalAmountStr);
                        map.put("valueEachMonth", formatAmount(totalValue.abs()));
                    } catch (NumberFormatException e) {
                    }
                }
            }

            if (map.containsKey("totalValueMonths")) {
                if (map.get("totalValueMonths") != null) {
                    String totalLocalAmountStr = map.get("totalValueMonths").toString();
                    try {
                        BigDecimal totalValue = new BigDecimal(totalLocalAmountStr);
                        map.put("totalValueMonths", formatAmount(totalValue.abs()));
                    } catch (NumberFormatException e) {
                    }
                }
            }

            if (map.containsKey("residualValue")) {
                if (map.get("residualValue") != null) {
                    String totalLocalAmountStr = map.get("residualValue").toString();
                    try {
                        BigDecimal totalValue = new BigDecimal(totalLocalAmountStr);
                        map.put("residualValue", formatAmount(totalValue.abs()));
                    } catch (NumberFormatException e) {
                    }
                }
            }

            if (map.containsKey("total")) {
                if (map.get("total") != null) {
                    map.put("unitName", "Tổng cộng");
                }
            }

            for (String month : uniqueMonths) {
                if (map.containsKey(month)) {
                    if (map.get(month) != null) {
                        String totalLocalAmountStr = map.get(month).toString();
                        try {
                            BigDecimal totalValue = new BigDecimal(totalLocalAmountStr);
                            map.put(month, formatAmount(totalValue.abs()));
                        } catch (NumberFormatException e) {
                        }
                    }
                }
            }
        }


        return prepaidExpenseAllocationReportExport(cid, uid, file, separatedList, listDataFieldsTemplate, type, Listmonth);
    }


    private static void flatten(List<Map<String, Object>> separatedList, Map<String, Object> objectMap, List<String> Listmonth) {
        separatedList.add(objectMap);
        Object months = objectMap.get("months");

        if (months instanceof List) {
            List<Map<String, Object>> maps = (List<Map<String, Object>>) months;
            for (Map<String, Object> map : maps) {
                objectMap.put((String) map.get("name"), map.get("value"));
                Listmonth.add((String) map.get("name"));
            }
        } else if (months instanceof Map) {
            flatten(separatedList, (Map<String, Object>) months, Listmonth);
        }
    }


    public ResponseEntity prepaidExpenseAllocationReportExport(Long cid, String uid, MultipartFile file, List<Map<String, Object>> resultMapList, Map<String, Object> listDataFieldsTemplate, String type, List<String> listmonth) throws Exception {
        InputStream inputStream = null;
        if (file != null) {
            try {
                inputStream = file.getInputStream();
            } catch (Exception ex) {
                System.out.println(ex);
            }
        }

        if (inputStream != null) {
            Workbook workbook = new XSSFWorkbook(inputStream);
            Sheet sheet = workbook.getSheetAt(0);
            for (Row row : sheet) {
                for (Cell cell : row) {
                    if (cell.getCellType() == CellType.STRING) {
                        String cellValue = cell.getStringCellValue();
                        for (Map.Entry<String, Object> entry : listDataFieldsTemplate.entrySet()) {
                            String placeholder = "${" + entry.getKey() + "}";
                            if (cellValue.contains(placeholder)) {
                                cellValue = cellValue.replace(placeholder, entry.getValue().toString());
                            }
                        }
                        cell.setCellValue(cellValue);
                    }
                }
            }

            ByteArrayOutputStream updatedInputStream = new ByteArrayOutputStream();
            workbook.write(updatedInputStream);
            workbook.close();
            inputStream.close();

            // Đổi inputStream thành updatedInputStream
            inputStream = new ByteArrayInputStream(updatedInputStream.toByteArray());
        }

        List<Map<String, Object>> listResult = resultMapList;
        //tao format ListExcelSheet
        ExcelSheet excelSheet = new ExcelSheet();
        //ten trung voi ten sheet trong template hoac de trong
        excelSheet.setName("Sheet1");
        excelSheet.setCode("Sheet1");
        //tao style cho sheet
        Map<String, Object> styleExcelSheet = new HashMap<>();
        Map<String, Object> paperSetup = new HashMap<>();
        paperSetup.put("orientation", PageOrientationType.LANDSCAPE);
        styleExcelSheet.put("paperSetup", paperSetup);
        excelSheet.setStyle(styleExcelSheet);
        // tao cac cot
        // cai nay tu tao kieu gi ra List<ExcelColumn> tuong ung voi cac cot trong file excel
        List<ExcelHeader> listHeader = new LinkedList<>();

        //custom style align trai
        Map<String, Object> styleAlignLeft = new HashMap<>();
        styleAlignLeft.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_LEFT_KEY);
        //custom style align giua
        Map<String, Object> styleAlignCenter = new HashMap<>();
        styleAlignCenter.put(com.xdp.document.utils.Constants.ALIGN_KEY, com.xdp.document.utils.Constants.ALIGN_CENTER_KEY);

        listHeader.add(new ExcelHeader("code", ConstantsAccounting.getLocalisedText("code-ctpb")));
        listHeader.add(new ExcelHeader("name", ConstantsAccounting.getLocalisedText("name-ctpb")));
        listHeader.add(new ExcelHeader("unitName", ConstantsAccounting.getLocalisedText("unit-name")));
        listHeader.add(new ExcelHeader("prepaymentSum", ConstantsAccounting.getLocalisedText("prepayment-sum")));
        listHeader.add(new ExcelHeader("startDate", ConstantsAccounting.getLocalisedText("start-date")));
        listHeader.add(new ExcelHeader("endDate", ConstantsAccounting.getLocalisedText("end-date")));
        listHeader.add(new ExcelHeader("numPeriod", ConstantsAccounting.getLocalisedText("num-period")));
        listHeader.add(new ExcelHeader("preValue", ConstantsAccounting.getLocalisedText("pre-value")));
        listHeader.add(new ExcelHeader("valueEachMonth", ConstantsAccounting.getLocalisedText("value-each-month")));

        ExcelHeader cellDocument1 = new ExcelHeader("allocatedValueEachMonth", ConstantsAccounting.getLocalisedText("allocated-value-each-month"), styleAlignLeft);

        List<ExcelHeader> childrenHeaders = listmonth.stream()
                .map(x -> new ExcelHeader(x, ConstantsAccounting.getLocalisedText(x), styleAlignLeft))
                .collect(Collectors.toList());
        cellDocument1.setChildren(childrenHeaders);
        listHeader.add(cellDocument1);


        listHeader.add(new ExcelHeader("totalValueMonths", ConstantsAccounting.getLocalisedText("total-value-months")));
        listHeader.add(new ExcelHeader("residualValue", ConstantsAccounting.getLocalisedText("residual-value")));


        excelSheet.setHeaders(listHeader);
        excelSheet.setBody(listResult.stream().map(r -> {
            ExcelRow row = new ExcelRow();
            row.setData(r);
            return row;
        }).collect(Collectors.toList()));

        List<ExcelSheet> excelSheets = List.of(excelSheet);
        //goi ham xu ly export
        ExcelAccountingProcessor processor = new ExcelAccountingProcessor();
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

        if (type.trim().equals("pdf")) {
            processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
        } else if (type.trim().equals("excel")) {
            processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
        } else {
            throw new BusinessException(Constants.ValidationCode.type_not_found);
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        if (type.trim().equals("pdf")) {
            headers.setContentDispositionFormData("attachment", "example.pdf");
        } else if (type.trim().equals("excel")) {
            headers.setContentDispositionFormData("attachment", "example.xlsx");
        }
        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }

    private String formatAmount(BigDecimal amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols();
        symbols.setGroupingSeparator(',');
        symbols.setDecimalSeparator('.');

        String pattern = "#,##0";
        DecimalFormat decimalFormat = new DecimalFormat(pattern, symbols);

        String result = decimalFormat.format(amount);
        return result;
    }
}
