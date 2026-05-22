package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.LoanItemDetailsDTO;
import com.xdp.erp.accounting.dto.LoanItemHeaderDTO;
import com.xdp.erp.accounting.dto.filter.LoanItemHeaderFilter;
import com.xdp.erp.accounting.model.LoanItemDetails;
import com.xdp.erp.accounting.model.LoanItemHeader;
import com.xdp.erp.accounting.repo.LoanItemDetailsRepo;
import com.xdp.erp.accounting.repo.LoanItemHeaderRepo;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class LoanItemService {

    private final LoanItemHeaderRepo loanItemHeaderRepo;
    private final LoanItemDetailsRepo loanItemDetailsRepo;

    @Transactional
    public LoanItemHeaderDTO create(Long cid, String uid, LoanItemHeaderDTO headerDTO) {
        validateCreateRequest(headerDTO);
        LoanItemHeader header = createHeader(cid, uid, headerDTO);
        createDetails(cid, uid, header.getId(), headerDTO.getLoanItemDetails());
        return LoanItemHeader.toDTO(header);
    }

    public Page<Map<String, Object>> search(LoanItemHeaderFilter filter, Pageable pageable){
        filter.normalize();
        return loanItemHeaderRepo.search(filter, pageable);
    }

    public LoanItemHeaderDTO getDetail(Long id) {
        LoanItemHeader header = getHeader(id);
        List<LoanItemDetails> details = getDetails(id);
        LoanItemHeaderDTO dto = LoanItemHeader.toDTO(header);
        dto.setLoanItemDetails(LoanItemDetails.toDTOList(details));
        return dto;
    }

    private void validateCreateRequest(LoanItemHeaderDTO headerDTO) {

        if (headerDTO == null) {
            throw new BusinessException("LoanItemHeader is required");
        }

        if (headerDTO.getLoanItemDetails() == null || headerDTO.getLoanItemDetails().isEmpty()) {
            throw new BusinessException("LoanItemDetails is required");
        }
    }

    private LoanItemHeader createHeader(Long cid, String uid, LoanItemHeaderDTO headerDTO) {
        LoanItemHeader header = LoanItemHeader.of(cid, uid, headerDTO);
        return loanItemHeaderRepo.save(header);
    }

    private void createDetails(Long cid, String uid, Long headerId, List<LoanItemDetailsDTO> detailDTOs) {
        List<LoanItemDetails> details = detailDTOs.stream()
                .map(detailDTO -> {
                    LoanItemDetails detail = LoanItemDetails.of(cid, uid, detailDTO);
                    detail.setLoanItemHeaderId(headerId);
                    return detail;
                }).toList();
        loanItemDetailsRepo.saveAll(details);
    }

    private LoanItemHeader getHeader(Long id) {
        return loanItemHeaderRepo.findById(id)
                .orElseThrow(() ->
                        new BusinessException("LoanItemHeader not found")
                );
    }

    private List<LoanItemDetails> getDetails(Long loanItemHeaderId) {
        List<LoanItemDetails> details = loanItemDetailsRepo
                .findByLoanItemHeaderIdAndStatus(loanItemHeaderId, Constants.ENTITY_ACTIVE);
        if (details == null || details.isEmpty()) {
            throw new BusinessException("LoanProfileDetails not found");
        }
        return details;
    }

}
