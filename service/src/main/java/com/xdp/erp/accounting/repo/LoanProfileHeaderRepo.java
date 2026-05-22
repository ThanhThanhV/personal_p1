package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.dto.filter.LoanProfileHeaderFilter;
import com.xdp.erp.accounting.model.LoanProfileHeader;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.data.domain.Pageable;

import java.util.Map;

@Repository
public interface LoanProfileHeaderRepo extends BaseRepo<LoanProfileHeader, Long> {

    @Query("""
        select
            lp.id as id,
            lp.code as code,
            lp.contractCode as contractCode,
            lp.productType as productType,
            lp.interestRate as interestRate,
            lp.amount as amount,
            lp.effectiveDate as effectiveDate,
            lp.termDays as termDays,
            lp.interestCalculationMethod as interestCalculationMethod,
            lp.totalPayable as totalPayable,
            lp.remainingPrincipal as remainingPrincipal,
            lp.interestType as interestType,
            lp.currencyId as currencyId,
            lp.paymentMethod as paymentMethod,
            lp.disbursementDate as disbursementDate,
            lp.description as description,
            lp.processInstanceId as processInstanceId,
            lp.state as state,
            lp.createDate as createDate,
            lp.modifiedDate as modifiedDate
        from LoanProfileHeader lp
        where lp.status = 1

        and (
            coalesce(:#{#filter.code}, '') = ''
            or lp.code = :#{#filter.code}
        )

        and (
            coalesce(:#{#filter.contractCode}, '') = ''
            or lp.contractCode = :#{#filter.contractCode}
        )

        and (
            coalesce(:#{#filter.productType}, '') = ''
            or lp.productType = :#{#filter.productType}
        )

        and (
            :#{#filter.states} is null
            or lp.state in :#{#filter.states}
        )

        and (
            :#{#filter.interestType} is null
            or lp.interestType = :#{#filter.interestType}
        )

        and (
            :#{#filter.currencyIds} is null
            or lp.currencyId in :#{#filter.currencyIds}
        )

        and (
            :#{#filter.paymentMethod} is null
            or lp.paymentMethod = :#{#filter.paymentMethod}
        )

        and (
            :#{#filter.startDate} is null
            or lp.disbursementDate >= :#{#filter.startDate}
        )

        and (
            :#{#filter.endDate} is null
            or lp.disbursementDate <= :#{#filter.endDate}
        )

        and (
            coalesce(:#{#filter.description}, '') = ''
            or lower(lp.description)
                like lower(concat('%', :#{#filter.description}, '%'))
        )

        and (
            coalesce(:#{#filter.search}, '') = ''
            or :#{#filter.search} = '#'
            or lower(lp.code)
                like lower(concat('%', :#{#filter.search}, '%'))
            or lower(lp.contractCode)
                like lower(concat('%', :#{#filter.search}, '%'))
        )
        """)
    Page<Map<String, Object>> search(@Param("filter") LoanProfileHeaderFilter filter, Pageable pageable);
}
