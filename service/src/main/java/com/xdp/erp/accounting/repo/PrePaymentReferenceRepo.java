package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.PrePayment;
import com.xdp.erp.accounting.model.PrePaymentReference;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrePaymentReferenceRepo extends JpaRepository<PrePaymentReference, Long> {
}
