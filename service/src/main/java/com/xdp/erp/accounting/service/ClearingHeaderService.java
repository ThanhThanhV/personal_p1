package com.xdp.erp.accounting.service;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.xdp.erp.accounting.dto.ClearingDetailsDTO;
import com.xdp.erp.accounting.dto.ClearingDocDTO;
import com.xdp.erp.accounting.dto.ClearingHeaderDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.export.APClearingHeaderRequest;
import com.xdp.erp.accounting.request.CreateClearingHeaderDTO;
import com.xdp.erp.accounting.request.export.ARClearingHeaderRequest;
import com.xdp.erp.accounting.request.oldMd.ApproveRequest;
import com.xdp.erp.accounting.service.export.ARClearingHeaderService;
import com.xdp.erp.accounting.utils.CommonUtils;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.md.share.dto.*;
import com.xdp.erp.md.share.dto.AccountDTO;
import com.xdp.erp.md.share.dto.DeleteDTO;
import com.xdp.erp.md.share.dto.DocumentTypeDTO;
import com.xdp.erp.md.share.dto.PrintFormatLogDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.MapUtils;
import com.xdp.lib.utils.MapperUtils;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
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
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@Transactional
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
        ClearingHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new BusinessException(errorMessage("Item-not-found")));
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

    public List<ClearingDocDTO> searchByCustomers(Long cid, String uid, ARClearingHeaderRequest request) throws ParseException {
        String search = request.getSearch();
        if (ObjectUtils.isEmpty(search) || search.equals(StringUtils.EMPTY)) {
            search = "#";
        }

        List<Long> customerIds = ObjectUtils.isNotEmpty(request.getCustomerIds()) ? List.copyOf(request.getCustomerIds()) : Collections.emptyList();
        List<Long> accountIds = ObjectUtils.isNotEmpty(request.getAccountIds()) ? List.copyOf(request.getAccountIds()) : Collections.emptyList();
        List<Long> currencyIds = ObjectUtils.isNotEmpty(request.getCurrencyIds()) ? List.copyOf(request.getCurrencyIds()) : Collections.emptyList();

        Integer clearingStatus = Optional.ofNullable(request.getClearingStatus()).orElse(-1);
        Integer recordType = Optional.ofNullable(request.getRecordType()).orElse(0);
        Integer debitStatus = request.getDebitStatus();

        Date fromDate = request.getFromDate();
        Date toDate = request.getToDate();

        /*String search = MapUtils.getString(payload,"search","#");
        List<Long> customerIds = (List<Long>) payload.get("customerIds");
        List<Long> accountIds =  (List<Long>) payload.get("accountIds");
        Integer clearingStatus=MapUtils.getInteger(payload,"clearingStatus",-1);
        List<Long> currencyIds = (List<Long>)payload.get("currencyIds");
        Date fromDate =MapUtils.getDate(payload,"fromDate");
        Date toDate =MapUtils.getDate(payload,"toDate");
        Integer recordType = MapUtils.getInteger(payload,"recordType",0);
        Integer debitStatus =MapUtils.getInteger(payload,"debitStatus");*/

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
                    if (clearingTrans.get("baseAmount") != null) {
                        clearingDocDTO.setBaseAmount(new BigDecimal(clearingTrans.get("baseAmount").toString()));
                    }
                    //localAmount
                    if (clearingTrans.get("baseAmount") != null) {
                        clearingDocDTO.setLocalAmount(new BigDecimal(clearingTrans.get("baseAmount").toString()));
                    }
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

    public List<ClearingDocDTO> searchByVendors(Long cid, String uid, APClearingHeaderRequest request) throws ParseException {
        String search = request.getSearch();
        if (ObjectUtils.isEmpty(search) || search.equals(StringUtils.EMPTY)) {
            search = "#";
        }

        List<Long> vendorIds = ObjectUtils.isNotEmpty(request.getVendorIds()) ? List.copyOf(request.getVendorIds()) : Collections.emptyList();
        List<Long> accountIds = ObjectUtils.isNotEmpty(request.getAccountIds()) ? List.copyOf(request.getAccountIds()) : Collections.emptyList();
        List<Long> currencyIds = ObjectUtils.isNotEmpty(request.getCurrencyIds()) ? List.copyOf(request.getCurrencyIds()) : Collections.emptyList();

        Integer clearingStatus = Optional.ofNullable(request.getClearingStatus()).orElse(-1);
        Integer recordType = Optional.ofNullable(request.getRecordType()).orElse(0);
        Integer debitStatus = request.getDebitStatus();

        Date fromDate = request.getFromDate();
        Date toDate = request.getToDate();

        /*String search = MapUtils.getString(payload,"search","#");
        List<Long> vendorIds = (List<Long>)payload.get("vendorIds");
        List<Long>  accountIds =(List<Long>)payload.get("accountIds");
        Integer clearingStatus=MapUtils.getInteger(payload,"clearingStatus",-1);
        List<Long> currencyIds = (List<Long>)payload.get("currencyIds");
        Date fromDate =MapUtils.getDate(payload,"fromDate");
        Date toDate =MapUtils.getDate(payload,"toDate");
        Integer recordType = MapUtils.getInteger(payload,"recordType",0);
        Integer debitStatus =MapUtils.getInteger(payload,"debitStatus");*/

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


    public Object searchByCustomerExport(Long cid, String uid, String search, String inputCustomerIds, String inputAccountIds, String clearingStatus, String inputCurrencyIds, Date fromDate, Date toDate, String recordType, String debitStatus, MultipartFile file, String type) throws Exception {
        inputCustomerIds = inputCustomerIds.replaceAll("[\\[\\]\\s]", "");
        String[] partsCustomer = inputCustomerIds.split(",");
        Set<Long> customerIds = Arrays.stream(partsCustomer)
                .map(Long::parseLong)
                .collect(Collectors.toSet());

        inputAccountIds = inputAccountIds.replaceAll("[\\[\\]\\s]", "");
        String[] partsAccount = inputAccountIds.split(",");
        Set<Long> accountIds = Arrays.stream(partsAccount)
                .map(Long::parseLong)
                .collect(Collectors.toSet());

        inputCurrencyIds = inputCurrencyIds.replaceAll("[\\[\\]\\s]", "");
        String[] partsCurrency = inputCurrencyIds.split(",");
        Set<Long> currencyIds = Arrays.stream(partsCurrency)
                .map(Long::parseLong)
                .collect(Collectors.toSet());

        // Rut gon code cho doan ben tren
        // Set<Long> expampleIds = CommonUtils.arrayTo(partsExample, Long::parseLong, HashSet::new);

        /*Map<String,Object> payload = new HashMap<>();
        payload.put("search",search);
        payload.put("customerIds",customerIds);
        payload.put("accountIds",accountIds);
        payload.put("clearingStatus", clearingStatus);
        payload.put("currencyIds",currencyIds);
        payload.put("fromDate",fromDate);
        payload.put("toDate",toDate);
        payload.put("recordType",recordType);
        payload.put("debitStatus",debitStatus);*/

        ARClearingHeaderRequest request = new ARClearingHeaderRequest();
        request.setSearch(search);
        request.setCustomerIds(customerIds);
        request.setAccountIds(accountIds);
        request.setCurrencyIds(currencyIds);
        request.setClearingStatus(Integer.parseInt(clearingStatus));
        request.setRecordType(Integer.parseInt(recordType));
        request.setDebitStatus(Integer.parseInt(debitStatus));
        request.setFromDate(fromDate);
        request.setToDate(toDate);

        var result = searchByCustomers(cid, uid, request);

        List<AccountDTO> accountDTOs = erpMdModuleService.getAllAccountByCid(cid, uid);
        Map<Long, AccountDTO> accountDTOByMap = accountDTOs
                .stream()
                .collect(Collectors.toMap(
                        AccountDTO::getId,
                        Function.identity()));

        List<CurrencyDTO> currencyDTOS = erpMdModuleService.getAllCurrencyByCid(cid,uid);
        Map<Long, CurrencyDTO> currencyDTOByMap = currencyDTOS
                .stream()
                .collect(Collectors.toMap(
                        CurrencyDTO::getId,
                        Function.identity()));

        List<CustomerDTO> customerDTOS = erpMdModuleService.getAllCustomerByCid(cid,uid);
        Map<Long, CustomerDTO> customerDTOByMap = customerDTOS
                .stream()
                .collect(Collectors.toMap(
                        CustomerDTO::getId,
                        Function.identity()));

        Map<String,Object> listDataFieldsTemplate = new HashMap<>();

        List<Map<String, Object>> resultMapList = result.stream()
                .map(dto -> {
                    AccountDTO accountDTO = accountDTOByMap.getOrDefault(dto.getAccountId(), new AccountDTO());
                    CurrencyDTO currencyDTO = currencyDTOByMap.getOrDefault(dto.getFromCurrencyId(),new CurrencyDTO());
                    CustomerDTO customerDTO = customerDTOByMap.getOrDefault(dto.getCustomerId(),new CustomerDTO());

                    Map<String, Object> map = new HashMap<>();

                    Integer _clearingStatus = (Integer) dto.getClearingStatus();
                    if (_clearingStatus != null) {
                        if (_clearingStatus.equals(1)) {
                            map.put("clearingStatusTex", "Mở");
                        } else if (_clearingStatus.equals(0)) {
                            map.put("clearingStatusTex", "Đóng");
                        }
                    }
                    Integer _recordType= dto.getRecordType();
                    if (_recordType != null) {
                        if (_recordType.equals(2)) {
                            map.put("recordTypeTex", "Có");
                        } else if (_recordType.equals(1)) {
                            map.put("recordTypeTex", "Nợ");
                        }
                    }
                    Integer _debitStatus = dto.getDebitStatus();
                    if (_debitStatus != null) {
                        if (_debitStatus.equals(1)) {
                            map.put("debitStatusTex", "Nợ trước hạn");
                        } else if (_debitStatus.equals(2)) {
                            map.put("debitStatusTex", "Nợ đến hạn");
                        }
                        else if (_debitStatus.equals(3)) {
                            map.put("debitStatusTex", "Nợ quá hạn");
                        }
                    }
                    map.put("accountCode", accountDTO.getAccountCode());
                    map.put("clearingStatus", dto.getClearingStatus());
                    map.put("documentNumber", dto.getDocumentNumber());
                    map.put("postingDate",dto.getPostingDate());
                    map.put("documentNumberHeader",dto.getDocumentNumberHeader());
                    map.put("customerCode",customerDTO.getCustomerCode());
                    map.put("customerName",customerDTO.getCustomerName());
                    map.put("dueDate",dto.getDueDate());
                    map.put("baseAmount",formatAmount(dto.getBaseAmount()));
                    map.put("localAmount",formatAmount(dto.getLocalAmount()));
                    map.put("description",dto.getDescription());
                    map.put("fromCurrencyCode",currencyDTO.getCurrencyCode());
                    return map;
                })
                .collect(Collectors.toList());




        return   ExportSearchByCustomer(cid,uid,file,resultMapList,listDataFieldsTemplate,type);
    }
    public ResponseEntity ExportSearchByCustomer(Long cid, String uid, MultipartFile file, List<Map<String, Object>> resultMapList, Map<String, Object> listDataFieldsTemplate, String type) throws Exception {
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

        listHeader.add(new ExcelHeader("clearingStatusTex", ConstantsAccounting.getLocalisedText("clearing-status-tex") ));
        listHeader.add(new ExcelHeader("documentNumber", ConstantsAccounting.getLocalisedText("document-number")));
        listHeader.add(new ExcelHeader("postingDate", ConstantsAccounting.getLocalisedText("posting-date") ));
        listHeader.add(new ExcelHeader("recordTypeTex", ConstantsAccounting.getLocalisedText("record-type-tex")));
        listHeader.add(new ExcelHeader("accountCode", ConstantsAccounting.getLocalisedText("account-code")));
        listHeader.add(new ExcelHeader("documentNumberHeader", ConstantsAccounting.getLocalisedText("document-number-header")));
        listHeader.add(new ExcelHeader("customerCode", ConstantsAccounting.getLocalisedText("customer-code") ));
        listHeader.add(new ExcelHeader("customerName", ConstantsAccounting.getLocalisedText("customer-name")));
        listHeader.add(new ExcelHeader("dueDate", ConstantsAccounting.getLocalisedText("due-date")));
        listHeader.add(new ExcelHeader("baseAmount", ConstantsAccounting.getLocalisedText("base-amount") ));
        listHeader.add(new ExcelHeader("localAmount", ConstantsAccounting.getLocalisedText("local-amount")));
        listHeader.add(new ExcelHeader("description", ConstantsAccounting.getLocalisedText("description")));
        listHeader.add(new ExcelHeader("fromCurrencyCode", ConstantsAccounting.getLocalisedText("from-currency-code") ));
        listHeader.add(new ExcelHeader("debitStatusTex", ConstantsAccounting.getLocalisedText("debit-status-tex") ));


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
            throw  new BusinessException("type note found");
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

    private  String formatAmount(BigDecimal amount){
        DecimalFormatSymbols symbols = new DecimalFormatSymbols();
        symbols.setGroupingSeparator(',');
        symbols.setDecimalSeparator('.');

        String pattern = "#,##0";
        DecimalFormat decimalFormat = new DecimalFormat(pattern, symbols);

        String result = decimalFormat.format(amount);
        return result;
    }
}

