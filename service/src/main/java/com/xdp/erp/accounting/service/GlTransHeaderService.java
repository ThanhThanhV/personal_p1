package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.model.CoElement;
import com.xdp.erp.accounting.model.GlTransHeader;
import com.xdp.erp.accounting.model.GlTransDetails;
import com.xdp.erp.accounting.repo.CoElementRepo;
import com.xdp.erp.accounting.repo.GlTransHeaderRepo;
import com.xdp.erp.accounting.repo.GlTransDetailsRepo;
import com.xdp.erp.md.share.dto.*;
import com.xdp.erp.md.share.request.ApproveTransactionRequest;
import com.xdp.erp.md.share.request.CreateGlTransHeader;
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

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@Transactional
@Log4j2
public class GlTransHeaderService {
    private final GlTransHeaderRepo repo;

    private final GlTransDetailsRepo glTransDetailsRepo;

    private final CoElementRepo coElementRepo;

    private final ErpMdModuleService erpMdModuleService;

    private final AccountHistoryService accountHistoryService;

    private final CreateInvoiceFormatService createInvoiceFormatService;

    public GlTransHeaderService(GlTransHeaderRepo repo, GlTransDetailsRepo glTransDetailsRepo, CoElementRepo coElementRepo, ErpMdModuleService erpMdModuleService, AccountHistoryService accountHistoryService, CreateInvoiceFormatService createInvoiceFormatService) {
        this.repo = repo;
        this.glTransDetailsRepo = glTransDetailsRepo;
        this.coElementRepo = coElementRepo;
        this.erpMdModuleService = erpMdModuleService;
        this.accountHistoryService = accountHistoryService;
        this.createInvoiceFormatService = createInvoiceFormatService;
    }


    /** common validate **/
//    public void valid(Long cid, TransactionDTO request){
//        Validation.validSelectedValue("postingType", request.getPostingType(), "postingType", true);
//        Validation.validSelectedValue("transactionTypeId", request.getTransactionTypeId(), "transactionType", true);
//        Validation.validBasic("totalLocalAmount", request.getTotalLocalAmount(), null, null, true);
//        Validation.validBasic("totalOriginAmount", request.getTotalOriginalAmount(), null, null, true);
//        Validation.validSelectedValue("currencyId", request.getCurrencyId(), "currency", true);
//        Validation.validBasic("invoiceNumber", request.getInvoiceNumber(), 2l, 20l, true);
//        Validation.validBasic("recordType", request.getRecordType(), 0l, 4l, true);
//        Validation.validBasic("sequence", request.getSequence(), 1l, null, true);
//        Validation.validBasic("transactionDate", request.getTransactionDate(), null, null, true);
//        Validation.validSelectedValue("periodId", request.getPeriodId(), "period", true);
//        Validation.validSelectedValue("account", request.getAccount(), "account", true);
//        Validation.validSelectedValue("organizationId", request.getOrganizationId(), "organization", true);
//
//
//        AccountModel account = categoryComponent.getAccountById(cid, request.getAccount());
//        if(account == null){
//            Validation.throwEntityNotFound("account", "id", request.getAccount());
//        }
//        if(!CompareUtil.compare(account.getOrganizationId(), request.getOrganizationId())){
//            Validation.throwInValid(ERPException.ResponseCode.MUST_INCLUDE, "account", MessageContext.getMessage("organization"));
//        }
//        //valid segment value
//        if(CompareUtil.compare(account.getAccountType(), Constants.ACCOUNT_TYPE_REVENUE_COST)){
//            Map<Integer, List<SegmentValueModel>> segmentGroup = categoryComponent.getMapSegmentValueByOrder(cid);
//            segmentGroup.keySet().stream().forEach(k -> {
//                String methodName = "getSegment" + Utils.pad(k.toString(), 2);
//                try {
//                    Method method = request.getClass().getMethod(methodName);
//                    Long segmentValueId = (Long) method.invoke(request);
//                    segmentGroup.get(k).parallelStream().filter(f ->
//                            CompareUtil.compare(segmentValueId, f.getId())
//                    ).findFirst().orElseThrow(() -> Validation.inValid(ERPException.ResponseCode.MUST_INCLUDE, "account", MessageContext.getMessage("organization")));
//                } catch (NoSuchMethodException e) {
//                    e.printStackTrace();
//                } catch (InvocationTargetException e) {
//                    e.printStackTrace();
//                } catch (IllegalAccessException e) {
//                    e.printStackTrace();
//                }
//            });
//        }
//        //valid period & fiscalyear
//        PeriodModel period = categoryComponent.getPeriodById(cid, request.getPeriodId());
//        if(period == null){
//            Validation.throwInValid(ERPException.ResponseCode.MUST_INCLUDE, "periodId", MessageContext.getMessage("period"));
//        }
//        List<Closure> closure = closureRepo.getClosed(cid, request.getPeriodId(), request.getTransactionTypeId());
//        if(closure != null && !closure.isEmpty()){
//            throw new BusinessException("period-is-closed-with-module");
//        }
//    }

    /**
     * create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/

    public GlTransHeaderDTO createSingleTransactionHeader(Long cid, String uid, GlTransHeaderDTO request) {
//        valid(cid, request);

        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);

        GlTransHeader obj = GlTransHeader.of(cid, uid, request);

        if (request.getTransactionStage() == null) {
            request.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        }

        if (request.getEditFromId() != null) {
            obj.setEditFromId(request.getEditFromId());
        }

        obj.setCompanyId(salePersonDTO.getCompanyCodeId());
        obj.setSalePersonId(salePersonDTO.getId());
        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(Constants.ENTITY_ACTIVE);
        obj = repo.save(obj);


        // call api create invoiceFormatLog

        if (request.getDocumentNumber() == null) {
            var invoiceFormatLog = createInvoiceFormatService.create(cid, uid, obj.getId(), request.getInvoiceFormatId());
            obj.setDocumentNumber(invoiceFormatLog.getNumberRange());
        }

        var periodDTO = erpMdModuleService.getPeriodByCurrentDate(cid, uid, request.getModuleId());

        if (periodDTO != null) {
            obj.setPeriodId(periodDTO.getId());
            if (request.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {
                obj.setFiscalYearId(periodDTO.getFiscalYearId());
            }
        }

        obj = repo.save(obj);

        return obj.toDTO();
    }

    public Page<Map<String, Object>> search(Long cid, String uid, String search, String transactionTypeIds, String exchangeRateIds, String transactionStages, Date fromDate, Date toDate, Pageable pageable) {

        var transactionTypeIdsToQuery = new ArrayList<Long>();
        var exchangeRateIdsToQuery = new ArrayList<Long>();
        var transactionStagesToQuery = new ArrayList<Integer>();

        for (String x : transactionTypeIds.split(",")) {
            transactionTypeIdsToQuery.add(Long.parseLong(x));
        }

        for (String x : exchangeRateIds.split(",")) {
            exchangeRateIdsToQuery.add(Long.parseLong(x));
        }

        for (String x : transactionStages.split(",")) {
            transactionStagesToQuery.add(Integer.parseInt(x));
        }

        if (toDate != null) {
            Calendar c = Calendar.getInstance();
            c.setTime(toDate);
            c.add(Calendar.DATE, 1);
            toDate = c.getTime();
        }

        var result = repo.search(cid, search, transactionTypeIdsToQuery, exchangeRateIdsToQuery, transactionStagesToQuery, fromDate, toDate, pageable);

        return result;
    }

    public Page<Map<String, Object>> searchByType(Long cid, String uid, String search, String transactionTypeIds, String exchangeRateIds, String transactionStages, Date fromDate, Date toDate, Integer funcType, Pageable pageable) {

        var transactionTypeIdsToQuery = new ArrayList<Long>();
        var exchangeRateIdsToQuery = new ArrayList<Long>();
        var transactionStagesToQuery = new ArrayList<Integer>();

        for (String x : transactionTypeIds.split(",")) {
            transactionTypeIdsToQuery.add(Long.parseLong(x));
        }

        for (String x : exchangeRateIds.split(",")) {
            exchangeRateIdsToQuery.add(Long.parseLong(x));
        }

        for (String x : transactionStages.split(",")) {
            transactionStagesToQuery.add(Integer.parseInt(x));
        }

        if (toDate != null) {
            Calendar c = Calendar.getInstance();
            c.setTime(toDate);
            c.add(Calendar.DATE, 1);
            toDate = c.getTime();
        }

        var result = repo.searchByType(cid, search, transactionTypeIdsToQuery, exchangeRateIdsToQuery, transactionStagesToQuery, fromDate, toDate, funcType, pageable);

        return result;
    }

    /**
     * update Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/

    public GlTransHeaderDTO update(Long cid, String uid, Long id, CreateGlTransHeader request) {
//        valid(cid, request);
        GlTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(GlTransHeader.class, id));
        var listItem = glTransDetailsRepo.findAllByCompanyIdAndGlTransHeaderIdAndStatus(cid, obj.getId(), Constants.ENTITY_ACTIVE);

        var listItemIds = new ArrayList<Long>();

        for (var item : listItem) {
            listItemIds.add(item.getId());
        }

        var listCo = coElementRepo.findByCompanyIdAndTransactionItemIdIn(cid, listItemIds);

        if (obj.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.draft.v())) {

            request.setDocumentNumber(obj.getDocumentNumber());
            request.setTransactionStage(obj.getTransactionStage());

            MapperUtils.copyWithoutAudit(request, obj);

            if (listItem.size() > 0) {
                for (var itemDTO : request.getItems()) {

                    if (itemDTO.getId() == null) {
                        GlTransDetails item = GlTransDetails.of(cid, uid, itemDTO);
                        item.setGlTransHeaderId(obj.getId());
                        item.setCompanyId(cid);
                        item.setCreateBy(uid);
                        item.setUpdateBy(uid);
                        item.setStatus(Constants.ENTITY_ACTIVE);

                        if (itemDTO.getLocalAmount() != null || itemDTO.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                            glTransDetailsRepo.save(item);
                        }


                    }

                    for (var item : listItem) {
                        if (item.getId().equals(itemDTO.getId())) {

                            MapperUtils.copyWithoutAudit(itemDTO, item);

                            item.setUpdateBy(uid);
                            item = glTransDetailsRepo.save(item);
                        }
                    }


                    for (var co : listCo) {
                        if (co.getTransactionItemId().equals(itemDTO.getId())) {

                            MapperUtils.copyWithoutAudit(itemDTO, co);
                            co.setUpdateBy(uid);
                            coElementRepo.save(co);

                            break;
                        }
                    }
                }
            }

        } else if (obj.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v()) || obj.getTransactionStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {

            obj.setReferenceDocument(request.getReferenceDocument());
            obj.setDescription(request.getDescription());

        }

        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj = repo.save(obj);

        return obj.toDTO();
    }

    /**
     * delete Account
     * cid : id of company update
     * uid: id of user update
     * id: id of record
     **/

    public GlTransHeaderDTO markDelete(Long cid, String uid, Long id) {
        GlTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(GlTransHeader.class, id));
        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        return obj.toDTO();
    }


    public String deleteMulti(Long cid, String uid, DeleteDTO dto) {

        for (Long id : dto.getListIdToDelete()) {
            markDelete(cid, uid, id);
        }

        return "delete-success";

    }

    /**
     * find Account by id
     * cid : id of company update
     * search: String searchText
     **/
    public GlTransHeaderDTO findByCompanyIdAndId(Long cid, Long id) {
        GlTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElse(new GlTransHeader());
        return obj.toDTO();
    }

    public List<GlTransHeaderDTO> listByReferenceId(Long cid, Long funcId, Integer funcType) {

        var result = new ArrayList<GlTransHeaderDTO>();

        List<GlTransHeader> listTran = repo.findByCompanyIdAndFuncIdAndFuncTypeAndStatus(cid, funcId, funcType, Constants.ENTITY_ACTIVE);

        for (var tran : listTran) {
            result.add(tran.toDTO());
        }

        return result;
    }


    public GlTransHeaderDTO create(Long cid, String uid, CreateGlTransHeader request) {
//        validateTransactionSequence(cid, request);

        GlTransHeaderDTO GlTransHeaderDTO = GlTransHeader.toDTOFromCreateTransactionHeader(cid, uid, request);
        var result = createSingleTransactionHeader(cid, uid, GlTransHeaderDTO);


        var listAccountByType = erpMdModuleService.listAccountIds(cid, uid, "1,2,3"); //type of account

        var listAccountIdType1 = new ArrayList<Long>();
        var listAccountIdType2 = new ArrayList<Long>();
        var listAccountIdType3 = new ArrayList<Long>();

        for (var accountDTO : listAccountByType) {

            if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_REVENUE_COST)) {
                listAccountIdType1.add(accountDTO.getId());
            }

            if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_BALANCE_SHEET)) {
                listAccountIdType2.add(accountDTO.getId());
            }

            if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_EXPENSE_ITEM)) {
                listAccountIdType3.add(accountDTO.getId());
            }

        }


        for (GlTransDetailsDTO item : request.getItems()) {
            item.setGlTransHeaderId(result.getId());

            GlTransDetails glTransDetails = GlTransDetails.of(cid, uid, item);


            /**
             * create items from new transaction
             **/

            if (request.getPostingType() == null || request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) {

                if (glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {

                    if (glTransDetails.getLocalAmount() != null) {
                        if (glTransDetails.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                            glTransDetails.setLocalAmount(glTransDetails.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                        }
                    }

                    if (glTransDetails.getTransactionAmount() != null){
                        glTransDetails.setTransactionAmount(glTransDetails.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                }

            }

            /**
             * create items from old transaction
             **/

            else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) {   //ghi dao

                if (glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                    glTransDetails.setLocalAmount(glTransDetails.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                    glTransDetails.setTransactionAmount(glTransDetails.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                }

                if (glTransDetails.getTransactionAmount() != null){
                    glTransDetails.setTransactionAmount(glTransDetails.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                }

            } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am

                if (glTransDetails.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    glTransDetails.setLocalAmount(glTransDetails.getLocalAmount().multiply(BigDecimal.valueOf(-1)));

                }

                if (glTransDetails.getTransactionAmount() != null){
                    glTransDetails.setTransactionAmount(glTransDetails.getTransactionAmount().multiply(BigDecimal.valueOf(-1)));
                }

            }

            glTransDetails.setCompanyId(cid);
            glTransDetails.setCreateBy(uid);
            glTransDetails.setUpdateBy(uid);
            glTransDetails.setStatus(Constants.ENTITY_ACTIVE);


            CoElementDTO coElementDTO = CoElement.toDTOFromTransDetailsDTO(cid, uid, item);
            CoElement coElement = CoElement.of(cid, uid, coElementDTO);

            coElement.setCompanyId(cid);
            coElement.setCreateBy(uid);
            coElement.setUpdateBy(uid);
            coElement.setStatus(Constants.ENTITY_INACTIVE);

            if (glTransDetails.getLocalAmount() != null) {


                    glTransDetails = glTransDetailsRepo.save(glTransDetails);

                    if (listAccountIdType1.contains(glTransDetails.getAccountId()) || listAccountIdType3.contains(glTransDetails.getAccountId())) {
                        coElement.setTransactionItemId(glTransDetails.getId());
                        coElementRepo.save(coElement);
                    }

            }

        }

        return result;
    }

    public List<GlTransHeaderDTO> createMulti(Long cid, String uid, List<CreateGlTransHeader> requestDTOs) {
//        validateTransactionSequence(cid, request);

        var result = new ArrayList<GlTransHeaderDTO>();

        for (CreateGlTransHeader request : requestDTOs) {

            var transactionHeader = create(cid, uid, request);

            result.add(transactionHeader);
        }

        return result;
    }

    public GlTransHeaderDTO editFrom(Long cid, String uid, CreateGlTransHeader request) {
//        validateTransactionSequence(cid, request);

        var transactionHeader = repo.findByCompanyIdAndId(cid, request.getEditFromId()).orElse(new GlTransHeader());

        if (transactionHeader.getEditFromId() != null) {
            throw new BusinessException("cant-edit-from-this-transaction");
        }

        var result = create(cid, uid, request);


        return result;
    }

    public List<GlTransHeaderDTO> massChangeStage(Long cid, String uid, List<ApproveTransactionRequest> items) {
        var result = new ArrayList<GlTransHeaderDTO>();

        for (ApproveTransactionRequest item : items) {
            var transactionHeader = changeStage(cid, uid, item);
            result.add(transactionHeader);
        }

        return result;
    }


    public GlTransHeaderDTO changeStage(Long cid, String uid, ApproveTransactionRequest request) {

        try {
            erpMdModuleService.getSalePersonByUid(cid, uid);
        } catch (Exception e) {
            throw new BusinessException(errorMessage("sale-person-user-id-not-existed"));
        }

        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);

        var transactionHeader = repo.findByCompanyIdAndId(cid, request.getTransactionHeaderId()).orElse(new GlTransHeader());

        if (request.getTransactionHeaderStage() != transactionHeader.getTransactionStage()) {

            if (request.getTransactionHeaderStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {

                transactionHeader.setApprovedBy(salePersonDTO.getId());
                transactionHeader.setApprovedDate(new Date());

                transactionHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());

                var exchangeRate = erpMdModuleService.getExchangeRate(cid, uid, transactionHeader.getExchangeRateId());
                transactionHeader.setFromCurrencyId(exchangeRate.getFromCurrency());

                var period = erpMdModuleService.getPeriod(cid, uid, transactionHeader.getPeriodId());
                transactionHeader.setFiscalYearId(period.getFiscalYearId());

                //update AccountHistory

                var listTransactionItem = glTransDetailsRepo.findAllByCompanyIdAndGlTransHeaderIdAndStatus(cid, request.getTransactionHeaderId(), Constants.ENTITY_ACTIVE);

                for (var item : listTransactionItem) {

                    AccountHistoryDTO dto = new AccountHistoryDTO();
                    dto.setAccountId(item.getAccountId());
                    dto.setPeriodId(transactionHeader.getPeriodId());
                    dto.setCompanyCodeId(salePersonDTO.getCompanyCodeId());

                    if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                        dto.setDebitAmount(item.getTransactionAmount());
                        dto.setCreditAmount(BigDecimal.ZERO);
                    }

                    if (item.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                        dto.setCreditAmount(item.getTransactionAmount());
                        dto.setDebitAmount(BigDecimal.ZERO);
                    }

                    accountHistoryService.create(cid, uid, dto);
                }


            } else if (request.getTransactionHeaderStage().equals(Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
                transactionHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.reject.v());
            } else if (request.getTransactionHeaderStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
                transactionHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
            }

            transactionHeader.setUpdateBy(uid);


            var result = repo.save(transactionHeader);

            return result.toDTO();
        }

        return transactionHeader.toDTO();

    }

    public GlTransHeaderDTO updateTransHeader(Long cid, String uid, Long id, GlTransHeaderDTO request) {

        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);

        var transactionHeader = repo.findByCompanyIdAndId(cid, id).orElse(new GlTransHeader());

        if (transactionHeader.isNew()) {
            throw new BusinessException("transaction-header-not-found");
        }

        MapperUtils.copyWithoutAudit(request, transactionHeader);

        transactionHeader.setSalePersonId(salePersonDTO.getId());
        transactionHeader.setCompanyId(cid);
        transactionHeader.setCreateBy(uid);
        transactionHeader.setUpdateBy(uid);
        transactionHeader.setStatus(Constants.ENTITY_ACTIVE);
        transactionHeader = repo.save(transactionHeader);

        return transactionHeader.toDTO();

    }

    public List<GlTransHeaderDTO> getAll(Long cid, Integer status){

        var result = new ArrayList<GlTransHeaderDTO>();

        var listTransactionHeader = repo.getAll(cid, status);

        for (var item : listTransactionHeader) {
            result.add(item.toDTO());
        }

        return result;

    }


//    public CreateTransTypeForward createTransTypeForward(Long cid, String uid, CreateTransTypeForward request) {
//
//        CreateTransTypeForward result = new CreateTransTypeForward();
//        var resultHeaderDTO = updateTransHeader(cid, uid, request.getHeaderDTO().getId(), request.getHeaderDTO());
//
////        var listAccountByType = erpMdModuleService.listAccountIds(cid, uid, "1,2,3"); //type of account
////
////        var listAccountIdType1 = new ArrayList<Long>();
////        var listAccountIdType2 = new ArrayList<Long>();
////        var listAccountIdType3 = new ArrayList<Long>();
////
////        for (var accountDTO : listAccountByType) {
////
////            if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_REVENUE_COST)) {
////                listAccountIdType1.add(accountDTO.getId());
////            }
////
////            if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_BALANCE_SHEET)) {
////                listAccountIdType2.add(accountDTO.getId());
////            }
////
////            if (accountDTO.getAccountType().equals(Constants.ACCOUNT_TYPE_EXPENSE_ITEM)) {
////                listAccountIdType3.add(accountDTO.getId());
////            }
////
////        }
//
//        if (request.getItems().size() > 0) {
//
//            for (var requestItem : request.getItems()) {
//
//                TransactionItem itemReceive = new TransactionItem();
//
//                itemReceive.setRecordType(Constants.TRANSACTION_RECORD_TYPE_HOLD);
//                itemReceive.setAccountId(requestItem.getAccountIdReceiver());
//                itemReceive.setDescription(requestItem.getDescription());
//                itemReceive.setAccountForwardType(requestItem.getAccountForwardType());
//                itemReceive.setCompanyId(cid);
//                itemReceive.setCreateBy(uid);
//                itemReceive.setUpdateBy(uid);
//                itemReceive.setStatus(Constants.ENTITY_ACTIVE);
//
//                var itemReceiveDTO = itemReceive.toDTO();
//
//                CoElementDTO coElementReceiveDTO = CoElement.toDTOFromTransactionItem(cid, uid, itemReceiveDTO);
//                CoElement coElementReceive = CoElement.of(cid, uid, coElementReceiveDTO);
//
//                coElementReceive.setCompanyId(cid);
//                coElementReceive.setCreateBy(uid);
//                coElementReceive.setUpdateBy(uid);
//                coElementReceive.setStatus(Constants.ENTITY_INACTIVE);
//
////                if (listAccountIdType1.contains(itemReceiveDTO.getAccountId())) {
////                    itemReceive = transactionItemRepo.save(itemReceive);
////                    coElementReceive.setTransactionItemId(itemReceive.getId());
////                    coElementRepo.save(coElementReceive);
////                } else if (listAccountIdType3.contains(itemReceiveDTO.getAccountId())) {
////                    coElementReceive.setTransactionHeaderId(resultHeaderDTO.getId());
////                    coElementRepo.save(coElementReceive);
////                } else if (listAccountIdType2.contains(itemReceiveDTO.getAccountId())) {
////                    transactionItemRepo.save(itemReceive);
////                }
//
//                itemReceive = transactionItemRepo.save(itemReceive);
//                coElementReceive.setTransactionItemId(itemReceive.getId());
//                coElementRepo.save(coElementReceive);
//
//                TransactionItem itemSender = new TransactionItem();
//
//                itemSender.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
//                itemSender.setAccountId(requestItem.getAccountIdSender());
//                itemSender.setDescription(requestItem.getDescription());
//                itemSender.setAccountForwardType(requestItem.getAccountForwardType());
//                itemSender.setCompanyId(cid);
//                itemSender.setCreateBy(uid);
//                itemSender.setUpdateBy(uid);
//                itemSender.setStatus(Constants.ENTITY_ACTIVE);
//
//                var itemSenderDTO = itemSender.toDTO();
//                CoElementDTO coElementSenderDTO = CoElement.toDTOFromTransactionItem(cid, uid, itemSenderDTO);
//                CoElement coElementSender = CoElement.of(cid, uid, coElementSenderDTO);
//
//                coElementSender.setCompanyId(cid);
//                coElementSender.setCreateBy(uid);
//                coElementSender.setUpdateBy(uid);
//                coElementSender.setStatus(Constants.ENTITY_INACTIVE);
//
////                if (listAccountIdType1.contains(itemSenderDTO.getAccountId())) {
////                    itemSender = transactionItemRepo.save(itemSender);
////                    coElementSender.setTransactionItemId(itemSender.getId());
////                    coElementRepo.save(coElementSender);
////                } else if (listAccountIdType3.contains(itemSenderDTO.getAccountId())) {
////                    coElementSender.setTransactionHeaderId(resultHeaderDTO.getId());
////                    coElementRepo.save(coElementReceive);
////                } else if (listAccountIdType2.contains(itemReceiveDTO.getAccountId())) {
////                    transactionItemRepo.save(itemReceive);
////                }
//
//                itemSender = transactionItemRepo.save(itemSender);
//                coElementSender.setTransactionItemId(itemSender.getId());
//                coElementRepo.save(coElementSender);
//
//            }
//
//            result.setItems(request.getItems());
//
//            return result;
//        }
//
//        result.setHeaderDTO(resultHeaderDTO);
//        return result;
//    }


}

