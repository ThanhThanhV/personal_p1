package com.xdp.erp.accounting.new_feature.dto.filter;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TreasuryTransactionFilter {

    private String search;

    private Long forecastId;

    private String treasuryProfileCode;

    private String productType;

    private Long currencyId;

    private Integer treasuryType;

    private Long paymentMethod;

    private Long transactionTypeId;

    private Instant postingDateFrom;

    private Instant postingDateTo;

    private Instant docDateFrom;

    private Instant docDateTo;

    private Long cid;

    private String uid;

    public void normalize() {}
}
