package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.*;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.CreateClearingHeaderDTO;
import com.xdp.erp.md.share.dto.*;
import com.xdp.erp.md.share.request.ApproveRequest;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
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

    private final ApTransDetailService apTransDetailService;

    private final ApTransDetailsRepo apTransDetailsRepo;

    private final ArTransDetailsService arTransDetailService;

    private final ArTransDetailsRepo arTransDetailsRepo;

    public ClearingHeaderService(ClearingHeaderRepo repo, ClearingDetailsRepo clearingDetailsRepo, ErpMdModuleService erpMdModuleService, CreateInvoiceFormatService createInvoiceFormatService, ApTransDetailService apTransDetailService, ApTransDetailsRepo apTransDetailsRepo, ArTransDetailsService arTransDetailService, ArTransDetailsRepo arTransDetailsRepo) {
        this.repo = repo;
        this.clearingDetailsRepo = clearingDetailsRepo;
        this.erpMdModuleService = erpMdModuleService;
        this.createInvoiceFormatService = createInvoiceFormatService;
        this.apTransDetailService = apTransDetailService;
        this.apTransDetailsRepo = apTransDetailsRepo;
        this.arTransDetailService = arTransDetailService;
        this.arTransDetailsRepo = arTransDetailsRepo;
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

        obj = repo.save(obj);

        result = obj.toCreateClearingHeaderDTO();

        var resultItemDTO = new ArrayList<ClearingDetailsDTO>();

        for (var itemDTO : request.getItems()) {

            itemDTO.setClearingHeaderId(obj.getId());

            var details = ClearingDetails.of(cid, uid, itemDTO);
            details.setCompanyId(cid);
            details.setCreateBy(uid);
            details.setUpdateBy(uid);
            details.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
            if (details.getLocalAmount() != null) {
                if (details.getLocalAmount().compareTo(BigDecimal.ZERO) != 0) {
                    if ((details.getLocalAmount().compareTo(BigDecimal.ZERO) > 0) && details.getRecordType() == Constants.TRANSACTION_RECORD_TYPE_CREDIT) {
                        details.setLocalAmount(details.getLocalAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                    if ((details.getBaseAmount().compareTo(BigDecimal.ZERO) > 0) && details.getRecordType() == Constants.TRANSACTION_RECORD_TYPE_CREDIT) {
                        details.setBaseAmount(details.getBaseAmount().multiply(BigDecimal.valueOf(-1)));
                    }
                }
            }
            details = clearingDetailsRepo.save(details);

            resultItemDTO.add(details.toDTO());

            //Update item AR
            var resultItemAR = updateItemAR(cid, uid, itemDTO.getReferenceItemId(), itemDTO);
            var resultItemAP = updateItemAP(cid, uid, itemDTO.getReferenceItemId(), itemDTO);

        }

        result.setItems(resultItemDTO);

        return result;
    }

    public ArTransDetailsDTO updateItemAR(Long cid, String uid, Long id, ClearingDetailsDTO request) {
        var result = new ArTransDetailsDTO();
        var arTransDetail = arTransDetailsRepo.findByCompanyIdAndId(cid, request.getReferenceItemId());
        if (arTransDetail.isPresent()) {
            result.setId(arTransDetail.get().getId());
            result.setArTransHeaderId(arTransDetail.get().getArTransHeaderId());
            result.setAccountId(arTransDetail.get().getAccountId());
            result.setRecordType(arTransDetail.get().getRecordType());
            result.setLocalAmount(arTransDetail.get().getLocalAmount());
            result.setBaseAmount(arTransDetail.get().getBaseAmount());
            result.setDescription(arTransDetail.get().getDescription());
            result.setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
            result.setCustomerId(arTransDetail.get().getCustomerId());

            var updateItemAR = arTransDetailService.update(cid, uid, request.getReferenceItemId(), result);
        }
    	return result;
    }

    public ApTransDetailDTO updateItemAP(Long cid, String uid, Long id, ClearingDetailsDTO request) {
        var result = new ApTransDetailDTO();
        var apTransDetail = apTransDetailsRepo.findByCompanyIdAndId(cid, request.getReferenceItemId());
        if(apTransDetail.isPresent()) {
            result.setId(apTransDetail.get().getId());
            result.setApTransHeaderId(apTransDetail.get().getApTransHeaderId());
            result.setAccountId(apTransDetail.get().getAccountId());
            result.setRecordType(apTransDetail.get().getRecordType());
            result.setLocalAmount(apTransDetail.get().getLocalAmount());
            result.setBaseAmount(apTransDetail.get().getBaseAmount());
            result.setDescription(apTransDetail.get().getDescription());
            result.setClearingStatus(Constants.CONTRA_STATUS_CLOSE);
            result.setVendorId(apTransDetail.get().getVendorId());

            var updateItemAP = apTransDetailService.update(cid, uid, request.getReferenceItemId(), result);
        }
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


}

