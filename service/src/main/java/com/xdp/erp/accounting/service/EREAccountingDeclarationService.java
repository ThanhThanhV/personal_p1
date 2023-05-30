package com.xdp.erp.accounting.service;
import com.xdp.erp.accounting.dto.EREAccountDTO;
import com.xdp.erp.accounting.dto.EREAccountingDeclarationDTO;
import com.xdp.erp.accounting.model.EREAccount;
import com.xdp.erp.accounting.model.EREAccountingDeclaration;
import com.xdp.erp.accounting.repo.EREAccountRepo;
import com.xdp.erp.accounting.repo.EREAccountingDeclarationRepo;
import com.xdp.erp.accounting.request.CreateEREAccountingDeclarationDTO;
import com.xdp.erp.md.share.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.lang.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

import static com.xdp.erp.md.share.utils.ErrorUtil.errorMessage;

@Service
@Transactional
@Log4j2
public class EREAccountingDeclarationService {

    private final EREAccountingDeclarationRepo repo;

    private final EREAccountRepo ereAccountRepo;

    public EREAccountingDeclarationService(EREAccountingDeclarationRepo repo, EREAccountRepo ereAccountRepo) {
        this.repo = repo;
        this.ereAccountRepo = ereAccountRepo;
    }

    public CreateEREAccountingDeclarationDTO create(Long cid, String uid, CreateEREAccountingDeclarationDTO request) {

        var EREAccountingDeclarationDTO = EREAccountingDeclaration.toDTOFromCreateAccountingDeclaration(request);

        EREAccountingDeclaration obj = EREAccountingDeclaration.of(cid, uid, EREAccountingDeclarationDTO);

        Boolean existed = repo.findByCompanyIdAndAccDeclarationCodeAndStatus(cid, request.getAccDeclarationCode(), Constants.ENTITY_ACTIVE).isPresent();

        if (existed) {
            throw new BusinessException(errorMessage("duplicate-data-with-this-code"));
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

//    public List<Map<String, Object>> getList(Long cid) {
//        return repo.listAll(cid);
//    }

    public Page<List<Map<String, Object>>> search(Long cid, String search, Pageable pageable) {

        var result = repo.search(cid, pageable);

        return result;
    }

}
