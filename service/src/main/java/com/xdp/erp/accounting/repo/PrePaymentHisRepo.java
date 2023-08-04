package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.PrePayment;
import com.xdp.erp.accounting.model.PrePaymentHis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Date;
import java.util.List;
import java.util.Optional;

public interface PrePaymentHisRepo extends JpaRepository<PrePaymentHis, Long> {

    @Query(value = "select ph from PrePaymentHis ph where ph.prepaymentId = :id " +
            "and ph.status = 1")
    List<PrePaymentHis> findByPrePaymentId(Long id);

    @Query(value = "select case when count(ph) > 0 then true else false end " +
            "from PrePaymentHis ph where ph.prepaymentId = :prepaymentId" +
            " and ph.status = 1")
    boolean existByPrepaymentId(Long prepaymentId);

    @Query(value = "select ph from PrePaymentHis ph " +
            "where ph.prepaymentId = :prepaymentId and ph.periodId = :periodId " +
            "and ph.status = 1")
    PrePaymentHis findByPrepaymentIdAndPeriodId(Long prepaymentId, Long periodId);
}
