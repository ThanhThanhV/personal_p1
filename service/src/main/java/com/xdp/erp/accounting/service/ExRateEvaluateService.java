package com.xdp.erp.accounting.service;

import com.aspose.cells.PageOrientationType;
import com.aspose.cells.SaveFormat;
import com.xdp.erp.accounting.dto.EREItemDTO;
import com.xdp.erp.accounting.dto.EREPostingDTO;
import com.xdp.erp.accounting.dto.oldMd.ERERateDTO;
import com.xdp.erp.accounting.dto.oldMd.GlTransDetailsDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.process.ExcelAccountingProcessor;
import com.xdp.erp.accounting.process.ExcelHeader;
import com.xdp.erp.accounting.process.ExcelRow;
import com.xdp.erp.accounting.process.ExcelSheet;
import com.xdp.erp.accounting.repo.*;
import com.xdp.erp.accounting.request.oldMd.ApproveRequest;
import com.xdp.erp.accounting.request.oldMd.CreateExRateEvaluate;
import com.xdp.erp.accounting.request.oldMd.CreateGlTransHeader;
import com.xdp.erp.accounting.utils.ConstantsAccounting;
import com.xdp.erp.md.share.dto.AccountDTO;
import com.xdp.erp.md.share.dto.ExRateEvaluateDTO;
import com.xdp.erp.md.share.dto.ExchangeRateDTO;
import com.xdp.erp.md.share.dto.PeriodDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.MapperUtils;
import lombok.Data;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.lang.StringUtils;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.jetbrains.annotations.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
import java.math.RoundingMode;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@Transactional
@Log4j2
public class ExRateEvaluateService {

    private final ExRateEvaluateRepo repo;

    private final EREItemRepo ereItemRepo;

    private final EREPostingRepo erePostingRepo;

    private final ERERateRepo ereRateRepo;

    private final EREAccountingDeclarationRepo ereAccountingDeclarationRepo;

    private final EREAccountRepo ereAccountRepo;

    private final ErpMdModuleService erpMdModuleService;

    private final AccountHistoryService accountHistoryService;

    private final GlTransHeaderService glTransHeaderService;

    private final ArTransDetailsRepo arTransDetailsRepo;

    private final ApTransDetailsRepo apTransDetailsRepo;

    public ExRateEvaluateService(ExRateEvaluateRepo repo,
                                 EREItemRepo ereItemRepo,
                                 EREPostingRepo erePostingRepo,
                                 ERERateRepo ereRateRepo,
                                 EREAccountingDeclarationRepo ereAccountingDeclarationRepo,
                                 EREAccountRepo ereAccountRepo,
                                 ErpMdModuleService erpMdModuleService,
                                 AccountHistoryService accountHistoryService, GlTransHeaderService glTransHeaderService, ArTransDetailsRepo arTransDetailsRepo, ApTransDetailsRepo apTransDetailsRepo) {
        this.repo = repo;
        this.ereItemRepo = ereItemRepo;
        this.erePostingRepo = erePostingRepo;
        this.ereRateRepo = ereRateRepo;
        this.ereAccountingDeclarationRepo = ereAccountingDeclarationRepo;
        this.ereAccountRepo = ereAccountRepo;
        this.erpMdModuleService = erpMdModuleService;
        this.accountHistoryService = accountHistoryService;
        this.glTransHeaderService = glTransHeaderService;
        this.arTransDetailsRepo = arTransDetailsRepo;
        this.apTransDetailsRepo = apTransDetailsRepo;
    }


    /**
     * create Account
     * cid : id of company update
     * uid: id of user update
     * request: payload update
     **/

    public CreateExRateEvaluate create(Long cid, String uid, CreateExRateEvaluate request) throws ParseException {

        ExRateEvaluateDTO exRateEvaluateDTO = ExRateEvaluate.toDTOFromCreateExRateEvaluate(request);

        if (exRateEvaluateDTO.getExRateEvaluateStage() == null) {
            exRateEvaluateDTO.setExRateEvaluateStage(Constants.EX_RATE_EVALUATE_STAGE.draft.v());
        }

        ExRateEvaluate obj = ExRateEvaluate.of(cid, uid, exRateEvaluateDTO);

        //check ERE existed
        if (obj.getExRateEvaluateStage() == Constants.EX_RATE_EVALUATE_STAGE.draft.v()) {
            var validERECreate = repo.validERECreate(cid, obj.getFiscalYearId(), obj.getAccountingDeclarationId(), obj.getPeriodId());
            if(!validERECreate.isEmpty()){
                throw new BusinessException(errorMessage("ERE_existed"));
            }
        }

        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus(exRateEvaluateDTO.getStatus() == null ? Constants.ENTITY_ACTIVE : exRateEvaluateDTO.getStatus());
        obj = repo.save(obj);
        var sequence = repo.countByCompanyIdAndIdLessThanEqual(cid, obj.getId());
        var exRateEvaluateNumber = String.format("%010d", sequence);
        obj.setExRateEvaluateNumber(exRateEvaluateNumber);
        obj = repo.save(obj);

        var result = CreateExRateEvaluate.ofFromExRateEvaluateDTO(obj.toDTO());

        Optional<EREAccountingDeclaration> EREAccountingDeclaration  = ereAccountingDeclarationRepo.findByCompanyIdAndIdAndStatus(cid, request.getAccountingDeclarationId(), Constants.ENTITY_ACTIVE);

        var currencyIdList = new HashSet<Long>();
        currencyIdList.addAll(request.getExRateDTOList().stream().map(ERERateDTO::getCurrencyId).collect(Collectors.toSet()));

        List<ExchangeRateDTO> exchangeRateByDate = erpMdModuleService.getExchangeRateByDate(cid, uid, request.getPostingDate(), currencyIdList, EREAccountingDeclaration.get().getExchangeRateTypeId());

        var listERERate = new ArrayList<ERERateDTO>();
        for (var ereRate : exchangeRateByDate){
            ERERate ereRateDTO = new ERERate();
            ereRateDTO.setCompanyId(cid);
            ereRateDTO.setCreateBy(uid);
            ereRateDTO.setUpdateBy(uid);
            ereRateDTO.setStatus(Constants.ENTITY_ACTIVE);
            ereRateDTO.setExchangeRateEvaluateId(obj.getId());
            ereRateDTO.setExchangeRateId(ereRate.getId());
            ereRateDTO.setCurrencyId(ereRate.getFromCurrency());
            ereRateDTO.setExchangeRate(ereRate.getExchangeRate());

            ereRateDTO = ereRateRepo.save(ereRateDTO);
            listERERate.add(ereRateDTO.toDTO());
            result.setExRateDTOList(listERERate);
        }

        var listEREAccount = ereAccountRepo.getListEREAccount(cid, request.getAccountingDeclarationId());

        if (!listEREAccount.isEmpty()){
            var EREItems = createItem(cid, uid, result, listERERate, listEREAccount);

            if (EREItems != null) {
                createPosting(cid, uid, result , EREItems);
            }
        }else{
            throw new BusinessException(errorMessage("ERE_account-not-found"));
        }

        return result;
    }

    public List<EREItemDTO> createItem(Long cid, String uid, CreateExRateEvaluate EREHeader, List<ERERateDTO> listERERate, @NotNull List<EREAccount> ListEREAccount) {

        List<EREItemDTO> result = new ArrayList<>();

        Set<Long> currencyIds = listERERate.stream().map(ERERateDTO::getCurrencyId).collect(Collectors.toSet());

        //Period
        var listBeforeFromPeriod = erpMdModuleService.getBeforePeriodByDate(cid, uid, EREHeader.getPostingDate());

        var periodIdsQuery = listBeforeFromPeriod.stream().map(PeriodDTO::getId).collect(Collectors.toSet());

        Long exchangeRateEvaluateId = EREHeader.getId();

//        var accountsId = new HashSet<Long>();
//        for (var account : ListEREAccount) {
//            List<Map<String, Object>> checkAccountIsUsing = repo.accountIsUsing(cid, EREHeader.getSobId(), account.getAccountId(),EREHeader.getPeriodId(),exchangeRateEvaluateId);
//            if (checkAccountIsUsing.isEmpty()) {
//                accountsId.add(account.getAccountId());
//            }
//        }
        List<Long> listTransactionItemIsUsed = ereItemRepo.getTransactionItemIdIsUser(cid,EREHeader.getAccountingDeclarationId());
        var accountsId = ListEREAccount.stream().map(EREAccount::getAccountId).collect(Collectors.toSet());
        //Get transaction to evaluate
        List<Map<String, Object>> itemsData = repo.getEREItems(cid, EREHeader.getSobId(), currencyIds, accountsId, periodIdsQuery, EREHeader.getPeriodId(),listTransactionItemIsUsed);
        List<Map<String, Object>> _items = new ArrayList<>(itemsData);

        Set<Long> referenceItemIds = itemsData.stream().map(x -> Long.parseLong(x.get("referenceItemId").toString())).collect(Collectors.toSet());
        List<ArTransDetails> itemsDetailAr = arTransDetailsRepo.findArTransDetailByIds(cid, referenceItemIds);
        List<ApTransDetails> itemsDetailAp = apTransDetailsRepo.findApTransDetailByIds(cid, referenceItemIds);

        for (var item : _items) {
            Long referenceItemId = Long.parseLong(item.get("referenceItemId").toString());
            for (ArTransDetails arTransDetails : itemsDetailAr) {
                assert arTransDetails.getId() != null;
                if (arTransDetails.getId().equals(referenceItemId)
                    && arTransDetails.getClearingStatus() == 0) {
                    itemsData.remove(item);
                }
            }
            for (ApTransDetails apTransDetails : itemsDetailAp) {
                assert apTransDetails.getId() != null;
                if (apTransDetails.getId().equals(referenceItemId)
                        && apTransDetails.getClearingStatus() == 0) {
                    itemsData.remove(item);
                }
            }
        }
        if (itemsData.isEmpty()) {
            throw new BusinessException(errorMessage("no-transactions-found"));
        }else {
            for (var item : itemsData) {
                var ereItem = new EREItem();

                if (item.get("accountId") == null ||
                    item.get("documentNumber") == null ||
                    item.get("transactionItemId") == null ||
                    item.get("currencyId") == null ||
                    item.get("transactionAmount") == null ||
                    item.get("transactionHeaderId") == null ||
                    item.get("documentTypeId") == null ||
                    item.get("exchangeRate") == null
                ){
                    continue;
                }

                ereItem.setFuncType(Integer.parseInt(item.get("funcType").toString()));

                //accountId
                ereItem.setAccountId(Long.parseLong(item.get("accountId").toString()));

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

                //currencyId
                ereItem.setCurrencyId(Long.parseLong(item.get("currencyId").toString()));

                //exchangeRate
                BigDecimal localAmount = new BigDecimal(item.get("localAmount").toString());
                BigDecimal transactionAmount = new BigDecimal(item.get("transactionAmount").toString());

                BigDecimal exchangeRate = BigDecimal.ZERO;
                if (transactionAmount.compareTo(BigDecimal.ZERO) != 0) {
                    exchangeRate = localAmount.divide(transactionAmount, 10, RoundingMode.CEILING);
                }
                ereItem.setDocumentExRate(exchangeRate);


                var exRateEvaluate = listERERate.stream().filter(x -> x.getCurrencyId().equals(item.get("currencyId"))).findAny().orElse(null);

                if(exRateEvaluate != null){
                    ereItem.setExRateEvaluate(exRateEvaluate.getExchangeRate());
                }else {
                    ereItem.setExRateEvaluate(null);
                }

                int funcType = ereItem.getFuncType();

                //diffExRate
                var diffExRate = BigDecimal.ZERO;
                if (funcType == Constants.FUNC_TYPE.vendor_invoice.v()
                        || funcType == Constants.FUNC_TYPE.vendor_down_payment.v()
                        || funcType == Constants.FUNC_TYPE.vendor_outgoing_payment.v()) {
                     diffExRate = (ereItem.getExRateEvaluate().subtract(ereItem.getDocumentExRate()))
                            .multiply(ereItem.getTransactionAmount()).negate();
                } else {
                    diffExRate = (ereItem.getExRateEvaluate().subtract(ereItem.getDocumentExRate()))
                            .multiply(ereItem.getTransactionAmount());
                }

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
        var postingAccount = new AccountDTO();

        //postingAccount
        Optional<EREAccountingDeclaration> accountingDeclaration = ereAccountingDeclarationRepo.findByCompanyIdAndIdAndStatus(cid, EREHeader.getAccountingDeclarationId(), Constants.ENTITY_ACTIVE);
        if (accountingDeclaration != null && accountingDeclaration.get().getPostingAccountId() != null){
            Set<Long> postingAccountId = new HashSet<Long>(){{
                add(accountingDeclaration.get().getPostingAccountId());
            }};
            var listPostingAccount = erpMdModuleService.listAccountByIds(cid, uid, postingAccountId );
            postingAccount = listPostingAccount.stream().filter(x -> x.getId().equals(accountingDeclaration.get().getPostingAccountId())).findFirst().orElseGet(() -> null);
        }
        List<SumFromAccountAndCurrency> sumList = new ArrayList<>();
        Set<String> sumListIds = new HashSet<>();

        for (var item : EREItems){
            String key = item.getAccountId() + "-" + item.getCurrencyId();
            SumFromAccountAndCurrency sum;
            if (sumListIds.contains(key)) {
                //get sum in list by key
                sum = sumList.stream().filter(x -> x.getKey().equals(key)).findFirst().orElseGet(() -> null);
                sum.setDiffExRate(sum.getDiffExRate().add(item.getDiffExRate()));
                sum.setTransactionAmount(sum.getTransactionAmount().add(item.getTransactionAmount()));
            } else {
                sum = new SumFromAccountAndCurrency();
                sum.setKey(key);
                sum.setDiffExRate(sum.getDiffExRate().add(item.getDiffExRate()));
                sum.setTransactionAmount(sum.getTransactionAmount().add(item.getTransactionAmount()));
                sumListIds.add(key);
                sumList.add(sum);
            }
        }


        for (SumFromAccountAndCurrency entry : sumList) {
            var posting = new EREPosting();
            var cancelPosting = new EREPosting();
            var offSetPosting = new EREPosting();
            var cancelOffSetPosting = new EREPosting();

            String[] parts = entry.getKey().split("-");
            if (accountingDeclaration.get().getPostingAccountId() != null){
                posting.setAccountId(postingAccount.getId());
                posting.setCurrencyId(Long.parseLong(parts[1]));
            }else{
                posting.setAccountId(Long.parseLong(parts[0]));
                posting.setCurrencyId(Long.parseLong(parts[1]));
            }

            if (entry.getDiffExRate().compareTo(BigDecimal.ZERO) == 0) {
                continue;
            }else {
                link = link + 1;
            }

            if (accountingDeclaration.get().getReEvaluateAccountId() == null) {
                throw new BusinessException(errorMessage("re-evaluate-account-found"));
            }

            posting.setExchangeRateEvaluateId(EREHeader.getId());

            if ((entry.diffExRate.compareTo(BigDecimal.ZERO) > 0 && entry.transactionAmount.compareTo(BigDecimal.ZERO) > 0) ||
                    (entry.diffExRate.compareTo(BigDecimal.ZERO) < 0 && entry.transactionAmount.compareTo(BigDecimal.ZERO) < 0)) {
                posting.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
            } else{
                posting.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
            }
            posting.setTransactionAmount(BigDecimal.ZERO);
            posting.setLocalAmount(entry.getDiffExRate());
            posting.setDocDate(EREHeader.getDocDate());
            posting.setPostingDate(EREHeader.getPostingDate());
            posting.setDescription(EREHeader.getDescription());
            posting.setReEvaluateAccountId(accountingDeclaration.get().getReEvaluateAccountId());
            posting.setCompanyId(cid);
            posting.setCreateBy(uid);
            posting.setUpdateBy(uid);
            posting.setStatus(Constants.ENTITY_ACTIVE);
            posting.setLink(link);
            posting.setIsReverse(0);

            erePostingRepo.save(posting);
            //==========================================================================================================
            cancelPosting.setExchangeRateEvaluateId(EREHeader.getId());

            if (accountingDeclaration.get().getPostingAccountId() != null){
                cancelPosting.setAccountId(postingAccount.getId());
                cancelPosting.setCurrencyId(Long.parseLong(parts[1]));
            }else{
                cancelPosting.setAccountId(Long.parseLong(parts[0]));
                cancelPosting.setCurrencyId(Long.parseLong(parts[1]));
            }

            if (posting.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                cancelPosting.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
            } else if (posting.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                cancelPosting.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
            }
            cancelPosting.setTransactionAmount(BigDecimal.ZERO);
            cancelPosting.setLocalAmount(entry.getDiffExRate());

            Calendar doc = Calendar.getInstance();
            doc.setTime(EREHeader.getDocDate());
            doc.add(Calendar.DATE, 1);
            cancelPosting.setDocDate(doc.getTime());

            Calendar pos = Calendar.getInstance();
            pos.setTime(EREHeader.getPostingDate());
            pos.add(Calendar.DATE, 1);
            cancelPosting.setPostingDate(pos.getTime());

            cancelPosting.setDescription(EREHeader.getDescription());
            cancelPosting.setReEvaluateAccountId(accountingDeclaration.get().getReEvaluateAccountId());
            cancelPosting.setCompanyId(cid);
            cancelPosting.setCreateBy(uid);
            cancelPosting.setUpdateBy(uid);
            cancelPosting.setStatus(Constants.ENTITY_ACTIVE);
            cancelPosting.setLink(link);
            cancelPosting.setIsReverse(1);

            erePostingRepo.save(cancelPosting);
            //==========================================================================================================
            offSetPosting.setExchangeRateEvaluateId(EREHeader.getId());
            offSetPosting.setAccountId(accountingDeclaration.get().getReEvaluateAccountId());

            if ((entry.diffExRate.compareTo(BigDecimal.ZERO) > 0 && entry.transactionAmount.compareTo(BigDecimal.ZERO) > 0) ||
                    (entry.diffExRate.compareTo(BigDecimal.ZERO) < 0 && entry.transactionAmount.compareTo(BigDecimal.ZERO) < 0)) {
                offSetPosting.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
            } else{
                offSetPosting.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
            }

            offSetPosting.setTransactionAmount(BigDecimal.ZERO);
            offSetPosting.setLocalAmount(entry.getDiffExRate());
            offSetPosting.setDocDate(EREHeader.getDocDate());
            offSetPosting.setPostingDate(EREHeader.getPostingDate());
            offSetPosting.setDescription(EREHeader.getDescription());
            offSetPosting.setReEvaluateAccountId(null);
            offSetPosting.setCompanyId(cid);
            offSetPosting.setCreateBy(uid);
            offSetPosting.setUpdateBy(uid);
            offSetPosting.setStatus(Constants.ENTITY_ACTIVE);
            offSetPosting.setLink(link);
            offSetPosting.setIsReverse(0);

            erePostingRepo.save(offSetPosting);
            //==========================================================================================================

            cancelOffSetPosting.setExchangeRateEvaluateId(EREHeader.getId());
            cancelOffSetPosting.setAccountId(accountingDeclaration.get().getReEvaluateAccountId());

            if (offSetPosting.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_DEBIT)) {
                cancelOffSetPosting.setRecordType(Constants.TRANSACTION_RECORD_TYPE_CREDIT);
            } else if (offSetPosting.getRecordType().equals(Constants.TRANSACTION_RECORD_TYPE_CREDIT)) {
                cancelOffSetPosting.setRecordType(Constants.TRANSACTION_RECORD_TYPE_DEBIT);
            }
            cancelOffSetPosting.setTransactionAmount(BigDecimal.ZERO);
            cancelOffSetPosting.setLocalAmount(entry.getDiffExRate());

            Calendar doc1 = Calendar.getInstance();
            doc1.setTime(EREHeader.getDocDate());
            doc1.add(Calendar.DATE, 1);
            cancelOffSetPosting.setDocDate(doc1.getTime());

            Calendar pos1 = Calendar.getInstance();
            pos1.setTime(EREHeader.getPostingDate());
            pos1.add(Calendar.DATE, 1);
            cancelOffSetPosting.setPostingDate(pos1.getTime());

            cancelOffSetPosting.setDescription(EREHeader.getDescription());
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


        var ereCurrencyList = ereRateRepo.findByCompanyIdAndExchangeRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        for (var ereCurrency : ereCurrencyList) {
            listEreCurrency.add(ereCurrency.toDTO());
        }

        var result = CreateExRateEvaluate.ofFromExRateEvaluateDTO(obj.toDTO());

        result.setExRateDTOList(listEreCurrency);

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

    public Page<List<Map<String, Object>>> search(Long cid, String search, String exRateEvaluateStage,
                                                  Date fromDate, Date toDate, Pageable pageable) {

        List<Integer> exRateEvaluateStageToQuerys = new ArrayList<Integer>();
        if(exRateEvaluateStage != null) {
            for (var carryForwardStageSplit : exRateEvaluateStage.split(",")) {
                exRateEvaluateStageToQuerys.add(Integer.parseInt(carryForwardStageSplit));
            }
        }
        else {
            exRateEvaluateStageToQuerys.add(0);
        }

        var result = repo.search(cid, StringUtils.lowerCase(search), exRateEvaluateStageToQuerys, fromDate, toDate, pageable);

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

        var ereCurrencyList = ereRateRepo.findByCompanyIdAndExchangeRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        for (var ereCurrency : ereCurrencyList) {

            ereCurrency.setStatus(Constants.ENTITY_INACTIVE);
            ereCurrency.setUpdateBy(uid);
            ereRateRepo.save(ereCurrency);
            listEreCurrency.add(ereCurrency.toDTO());

        }

        var result = CreateExRateEvaluate.ofFromExRateEvaluateDTO(obj.toDTO());

        result.setExRateDTOList(listEreCurrency);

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

        return null;
    }

    public CreateExRateEvaluate update(Long cid, String uid, Long id, CreateExRateEvaluate request) {

        ExRateEvaluate obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(ExRateEvaluate.class, id));
        MapperUtils.copyWithoutAudit(request, obj);
        var result = CreateExRateEvaluate.ofFromExRateEvaluateDTO(obj.toDTO());

        //inactive rate
        var listRateCurrent = ereRateRepo.findByCompanyIdAndExchangeRateEvaluateIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);
        for (var exRateCurrent : listRateCurrent) {
            exRateCurrent.setUpdateBy(uid);
            exRateCurrent.setStatus(Constants.ENTITY_INACTIVE);
            ereRateRepo.save(exRateCurrent);
        }

        Optional<EREAccountingDeclaration> EREAccountingDeclaration  = ereAccountingDeclarationRepo.findByCompanyIdAndIdAndStatus(cid, request.getAccountingDeclarationId(), Constants.ENTITY_ACTIVE);

        var currencyIdList = new HashSet<Long>();
        for (var currencyId : request.getExRateDTOList()) {
            currencyIdList.add(currencyId.getCurrencyId());
        }

        List<ExchangeRateDTO> exchangeRateByDate = erpMdModuleService.getExchangeRateByDate(cid, uid, request.getPostingDate(), currencyIdList, EREAccountingDeclaration.get().getExchangeRateTypeId());

        var listERERate = new ArrayList<ERERateDTO>();
        for (var ereRate : exchangeRateByDate){
            ERERate ereRateDTO = new ERERate();
            ereRateDTO.setCompanyId(cid);
            ereRateDTO.setCreateBy(uid);
            ereRateDTO.setUpdateBy(uid);
            ereRateDTO.setStatus(Constants.ENTITY_ACTIVE);
            ereRateDTO.setExchangeRateEvaluateId(obj.getId());
            ereRateDTO.setExchangeRateId(ereRate.getId());
            ereRateDTO.setCurrencyId(ereRate.getFromCurrency());
            ereRateDTO.setExchangeRate(ereRate.getExchangeRate());

            ereRateDTO = ereRateRepo.save(ereRateDTO);
            listERERate.add(ereRateDTO.toDTO());
            result.setExRateDTOList(listERERate);
        }

        obj.setUpdateBy(uid);
        obj = repo.save(obj);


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

        var ListEREAccount = ereAccountRepo.getListEREAccount(cid, request.getAccountingDeclarationId());

        if (ListEREAccount.size() > 0){

            var updateItems = createItem(cid, uid, result, listERERate, ListEREAccount);

            if (updateItems != null) {
                createPosting(cid, uid, result , updateItems);
            }
        }else{
            throw new BusinessException(errorMessage("ERE_account-not-found"));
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

        if (!request.getStage().equals(EREHeader.getExRateEvaluateStage())) {
            if (request.getStage().equals(Constants.EX_RATE_EVALUATE_STAGE.reviewed.v())) {
                EREHeader.setExRateEvaluateStage(Constants.EX_RATE_EVALUATE_STAGE.reviewed.v());
            } else if (request.getStage().equals(Constants.EX_RATE_EVALUATE_STAGE.rejected.v())) {
                EREHeader.setExRateEvaluateStage(Constants.EX_RATE_EVALUATE_STAGE.rejected.v());
            } else if (request.getStage().equals(Constants.EX_RATE_EVALUATE_STAGE.approved.v())) {
                //update exchange rate evaluate header
                EREHeader.setUpdateBy(uid);
                EREHeader.setApprovedBy(uid);
                EREHeader.setApprovedDate(new Date());
                EREHeader.setExRateEvaluateStage(Constants.EX_RATE_EVALUATE_STAGE.approved.v());

                //Update exchange rate
                var listERERate = ereRateRepo.findByCompanyIdAndExchangeRateEvaluateIdAndStatus(cid,EREHeader.getId(),Constants.ENTITY_ACTIVE);

                var currencyIds = new HashSet<Long>();
                for (var currencyId : listERERate){
                    currencyIds.add(currencyId.getCurrencyId());
                }

                Long editFromId = null;
                for (var currencyId : currencyIds) {
                    var listAccountPosting = erePostingRepo.getAccountPosting(cid, EREHeader.getId(), currencyId);
                    //GLHeader
                    for (var accountPosting : listAccountPosting){
                        var createGlTransHeader = new CreateGlTransHeader();

                        createGlTransHeader.setCreateBy(uid);
                        createGlTransHeader.setUpdateBy(uid);
                        createGlTransHeader.setStatus(Constants.ENTITY_ACTIVE);
                        createGlTransHeader.setApprovedBy(uid);
                        createGlTransHeader.setApprovedDate(new Date());
                        createGlTransHeader.setTransactionStage(Constants.TRANSACTION_HEADER_STATUS.approved.v());
                        createGlTransHeader.setTransactionTypeId(EREHeader.getTransactionTypeId());
                        var exchangeRate = listERERate.stream().filter(x -> x.getCurrencyId().equals(currencyId)).findFirst().orElse(null);
                        createGlTransHeader.setExchangeRateId(exchangeRate.getId());
                        createGlTransHeader.setExchangeRate(exchangeRate.getExchangeRate());
                        createGlTransHeader.setDocumentTypeId(EREHeader.getDocumentTypeId());
                        createGlTransHeader.setReferenceDocument(EREHeader.getExRateEvaluateNumber());
                        createGlTransHeader.setDocDate(accountPosting.getDocDate());
                        createGlTransHeader.setPostingDate(accountPosting.getPostingDate());
                        createGlTransHeader.setInvoiceFormatId(EREHeader.getInvoiceFormatId());

                        if (accountPosting.getIsReverse() == 0) {
                            createGlTransHeader.setPeriodId(EREHeader.getPeriodId());
                            createGlTransHeader.setDescription(EREHeader.getDescription());
                        }else{
                            var futurePeriod = erpMdModuleService.getPeriodByDate(cid, uid, accountPosting.getPostingDate());
                            if (futurePeriod != null) {
                                createGlTransHeader.setEditFromId(editFromId);
                                createGlTransHeader.setPeriodId(futurePeriod.getId());
                                createGlTransHeader.setDescription(EREHeader.getDescription());
                            }else {
                                throw new BusinessException(errorMessage("future-period-not-found"));
                            }
                        }
                        createGlTransHeader.setSobId(EREHeader.getSobId());
                        createGlTransHeader.setSalePersonId(salePerson.getId());
                        createGlTransHeader.setPostingType(Constants.TRANSACTION_POSTING_TYPE.common.v());

                        createGlTransHeader.setFuncType(Constants.FUNC_TYPE.exchange_rate_evaluate.v());
                        createGlTransHeader.setFuncId(EREHeader.getId());
                        createGlTransHeader.setApprovedBy(uid);
                        createGlTransHeader.setApprovedDate(new Date());
                        createGlTransHeader.setModuleId(Constants.MODULE_ID.GL.v()); // module GL
                        createGlTransHeader.setCurrencyId(currencyId);
                        createGlTransHeader.setFiscalYearId(EREHeader.getFiscalYearId());

                        if (accountPosting.getIsReverse() == 0) {
                            editFromId = createGlTransHeader.getId();
                        }else {
                            editFromId = null;
                        }

                        List<GlTransDetailsDTO> items = new ArrayList<>();
                        //GLDetails
                        var transDetail = new GlTransDetailsDTO();
                        transDetail.setCreateBy(uid);
                        transDetail.setUpdateBy(uid);
                        transDetail.setStatus(Constants.ENTITY_ACTIVE);
                        transDetail.setRecordType(accountPosting.getRecordType());
                        transDetail.setLocalAmount(accountPosting.getLocalAmount().abs());
                        transDetail.setTransactionAmount(BigDecimal.ZERO);
                        transDetail.setAccountId(accountPosting.getAccountId());
                        transDetail.setTransactionAmount(accountPosting.getTransactionAmount());
                        transDetail.setDescription(accountPosting.getDescription());
                        transDetail.setReferenceItemId(accountPosting.getId());
                        items.add(transDetail);

                        var listOffSetAccount = erePostingRepo.getOffSetAccount(cid, EREHeader.getId(), accountPosting.getLink());

                        var offSetTransDetail = new GlTransDetailsDTO();
                        for (var offSetAccount : listOffSetAccount) {
                            if (accountPosting.getIsReverse() == offSetAccount.getIsReverse()){
                                offSetTransDetail.setCreateBy(uid);
                                offSetTransDetail.setUpdateBy(uid);
                                offSetTransDetail.setStatus(Constants.ENTITY_ACTIVE);
                                offSetTransDetail.setRecordType(offSetAccount.getRecordType());
                                offSetTransDetail.setLocalAmount(offSetAccount.getLocalAmount().abs());
                                offSetTransDetail.setTransactionAmount(BigDecimal.ZERO);
                                offSetTransDetail.setAccountId(offSetAccount.getAccountId());
                                offSetTransDetail.setTransactionAmount(offSetAccount.getTransactionAmount());
                                offSetTransDetail.setDescription(offSetAccount.getDescription());
                                offSetTransDetail.setReferenceItemId(offSetAccount.getId());
                                items.add(offSetTransDetail);
                            }
                        }
                        createGlTransHeader.setItems(items);
                        var resultGl = glTransHeaderService.createGeneralLedger(cid, uid, createGlTransHeader);
                    }
                }
            }
            var result = repo.save(EREHeader);
            return result.toDTO();
        }
        return EREHeader.toDTO();

    }

    public Boolean existsByCoaId (Long cid, String uid, Long sobId){
        return repo.existsByCoaId(cid, sobId, Constants.ENTITY_ACTIVE);
    }

    public Object ExportListERE(Long cid, String uid, String attachment, MultipartFile file, String type) throws Exception {
        attachment = attachment.replaceAll("[\\[\\]\\s]", "");
        String[] parts = attachment.split(",");

        List<Long> ids = Arrays.stream(parts)
                .map(Long::parseLong)
                .collect(Collectors.toList());

        if (ids == null || ids.isEmpty()) {
            throw new BusinessException("id-not-found");
        }

        var result = repo.findAllByIdsAndCompanyId(cid, ids);
        var listSob = repo.findAllSobByCid(cid);

        List<Map<String, Object>> modifiedResult = new ArrayList<>();

        for (Map<String, Object> objectMap : result) {
            Map<String, Object> modifiableMap = new HashMap<>(objectMap);

            Object sobId = modifiableMap.get("sobId");

            for (Map<String, Object> t : listSob) {
                Object id = t.get("id");

                if (id != null && sobId != null) {
                    if (Long.valueOf(id.toString()).equals(Long.valueOf(sobId.toString()))) {
                        modifiableMap.put("sobName", t.get("sob_code")+"-"+ t.get("sob_name"));
                        break;
                    }
                }
            }


            Integer carryForwardStage = (Integer) modifiableMap.get("exRateEvaluateStage");

            if (carryForwardStage != null) {
                if (carryForwardStage.equals(3)) {
                    modifiableMap.put("exRateEvaluateStageTex", "Duyệt");
                } else if (carryForwardStage.equals(2)) {
                    modifiableMap.put("exRateEvaluateStageTex", "Chờ phê duyệt");
                } else if (carryForwardStage.equals(1)) {
                    modifiableMap.put("exRateEvaluateStageTex", "Nháp");
                }
            }


            modifiedResult.add(modifiableMap);
        }

        for (int i = 0; i < result.size(); i++) {
            result.set(i, modifiedResult.get(i));
        }

        Map<String, Object> listDataFieldsTemplate = new HashMap<>();

        return listEREExport (cid, uid, file, listDataFieldsTemplate, result, type);
    }

    public ResponseEntity listEREExport(Long cid, String uid, MultipartFile file, Map<String, Object> listDataFieldsTemplate, Object result, String type) throws Exception {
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

        List<Map<String, Object>> listResult = (List<Map<String, Object>>) result;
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

        listHeader.add(new ExcelHeader("exRateEvaluateStageTex", ConstantsAccounting.getLocalisedText("ex-rate-evaluate-stage-tex"), styleAlignLeft));
        listHeader.add(new ExcelHeader("exRateEvaluateNumber", ConstantsAccounting.getLocalisedText("ex-rate-evaluate-number"), styleAlignLeft));
        listHeader.add(new ExcelHeader("description", ConstantsAccounting.getLocalisedText("description"), styleAlignLeft));
        listHeader.add(new ExcelHeader("sobName", ConstantsAccounting.getLocalisedText("sob-name"), styleAlignLeft));
        listHeader.add(new ExcelHeader("postingDate", ConstantsAccounting.getLocalisedText("posting-date"), styleAlignLeft));
        listHeader.add(new ExcelHeader("docDate", ConstantsAccounting.getLocalisedText("doc-date"), styleAlignLeft));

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

}

@Data
class SumFromAccountAndCurrency {
    public String key;
    public BigDecimal diffExRate = BigDecimal.ZERO;
    public BigDecimal transactionAmount = BigDecimal.ZERO;

    public SumFromAccountAndCurrency() {}
}