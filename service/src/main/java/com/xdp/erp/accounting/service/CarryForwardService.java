package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ResultForwardDTO;
import com.xdp.erp.accounting.dto.oldMd.GlTransDetailsDTO;
import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.model.CarryForward;
import com.xdp.erp.accounting.model.CarryForwardItem;
import com.xdp.erp.accounting.repo.AccountHistoryRepo;
import com.xdp.erp.accounting.repo.CarryForwardItemRepo;
import com.xdp.erp.accounting.repo.CarryForwardRepo;
import com.xdp.erp.accounting.request.CreateCarryForwardDTO;
import com.xdp.erp.accounting.request.oldMd.ApproveRequest;
import com.xdp.erp.accounting.request.oldMd.CreateGlTransHeader;
import com.xdp.erp.md.share.dto.CarryForwardDTO;
import com.xdp.erp.md.share.dto.CarryForwardItemDTO;
import com.xdp.erp.md.share.dto.ExchangeRateDTO;
import com.xdp.erp.md.share.dto.TransactionTypeDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.MapperUtils;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@Transactional
@Log4j2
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
                throw new BusinessException("carry-forward-exist");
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
        if (!listPeriodId.isEmpty() && listPeriodId.indexOf(obj.getPeriodId()) > 0) {
            Long beforePeriodId = listPeriodId.get(listPeriodId.indexOf(obj.getPeriodId()) - 1);
            var cfBefore = repo.validCFApproved(cid, beforePeriodId, obj.getSobId());
            if (cfBefore.size() == 0) {
                throw new BusinessException(errorMessage("before-period-has-not-been-approved"));
            }
        }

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
        List<TransactionTypeDTO> transactionTypeDTOS = erpMdModuleService.getTransactionTypeBySobId(cid, uid, request.getSobId());
        if (transactionTypeDTOS.stream().noneMatch(t -> t.getId().equals(request.getTransactionTypeId()))) {
            throw new BusinessException(errorMessage("transaction-type-not-found-in-sob"));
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
            throw new EntityNotFoundException(CarryForward.class, request.getId());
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
            throw new EntityNotFoundException(CarryForward.class, carryForwardId);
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
                throw new BusinessException("cant find account receiver");
            }

            var accountSender = listAccountRef.stream().filter(x -> x.getAccountType().equals(Constants.ACC_FORWARD_TYPE_SENDER)).collect(Collectors.toList());

            if (accountSender.size() == 0) {
                throw new BusinessException("cant find account sender");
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
        CarryForward obj = repo.findByCompanyIdAndIdAndStatus(cid, id, Constants.ENTITY_ACTIVE).orElseThrow(() -> new EntityNotFoundException(AccountHistory.class, id));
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
        CarryForward obj = repo.findByCompanyIdAndIdAndStatus(cid, id, Constants.ENTITY_ACTIVE).orElseThrow(() -> new EntityNotFoundException(CarryForward.class, id));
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
                .orElseThrow(() -> new BusinessException(errorMessage("Item-not-found")));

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
                    throw new BusinessException(errorMessage("carryforward-item-not-found"));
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
                        throw new BusinessException(errorMessage("item-not-found"));
                    }

                    if (totalLocalAmount.compareTo(BigDecimal.ZERO) == 0) {
                        continue;
                    }

                    var createGlTransHeader = new CreateGlTransHeader();
                    createGlTransHeader.setCreateBy(uid);
                    createGlTransHeader.setUpdateBy(uid);
                    createGlTransHeader.setStatus(Constants.ENTITY_ACTIVE);
                    createGlTransHeader.setApprovedBy(uid);
                    createGlTransHeader.setApprovedDate(new Date());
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

                    var documentType = erpMdModuleService.getDocumentTypeById(cid, uid, createGlTransHeader.getDocumentTypeId());
                    createGlTransHeader.setInvoiceFormatId(documentType.getInvoiceFormatId());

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
                                detailReceiver.setLocalAmount(totalLocalAmount.abs());
                                detailReceiver.setTransactionAmount(detailReceiver.getLocalAmount().divide(createGlTransHeader.getExchangeRate()));
                            } else if (totalLocalAmount.compareTo(BigDecimal.ZERO) < 0) {
                                detailReceiver.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                                detailReceiver.setLocalAmount(totalLocalAmount.abs());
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
                            detailSender.setLocalAmount(listItemInSeq.get(i).getLocalAmount().abs());
                            detailSender.setTransactionAmount(detailSender.getLocalAmount().divide(createGlTransHeader.getExchangeRate()));
                        } else if (totalLocalAmount.compareTo(BigDecimal.ZERO) < 0) {
                            detailSender.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                            detailSender.setLocalAmount(listItemInSeq.get(i).getLocalAmount().abs());
                            detailSender.setTransactionAmount(detailSender.getLocalAmount().divide(createGlTransHeader.getExchangeRate()));
                        }
                        detailSender.setAccountId(listItemInSeq.get(i).getAccountIdSender());
                        detailSender.setDescription(listItemInSeq.get(i).getDescription());
                        detailSender.setReferenceItemId(items.get(0).getId());
                        items.add(detailSender);
                    }
                    createGlTransHeader.setItems(items);
                    var resultGl = glTransHeaderService.createGeneralLedger(cid, uid, createGlTransHeader);
                }
            } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
                carryForward.setCarryForwardStage(Constants.TRANSACTION_HEADER_STATUS.reject.v());
            } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
                var listItems = carryForwardItemRepo.findByCompanyIdAndCarryForwardIdAndStatus(cid, carryForward.getId(), Constants.ENTITY_ACTIVE);
                if (listItems.isEmpty()) {
                    throw new BusinessException(errorMessage("carryforward-item-not-found"));
                }
                carryForward.setCarryForwardStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
            }

            carryForward.setUpdateBy(uid);
            carryForward.setApprovedBy(uid);
            carryForward.setApprovedDate(new Date());
            var result = repo.save(carryForward);

            return result.toDTO();
        }

        return carryForward.toDTO();

    }

    public CarryForwardDTO changeStageCarryForward(Long cid, String uid, ApproveRequest request) {

        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);

        CarryForward carryForward = repo.findByCompanyIdAndIdAndStatus(cid, request.getHeaderId(), Constants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException(errorMessage("Item-not-found")));

        if (!request.getStage().equals(carryForward.getCarryForwardStage())) {

            if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {

                carryForward.setCarryForwardStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());

                ExchangeRateDTO baseExchangeRate = erpMdModuleService.getBaseExchangeRate(cid, uid);
                //create transactionHeader
                var listItems = carryForwardItemRepo.findByCompanyIdAndCarryForwardIdAndStatusOrderBySequenceAsc(cid, carryForward.getId(), Constants.ENTITY_ACTIVE);

                if (listItems.size() > 0) {
                    Map<Integer, List<GlTransDetailsDTO>> listMapItems = new HashMap<>();

                    for (var item : listItems) {
                        List<GlTransDetailsDTO> items = new ArrayList<>();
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

                        if(listMapItems.containsKey(item.getSequence())) {
                            List<GlTransDetailsDTO> dtoList = listMapItems.get(item.getSequence());
                            dtoList.addAll(items);
                            listMapItems.put(item.getSequence(), dtoList);
                        }
                        else {
                            listMapItems.put(item.getSequence(), items);
                        }
                    }

                    listMapItems.forEach((sequence, items) -> {
                        var createGlTransHeader = new CreateGlTransHeader();
                        createGlTransHeader.setCreateBy(uid);
                        createGlTransHeader.setUpdateBy(uid);
                        createGlTransHeader.setStatus(Constants.ENTITY_ACTIVE);
                        createGlTransHeader.setApprovedBy(uid);
                        createGlTransHeader.setApprovedDate(new Date());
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
                        var documentType = erpMdModuleService.getDocumentTypeById(cid, uid, createGlTransHeader.getDocumentTypeId());
                        createGlTransHeader.setInvoiceFormatId(documentType.getInvoiceFormatId());
                        createGlTransHeader.setItems(items);
                        glTransHeaderService.createGeneralLedger(cid, uid, createGlTransHeader);
                    });

                } else {
                    throw new BusinessException(errorMessage("carryforward-item-not-found"));
                }
            } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
                carryForward.setCarryForwardStage(Constants.TRANSACTION_HEADER_STATUS.reject.v());
            } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
                var listItems = carryForwardItemRepo.findByCompanyIdAndCarryForwardIdAndStatus(cid, carryForward.getId(), Constants.ENTITY_ACTIVE);
                if (listItems.isEmpty()) {
                    throw new BusinessException(errorMessage("carryforward-item-not-found"));
                }
                carryForward.setCarryForwardStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
            }

            carryForward.setUpdateBy(uid);
            carryForward.setApprovedBy(uid);
            carryForward.setApprovedDate(new Date());
            var result = repo.save(carryForward);

            return result.toDTO();
        }

        return carryForward.toDTO();

    }


    public Page<Map<String, Object>> search(Long cid, String uid, String search, String carryForwardStages, Date fromDate, Date toDate, Pageable pageable) {

        if (toDate != null) {
            Calendar c = Calendar.getInstance();
            c.setTime(toDate);
            c.add(Calendar.DATE, 1);
            toDate = c.getTime();
        }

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
}
