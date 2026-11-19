package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.new_feature.dto.ErpContractDTO;
import com.xdp.erp.accounting.new_feature.model.ErpContract;
import com.xdp.erp.accounting.new_feature.repo.ErpContractRepo;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.md.sdk.dto.erp.ErpContractRequestDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ErpContractService {

    private final ErpContractRepo erpContractRepo;

    @Transactional
    public ErpContractDTO create(RequestContext requestContext, ErpContractDTO request) {
        valid(requestContext, request);
        checkExists(requestContext, request);
        ErpContract entity = ErpContract.of(requestContext, request);
        entity = erpContractRepo.save(entity);
        return entity.toDTO();
    }

    @Transactional
    public ErpContractDTO update(RequestContext requestContext, Long id, ErpContractDTO request) {
        ErpContract entity = erpContractRepo.findByCompanyIdAndId(requestContext.getCompanyId(), id);
        checkUpdate(requestContext, request);
        entity.updateFrom(requestContext, request);
        entity = erpContractRepo.save(entity);
        return entity.toDTO();
    }

    @Transactional(readOnly = true)
    public Page<ErpContract> search(RequestContext context, ErpContractRequestDTO search, Pageable pageable) {
        String keyword = (search.getKeyword() != null && !search.getKeyword().isEmpty())
                ? search.getKeyword()
                : "#";
        Integer status = search.getStatus() != null ? search.getStatus() : -1;
        return erpContractRepo.getAllByCompanyId(context.getCompanyId(), keyword, status, pageable);
    }

    public List<ErpContractDTO> findByCompanyId(RequestContext requestContext, Integer status) {
        List<ErpContract> erpContracts = erpContractRepo.findByCompanyId(requestContext.getCompanyId(), status);
        return !erpContracts.isEmpty() ? toDTOList(erpContracts) : new ArrayList<ErpContractDTO>();
    }

    public List<ErpContractDTO> findPreviousContracts(RequestContext requestContext) {
        List<ErpContract> erpContracts = erpContractRepo.findPreviousContracts(requestContext.getCompanyId());
        return !erpContracts.isEmpty() ? toDTOList(erpContracts) : new ArrayList<>();
    }

    public ErpContractDTO findByCompanyAndId(RequestContext requestContext, Long id) {
        ErpContract entity = erpContractRepo.findByCompanyIdAndId(requestContext.getCompanyId(), id);
        return entity != null ? entity.toDTO() : new ErpContractDTO();
    }

    public void delete(RequestContext context, Long id) {
        erpContractRepo.deleteByIdAndCompanyId(id, context.getCompanyId());
    }

    private void valid(RequestContext context, ErpContractDTO dto){
        if (StringUtils.isBlank(dto.getName())) {
            throw new BusinessException(Constants.ValidationCode.contract_name_invalid);
        }
    }

    private void checkExists(RequestContext context, ErpContractDTO dto) {
        List<ErpContract> existing = erpContractRepo.findByCompanyIdAndName(context.getCompanyId(), dto.getName());
        if (!existing.isEmpty()) {
            throw new BusinessException(Constants.ValidationCode.duplicate_data_with_this_code);
        }
    }

    private List<ErpContractDTO> toDTOList(List<ErpContract> entities) {
        return entities.stream()
                .map(ErpContract::toDTO)
                .toList();
    }

    private void checkUpdate(RequestContext context, ErpContractDTO dto) {
        ErpContract existing = erpContractRepo.findByCompanyIdAndId(context.getCompanyId(), dto.getId());
        if (existing == null) {
            throw new EntityNotFoundException(ErpContract.class, dto.getId());
        }

        List<ErpContract> newCode = erpContractRepo.findByCompanyIdAndName(context.getCompanyId(), dto.getName());
        if (!newCode.isEmpty() && !dto.getName().equals(existing.getName())) {
            throw new BusinessException(Constants.ValidationCode.duplicate_data_with_this_code);
        }
    }
}
