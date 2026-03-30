package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.TreasuryHeader;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public interface TreasuryHeaderRepo extends BaseRepo<TreasuryHeader, Long> {

    @Query(
            "SELECT th.id, " +
                    "th.transactionTypeId, " +
                    "th.documentNumber, " +
                    "th.fiscalYearId, " +
                    "th.periodId, " +
                    "th.exchangeRateType, " +
                    "th.exchangeRate, " +
                    "th.currencyId, " +
                    "th.BankProductTypeId, " +
                    "th.houseBankId, " +
                    "th.accountBankId, " +
                    "th.customerId, " +
                    "th.vendorId, " +
                    "th.totalAmount, " +
                    "th.transactionAmount, " +
                    "th.description, " +
                    "th.status, " +
                    "th.createDate, " +
                    "th.modifiedDate " +
                    "FROM TreasuryHeader th " +
                    "WHERE th.companyId = :cid " +
                    "AND (:search IS NULL OR :search = '' OR :search = '#' OR " +
                    "LOWER(th.documentNumber) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
                    "LOWER(th.description) LIKE LOWER(CONCAT('%', :search, '%'))) " +
                    "AND (:transactionTypeIds IS NULL OR th.transactionTypeId IN :transactionTypeIds) " +
                    "AND (:currencyIds IS NULL OR th.currencyId IN :currencyIds) " +
                    "AND (:transactionStages IS NULL OR th.status IN :transactionStages)"
    )
    Page<Object[]> search(
            @Param("cid") Long cid,
            @Param("search") String search,
            @Param("transactionTypeIds") List<Long> transactionTypeIds,
            @Param("currencyIds") List<Long> currencyIds,
            @Param("transactionStages") List<Integer> transactionStages,
            Pageable pageable
    );
}
