package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.PrePaymentSettingHis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PrepaymentSettingHisRepo extends JpaRepository<PrePaymentSettingHis, Long> {
    @Query(value = "select p from PrePaymentSettingHis p where p.prepaymentHisId = :historyId " +
            "and p.prepaymentItemId = :prepaymentItemId")
    PrePaymentSettingHis findByHisIdAndPrepaymentSettingId(
            @Param("historyId")  Long historyId,
            @Param("prepaymentItemId") Long prepaymentItemId
    );
}
