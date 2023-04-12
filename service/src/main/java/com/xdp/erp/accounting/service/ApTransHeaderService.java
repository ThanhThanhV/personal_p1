package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.*;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.CreateApTransHeaderDTO;
import com.xdp.erp.accounting.request.CreateArTransHeaderDTO;
import com.xdp.erp.md.share.dto.*;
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
public class ApTransHeaderService {

    private final ApTransHeaderRepo repo;

    private final ApTransDetailsRepo apTransDetailsRepo;

    private final ErpMdModuleService erpMdModuleService;

    private final CoElementRepo coElementRepo;

    private final InvoiceService invoiceService;

    private final InvoiceRepo invoiceRepo;

    private final TransactionHeaderService transactionHeaderService;

    private final TransactionItemService transactionItemService;

    private final AccountHistoryService accountHistoryService;

    private final CreateInvoiceFormatService createInvoiceFormatService;

    public ApTransHeaderService(ApTransHeaderRepo repo, ApTransDetailsRepo apTransDetailsRepo,
                                ErpMdModuleService erpMdModuleService,
                                CoElementRepo coElementRepo, InvoiceService invoiceService, InvoiceRepo invoiceRepo, TransactionHeaderService transactionHeaderService, TransactionItemService transactionItemService, AccountHistoryService accountHistoryService, CreateInvoiceFormatService createInvoiceFormatService) {
        this.repo = repo;
        this.apTransDetailsRepo = apTransDetailsRepo;
        this.erpMdModuleService = erpMdModuleService;
        this.coElementRepo = coElementRepo;
        this.invoiceService = invoiceService;
        this.invoiceRepo = invoiceRepo;
        this.transactionHeaderService = transactionHeaderService;
        this.transactionItemService = transactionItemService;
        this.accountHistoryService = accountHistoryService;
        this.createInvoiceFormatService = createInvoiceFormatService;
    }

    public ApTransHeaderDTO createSingleArTransHeader(Long cid, String uid, ApTransHeaderDTO request) {
//        valid(cid, request);

        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);

        ApTransHeader obj = ApTransHeader.of(cid, uid, request);

        if (request.getTransStage() == null) {
            request.setTransStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
        }

        if (salePersonDTO.getCompanyCodeStatus().equals(Constants.ENTITY_INACTIVE)) {
            throw new BusinessException("company-code-is-inactive");
        }

        obj.setSalePersonId(salePersonDTO.getId());
        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj = repo.save(obj);

        var invoiceFormatLog = createInvoiceFormatService.create(cid, uid, obj.getId(), request.getInvoiceFormatId());
        obj.setDocumentNumber(invoiceFormatLog.getNumberRange());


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

        return repo.search(cid, StringUtils.lowerCase(search), transactionTypeIdsToQuery, exchangeRateIdsToQuery, transactionStagesToQuery, fromDate, toDate, pageable);
    }

    /**
     * update Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/

    public ApTransHeaderDTO update(Long cid, String uid, Long id, CreateApTransHeaderDTO request) {
//        valid(cid, request);
        ApTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(ArTransHeader.class,
                id));
        var listItem = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatus(cid, obj.getId(),
                Constants.ENTITY_ACTIVE);

        var listDetailsIds = new ArrayList<Long>();

        for (var item : listItem) {
            listDetailsIds.add(item.getId());
        }

        var listCo = coElementRepo.findByCompanyIdAndTransactionItemIdIn(cid, listDetailsIds);

        if (obj.getTransStage().equals(Constants.TRANSACTION_HEADER_STATUS.draft.v())) {

            request.setDocumentNumber(obj.getDocumentNumber());
            request.setTransStage(obj.getTransStage());

            MapperUtils.copyWithoutAudit(request, obj);
            if (listItem.size() > 0) {
                for (var itemDTO : request.getItems()) {

                    if (itemDTO.getId() == null) {
                        ApTransDetails item = ApTransDetails.of(cid, uid, itemDTO);
                        item.setApTransHeaderId(obj.getId());
                        item.setCompanyId(cid);
                        item.setCreateBy(uid);
                        item.setUpdateBy(uid);
                        item.setStatus(Constants.ENTITY_ACTIVE);

                        if (itemDTO.getLocalAmount() != null || itemDTO.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                            apTransDetailsRepo.save(item);
                        }

                    }

                    for (var item : listItem) {
                        if (item.getId().equals(itemDTO.getId())) {

                            MapperUtils.copyWithoutAudit(itemDTO, item);

                            if (itemDTO.getLocalAmount() != null || itemDTO.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                                item.setUpdateBy(uid);
                                if ((item.getLocalAmount().compareTo(BigDecimal.ZERO) > 0) && item.getRecordType() == Constants.TRANSACTION_RECORD_TYPE_HOLD) {
                                    item.setLocalAmount(item.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                                }
                                if ((item.getBaseAmount().compareTo(BigDecimal.ZERO) > 0) && item.getRecordType() == Constants.TRANSACTION_RECORD_TYPE_HOLD) {
                                    item.setBaseAmount(item.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                                }

                                item = apTransDetailsRepo.save(item);

                                ApTransDetails finalItem = item;
                                var co = listCo.stream().filter(x -> x.getTransactionItemId().equals(finalItem.getId())).findFirst().orElse(new CoElement());
                                MapperUtils.copyWithoutAudit(itemDTO, co);
                                co.setUpdateBy(uid);
                                coElementRepo.save(co);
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

        var invoice = invoiceRepo.findByCompanyIdAndTransHeaderIdAndStatus(cid, request.getId(), Constants.ENTITY_ACTIVE).orElse(new Invoice());

        if (!invoice.isNew()) {
            invoice.setInvoiceFormat(request.getInvoiceFormat());
            invoice.setInvoiceNumber(request.getInvoiceNo());
            invoice.setInvoiceSign(request.getInvoiceSign());
            invoice.setUpdateBy(uid);
            invoiceRepo.save(invoice);
        } else {
            invoice.setInvoiceFormat(request.getInvoiceFormat());
            invoice.setInvoiceNumber(request.getInvoiceNo());
            invoice.setInvoiceSign(request.getInvoiceSign());
            invoice.setTransHeaderId(request.getId());
            invoice.setCompanyId(cid);
            invoice.setCreateBy(uid);
            invoice.setUpdateBy(uid);
            invoice.setStatus(Constants.ENTITY_ACTIVE);
            invoiceRepo.save(invoice);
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

    public ApTransHeaderDTO markDelete(Long cid, String uid, Long id) {
        ApTransHeader obj =
                repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(TransactionHeader.class, id));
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
    public ApTransHeaderDTO findByCompanyIdAndId(Long cid, Long id) {
        ApTransHeader obj = repo.findByCompanyIdAndId(cid, id).orElse(new ApTransHeader());
        return obj.toDTO();
    }

    public List<Map<String, Object>> list(Long cid, String uid, Long vendorId) {
        return repo.list(cid, vendorId);
    }

    public ApTransHeaderDTO create(Long cid, String uid, CreateApTransHeaderDTO request) {
//        validateTransactionSequence(cid, request);

        ApTransHeaderDTO apTransHeaderDTO = ApTransHeader.toDTOFromApTransHeader(cid, uid, request);
        var result = createSingleArTransHeader(cid, uid, apTransHeaderDTO);

        var invoiceDTO = new InvoiceDTO();
        invoiceDTO.setTransHeaderId(result.getId());
        invoiceDTO.setInvoiceFormat(request.getInvoiceFormat());
        invoiceDTO.setInvoiceNumber(request.getInvoiceNo());
        invoiceDTO.setInvoiceSign(request.getInvoiceSign());

        var resultInvoice = invoiceService.create(cid, uid, invoiceDTO);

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
            item.setApTransHeaderId(result.getId());

            ApTransDetails transDetail = ApTransDetails.of(cid, uid, item);

            transDetail.setCompanyId(cid);
            transDetail.setCreateBy(uid);
            transDetail.setUpdateBy(uid);
            transDetail.setStatus(Constants.ENTITY_ACTIVE);

            CoElementDTO coElementDTO = CoElement.toDTOFromApDetailsDTO(cid, uid, item);
            CoElement coElement = CoElement.of(cid, uid, coElementDTO);

            coElement.setCompanyId(cid);
            coElement.setCreateBy(uid);
            coElement.setUpdateBy(uid);
            coElement.setStatus(Constants.ENTITY_INACTIVE);


            if (transDetail.getLocalAmount() != null) {
                if (transDetail.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                    if ((transDetail.getLocalAmount().compareTo(BigDecimal.ZERO) > 0) && transDetail.getRecordType() == Constants.TRANSACTION_RECORD_TYPE_HOLD) {
                        transDetail.setLocalAmount(transDetail.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                    if ((transDetail.getBaseAmount().compareTo(BigDecimal.ZERO) > 0) && transDetail.getRecordType() == Constants.TRANSACTION_RECORD_TYPE_HOLD) {
                        transDetail.setBaseAmount(transDetail.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                    transDetail = apTransDetailsRepo.save(transDetail);

                    if (listAccountIdType1.contains(transDetail.getAccountId()) || listAccountIdType3.contains(transDetail.getAccountId())) {
                        coElement.setTransactionItemId(transDetail.getId());
                        coElementRepo.save(coElement);
                    }

                }
            }


        }

        return result;
    }

    public List<ApTransHeaderDTO> createMulti(Long cid, String uid, List<CreateApTransHeaderDTO> requestDTOs) {
//        validateTransactionSequence(cid, request);

        var result = new ArrayList<ApTransHeaderDTO>();

        for (CreateApTransHeaderDTO request : requestDTOs) {

            var apTransHeaderDTO = create(cid, uid, request);

            result.add(apTransHeaderDTO);
        }

        return result;
    }


    public List<ApTransHeaderDTO> massChangeStage(Long cid, String uid, List<ApproveRequest> items) {
        var result = new ArrayList<ApTransHeaderDTO>();

        for (ApproveRequest item : items) {
            var apTransHeaderDTO = changeStage(cid, uid, item);
            result.add(apTransHeaderDTO);
        }

        return result;
    }


    public ApTransHeaderDTO changeStage(Long cid, String uid, ApproveRequest request) {

        var salePerson = erpMdModuleService.getSalePersonByUid(cid, uid);

        var apTransHeader = repo.findByCompanyIdAndId(cid, request.getHeaderId()).orElse(new ApTransHeader());


        var invoiceFormatId = erpMdModuleService.getDocumentType(cid, uid, apTransHeader.getDocumentTypeId()).getInvoiceFormatId();

        if (!request.getStage().equals(apTransHeader.getTransStage())) {

            if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {

                apTransHeader.setApproveBy(salePerson.getId());
                apTransHeader.setApproveDate(new Date());

                apTransHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());

                var transHeaderDTO = ApTransHeaderDTO.toTransactionHeaderDTO(apTransHeader.toDTO());
                transHeaderDTO.setInvoiceFormatId(invoiceFormatId);

                var glHeaderDTO = transactionHeaderService.createSingleTransactionHeader(cid, uid, transHeaderDTO);

                var listApDetails = apTransDetailsRepo.findAllByCompanyIdAndApTransHeaderIdAndStatus(cid,
                        apTransHeader.getId(), Constants.ENTITY_ACTIVE);

                for (var apDetails : listApDetails) {

                    var itemDTO = ApTransDetailDTO.toTransactionItemDTO(apDetails, glHeaderDTO);
                    var resultItemDTO = transactionItemService.create(cid, uid, itemDTO);

                    AccountHistoryDTO dto = new AccountHistoryDTO();

                    dto.setAccountId(resultItemDTO.getAccountId());
                    dto.setPeriodId(glHeaderDTO.getPeriodId());
                    dto.setCompanyCodeId(salePerson.getCompanyCodeId());

                    if (resultItemDTO.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                        dto.setDebitAmount(resultItemDTO.getTransactionAmount());
                        dto.setCreditAmount(BigDecimal.ZERO);
                    }

                    if (resultItemDTO.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_HOLD)) {
                        dto.setCreditAmount(resultItemDTO.getTransactionAmount());
                        dto.setDebitAmount(BigDecimal.ZERO);
                    }

                    accountHistoryService.create(cid, uid, dto);
                }

            } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
                apTransHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.reject.v());
            } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
                apTransHeader.setTransStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
            }

            apTransHeader.setUpdateBy(uid);

            var exchangeRate = erpMdModuleService.getExchangeRate(cid, uid, apTransHeader.getExchangeRateId());
            apTransHeader.setFromCurrencyId(exchangeRate.getFromCurrency());

            var period = erpMdModuleService.getPeriod(cid, uid, apTransHeader.getPeriodId());
            apTransHeader.setFiscalYearId(period.getFiscalYearId());

            var result = repo.save(apTransHeader);

            return result.toDTO();

        }

        return apTransHeader.toDTO();

    }


    public ApTransHeaderDTO updateTransHeader(Long cid, String uid, Long id, ApTransHeaderDTO request) {

        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);

        var apTransHeader = repo.findByCompanyIdAndId(cid, id).orElse(new ApTransHeader());

        if (apTransHeader.isNew()) {
            throw new BusinessException("transaction-header-not-found");
        }

        MapperUtils.copyWithoutAudit(request, apTransHeader);

        apTransHeader.setSalePersonId(salePersonDTO.getId());
        apTransHeader.setCompanyId(cid);
        apTransHeader.setCreateBy(uid);
        apTransHeader.setUpdateBy(uid);
        apTransHeader.setStatus(Constants.ENTITY_ACTIVE);
        apTransHeader = repo.save(apTransHeader);

        return apTransHeader.toDTO();

    }

//    public List<ApDoc> listByVendorIdAndType(Long cid, String uid, Long vendorId) {
//
//        var result = new ArrayList<ApDoc>();
//
//        var listAccount = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.customer.v());
//
//        var listAccountIds = new ArrayList<Long>();
//
//
//        for (var account : listAccount) {
//            listAccountIds.add(account.getId());
//        }
//
//        var types = new ArrayList<Integer>();
//        types.add(1);
//        types.add(2);
//
//
//        var listApTrans = repo.listByVendorId(cid, vendorId, types); //byType
//
//        if (listApTrans.isEmpty()) {
//            return null;
//        }
//
//        var listVendorIds = new HashSet<Long>();
//
//        for (ApTransHeader apTransHeader : listApTrans) {
//            listVendorIds.add(apTransHeader.getVendorId());
//        }
//
//        var listCustomer = erpMdModuleService.listCustomerByIds(cid, uid, listCustomerIds);
//
//        var listArTransIds = new ArrayList<Long>();
//
//        for (ArTransHeader arTransHeader : listArTrans) {
//            listArTransIds.add(arTransHeader.getId());
//        }
//
//        var listInvoice = invoiceRepo.findByCompanyIdAndArTransHeaderIdInAndStatus(cid, listArTransIds, Constants.ENTITY_ACTIVE);
//
//        if (!listArTrans.isEmpty()) {
//
//            for (ArTransHeader arTrans : listArTrans) {
//
//                var listDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndAccountIdInAndStatus(cid, arTrans.getId(), listAccountIds, Constants.ENTITY_ACTIVE);
//
//                var invoice = listInvoice.stream().filter(x -> x.getArTransHeaderId().equals(arTrans.getId())).findFirst().orElse(new Invoice());
//
//                for (var details : listDetails) {
//
//                    var arDoc = ArDoc.ofFromTransHeader(arTrans);
//
//                    var customerDTO = listCustomer.stream().filter(x -> x.getId().equals(arTrans.getCustomerId())).findFirst().orElse(new CustomerDTO());
//
//                    arDoc.setCustomerId(customerDTO.getId());
//                    arDoc.setCustomerName(customerDTO.getCustomerName());
//
//                    arDoc.setAccountId(details.getAccountId());
//                    arDoc.setItemId(details.getId());
//                    arDoc.setBaseAmount(details.getBaseAmount());
//                    arDoc.setLocalAmount(details.getLocalAmount());
//                    arDoc.setDescription(details.getDescription());
//                    arDoc.setInvoiceId(invoice.getId());
//                    arDoc.setInvoiceNumber(invoice.getInvoiceNumber());
//
//                    result.add(arDoc);
//                }
//
//            }
//        }
//
//        return result;
//    }
//
//    public Page<ArDocument> searchAllDocument(Long cid, String uid, Long customerId, Date fromDate, Date toDate, String search, String transStageIds, Pageable pageable) {
//
//        var listArDocument = new ArrayList<ArDocument>();
//
//        var listTransStageIds = new ArrayList<Integer>();
//
//        for (String x : transStageIds.split(",")) {
//            listTransStageIds.add(Integer.parseInt(x));
//        }
//
//
//        if (toDate != null) {
//            Calendar c = Calendar.getInstance();
//            c.setTime(toDate);
//            c.add(Calendar.DATE, 1);
//            toDate = c.getTime();
//        }
//
//        var listAccount = erpMdModuleService.listByAccountCode(cid, uid, "131"); //đầu tài khoản
//        var listAccountIds = new ArrayList<Long>();
//
//        for (AccountDTO account : listAccount) {
//            listAccountIds.add(account.getId());
//        }
//
//        var listArTrans = repo.listByCompanyIdAndCustomerId(cid, customerId, fromDate, toDate, search, listTransStageIds);
//
//        var listArTransIds = new ArrayList<Long>();
//
//        for (ArTransHeader arTransHeader : listArTrans) {
//            listArTransIds.add(arTransHeader.getId());
//        }
//
//        var listInvoice = invoiceRepo.findByCompanyIdAndArTransHeaderIdInAndStatus(cid, listArTransIds, Constants.ENTITY_ACTIVE);
//
//        if (!listArTrans.isEmpty()) {
//            for (ArTransHeader arTransHeader : listArTrans) {
//
//                var invoice = listInvoice.stream().filter(x -> x.getArTransHeaderId().equals(arTransHeader.getId())).findFirst().orElse(new Invoice());
//
//                var arDocument = new ArDocument();
//
//                var listDetails = arTransDetailsRepo.findAllByCompanyIdAndArTransHeaderIdAndAccountIdNotInAndStatus(cid, arTransHeader.getId(), listAccountIds, Constants.ENTITY_ACTIVE);
//
//                var amount = BigDecimal.ZERO;
//
//                for (var paymentDetails : listDetails) {
//                    amount = amount.add(paymentDetails.getLocalAmount());
//                }
//
//                arDocument = ArDocument.toDTOFromArTrans(arTransHeader.toDTO());
//                arDocument.setTotalPaymentAmount(amount);
//
//                if (!invoice.isNew()) {
//                    arDocument.setInvoiceId(invoice.getId());
//                    arDocument.setInvoiceNumber(invoice.getInvoiceNumber());
//                }
//
//                listArDocument.add(arDocument);
//
//            }
//        }
//
//        int start = (int) pageable.getOffset();
//
//        final int end = Math.min((start + pageable.getPageSize()), listArDocument.size());
//
//        final Page<ArDocument> result = new PageImpl<>(listArDocument.subList(start, end), pageable, listArDocument.size());
//
//        return result;
//    }
}
