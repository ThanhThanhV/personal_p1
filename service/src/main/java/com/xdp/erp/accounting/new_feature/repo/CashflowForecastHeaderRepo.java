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

    java.util.List<CashflowForecastHeader> findAllByCompanyIdAndStatusAndStartDateGreaterThanOrderByStartDateAsc(Long companyId, Integer status, Instant startDate);

    java.util.List<CashflowForecastHeader> findByStatus(Integer status);

    @org.springframework.data.jpa.repository.Query("SELECT h FROM CashflowForecastHeader h WHERE h.companyId = :companyId AND h.status = 1 " +
           "AND h.startDate < :startDate ORDER BY h.startDate DESC")
    java.util.List<CashflowForecastHeader> findAllBeforeStartDate(
            @org.springframework.data.repository.query.Param("companyId") Long companyId,
            @org.springframework.data.repository.query.Param("startDate") Instant startDate
    );

    @org.springframework.data.jpa.repository.Query("SELECT h FROM CashflowForecastHeader h WHERE h.companyId = :companyId AND h.status = 1 " +
           "AND h.startDate >= :fromDate AND h.startDate <= :toDate ORDER BY h.startDate DESC")
    java.util.List<CashflowForecastHeader> findHeadersInDateRange(
            @org.springframework.data.repository.query.Param("companyId") Long companyId,
            @org.springframework.data.repository.query.Param("fromDate") Instant fromDate,
            @org.springframework.data.repository.query.Param("toDate") Instant toDate
    );

    @org.springframework.data.jpa.repository.Query("SELECT h FROM CashflowForecastHeader h WHERE h.companyId = :companyId AND h.status = 1 " +
           "AND ((h.startDate >= :fromDate AND h.startDate <= :toDate) OR h.forecastPeriod LIKE :yearPattern) ORDER BY h.startDate ASC")
    java.util.List<CashflowForecastHeader> findHeadersInDateRangeAsc(
            @org.springframework.data.repository.query.Param("companyId") Long companyId,
            @org.springframework.data.repository.query.Param("fromDate") Instant fromDate,
            @org.springframework.data.repository.query.Param("toDate") Instant toDate,
            @org.springframework.data.repository.query.Param("yearPattern") String yearPattern
    );
}


