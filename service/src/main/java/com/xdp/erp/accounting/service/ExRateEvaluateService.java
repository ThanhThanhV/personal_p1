package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.EREItemDTO;
import com.xdp.erp.accounting.dto.EREPostingDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.md.share.dto.*;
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
public class
ExRateEvaluateService {

    private final ExRateEvaluateRepo repo;

    private final EREItemRepo ereItemRepo;

    private final EREPostingRepo erePostingRepo;

    private final ERERateRepo ereRateRepo;

    private final EREObjectRepo ereObjectRepo;

    private final GlTransHeaderRepo glTransHeaderRepo;

    private final GlTransDetailsRepo glTransDetailsRepo;

    private final ErpMdModuleService erpMdModuleService;

    private final CreateInvoiceFormatService createInvoiceFormatService;

    private final AccountHistoryService accountHistoryService;

    public ExRateEvaluateService(ExRateEvaluateRepo repo, EREItemRepo ereItemRepo, EREPostingRepo erePostingRepo, ERERateRepo ereRateRepo, EREObjectRepo ereObjectRepo, GlTransHeaderRepo glTransHeaderRepo, GlTransDetailsRepo glTransDetailsRepo, ErpMdModuleService erpMdModuleService, CreateInvoiceFormatService createInvoiceFormatService, AccountHistoryService accountHistoryService) {
        this.repo = repo;
        this.ereItemRepo = ereItemRepo;
        this.erePostingRepo = erePostingRepo;
        this.ereRateRepo = ereRateRepo;
        this.ereObjectRepo = ereObjectRepo;
        this.glTransHeaderRepo = glTransHeaderRepo;
        this.glTransDetailsRepo = glTransDetailsRepo;
        this.erpMdModuleService = erpMdModuleService;
        this.createInvoiceFormatService = createInvoiceFormatService;
        this.accountHistoryService = accountHistoryService;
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

        //check create ERE
        if (obj.getExRateEvaluateStage() == Constants.EX_RATE_EVALUATE_STAGE.draft.v()) {
            var validERECreate = repo.validERECreate(cid, obj.getFiscalYearId(), obj.getPeriodId());
            if(validERECreate.size() > 0){
                throw new BusinessException(errorMessage("ERE_existed"));
            }
        }

        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(exRateDTO.getStatus() == null ? Constants.ENTITY_ACTIVE : exRateDTO.getStatus());

        obj = repo.save(obj);

        var sequence = repo.countByCompanyIdAndIdLessThanEqual(cid, obj.getId());
        var exRateEvaluateNumber = String.format("%010d", sequence);
        obj.setExRateEvaluateNumber(exRateEvaluateNumber);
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

        //Period
        var exchangeRateDTO = erpMdModuleService.listExchangeRateByIds(cid, uid, exchangeRateIds.stream().collect(Collectors.toList()));

        var fromCurrencyIds = new HashSet<Long>();
        for (var exchangeRate : exchangeRateDTO){
            fromCurrencyIds.add(exchangeRate.getFromCurrency());
        }

        var listPeriod = erpMdModuleService.getBeforePeriod(cid, uid, EREHeader.getPeriodId());
        var periodIdsQuery = new HashSet<Long>();

        for (var period : listPeriod){
            periodIdsQuery.add(period.getId());
        }

        //Account
        var accountIdsQuery = new HashSet<Long>();
        var listAccounts = repo.getListAccountHis(cid,EREHeader.getPeriodId(),accountsId);
        for (var account : listAccounts){
            accountIdsQuery.add(account.getAccountId());
        }

        //Get transaction to evaluate
        var itemsData = repo.getEREItems(cid, EREHeader.getSobId(), fromCurrencyIds, accountIdsQuery, periodIdsQuery);

        if (itemsData == null || itemsData.isEmpty()) {
            throw new BusinessException(errorMessage("no-transactions-found"));
        }else {
            for (var item : itemsData) {
                var ereItem = new EREItem();

                if (item.get("accountId") == null ||
                    item.get("documentNumber") == null ||
                    item.get("transactionItemId") == null ||
                    item.get("exchangeRateId") == null ||
                    item.get("transactionAmount") == null ||
                    item.get("transactionHeaderId") == null ||
                    item.get("documentTypeId") == null ||
                    item.get("exchangeRate") == null ||
                    item.get("fromCurrencyId") == null
                ){
                    continue;
                }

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
        var link = 0;

        Map<String, BigDecimal> sumDiffExRate = new HashMap<>();

        var listAccount = erpMdModuleService.listAccountBySobId(cid, uid, EREHeader.getSobId());

        for (var item : EREItems){
            String key = item.getAccountId() + "-" + item.getFromCurrencyId();
            BigDecimal sum = sumDiffExRate.getOrDefault(key, BigDecimal.ZERO);
            sumDiffExRate.put(key, sum.add(item.getDiffExRate()));
        }

        for (Map.Entry<String, BigDecimal> entry : sumDiffExRate.entrySet()) {

            var posting = new EREPosting();
            var cancelPosting = new EREPosting();
            var offSetPosting = new EREPosting();
            var cancelOffSetPosting = new EREPosting();


            String[] parts = entry.getKey().split("-");
            posting.setAccountId(Long.parseLong(parts[0]));
            posting.setFromCurrencyId(Long.parseLong(parts[1]));

            if (entry.getValue().compareTo(BigDecimal.ZERO) == 0) {
                continue;
            }else {
                link = link + 1;
            }

            var ereAccount = listAccount.stream().filter(x -> x.getIsEvaluateAccount() != null && x.getIsEvaluateAccount().equals(1)).findFirst().orElseGet(() -> null);

            if (ereAccount == null) {
                throw new BusinessException(errorMessage("no-offset-account-found"));
            }

            posting.setExchangeRateEvaluateId(EREHeader.getId());

            //partnerId
            if (entry.getValue().compareTo(BigDecimal.ZERO) > 0) {
                posting.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
            } else if (entry.getValue().compareTo(BigDecimal.ZERO) < 0) {
                posting.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
            }
            posting.setTransactionAmount(BigDecimal.ZERO);
            posting.setLocalAmount(entry.getValue());
            posting.setDocDate(EREHeader.getDocDate());
            posting.setPostingDate(EREHeader.getPostingDate());
            posting.setDescription("Exchange rate evaluation");
            if (ereAccount != null) {
                posting.setOffSetAccountId(ereAccount.getId());
            }
            posting.setCompanyId(cid);
            posting.setCreateBy(uid);
            posting.setUpdateBy(uid);
            posting.setStatus(Constants.ENTITY_ACTIVE);
            posting.setLink(link);
            posting.setIsReverse(0);

            erePostingRepo.save(posting);
            //==========================================================================================================
            cancelPosting.setExchangeRateEvaluateId(EREHeader.getId());
            cancelPosting.setAccountId(Long.parseLong(parts[0]));
            cancelPosting.setFromCurrencyId(Long.parseLong(parts[1]));
            //partnerId
            if (posting.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                cancelPosting.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
            } else if (posting.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                cancelPosting.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
            }
            cancelPosting.setTransactionAmount(BigDecimal.ZERO);
            cancelPosting.setLocalAmount(entry.getValue());

            Calendar doc = Calendar.getInstance();
            doc.setTime(EREHeader.getDocDate());
            doc.add(Calendar.DATE, 1);
            cancelPosting.setDocDate(doc.getTime());

            Calendar pos = Calendar.getInstance();
            pos.setTime(EREHeader.getPostingDate());
            pos.add(Calendar.DATE, 1);
            cancelPosting.setPostingDate(pos.getTime());

            cancelPosting.setDescription("Cancel");
            if (ereAccount != null) {
                cancelPosting.setOffSetAccountId(ereAccount.getId());
            }
            cancelPosting.setCompanyId(cid);
            cancelPosting.setCreateBy(uid);
            cancelPosting.setUpdateBy(uid);
            cancelPosting.setStatus(Constants.ENTITY_ACTIVE);
            cancelPosting.setLink(link);
            cancelPosting.setIsReverse(1);

            erePostingRepo.save(cancelPosting);
            //==========================================================================================================
            if (ereAccount != null) {
                offSetPosting.setExchangeRateEvaluateId(EREHeader.getId());
                offSetPosting.setAccountId(ereAccount.getId());
                offSetPosting.setFromCurrencyId(Long.parseLong(parts[1]));
                //partnerId
                if (entry.getValue().compareTo(BigDecimal.ZERO) < 0) {
                    offSetPosting.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
                } else if (entry.getValue().compareTo(BigDecimal.ZERO) > 0) {
                    offSetPosting.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
                }
                offSetPosting.setTransactionAmount(BigDecimal.ZERO);
                offSetPosting.setLocalAmount(entry.getValue());
                offSetPosting.setDocDate(EREHeader.getDocDate());
                offSetPosting.setPostingDate(EREHeader.getPostingDate());
                offSetPosting.setDescription("Exchange rate evaluation");
                offSetPosting.setOffSetAccountId(null);
                offSetPosting.setCompanyId(cid);
                offSetPosting.setCreateBy(uid);
                offSetPosting.setUpdateBy(uid);
                offSetPosting.setStatus(Constants.ENTITY_ACTIVE);
                offSetPosting.setLink(link);
                offSetPosting.setIsReverse(0);

                erePostingRepo.save(offSetPosting);
            }
            //==========================================================================================================

            cancelOffSetPosting.setExchangeRateEvaluateId(EREHeader.getId());
            cancelOffSetPosting.setAccountId(ereAccount.getId());
            cancelOffSetPosting.setFromCurrencyId(Long.parseLong(parts[1]));
            //partnerId
            if (offSetPosting.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                cancelOffSetPosting.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
            } else if (offSetPosting.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                cancelOffSetPosting.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
            }
            cancelOffSetPosting.setTransactionAmount(BigDecimal.ZERO);
            cancelOffSetPosting.setLocalAmount(entry.getValue());

            Calendar doc1 = Calendar.getInstance();
            doc1.setTime(EREHeader.getDocDate());
            doc1.add(Calendar.DATE, 1);
            cancelOffSetPosting.setDocDate(doc1.getTime());

            Calendar pos1 = Calendar.getInstance();
            pos1.setTime(EREHeader.getPostingDate());
            pos1.add(Calendar.DATE, 1);
            cancelOffSetPosting.setPostingDate(pos1.getTime());

            cancelOffSetPosting.setDescription("Cancel");
            cancelOffSetPosting.setCompanyId(cid);
            cancelOffSetPosting.setCreateBy(uid);
            cancelOffSetPosting.setUpdateBy(uid);
            cancelOffSetPosting.setStatus(Constants.ENTITY_ACTIVE);
            cancelOffSetPosting.setLink(link);
            cancelOffSetPosting.setIsReverse(1);

            erePostingRepo.save(cancelOffSetPosting);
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

    public List<EREPostingDTO> listEREPostingById(Long cid, Long id) {

        var ere = repo.findByCompanyIdAndId(cid, id).orElse(new ExRateEvaluate());

        if (ere.isNew()) {
            throw new EntityNotFoundException(ExRateEvaluate.class, id);
        }

        var erePostingList = erePostingRepo.findByCompanyIdAndExchangeRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        var result = EREPosting.toDTOs(erePostingList);

        return result;
    }

    public Page<List<Map<String, Object>>> search(Long cid, String search, String exRateEvaluateStage, Pageable pageable) {

        List<Integer> exRateEvaluateStageToQuerys = new ArrayList<Integer>();
        if(exRateEvaluateStage != null) {
            for (var carryForwardStageSplit : exRateEvaluateStage.split(",")) {
                exRateEvaluateStageToQuerys.add(Integer.parseInt(carryForwardStageSplit));
            }
        }
        else {
            exRateEvaluateStageToQuerys.add(0);
        }

        var result = repo.search(cid, StringUtils.lowerCase(search), exRateEvaluateStageToQuerys, pageable);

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

        //update items
        var itemsData = ereItemRepo.findByCompanyIdAndExchangeRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        for (var item : itemsData) {
            item.setUpdateBy(uid);
            item.setStatus(Constants.ENTITY_INACTIVE);
            ereItemRepo.save(item);
        }

        //update posting
        var postingData = erePostingRepo.findByCompanyIdAndExchangeRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        for (var posting : postingData) {
            posting.setUpdateBy(uid);
            posting.setStatus(Constants.ENTITY_INACTIVE);
            erePostingRepo.save(posting);
        }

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

        var listRateCurrentId = new ArrayList<Long>();
        var listRateRequestId = new ArrayList<Long>();

        for (var exRateCurrent : listRateCurrent) {
            listRateCurrentId.add(exRateCurrent.getExchangeRateId());
        }

        for (var exRateRequest : request.getExRateDTOList()) {
            listRateRequestId.add(exRateRequest.getExchangeRateId());

            if (!listRateCurrentId.contains(exRateRequest.getExchangeRateId())) {
                ERERate ereRate = ERERate.of(cid, uid, exRateRequest);
                ereRate.setCompanyId(cid);
                ereRate.setCreateBy(uid);
                ereRate.setUpdateBy(uid);
                ereRate.setStatus(exRateRequest.getStatus() == null ? Constants.ENTITY_ACTIVE : exRateRequest.getStatus());
                ereRate.setExRateEvaluateId(obj.getId());
            }
        }

        for (var exRateCurrent : listRateCurrent) {
            if (!listRateRequestId.contains(exRateCurrent.getExchangeRateId())) {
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
                throw new BusinessException(errorMessage("duplicate-data-with account" + objDTORequest.getObjectId() + "and type" + objDTORequest.getReconAccountType()));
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


        //update items
        var itemsData = ereItemRepo.findByCompanyIdAndExchangeRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        for (var item : itemsData) {
            item.setUpdateBy(uid);
            item.setStatus(Constants.ENTITY_INACTIVE);
            ereItemRepo.save(item);
        }

        //update posting
        var postingData = erePostingRepo.findByCompanyIdAndExchangeRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        for (var posting : postingData) {
            posting.setUpdateBy(uid);
            posting.setStatus(Constants.ENTITY_INACTIVE);
            erePostingRepo.save(posting);
        }

        var updateItems = createItem(cid, uid, result, listRateResult, listObjectResult);
        if (updateItems != null) {
            createPosting(cid, uid, result , updateItems);
        }
        return result;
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

    public ExRateEvaluateDTO changeStage(Long cid, String uid, ApproveRequest request) {
        var salePerson = erpMdModuleService.getSalePersonByUid(cid, uid);

        var EREHeader = repo.findByCompanyIdAndId(cid, request.getHeaderId()).orElse(new ExRateEvaluate());
        var baseCurrency = erpMdModuleService.getBaseExchangeRate(cid, uid);

        if (!request.getStage().equals(EREHeader.getExRateEvaluateStage())) {
            if (request.getStage().equals(Constants.EX_RATE_EVALUATE_STAGE.reviewed.v())) {
                EREHeader.setExRateEvaluateStage(Constants.EX_RATE_EVALUATE_STAGE.reviewed.v());
            } else if (request.getStage().equals(Constants.EX_RATE_EVALUATE_STAGE.rejected.v())) {
                EREHeader.setExRateEvaluateStage(Constants.EX_RATE_EVALUATE_STAGE.rejected.v());
            } else if (request.getStage().equals(Constants.EX_RATE_EVALUATE_STAGE.approved.v())) {
                EREHeader.setApprovedBy(salePerson.getId());
                EREHeader.setApprovedDate(new Date());
                EREHeader.setExRateEvaluateStage(Constants.EX_RATE_EVALUATE_STAGE.approved.v());

//                var invoiceFormatId = erpMdModuleService.getDocumentType(cid, uid, EREHeader.getDocumentTypeId()).getInvoiceFormatId();

                var listERERate = ereRateRepo.findByCompanyIdAndExRateEvaluateIdAndStatus(cid,EREHeader.getId(),Constants.ENTITY_ACTIVE);

                var exchangeRateIds = new HashSet<Long>();

                for (var ereRate : listERERate) {
                    exchangeRateIds.add(ereRate.getExchangeRateId());
                }

                var listExchangeRateDTO = erpMdModuleService.listExchangeRateByIds(cid, uid, exchangeRateIds.stream().collect(Collectors.toList()));

                var fromCurrencyIds = new HashSet<Long>();
                for (var exchangeRate : listExchangeRateDTO){
                    fromCurrencyIds.add(exchangeRate.getFromCurrency());
                }

                for (var currencyId : fromCurrencyIds) {
                    var listAccountPosting = erePostingRepo.getAccountPosting(cid, EREHeader.getId(), currencyId);
                    //GLHeader
                    for (var accountPosting : listAccountPosting){
                        var transHeader = new GlTransHeader();

                        transHeader.setCompanyId(cid);
                        transHeader.setCreateBy(uid);
                        transHeader.setUpdateBy(uid);
                        transHeader.setStatus(Constants.ENTITY_ACTIVE);
                        transHeader.setApprovedBy(salePerson.getId());
                        transHeader.setApprovedDate(new Date());
                        transHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
                        transHeader.setTransactionTypeId(EREHeader.getTransactionTypeId());

                        transHeader.setDescription("Exchange rate evaluate");
                        transHeader.setExchangeRateId(baseCurrency.getId());
                        transHeader.setExchangeRate(baseCurrency.getExchangeRate());
                        transHeader.setDocumentTypeId(EREHeader.getDocumentTypeId());
                        transHeader.setReferenceDocument("VAL");
                        transHeader.setDocDate(EREHeader.getDocDate());
                        transHeader.setPostingDate(EREHeader.getPostingDate());
                        if (EREHeader != null) {
                            transHeader.setPeriodId(EREHeader.getPeriodId());
                        }
                        transHeader.setSobId(EREHeader.getSobId());
                        transHeader.setSalePersonId(salePerson.getId());
                        if (accountPosting.getIsReverse() == 0) {
                           transHeader.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());
                        }else {
                            transHeader.setPostingType(Constants.TRANSACTION_POSTING_TYPE.invert.v());
                        }

                        transHeader.setFuncType(Constants.FUNC_TYPE.exchange_rate_evaluate.v());
                        transHeader.setFuncId(EREHeader.getId());
                        transHeader.setApprovedBy(salePerson.getId());
                        transHeader.setApprovedDate(new Date());
                        transHeader.setModuleId(Constants.MODULE_ID.GL.v()); // module GL
                        transHeader.setFromCurrencyId(currencyId);
                        transHeader.setFiscalYearId(EREHeader.getFiscalYearId());
                        transHeader = glTransHeaderRepo.save(transHeader);

                        var invoiceFormatLog = createInvoiceFormatService.create(cid, uid, transHeader.getId(), EREHeader.getInvoiceFormatId());
                        transHeader.setDocumentNumber(invoiceFormatLog.getNumberRange());
                        transHeader = glTransHeaderRepo.save(transHeader);


                        //GLDetails
                        var transDetail = new GlTransDetails();
                        transDetail.setCompanyId(cid);
                        transDetail.setCreateBy(uid);
                        transDetail.setUpdateBy(uid);
                        transDetail.setStatus(Constants.ENTITY_ACTIVE);
                        transDetail.setGlTransHeaderId(transHeader.getId());
                        transDetail.setRecordType(accountPosting.getRecordType());
                        transDetail.setAccountId(accountPosting.getAccountId());
                        transDetail.setTransactionAmount(accountPosting.getTransactionAmount());
                        transDetail.setLocalAmount(accountPosting.getTransactionAmount());
                        transDetail.setDescription(accountPosting.getDescription());
                        glTransDetailsRepo.save(transDetail);

                        var listOffSetAccount = erePostingRepo.getOffSetAccount(cid, EREHeader.getId(), accountPosting.getLink());

                        var offSetTransDetail = new GlTransDetails();
                        for (var offSetAccount : listOffSetAccount) {
                            if (accountPosting.getIsReverse() == offSetAccount.getIsReverse()){
                                offSetTransDetail.setCompanyId(cid);
                                offSetTransDetail.setCreateBy(uid);
                                offSetTransDetail.setUpdateBy(uid);
                                offSetTransDetail.setStatus(Constants.ENTITY_ACTIVE);
                                offSetTransDetail.setGlTransHeaderId(transHeader.getId());
                                offSetTransDetail.setRecordType(offSetAccount.getRecordType());
                                offSetTransDetail.setAccountId(offSetAccount.getAccountId());
                                offSetTransDetail.setTransactionAmount(offSetAccount.getTransactionAmount());
                                offSetTransDetail.setLocalAmount(offSetAccount.getTransactionAmount());
                                offSetTransDetail.setDescription(offSetAccount.getDescription());
                                glTransDetailsRepo.save(offSetTransDetail);
                            }
                        }

                        // set account history for offset account
                        AccountHistoryDTO accHistoryDTO = new AccountHistoryDTO();

                        accHistoryDTO.setAccountId(transDetail.getAccountId());
                        accHistoryDTO.setPeriodId(EREHeader.getPeriodId());

                        if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            accHistoryDTO.setDebitAmount(transDetail.getTransactionAmount());
                            accHistoryDTO.setCreditAmount(BigDecimal.ZERO);
                        }

                        if (transDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            accHistoryDTO.setCreditAmount(transDetail.getTransactionAmount());
                            accHistoryDTO.setDebitAmount(BigDecimal.ZERO);
                        }

                        accountHistoryService.create(cid, uid, accHistoryDTO);


                        // set account history for offset account
                        AccountHistoryDTO offSetAccHistoryDTO = new AccountHistoryDTO();

                        offSetAccHistoryDTO.setAccountId(offSetTransDetail.getAccountId());
                        offSetAccHistoryDTO.setPeriodId(EREHeader.getPeriodId());

                        if (offSetTransDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                            offSetAccHistoryDTO.setDebitAmount(offSetTransDetail.getTransactionAmount());
                            offSetAccHistoryDTO.setCreditAmount(BigDecimal.ZERO);
                        }

                        if (offSetTransDetail.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                            offSetAccHistoryDTO.setCreditAmount(offSetTransDetail.getTransactionAmount());
                            offSetAccHistoryDTO.setDebitAmount(BigDecimal.ZERO);
                        }

                        accountHistoryService.create(cid, uid, accHistoryDTO);

                    }
                }

            }
            var result = repo.save(EREHeader);
            return result.toDTO();
        }
        return EREHeader.toDTO();
    }
}
