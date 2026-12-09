package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.TaxReportItem;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TaxReportItemRepo extends BaseRepo<TaxReportItem, Long> {

    List<TaxReportItem> findByReportCodeAndCompanyIdOrderBySortOrderAsc(String reportCode, Long companyId);

    List<TaxReportItem> findByReportCodeAndCompanyIdAndTabCodeOrderBySortOrderAsc(String reportCode, Long companyId, String tabCode);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM TaxReportItem t WHERE t.reportCode = :reportCode AND t.companyId = :companyId")
    void deleteByReportCodeAndCompanyId(@Param("reportCode") String reportCode, @Param("companyId") Long companyId);
}
