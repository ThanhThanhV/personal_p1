package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.*;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.CreateArTransHeaderDTO;
import com.xdp.erp.accounting.request.CreateContraHeaderDTO;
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
public class ContraHeaderService {
    private final ContraHeaderRepo repo;

    private final ContraDetailsRepo contraDetailsRepo;

    private final ErpMdModuleService erpMdModuleService;


    public ContraHeaderService(ContraHeaderRepo repo, ContraDetailsRepo contraDetailsRepo, ErpMdModuleService erpMdModuleService) {
        this.repo = repo;
        this.contraDetailsRepo = contraDetailsRepo;
        this.erpMdModuleService = erpMdModuleService;
    }


    /**
     * create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/

    public CreateContraHeaderDTO create(Long cid, String uid, CreateContraHeaderDTO request) {
//        valid(cid, request);

        var result = new CreateContraHeaderDTO();

        var salePersonDTO = erpMdModuleService.getSalePersonByUid(cid, uid);

        ContraHeader obj = ContraHeader.of(request);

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

        result = obj.toCreateContraHeaderDTO();

        var resultItemDTO = new ArrayList<ContraDetailsDTO>();

        for (var itemDTO : request.getItems()) {

            itemDTO.setContraHeaderId(obj.getId());

            var details = ContraDetails.of(cid, uid, itemDTO);
            details.setCompanyId(cid);
            details.setCreateBy(uid);
            details.setUpdateBy(uid);
            details.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
            details = contraDetailsRepo.save(details);

            resultItemDTO.add(details.toDTO());
        }

        result.setItems(resultItemDTO);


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

    public ContraHeaderDTO markDelete(Long cid, String uid, Long id) {
        ContraHeader obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(ContraHeader.class, id));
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
    public ContraHeaderDTO findByCompanyIdAndId(Long cid, Long id) {
        ContraHeader obj = repo.findByCompanyIdAndId(cid, id).orElse(new ContraHeader());
        return obj.toDTO();
    }

    public List<CreateContraHeaderDTO> createMulti(Long cid, String uid, List<CreateContraHeaderDTO> requestDTOs) {
//        validateTransactionSequence(cid, request);

        var result = new ArrayList<CreateContraHeaderDTO>();

        for (CreateContraHeaderDTO request : requestDTOs) {

            var arTransHeaderDTO = create(cid, uid, request);

            result.add(arTransHeaderDTO);
        }

        return result;
    }


    public List<ContraHeaderDTO> massChangeStage(Long cid, String uid, List<ApproveRequest> items) {
        var result = new ArrayList<ContraHeaderDTO>();

        for (ApproveRequest item : items) {
            var contraHeaderDTO = changeStage(cid, uid, item);
            result.add(contraHeaderDTO);
        }

        return result;
    }


    public ContraHeaderDTO changeStage(Long cid, String uid, ApproveRequest request) {

        var salePerson = erpMdModuleService.getSalePersonByUid(cid, uid);

        var contraHeader = repo.findByCompanyIdAndId(cid, request.getHeaderId()).orElse(new ContraHeader());

        if (!request.getStage().equals(contraHeader.getTransactionStage())) {

            if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.approved.v())) {

//                contraHeader.setApprovedBy(salePerson.getId());
//                contraHeader.setApprovedDate(new Date());

                contraHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
            }

        } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.reject.v())) {
            contraHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.reject.v());
        } else if (request.getStage().equals(Constants.TRANSACTION_HEADER_STATUS.waiting.v())) {
            contraHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.waiting.v());
        }


        contraHeader.setUpdateBy(uid);

        var result = repo.save(contraHeader);

        return result.toDTO();


    }


}

