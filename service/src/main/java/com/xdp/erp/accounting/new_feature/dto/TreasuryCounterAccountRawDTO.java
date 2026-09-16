package com.xdp.erp.accounting.new_feature.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class TreasuryCounterAccountRawDTO {
    private Long treasuryHeaderId;
    private Long accountId;
}
