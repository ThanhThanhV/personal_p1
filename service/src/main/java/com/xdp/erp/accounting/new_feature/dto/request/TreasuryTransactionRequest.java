package com.xdp.erp.accounting.new_feature.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TreasuryTransactionRequest {
    private List<Long> paymentIds;
    private List<Long> profileIds;
    private List<String> states;
    private List<String> types;
}
