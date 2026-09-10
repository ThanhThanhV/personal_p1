package com.xdp.erp.accounting.new_feature.strategy;

import com.xdp.erp.accounting.model.ApTransHeader;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.new_feature.dto.CashflowForecastItemDTO;
import com.xdp.md.sdk.dto.erp.CashflowTypeDTO;
import com.xdp.md.sdk.dto.erp.TransactionTypeDTO;
import com.xdp.md.sdk.enums.ForecastingMethod;

import java.time.Instant;
import java.util.List;

public interface ForecastDataProviderStrategy {

    boolean supports(ForecastingMethod method);

    List<CashflowForecastItemDTO> collectForecastItems(
            Long companyId,
            String uid,
            Instant startDate,
            Instant endDate,
            CashflowTypeDTO cashflowType,
            List<TransactionTypeDTO> mappedTransactionTypes
    );

    default List<CashflowForecastItemDTO> collectForecastItems(
            Long companyId,
            String uid,
            Instant startDate,
            Instant endDate,
            CashflowTypeDTO cashflowType,
            List<TransactionTypeDTO> mappedTransactionTypes,
            List<ApTransHeader> apInvoices,
            List<ArTransHeader> arInvoices
    ) {
        return collectForecastItems(companyId, uid, startDate, endDate, cashflowType, mappedTransactionTypes);
    }
}
