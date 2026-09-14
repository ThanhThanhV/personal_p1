package com.xdp.erp.accounting.new_feature.dto.filter;

import com.xdp.erp.accounting.utils.Constants;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TreasuryHeaderFilter {

    private String keyword;

    private List<Integer> transactionStages;

    private Instant startDate;

    private Instant endDate;

    private List<Integer> transDocTypes;

    public void normalize() {

        if (keyword== null || keyword.isEmpty()) {
            keyword = "#";
        }

        if (transactionStages == null || transactionStages.isEmpty()) {
            transactionStages = List.of(Constants.WORKFLOW_STATUS.draft.v(),
                    Constants.WORKFLOW_STATUS.waiting.v(),
                    Constants.WORKFLOW_STATUS.approved.v(),
                    Constants.WORKFLOW_STATUS.reject.v());

        }
    }
}
