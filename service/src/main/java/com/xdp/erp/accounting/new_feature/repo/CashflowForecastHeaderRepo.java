package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

@Repository
public interface CashflowForecastHeaderRepo extends JpaRepository<CashflowForecastHeader, Long>, CashflowForecastHeaderRepoCustom {

    Optional<CashflowForecastHeader> findByIdAndCompanyId(Long id, Long companyId);

    Optional<CashflowForecastHeader> findByIdAndCompanyIdAndStatus(Long id, Long companyId, Integer status);

    Optional<CashflowForecastHeader> findByCompanyIdAndForecastPeriodAndStatus(Long companyId, String forecastPeriod, Integer status);

    boolean existsByCompanyIdAndForecastPeriodAndStatus(Long companyId, String forecastPeriod, Integer status);

    Optional<CashflowForecastHeader> findFirstByCompanyIdAndStatusAndStartDateLessThanOrderByStartDateDesc(Long companyId, Integer status, Instant startDate);

    Optional<CashflowForecastHeader> findFirstByCompanyIdAndStatusAndStartDateGreaterThanOrderByStartDateAsc(Long companyId, Integer status, Instant startDate);
}


