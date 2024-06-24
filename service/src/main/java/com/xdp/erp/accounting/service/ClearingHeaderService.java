package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.ClearingDetailsDTO;
import com.xdp.erp.accounting.dto.ClearingDocDTO;
import com.xdp.erp.accounting.dto.ClearingHeaderDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.CreateClearingHeaderDTO;
import com.xdp.erp.accounting.request.oldMd.ApproveRequest;
import com.xdp.erp.md.share.dto.AccountDTO;
import com.xdp.erp.md.share.dto.DeleteDTO;
import com.xdp.erp.md.share.dto.DocumentTypeDTO;
import com.xdp.erp.md.share.dto.PrintFormatLogDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.lib.utils.MapUtils;
import com.xdp.lib.utils.MapUtils;
import com.xdp.lib.utils.MapperUtils;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import javax.validation.Payload;
import java.math.BigDecimal;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional
@Log4j2
public class ClearingHeaderService {
    private final ClearingHeaderRepo repo;

    private final ClearingDetailsRepo clearingDetailsRepo;

    private final ErpMdModuleService erpMdModuleService;

    private final CreateInvoiceFormatService createInvoiceFormatService;

    private final ApTransDetailsService apTransDetailService;

    private final ApTransDetailsRepo apTransDetailsRepo;

    private final ApTransHeaderRepo apTransHeaderRepo;

    private final ArTransDetailsService arTransDetailService;

    private final ArTransDetailsRepo arTransDetailsRepo;

    private final ArTransHeaderRepo arTransHeaderRepo;

    private final CoElementRepo coElementRepo;

    public ClearingHeaderService(ClearingHeaderRepo repo, ClearingDetailsRepo clearingDetailsRepo, ErpMdModuleService erpMdModuleService, CreateInvoiceFormatService createInvoiceFormatService, ApTransDetailsService apTransDetailService, ApTransDetailsRepo apTransDetailsRepo, ApTransHeaderRepo apTransHeaderRepo, ArTransDetailsService arTransDetailService, ArTransDetailsRepo arTransDetailsRepo, ArTransHeaderRepo arTransHeaderRepo, CoElementRepo coElementRepo) {
        this.repo = repo;
        this.clearingDetailsRepo = clearingDetailsRepo;
        this.erpMdModuleService = erpMdModuleService;
        this.createInvoiceFormatService = createInvoiceFormatService;
        this.apTransDetailService = apTransDetailService;
        this.apTransDetailsRepo = apTransDetailsRepo;
        this.apTransHeaderRepo = apTransHeaderRepo;
        this.arTransDetailService = arTransDetailService;
        this.arTransDetailsRepo = arTransDetailsRepo;
        this.arTransHeaderRepo = arTransHeaderRepo;
        this.coElementRepo = coElementRepo;
    }


    /**
     * create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/

    public CreateClearingHeaderDTO create(Long cid, String uid, CreateClearingHeaderDTO request) {
//        valid(cid, request);

        var result = new CreateClearingHeaderDTO();

        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);

        ClearingHeader obj = ClearingHeader.of(request);

        if (request.getTransactionStage() == null) {
            request.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.draft.v());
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

        DocumentTypeDTO documentTypeDTO = erpMdModuleService.getDocumentType(cid, uid, request.getDocumentTypeId());

        if(documentTypeDTO.getPrintFormatId() != null) {
            PrintFormatLogDTO printFormatLogDTO = new PrintFormatLogDTO();
            printFormatLogDTO.setHeaderTransId(obj.getId());
            printFormatLogDTO.setPrintFormatId(documentTypeDTO.getPrintFormatId());
            printFormatLogDTO.setPostingDate(request.getPostingDate());


            var printFormatLog = erpMdModuleService.createPrintFormatLog(cid, uid, printFormatLogDTO);
            obj.setPrintFormatNumber(printFormatLog.getFormat());
        }

        obj = repo.save(obj);

        result = obj.toCreateClearingHeaderDTO();

        var resultItemDTO = new ArrayList<ClearingDetailsDTO>();

        List<ClearingDetails> clearingDetails = new ArrayList<>();

        List<CoElement> coElements = new ArrayList<>();


        for (var itemDTO : request.getItems()) {

            itemDTO.setClearingHeaderId(obj.getId());

            var details = ClearingDetails.of(cid, uid, itemDTO);

            /**
             * create items from new transaction
             **/

            if (request.getPostingType() == null || request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.common.v())) {

                if (details.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {

                    if (details.getLocalAmount() != null) {
                        if (details.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                            details.setLocalAmount(details.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                        }
                    }

                    if (details.getBaseAmount() != null){
                        details.setBaseAmount(details.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                }

            }

            /**
             * create items from old transaction
             **/

            else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.invert.v())) { //ghi dao

                details.setRecordType(details.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT) ? Constants.TRANSACTION_RECORD_TYPE_DEBIT : Constants.TRANSACTION_RECORD_TYPE_CREDIT);

                if (details.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                    details.setLocalAmount(details.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                    details.setBaseAmount(details.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                }

            } else if (request.getPostingType().equals(Constants.TRANSACTION_POSTING_TYPE.negative.v())) { // ghi am

                if (details.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                    details.setLocalAmount(details.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                    details.setBaseAmount(details.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                }

            }

//            /**
//             * process clearing status when cancel transaction
//             **/
//            if (request.getReferenceDocument() != null) {
//                var clearingDetails = clearingDetailsRepo.findByCompanyIdAndId(cid, itemDTO.getReferenceItemId());
//
//                if (clearingDetails.isPresent()) {
//                    clearingDetails.get().setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
//                    clearingDetails.get().setUpdateBy(uid);
//                    clearingDetailsRepo.save(clearingDetails.get());
//                }
//            }
//            /**
//             * End process clearing status when cancel transaction
//             **/

            details.setCompanyId(cid);
            details.setCreateBy(uid);
            details.setUpdateBy(uid);
            details.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
            if (details.getLocalAmount() != null) {
                if (details.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                    if ((details.getLocalAmount().compareTo(BigDecimal.ZERO) > 0) && details.getRecordType() == Constants.TRANSACTION_RECORD_TYPE_CREDIT) {
//                        details.setLocalAmount(details.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                    if ((details.getBaseAmount().compareTo(BigDecimal.ZERO) > 0) && details.getRecordType() == Constants.TRANSACTION_RECORD_TYPE_CREDIT) {
//                        details.setBaseAmount(details.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                }
            }


            CoElement coElement = new CoElement();
            coElement.setTransactionHeaderId(null);
            coElement.setTransactionItemId(null);
            coElement.setAccountId(details.getAccountId());
            coElement.setRecordType(details.getRecordType());
            coElement.setOriginalAmount(details.getBaseAmount());
            coElement.setLocalAmount(details.getLocalAmount());
            coElement.setDescription(details.getDescription());
            coElement.setSegment01(itemDTO.getSegment01());
            coElement.setSegment02(itemDTO.getSegment02());
            coElement.setSegment03(itemDTO.getSegment03());
            coElement.setSegment04(itemDTO.getSegment04());
            coElement.setSegment05(itemDTO.getSegment05());
            coElement.setSegment06(itemDTO.getSegment06());
            coElement.setSegment07(itemDTO.getSegment07());
            coElement.setSegment08(itemDTO.getSegment08());
            coElement.setSegment09(itemDTO.getSegment09());
            coElement.setSegment10(itemDTO.getSegment10());


            clearingDetails.add(details);
            coElements.add(coElement);
//            details = clearingDetailsRepo.save(details);
//            resultItemDTO.add(details.toDTO());
        }

        clearingDetails= clearingDetailsRepo.saveAll(clearingDetails);

        ClearingHeader finalObj = obj;
        Iterator<CoElement> coElementIterator = coElements.iterator();

        for (int i = 0; i < clearingDetails.size(); i++) {
            if (coElementIterator.hasNext()) {
                CoElement coElement = coElementIterator.next();
                coElement.setTransactionHeaderId(finalObj.getId());
                coElement.setTransactionItemId(clearingDetails.get(i).getId());
                coElement.setCompanyId(cid);
                coElement.setCreateBy(uid);
                coElement.setUpdateBy(uid);
            } else {
                break;
            }
        }

        coElements =coElementRepo.saveAll(coElements);

        result.setItems(MapperUtils.map(clearingDetails,ClearingDetailsDTO.class));

        return result;
    }

//    public Page<Map<String, Object>> search(Long cid, String uid, String search, String transactionTypeIds, String exchangeRateIds, String transactionStages, Date fromDate, Date toDate, Pageable pageable) {
//
//        var transactionTypeIdsToQuery = new ArrayList<Long>();
//        var exchangeRateIdsToQuery = new ArrayList<Long>();
//        var transactionStagesToQuery = new ArrayList<Integer>();
//
//        for (String x : transactionTypeIds.split(",")) {
//            transactionTypeIdsToQuery.add(Long.parseLong(x));
//        }
//
//        for (String x : exchangeRateIds.split(",")) {
//            exchangeRateIdsToQuery.add(Long.parseLong(x));
//        }
//
//        for (String x : transactionStages.split(",")) {
//            transactionStagesToQuery.add(Integer.parseInt(x));
//        }
//
//        if (toDate != null) {
//            Calendar c = Calendar.getInstance();
//            c.setTime(toDate);
//            c.add(Calendar.DATE, 1);
//            toDate = c.getTime();
//        }
//
//        var result = repo.search(cid, StringUtils.lowerCase(search), transactionTypeIdsToQuery, exchangeRateIdsToQuery, transactionStagesToQuery, fromDate, toDate, pageable);
//
//        return result;
//    }

    /**
     * delete Account
     * cid : id of company update
     * uid: id of user update
     * id: id of record
     **/

    public ClearingHeaderDTO markDelete(Long cid, String uid, Long id) {
        ClearingHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(ClearingHeader.class, id));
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
    public ClearingHeaderDTO findByCompanyIdAndId(Long cid, Long id) {
        ClearingHeader obj = repo.findByCompanyIdAndId(cid, id).orElse(new ClearingHeader());
        return obj.toDTO();
    }

    public List<CreateClearingHeaderDTO> createMulti(Long cid, String uid, List<CreateClearingHeaderDTO> requestDTOs) {
//        validateTransactionSequence(cid, request);

        var result = new ArrayList<CreateClearingHeaderDTO>();

        for (CreateClearingHeaderDTO request : requestDTOs) {

            var arTransHeaderDTO = create(cid, uid, request);

            result.add(arTransHeaderDTO);
        }

        return result;
    }


    public List<ClearingHeaderDTO> massChangeStage(Long cid, String uid, List<ApproveRequest> items) {
        var result = new ArrayList<ClearingHeaderDTO>();

        for (ApproveRequest item : items) {
            var clearingHeaderDTO = changeStage(cid, uid, item);
            result.add(clearingHeaderDTO);
        }

        return result;
    }


    public ClearingHeaderDTO changeStage(Long cid, String uid, ApproveRequest request) {

        var salePerson = erpMdModuleService.getSalePersonByUid(cid, uid);

        var clearingHeader = repo.findByCompanyIdAndId(cid, request.getHeaderId()).orElse(new ClearingHeader());

        if (!request.getStage().equals(clearingHeader.getTransactionStage())) {

            if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {

//                clearingHeader.setApprovedBy(salePerson.getId());
//                clearingHeader.setApprovedDate(new Date());

                clearingHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
            }

        } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
            clearingHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.reject.v());

            var clearingDetails = clearingDetailsRepo.findAllByCompanyIdAndClearingHeaderIdAndStatus(cid, request.getHeaderId(), Constants.ENTITY_ACTIVE);

            var referenceItemIds = new HashSet<Long>();

            referenceItemIds.addAll(clearingDetails.stream().map(ClearingDetails::getReferenceItemId).collect(Collectors.toSet()));

            var arTransDetails = arTransDetailsRepo.findByCompanyIdAndIdIn(cid, referenceItemIds);

            if (arTransDetails.size() > 0 ) {
                for (ArTransDetails arTransDetail : arTransDetails) {
                    arTransDetail.setClearingStatus(Constants.CONTRA_STATUS_OPEN);
                    arTransDetail.setUpdateBy(uid);
                    arTransDetailsRepo.save(arTransDetail);
                }
            }

            var apTransDetails = apTransDetailsRepo.findByCompanyIdAndIdIn(cid, referenceItemIds);

            if (apTransDetails.size() > 0 ) {
                for (ApTransDetails apTransDetail : apTransDetails) {
                    apTransDetail.setClearingStatus(Constants.CONTRA_STATUS_OPEN);
                    apTransDetail.setUpdateBy(uid);
                    apTransDetailsRepo.save(apTransDetail);
                }
            }

        } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
            clearingHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
        }

        clearingHeader.setUpdateBy(uid);

        var result = repo.save(clearingHeader);

        return result.toDTO();

    }

    public List<ClearingDocDTO> listByCustomerIdAndType(Long cid, String uid, String search, String customerIds, String accountIds, Date fromDate, Date toDate, Integer clearingStatus, Long currencyId, Integer recordType, Integer debitStatus) throws ParseException {

        var result = new ArrayList<ClearingDocDTO>();

        var listAccount = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.customer.v());

        Date debitStatusDate = toDate;

        if (toDate != null) {
            Calendar c = Calendar.getInstance();
            c.setTime(toDate);
            c.add(Calendar.DATE, 1);
            toDate = c.getTime();
        }

        var listAccountIds = new ArrayList<Long>();

        if (accountIds != null && !accountIds.isEmpty()) {
            for (var accountId : accountIds.split(",")) {
                listAccountIds.add(Long.parseLong(accountId));
            }
        } else {
            for (var account : listAccount) {
                listAccountIds.add(account.getId());
            }
        }

        var customerIdsQuery = new ArrayList<Long>();

        for (var customerId : customerIds.split(",")) {
            customerIdsQuery.add(Long.parseLong(customerId));
        }

        if (fromDate == null) {
            fromDate = new SimpleDateFormat("yyyy-MM-dd").parse("1900-01-01");
        }

        var listClearingTrans = repo.listByCustomerId(cid, search, customerIdsQuery, listAccountIds, clearingStatus, currencyId, fromDate, toDate, recordType); //byType

        if (listClearingTrans.size() > 0) {
            for (var clearingTrans : listClearingTrans) {
                var clearingDocDTO = new ClearingDocDTO();
                Long customerId = Long.parseLong(clearingTrans.get("customerId").toString());
                Long customerIdHeader = Long.parseLong(clearingTrans.get("customerIdHeader").toString());
                if (customerId.equals(customerIdHeader)) {
                    //clearingHeaderId
                    clearingDocDTO.setClearingHeaderId(Long.parseLong(clearingTrans.get("clearingHeaderId").toString()));
                    //clearingDeatailsId
                    clearingDocDTO.setClearingDetailsId(Long.parseLong(clearingTrans.get("clearingDetailsId").toString()));
                    //clearingStatus
                    clearingDocDTO.setClearingStatus(Integer.parseInt(clearingTrans.get("clearingStatus").toString()));
                    //documentNumber
                    clearingDocDTO.setDocumentNumber(clearingTrans.get("documentNumber").toString());
                    //postingDate
                    clearingDocDTO.setPostingDate((Date) clearingTrans.get("postingDate"));
                    //recordType
                    clearingDocDTO.setRecordType(Integer.parseInt(clearingTrans.get("recordType").toString()));
                    //accountId
                    if (clearingTrans.get("accountId") != null) {
                        clearingDocDTO.setAccountId(Long.parseLong(clearingTrans.get("accountId").toString()));
                    }
                    //documentNumberHeader
                    if (clearingTrans.get("documentNumberHeader") != null) {
                        clearingDocDTO.setDocumentNumberHeader(clearingTrans.get("documentNumberHeader").toString());
                    }
                    //dueDate
                    if (clearingTrans.get("dueDate") != null) {
                        clearingDocDTO.setDueDate((Date) clearingTrans.get("dueDate"));
                        if (debitStatusDate != null) {
                            SimpleDateFormat sdformat = new SimpleDateFormat("yyyy-MM-dd");
                            Date dueDateCompare = sdformat.parse(sdformat.format(clearingDocDTO.getDueDate()));
                            Date toDateCompare = sdformat.parse(sdformat.format(debitStatusDate));
                            if (dueDateCompare.compareTo(toDateCompare) < 0) {
                                clearingDocDTO.setDebitStatus(Constants.DEBIT_STATUS.afterDue.v());
                            }
                            if (dueDateCompare.compareTo(toDateCompare) == 0) {
                                clearingDocDTO.setDebitStatus(Constants.DEBIT_STATUS.due.v());
                            }
                            if (dueDateCompare.compareTo(toDateCompare) > 0) {
                                clearingDocDTO.setDebitStatus(Constants.DEBIT_STATUS.beforeDue.v());
                            }
                        }
                    }
                    //customerId
                    if (clearingTrans.get("customerId") != null) {
                        clearingDocDTO.setCustomerId(Long.parseLong(clearingTrans.get("customerId").toString()));
                    }
                    //vendorId
                    if (clearingTrans.get("vendorId") != null) {
                        clearingDocDTO.setVendorId(Long.parseLong(clearingTrans.get("vendorId").toString()));
                    }
                    //baseAmount
                    clearingDocDTO.setBaseAmount(new BigDecimal(clearingTrans.get("baseAmount").toString()));
                    //localAmount
                    clearingDocDTO.setLocalAmount(new BigDecimal(clearingTrans.get("localAmount").toString()));
                    //description
                    if (clearingTrans.get("description") != null) {
                        clearingDocDTO.setDescription(clearingTrans.get("description").toString());
                    }
                    //fromCurrencyId
                    if (clearingTrans.get("fromCurrencyId") != null) {
                        clearingDocDTO.setFromCurrencyId(Long.parseLong(clearingTrans.get("fromCurrencyId").toString()));
                    }
                    if (debitStatus == null) {
                        result.add(clearingDocDTO);
                    } else if (debitStatus == clearingDocDTO.getDebitStatus() && clearingDocDTO.getClearingStatus() == Constants.CONTRA_STATUS_OPEN) {
                        result.add(clearingDocDTO);
                    }
                }
            }
        }

        return result;
    }

    public List<ClearingDocDTO> listByVendorIdAndType(Long cid, String uid, String search, String vendorIds, String accountIds, Date fromDate, Date toDate, Integer clearingStatus, Long currencyId, Integer recordType, Integer debitStatus) throws ParseException {

        var result = new ArrayList<ClearingDocDTO>();

        var listAccount = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.vendor.v());

        Date debitStatusDate = toDate;

        if (toDate != null) {
            Calendar c = Calendar.getInstance();
            c.setTime(toDate);
            c.add(Calendar.DATE, 1);
            toDate = c.getTime();
        }

        var listAccountIds = new ArrayList<Long>();

        if (accountIds != null && !accountIds.isEmpty()) {
            for (var accountId : accountIds.split(",")) {
                listAccountIds.add(Long.parseLong(accountId));
            }
        } else {
            for (var account : listAccount) {
                listAccountIds.add(account.getId());
            }
        }

        var vendorIdsQuery = new ArrayList<Long>();

        for (var vendorId : vendorIds.split(",")) {
            vendorIdsQuery.add(Long.parseLong(vendorId));
        }

        if (fromDate == null) {
            fromDate = new SimpleDateFormat("yyyy-MM-dd").parse("1900-01-01");
        }

        var listClearingTrans = repo.listByVendorId(cid, search, vendorIdsQuery, listAccountIds, clearingStatus, currencyId, fromDate, toDate, recordType); //byType

        if (listClearingTrans.size() > 0) {
            for (var clearingTrans : listClearingTrans) {
                var clearingDocDTO = new ClearingDocDTO();
                Long vendorId = Long.parseLong(clearingTrans.get("vendorId").toString());
                Long vendorIdHeader = Long.parseLong(clearingTrans.get("vendorIdHeader").toString());
                if (vendorId.equals(vendorIdHeader)) {
                    //clearingHeaderId
                    clearingDocDTO.setClearingHeaderId(Long.parseLong(clearingTrans.get("clearingHeaderId").toString()));
                    //clearingDetailsId
                    clearingDocDTO.setClearingDetailsId(Long.parseLong(clearingTrans.get("clearingDetailsId").toString()));
                    //clearingStatus
                    clearingDocDTO.setClearingStatus(Integer.parseInt(clearingTrans.get("clearingStatus").toString()));
                    //documentNumber
                    clearingDocDTO.setDocumentNumber(clearingTrans.get("documentNumber").toString());
                    //postingDate
                    clearingDocDTO.setPostingDate((Date) clearingTrans.get("postingDate"));
                    //recordType
                    clearingDocDTO.setRecordType(Integer.parseInt(clearingTrans.get("recordType").toString()));
                    //accountId
                    if (clearingTrans.get("accountId") != null) {
                        clearingDocDTO.setAccountId(Long.parseLong(clearingTrans.get("accountId").toString()));
                    }
                    //documentNumberHeader
                    if (clearingTrans.get("documentNumberHeader") != null) {
                        clearingDocDTO.setDocumentNumberHeader(clearingTrans.get("documentNumberHeader").toString());
                    }
                    //dueDate
                    if (clearingTrans.get("dueDate") != null) {
                        clearingDocDTO.setDueDate((Date) clearingTrans.get("dueDate"));
                        if (debitStatusDate != null) {
                            SimpleDateFormat sdformat = new SimpleDateFormat("yyyy-MM-dd");
                            Date dueDateCompare = sdformat.parse(sdformat.format(clearingDocDTO.getDueDate()));
                            Date toDateCompare = sdformat.parse(sdformat.format(debitStatusDate));
                            if (dueDateCompare.compareTo(toDateCompare) < 0) {
                                clearingDocDTO.setDebitStatus(Constants.DEBIT_STATUS.afterDue.v());
                            }
                            if (dueDateCompare.compareTo(toDateCompare) == 0) {
                                clearingDocDTO.setDebitStatus(Constants.DEBIT_STATUS.due.v());
                            }
                            if (dueDateCompare.compareTo(toDateCompare) > 0) {
                                clearingDocDTO.setDebitStatus(Constants.DEBIT_STATUS.beforeDue.v());
                            }
                        }
                    }
                    //customerId
                    if (clearingTrans.get("customerId") != null) {
                        clearingDocDTO.setCustomerId(Long.parseLong(clearingTrans.get("customerId").toString()));
                    }
                    //vendorId
                    if (clearingTrans.get("vendorId") != null) {
                        clearingDocDTO.setVendorId(Long.parseLong(clearingTrans.get("vendorId").toString()));
                    }
                    //baseAmount
                    clearingDocDTO.setBaseAmount(new BigDecimal(clearingTrans.get("baseAmount").toString()));
                    //localAmount
                    clearingDocDTO.setLocalAmount(new BigDecimal(clearingTrans.get("localAmount").toString()));
                    //description
                    if (clearingTrans.get("description") != null) {
                        clearingDocDTO.setDescription(clearingTrans.get("description").toString());
                    }
                    //fromCurrencyId
                    if (clearingTrans.get("fromCurrencyId") != null) {
                        clearingDocDTO.setFromCurrencyId(Long.parseLong(clearingTrans.get("fromCurrencyId").toString()));
                    }
                    if (debitStatus == null) {
                        result.add(clearingDocDTO);
                    } else if (debitStatus == clearingDocDTO.getDebitStatus() && clearingDocDTO.getClearingStatus() == Constants.CONTRA_STATUS_OPEN) {
                        result.add(clearingDocDTO);
                    }
                }
            }
        }

        return result;
    }

    public List<ClearingDocDTO> searchByCustomerIdAndType(Long cid, String uid, Map<String, Object> payload) throws ParseException {

        String search = MapUtils.getString(payload,"search","#");
        List<Long> customerIds = (List<Long>) payload.get("customerIds");
        List<Long> accountIds =  (List<Long>) payload.get("accountIds");
        Integer clearingStatus=MapUtils.getInteger(payload,"clearingStatus",-1);
        List<Long> currencyIds = (List<Long>)payload.get("currencyIds");
        Date fromDate =MapUtils.getDate(payload,"fromDate");
        Date toDate =MapUtils.getDate(payload,"toDate");
        Integer recordType = MapUtils.getInteger(payload,"recordType",0);
        Integer debitStatus =MapUtils.getInteger(payload,"debitStatus");

        var result = new ArrayList<ClearingDocDTO>();

        var listAccount = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.customer.v());

        Date debitStatusDate = toDate;

        if (toDate != null) {
            Calendar c = Calendar.getInstance();
            c.setTime(toDate);
            c.add(Calendar.DATE, 1);
            toDate = c.getTime();
        }

        var listAccountIds = new ArrayList<Long>();

        if (accountIds != null && !accountIds.isEmpty()) {
            listAccountIds.addAll(accountIds);
        } else {
            for (var account : listAccount) {
                listAccountIds.add(account.getId());
            }
        }

        var customerIdsQuery = new ArrayList<Long>();

        customerIdsQuery.addAll(customerIds);

        if (fromDate == null) {
            fromDate = new SimpleDateFormat("yyyy-MM-dd").parse("1900-01-01");
        }

        var listClearingTrans = repo.searchByCustomerId(cid, search, customerIdsQuery, listAccountIds, clearingStatus, currencyIds, fromDate, toDate, recordType); //byType
        if (listClearingTrans.size() > 0) {
            for (var clearingTrans : listClearingTrans) {
                var clearingDocDTO = new ClearingDocDTO();
                Long customerId = Long.parseLong(clearingTrans.get("customerId").toString());
                Long customerIdHeader = Long.parseLong(clearingTrans.get("customerIdHeader").toString());
                if (customerId.equals(customerIdHeader)) {
                    //clearingHeaderId
                    clearingDocDTO.setClearingHeaderId(Long.parseLong(clearingTrans.get("clearingHeaderId").toString()));
                    //clearingDeatailsId
                    clearingDocDTO.setClearingDetailsId(Long.parseLong(clearingTrans.get("clearingDetailsId").toString()));
                    //clearingStatus
                    clearingDocDTO.setClearingStatus(Integer.parseInt(clearingTrans.get("clearingStatus").toString()));
                    //documentNumber
                    clearingDocDTO.setDocumentNumber(clearingTrans.get("documentNumber").toString());
                    //postingDate
                    clearingDocDTO.setPostingDate((Date) clearingTrans.get("postingDate"));
                    //recordType
                    clearingDocDTO.setRecordType(Integer.parseInt(clearingTrans.get("recordType").toString()));
                    //accountId
                    if (clearingTrans.get("accountId") != null) {
                        clearingDocDTO.setAccountId(Long.parseLong(clearingTrans.get("accountId").toString()));
                    }
                    //documentNumberHeader
                    if (clearingTrans.get("documentNumberHeader") != null) {
                        clearingDocDTO.setDocumentNumberHeader(clearingTrans.get("documentNumberHeader").toString());
                    }
                    //dueDate
                    if (clearingTrans.get("dueDate") != null) {
                        clearingDocDTO.setDueDate((Date) clearingTrans.get("dueDate"));
                        if (debitStatusDate != null) {
                            SimpleDateFormat sdformat = new SimpleDateFormat("yyyy-MM-dd");
                            Date dueDateCompare = sdformat.parse(sdformat.format(clearingDocDTO.getDueDate()));
                            Date toDateCompare = sdformat.parse(sdformat.format(debitStatusDate));
                            if (dueDateCompare.compareTo(toDateCompare) < 0) {
                                clearingDocDTO.setDebitStatus(Constants.DEBIT_STATUS.afterDue.v());
                            }
                            if (dueDateCompare.compareTo(toDateCompare) == 0) {
                                clearingDocDTO.setDebitStatus(Constants.DEBIT_STATUS.due.v());
                            }
                            if (dueDateCompare.compareTo(toDateCompare) > 0) {
                                clearingDocDTO.setDebitStatus(Constants.DEBIT_STATUS.beforeDue.v());
                            }
                        }
                    }
                    //customerId
                    if (clearingTrans.get("customerId") != null) {
                        clearingDocDTO.setCustomerId(Long.parseLong(clearingTrans.get("customerId").toString()));
                    }
                    //vendorId
                    if (clearingTrans.get("vendorId") != null) {
                        clearingDocDTO.setVendorId(Long.parseLong(clearingTrans.get("vendorId").toString()));
                    }
                    //baseAmount
                    clearingDocDTO.setBaseAmount(new BigDecimal(clearingTrans.get("baseAmount").toString()));
                    //localAmount
                    clearingDocDTO.setLocalAmount(new BigDecimal(clearingTrans.get("localAmount").toString()));
                    //description
                    if (clearingTrans.get("description") != null) {
                        clearingDocDTO.setDescription(clearingTrans.get("description").toString());
                    }
                    //fromCurrencyId
                    if (clearingTrans.get("fromCurrencyId") != null) {
                        clearingDocDTO.setFromCurrencyId(Long.parseLong(clearingTrans.get("fromCurrencyId").toString()));
                    }
                    if (debitStatus == null) {
                        result.add(clearingDocDTO);
                    } else if (debitStatus == clearingDocDTO.getDebitStatus() && clearingDocDTO.getClearingStatus() == Constants.CONTRA_STATUS_OPEN) {
                        result.add(clearingDocDTO);
                    }
                }
            }
        }

        return result;
    }



    public List<ClearingDocDTO> searchByVendorIdAndType(Long cid, String uid, Map<String, Object> payload) throws ParseException {

        String search = MapUtils.getString(payload,"search","#");
        List<Long> vendorIds = (List<Long>)payload.get("vendorIds");
        List<Long>  accountIds =(List<Long>)payload.get("accountIds");
        Integer clearingStatus=MapUtils.getInteger(payload,"clearingStatus",-1);
        List<Long> currencyIds = (List<Long>)payload.get("currencyIds");
        Date fromDate =MapUtils.getDate(payload,"fromDate");
        Date toDate =MapUtils.getDate(payload,"toDate");
        Integer recordType = MapUtils.getInteger(payload,"recordType",0);
        Integer debitStatus =MapUtils.getInteger(payload,"debitStatus");


        var result = new ArrayList<ClearingDocDTO>();

        var listAccount = erpMdModuleService.listByReconAccountType(cid, uid, Constants.RECON_ACCOUNT_TYPE.vendor.v());

        Date debitStatusDate = toDate;

        if (toDate != null) {
            Calendar c = Calendar.getInstance();
            c.setTime(toDate);
            c.add(Calendar.DATE, 1);
            toDate = c.getTime();
        }

        var listAccountIds = new ArrayList<Long>();

        if (accountIds != null && !accountIds.isEmpty()) {
            listAccountIds.addAll(accountIds);
        } else {
            for (AccountDTO dto : listAccount) {
                listAccountIds.add(dto.getId());
            }
        }


        if (fromDate == null) {
            fromDate = new SimpleDateFormat("yyyy-MM-dd").parse("1900-01-01");
        }

        var listClearingTrans = repo.searchByVendorId(cid, search, vendorIds, listAccountIds, clearingStatus, currencyIds, fromDate, toDate, recordType); //byType
        if (listClearingTrans.size() > 0) {
            for (var clearingTrans : listClearingTrans) {
                var clearingDocDTO = new ClearingDocDTO();
                Long vendorId = Long.parseLong(clearingTrans.get("vendorId").toString());
                Long vendorIdHeader = Long.parseLong(clearingTrans.get("vendorIdHeader").toString());
                if (vendorId.equals(vendorIdHeader)) {
                    //clearingHeaderId
                    clearingDocDTO.setClearingHeaderId(Long.parseLong(clearingTrans.get("clearingHeaderId").toString()));
                    //clearingDetailsId
                    clearingDocDTO.setClearingDetailsId(Long.parseLong(clearingTrans.get("clearingDetailsId").toString()));
                    //clearingStatus
                    clearingDocDTO.setClearingStatus(Integer.parseInt(clearingTrans.get("clearingStatus").toString()));
                    //documentNumber
                    clearingDocDTO.setDocumentNumber(clearingTrans.get("documentNumber").toString());
                    //postingDate
                    clearingDocDTO.setPostingDate((Date) clearingTrans.get("postingDate"));
                    //recordType
                    clearingDocDTO.setRecordType(Integer.parseInt(clearingTrans.get("recordType").toString()));
                    //accountId
                    if (clearingTrans.get("accountId") != null) {
                        clearingDocDTO.setAccountId(Long.parseLong(clearingTrans.get("accountId").toString()));
                    }
                    //documentNumberHeader
                    if (clearingTrans.get("documentNumberHeader") != null) {
                        clearingDocDTO.setDocumentNumberHeader(clearingTrans.get("documentNumberHeader").toString());
                    }
                    //dueDate
                    if (clearingTrans.get("dueDate") != null) {
                        clearingDocDTO.setDueDate((Date) clearingTrans.get("dueDate"));
                        if (debitStatusDate != null) {
                            SimpleDateFormat sdformat = new SimpleDateFormat("yyyy-MM-dd");
                            Date dueDateCompare = sdformat.parse(sdformat.format(clearingDocDTO.getDueDate()));
                            Date toDateCompare = sdformat.parse(sdformat.format(debitStatusDate));
                            if (dueDateCompare.compareTo(toDateCompare) < 0) {
                                clearingDocDTO.setDebitStatus(Constants.DEBIT_STATUS.afterDue.v());
                            }
                            if (dueDateCompare.compareTo(toDateCompare) == 0) {
                                clearingDocDTO.setDebitStatus(Constants.DEBIT_STATUS.due.v());
                            }
                            if (dueDateCompare.compareTo(toDateCompare) > 0) {
                                clearingDocDTO.setDebitStatus(Constants.DEBIT_STATUS.beforeDue.v());
                            }
                        }
                    }
                    //customerId
                    if (clearingTrans.get("customerId") != null) {
                        clearingDocDTO.setCustomerId(Long.parseLong(clearingTrans.get("customerId").toString()));
                    }
                    //vendorId
                    if (clearingTrans.get("vendorId") != null) {
                        clearingDocDTO.setVendorId(Long.parseLong(clearingTrans.get("vendorId").toString()));
                    }
                    //baseAmount
                    clearingDocDTO.setBaseAmount(new BigDecimal(clearingTrans.get("baseAmount").toString()));
                    //localAmount
                    clearingDocDTO.setLocalAmount(new BigDecimal(clearingTrans.get("localAmount").toString()));
                    //description
                    if (clearingTrans.get("description") != null) {
                        clearingDocDTO.setDescription(clearingTrans.get("description").toString());
                    }
                    //fromCurrencyId
                    if (clearingTrans.get("fromCurrencyId") != null) {
                        clearingDocDTO.setFromCurrencyId(Long.parseLong(clearingTrans.get("fromCurrencyId").toString()));
                    }
                    if (debitStatus == null) {
                        result.add(clearingDocDTO);
                    } else if (debitStatus == clearingDocDTO.getDebitStatus() && clearingDocDTO.getClearingStatus() == Constants.CONTRA_STATUS_OPEN) {
                        result.add(clearingDocDTO);
                    }
                }
            }
        }

        return result;
    }


}

