package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.PrePaymentHis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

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

//    @Query(value = "select  * from erp_md_service.currency tt  where tt.company_id=:cid ",nativeQuery = true)
//    List<Map<String,Object>> findAllCurrencyByCompanyId(@Param("cid") Long cid);

    @Query(value = "SELECT ph FROM PrePaymentHis ph WHERE ph.companyId = :cid AND ph.prepaymentId IN (:ids) AND ph.status = 1 ")
    Optional<List<PrePaymentHis>> findByCompanyIdAndIds(@Param("cid") Long cid, @Param("ids") Set<Long> ids);

}
