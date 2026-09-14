package com.xdp.erp.accounting.service;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.xdp.erp.accounting.dto.ResultForwardDTO;
import com.xdp.erp.accounting.share.dto.CarryForwardDTO;
import com.xdp.erp.accounting.share.dto.CarryForwardItemDTO;
import com.xdp.erp.accounting.share.dto.CreateGlTransHeader;
import com.xdp.erp.accounting.share.dto.GlTransDetailsDTO;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.md.sdk.dto.erp.ExchangeRateDTO;

import com.xdp.erp.accounting.model.CarryForward;
import com.xdp.erp.accounting.model.CarryForwardItem;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.repo.AccountHistoryRepo;
import com.xdp.erp.accounting.repo.CarryForwardItemRepo;
import com.xdp.erp.accounting.repo.CarryForwardRepo;
import com.xdp.erp.accounting.request.CreateCarryForwardDTO;
import com.xdp.erp.accounting.request.oldMd.ApproveRequest;
import com.xdp.erp.accounting.utils.ConstantsAccounting;


import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.erp.TransactionTypeDTO;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;



@Service
@Transactional
public class CarryForwardService {

    private final CarryForwardRepo repo;

    private final ErpMdModuleService erpMdModuleService;

    private final CarryForwardItemRepo carryForwardItemRepo;

    private final AccountHistoryService accountHistoryService;

    private final CreateInvoiceFormatService createInvoiceFormatService;
    private final GlTransHeaderService glTransHeaderService;

    public CarryForwardService(CarryForwardRepo repo, ErpMdModuleService erpMdModuleService, CarryForwardItemRepo carryForwardItemRepo, AccountHistoryRepo accountHistoryRepo, AccountHistoryService accountHistoryService, CreateInvoiceFormatService createInvoiceFormatService, GlTransHeaderService glTransHeaderService) {
        this.repo = repo;
        this.erpMdModuleService = erpMdModuleService;
        this.carryForwardItemRepo = carryForwardItemRepo;
        this.accountHistoryService = accountHistoryService;
        this.createInvoiceFormatService = createInvoiceFormatService;
        this.glTransHeaderService = glTransHeaderService;
    }


    /**
     * common validate
     **/

    /**
     * create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/

    public CarryForwardDTO create(Long cid, String uid, CarryForwardDTO request) {

        CarryForward obj = CarryForward.of(cid, uid, request);
        var salePerson = erpMdModuleService.getSalePersonByUid(cid, uid);

        validCarryForward(cid, uid, request);
        if (request.getCarryForwardStage() == null) {
            obj.setCarryForwardStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        } else {
            obj.setCarryForwardStage(request.getCarryForwardStage());
        }

        // Validate (FiscalYear, Period, Sob)

        if (obj.getCarryForwardStage() == Constants.TRANSACTION_HEADER_STATUS.draft.v()) {
            var carryForwardValid = repo.validCFCreate(cid, obj.getFiscalYearId(), obj.getPeriodId(), obj.getSobId());
            if (!carryForwardValid.isEmpty()) {
                throw new BusinessException(Constants.ValidationCode.carry_forward_exist);
            }
        }

        //valid create approved
        var listPeriod = erpMdModuleService.getPeriodByFiscalYearId(cid, uid, obj.getFiscalYearId());
        List<Long> listPeriodId = new ArrayList<>();
        if (!listPeriod.isEmpty()) {
            for (var period : listPeriod) {
                listPeriodId.add(period.getId());
            }
        }
//        if (!listPeriodId.isEmpty() && listPeriodId.indexOf(obj.getPeriodId()) > 0) {
//            Long beforePeriodId = listPeriodId.get(listPeriodId.indexOf(obj.getPeriodId()) - 1);
//            var cfBefore = repo.validCFApproved(cid, beforePeriodId, obj.getSobId());
//            if (cfBefore.size() == 0) {
//                throw new BusinessException(errorMessage("before-period-has-not-been-approved"));
//            }
//        }

        obj.setSalePersonId(salePerson.getId());
        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj = repo.save(obj);

        var sequence = repo.countByCompanyIdAndStatusAndIdLessThanEqual(cid, Constants.ENTITY_ACTIVE, obj.getId());

        var carryForwardNumber = String.format("%010d", sequence);
        obj.setCarryForwardNumber(carryForwardNumber);

        obj = repo.save(obj);

        return obj.toDTO();

    }

    private void validCarryForward(Long cid, String uid, CarryForwardDTO request) {
        List<TransactionTypeDTO> transactionTypeDTOS = erpMdModuleService.getAllTransactionType(cid, uid);
        if (transactionTypeDTOS.stream().noneMatch(t -> t.getId().equals(request.getTransactionTypeId()))) {
            throw new BusinessException(Constants.ValidationCode.transaction_type_not_found_in_sob);
        }
    }

    public List<CarryForwardDTO> createMulti(Long cid, String uid, List<CarryForwardDTO> carryForwardDTOS) {
        var results = new ArrayList<CarryForwardDTO>();
        for (CarryForwardDTO carryForwardDTO : carryForwardDTOS) {
            var carryForwardDTOResult = create(cid, uid, carryForwardDTO);
            results.add(carryForwardDTOResult);
        }
        return results;
    }

    public CreateCarryForwardDTO createCarryForwardItem(Long cid, String uid, CreateCarryForwardDTO request) {

        var resultItems = new ArrayList<CarryForwardItemDTO>();

        var carryForward = repo.findByCompanyIdAndIdAndStatus(cid, request.getId(), Constants.ENTITY_ACTIVE).orElse(new CarryForward());

        var result = carryForward.toCreateCarryForward();

        if (carryForward.isNew()) {
            throw new BusinessException(Constants.ValidationCode.data_not_found);

        }

        if (request.getItemDTOS().size() > 0) {
            for (var requestItem : request.getItemDTOS()) {

                var obj = CarryForwardItem.of(cid, uid, requestItem);

                obj.setCarryForwardId(carryForward.getId());
                obj.setCompanyId(cid);
                obj.setCreateBy(uid);
                obj.setStatus(Constants.ENTITY_ACTIVE);

                obj = carryForwardItemRepo.save(obj);
                resultItems.add(obj.toDTO());
            }
        }

        result.setItemDTOS(resultItems);

        return result;
    }

    public CreateCarryForwardDTO getItems(Long cid, String uid, Long carryForwardId) {

        var resultItems = new ArrayList<CarryForwardItemDTO>();

        var carryForward = repo.findByCompanyIdAndIdAndStatus(cid, carryForwardId, Constants.ENTITY_ACTIVE).orElse(new CarryForward());

        var result = carryForward.toCreateCarryForward();

        if (carryForward.isNew()) {
            throw new BusinessException(Constants.ValidationCode.data_not_found);
        }

        //get accF theo sob -> coa

        var listCreateAccountForward = erpMdModuleService.getAccountRefBySobId(cid, uid, carryForward.getSobId());

        if (listCreateAccountForward.size() == 0) {
            return result;
        }

        for (var createAccountForward : listCreateAccountForward) {

            var listAccountRef = createAccountForward.getItems();

            var accountReceiver = listAccountRef.stream().filter(x -> x.getAccountType().equals(Constants.ACC_FORWARD_TYPE_RECEIVER)).findAny().orElse(null);

            if (accountReceiver == null) {
                throw new BusinessException(Constants.ValidationCode.account_receiver_not_found);
            }

            var accountSender = listAccountRef.stream().filter(x -> x.getAccountType().equals(Constants.ACC_FORWARD_TYPE_SENDER)).collect(Collectors.toList());

            if (accountSender.size() == 0) {
                throw new BusinessException(Constants.ValidationCode.account_sender_not_found);
            }

            for (var accSender : accountSender) {

                var itemDTO = new CarryForwardItemDTO();

                itemDTO.setAccountIdSender(accSender.getAccountId());
                itemDTO.setAccountIdReceiver(accountReceiver.getAccountId());
                itemDTO.setAccountForwardType(createAccountForward.getAccountForwardType());
                itemDTO.setSequence(createAccountForward.getSequence());

                resultItems.add(itemDTO);
            }
        }

        result.setItemDTOS(resultItems);

        return result;
    }


    /**
     * delete Account
     * cid : id of company update
     * uid: id of user update
     * id: id of record
     **/

    public CarryForwardDTO markDelete(Long cid, String uid, Long id) {
        CarryForward obj = repo.findByCompanyIdAndIdAndStatus(cid, id, Constants.ENTITY_ACTIVE).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        return obj.toDTO();
    }


    /**
     * find AccountClass by id
     * cid : id of company update
     * search: String searchText
     **/
    public CarryForward findByCompanyIdAndId(Long cid, Long id) {
        CarryForward obj = repo.findByCompanyIdAndIdAndStatus(cid, id, Constants.ENTITY_ACTIVE).orElse(new CarryForward());
        return obj;
    }

    public CarryForwardDTO update(Long cid, String uid, Long id, CarryForwardDTO request) {
        CarryForward obj = repo.findByCompanyIdAndIdAndStatus(cid, id, Constants.ENTITY_ACTIVE).orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));
        validCarryForward(cid, uid, request);
        if (obj.getCarryForwardStage().equals(Constants.TRANSACTION_HEADER_STATUS.draft.v())) {
            obj.setSobId(request.getSobId());
            obj.setTransactionTypeId(request.getTransactionTypeId());
            obj.setDocumentTypeId(request.getDocumentTypeId());
            obj.setDocDate(request.getDocDate());
            obj.setPostingDate(request.getPostingDate());
            obj.setDescription(request.getDescription());
        } else if (obj.getCarryForwardStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v()) || obj.getCarryForwardStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            obj.setDescription(request.getDescription());
        }
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj = repo.save(obj);


        return obj.toDTO();
    }

    public String massChangeStage(Long cid, String uid, List<ApproveRequest> requests) {
        if (requests.size() != 0) {
            for (ApproveRequest request : requests) {
                changeStageCarryForward(cid, uid, request);
            }
            return "success";
        }
        return "nothing change";
    }


    public CarryForwardDTO changeStage(Long cid, String uid, ApproveRequest request) {

        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);

        CarryForward carryForward = repo.findByCompanyIdAndIdAndStatus(cid, request.getHeaderId(), Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));

        if (!request.getStage().equals(carryForward.getCarryForwardStage())) {

            if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {

                carryForward.setCarryForwardStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());

                ExchangeRateDTO baseExchangeRate = erpMdModuleService.getBaseExchangeRate(cid, uid);
                //create transactionHeader
                var listItems = carryForwardItemRepo.findByCompanyIdAndCarryForwardIdAndStatus(cid, carryForward.getId(), Constants.ENTITY_ACTIVE);
                Set<Integer> listSequenceSet = new TreeSet<Integer>();
                if (listItems.size() > 0) {
                    for (var item : listItems) {
                        listSequenceSet.add(item.getSequence());
                    }
                } else {
                    throw new BusinessException(Constants.ValidationCode.carryforward_item_not_found);
                }
                List<Integer> listSequence = new ArrayList<Integer>(listSequenceSet);
                Collections.sort(listSequence);

                for (Integer sequence : listSequence) {

                    var listItemInSeq = carryForwardItemRepo.findByCompanyIdAndAndCarryForwardIdAndSequenceAndStatus(cid, carryForward.getId(), sequence, Constants.ENTITY_ACTIVE);
                    BigDecimal totalLocalAmount = BigDecimal.ZERO;
                    if (listItemInSeq.size() > 0) {
                        for (var item : listItemInSeq) {
                            if (item.getLocalAmount() == null || item.getLocalAmount().compareTo(BigDecimal.ZERO) == 0) {
                                continue;
                            }
                            totalLocalAmount = totalLocalAmount.add(item.getLocalAmount());

                        }
                    } else {
                        throw new BusinessException(Constants.ValidationCode.data_not_found);
                    }

                    if (totalLocalAmount.compareTo(BigDecimal.ZERO) == 0) {
                        continue;
                    }

                    var createGlTransHeader = new CreateGlTransHeader();
                    createGlTransHeader.setCreateBy(uid);
                    createGlTransHeader.setUpdateBy(uid);
                    createGlTransHeader.setStatus(Constants.ENTITY_ACTIVE);
                    createGlTransHeader.setApprovedBy(uid);
                    createGlTransHeader.setApprovedDate(Instant.now());
                    createGlTransHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
                    createGlTransHeader.setTransactionTypeId(carryForward.getTransactionTypeId());
                    createGlTransHeader.setCurrencyId(carryForward.getCurrencyId());
                    createGlTransHeader.setExchangeRate(baseExchangeRate.getExchangeRate());
                    createGlTransHeader.setDocumentTypeId(carryForward.getDocumentTypeId());
                    createGlTransHeader.setReferenceDocument(carryForward.getCarryForwardNumber());
                    createGlTransHeader.setDocDate(carryForward.getDocDate());
                    createGlTransHeader.setPostingDate(carryForward.getPostingDate());
                    createGlTransHeader.setPeriodId(carryForward.getPeriodId());
                    createGlTransHeader.setDescription(carryForward.getDescription());
                    createGlTransHeader.setEditFromId(null);
                    createGlTransHeader.setSobId(carryForward.getSobId());
                    createGlTransHeader.setSalePersonId(salePersonDTO.getId());
                    createGlTransHeader.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
                    createGlTransHeader.setFuncType(Constants.FUNC_TYPE.carry_forward.v());
                    createGlTransHeader.setFuncId(carryForward.getId());
                    createGlTransHeader.setModuleId(Constants.MODULE_ID.GL.v()); // module GL
                    createGlTransHeader.setCurrencyId(baseExchangeRate.getFromCurrency());
                    createGlTransHeader.setFiscalYearId(carryForward.getFiscalYearId());

//                    var documentType = erpMdModuleService.getDocumentTypeById(cid, uid, createGlTransHeader.getDocumentTypeId());
//                    createGlTransHeader.setInvoiceFormatId(documentType.getInvoiceFormatId());

                    // create transaction item
                    List<GlTransDetailsDTO> items = new ArrayList<>();

                    for (int i = 0; i < listItemInSeq.size(); i++) {
                        if (i == 0) {
                            var detailReceiver = new GlTransDetailsDTO();
                            //create Receiver
                            detailReceiver.setCreateBy(uid);
                            detailReceiver.setUpdateBy(uid);
                            detailReceiver.setStatus(Constants.ENTITY_ACTIVE);
                            if (totalLocalAmount.compareTo(BigDecimal.ZERO) > 0) {
                                detailReceiver.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                                detailReceiver.setLocalAmount(totalLocalAmount);
                                detailReceiver.setTransactionAmount(detailReceiver.getLocalAmount().divide(createGlTransHeader.getExchangeRate()));
                            } else if (totalLocalAmount.compareTo(BigDecimal.ZERO) < 0) {
                                detailReceiver.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                                detailReceiver.setLocalAmount(totalLocalAmount);
                                detailReceiver.setTransactionAmount(detailReceiver.getLocalAmount().divide(createGlTransHeader.getExchangeRate()));
                            }
                            detailReceiver.setAccountId(listItemInSeq.get(i).getAccountIdReceiver());
                            detailReceiver.setDescription(listItemInSeq.get(i).getDescription());
                            detailReceiver.setReferenceItemId(listItemInSeq.get(i).getId());
                            items.add(detailReceiver);
                        }

                        if (listItemInSeq.get(i).getLocalAmount() == null || listItemInSeq.get(i).getLocalAmount().compareTo(BigDecimal.ZERO) == 0) {
                            continue;
                        }

                        //create Sender
                        var detailSender = new GlTransDetailsDTO();
                        detailSender.setCreateBy(uid);
                        detailSender.setUpdateBy(uid);
                        detailSender.setStatus(Constants.ENTITY_ACTIVE);
                        if (totalLocalAmount.compareTo(BigDecimal.ZERO) > 0) {
                            detailSender.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                            detailSender.setLocalAmount(listItemInSeq.get(i).getLocalAmount());
                            detailSender.setTransactionAmount(detailSender.getLocalAmount().divide(createGlTransHeader.getExchangeRate()));
                        } else if (totalLocalAmount.compareTo(BigDecimal.ZERO) < 0) {
                            detailSender.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                            detailSender.setLocalAmount(listItemInSeq.get(i).getLocalAmount());
                            detailSender.setTransactionAmount(detailSender.getLocalAmount().divide(createGlTransHeader.getExchangeRate()));
                        }
                        detailSender.setAccountId(listItemInSeq.get(i).getAccountIdSender());
                        detailSender.setDescription(listItemInSeq.get(i).getDescription());
                        detailSender.setReferenceItemId(items.get(0).getId());

                        items.add(detailSender);
                    }
                    createGlTransHeader.setItems(items);
                    glTransHeaderService.createGeneralLedger(cid, uid, createGlTransHeader, false);
                }
            } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
                carryForward.setCarryForwardStage(Constants.TRANSACTION_HEADER_STATUS.reject.v());
            } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
                var listItems = carryForwardItemRepo.findByCompanyIdAndCarryForwardIdAndStatus(cid, carryForward.getId(), Constants.ENTITY_ACTIVE);
                if (listItems.isEmpty()) {
                    throw new BusinessException(Constants.ValidationCode.carryforward_item_not_found);
                }
                carryForward.setCarryForwardStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
            }

            carryForward.setUpdateBy(uid);
            carryForward.setApprovedBy(uid);
            carryForward.setApprovedDate(Instant.now());
            var result = repo.save(carryForward);

            return result.toDTO();
        }

        return carryForward.toDTO();

    }

    public CarryForwardDTO changeStageCarryForward(Long cid, String uid, ApproveRequest request) {

        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);

        CarryForward carryForward = repo.findByCompanyIdAndIdAndStatus(cid, request.getHeaderId(), Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException(Constants.ValidationCode.data_not_found));

        if (!request.getStage().equals(carryForward.getCarryForwardStage())) {

            if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {

                carryForward.setCarryForwardStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());

                ExchangeRateDTO baseExchangeRate = erpMdModuleService.getBaseExchangeRate(cid, uid);
                //create transactionHeader
                var listItems = carryForwardItemRepo.findByCompanyIdAndCarryForwardIdAndStatusOrderBySequenceAsc(cid, carryForward.getId(), Constants.ENTITY_ACTIVE);

                if (listItems.size() > 0) {
                    Map<Integer, List<GlTransDetailsDTO>> listMapItems = new HashMap<>();
                    List<GlTransDetailsDTO> items = new ArrayList<>();
                    for (var item : listItems) {

                        BigDecimal localAmount = item.getLocalAmount();

                        if (localAmount == null || localAmount.compareTo(BigDecimal.ZERO) == 0) {
                            continue;
                        }

                        var detailReceiver = new GlTransDetailsDTO();
                        detailReceiver.setCreateBy(uid);
                        detailReceiver.setUpdateBy(uid);
                        detailReceiver.setStatus(Constants.ENTITY_ACTIVE);
                        detailReceiver.setLocalAmount(localAmount.abs());
                        detailReceiver.setTransactionAmount(localAmount.divide(baseExchangeRate.getExchangeRate()));
                        detailReceiver.setDescription(item.getDescription());
                        detailReceiver.setReferenceItemId(item.getId());
                        var detailSend = new GlTransDetailsDTO();
                        detailSend.setCreateBy(uid);
                        detailSend.setUpdateBy(uid);
                        detailSend.setStatus(Constants.ENTITY_ACTIVE);
                        detailSend.setLocalAmount(localAmount.abs());
                        detailSend.setTransactionAmount(localAmount.divide(baseExchangeRate.getExchangeRate()));
                        detailSend.setDescription(item.getDescription());
                        detailSend.setReferenceItemId(item.getId());


                        if (localAmount.compareTo(BigDecimal.ZERO) > 0) {
                            detailReceiver.setAccountId(item.getAccountIdSender());
                            detailReceiver.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                            items.add(detailReceiver);

                            detailSend.setAccountId(item.getAccountIdReceiver());
                            detailSend.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                            items.add(detailSend);
                        } else {
                            detailReceiver.setAccountId(item.getAccountIdSender());
                            detailReceiver.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                            items.add(detailReceiver);

                            detailSend.setAccountId(item.getAccountIdReceiver());
                            detailSend.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                            items.add(detailSend);
                        }

//                        if(listMapItems.containsKey(item.getSequence())) {
//                            List<GlTransDetailsDTO> dtoList = listMapItems.get(item.getSequence());
//                            dtoList.addAll(items);
//                            listMapItems.put(item.getSequence(), dtoList);
//                        }
//                        else {
//                            listMapItems.put(item.getSequence(), items);
//                        }
                    }
                        if (items.size() > 0) {
//                    listMapItems.forEach((sequence, items) -> {
                            var createGlTransHeader = new CreateGlTransHeader();
                            createGlTransHeader.setCreateBy(uid);
                            createGlTransHeader.setUpdateBy(uid);
                            createGlTransHeader.setStatus(Constants.ENTITY_ACTIVE);
                            createGlTransHeader.setApprovedBy(uid);
                            createGlTransHeader.setApprovedDate(Instant.now());
                            createGlTransHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
                            createGlTransHeader.setTransactionTypeId(carryForward.getTransactionTypeId());
                            createGlTransHeader.setCurrencyId(carryForward.getCurrencyId());
                            createGlTransHeader.setExchangeRate(baseExchangeRate.getExchangeRate());
                            createGlTransHeader.setDocumentTypeId(carryForward.getDocumentTypeId());
                            createGlTransHeader.setReferenceDocument(carryForward.getCarryForwardNumber());
                            createGlTransHeader.setDocDate(carryForward.getDocDate());
                            createGlTransHeader.setPostingDate(carryForward.getPostingDate());
                            createGlTransHeader.setPeriodId(carryForward.getPeriodId());
                            createGlTransHeader.setDescription(carryForward.getDescription());
                            createGlTransHeader.setEditFromId(null);
                            createGlTransHeader.setSobId(carryForward.getSobId());
                            createGlTransHeader.setSalePersonId(salePersonDTO.getId());
                            createGlTransHeader.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
                            createGlTransHeader.setFuncType(Constants.FUNC_TYPE.carry_forward.v());
                            createGlTransHeader.setFuncId(carryForward.getId());
                            createGlTransHeader.setModuleId(Constants.MODULE_ID.GL.v()); // module GL
                            createGlTransHeader.setCurrencyId(baseExchangeRate.getFromCurrency());
                            createGlTransHeader.setFiscalYearId(carryForward.getFiscalYearId());
//                            var documentType = erpMdModuleService.getDocumentTypeById(cid, uid, createGlTransHeader.getDocumentTypeId());
//                            createGlTransHeader.setInvoiceFormatId(documentType.getInvoiceFormatId());
                            createGlTransHeader.setItems(items);
                            glTransHeaderService.createGeneralLedger(cid, uid, createGlTransHeader, false);
//                    });
                        }

                } else {
                    throw new BusinessException(Constants.ValidationCode.carryforward_item_not_found);
                }
            } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
                carryForward.setCarryForwardStage(Constants.TRANSACTION_HEADER_STATUS.reject.v());
            } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
                var listItems = carryForwardItemRepo.findByCompanyIdAndCarryForwardIdAndStatus(cid, carryForward.getId(), Constants.ENTITY_ACTIVE);
                if (listItems.isEmpty()) {
                    throw new BusinessException(Constants.ValidationCode.carryforward_item_not_found);
                }
                carryForward.setCarryForwardStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
            }

            carryForward.setUpdateBy(uid);
            carryForward.setApprovedBy(uid);
            carryForward.setApprovedDate(Instant.now());
            var result = repo.save(carryForward);

            return result.toDTO();
        }

        return carryForward.toDTO();

    }


    public Page<Map<String, Object>> search(Long cid, String uid, String search, String carryForwardStages, Instant fromDate, Instant toDate, Pageable pageable) {

//        if (toDate != null) {
//            toDate = toDate.plus(1, ChronoUnit.DAYS);
//        }

        List<Integer> carryForwardStageToQuerys = new ArrayList<Integer>();
        if (carryForwardStages != null) {
            for (var carryForwardStageSplit : carryForwardStages.split(",")) {
                carryForwardStageToQuerys.add(Integer.parseInt(carryForwardStageSplit));
            }
        } else {
            carryForwardStageToQuerys.add(0);
        }

        var result = repo.search(cid, search, carryForwardStageToQuerys, fromDate, toDate, pageable);

        return result;
    }

    public ResultForwardDTO listItemsById(Long cid, Long id) {

        var result = new ResultForwardDTO();

        CarryForward carryForward = repo.findByCompanyIdAndIdAndStatus(cid, id, Constants.ENTITY_ACTIVE).orElse(new CarryForward());
        result.setCarryForwardDTO(carryForward.toDTO());

        var listItemsDTO = new ArrayList<CarryForwardItemDTO>();


        List<CarryForwardItem> listItems = carryForwardItemRepo.findByCompanyIdAndCarryForwardIdAndStatus(cid, carryForward.getId(), Constants.ENTITY_ACTIVE);

        for (var item : listItems) {
            listItemsDTO.add(item.toDTO());
        }

        result.setItemDTOS(listItemsDTO);

        return result;

    }

    public Boolean existsByCoaId (Long cid, String uid, Long sobId){
        return repo.existsByCoaId(cid, sobId, Constants.ENTITY_ACTIVE);
    }

//    public Object ExportListCarryForward(Long cid, String uid, String attachment, MultipartFile file, String type) throws Exception {
//        attachment = attachment.replaceAll("[\\[\\]\\s]", "");
//            String[] parts = attachment.split(",");
//
//            List<Long> ids = Arrays.stream(parts)
//                    .map(Long::parseLong)
//                    .collect(Collectors.toList());
//
//            if (ids == null || ids.isEmpty()) {
//                throw new BusinessException("id-not-found");
//            }
//
//            var result = repo.findAllByIdsAndCompanyId(cid, ids);
//            var listSob = repo.findAllSobByCid(cid);
//
//            List<Map<String, Object>> modifiedResult = new ArrayList<>();
//
//            for (Map<String, Object> objectMap : result) {
//                Map<String, Object> modifiableMap = new HashMap<>(objectMap);
//
//                Object sobId = modifiableMap.get("sobId");
//
//                for (Map<String, Object> t : listSob) {
//                    Object id = t.get("id");
//
//                    if (id != null && sobId != null) {
//                        if (Long.valueOf(id.toString()).equals(Long.valueOf(sobId.toString()))) {
//                            modifiableMap.put("sobName", t.get("sob_code")+"-"+t.get("sob_name"));
//                            break;
//                        }
//                    }
//                }
//
//
//                Integer carryForwardStage = (Integer) modifiableMap.get("carryForwardStage");
//
//                if (carryForwardStage != null) {
//                    if (carryForwardStage.equals(3)) {
//                        modifiableMap.put("carryForwardStageTex", "Duyệt");
//                    } else if (carryForwardStage.equals(2)) {
//                        modifiableMap.put("carryForwardStageTex", "Chờ phê duyệt");
//                    } else if (carryForwardStage.equals(1)) {
//                        modifiableMap.put("carryForwardStageTex", "Nháp");
//                    }
//                    else if (carryForwardStage.equals(4)) {
//                        modifiableMap.put("carryForwardStageTex", "Từ chối");
//                    }
//                }
//
//
//                modifiedResult.add(modifiableMap);
//            }
//
//            for (int i = 0; i < result.size(); i++) {
//                result.set(i, modifiedResult.get(i));
//            }
//
//            Map<String, Object> listDataFieldsTemplate = new HashMap<>();
//
//            return listCarryForwardExport(cid, uid, file, listDataFieldsTemplate, result, type);
//        }


    public ResponseEntity listCarryForwardExport(Long cid, String uid, MultipartFile file, Map<String, Object> listDataFieldsTemplate, Object result, String type) throws Exception {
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
            Sheet sheet = workbook.getSheetAt(0); // Lấy sheet đầu tiên, bạn có thể thay đổi nếu cần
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

            // Ghi workbook đã cập nhật vào một ByteArrayOutputStream
            ByteArrayOutputStream updatedInputStream = new ByteArrayOutputStream();
            workbook.write(updatedInputStream);
            workbook.close();
            inputStream.close();

            // Đổi inputStream thành updatedInputStream
            inputStream = new ByteArrayInputStream(updatedInputStream.toByteArray());
        }

        List<Map<String, Object>> listResult = (List<Map<String, Object>>) result;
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

        listHeader.add(new ExcelHeader("carryForwardStageTex", ConstantsAccounting.getLocalisedText("carry-forward-stage-tex"), styleAlignLeft));
        listHeader.add(new ExcelHeader("carryForwardNumber", ConstantsAccounting.getLocalisedText("carry-forward-number"), styleAlignLeft));
        listHeader.add(new ExcelHeader("description", ConstantsAccounting.getLocalisedText("description"), styleAlignLeft));
        listHeader.add(new ExcelHeader("sobName", ConstantsAccounting.getLocalisedText("sob-name"), styleAlignLeft));
        listHeader.add(new ExcelHeader("postingDate", ConstantsAccounting.getLocalisedText("posting-date"), styleAlignLeft));
        listHeader.add(new ExcelHeader("docDate", ConstantsAccounting.getLocalisedText("doc-date"), styleAlignLeft));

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

        if(type.trim().equals("pdf")){
            processor.createTemplateToPdf(inputStream, excelSheets, byteArrayOutputStream);
        }
        else if(type.trim().equals("excel")){
            processor.createTemplate(inputStream, excelSheets, byteArrayOutputStream, SaveFormat.XLSX);
        }
        else {
            throw  new BusinessException(Constants.ValidationCode.type_not_found);
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        if(type.trim().equals("pdf")){
            headers.setContentDispositionFormData("attachment", "example.pdf");
        }
        else if(type.trim().equals("excel")){
            headers.setContentDispositionFormData("attachment", "example.xlsx");
        }
        return new ResponseEntity<>(byteArrayOutputStream.toByteArray(), headers, HttpStatus.OK);
    }

}
