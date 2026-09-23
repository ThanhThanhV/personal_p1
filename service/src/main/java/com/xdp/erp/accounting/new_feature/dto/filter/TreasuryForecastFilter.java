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
public class TreasuryForecastFilter {

    private List<Long> profileIds;
    private Instant periodFrom;
    private Instant periodTo;
    private Long cid;
    private String uid;
    private String keyword;
    private Boolean existingTransaction;

    public void normalize() {
        if (CollectionUtils.isEmpty(profileIds)) {
            profileIds = null;
        }

        if(keyword != null && keyword.isEmpty()){
            keyword = null;
        }
    }
}
