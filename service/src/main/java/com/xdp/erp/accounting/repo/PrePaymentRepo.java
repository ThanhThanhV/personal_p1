package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.PrePayment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrePaymentRepo extends JpaRepository<PrePayment, Long> {
}
