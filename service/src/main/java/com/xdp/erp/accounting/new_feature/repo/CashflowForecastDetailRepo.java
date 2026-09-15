package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.model.CashflowForecastDetail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CashflowForecastDetailRepo extends JpaRepository<CashflowForecastDetail, Long> {

    List<CashflowForecastDetail> findByForecastHeaderIdOrderBySortAsc(Long forecastHeaderId);

    List<CashflowForecastDetail> findByForecastHeaderIdAndStatusOrderBySortAsc(Long forecastHeaderId, Integer status);

    java.util.Optional<CashflowForecastDetail> findFirstByForecastHeaderIdAndCashflowTypeIdAndStatus(Long forecastHeaderId, Long cashflowTypeId, Integer status);

    java.util.Optional<CashflowForecastDetail> findFirstByForecastHeaderIdAndCashflowTypeCodeAndStatus(Long forecastHeaderId, String cashflowTypeCode, Integer status);

    List<CashflowForecastDetail> findByForecastHeaderIdInAndStatusOrderBySortAsc(java.util.Collection<Long> forecastHeaderIds, Integer status);

    void deleteByForecastHeaderId(Long forecastHeaderId);
}
