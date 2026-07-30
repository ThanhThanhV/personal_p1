package com.xdp.erp.accounting.new_feature.dto.filter;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.commons.collections.CollectionUtils;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TreasuryTransactionFilter {

    private String search;

    private Long forecastId;

    private String treasuryProfileCode;

    private Long productTypeId;

    private Long cashFlowTypeId;

    private List<Long> currencyIds;

    private List<Integer> treasuryTypes;

    private List<String> states;

    private Long paymentMethod;

    private Long transactionTypeId;

    private Instant postingDateFrom;

    private Instant postingDateTo;

    private Instant docDateFrom;

    private Instant docDateTo;

    private Instant periodFrom;

    private Instant periodTo;

    private String documentNumber;

    private String description;

    private Long cid;

    private String uid;

    public void normalize() {
        if (CollectionUtils.isEmpty(states)) {
            states = null;
        }
        if (CollectionUtils.isEmpty(treasuryTypes)) {
            states = null;
        }
        if (CollectionUtils.isEmpty(currencyIds)) {
            states = null;
        }
    }
}
