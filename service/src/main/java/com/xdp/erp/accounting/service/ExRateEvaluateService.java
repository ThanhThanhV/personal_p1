package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.EREItemDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.md.share.dto.EREObjectDTO;
import com.xdp.erp.md.share.dto.ERERateDTO;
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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@Transactional
@Log4j2
public class ExRateEvaluateService {

    private final ExRateEvaluateRepo repo;

    private final ERERateRepo ereRateRepo;

    private final EREObjectRepo ereObjectRepo;


    private final TransactionHeaderRepo transactionHeaderRepo;

    private final TransactionItemRepo transactionItemRepo;

    private final ErpMdModuleService erpMdModuleService;

    private final EREItemRepo ereItemRepo;

    public ExRateEvaluateService(ExRateEvaluateRepo repo, ERERateRepo ereRateRepo, EREObjectRepo ereObjectRepo, TransactionHeaderRepo transactionHeaderRepo, TransactionItemRepo transactionItemRepo, ErpMdModuleService erpMdModuleService, EREItemRepo ereItemRepo) {
        this.repo = repo;
        this.ereRateRepo = ereRateRepo;
        this.ereObjectRepo = ereObjectRepo;
        this.transactionHeaderRepo = transactionHeaderRepo;
        this.transactionItemRepo = transactionItemRepo;
        this.erpMdModuleService = erpMdModuleService;
        this.ereItemRepo = ereItemRepo;
    }

    /** create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     * **/

    public CreateExRateEvaluate create(Long cid, String uid, CreateExRateEvaluate request) {

        var exRateDTO = ExRateEvaluate.toDTOFromCreateExRateEvaluate(request);

        if (exRateDTO.getExRateEvaluateStage() == null){
            exRateDTO.setExRateEvaluateStage(Constants.EX_RATE_EVALUATE_STAGE.draft.v());
        }

        ExRateEvaluate obj = ExRateEvaluate.of(cid, uid, exRateDTO);

        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(exRateDTO.getStatus() == null ? Constants.ENTITY_ACTIVE : exRateDTO.getStatus());
        obj = repo.save(obj);

        var sequence = repo.countByCompanyIdAndIdLessThanEqual(cid, obj.getId());

        var exRateEvaluateNumber = String.format("%010d", sequence);

        obj.setExRateEvaluateNumber(exRateEvaluateNumber);
        obj.setSequence(sequence);
        obj = repo.save(obj);

        var result = CreateExRateEvaluate.ofFromExRateEvaluateDTO(obj.toDTO());

        var listEreCurrency = new ArrayList<ERERateDTO>();

        for (var ereCurrencyDTO : request.getExRateDTOList()){

            ERERate ereRate = ERERate.of(cid, uid, ereCurrencyDTO);
            ereRate.setCompanyId(cid);
            ereRate.setCreateBy(uid);
            ereRate.setUpdateBy(uid);
            ereRate.setStatus(ereCurrencyDTO.getStatus() == null ? Constants.ENTITY_ACTIVE : ereCurrencyDTO.getStatus());
            ereRate.setExRateEvaluateId(obj.getId());

            ereRate = ereRateRepo.save(ereRate);

            listEreCurrency.add(ereRate.toDTO());
            result.setExRateDTOList(listEreCurrency);

        }


        var listEREObject = new ArrayList<EREObjectDTO>();

        for (var ereObjectDTO : request.getObjectDTOList()){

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

        createItem(cid, uid, obj.getId());

        return result;
    }

    /** update Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     * **/


    public CreateExRateEvaluate findByCompanyIdAndId(Long cid, Long id) {

        ExRateEvaluate obj = repo.findByCompanyIdAndId(cid,id).orElse(new ExRateEvaluate());

        if (obj.isNew()){
            throw new EntityNotFoundException(ExRateEvaluate.class, id);
        }

        var listEreCurrency = new ArrayList<ERERateDTO>();

        var listEREObject = new ArrayList<EREObjectDTO>();

        var ereCurrencyList = ereRateRepo.findByCompanyIdAndExRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        for (var ereCurrency : ereCurrencyList){
            listEreCurrency.add(ereCurrency.toDTO());
        }

        var ereObjectList = ereObjectRepo.findByCompanyIdAndExRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        for (var ereObject : ereObjectList){
            listEREObject.add(ereObject.toDTO());
        }

        var result = CreateExRateEvaluate.ofFromExRateEvaluateDTO(obj.toDTO());

        result.setExRateDTOList(listEreCurrency);
        result.setObjectDTOList(listEREObject);

        return result;
    }

    public List<EREItemDTO> listByExchangeRateEvaluateId(Long cid, Long id) {

        var ere = repo.findByCompanyIdAndId(cid,id).orElse(new ExRateEvaluate());

        if (ere.isNew()){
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

        ExRateEvaluate obj = repo.findByCompanyIdAndId(cid,id).orElse(new ExRateEvaluate());

        obj.setStatus(Constants.ENTITY_INACTIVE);
        obj.setUpdateBy(uid);

        if (obj.isNew()){
            throw new EntityNotFoundException(ExRateEvaluate.class, id);
        }

        var listEreCurrency = new ArrayList<ERERateDTO>();

        var listEREObject = new ArrayList<EREObjectDTO>();

        var ereCurrencyList = ereRateRepo.findByCompanyIdAndExRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        for (var ereCurrency : ereCurrencyList){

            ereCurrency.setStatus(Constants.ENTITY_INACTIVE);
            ereCurrency.setUpdateBy(uid);
            ereRateRepo.save(ereCurrency);
            listEreCurrency.add(ereCurrency.toDTO());

        }

        var ereObjectList = ereObjectRepo.findByCompanyIdAndExRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        for (var ereObject : ereObjectList){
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
        ExRateEvaluate obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new EntityNotFoundException(ExRateEvaluate.class, id));
        MapperUtils.copyWithoutAudit(request, obj);


        //update rate
        
        var listRateCurrent = ereRateRepo.findByCompanyIdAndExRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        var listRateCrId = new ArrayList<Long>();
        var listRateRed = new ArrayList<Long>();

        for (var exRateCurrent : listRateCurrent){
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

                ereRate = ereRateRepo.save(ereRate);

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

        var listObjectCrId = new ArrayList<Long>();
        var listObjectReqId = new ArrayList<Long>();

        for (var objectCurrent : listObjectCurrent){
            listObjectCrId.add(objectCurrent.getObjectId());
        }

        for (var exObjectReq : request.getObjectDTOList()) {

            listObjectReqId.add(exObjectReq.getObjectId());

            if (!listObjectCrId.contains(exObjectReq.getObjectId())) {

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

                var exObjectReq = request.getObjectDTOList().stream().filter(x -> x.getObjectId().equals(exObjectCurrent.getObjectId())).findFirst().orElse(null);

                if (exObjectReq != null){

                    if (!exObjectReq.getReconAccountType().equals(exObjectCurrent.getReconAccountType())){

                        exObjectCurrent.setUpdateBy(uid);
                        exObjectCurrent.setStatus(Constants.ENTITY_INACTIVE);
                        ereObjectRepo.save(exObjectCurrent);

                    }

                } else {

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
        
        return result;
    }

    public List<EREItemDTO> createItem(Long cid, String uid, Long exEvaluateId) {

        var result = new ArrayList<EREItemDTO>();

        var listEREObject = ereObjectRepo.findByCompanyIdAndExRateEvaluateIdAndStatus(cid, exEvaluateId, Constants.ENTITY_ACTIVE);

        var customerIds = new HashSet<Long>();
        var accountNormalIds = new HashSet<Long>();
        var accountIds = new HashSet<Long>();

        for (var object : listEREObject) {

            if (object.getReconAccountType().equals(Constants.RECON_ACCOUNT_TYPE.customer.v())) {
                customerIds.add(object.getObjectId());
            }

            if (object.getReconAccountType().equals(Constants.RECON_ACCOUNT_TYPE.normal.v())) {
                accountNormalIds.add(object.getObjectId());
            }

            if (object.getReconAccountType().equals(Constants.RECON_ACCOUNT_TYPE.account.v())) {
                accountIds.add(object.getObjectId());
            }

        }

        var listAccount = erpMdModuleService.listAccountByIds(cid, uid, accountIds);


        var listEreRate = ereRateRepo.findByCompanyIdAndExRateEvaluateIdAndStatus(cid, exEvaluateId, Constants.ENTITY_ACTIVE);


        var listExchangeRate = erpMdModuleService.listExchangeRateByIds(cid, uid, listEreRate.stream().map(ERERate::getExchangeRateId).collect(Collectors.toList()));

        for (var ereRate : listEreRate) {

            var exchangeRate = listExchangeRate.stream().filter(x -> x.getId().equals(ereRate.getExchangeRateId())).findFirst().orElse(null);

            if (exchangeRate == null) {
                new BusinessException(errorMessage("no-exchange-rate-found") , ereRate.getExchangeRateId().toString());
            }

            var listTransItem = transactionItemRepo.findAllByCompanyIdAndAccountIdInAndStatus(cid,  accountIds.stream().collect(Collectors.toList()), Constants.ENTITY_ACTIVE);

            var listTransHeaderIds = new HashSet<Long>();

            for (var item : listTransItem) {
                listTransHeaderIds.add(item.getTransactionHeaderId());
            }

            var listItemResult = new ArrayList<TransactionItem>();

            var listTransHeader = transactionHeaderRepo.findByCompanyIdAndExchangeRateIdAndIdInAndStatus(cid, ereRate.getExchangeRateId(), listTransHeaderIds.stream().collect(Collectors.toList()), Constants.ENTITY_ACTIVE);

            if (listTransHeader.size() == 0) {
                new BusinessException(errorMessage("no-transactions-using-this-rate") , ereRate.getExchangeRateId().toString());
            }

            for (var header : listTransHeader){
                listItemResult.addAll(listTransItem.stream().filter(item -> item.getTransactionHeaderId().equals(header.getId())).collect(Collectors.toList()));
            }

            for (var item : listItemResult){

                var ereItemDTO = new EREItemDTO();

                var header = listTransHeader.stream().filter(h -> h.getId().equals(item.getTransactionHeaderId())).findFirst().get();
                var account = listAccount.stream().filter(a -> a.getId().equals(item.getAccountId())).findFirst().get();

                ereItemDTO.setExchangeRateEvaluateId(exEvaluateId);
                ereItemDTO.setExRateEvaluate(exchangeRate.getExchangeRate());
                ereItemDTO.setAccountId(item.getAccountId());
                ereItemDTO.setAccountCode(account.getAccountCode());
                ereItemDTO.setTransactionHeaderId(header.getId());
                ereItemDTO.setDocumentNumber(header.getDocumentNumber());
                ereItemDTO.setDocumentExRate(header.getExchangeRate());
                ereItemDTO.setExchangeRateId(ereRate.getExchangeRateId());
                ereItemDTO.setTransactionTypeId(header.getTransactionTypeId());
                ereItemDTO.setBaseAmount(item.getTransactionAmount());

                var ereItem = EREItem.of(cid, uid, ereItemDTO);
                ereItem.setCompanyId(cid);
                ereItem.setCreateBy(uid);
                ereItem.setUpdateBy(uid);
                ereItem.setStatus(Constants.ENTITY_ACTIVE);

                ereItem = ereItemRepo.save(ereItem);

                result.add(ereItem.toDTO());

            }

        }

        return result;

    }

//    public CoElementDTO update(Long cid, String uid, Long id, CoElementDTO request) {
////        valid(cid, request);
//        CoElement obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new EntityNotFoundException(CoElement.class, id));
//        MapperUtils.copyWithoutAudit(request, obj);
//        obj.setUpdateBy(uid);
//        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_INACTIVE : request.getStatus());
//        obj = repo.save(obj);
//
////        try{
////            repo.checkExists(cid, request.getCurrencyId(), Constants.NOT_DELETED);
////        }catch (IncorrectResultSizeDataAccessException ex){
////            throw new BusinessException("duplicate-data-with-this-type-and-code");
////        }
//        return obj.toDTO();
//    }
//
//    /** delete Account
//     * cid : id of company update
//     * uid: id of user update
//     * id: id of record
//     * **/
//
//    public CoElementDTO markDelete(Long cid, String uid, Long id) {
//        CoElement obj = repo.findByCompanyIdAndId(cid,id).orElseThrow(() -> new EntityNotFoundException(CoElement.class, id));
//        obj.setStatus(Constants.ENTITY_INACTIVE);
//        obj.setUpdateBy(uid);
//        obj = repo.save(obj);
//
//        return obj.toDTO();
//    }
//
//    /** search Account
//     * cid : id of company update
//     * search: String searchText
//     * **/
////    public Page<Map<String, Object>> search(Long cid, Pageable pageable) {
////        return repo.search(cid, pageable);
////    }
//
//    /** list all Account
//     * cid : id of company get
//     * **/
////    public List<Map<String, Object>> list(Long cid) {
////        return repo.listByCompanyIdAndStatus(cid, Constants.NOT_DELETED);
////    }
//
//    /** find Account by id
//     * cid : id of company update
//     * search: String searchText
//     * **/
//    public CoElement findByCompanyIdAndId(Long cid, Long id) {
//        CoElement obj = repo.findByCompanyIdAndId(cid, id).orElse(new CoElement());
//        return obj;
//    }
//
//    public CoElement findByTransactionItemId(Long cid, Long id) {
//        return repo.findByCompanyIdAndTransactionItemId(cid, id);
//    }
}
