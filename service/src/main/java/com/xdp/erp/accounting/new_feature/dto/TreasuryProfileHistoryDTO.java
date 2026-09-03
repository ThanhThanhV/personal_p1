package com.xdp.erp.accounting.new_feature.dto;


import com.xdp.md.sdk.dto.BaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;

import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;



@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor

public class TreasuryProfileHistoryDTO extends BaseDTO {

    private TreasuryProfileHistorySnapshot snapshot;

    private TreasuryHistoryChangeData dataChanges;

    private Long version;

}
