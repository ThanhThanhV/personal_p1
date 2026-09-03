package com.xdp.erp.accounting.new_feature.repo;

import com.xdp.erp.accounting.new_feature.dto.request.CashflowForecastFilterReq;
import com.xdp.erp.accounting.new_feature.model.CashflowForecastHeader;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CashflowForecastHeaderRepoCustom {

    Page<CashflowForecastHeader> search(CashflowForecastFilterReq filter, Pageable pageable);
}
