package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.erp.accounting.new_feature.model.TreasuryInterest;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
public class InterestProcessResult {

    private List<TreasuryInterest> interests;

    private List<TreasuryHistoryChangeDTO> changes;
}
