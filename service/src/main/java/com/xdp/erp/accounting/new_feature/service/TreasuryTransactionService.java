package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDTO;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryTransactionFilter;
import com.xdp.erp.accounting.new_feature.model.TreasuryTransaction;
import com.xdp.erp.accounting.new_feature.repo.TreasuryTransactionRepo;
import com.xdp.lib.exceptions.BusinessException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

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

    public TreasuryTransactionDTO getDetail(Long id) {
        TreasuryTransaction transaction = getById(id);
        return TreasuryTransaction.toDTO(transaction);
    }

    private TreasuryTransaction getById(Long id) {
        return transactionRepo.findById(id).orElseThrow(() ->
                new BusinessException("TreasuryTransaction not found")
        );
    }

    public Page<Map<String, Object>> search(TreasuryTransactionFilter filter, Pageable pageable){
        filter.normalize();
        return transactionRepo.search(filter, pageable);
    }

}
