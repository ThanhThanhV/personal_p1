package com.xdp.erp.accounting.service;
import com.xdp.erp.accounting.dto.EREAccountDTO;
import com.xdp.erp.accounting.model.*;
import com.xdp.erp.accounting.repo.EREAccountRepo;
import com.xdp.erp.accounting.repo.EREAccountingDeclarationRepo;
import com.xdp.erp.accounting.request.CreateEREAccountingDeclarationDTO;
import com.xdp.erp.md.share.dto.AccountDTO;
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

import java.util.*;
import java.util.stream.Collectors;

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@Transactional
@Log4j2
public class EREAccountingDeclarationService {

    private final EREAccountingDeclarationRepo repo;

    private final EREAccountRepo ereAccountRepo;

    private final ErpMdModuleService erpMdModuleService;

    public EREAccountingDeclarationService(EREAccountingDeclarationRepo repo, EREAccountRepo ereAccountRepo, ErpMdModuleService erpMdModuleService) {
        this.repo = repo;
        this.ereAccountRepo = ereAccountRepo;
        this.erpMdModuleService = erpMdModuleService;
    }

    public CreateEREAccountingDeclarationDTO create(Long cid, String uid, CreateEREAccountingDeclarationDTO request) {

        var EREAccountingDeclarationDTO = EREAccountingDeclaration.toDTOFromCreateAccountingDeclaration(request);

        EREAccountingDeclaration obj = EREAccountingDeclaration.of(cid, uid, EREAccountingDeclarationDTO);

        Boolean existed = repo.findByCompanyIdAndAccDeclarationCodeIgnoreCaseAndStatus(cid, request.getAccDeclarationCode(), Constants.ENTITY_ACTIVE).isPresent();

        if (existed) {
            throw new BusinessException(errorMessage("duplicate-data-with-this-code"));
        }

        //validate account
        var listRequestAccount = new ArrayList<Long>();
        for (var account : request.getEREAccountDTOList()) {
            listRequestAccount.add(account.getAccountId());
        }
        var validEREAccount = ereAccountRepo.validCreateEREAccount(cid , listRequestAccount);
        if (validEREAccount.size() > 0) {
            throw new BusinessException(errorMessage("ere-account-is-existed"));
        }

        obj.setCompanyId(cid);
        obj.setCreateBy(uid);
        obj.setUpdateBy(uid);
        obj.setStatus((EREAccountingDeclarationDTO.getStatus() == null ? Constants.ENTITY_ACTIVE : EREAccountingDeclarationDTO.getStatus()));
        obj = repo.save(obj);

        var result = CreateEREAccountingDeclarationDTO.ofFromEREAccountingDeclarationDTO(obj.toDTO());

        var listEREAccount = new ArrayList<EREAccountDTO>();

        for (var ereAccountDTO : request.getEREAccountDTOList()) {

            EREAccount ereAccount = EREAccount.of(cid, uid, ereAccountDTO);
            ereAccount.setCompanyId(cid);
            ereAccount.setCreateBy(uid);
            ereAccount.setUpdateBy(uid);
            ereAccount.setStatus(ereAccountDTO.getStatus() == null ? Constants.ENTITY_ACTIVE : ereAccountDTO.getStatus());
            ereAccount.setAccountingDeclarationId(obj.getId());

            ereAccount = ereAccountRepo.save(ereAccount);

            listEREAccount.add(ereAccount.toDTO());
            result.setEREAccountDTOList(listEREAccount);

        }
        return result;
    }

    public CreateEREAccountingDeclarationDTO update(Long cid, String uid, Long id, CreateEREAccountingDeclarationDTO request) {

        Optional<EREAccountingDeclaration> optional = repo.findByCompanyIdAndAccDeclarationCodeIgnoreCaseAndStatus(cid, request.getAccDeclarationCode(), Constants.ENTITY_ACTIVE);
        if (optional.isPresent() && !Objects.equals(id, optional.get().getId())) {
            throw new BusinessException(errorMessage("duplicate-data-with-this-code"));
        }



        EREAccountingDeclaration obj = repo.findByCompanyIdAndId(cid, id).orElseThrow(() -> new EntityNotFoundException(EREAccountingDeclaration.class, id));
        MapperUtils.copyWithoutAudit(request, obj);

        if (request.getStatus().equals(Constants.ENTITY_INACTIVE)) {
            var validUsingExRateEvaluate = repo.validUsingExRateEvaluate(cid, id);
            if (validUsingExRateEvaluate.size() > 0) {
                throw new BusinessException(errorMessage("ere-accounting-declaration-is-using"));
            }
        }

        //validate account
        var listUpdateAccount = new ArrayList<Long>();
        for (var account : request.getEREAccountDTOList()) {
            listUpdateAccount.add(account.getAccountId());
        }
        var validEREAccount = ereAccountRepo.validUpdateEREAccount(cid,id,listUpdateAccount);
        if (validEREAccount.size() > 0) {
            throw new BusinessException(errorMessage("ere-account-is-existed"));
        }

        var result = CreateEREAccountingDeclarationDTO.ofFromEREAccountingDeclarationDTO(obj.toDTO());

        var listRequestAccount = new ArrayList<Long>();

        for (var account : request.getEREAccountDTOList()) {
            listRequestAccount.add(account.getAccountId());
        }
        var listInactiveAccount = ereAccountRepo.getEREAccountToInactive(cid, id ,listRequestAccount);

        for (var account : listInactiveAccount) {
            account.setUpdateBy(uid);
            account.setStatus(Constants.ENTITY_INACTIVE);
            ereAccountRepo.save(account);
        }

        var listAccountResult = new ArrayList<EREAccountDTO>();
        for (var account : listRequestAccount) {
            var existAccount = ereAccountRepo.findByCompanyIdAndAccountingDeclarationIdAndAccountIdAndStatus(cid, id, account, Constants.ENTITY_ACTIVE).orElse(new EREAccount());
            if (existAccount.isNew()) {
                existAccount.setCompanyId(cid);
                existAccount.setCreateBy(uid);
                existAccount.setUpdateBy(uid);
                existAccount.setStatus(Constants.ENTITY_ACTIVE);
                existAccount.setAccountId(account);
                existAccount.setAccountingDeclarationId(id);
                ereAccountRepo.save(existAccount);
                listAccountResult.add(existAccount.toDTO());
            }
        }

        obj.setStatus(request.getStatus() == null ? Constants.ENTITY_ACTIVE : request.getStatus());
        obj.setUpdateBy(uid);
        obj = repo.save(obj);

        result.setEREAccountDTOList(listAccountResult);

        return result;
    }


    public List<CreateEREAccountingDeclarationDTO> getList(Long cid) {

        var result = new ArrayList<CreateEREAccountingDeclarationDTO>();

        var EREAccountingDeclaration = repo.listAll(cid);

        for (var obj : EREAccountingDeclaration) {

            var item = CreateEREAccountingDeclarationDTO.ofFromEREAccountingDeclarationDTO(obj.toDTO());

            var ereAccounts = ereAccountRepo.findByCompanyIdAndAccountingDeclarationIdAndStatus(cid, obj.getId(), Constants.ENTITY_ACTIVE);

            var listAccount = ereAccounts.stream().map(EREAccount::toAccountDTO).collect(Collectors.toList());

            item.setEREAccountDTOList(listAccount);

            result.add(item);
        }

        return result;
    }

    public Page<Map<String, Object>> search(Long cid, String uid, String search, Pageable pageable) {
        List<AccountDTO> accounts= new ArrayList<>();
        List<EREAccount> accountsId = new ArrayList<>();
        var result = repo.search(cid, search, pageable);
        List<Map<String, Object>> modifiedResult = new ArrayList<>();
        for( Map<String, Object> item : result) {
            Long id = Long.parseLong(item.get("id").toString());
            accountsId = ereAccountRepo.getListEREAccount(cid, id);
            Set<Long> resultAccountsId = accountsId.stream()
                    .map(EREAccount::getAccountId)
                    .collect(Collectors.toSet());
            accounts = erpMdModuleService.listAccountByIds(cid, uid, resultAccountsId);
            String accountsCode = accounts.stream()
                    .map(AccountDTO::getAccountCode)
                    .collect(Collectors.joining(","));
            Map<String, Object> copyItem = new HashMap<>(item);
            copyItem.put("accountsCode", accountsCode);
            modifiedResult.add(copyItem);
        }
        return new PageImpl<>(modifiedResult, result.getPageable(), modifiedResult.size());
    }

    public CreateEREAccountingDeclarationDTO getById(Long cid, Long id) {

        EREAccountingDeclaration obj = repo.findByCompanyIdAndId(cid, id).orElse(new EREAccountingDeclaration());

        if (obj.isNew()) {
            throw new EntityNotFoundException(EREAccountingDeclaration.class, id);
        }

        var listAccount = new ArrayList<EREAccountDTO>();

        var ereAccountsList = ereAccountRepo.findByCompanyIdAndAccountingDeclarationIdAndStatus(cid, id, Constants.ENTITY_ACTIVE);

        for (var account : ereAccountsList) {
            listAccount.add(account.toDTO());
        }

        var result = CreateEREAccountingDeclarationDTO.ofFromEREAccountingDeclarationDTO(obj.toDTO());
        result.setEREAccountDTOList(listAccount);

        return result;
    }

    public Boolean existsByCoaId (Long cid, String uid, Long coaId){
        return repo.existsByCoaId(cid, coaId, Constants.ENTITY_ACTIVE);
    }

}
