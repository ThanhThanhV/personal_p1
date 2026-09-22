package com.xdp.erp.accounting.new_feature.strategy;

import com.xdp.erp.accounting.new_feature.dto.CashflowForecastItemDTO;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;

import java.time.Instant;
import java.util.List;

@FunctionalInterface
public interface ForecastDataProviderStrategy {

    List<CashflowForecastItemDTO> collectForecastItems(
            Long companyId,
            String uid,
            Instant startDate,
            Instant endDate,
            CashflowTypeDTO cashflowType
    );
}
