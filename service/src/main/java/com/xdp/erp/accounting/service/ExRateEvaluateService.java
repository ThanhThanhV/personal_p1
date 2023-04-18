package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.EREItemDTO;
import com.xdp.erp.accounting.dto.EREPostingDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.md.share.dto.EREObjectDTO;
import com.xdp.erp.md.share.dto.ERERateDTO;
import com.xdp.erp.md.share.dto.ExRateEvaluateDTO;
import com.xdp.erp.md.share.request.ApproveRequest;
import com.xdp.erp.md.share.request.CreateExRateEvaluate;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.MapperUtils;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.lang.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@Transactional
@Log4j2
public class ExRateEvaluateService {

    private final ExRateEvaluateRepo repo;

    private final EREItemRepo ereItemRepo;

    private final ERERateRepo ereRateRepo;

    private final EREObjectRepo ereObjectRepo;

    private final TransactionHeaderRepo transactionHeaderRepo;

    private final TransactionItemRepo transactionItemRepo;

    private final ErpMdModuleService erpMdModuleService;

    private final CreateInvoiceFormatService createInvoiceFormatService;


    public ExRateEvaluateService(ExRateEvaluateRepo repo, ERERateRepo ereRateRepo, EREObjectRepo ereObjectRepo, TransactionHeaderRepo transactionHeaderRepo, TransactionItemRepo transactionItemRepo, ErpMdModuleService erpMdModuleService, EREItemRepo ereItemRepo, CreateInvoiceFormatService createInvoiceFormatService) {
        this.repo = repo;
        this.ereRateRepo = ereRateRepo;
        this.ereObjectRepo = ereObjectRepo;
        this.transactionHeaderRepo = transactionHeaderRepo;
        this.transactionItemRepo = transactionItemRepo;
        this.erpMdModuleService = erpMdModuleService;
        this.ereItemRepo = ereItemRepo;
        this.createInvoiceFormatService = createInvoiceFormatService;
    }

    /**
     * create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/

    public CreateExRateEvaluate create(Long cid, String uid, CreateExRateEvaluate request) {

        var exRateDTO = ExRateEvaluate.toDTOFromCreateExRateEvaluate(request);

        if (exRateDTO.getExRateEvaluateStage() == null) {
            exRateDTO.setExRateEvaluateStage(Constants.EX_RATE_EVALUATE_STAGE.draft.v());
        }

        ExRateEvaluate obj = ExRateEvaluate.of(cid, uid, exRateDTO);

        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(exRateDTO.getStatus() == null ? Constants.ENTITY_ACTIVE : exRateDTO.getStatus());
        obj = repo.save(obj);

        // call api create invoiceFormatLog
        var invoiceFormatLog = createInvoiceFormatService.create(cid, uid, obj.getId(), request.getInvoiceFormatId());
        obj.setExRateEvaluateNumber(invoiceFormatLog.getNumberRange());

        obj = repo.save(obj);

        var result = CreateExRateEvaluate.ofFromExRateEvaluateDTO(obj.toDTO());


        var listERERate = new ArrayList<ERERateDTO>();

        for (var ereRateDTO : request.getExRateDTOList()) {
            ERERate ereRate = ERERate.of(cid, uid, ereRateDTO);
            ereRate.setCompanyId(cid);
            ereRate.setCreateBy(uid);
            ereRate.setUpdateBy(uid);
            ereRate.setStatus(ereRateDTO.getStatus() == null ? Constants.ENTITY_ACTIVE : ereRateDTO.getStatus());
            ereRate.setExRateEvaluateId(obj.getId());

            ereRate = ereRateRepo.save(ereRate);

            listERERate.add(ereRate.toDTO());
            result.setExRateDTOList(listERERate);
        }

        var listEREObject = new ArrayList<EREObjectDTO>();

        for (var ereObjectDTO : request.getObjectDTOList()) {

            EREObject ereObject = EREObject.of(cid, uid, ereObjectDTO);
            ereObject.setCompanyId(cid);
            ereObject.setCreateBy(uid);
            ereObject.setUpdateBy(uid);
            ereObject.setStatus(ereObjectDTO.getStatus() == null ? Constants.ENTITY_ACTIVE : ereObjectDTO.getStatus());
            ereObject.setExRateEvaluateId(obj.getId());

            ereObject = ereObjectRepo.save(ereObject);

            listEREObject.add(ereObject.toDTO());
            result.setObjectDTOList(listEREObject);

        }

        var EREItems = createItem(cid, uid, result, listERERate, listEREObject);

        if (EREItems != null) {
            createPosting(cid, uid, result , EREItems);
        }


        return result;
    }

    public List<EREItemDTO> createItem(Long cid, String uid, CreateExRateEvaluate EREHeader, List<ERERateDTO> listERERate, List<EREObjectDTO> listEREObject) {

        var result = new ArrayList<EREItemDTO>();

        var accountsId = new HashSet<Long>();

        for (var object : listEREObject) {

//            if (object.getReconAccountType().equals(Constants.RECON_ACCOUNT_TYPE.customer.v())) {
//                accountsId.add(object.getObjectId());
//            }
//
//            if (object.getReconAccountType().equals(Constants.RECON_ACCOUNT_TYPE.vendor.v())) {
//                accountsId.add(object.getObjectId());
//            }

            if (object.getReconAccountType().equals(Constants.RECON_ACCOUNT_TYPE.normalAccount.v())) {
                accountsId.add(object.getObjectId());
            }

            if (object.getReconAccountType().equals(Constants.RECON_ACCOUNT_TYPE.account.v())) {
                accountsId.add(object.getObjectId());
            }
        }

        var exchangeRateIds = new HashSet<Long>();

        for (var ereRate : listERERate) {
            exchangeRateIds.add(ereRate.getExchangeRateId());
        }

        var exchangeRateDTO = erpMdModuleService.listExchangeRateByIds(cid, uid, exchangeRateIds.stream().collect(Collectors.toList()));

        var fromCurrencyIds = new HashSet<Long>();
        for (var exchangeRate : exchangeRateDTO){
            fromCurrencyIds.add(exchangeRate.getFromCurrency());
        }

        var itemsData = repo.getEREItems(cid, EREHeader.getFiscalYearId(), EREHeader.getSobId(), fromCurrencyIds, accountsId);

        if (itemsData == null || itemsData.isEmpty()) {
            throw new BusinessException("no-transactions-found");
        }else {
            for (var item : itemsData) {
                var ereItem = new EREItem();

                //accountId
                ereItem.setAccountId(Long.parseLong(item.get("accountId").toString()));
                // +Partner

                //documentNumber
                ereItem.setDocumentNumber(item.get("documentNumber").toString());

                //documentTypeId
                ereItem.setDocumentTypeId(Long.parseLong(item.get("documentTypeId").toString()));

                //transactionAmount
                if (item.get("transactionAmount") != null) {
                    ereItem.setTransactionAmount(new BigDecimal(item.get("transactionAmount").toString()));
                }else {
                    ereItem.setTransactionAmount(null);
                }

                //exchangeRateId
                ereItem.setExchangeRateId(Long.parseLong(item.get("exchangeRateId").toString()));

                //fromCurrencyId
                ereItem.setFromCurrencyId(Long.parseLong(item.get("fromCurrencyId").toString()));

                //exchangeRate
                ereItem.setDocumentExRate(new BigDecimal(item.get("exchangeRate").toString()));

                var exRateEvaluate = exchangeRateDTO.stream().filter(x -> x.getFromCurrency().equals(item.get("fromCurrencyId"))).findAny().orElse(null);

                if(exRateEvaluate != null){
                    ereItem.setExRateEvaluate(exRateEvaluate.getExchangeRate());
                }else {
                    ereItem.setExRateEvaluate(null);
                }

                //diffExRate
                var diffExRate = (ereItem.getExRateEvaluate().subtract(ereItem.getDocumentExRate())).multiply(ereItem.getTransactionAmount());

                ereItem.setDiffExRate(diffExRate);

                //exchangeRateEvaluateId
                ereItem.setExchangeRateEvaluateId(EREHeader.getId());
                ereItem.setTransactionItemId(Long.parseLong(item.get("transactionItemId").toString()));
                ereItem.setTransactionHeaderId(Long.parseLong(item.get("transactionHeaderId").toString()));

                ereItem.setCompanyId(cid);
                ereItem.setCreateBy(uid);
                ereItem.setUpdateBy(uid);
                ereItem.setStatus(Constants.ENTITY_ACTIVE);

                ereItemRepo.save(ereItem);

                result.add(ereItem.toDTO());
            }
            return result;
        }
    }

    public List<EREPostingDTO> createPosting(Long cid, String uid, CreateExRateEvaluate EREHeader, List<EREItemDTO> EREItems) {
        var result = new ArrayList<EREPostingDTO>();

        Map<String, BigDecimal> sumDiffExRate = new HashMap<>();

        for (var item : EREItems){
            String key = item.getAccountId() + "-" + item.getExchangeRateId();
            BigDecimal sum = sumDiffExRate.getOrDefault(key, BigDecimal.ZERO);
            sumDiffExRate.put(key, sum.add(item.getDiffExRate()));
        }

        for (Map.Entry<String, BigDecimal> entry : sumDiffExRate.entrySet()) {
            var posting = new EREPostingDTO();

            var listAccount = erpMdModuleService.listAccountBySobId(cid, uid, EREHeader.getSobId());

            String[] parts = entry.getKey().split("-");

            posting.setExchangeRateEvaluateId(EREHeader.getId());
            posting.setAccountId(Long.parseLong(parts[0]));
            posting.setExchangeRateId(Long.parseLong(parts[1]));

            //partnerId
            if (entry.getValue().compareTo(BigDecimal.ZERO) > 0) {
                posting.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
            } else if (entry.getValue().compareTo(BigDecimal.ZERO) < 0) {
                posting.setRecordType(Constants.TRANSACTION_RECORD_TYPE_HOLD);
            }
            posting.setTransactionAmount(BigDecimal.ZERO);
            posting.setLocalAmount(entry.getValue());
            posting.setDescription(null);
            posting.setContraAccountId(null);
        }

        return result;
    }



    /**
     * update Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/


    public CreateExRateEvaluate findByCompanyIdAndId(Long cid, Long id) {

        ExRateEvaluate obj = repo.findByCompanyIdAndId(cid, id).orElse(new ExRateEvaluate());

        if (obj.isNew()) {
            throw new EntityNotFoundException(ExRateEvaluate.class, id);
        }

        var listEreCurrency = new ArrayList<ERERateDTO>();

        var listEREObject = new ArrayList<EREObjectDTO>();

        var ereCurrencyList = ereRateRepo.findByCompanyIdAndExRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        for (var ereCurrency : ereCurrencyList) {
            listEreCurrency.add(ereCurrency.toDTO());
        }

        var ereObjectList = ereObjectRepo.findByCompanyIdAndExRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        for (var ereObject : ereObjectList) {
            listEREObject.add(ereObject.toDTO());
        }

        var result = CreateExRateEvaluate.ofFromExRateEvaluateDTO(obj.toDTO());

        result.setExRateDTOList(listEreCurrency);
        result.setObjectDTOList(listEREObject);

        return result;
    }

    public List<EREItemDTO> listByExchangeRateEvaluateId(Long cid, Long id) {

        var ere = repo.findByCompanyIdAndId(cid, id).orElse(new ExRateEvaluate());

        if (ere.isNew()) {
            throw new EntityNotFoundException(ExRateEvaluate.class, id);
        }

        var ereItemList = ereItemRepo.findByCompanyIdAndExchangeRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);


        var result = EREItem.toDTOs(ereItemList);

        return result;
    }

    public Page<List<Map<String, Object>>> search(Long cid, String search, Pageable pageable) {

        var result = repo.search(cid, StringUtils.lowerCase(search), pageable);

        return result;
    }

    public CreateExRateEvaluate markDelete(Long cid, String uid, Long id) {

        ExRateEvaluate obj = repo.findByCompanyIdAndId(cid, id).orElse(new ExRateEvaluate());

        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);

        if (obj.isNew()) {
            throw new EntityNotFoundException(ExRateEvaluate.class, id);
        }

        var listEreCurrency = new ArrayList<ERERateDTO>();

        var listEREObject = new ArrayList<EREObjectDTO>();

        var ereCurrencyList = ereRateRepo.findByCompanyIdAndExRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        for (var ereCurrency : ereCurrencyList) {

            ereCurrency.setStatus(Constants.ENTITY_INACTIVE);
            ereCurrency.setUpdateBy(uid);
            ereRateRepo.save(ereCurrency);
            listEreCurrency.add(ereCurrency.toDTO());

        }

        var ereObjectList = ereObjectRepo.findByCompanyIdAndExRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        for (var ereObject : ereObjectList) {
            ereObject.setStatus(Constants.ENTITY_INACTIVE);
            ereObject.setUpdateBy(uid);
            ereObjectRepo.save(ereObject);
            listEREObject.add(ereObject.toDTO());
        }

        var result = CreateExRateEvaluate.ofFromExRateEvaluateDTO(obj.toDTO());

        result.setExRateDTOList(listEreCurrency);
        result.setObjectDTOList(listEREObject);

        return result;
    }

    public CreateExRateEvaluate update(Long cid, String uid, Long id, CreateExRateEvaluate request) {

        var listRateResult = new ArrayList<ERERateDTO>();
        var listObjectResult = new ArrayList<EREObjectDTO>();

//        valid(request);
        ExRateEvaluate obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(ExRateEvaluate.class, id));
        MapperUtils.copyWithoutAudit(request, obj);

        //update rate
        var listRateCurrent = ereRateRepo.findByCompanyIdAndExRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        var listRateCrId = new ArrayList<Long>();
        var listRateRed = new ArrayList<Long>();

        for (var exRateCurrent : listRateCurrent) {
            listRateCrId.add(exRateCurrent.getExchangeRateId());
        }

        for (var exRateReq : request.getExRateDTOList()) {

            listRateRed.add(exRateReq.getExchangeRateId());

            if (!listRateCrId.contains(exRateReq.getExchangeRateId())) {

                ERERate ereRate = ERERate.of(cid, uid, exRateReq);
                ereRate.setCompanyId(cid);
                ereRate.setCreateBy(uid);
                ereRate.setUpdateBy(uid);
                ereRate.setStatus(exRateReq.getStatus() == null ? Constants.ENTITY_ACTIVE : exRateReq.getStatus());
                ereRate.setExRateEvaluateId(obj.getId());

            }
        }

        for (var exRateCurrent : listRateCurrent) {
            if (!listRateRed.contains(exRateCurrent.getExchangeRateId())) {
                exRateCurrent.setUpdateBy(uid);
                exRateCurrent.setStatus(Constants.ENTITY_INACTIVE);
                ereRateRepo.save(exRateCurrent);
            }
        }

        var listRate = ereRateRepo.findByCompanyIdAndExRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);
        for (var exRate : listRate) {
            listRateResult.add(exRate.toDTO());
        }


        //update object
        var listObjectCurrent = ereObjectRepo.findByCompanyIdAndExRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        for (var objDTORequest : request.getObjectDTOList()){

            List<EREObjectDTO> check = request.getObjectDTOList().stream()
                    .filter(x -> x.getObjectId().equals(objDTORequest.getObjectId())
                            && x.getReconAccountType().equals(objDTORequest.getReconAccountType())).collect(Collectors.toList());

            if (check.size() > 1){
                throw new BusinessException("duplicate-data-with account" + objDTORequest.getObjectId() + "and type" + objDTORequest.getReconAccountType());
            }

        }

        for (var exObjectReq : request.getObjectDTOList()) {

            var exObjectCurrent = listObjectCurrent.stream().filter(x -> x.getObjectId().equals(exObjectReq.getObjectId())
            && x.getReconAccountType().equals(exObjectReq.getReconAccountType())).findFirst().orElse(null);

            if (exObjectCurrent == null) {
                EREObject ereObject = EREObject.of(cid, uid, exObjectReq);
                ereObject.setCompanyId(cid);
                ereObject.setCreateBy(uid);
                ereObject.setUpdateBy(uid);
                ereObject.setStatus(exObjectReq.getStatus() == null ? Constants.ENTITY_ACTIVE : exObjectReq.getStatus());
                ereObject.setExRateEvaluateId(obj.getId());

                ereObject = ereObjectRepo.save(ereObject);

            }
        }

        for (var exObjectCurrent : listObjectCurrent) {

            var exObjectReq = request.getObjectDTOList().stream().filter( x -> x.getObjectId().equals(exObjectCurrent.getObjectId())
            && x.getReconAccountType().equals(exObjectCurrent.getReconAccountType())).findFirst().orElse(null);

            if (exObjectReq == null) {
                exObjectCurrent.setUpdateBy(uid);
                exObjectCurrent.setStatus(Constants.ENTITY_INACTIVE);
                ereObjectRepo.save(exObjectCurrent);
            }

        }

        var listObject = ereObjectRepo.findByCompanyIdAndExRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        for (var exObject : listObject) {
            listObjectResult.add(exObject.toDTO());
        }

        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        var result = CreateExRateEvaluate.ofFromExRateEvaluateDTO(obj.toDTO());
        result.setObjectDTOList(listObjectResult);
        result.setExRateDTOList(listRateResult);

        //update rate
        var itemsData = ereItemRepo.findByCompanyIdAndExchangeRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        for (var item : itemsData) {
            item.setUpdateBy(uid);
            item.setStatus(Constants.ENTITY_INACTIVE);
            ereItemRepo.save(item);
        }

        createItem(cid, uid, result, listRateResult, listObjectResult);

        return result;
    }

    public ExRateEvaluateDTO changeStage(Long cid, String uid, ApproveRequest request) {
        var salePerson = erpMdModuleService.getSalePersonByUid(cid, uid);

        var EREHeader = repo.findByCompanyIdAndId(cid, request.getHeaderId()).orElse(new ExRateEvaluate());

        if (!request.getStage().equals(EREHeader.getExRateEvaluateStage())) {
            if (request.getStage().equals(Constants.EX_RATE_EVALUATE_STAGE.reviewed.v())) {
                EREHeader.setExRateEvaluateStage(Constants.EX_RATE_EVALUATE_STAGE.reviewed.v());
            } else if (request.getStage().equals(Constants.EX_RATE_EVALUATE_STAGE.rejected.v())) {
                EREHeader.setExRateEvaluateStage(Constants.EX_RATE_EVALUATE_STAGE.rejected.v());
            } else if (request.getStage().equals(Constants.EX_RATE_EVALUATE_STAGE.approved.v())) {
//                var invoiceFormatId = erpMdModuleService.getDocumentType(cid, uid, EREHeader.getDocumentTypeId()).getInvoiceFormatId();
//
//                var EREItems = ereItemRepo.findByCompanyIdAndExchangeRateEvaluateIdAndStatus(cid,EREHeader.getId(),Constants.ENTITY_ACTIVE);
//
//                if (EREItems != null) {
//                    for (var item : EREItems) {
//
////                        EREHeader.setApprovedBy(salePerson.getId());
////                        EREHeader.setApprovedDate(new Date());
////                        EREHeader.setExRateEvaluateStage(Constants.EX_RATE_EVALUATE_STAGE.approved.v());
//
//
//                    }
//
//                }



            }
            var result = repo.save(EREHeader);
            return result.toDTO();
        }
        return EREHeader.toDTO();
    }
}
