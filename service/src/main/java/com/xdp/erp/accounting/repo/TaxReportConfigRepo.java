package com.xdp.erp.accounting.repo;

import com.xdp.erp.accounting.model.TaxReportConfig;
import com.xdp.lib.repo.BaseRepo;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TaxReportConfigRepo extends BaseRepo<TaxReportConfig, Long> {

    Optional<TaxReportConfig> findByReportCodeAndCompanyId(String reportCode, Long companyId);

    List<TaxReportConfig> findAllByCompanyIdAndStatusOrderByReportCodeAsc(Long companyId, Integer status);
}
