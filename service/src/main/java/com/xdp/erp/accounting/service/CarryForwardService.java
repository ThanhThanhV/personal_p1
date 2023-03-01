package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ResultForwardDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.md.share.dto.CarryForwardDTO;
import com.xdp.erp.md.share.dto.CarryForwardItemDTO;
import com.xdp.erp.md.share.dto.TransactionHeaderDTO;
import com.xdp.erp.md.share.request.ApproveRequest;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.MapperUtils;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
@Transactional
@Log4j2
public class CarryForwardService {

    private final CarryForwardRepo repo;

    private final ErpMdModuleService erpMdModuleService;

    private final TransactionHeaderRepo transactionHeaderRepo;

    private final TransactionItemRepo transactionItemRepo;

    private final CarryForwardItemRepo carryForwardItemRepo;

    private final AccountHistoryRepo accountHistoryRepo;

    private final AccountHistoryService accountHistoryService;

    public CarryForwardService(CarryForwardRepo repo, ErpMdModuleService erpMdModuleService, TransactionHeaderRepo transactionHeaderRepo, TransactionItemRepo transactionItemRepo, CarryForwardItemRepo carryForwardItemRepo, AccountHistoryRepo accountHistoryRepo, AccountHistoryService accountHistoryService) {
        this.repo = repo;
        this.erpMdModuleService = erpMdModuleService;
        this.transactionHeaderRepo = transactionHeaderRepo;
        this.transactionItemRepo = transactionItemRepo;
        this.carryForwardItemRepo = carryForwardItemRepo;
        this.accountHistoryRepo = accountHistoryRepo;
        this.accountHistoryService = accountHistoryService;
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

        obj.setOrganizationId(salePerson.getOrganizationId());
        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj = repo.save(obj);

        var sequence = repo.countByCompanyIdAndIdLessThanEqual(cid, obj.getId());

        var carryForwardNumber = String.format("%010d", sequence);
        obj.setCarryForwardNumber(carryForwardNumber);

        obj = repo.save(obj);

        return obj.toDTO();

    }

    public List<CarryForwardItemDTO> createCarryForwardItem(Long cid, String uid, List<CarryForwardItemDTO> request) {

        var result = new ArrayList<CarryForwardItemDTO>();

        var carryForward = repo.findByCompanyIdAndIdAndStatus(cid, request.get(0).getCarryForwardId(), Constants.ENTITY_ACTIVE).orElse(new CarryForward());

        if (carryForward.isNew()){
            throw new EntityNotFoundException(CarryForward.class, request.get(0).getCarryForwardId());
        }

        if (request.size() > 0) {
            for (var requestItem : request) {

                var obj = CarryForwardItem.of(cid, uid, requestItem);

                obj.setCompanyId(cid);
                obj.setCreateBy(uid);
                obj.setUpdateBy(uid);
                obj.setStatus(Constants.ENTITY_ACTIVE);

                var historyResult = accountHistoryService.updateAmount(cid, carryForward.getOrganizationId(), requestItem.getAccountIdSender(), requestItem.getAccountIdReceiver(), carryForward.getPeriodId());

                obj.setLocalAmount((BigDecimal) historyResult.get("amountForward"));

                obj = carryForwardItemRepo.save(obj);
                result.add(obj.toDTO());
            }
        }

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
        obj.setStatus(Constants.ENTITY_ACTIVE);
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


    public List<TransactionHeaderDTO> changeStage(Long cid, String uid, ApproveRequest request) {

        var result = new ArrayList<TransactionHeaderDTO>();

        CarryForward carryForward = repo.findByCompanyIdAndIdAndStatus(cid, request.getHeaderId(), Constants.ENTITY_ACTIVE).orElse(new CarryForward());

        if (request.getStage() != carryForward.getCarryForwardStage()) {

            if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {

                carryForward.setCarryForwardStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());

                var listItems = carryForwardItemRepo.findByCompanyIdAndCarryForwardIdAndStatus(cid, carryForward.getId(), Constants.ENTITY_ACTIVE);

                for (var item : listItems) {

                    var headerDTO = new TransactionHeaderDTO();
                    MapperUtils.copyWithoutAudit(carryForward.toDTO(), headerDTO);

                    TransactionHeader header = TransactionHeader.of(cid, uid, headerDTO);


                    header.setDocDate(carryForward.getDocDate());
                    header.setPostingDate(carryForward.getPostingDate());
                    header.setTransType(Constants.TRANS_TYPE_CARRY_FORWARD);
                    header.setReferenceId(carryForward.getId());
                    header.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
                    header.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
                    header.setSaleApproveUid(uid);
                    header.setCompanyId(cid);
                    header.setCreateBy(uid);
                    header.setUpdateBy(uid);
                    header.setStatus(Constants.ENTITY_ACTIVE);

                    header = transactionHeaderRepo.save(header);

                    var sequence = transactionHeaderRepo.countByCompanyIdAndIdLessThanEqual(cid, header.getId());

                    var documentNumber = String.format("%010d", sequence);

                    header.setDocumentNumber(documentNumber);
                    header.setSequence(sequence);

                    header = transactionHeaderRepo.save(header);
                    result.add(header.toDTO());


                    // create transaction item

                    var accountIds = new ArrayList<Long>();
                    accountIds.add(item.getAccountIdReceiver());
                    accountIds.add(item.getAccountIdSender());

                    var accountReceiverHistory = accountHistoryRepo.findByCompanyIdAndAccountIdAndOrganizationIdAndPeriodIdAndStatus(cid, item.getAccountIdReceiver(), header.getOrganizationId(), header.getPeriodId(), Constants.ENTITY_ACTIVE);

                    TransactionItem itemReceiver = new TransactionItem();
                    itemReceiver.setTransactionHeaderId(header.getId());
                    itemReceiver.setRecordType(Constants.TRANSACTION_RECORD_TYPE_HOLD);
                    itemReceiver.setAccountId(item.getAccountIdReceiver());
                    itemReceiver.setDescription(item.getDescription());
                    itemReceiver.setAccountForwardType(item.getAccountForwardType());
                    itemReceiver.setCompanyId(cid);
                    itemReceiver.setCreateBy(uid);
                    itemReceiver.setUpdateBy(uid);
                    itemReceiver.setStatus(Constants.ENTITY_ACTIVE);


                    TransactionItem itemSender = new TransactionItem();
                    itemSender.setTransactionHeaderId(header.getId());
                    itemSender.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                    itemSender.setAccountId(item.getAccountIdSender());
                    itemSender.setDescription(item.getDescription());
                    itemSender.setAccountForwardType(item.getAccountForwardType());
                    itemSender.setCompanyId(cid);
                    itemSender.setCreateBy(uid);
                    itemSender.setUpdateBy(uid);
                    itemSender.setStatus(Constants.ENTITY_ACTIVE);

                    transactionItemRepo.save(itemReceiver);
                    transactionItemRepo.save(itemSender);


                }


            } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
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

    public Page<Map<String, Object>> search(Long cid, String uid, String search, Date fromDate, Date toDate, Pageable pageable) {

        if (toDate != null) {
            Calendar c = Calendar.getInstance();
            c.setTime(toDate);
            c.add(Calendar.DATE, 1);
            toDate = c.getTime();
        }

        var result = repo.search(cid, search, fromDate, toDate, pageable);

        return result;
    }

    public ResultForwardDTO listItemsById(Long cid, Long id){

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
