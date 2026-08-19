package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryTransactionFilter;
import com.xdp.erp.accounting.new_feature.model.TreasuryTransaction;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public interface TreasuryTransactionRepo extends BaseRepo<TreasuryTransaction, Long> {

    List<TreasuryTransaction> findByForecastId(Long forecastId);

    Optional<TreasuryTransaction> findByCompanyIdAndForecastId(Long companyId, Long forecastId);

    List<TreasuryTransaction> findByStatusAndTreasuryProfileIdInAndCompanyIdAndStateInOrderByPeriodFromAsc(
            Integer status, List<Long> treasuryProfileIds, Long companyId, List<String> states);

    Optional<List<TreasuryTransaction>> findByIdInAndCompanyId(List<Long> ids, Long companyId);

    TreasuryTransaction findByIdAndStatus(Long id, Integer status);

    void deleteByForecastIdIn(List<Long> treasuryForecastIds);

    @Query("""
        SELECT
                t.id as id,
                t.code as code,
                t.treasuryProfileId as profileId,
                p.code as profileCode,
                p.name as profileName,
                p.treasuryType as type,
                t.forecastId as forecastId,
                t.description as description,
                t.productTypeId as productTypeId,
                t.cashFlowTypeId as cashFlowTypeId,
                t.currencyId as currencyId,
                t.exchangeRateTypeId as exchangeRateTypeId,
                t.exchangeRate as exchangeRate,
                t.treasuryType as treasuryType,
                t.customerId as customerId,
                t.bankAccount as bankAccount,
                t.bank as bank,
                t.periodFrom as periodFrom,
                t.periodTo as periodTo,
                t.paymentMethod as paymentMethod,
                t.profileAmount as profileAmount,
                t.principalDue as principalDue,
                t.interestDue as interestDue,
                t.totalDue as totalDue,
                t.feeDue as feeDue,
                t.documentNumber as documentNumber,
                t.transactionTypeId as transactionTypeId,
                t.docDate as docDate,
                t.postingDate as postingDate,
                t.paidAmount as paidAmount,
                t.state as state
        FROM TreasuryTransaction t
        JOIN TreasuryProfile p ON t.treasuryProfileId = p.id
        WHERE t.status = 1

        AND (
            coalesce(:#{#filter.keyword}, '#') = '#'
            OR lower(t.description) like lower(concat('%', :#{#filter.keyword}, '%'))
            OR lower(t.code) like lower(concat('%', :#{#filter.keyword}, '%'))
            OR lower(t.documentNumber) like lower(concat('%', :#{#filter.keyword}, '%'))
            OR lower(p.code) like lower(concat('%', :#{#filter.keyword}, '%'))
            OR lower(p.name) like lower(concat('%', :#{#filter.keyword}, '%'))
        )
        
        AND (
            :#{#filter.periodFrom == NULL} = true
            OR t.periodFrom >= :#{#filter.periodFrom}
        )

        AND (
            :#{#filter.periodTo == NULL} = true
            OR t.periodTo <= :#{#filter.periodTo}
        )
        
        order by t.createDate desc
        
        """)
    Page<Map<String, Object>> search(@Param("filter") TreasuryTransactionFilter filter, Pageable pageable);

    @Modifying
    @Query("""
    UPDATE TreasuryTransaction t
    SET t.state = 'OVERDUE'
    WHERE t.state = 'PENDING'
      AND t.periodTo < CURRENT_TIMESTAMP
    """)
    int updateOverdueTransactions();

    @Query("""
    SELECT t
    FROM TreasuryTransaction t
    WHERE t.state IN ('PENDING', 'OVERDUE')
      AND t.periodTo < CURRENT_TIMESTAMP
    """)
    List<TreasuryTransaction> findOverdueTransactions();

}
