package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.model.ForecastingIndicator;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ForecastingIndicatorRepo extends JpaRepository<ForecastingIndicator, Long> {

    List<ForecastingIndicator> findByForecastHeaderIdAndStatusOrderBySortAsc(Long forecastHeaderId, Integer status);

    List<ForecastingIndicator> findByForecastHeaderIdOrderBySortAsc(Long forecastHeaderId);

    List<ForecastingIndicator> findByCompanyIdAndForecastPeriodAndStatusOrderBySortAsc(Long companyId, String forecastPeriod, Integer status);

    boolean existsByForecastHeaderIdAndStatus(Long forecastHeaderId, Integer status);

    boolean existsByCompanyIdAndForecastPeriodAndStatus(Long companyId, String forecastPeriod, Integer status);

    void deleteByForecastHeaderId(Long forecastHeaderId);

    Optional<ForecastingIndicator> findByIdAndCompanyIdAndStatus(Long id, Long companyId, Integer status);
}
