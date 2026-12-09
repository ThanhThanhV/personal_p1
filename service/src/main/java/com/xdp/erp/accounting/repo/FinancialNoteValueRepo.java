package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.FinancialNoteValue;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FinancialNoteValueRepo extends BaseRepo<FinancialNoteValue, Long> {

    List<FinancialNoteValue> findByCompanyIdAndReportCodeAndFiscalYearIdAndSobIdAndTabCode(
            Long companyId, String reportCode, Long fiscalYearId, Long sobId, String tabCode);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM FinancialNoteValue v WHERE v.companyId = :companyId AND v.reportCode = :reportCode " +
            "AND v.fiscalYearId = :fiscalYearId AND v.sobId = :sobId AND v.tabCode = :tabCode")
    void deleteByScope(
            @Param("companyId") Long companyId,
            @Param("reportCode") String reportCode,
            @Param("fiscalYearId") Long fiscalYearId,
            @Param("sobId") Long sobId,
            @Param("tabCode") String tabCode);
}
