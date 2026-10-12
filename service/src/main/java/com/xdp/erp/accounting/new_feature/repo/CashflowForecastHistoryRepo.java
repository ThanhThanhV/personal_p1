package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.model.CashflowForecastHistory;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CashflowForecastHistoryRepo extends BaseRepo<CashflowForecastHistory, Long> {

    List<CashflowForecastHistory> findByCompanyIdAndPeriodIdAndStatus(Long companyId, Long periodId, Integer status);

    List<CashflowForecastHistory> findByCompanyIdAndPeriodIdInAndStatus(Long companyId, List<Long> periodIds, Integer status);

    List<CashflowForecastHistory> findByCompanyIdAndYearAndStatus(Long companyId, Integer year, Integer status);

    @Query("SELECT h FROM CashflowForecastHistory h WHERE h.companyId = :companyId AND h.status = :status " +
            "AND ((h.year < :endYear) OR (h.year = :endYear AND h.month <= :endMonth)) " +
            "ORDER BY h.year ASC, h.month ASC, h.sort ASC")
    List<CashflowForecastHistory> findAllActiveUpToPeriod(
            @Param("companyId") Long companyId,
            @Param("endYear") Integer endYear,
            @Param("endMonth") Integer endMonth,
            @Param("status") Integer status);

    Optional<CashflowForecastHistory> findByCompanyIdAndPeriodIdAndRowKeyAndStatus(Long companyId, Long periodId, String rowKey, Integer status);

    Optional<CashflowForecastHistory> findByCompanyIdAndYearAndMonthAndRowKeyAndStatus(Long companyId, Integer year, Integer month, String rowKey, Integer status);

    List<CashflowForecastHistory> findByCompanyIdAndYearAndMonthAndStatus(Long companyId, Integer year, Integer month, Integer status);

    void deleteByCompanyIdAndPeriodId(Long companyId, Long periodId);

    void deleteByCompanyIdAndForecastHeaderId(Long companyId, Long forecastHeaderId);

    void deleteByCompanyIdAndYearAndMonth(Long companyId, Integer year, Integer month);
}

