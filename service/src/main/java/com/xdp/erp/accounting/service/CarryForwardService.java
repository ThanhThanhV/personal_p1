package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.model.AccountHistory;
import com.xdp.erp.accounting.model.CarryForward;
import com.xdp.erp.accounting.model.TransactionHeader;
import com.xdp.erp.accounting.model.TransactionItem;
import com.xdp.erp.accounting.repo.CarryForwardRepo;
import com.xdp.erp.accounting.repo.TransactionHeaderRepo;
import com.xdp.erp.accounting.repo.TransactionItemRepo;
import com.xdp.erp.md.share.dto.AccountHistoryDTO;
import com.xdp.erp.md.share.dto.CarryForwardDTO;
import com.xdp.erp.md.share.dto.TransactionHeaderDTO;
import com.xdp.erp.md.share.request.ApproveTransactionRequest;
import com.xdp.erp.md.share.request.CreateTransTypeForward;
import com.xdp.erp.md.share.request.CreateTransactionHeader;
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

    public CarryForwardService(CarryForwardRepo repo, ErpMdModuleService erpMdModuleService, TransactionHeaderRepo transactionHeaderRepo, TransactionItemRepo transactionItemRepo) {
        this.repo = repo;
        this.erpMdModuleService = erpMdModuleService;
        this.transactionHeaderRepo = transactionHeaderRepo;
        this.transactionItemRepo = transactionItemRepo;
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


        if (request.getCarryForwardStage() == null) {
            obj.setCarryForwardStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        } else {
            obj.setCarryForwardStage(request.getCarryForwardStage());
        }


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

    public List<TransactionHeaderDTO> createTransTypeForward(Long cid, String uid, CreateTransTypeForward request) {

        var result = new ArrayList<TransactionHeaderDTO>();

        if (request.getItems().size() > 0) {

//            var listAccountByType = erpMdModuleService.listAccountIds(cid, uid, "1,2,3"); //type of account
//
//            var listAccountIdType1 = new ArrayList<Long>();
//            var listAccountIdType2 = new ArrayList<Long>();
//            var listAccountIdType3 = new ArrayList<Long>();

//            for (var accountDTO : listAccountByType) {
//
//                if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_REVENUE_COST)) {
//                    listAccountIdType1.add(accountDTO.getId());
//                }
//
//                if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_BALANCE_SHEET)) {
//                    listAccountIdType2.add(accountDTO.getId());
//                }
//
//                if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_EXPENSE_ITEM)) {
//                    listAccountIdType3.add(accountDTO.getId());
//                }
//
//            }

            for (var requestItem : request.getItems()) {

                // create transaction header

                var headerDTO = new TransactionHeaderDTO();
                MapperUtils.copyWithoutAudit(request.getCarryForwardDTO(), headerDTO);

                TransactionHeader obj = TransactionHeader.of(cid, uid, headerDTO);

                obj.setTransType(Constants.TRANS_TYPE_CARRY_FORWARD);
                obj.setReferenceId(request.getCarryForwardDTO().getId());
                obj.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
                obj.setTransactionStage(request.getCarryForwardDTO().getCarryForwardStage());
                obj.setCompanyId(cid);
                obj.setCreateBy(uid);
                obj.setUpdateBy(uid);
                obj.setStatus(Constants.ENTITY_ACTIVE);

                obj = transactionHeaderRepo.save(obj);

                var sequence = transactionHeaderRepo.countByCompanyIdAndIdLessThanEqual(cid, obj.getId());

                var documentNumber = String.format("%010d", sequence);

                obj.setDocumentNumber(documentNumber);
                obj.setSequence(sequence);

                result.add(obj.toDTO());

                // create transaction item

                TransactionItem itemReceiver = new TransactionItem();
                itemReceiver.setTransactionHeaderId(obj.getId());
                itemReceiver.setRecordType(Constants.TRANSACTION_RECORD_TYPE_HOLD);
                itemReceiver.setAccountId(requestItem.getAccountIdReceiver());
                itemReceiver.setDescription(requestItem.getDescription());
                itemReceiver.setAccountForwardType(requestItem.getAccountForwardType());
                itemReceiver.setCompanyId(cid);
                itemReceiver.setCreateBy(uid);
                itemReceiver.setUpdateBy(uid);
                itemReceiver.setStatus(Constants.ENTITY_ACTIVE);


                TransactionItem itemSender = new TransactionItem();
                itemSender.setTransactionHeaderId(obj.getId());
                itemSender.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                itemSender.setAccountId(requestItem.getAccountIdSender());
                itemSender.setDescription(requestItem.getDescription());
                itemSender.setAccountForwardType(requestItem.getAccountForwardType());
                itemSender.setCompanyId(cid);
                itemSender.setCreateBy(uid);
                itemSender.setUpdateBy(uid);
                itemSender.setStatus(Constants.ENTITY_ACTIVE);

                transactionItemRepo.save(itemReceiver);
                transactionItemRepo.save(itemSender);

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

            obj.setTransactionDate(request.getTransactionDate());
            obj.setAccountingDate(request.getAccountingDate());
            obj.setDescription(request.getDescription());


        } else if (obj.getCarryForwardStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v()) || obj.getCarryForwardStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
            obj.setDescription(request.getDescription());

        }

        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj = repo.save(obj);


        return obj.toDTO();
    }

//    public List<CarryForwardDTO> massChangeStage(Long cid, String uid, List<ApproveTransactionRequest> items) {
//        var result = new ArrayList<CarryForwardDTO>();
//
//        for (ApproveTransactionRequest item : items) {
//            var transactionHeader = changeStage(cid, uid, item);
//            result.add(transactionHeader);
//        }
//
//        return result;
//    }


//    public CarryForwardDTO changeStage(Long cid, String uid, ApproveTransactionRequest request) {
//
//        var carryForward = repo.findByCompanyIdAndIdAndStatus(cid, request.getTransactionHeaderId(), Constants.ENTITY_ACTIVE).orElse(new CarryForward());
//
//        if (request.getTransactionHeaderStage() != carryForward.getCarryForwardStage()) {
//
//            if (request.getTransactionHeaderStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
//
//                carryForward.setCarryForwardStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
//
//                //update AccountHistory
//
//                var listTransactionItem = transactionItemRepo.findAllByCompanyIdAndTransactionHeaderIdAndStatus(cid, request.getTransactionHeaderId(), Constants.ENTITY_ACTIVE);
//
//                for (var item : listTransactionItem) {
//
//                    AccountHistoryDTO dto = new AccountHistoryDTO();
//                    dto.setAccountId(item.getAccountId());
//                    dto.setPeriodId(transactionHeader.getPeriodId());
//                    dto.setOrganizationId(transactionHeader.getOrganizationId());
//
//                    if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
//                        dto.setDebitAmount(item.getOriginalAmount());
//                        dto.setCreditAmount(BigDecimal.ZERO);
//                    }
//
//                    if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_HOLD)) {
//                        dto.setCreditAmount(item.getOriginalAmount());
//                        dto.setDebitAmount(BigDecimal.ZERO);
//                    }
//
//                    accountHistoryService.create(cid, uid, dto);
//                }
//
//
//            } else if (request.getTransactionHeaderStage().equals(Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
//                transactionHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.reject.v());
//            }
//
//            transactionHeader.setUpdateBy(uid);
//            var result = repo.save(transactionHeader);
//
//            return result.toDTO();
//        }
//
//        return null;
//
//    }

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
}
