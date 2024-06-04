package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.PrePaymentHis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PrePaymentHisRepo extends JpaRepository<PrePaymentHis, Long> {

    List<PrePaymentHis> findByPrepaymentIdInAndStatus(List<Long> prepaymentHisIds, Integer status);

    @Query(value = "select ph from PrePaymentHis ph where ph.prepaymentId = :id " +
            "and ph.status = 1")
    List<PrePaymentHis> findByPrePaymentId(
            @Param("id") Long id
    );

    @Query(value = "select case when count(ph) > 0 then true else false end " +
            "from PrePaymentHis ph where ph.prepaymentId = :prepaymentId" +
            " and ph.status = 1")
    boolean existByPrepaymentId(
            @Param("prepaymentId") Long prepaymentId
    );

    @Query(value = "select ph from PrePaymentHis ph " +
            "where ph.prepaymentId = :prepaymentId and ph.periodId = :periodId " +
            "and ph.status = 1")
    PrePaymentHis findByPrepaymentIdAndPeriodId(
            @Param("prepaymentId") Long prepaymentId,
            @Param("periodId") Long periodId
    );

    @Query(value = "select ph from PrePaymentHis ph " +
            "where ph.prepaymentId = :prepaymentId and ph.periodId in :periodId " +
            "and ph.status = 1")
    List<PrePaymentHis> findByPrepaymentIdAndPeriodIdIn(
            @Param("prepaymentId") Long prepaymentId,
            @Param("periodId") List<Long> periodId
    );
}
