package com.xdp.erp.accounting.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ApListByTypeRequest {

    private List<Long> vendorIds;

    private List<Long> customerIds;

    private List<Long> accountIds;

    private Long currencyId;

    private Instant fromDate; //theo postingDate

    private Instant toDate;  //theo postingDate

    private String keyword; // loc theo document_number và description

    private BigDecimal maxAmount;

    public Long getCurrencyId() {
        return currencyId == null ? 0L : currencyId;
    }
}
