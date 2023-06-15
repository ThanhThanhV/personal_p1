package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.PrePaymentAllo;
import com.xdp.erp.accounting.model.PrePaymentHis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface PrePaymentAlloRepo extends JpaRepository<PrePaymentAllo, Long> {

    @Query(value = "select pa from PrePaymentAllo pa where pa.prepaymentSettingId = :prePaymentSettingId")
    PrePaymentAllo findByPrepaymentSettingId(Long prePaymentSettingId);
}
