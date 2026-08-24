package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryForecastFilter;
import com.xdp.erp.accounting.new_feature.model.TreasuryForecast;
import com.xdp.lib.repo.BaseRepo;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface TreasuryForecastRepo extends BaseRepo<TreasuryForecast, Long> {

    @Query("""
    SELECT fr
    FROM TreasuryForecast fr
    WHERE fr.periodFrom < :tomorrow
    AND NOT EXISTS (
        SELECT 1
        FROM TreasuryTransaction t
        WHERE t.forecastId = fr.id
    )
    """)
    List<TreasuryForecast> findForCreateTransactionBatch(@Param("tomorrow") Instant tomorrow);

    Optional<TreasuryForecast> findByStatusAndCompanyIdAndTreasuryProfileIdAndPeriodFromAndPeriodTo(
            Integer status,
            Long companyId,
            Long treasuryProfileId,
            Instant periodFrom,
            Instant periodTo
    );

    List<TreasuryForecast> findByStatusAndCompanyIdAndTreasuryProfileIdInAndStateInOrderByPeriodFromAsc(Integer status,
                                                                                    Long companyId,
                                                                                    List<Long> treasuryProfileId,
                                                                                    List<String> states);

    //@Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
    select f
       from TreasuryForecast f
       where f.status = 1 and f.id = :id
    """)
    Optional<TreasuryForecast> findByIdForUpdate(Long id);

    void deleteByTreasuryProfileId(Long profileId);

    List<TreasuryForecast> findByTreasuryProfileIdOrderByPaymentDateAsc(Long profileId);

    @Query("""
       select
           tr.id as id,
           tr.treasuryProfileId as treasuryProfileId,
           tr.installmentNo as installmentNo,
           tr.periodFrom as periodFrom,
           tr.periodTo as periodTo,
           tr.effectiveDate as effectiveDate,
           tr.paymentDate as paymentDate,
           tr.interestDays as interestDays,
           tr.interestType as interestType,
           tr.interestCalculationMethodId as interestCalculationMethodId,
           tr.interestCalculationDetail as interestCalculationDetail,
           tr.interestBaseDays as interestBaseDays,
           tr.openingPrincipalBalance as openingPrincipalBalance,
           tr.principalDue as principalDue,
           tr.interestDue as interestDue,
           tr.feeDue as feeDue,
           tr.penaltyDue as penaltyDue,
           tr.totalDue as totalDue,
           tr.paidAmount as paidAmount,
           tr.remainingAmount as remainingAmount,
           tr.actualPaymentDate as actualPaymentDate,
           tr.documentNumbers as documentNumbers,
           tr.state as state,
           tr.description as description
       from TreasuryForecast tr
       where tr.status = 1
       and (
            :#{#filter.treasuryProfileIds} is null
            or tr.treasuryProfileId in :#{#filter.treasuryProfileIds}
       )
       and (
            :#{#filter.periodFrom == null} = true
            or tr.periodFrom >= :#{#filter.periodFrom}
       )
       and (
            :#{#filter.periodTo == null} = true
            or tr.periodTo <= :#{#filter.periodTo}
       )
    """)
    Page<Map<String, Object>> search(@Param("filter") TreasuryForecastFilter filter, Pageable pageable);

    @Modifying
    @Query(value = """
    UPDATE erp_accounting_service_v2.treasury_forecast f
    SET
        state = 'OVERDUE',
        fee_due = t.fee_due,
        total_due = t.total_due
    FROM erp_accounting_service_v2.treasury_transaction t
    WHERE f.id = t.forecast_id
      AND f.state = 'PENDING'
      AND f.period_to < CURRENT_TIMESTAMP
    """, nativeQuery = true)
    int updateOverdueForecasts();

    @Query("""
    SELECT t
    FROM TreasuryForecast t
    WHERE t.state IN ('PENDING', 'OVERDUE')
      AND t.periodTo < :today
    """)
    List<TreasuryForecast> findOverdueForecasts(@Param("today") Instant today);
}
