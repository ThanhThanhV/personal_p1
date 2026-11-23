package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.new_feature.dto.CollateralAssetContractDTO;
import com.xdp.erp.accounting.new_feature.dto.ErpContractDTO;
import com.xdp.erp.accounting.new_feature.model.CollateralAssetContract;
import com.xdp.erp.accounting.new_feature.model.ErpContract;
import com.xdp.erp.accounting.new_feature.repo.CollateralAssetContractRepo;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ErpContractService {

    private final ErpContractRepo erpContractRepo;
    private final CollateralAssetContractRepo collateralAssetContractRepo;

    @Transactional
    public ErpContractDTO create(RequestContext requestContext, ErpContractDTO request) {
        valid(requestContext, request);
        checkExists(requestContext, request);

        ErpContract entity = ErpContract.of(requestContext, request);
        entity = erpContractRepo.save(entity);

        List<CollateralAssetContractDTO> collateralAssetContractDTOS =
                saveCollateralAssetContracts(requestContext, request, entity);

        ErpContractDTO result = entity.toDTO();
        result.setCollateralAssetContracts(collateralAssetContractDTOS);

        return result;
    }

    @Transactional
    public ErpContractDTO update(
            RequestContext requestContext,
            Long id,
            ErpContractDTO request
    ) {
        ErpContract entity = erpContractRepo.findByCompanyIdAndId(requestContext.getCompanyId(), id);

        if (entity == null) {
            throw new EntityNotFoundException(ErpContract.class, id);
        }

        valid(requestContext, request);
        checkUpdate(requestContext, entity, request);

        entity.updateFrom(requestContext, request);
        entity = erpContractRepo.save(entity);

        ErpContractDTO result = entity.toDTO();

        if (request.getCollateralAssetContracts() != null) {
            collateralAssetContractRepo.deleteByCompanyIdAndContractId(requestContext.getCompanyId(), entity.getId());

            result.setCollateralAssetContracts(saveCollateralAssetContracts(requestContext, request, entity));
        } else {
            List<CollateralAssetContract> collateralAssetContracts =
                    collateralAssetContractRepo.findByCompanyIdAndContractId(requestContext.getCompanyId(), entity.getId());

            result.setCollateralAssetContracts(CollateralAssetContract.toDTOList(collateralAssetContracts));
        }

        return result;
    }

    @Transactional(readOnly = true)
    public Page<ErpContractDTO> search(
            RequestContext context,
            ErpContractRequestDTO search,
            Pageable pageable
    ) {
        String keyword = search != null
                && StringUtils.isNotBlank(search.getKeyword())
                ? search.getKeyword().trim()
                : "#";

        Integer status = search != null && search.getStatus() != null
                ? search.getStatus()
                : -1;

        Page<ErpContract> page = erpContractRepo.getAllByCompanyId(
                context.getCompanyId(),
                keyword,
                status,
                pageable
        );

        List<ErpContractDTO> content = toDTOListWithCollateral(
                context,
                page.getContent()
        );

        return new PageImpl<>(content, page.getPageable(), page.getTotalElements());
    }

    @Transactional(readOnly = true)
    public List<ErpContractDTO> findByCompanyId(
            RequestContext requestContext,
            Integer status
    ) {
        List<ErpContract> erpContracts = erpContractRepo.findByCompanyId(requestContext.getCompanyId(), status);

        return toDTOListWithCollateral(requestContext, erpContracts);
    }

    @Transactional(readOnly = true)
    public List<ErpContractDTO> findPreviousContracts(RequestContext requestContext) {
        List<ErpContract> erpContracts = erpContractRepo.findPreviousContracts(requestContext.getCompanyId());

        return toDTOListWithCollateral(requestContext, erpContracts);
    }

    @Transactional(readOnly = true)
    public ErpContractDTO findByCompanyAndId(
            RequestContext requestContext,
            Long id
    ) {
        ErpContract entity = erpContractRepo.findByCompanyIdAndId(requestContext.getCompanyId(), id);

        if (entity == null) {
            return new ErpContractDTO();
        }

        ErpContractDTO result = entity.toDTO();

        List<CollateralAssetContract> collateralAssetContracts =
                collateralAssetContractRepo.findByCompanyIdAndContractId(requestContext.getCompanyId(), entity.getId());

        result.setCollateralAssetContracts(CollateralAssetContract.toDTOList(collateralAssetContracts));

        return result;
    }

    @Transactional
    public void delete(RequestContext context, Long id) {
        ErpContract entity = erpContractRepo.findByCompanyIdAndId(
                context.getCompanyId(), id
        );

        if (entity == null) {
            return;
        }

        collateralAssetContractRepo.deleteByCompanyIdAndContractId(context.getCompanyId(), entity.getId());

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

    private void checkUpdate(
            RequestContext context,
            ErpContract existing,
            ErpContractDTO dto
    ) {
        List<ErpContract> newCode = erpContractRepo.findByCompanyIdAndName(
                context.getCompanyId(), dto.getName()
        );

        if (!newCode.isEmpty() && !dto.getName().equals(existing.getName())) {
            throw new BusinessException(
                    Constants.ValidationCode.duplicate_data_with_this_code
            );
        }
    }

    private List<CollateralAssetContractDTO> saveCollateralAssetContracts(
            RequestContext context,
            ErpContractDTO request,
            ErpContract entity
    ) {
        if (CollectionUtils.isEmpty(request.getCollateralAssetContracts())) {
            return Collections.emptyList();
        }

        List<CollateralAssetContract> savedList = new ArrayList<>();

        for (CollateralAssetContractDTO dto : request.getCollateralAssetContracts()) {
            CollateralAssetContract saved = CollateralAssetContract.of(context, dto);
            saved.setContractId(entity.getId());
            saved.setContractCode(entity.getName());
            savedList.add(saved);
        }

        savedList = collateralAssetContractRepo.saveAll(savedList);

        return CollateralAssetContract.toDTOList(savedList);
    }

    private List<ErpContractDTO> toDTOListWithCollateral(
            RequestContext context,
            List<ErpContract> entities
    ) {
        if (CollectionUtils.isEmpty(entities)) {
            return new ArrayList<>();
        }

        List<ErpContractDTO> result = toDTOList(entities);

        List<Long> contractIds = entities.stream()
                .map(ErpContract::getId)
                .toList();

        List<CollateralAssetContract> collateralAssetContracts =
                collateralAssetContractRepo.findByCompanyIdAndContractIdIn(
                        context.getCompanyId(),
                        contractIds
                );

        Map<Long, List<CollateralAssetContractDTO>> collateralMap = collateralAssetContracts.stream()
                        .collect(Collectors.groupingBy(
                                CollateralAssetContract::getContractId,
                                Collectors.mapping(CollateralAssetContract::toDTO, Collectors.toList())));

        result.forEach(dto -> dto.setCollateralAssetContracts(
                collateralMap.getOrDefault(dto.getId(), Collections.emptyList())
        ));

        return result;
    }
}
