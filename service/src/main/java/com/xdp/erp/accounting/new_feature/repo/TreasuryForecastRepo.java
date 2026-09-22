package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.dto.TreasuryForecastDTO;
import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryForecastFilter;
import com.xdp.erp.accounting.new_feature.model.TreasuryForecast;
import com.xdp.lib.repo.BaseRepo;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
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

    List<TreasuryForecast> findByStatusAndCompanyIdAndTreasuryProfileIdInAndStateInOrderByPeriodFromAsc(Integer status,
                                                                                    Long companyId,
                                                                                    List<Long> treasuryProfileId,
                                                                                    List<String> states);

    @Query("""
            select new com.xdp.erp.accounting.new_feature.dto.TreasuryForecastDTO(
            tf.id,
            tf.treasuryProfileId,
            tf.installmentNo,
            tf.periodFrom,
            tf.periodTo,
            tf.effectiveDate,
            tf.paymentDate,
            tf.interestDays,
            tf.interestType,
            tf.interestCalculationMethodId,
            tf.interestCalculationDetail,
            tf.interestBaseDays,
            tf.openingPrincipalBalance,
            tf.principalDue,
            tf.interestDue,
            tf.feeDue,
            tf.penaltyDue,
            tf.totalDue,
            tf.paidAmount,
            tf.remainingAmount,
            tf.actualPaymentDate,
            tf.documentNumbers,
            tf.state,
            tf.description,
            tf.overdueDays,
            principal.code,
            principal.treasuryTransactionState,
            interest.code,
            interest.treasuryTransactionState
        )
        from TreasuryForecast tf
        left join TreasuryTransaction principal on tf.id = principal.forecastId and principal.type = 'PRINCIPAL'
        left join TreasuryTransaction interest on tf.id = interest.forecastId and interest.type = 'INTEREST'
        where tf.companyId = :cid
        and (tf.treasuryProfileId IN :treasuryProfileIds or 0 in :treasuryProfileIds)
        and (tf.state IN :states)
        order by tf.periodFrom asc
        """)
    List<TreasuryForecastDTO> getByTreasuryProfile(@Param("cid") Long cid,
                                                   @Param("treasuryProfileIds") List<Long> treasuryProfileIds,
                                                   @Param("states") List<String> states);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
    select f
       from TreasuryForecast f
       where f.status = 1 and f.id = :id
    """)
    Optional<TreasuryForecast> findByIdForUpdate(Long id);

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

    @Query("""
    SELECT t
    FROM TreasuryForecast t
    WHERE t.state IN ('PENDING', 'OVERDUE')
      AND t.periodTo < :today
    """)
    List<TreasuryForecast> findOverdueForecasts(@Param("today") Instant today);

    Optional<TreasuryForecast>
    findFirstByTreasuryProfileIdAndPeriodFromLessThanEqualAndPeriodToGreaterThanOrderByPeriodFromAsc(
            Long treasuryProfileId,
            Instant periodFrom,
            Instant periodTo
    );

    List<TreasuryForecast>
    findByTreasuryProfileIdAndPeriodToLessThanEqualOrderByPeriodToAsc(
            Long treasuryProfileId,
            Instant periodTo
    );
}
