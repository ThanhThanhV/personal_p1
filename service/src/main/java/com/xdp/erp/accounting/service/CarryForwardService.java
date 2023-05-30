package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ResultForwardDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.CreateCarryForwardDTO;
import com.xdp.erp.md.share.dto.*;
import com.xdp.erp.md.share.request.ApproveRequest;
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
import static io.vertx.core.http.HttpHeaders.set;

@Service
@Transactional
@Log4j2
public class CarryForwardService {

    private final CarryForwardRepo repo;

    private final ErpMdModuleService erpMdModuleService;

    private final GlTransHeaderRepo glTransHeaderRepo;

    private final GlTransDetailsRepo glTransDetailsRepo;

    private final CarryForwardItemRepo carryForwardItemRepo;

    private final AccountHistoryRepo accountHistoryRepo;

    private final CFEndBalanceRepo cfEndBalanceRepo;

    private final CreateInvoiceFormatService createInvoiceFormatService;

    public CarryForwardService(CarryForwardRepo repo, ErpMdModuleService erpMdModuleService, GlTransHeaderRepo glTransHeaderRepo, GlTransDetailsRepo glTransDetailsRepo, CarryForwardItemRepo carryForwardItemRepo, AccountHistoryRepo accountHistoryRepo, CFEndBalanceRepo cfEndBalanceRepo, CreateInvoiceFormatService createInvoiceFormatService) {
        this.repo = repo;
        this.erpMdModuleService = erpMdModuleService;
        this.glTransHeaderRepo = glTransHeaderRepo;
        this.glTransDetailsRepo = glTransDetailsRepo;
        this.carryForwardItemRepo = carryForwardItemRepo;
        this.accountHistoryRepo = accountHistoryRepo;
        this.cfEndBalanceRepo = cfEndBalanceRepo;
        this.createInvoiceFormatService = createInvoiceFormatService;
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

        if (request.getCarryForwardStage() == null) {
            obj.setCarryForwardStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        } else {
            obj.setCarryForwardStage(request.getCarryForwardStage());
        }

        if (obj.getCarryForwardStage() == Constants.TRANSACTION_HEADER_STATUS.draft.v()){
            var listCarryForward = repo.findByCompanyIdAndStatus(cid, Constants.ENTITY_ACTIVE);
            if (!listCarryForward.isEmpty()) {
                var listPeriod = erpMdModuleService.getPeriodByFiscalYearId(cid, uid, obj.getFiscalYearId());
                for (CarryForward carryForward : listCarryForward){
                    if (carryForward.getFiscalYearId().equals(obj.getFiscalYearId()) && carryForward.getSobId().equals(obj.getSobId()) &&
                            (carryForward.getCarryForwardStage().equals((1)) || carryForward.getCarryForwardStage().equals(2))){
                        if (listPeriod.size() > 0){
                            CarryForward finalObj = obj;
                            var listFromPeriod = listPeriod.stream().filter(x ->
                                    x.getId().equals(finalObj.getFromPeriodId()))
                                    .findFirst();

                            var listToPeriod = listPeriod.stream().filter(x ->
                                    x.getId().equals(finalObj.getToPeriodId()))
                                    .findFirst();

                            var listFromPeriodIdRepo = listPeriod.stream().filter(x ->
                                    x.getId().equals(carryForward.getFromPeriodId()))
                                    .findFirst();

                            var listToPeriodIdRepo = listPeriod.stream().filter(x ->
                                    x.getId().equals(carryForward.getToPeriodId()))
                                    .findFirst();

                            ExtendPeriodDTO fromPeriod = listFromPeriod.orElse(null);
                            ExtendPeriodDTO toPeriod = listToPeriod.orElse(null);
                            ExtendPeriodDTO fromPeriodRepo = listFromPeriodIdRepo.orElse(null);
                            ExtendPeriodDTO toPeriodRepo = listToPeriodIdRepo.orElse(null);
                            if (fromPeriod != null && toPeriod != null && fromPeriodRepo != null && toPeriodRepo != null &&
                                    fromPeriod.getStartDate().compareTo(fromPeriodRepo.getStartDate()) >= 0 &&
                                toPeriod.getEndDate().compareTo(toPeriodRepo.getEndDate()) <= 0){
                                throw new BusinessException(errorMessage("carry-forward-exist"));
                            }
                        }
                    }
                }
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
                obj.setUpdateBy(uid);
                obj.setStatus(Constants.ENTITY_ACTIVE);

//                var historyResult = accountHistoryService.updateAmount(cid, carryForward.getOrganizationId(), requestItem.getAccountIdSender(), requestItem.getAccountIdReceiver(), carryForward.getPeriodId());
//
//                obj.setLocalAmount((BigDecimal) historyResult.get("amountForward"));
//                obj.setLastEndBalanceReceiver((BigDecimal) historyResult.get("lastEndBalanceReceiver"));
//                obj.setLastEndBalanceSender((BigDecimal) historyResult.get("lastEndBalanceSender"));

                obj = carryForwardItemRepo.save(obj);
                resultItems.add(obj.toDTO());
            }
        }

        result.setItemDTOS(resultItems);

        //check accountHistory

        var listAccountId = new HashSet<Long>();

        for (var cfDTO : resultItems) {
            listAccountId.add(cfDTO.getAccountIdSender());
            listAccountId.add(cfDTO.getAccountIdReceiver());
        }

        for (Long accountId : new ArrayList<>(listAccountId)) {

            var accountHistory = accountHistoryRepo.findByCompanyIdAndAccountIdAndPeriodIdAndStatus(cid, accountId, carryForward.getToPeriodId(), Constants.ENTITY_ACTIVE).orElse(new AccountHistory());

            if (accountHistory.isNew()) {

                accountHistory.setCreateBy(uid);
                accountHistory.setUpdateBy(uid);
                accountHistory.setCompanyId(cid);
                accountHistory.setAccountId(accountId);
                accountHistory.setPeriodId(carryForward.getToPeriodId());


                accountHistory.setCreditAmount(BigDecimal.ZERO);
                accountHistory.setDebitAmount(BigDecimal.ZERO);
                accountHistory.setPtdCreditBalance(BigDecimal.ZERO);
                accountHistory.setPtdDebitBalance(BigDecimal.ZERO);

                var endBalance = ((accountHistory.getPtdCreditBalance().add(accountHistory.getPtdDebitBalance())).add(accountHistory.getDebitAmount())).subtract(BigDecimal.valueOf(Math.abs(Double.parseDouble(accountHistory.getCreditAmount().toString()))));

                accountHistory.setEndBalance(endBalance);
                accountHistoryRepo.save(accountHistory);

            }
        }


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

//        valid(cid, request);
        CarryForward obj = repo.findByCompanyIdAndIdAndStatus(cid, id, Constants.ENTITY_ACTIVE).orElseThrow(() -> new EntityNotFoundException(CarryForward.class, id));

        if (obj.getCarryForwardStage().equals(Constants.TRANSACTION_HEADER_STATUS.draft.v())) {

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
                changeStage(cid, uid, request);
            }

            return "success";
        }

        return "nothing change";


    }


    public List<GlTransHeaderDTO> changeStage(Long cid, String uid, ApproveRequest request) {

        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);

        var result = new ArrayList<GlTransHeaderDTO>();

        CarryForward carryForward = repo.findByCompanyIdAndIdAndStatus(cid, request.getHeaderId(), Constants.ENTITY_ACTIVE).orElse(new CarryForward());

        if (!request.getStage().equals(carryForward.getCarryForwardStage())) {

            if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {

                carryForward.setCarryForwardStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());

                //update accountHistory

                var listAccountHistory = accountHistoryRepo.findByCompanyIdAndPeriodIdAndStatus(cid, carryForward.getToPeriodId(), Constants.ENTITY_ACTIVE);

                var listCFEndBalance = cfEndBalanceRepo.findByCompanyIdAndCarryForwardIdAndStatus(cid, carryForward.getId(), Constants.ENTITY_ACTIVE);

                for (var item : listCFEndBalance) {

                    var accountHistory = listAccountHistory.stream().filter(x -> x.getAccountId().equals(item.getAccountId())).findFirst().orElse(new AccountHistory());


                    if (!accountHistory.isNew()) {
                        accountHistory.setEndBalance(item.getEndBalance());
                        accountHistory.setUpdateBy(uid);

                        accountHistoryRepo.save(accountHistory);
                    }

                }

                //create transactionHeader
                var listItems = carryForwardItemRepo.findByCompanyIdAndCarryForwardIdAndStatus(cid, carryForward.getId(), Constants.ENTITY_ACTIVE);
                Set<Integer> listSequenceSet = new TreeSet<Integer>();
                if (listItems.size() > 0) {
                    for (var item : listItems) {
                        listSequenceSet.add(item.getSequence());
                    }
                } else {
                    throw new BusinessException(errorMessage("Item-not-found"));
                }
                List<Integer> listSequence = new ArrayList<Integer>(listSequenceSet);
                Collections.sort(listSequence);

                for (Integer sequence : listSequence) {
                    var headerDTO = new GlTransHeaderDTO();

                    MapperUtils.copyWithoutAudit(carryForward.toDTO(), headerDTO);
                    GlTransHeader header = GlTransHeader.of(cid, uid, headerDTO);

                    if (carryForward.getTransactionTypeId() != null) {
                        header.setTransactionTypeId(carryForward.getTransactionTypeId());
                    }

                    header.setApprovedDate(new Date());
                    header.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
                    header.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
                    header.setApprovedBy(salePersonDTO.getId());
                    header.setReferenceDocument(carryForward.getCarryForwardNumber());
                    header.setCompanyId(cid);
                    header.setCreateBy(uid);
                    header.setUpdateBy(uid);
                    header.setStatus(Constants.ENTITY_ACTIVE);
                    header.setExchangeRate(BigDecimal.ONE);

                    header.setFuncId(carryForward.getId());
                    header.setFuncType(Constants.FUNC_TYPE.carry_forward.v());

                    header = glTransHeaderRepo.save(header);

                    var documentType = erpMdModuleService.getDocumentTypeById(cid, uid, header.getDocumentTypeId());
                    var invoiceFormatLog = createInvoiceFormatService.create(cid, uid, header.getId(), documentType.getInvoiceFormatId());
                    header.setDocumentNumber(invoiceFormatLog.getNumberRange());
                    header = glTransHeaderRepo.save(header);
                    result.add(header.toDTO());

                    // create transaction item
                    var listItemInSeq = carryForwardItemRepo.findByCompanyIdAndAndCarryForwardIdAndSequenceAndStatus(cid, carryForward.getId(), sequence, Constants.ENTITY_ACTIVE);
                    BigDecimal totalLocalAmount = new BigDecimal("0.00");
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

                    if (totalLocalAmount.compareTo(BigDecimal.ZERO) != 0) {
                        for (int i = 0; i < listItemInSeq.size(); i++) {
                            if (i == 0) {
                                GlTransDetails item = new GlTransDetails();
                                item.setGlTransHeaderId(header.getId());
                                item.setDescription(listItemInSeq.get(i).getDescription());
                                item.setCompanyId(cid);
                                item.setCreateBy(uid);
                                item.setUpdateBy(uid);
                                item.setStatus(Constants.ENTITY_ACTIVE);
                                item.setLocalAmount(totalLocalAmount.multiply(BigDecimal.valueOf(-1)));
                                item.setTransactionAmount(item.getLocalAmount().divide(header.getExchangeRate()));
                                item.setAccountId(listItemInSeq.get(i).getAccountIdReceiver());
                                if (totalLocalAmount.compareTo(BigDecimal.ZERO) > 0) {
                                    item.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                                } else {
                                    item.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                                }
                                glTransDetailsRepo.save(item);
                            }
                            if (listItemInSeq.get(i).getLocalAmount() == null || listItemInSeq.get(i).getLocalAmount().compareTo(BigDecimal.ZERO) == 0) {
                                continue;
                            }
                            GlTransDetails item = new GlTransDetails();
                            item.setGlTransHeaderId(header.getId());
                            item.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                            item.setDescription(listItemInSeq.get(i).getDescription());
                            item.setCompanyId(cid);
                            item.setCreateBy(uid);
                            item.setUpdateBy(uid);
                            item.setStatus(Constants.ENTITY_ACTIVE);
                            item.setLocalAmount(listItemInSeq.get(i).getLocalAmount());
                            item.setTransactionAmount(item.getLocalAmount().divide(header.getExchangeRate()));
                            item.setAccountId(listItemInSeq.get(i).getAccountIdSender());
                            if (listItemInSeq.get(i).getLocalAmount().compareTo(BigDecimal.ZERO) > 0) {
                                item.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                            } else {
                                item.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                            }
                            glTransDetailsRepo.save(item);
                        }
                    }
                    else {
                        glTransHeaderRepo.delete(header);
                        result.remove(result.size() - 1);
                    }
                }
//                for (var item : listItems) {
//
//                    if(item.getLocalAmount() == null || item.getLocalAmount().compareTo(BigDecimal.ZERO) == 0){
//                        continue;
//                    }
//
//                    var headerDTO = new GlTransHeaderDTO();
//                    MapperUtils.copyWithoutAudit(carryForward.toDTO(), headerDTO);
//
//                    GlTransHeader header = GlTransHeader.of(cid, uid, headerDTO);
//
//                    if (carryForward.getTransactionTypeId() != null) {
//                        header.setTransactionTypeId(carryForward.getTransactionTypeId());
//                    }
//
//                    header.setDocDate(carryForward.getDocDate());
//                    header.setPostingDate(carryForward.getPostingDate());
//                    header.setApprovedDate(new Date());
//                    header.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
//                    header.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
//                    header.setApprovedBy(salePersonDTO.getId());
//                    header.setCompanyId(cid);
//                    header.setCreateBy(uid);
//                    header.setUpdateBy(uid);
//                    header.setStatus(Constants.ENTITY_ACTIVE);
//
//                    header.setFuncId(carryForward.getId());
//                    header.setFuncType(Constants.FUNC_TYPE.carry_forward.v());
//
//                    header = glTransHeaderRepo.save(header);
//
//                    var sequence = glTransHeaderRepo.countByCompanyIdAndIdLessThanEqual(cid, header.getId());
//
//                    var documentNumber = String.format("%010d", sequence);
//
//                    header.setDocumentNumber(documentNumber);
//
//                    header = glTransHeaderRepo.save(header);
//                    result.add(header.toDTO());
//
//
//                    // create transaction item
//
////                    var accountIds = new ArrayList<Long>();
////                    accountIds.add(item.getAccountIdReceiver());
////                    accountIds.add(item.getAccountIdSender());
//
//
//                    GlTransDetails itemCredit = new GlTransDetails(); //Cos
//                    itemCredit.setGlTransHeaderId(header.getId());
//                    itemCredit.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
//                    itemCredit.setDescription(item.getDescription());
//                    itemCredit.setCompanyId(cid);
//                    itemCredit.setCreateBy(uid);
//                    itemCredit.setUpdateBy(uid);
//                    itemCredit.setStatus(Constants.ENTITY_ACTIVE);
//
//
//                    GlTransDetails itemDebit = new GlTransDetails(); //nowj
//                    itemDebit.setGlTransHeaderId(header.getId());
//                    itemDebit.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
//                    itemDebit.setDescription(item.getDescription());
//                    itemDebit.setCompanyId(cid);
//                    itemDebit.setCreateBy(uid);
//                    itemDebit.setUpdateBy(uid);
//                    itemDebit.setStatus(Constants.ENTITY_ACTIVE);
//
//                    if (item.getLocalAmount() != null && item.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
//
//                        itemCredit.setLocalAmount(item.getLocalAmount());
//                        itemDebit.setLocalAmount(item.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
//
//                        if (item.getLocalAmount().compareTo(BigDecimal.ZERO) > 0) {
//                            itemCredit.setAccountId(item.getAccountIdSender());
//                            itemDebit.setAccountId(item.getAccountIdReceiver());
//
//                        } else {
//                            itemCredit.setAccountId(item.getAccountIdReceiver());
//                            itemDebit.setAccountId(item.getAccountIdSender());
//                        }
//
//                    } else {
//                        itemCredit.setAccountId(item.getAccountIdSender());
//                        itemDebit.setAccountId(item.getAccountIdReceiver());
//                        itemCredit.setLocalAmount(BigDecimal.ZERO);
//                        itemDebit.setLocalAmount(BigDecimal.ZERO);
//                    }
//
//                    glTransDetailsRepo.save(itemCredit);
//                    glTransDetailsRepo.save(itemDebit);
//                }
            }
            else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
                carryForward.setCarryForwardStage(Constants.TRANSACTION_HEADER_STATUS.reject.v());
            } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
                carryForward.setCarryForwardStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
            }

            carryForward.setUpdateBy(uid);
            repo.save(carryForward);

            return result;
        }

        return null;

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
}
