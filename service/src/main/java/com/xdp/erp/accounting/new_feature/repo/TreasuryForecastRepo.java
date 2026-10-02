package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.dto.TreasuryForecastDTO;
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
            tp.code,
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
            principal.id,
            principal.treasuryTransactionState,
            interest.code,
            interest.id,
            interest.treasuryTransactionState,
            case when exists (
            select 1
            from CommonErrorLog err
            where err.referenceId = tf.id
        ) then true else false end,
            tf.syncTransactionState
        )
        from TreasuryForecast tf
        left join TreasuryProfile tp on tf.treasuryProfileId = tp.id
        left join TreasuryTransaction principal
        on tf.id = principal.forecastId and principal.type = 'PRINCIPAL' and principal.cancelStatus IN (0, 2)
        left join TreasuryTransaction interest
        on tf.id = interest.forecastId and interest.type = 'INTEREST' and interest.cancelStatus IN (0, 2)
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
    select new com.xdp.erp.accounting.new_feature.dto.TreasuryForecastDTO(
        tr.id,
        tr.treasuryProfileId,
        tp.code,
        tr.installmentNo,
        tr.periodFrom,
        tr.periodTo,
        tr.effectiveDate,
        tr.paymentDate,
        tr.interestDays,
        tr.interestType,
        tr.interestCalculationMethodId,
        tr.interestCalculationDetail,
        tr.interestBaseDays,
        tr.openingPrincipalBalance,
        tr.principalDue,
        tr.interestDue,
        tr.feeDue,
        tr.penaltyDue,
        tr.totalDue,
        tr.paidAmount,
        tr.remainingAmount,
        tr.actualPaymentDate,
        tr.documentNumbers,
        tr.state,
        tr.description,
        tr.overdueDays,
        principal.code,
        principal.id,
        principal.treasuryTransactionState,
        interest.code,
        interest.id,
        interest.treasuryTransactionState,
        case when exists (
            select 1
            from CommonErrorLog err
            where err.referenceId = tr.id
        ) then true else false end,
        tr.syncTransactionState
    )
    from TreasuryForecast tr
    left join TreasuryProfile tp on tr.treasuryProfileId = tp.id
    left join TreasuryTransaction principal
    on tr.id = principal.forecastId and principal.type = 'PRINCIPAL' and principal.cancelStatus IN (0, 2)
    left join TreasuryTransaction interest
    on tr.id = interest.forecastId and interest.type = 'INTEREST' and interest.cancelStatus IN (0, 2)
    where tr.companyId = :cid
    
    and (
        :#{#filter.keyword == null} = true
        or lower(tp.code) like lower(concat('%', :#{#filter.keyword}, '%'))
        or lower(tp.description) like lower(concat('%', :#{#filter.keyword}, '%'))
        or lower(principal.code) like lower(concat('%', :#{#filter.keyword}, '%'))
        or lower(principal.description) like lower(concat('%', :#{#filter.keyword}, '%'))
        or lower(interest.code) like lower(concat('%', :#{#filter.keyword}, '%'))
        or lower(interest.description) like lower(concat('%', :#{#filter.keyword}, '%'))
    )

    and (
        :#{#filter.profileIds == null} = true
        or tr.treasuryProfileId in :#{#filter.profileIds}
    )

    and (
        :#{#filter.periodFrom == null} = true
        or tr.periodFrom >= :#{#filter.periodFrom}
    )

    and (
        :#{#filter.periodTo == null} = true
        or tr.periodTo <= :#{#filter.periodTo}
    )
    
    and (:#{#filter.existingTransaction == null} = true
            or (:#{#filter.existingTransaction} = true
            and exists (
                select 1
                from TreasuryTransaction tt
                where tt.forecastId = tr.id
            )
        )
    
    or (:#{#filter.existingTransaction} = false
            and not exists (
                select 1
                from TreasuryTransaction tt
                where tt.forecastId = tr.id
            )
        )
    )

    order by tr.periodFrom asc
    """)
    Page<TreasuryForecastDTO> search(
            @Param("filter") TreasuryForecastFilter filter,
            @Param("cid") Long cid,
            Pageable pageable
    );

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

    @Query("SELECT tf FROM TreasuryForecast tf WHERE tf.companyId = :companyId " +
           "AND tf.status = 1 " +
           "AND (tf.state IS NULL OR UPPER(tf.state) NOT IN ('PAID', 'CANCELLED', 'REJECTED')) " +
           "AND (cast(:fromDate as timestamp) IS NULL OR COALESCE(tf.paymentDate, tf.periodTo, tf.periodFrom) >= :fromDate) " +
           "AND (cast(:toDate as timestamp) IS NULL OR COALESCE(tf.paymentDate, tf.periodTo, tf.periodFrom) <= :toDate) " +
           "ORDER BY COALESCE(tf.paymentDate, tf.periodTo, tf.periodFrom) ASC")
    List<TreasuryForecast> findForecastsForCashflow(
            @Param("companyId") Long companyId,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate
    );

    @Query(value = """
    UPDATE {h-schema}treasury_forecast
       SET sync_transaction_state = 'PROCESSING'
     WHERE company_id = :cid
       AND id IN (:forecastIds)
       AND sync_transaction_state = 'PENDING'
    RETURNING id
    """, nativeQuery = true)
    List<Long> claimForTransactionSync(
            @Param("cid") Long cid,
            @Param("forecastIds") List<Long> forecastIds
    );

    @Modifying
    @Query("""
    UPDATE TreasuryForecast tf
       SET tf.syncTransactionState = :status
     WHERE tf.companyId = :cid
       AND tf.id = :forecastId
""")
    void updateTransactionSyncStatus(
            @Param("cid") Long cid,
            @Param("forecastId") Long forecastId,
            @Param("status") String status
    );
}
