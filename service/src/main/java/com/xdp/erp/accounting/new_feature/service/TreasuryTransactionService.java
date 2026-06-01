package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDTO;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryTransactionFilter;
import com.xdp.erp.accounting.new_feature.model.TreasuryTransaction;
import com.xdp.erp.accounting.new_feature.repo.TreasuryTransactionRepo;
import com.xdp.erp.accounting.utils.Constants;
import com.xdp.lib.exceptions.BusinessException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreasuryTransactionService {

    private final TreasuryTransactionRepo transactionRepo;

    @Transactional
    public TreasuryTransactionDTO create(Long cid, String uid, TreasuryTransactionDTO dto) {
        TreasuryTransaction transaction = TreasuryTransaction.of(cid, uid, dto);
        return TreasuryTransaction.toDTO(transactionRepo.save(transaction));
    }

    @Transactional
    public TreasuryTransactionDTO update(Long cid, String uid, TreasuryTransactionDTO headerDTO) {
        validateUpdateRequest(headerDTO);
        TreasuryTransaction header = getById(headerDTO.getId());
        updateHeader(cid, uid, header, headerDTO);
        return TreasuryTransaction.toDTO(header);
    }

    @Transactional
    public TreasuryTransactionDTO delete(Long cid, String uid, Long id) {
        log.info("delete treasury tran cid={}, uid={}", cid, uid);
        TreasuryTransaction header = getById(id);
        softDelete(uid, header);
        TreasuryTransaction savedHeader = transactionRepo.save(header);
        return TreasuryTransaction.toDTO(savedHeader);
    }

    public TreasuryTransactionDTO getDetail(Long id) {
        TreasuryTransaction transaction = getById(id);
        return TreasuryTransaction.toDTO(transaction);
    }

    public Page<Map<String, Object>> search(TreasuryTransactionFilter filter, Pageable pageable){
        filter.normalize();
        return transactionRepo.search(filter, pageable);
    }

    private void validateUpdateRequest(TreasuryTransactionDTO headerDTO) {

        if (headerDTO == null) {
            throw new BusinessException("TreasuryTransaction is required");
        }
    }

    private void updateHeader(Long cid, String uid, TreasuryTransaction header, TreasuryTransactionDTO headerDTO) {
        header.updateFromDTO(cid, uid, headerDTO);
        transactionRepo.save(header);
    }

    private TreasuryTransaction getById(Long id) {
        TreasuryTransaction transaction = transactionRepo.findByIdAndStatus(id, Constants.ENTITY_ACTIVE);
        if (transaction == null) {
            throw new BusinessException("TreasuryTransaction not found");
        }
        return transaction;
    }

    private void softDelete(String uid, XDPBasePersistModel<?> entity) {
        entity.setStatus(Constants.ENTITY_INACTIVE);
        entity.setUpdateBy(uid);
        entity.setModifiedDate(Instant.now());
    }

}
