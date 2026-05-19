package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.TaxReportFormula;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TaxReportFormulaRepo extends BaseRepo<TaxReportFormula, Long> {

    List<TaxReportFormula> findByReportCodeAndCompanyId(String reportCode, Long companyId);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM TaxReportFormula t WHERE t.reportCode = :reportCode AND t.companyId = :companyId")
    void deleteByReportCodeAndCompanyId(@Param("reportCode") String reportCode, @Param("companyId") Long companyId);
}
