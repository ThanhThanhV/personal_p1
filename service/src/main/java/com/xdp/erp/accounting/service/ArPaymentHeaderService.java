package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ArDoc;
import com.xdp.erp.accounting.dto.ArDocument;
import com.xdp.erp.accounting.dto.ArPaymentHeaderDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.CreateArPaymentHeaderDTO;
import com.xdp.erp.md.share.dto.AccountDTO;
import com.xdp.erp.md.share.dto.CoElementDTO;
import com.xdp.erp.md.share.dto.CustomerDTO;
import com.xdp.erp.md.share.dto.DeleteDTO;
import com.xdp.erp.md.share.request.ApproveRequest;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.MapperUtils;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.lang.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
@Transactional
@Log4j2
public class ArPaymentHeaderService {
    private final ArPaymentHeaderRepo repo;

    private final ArPaymentDetailsRepo arPaymentDetailsRepo;

    private final ErpMdModuleService erpMdModuleService;

    private final CoElementRepo coElementRepo;

    private final InvoiceService invoiceService;

    private final ArTransHeaderRepo arTransHeaderRepo;

    private final ArTransDetailsRepo arTransDetailsRepo;

    private final InvoiceRepo invoiceRepo;

    public ArPaymentHeaderService(ArPaymentHeaderRepo repo, ArPaymentDetailsRepo arPaymentDetailsRepo, ErpMdModuleService erpMdModuleService, CoElementRepo coElementRepo, InvoiceService invoiceService, ArTransHeaderRepo arTransHeaderRepo, ArTransDetailsRepo arTransDetailsRepo, InvoiceRepo invoiceRepo) {
        this.repo = repo;
        this.arPaymentDetailsRepo = arPaymentDetailsRepo;
        this.erpMdModuleService = erpMdModuleService;
        this.coElementRepo = coElementRepo;
        this.invoiceService = invoiceService;
        this.arTransHeaderRepo = arTransHeaderRepo;
        this.arTransDetailsRepo = arTransDetailsRepo;
        this.invoiceRepo = invoiceRepo;
    }


    /** common validate **/
//    public void valid(Long cid, PaymentactionDTO request){
//        Validation.validSelectedValue("postingType", request.getPostingType(), "postingType", true);
//        Validation.validSelectedValue("PaymentactionTypeId", request.getPaymentactionTypeId(), "PaymentactionType", true);
//        Validation.validBasic("totalLocalAmount", request.getTotalLocalAmount(), null, null, true);
//        Validation.validBasic("totalOriginAmount", request.getTotalOriginalAmount(), null, null, true);
//        Validation.validSelectedValue("currencyId", request.getCurrencyId(), "currency", true);
//        Validation.validBasic("invoiceNumber", request.getInvoiceNumber(), 2l, 20l, true);
//        Validation.validBasic("recordType", request.getRecordType(), 0l, 4l, true);
//        Validation.validBasic("sequence", request.getSequence(), 1l, null, true);
//        Validation.validBasic("PaymentactionDate", request.getPaymentactionDate(), null, null, true);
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
//        List<Closure> closure = closureRepo.getClosed(cid, request.getPeriodId(), request.getPaymentactionTypeId());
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

    public ArPaymentHeaderDTO createSingleArPaymentHeader(Long cid, String uid, ArPaymentHeaderDTO request) {
//        valid(cid, request);

        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);

        ArPaymentHeader obj = ArPaymentHeader.of(cid, uid, request);

        if (request.getTransStage() == null) {
            request.setTransStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        }

        obj.setOrganizationId(salePersonDTO.getOrganizationId());
        obj.setSalePersonId(salePersonDTO.getId());
        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj = repo.save(obj);

//        var sequence = repo.countByCompanyIdAndIdLessThanEqual(cid, obj.getId());
//
//        var documentNumber = String.format("%010d", sequence);
//
//        obj.setDocumentNumber(documentNumber);
//        obj.setSequence(sequence);

        var periodDTO = erpMdModuleService.getPeriodByCurrentDate(cid, uid);

        obj.setPeriodId(periodDTO.getId());

        obj = repo.save(obj);

        var result = obj.toDTO();


        return result;
    }

    public Page<Map<String, Object>> search(Long cid, String uid, String search, String transactionTypeIds, String exchangeRateIds, String PaymentactionStages, Date fromDate, Date toDate, Pageable pageable) {

        var transactionTypeIdsToQuery = new ArrayList<Long>();
        var exchangeRateIdsToQuery = new ArrayList<Long>();
        var transactionStagesToQuery = new ArrayList<Integer>();

        for (String x : transactionTypeIds.split(",")) {
            transactionTypeIdsToQuery.add(Long.parseLong(x));
        }

        for (String x : exchangeRateIds.split(",")) {
            exchangeRateIdsToQuery.add(Long.parseLong(x));
        }

        for (String x : PaymentactionStages.split(",")) {
            transactionStagesToQuery.add(Integer.parseInt(x));
        }

        if (toDate != null) {
            Calendar c = Calendar.getInstance();
            c.setTime(toDate);
            c.add(Calendar.DATE, 1);
            toDate = c.getTime();
        }

        var result = repo.search(cid, StringUtils.lowerCase(search), transactionTypeIdsToQuery, exchangeRateIdsToQuery, transactionStagesToQuery, fromDate, toDate, pageable);

        return result;
    }

    public Page<ArDocument> searchAllDocument(Long cid, String uid, Long customerId, Date fromDate, Date toDate, String search, String transStageIds, Pageable pageable) {

        var listArDocument = new ArrayList<ArDocument>();

        var listTransStageIds = new ArrayList<Integer>();

        for (String x : transStageIds.split(",")) {
            listTransStageIds.add(Integer.parseInt(x));
        }


        if (toDate != null) {
            Calendar c = Calendar.getInstance();
            c.setTime(toDate);
            c.add(Calendar.DATE, 1);
            toDate = c.getTime();
        }

        var listAccount = erpMdModuleService.listByAccountCode(cid, uid, "131"); //đầu tài khoản
        var listAccountIds = new ArrayList<Long>();

        for (AccountDTO account : listAccount) {
            listAccountIds.add(account.getId());
        }

        var listArPayment = repo.listByCompanyIdAndCustomerId(cid, customerId, fromDate, toDate, search, listTransStageIds);

        if (!listArPayment.isEmpty()) {
            for (ArPaymentHeader arPaymentHeader : listArPayment) {

                var arDocument = new ArDocument();

                var listDetails = arPaymentDetailsRepo.findAllByCompanyIdAndArPaymentHeaderIdAndAccountIdInAndStatus(cid, arPaymentHeader.getId(), listAccountIds, Constants.ENTITY_ACTIVE);

                var amount = BigDecimal.ZERO;

                for (var transDetails : listDetails) {
                    amount = amount.add(transDetails.getLocalAmount());
                }

                arDocument = ArDocument.toDTOFromArPayment(arPaymentHeader.toDTO());
                arDocument.setPrepaidAmount(amount);

                if (arPaymentHeader.getPaymentType().equals(Constants.AR_PAYMENT_TYPE_DOWN_PAYMENT)) {
                    arDocument.setDocReportType(Constants.AR_DOC_TYPE.downPayment.v());
                } else if (arPaymentHeader.getPaymentType().equals(Constants.AR_PAYMENT_TYPE_INCOMING_PAYMENT)) {
                    arDocument.setDocReportType(Constants.AR_DOC_TYPE.incomingPayment.v());
                }


                listArDocument.add(arDocument);

            }
        }

        var listArTrans = arTransHeaderRepo.listByCompanyIdAndCustomerId(cid, customerId, fromDate, toDate, search, listTransStageIds);

        var listArTransIds = new ArrayList<Long>();

        for (ArTransHeader arTransHeader : listArTrans) {
            listArTransIds.add(arTransHeader.getId());
        }

        var listInvoice = invoiceRepo.findByCompanyIdAndArTransHeaderIdInAndStatus(cid, listArTransIds, Constants.ENTITY_ACTIVE);

        if (!listArTrans.isEmpty()) {
            for (ArTransHeader arTransHeader : listArTrans) {

                var invoice = listInvoice.stream().filter(x -> x.getArTransHeaderId().equals(arTransHeader.getId())).findFirst().orElse(new Invoice());

                var arDocument = new ArDocument();

                var listDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndAccountIdNotInAndStatus(cid, arTransHeader.getId(), listAccountIds, Constants.ENTITY_ACTIVE);

                var amount = BigDecimal.ZERO;

                for (var paymentDetails : listDetails) {
                    amount = amount.add(paymentDetails.getLocalAmount());
                }

                arDocument = ArDocument.toDTOFromArTrans(arTransHeader.toDTO());
                arDocument.setTotalPaymentAmount(amount);
                arDocument.setDocReportType(Constants.AR_DOC_TYPE.customerInvoice.v());

                if (!invoice.isNew()) {
                    arDocument.setInvoiceId(invoice.getId());
                    arDocument.setInvoiceNumber(invoice.getInvoiceNumber());
                }

                listArDocument.add(arDocument);

            }
        }

        if (listArDocument.isEmpty()) {
            return null;
        }


        int start = (int)pageable.getOffset();

        final int end = Math.min((start + pageable.getPageSize()), listArDocument.size());

        final Page<ArDocument> result = new PageImpl<>(listArDocument.subList(start, end), pageable, listArDocument.size());


        return result;
    }

    /**
     * update Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/

    public ArPaymentHeaderDTO update(Long cid, String uid, Long id, CreateArPaymentHeaderDTO request) {
//        valid(cid, request);
        ArPaymentHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(ArPaymentHeader.class, id));
        var listItem = arPaymentDetailsRepo.findAllByCompanyIdAndArPaymentHeaderIdAndStatus(cid, obj.getId(), Constants.ENTITY_ACTIVE);

        var listDetailsIds = new ArrayList<Long>();

        for (var item : listItem) {
            listDetailsIds.add(item.getId());
        }

        if (obj.getTransStage().equals(Constants.TRANSACTION_HEADER_STATUS.draft.v())) {

            request.setDocumentNumber(obj.getDocumentNumber());
            request.setTransStage(obj.getTransStage());

            MapperUtils.copyWithoutAudit(request, obj);

            if (listItem.size() > 0) {
                for (var itemDTO : request.getItems()) {

                    if (itemDTO.getId() == null) {
                        ArPaymentDetails item = ArPaymentDetails.of(cid, uid, itemDTO);
                        item.setArPaymentHeaderId(obj.getId());
                        item.setCompanyId(cid);
                        item.setCreateBy(uid);
                        item.setUpdateBy(uid);
                        item.setStatus(Constants.ENTITY_ACTIVE);

                        if (itemDTO.getLocalAmount() != null || itemDTO.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                            arPaymentDetailsRepo.save(item);
                        }


                    }

                    for (var item : listItem) {
                        if (item.getId().equals(itemDTO.getId())) {

                            MapperUtils.copyWithoutAudit(itemDTO, item);

                            if (itemDTO.getLocalAmount() != null ) {
                                if (itemDTO.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                                    item.setUpdateBy(uid);
                                    if((item.getLocalAmount().compareTo(BigDecimal.ZERO) > 0) && item.getRecordType() == Constants.TRANSACTION_RECORD_TYPE_HOLD) {
                                        item.setLocalAmount(item.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                                    }
                                    if((item.getBaseAmount().compareTo(BigDecimal.ZERO) > 0) && item.getRecordType() == Constants.TRANSACTION_RECORD_TYPE_HOLD) {
                                        item.setBaseAmount(item.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                                    }
                                    item = arPaymentDetailsRepo.save(item);
                                }
                            }

                            break;
                        }
                    }

                }
            }

        } else if (obj.getTransStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v()) || obj.getTransStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {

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

    public ArPaymentHeaderDTO markDelete(Long cid, String uid, Long id) {
        ArPaymentHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(ArPaymentHeader.class, id));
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
    public ArPaymentHeaderDTO findByCompanyIdAndId(Long cid, Long id) {
        ArPaymentHeader obj = repo.findByCompanyIdAndId(cid, id).orElse(new ArPaymentHeader());
        return obj.toDTO();
    }


    public ArPaymentHeaderDTO create(Long cid, String uid, CreateArPaymentHeaderDTO request) {
//        validateTransactionSequence(cid, request);

        ArPaymentHeaderDTO arPaymentHeaderDTO = ArPaymentHeader.toDTOFromCreateArPaymentHeaderDTO(request);
        var result = createSingleArPaymentHeader(cid, uid, arPaymentHeaderDTO);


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


        for (var item : request.getItems()) {
            item.setArPaymentHeaderId(result.getId());

            ArPaymentDetails paymentDetail = ArPaymentDetails.of(cid, uid, item);

            /**
             * create items from new Transaction
             **/

            paymentDetail.setCompanyId(cid);
            paymentDetail.setCreateBy(uid);
            paymentDetail.setUpdateBy(uid);
            paymentDetail.setStatus(Constants.ENTITY_ACTIVE);


            CoElementDTO coElementDTO = CoElement.toDTOFromArPaymentDetailsDTO(cid, uid, item);
            CoElement coElement = CoElement.of(cid, uid, coElementDTO);

            coElement.setCompanyId(cid);
            coElement.setCreateBy(uid);
            coElement.setUpdateBy(uid);
            coElement.setStatus(Constants.ENTITY_INACTIVE);

            if (paymentDetail.getLocalAmount() != null) {
                if (paymentDetail.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                    if((paymentDetail.getLocalAmount().compareTo(BigDecimal.ZERO) > 0) && paymentDetail.getRecordType() == Constants.TRANSACTION_RECORD_TYPE_HOLD) {
                        paymentDetail.setLocalAmount(paymentDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                    if((paymentDetail.getBaseAmount().compareTo(BigDecimal.ZERO) > 0) && paymentDetail.getRecordType() == Constants.TRANSACTION_RECORD_TYPE_HOLD) {
                        paymentDetail.setBaseAmount(paymentDetail.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                    }

                    paymentDetail = arPaymentDetailsRepo.save(paymentDetail);

                    if (listAccountIdType1.contains(paymentDetail.getAccountId()) || listAccountIdType3.contains(paymentDetail.getAccountId())) {
                        coElement.setTransactionItemId(paymentDetail.getId());
                        coElementRepo.save(coElement);
                    }

                }
            }


        }

        return result;
    }

    public List<ArPaymentHeaderDTO> createMulti(Long cid, String uid, List<CreateArPaymentHeaderDTO> requestDTOs) {
//        validateTransactionSequence(cid, request);

        var result = new ArrayList<ArPaymentHeaderDTO>();

        for (CreateArPaymentHeaderDTO request : requestDTOs) {

            var arPaymentHeaderDTO = create(cid, uid, request);

            result.add(arPaymentHeaderDTO);
        }

        return result;
    }


    public List<ArPaymentHeaderDTO> massChangeStage(Long cid, String uid, List<ApproveRequest> items) {
        var result = new ArrayList<ArPaymentHeaderDTO>();

        for (ApproveRequest item : items) {
            var arPaymentHeaderDTO = changeStage(cid, uid, item);
            result.add(arPaymentHeaderDTO);
        }

        return result;
    }


    public ArPaymentHeaderDTO changeStage(Long cid, String uid, ApproveRequest request) {

        var salePerson = erpMdModuleService.getSalePersonByUid(cid, uid);

        var arPaymentHeader = repo.findByCompanyIdAndId(cid, request.getHeaderId()).orElse(new ArPaymentHeader());

        if (request.getStage() != arPaymentHeader.getTransStage()) {

            if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {

                arPaymentHeader.setApprovedBy(salePerson.getId());
                arPaymentHeader.setApprovedDate(new Date());

                arPaymentHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
//


            } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
                arPaymentHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.reject.v());
            } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
                arPaymentHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
            }

            arPaymentHeader.setUpdateBy(uid);

            var result = repo.save(arPaymentHeader);

            return result.toDTO();

        }

        return arPaymentHeader.toDTO();
    }

    public ArPaymentHeaderDTO updatePaymentHeader(Long cid, String uid, Long id, ArPaymentHeaderDTO request) {

        var arPaymentHeader = repo.findByCompanyIdAndId(cid, id).orElse(new ArPaymentHeader());

        if (arPaymentHeader.isNew()) {
            throw new BusinessException("Transaction-header-not-found");
        }

        MapperUtils.copyWithoutAudit(request, arPaymentHeader);
        arPaymentHeader = repo.save(arPaymentHeader);

        return arPaymentHeader.toDTO();

    }

    public List<Map<String, Object>> list(Long cid, String uid, Long customerId) {
        return repo.list(cid, customerId);
    }

    public List<ArDoc> listByCustomerId(Long cid, String uid, Long customerId) {

        var result = new ArrayList<ArDoc>();

        var listAccount = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.customer.v());

        var listAccountIds = new ArrayList<Long>();

        var listCustomerIds = new HashSet<Long>();

        for (var account : listAccount) {
            listAccountIds.add(account.getId());
        }


        var listArTrans = arTransHeaderRepo.listByCustomerId(cid, customerId);
        for (var arTrans : listArTrans){
            listCustomerIds.add(arTrans.getCustomerId());
        }


        var listHeaderId = new ArrayList<Long>();
        var listArPayment = repo.listDocumentByPaymentType(cid, customerId, Constants.AR_PAYMENT_TYPE_DOWN_PAYMENT);
        for (var ar : listArPayment){
            listHeaderId.add(ar.getId());
            listCustomerIds.add(ar.getCustomerId());
        }

        var listCustomer = erpMdModuleService.listCustomerByIds(cid, uid, listCustomerIds);



        if (!listArPayment.isEmpty()) {
            for (ArPaymentHeader arPaymentHeader : listArPayment) {

                var listDetails = arPaymentDetailsRepo.findAllByCompanyIdAndArPaymentHeaderIdAndAccountIdInAndStatus(cid, arPaymentHeader.getId(), listAccountIds, Constants.ENTITY_ACTIVE);

                for (var details : listDetails) {

                    var arDoc = ArDoc.ofFromPaymentHeader(arPaymentHeader);

                    var customerDTO = listCustomer.stream().filter(x -> x.getId().equals(arPaymentHeader.getCustomerId())).findFirst().orElse(new CustomerDTO());

                    arDoc.setCustomerId(customerDTO.getId());
                    arDoc.setCustomerName(customerDTO.getCustomerName());
                    arDoc.setAccountId(details.getAccountId());
                    arDoc.setBaseAmount(details.getBaseAmount());
                    arDoc.setLocalAmount(details.getLocalAmount());
                    arDoc.setDescription(details.getDescription());

                    result.add(arDoc);
                }

            }
        }



        var listArTransIds = new ArrayList<Long>();

        for (ArTransHeader arTransHeader : listArTrans) {
            listArTransIds.add(arTransHeader.getId());
        }

        var listInvoice = invoiceRepo.findByCompanyIdAndArTransHeaderIdInAndStatus(cid, listArTransIds, Constants.ENTITY_ACTIVE);

        if (!listArTrans.isEmpty()) {
            for (ArTransHeader arTrans : listArTrans) {

                var listDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndAccountIdInAndStatus(cid, arTrans.getId(), listAccountIds, Constants.ENTITY_ACTIVE);

                var invoice = listInvoice.stream().filter(x -> x.getArTransHeaderId().equals(arTrans.getId())).findFirst().orElse(new Invoice());

                for (var details : listDetails) {

                    var arDoc = ArDoc.ofFromTransHeader(arTrans);

                    var customerDTO = listCustomer.stream().filter(x -> x.getId().equals(arTrans.getCustomerId())).findFirst().orElse(new CustomerDTO());

                    arDoc.setCustomerId(customerDTO.getId());
                    arDoc.setCustomerName(customerDTO.getCustomerName());

                    arDoc.setAccountId(details.getAccountId());
                    arDoc.setBaseAmount(details.getBaseAmount());
                    arDoc.setLocalAmount(details.getLocalAmount());
                    arDoc.setDescription(details.getDescription());
                    arDoc.setInvoiceId(invoice.getId());
                    arDoc.setInvoiceNumber(invoice.getInvoiceNumber());

                    result.add(arDoc);
                }

            }
        }

        if (result.isEmpty()) {
            return null;
        }

        return result;
    }

}

