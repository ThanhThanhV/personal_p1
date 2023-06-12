package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.PrePayment;
import com.xdp.erp.accounting.model.PrePaymentSetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrePaymentSettingRepo extends JpaRepository<PrePaymentSetting, Long> {
}
