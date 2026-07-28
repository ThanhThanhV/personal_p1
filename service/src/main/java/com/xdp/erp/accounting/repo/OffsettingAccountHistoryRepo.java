package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.OffsettingAccountHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OffsettingAccountHistoryRepo extends JpaRepository<OffsettingAccountHistory, Long> {

    Optional<OffsettingAccountHistory> findByCompanyIdAndAccountIdAndPeriodIdAndFiscalYearIdAndStatus(
            Long companyId, Long accountId, Long periodId, Long fiscalYearId, Integer status);

    List<OffsettingAccountHistory> findByCompanyIdAndPeriodIdAndFiscalYearIdAndStatus(
            Long companyId, Long periodId, Long fiscalYearId, Integer status);

    /**
     * Dùng cho getBalanceByDateRange + TaxObligationReportService:
     * Lấy số dư của danh sách tài khoản theo kỳ + năm tài chính cụ thể.
     */
    List<OffsettingAccountHistory> findByCompanyIdAndPeriodIdAndFiscalYearIdAndAccountIdInAndStatus(
            Long companyId, Long periodId, Long fiscalYearId, List<Long> accountIds, Integer status);

    /**
     * Dùng cho fallback (tìm kỳ gần nhất trước đó) trong TaxObligationReportService
     * và cho getBalanceByPeriodRange:
     * Lấy history của danh sách tài khoản theo danh sách periodId cụ thể (không suy luận từ khoảng ID).
     */
    List<OffsettingAccountHistory> findByCompanyIdAndAccountIdInAndPeriodIdInAndStatus(
            Long companyId, List<Long> accountIds, List<Long> periodIds, Integer status);

    // Used by rebuild/reconcile: fetches ALL active rows across ALL periods for the given account scope
    // (0 = wildcard/"all"), so orphaned rows left over from a corrected periodId are still found.
    @Query("select h from OffsettingAccountHistory h " +
            "where h.status = :status and h.companyId = :cid " +
            "and (h.accountId in :accountIds or 0 in :accountIds)")
    List<OffsettingAccountHistory> findAllForReconcile(
            @Param("cid") Long cid,
            @Param("accountIds") List<Long> accountIds,
            @Param("status") Integer status);
}
