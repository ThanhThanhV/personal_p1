package com.xdp.erp.accounting.new_feature.service;

import com.xdp.erp.accounting.new_feature.model.SystemSequence;
import com.xdp.erp.accounting.new_feature.repo.SystemSequenceRepo;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SequenceService {

    private final SystemSequenceRepo repository;

    @Transactional
    public Long nextValue(Long cid, String code) {

        SystemSequence sequence = repository.findByCidAndCodeForUpdate(cid, code)
                        .orElseGet(() -> createSequence(cid, code));

        Long nextValue = sequence.getCurrentValue() + 1;

        sequence.setCurrentValue(nextValue);

        repository.save(sequence);

        return nextValue;
    }

    @Transactional
    public String nextTreasuryProfileCode(Long cid, String prefix) {

        Long nextValue = nextValue(cid, prefix);

        return prefix + String.format("%06d", nextValue);
    }

    private SystemSequence createSequence(Long cid, String code) {

        SystemSequence sequence = SystemSequence.builder()
                .cid(cid)
                .code(code)
                .currentValue(0L)
                .build();

        return repository.save(sequence);
    }
}