package com.xdp.erp.accounting.service;

import com.xdp.erp.accounting.repo.CoElementDetailRepo;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class CoElementDetailService {
    private final CoElementDetailRepo repo;

}
