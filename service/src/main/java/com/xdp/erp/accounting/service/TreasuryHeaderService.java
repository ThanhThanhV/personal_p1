package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.dto.TreasuryDetailsDTO;
import com.xdp.erp.accounting.dto.TreasuryHeaderDTO;
import com.xdp.erp.accounting.model.TreasuryDetails;
import com.xdp.erp.accounting.model.TreasuryHeader;
import com.xdp.erp.accounting.repo.TreasuryDetailsRepo;
import com.xdp.erp.accounting.repo.TreasuryHeaderRepo;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
public class TreasuryHeaderService {

    private final TreasuryHeaderRepo treasuryHeaderRepo;
    private final TreasuryDetailsRepo treasuryDetailsRepo;

    @Transactional
    public TreasuryHeaderDTO create(Long cid, String uid, TreasuryHeaderDTO headerDTO) {
        TreasuryHeader header = TreasuryHeader.of(cid, uid, headerDTO);
        header = treasuryHeaderRepo.save(header);
        List<TreasuryDetailsDTO> detailsDTOs = headerDTO.getTreasuryDetails();
        if (detailsDTOs == null || detailsDTOs.isEmpty()) {
            return TreasuryHeader.toDTO(header);
        }
        List<TreasuryDetails> detailsListSave = new ArrayList<>();
        detailsDTOs. forEach(detailsDTO -> {
            TreasuryDetails treasuryDetails = TreasuryDetails.of(cid, uid, detailsDTO);
            treasuryDetails.setTransactionAmount(detailsDTO.getTransactionAmount());
            detailsListSave.add(treasuryDetails);
        });
        treasuryDetailsRepo.saveAll(detailsListSave);
        return TreasuryHeader.toDTO(header);
    }

    @Transactional
    public TreasuryHeaderDTO update(Long cid, String uid, TreasuryHeaderDTO headerDTO) {
        Optional<TreasuryHeader> optHeader = treasuryHeaderRepo.findById(headerDTO.getId());
        if (optHeader.isEmpty()) {
            throw new RuntimeException("TreasuryHeader not found");
        }
        List<TreasuryDetailsDTO> detailsDTOs = headerDTO.getTreasuryDetails();
        if (detailsDTOs == null) {
            throw new RuntimeException("TreasuryDetails is required");
        }
        TreasuryHeader header = TreasuryHeader.updateForm(cid, uid, headerDTO);
        treasuryHeaderRepo.save(header);

        // Lấy danh sách details cũ
        List<TreasuryDetails> oldDetails = treasuryDetailsRepo.findAllByTreasuryHeaderId(header.getId());
        // Map id -> TreasuryDetails
        Map<Long, TreasuryDetails> oldDetailsMap = new java.util.HashMap<>();
        for (TreasuryDetails d : oldDetails) {
            oldDetailsMap.put(d.getId(), d);
        }
        Set<Long> newDetailIds = new java.util.HashSet<>();
        List<TreasuryDetails> detailsListSave = new ArrayList<>();
        for (TreasuryDetailsDTO detailsDTO : detailsDTOs) {
            if (detailsDTO.getId() != null && oldDetailsMap.containsKey(detailsDTO.getId())) {
                // Update bản ghi cũ
                TreasuryDetails details = oldDetailsMap.get(detailsDTO.getId());
                details.setAccountId(detailsDTO.getAccountId());
                details.setDescription(detailsDTO.getDescription());
                details.setRecordType(detailsDTO.getRecordType());
                details.setTransactionAmount(detailsDTO.getTransactionAmount());
                details.setLocalAmount(detailsDTO.getLocalAmount());
                details.setIsAuto(detailsDTO.getIsAuto());
                details.setIndexItem(detailsDTO.getIndexItem());
                details.setUpdateBy(uid);
                details.setModifiedDate(new java.util.Date());
                detailsListSave.add(details);
                newDetailIds.add(details.getId());
            } else {
                // Thêm mới
                TreasuryDetails details = TreasuryDetails.of(cid, uid, detailsDTO);
                details.setTreasuryHeaderId(header.getId());
                detailsListSave.add(details);
            }
        }

        // Xóa các bản ghi cũ không còn trong danh sách mới
        List<TreasuryDetails> detailsListDelete = new ArrayList<>();
        for (TreasuryDetails oldDetail : oldDetails) {
            if (!newDetailIds.contains(oldDetail.getId())) {
                detailsListDelete.add(oldDetail);
            }
        }
        if (!detailsListDelete.isEmpty()) {
            treasuryDetailsRepo.deleteAll(detailsListDelete);
        }

        return TreasuryHeader.toDTO(header);
    }

    public TreasuryHeaderDTO getDetail(Long id) {
        TreasuryHeader header = treasuryHeaderRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("TreasuryHeader not found"));
        List<TreasuryDetails> details = treasuryDetailsRepo.findAllByTreasuryHeaderId(header.getId());
        TreasuryHeaderDTO dto = TreasuryHeader.toDTO(header);
        dto.setTreasuryDetails(TreasuryDetails.toDTOList(details));
        return dto;
    }

    public Page<Map<String, Object>> search(Long cid, String uid, String search, String transactionTypeIds, String currencyIds, Pageable pageable) {
        var transactionTypeIdsToQuery = new ArrayList<Long>();
        var fromCurrencyIdsToQuery = new ArrayList<Long>();
        var transactionStagesToQuery = new ArrayList<Integer>();
        for (String x : transactionTypeIds.split(",")) {
            transactionTypeIdsToQuery.add(Long.parseLong(x));
        }

        var result = treasuryHeaderRepo.search(cid, search, transactionTypeIdsToQuery, fromCurrencyIdsToQuery, transactionStagesToQuery, pageable);
        return null;
    }
}