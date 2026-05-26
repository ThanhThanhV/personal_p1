package com.xdp.erp.accounting.new_feature.dto.filter;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.commons.collections.CollectionUtils;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TreasuryRepaymentScheduleFilter {

    private List<Long> treasuryProfileIds;
    private Long cid;
    private String uid;

    public void normalize() {
        if (CollectionUtils.isEmpty(treasuryProfileIds)) {
            treasuryProfileIds = null;
        }
    }
}
