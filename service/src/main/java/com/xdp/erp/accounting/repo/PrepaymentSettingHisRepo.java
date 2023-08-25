package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.PrePaymentSettingHis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PrepaymentSettingHisRepo extends JpaRepository<PrePaymentSettingHis, Long> {
    @Query(value = "select p from PrePaymentSettingHis p where p.prepaymentHisId = :historyId " +
            "and p.prepaymentItemId = :prepaymentItemId")
    PrePaymentSettingHis findByHisIdAndPrepaymentSettingId(Long historyId, Long prepaymentItemId);
}
