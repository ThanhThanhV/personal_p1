package com.xdp.erp.accounting.new_feature.dto;


import lombok.AllArgsConstructor;
import lombok.Data;

import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;



@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor

public class TreasuryProfileHistoryDTO  {

    private TreasuryProfileHistorySnapshot snapshot;

    private TreasuryHistoryChangeData dataChanges;

}
