package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryTransactionFilter;
import com.xdp.erp.accounting.new_feature.model.TreasuryTransaction;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Map;

@Repository
public interface TreasuryTransactionRepo extends BaseRepo<TreasuryTransaction, Long> {

    TreasuryTransaction findByIdAndStatus(Long id, Integer status);

    @Query("""
        SELECT
                t.id as id,
                t.forecastId as forecastId,
                t.treasuryProfileCode as treasuryProfileCode,
                t.description as description,
                t.productTypeId as productTypeId,
                t.currencyId as currencyId,
                t.exchangeRateTypeId as exchangeRateTypeId,
                t.exchangeRate as exchangeRate,
                t.treasuryType as treasuryType,
                t.customer as customer,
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
                t.paidAmount as paidAmount
        FROM TreasuryTransaction t
        WHERE t.status = 1

        AND (
            :#{#filter.search} IS NULL
            OR LOWER(t.treasuryProfileCode)
                LIKE LOWER(CONCAT('%', :#{#filter.search}, '%'))
            OR LOWER(t.description)
                LIKE LOWER(CONCAT('%', :#{#filter.search}, '%'))
            OR LOWER(t.customer)
                LIKE LOWER(CONCAT('%', :#{#filter.search}, '%'))
            OR LOWER(t.documentNumber)
                LIKE LOWER(CONCAT('%', :#{#filter.search}, '%'))
        )

        AND (
            :#{#filter.forecastId} IS NULL
            OR t.forecastId = :#{#filter.forecastId}
        )

        AND (
            :#{#filter.treasuryProfileCode} IS NULL
            OR t.treasuryProfileCode = :#{#filter.treasuryProfileCode}
        )

        AND (
            :#{#filter.productTypeId} IS NULL
            OR t.productTypeId = :#{#filter.productTypeId}
        )

        AND (
            :#{#filter.currencyId} IS NULL
            OR t.currencyId = :#{#filter.currencyId}
        )

        AND (
            :#{#filter.treasuryType} IS NULL
            OR t.treasuryType = :#{#filter.treasuryType}
        )

        AND (
            :#{#filter.paymentMethod} IS NULL
            OR t.paymentMethod = :#{#filter.paymentMethod}
        )

        AND (
            :#{#filter.transactionTypeId} IS NULL
            OR t.transactionTypeId = :#{#filter.transactionTypeId}
        )

        AND (
            :#{#filter.postingDateFrom} IS NULL
            OR t.postingDate >= :#{#filter.postingDateFrom}
        )

        AND (
            :#{#filter.postingDateTo} IS NULL
            OR t.postingDate <= :#{#filter.postingDateTo}
        )

        AND (
            :#{#filter.docDateFrom} IS NULL
            OR t.docDate >= :#{#filter.docDateFrom}
        )

        AND (
            :#{#filter.docDateTo} IS NULL
            OR t.docDate <= :#{#filter.docDateTo}
        )
        """)
    Page<Map<String, Object>> search(@Param("filter") TreasuryTransactionFilter filter, Pageable pageable);

}
