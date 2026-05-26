package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.dto.filter.TreasuryRepaymentScheduleFilter;
import com.xdp.erp.accounting.new_feature.model.TreasuryRepaymentSchedule;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Map;

public interface TreasuryRepaymentScheduleRepo extends BaseRepo<TreasuryRepaymentSchedule, Long> {

    void deleteByTreasuryProfileId(Long profileId);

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
           tr.interestRate as interestRate,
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
       from TreasuryRepaymentSchedule tr
       where tr.status = 1
       and (
            :#{#filter.treasuryProfileIds} is null
            or tr.treasuryProfileId in :#{#filter.treasuryProfileIds}
       )
    """)
    Page<Map<String, Object>> search(@Param("filter") TreasuryRepaymentScheduleFilter filter, Pageable pageable);
}
