package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.dto.LoanProfileDetailsDTO;
import com.xdp.erp.accounting.dto.LoanProfileHeaderDTO;
import com.xdp.erp.accounting.dto.filter.LoanProfileHeaderFilter;
import com.xdp.erp.accounting.model.LoanProfileDetails;
import com.xdp.erp.accounting.model.LoanProfileHeader;
import com.xdp.erp.accounting.repo.LoanProfileDetailsRepo;
import com.xdp.erp.accounting.repo.LoanProfileHeaderRepo;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class LoanProfileHeaderService {

    private final LoanProfileHeaderRepo loanProfileHeaderRepo;
    private final LoanProfileDetailsRepo loanProfileDetailsRepo;

    @Transactional
    public LoanProfileHeaderDTO create(Long cid, String uid, LoanProfileHeaderDTO headerDTO) {
        validateCreateRequest(headerDTO);
        LoanProfileHeader header = createHeader(cid, uid, headerDTO);
        createDetails(cid, uid, header.getId(), headerDTO.getLoanProfileDetails());
        return LoanProfileHeader.toDTO(header);
    }

    @Transactional
    public LoanProfileHeaderDTO update(Long cid, String uid, LoanProfileHeaderDTO headerDTO) {
        validateUpdateRequest(headerDTO);
        LoanProfileHeader header = getHeader(headerDTO.getId());
        updateHeader(cid, uid, header, headerDTO);
        processDetails(cid, uid, header, headerDTO);
        return LoanProfileHeader.toDTO(header);
    }

    public Page<Map<String, Object>> search(LoanProfileHeaderFilter filter, Pageable pageable){
        filter.normalize();
        return loanProfileHeaderRepo.search(filter, pageable);
    }

    public LoanProfileHeaderDTO getDetail(Long id) {
        LoanProfileHeader header = getHeader(id);
        List<LoanProfileDetails> details = getDetails(id);
        LoanProfileHeaderDTO dto = LoanProfileHeader.toDTO(header);
        dto.setLoanProfileDetails(LoanProfileDetails.toDTOList(details));
        return dto;
    }

    @Transactional
    public LoanProfileHeaderDTO delete(Long cid, String uid, Long id) {
        log.info("delete loan profile header cid={}, uid={}", cid, uid);
        // delete header
        LoanProfileHeader header = getHeader(id);
        softDelete(uid, header);
        LoanProfileHeader savedHeader = loanProfileHeaderRepo.save(header);
        // delete details
        List<LoanProfileDetails> detailsListDelete = getDetails(id);
        detailsListDelete.forEach(details -> softDelete(uid, details));
        loanProfileDetailsRepo.saveAll(detailsListDelete);

        return LoanProfileHeader.toDTO(savedHeader);
    }

    private void validateUpdateRequest(LoanProfileHeaderDTO headerDTO) {

        if (headerDTO == null) {
            throw new BusinessException("LoanProfileHeader is required");
        }

        if (headerDTO.getId() == null) {
            throw new BusinessException("LoanProfileHeader id is required");
        }

        if (headerDTO.getLoanProfileDetails() == null || headerDTO.getLoanProfileDetails().isEmpty()) {
            throw new BusinessException("LoanProfileDetails is required");
        }
    }

    private void validateCreateRequest(LoanProfileHeaderDTO headerDTO) {

        if (headerDTO == null) {
            throw new BusinessException("LoanProfileHeader is required");
        }

        if (headerDTO.getLoanProfileDetails() == null || headerDTO.getLoanProfileDetails().isEmpty()) {
                throw new BusinessException("LoanProfileDetails is required");
        }
    }

    private LoanProfileHeader getHeader(Long id) {
        return loanProfileHeaderRepo.findById(id)
                .orElseThrow(() ->
                        new BusinessException("LoanProfileHeader not found")
                );
    }

    private List<LoanProfileDetails> getDetails(Long loanProfileHeaderId) {
        List<LoanProfileDetails> details = loanProfileDetailsRepo
                .findByLoanProfileHeaderIdAndStatus(loanProfileHeaderId, Constants.ENTITY_ACTIVE);
        if (details == null || details.isEmpty()) {
            throw new BusinessException("LoanProfileDetails not found");
        }
        return details;
    }

    private void updateHeader(Long cid, String uid, LoanProfileHeader header, LoanProfileHeaderDTO headerDTO) {
        header.updateFromDTO(cid, uid, headerDTO);
        loanProfileHeaderRepo.save(header);
    }

    private void processDetails(Long cid, String uid, LoanProfileHeader header, LoanProfileHeaderDTO headerDTO) {
        List<LoanProfileDetailsDTO> detailsDTOS = headerDTO.getLoanProfileDetails();
        // Update details
        List<LoanProfileDetails> oldDetails = getDetails(header.getId());

        Map<Long, LoanProfileDetails> oldDetailsMap = oldDetails.stream().collect(Collectors.toMap(
                LoanProfileDetails::getId,
                Function.identity(),
                (existing, duplicate) -> {
                    throw new BusinessException("Duplicate detail id: " + existing.getId());
                }));

        Set<Long> requestExistingDetailIds = new HashSet<>();
        List<LoanProfileDetails> detailsListSave = new ArrayList<>();

        for (LoanProfileDetailsDTO detailsDTO : detailsDTOS) {
            if (detailsDTO.getId() != null && oldDetailsMap.containsKey(detailsDTO.getId())) {
                // update
                LoanProfileDetails details = oldDetailsMap.get(detailsDTO.getId());
                details.updateFromDTO(cid, uid, detailsDTO);
                detailsListSave.add(details);
                requestExistingDetailIds.add(details.getId());
            }else {
                // create new
                LoanProfileDetails details = LoanProfileDetails.of(cid, uid, detailsDTO);
                details.setLoanProfileHeaderId(header.getId());
                detailsListSave.add(details);
            }
        }

        // Delete old
        List<LoanProfileDetails> deleted = oldDetails.stream()
                .filter(detail -> !requestExistingDetailIds.contains(detail.getId())).toList();

        if (!deleted.isEmpty()){
            for (LoanProfileDetails details : deleted) {
                softDelete(uid, details);
            }
            detailsListSave.addAll(deleted);
        }

        loanProfileDetailsRepo.saveAll(detailsListSave);
    }

    private void softDelete(String uid, XDPBasePersistModel<?> entity) {
        entity.setStatus(Constants.ENTITY_INACTIVE);
        entity.setUpdateBy(uid);
        entity.setModifiedDate(Instant.now());
    }

    private LoanProfileHeader createHeader(Long cid, String uid, LoanProfileHeaderDTO headerDTO) {
        LoanProfileHeader header = LoanProfileHeader.of(cid, uid, headerDTO);
        return loanProfileHeaderRepo.save(header);
    }

    private void createDetails(Long cid, String uid, Long headerId, List<LoanProfileDetailsDTO> detailDTOs) {
        List<LoanProfileDetails> details = detailDTOs.stream()
                .map(detailDTO -> {
                            LoanProfileDetails detail = LoanProfileDetails.of(cid, uid, detailDTO);
                            detail.setLoanProfileHeaderId(headerId);
                            return detail;
                        }).toList();
        loanProfileDetailsRepo.saveAll(details);
    }

}
