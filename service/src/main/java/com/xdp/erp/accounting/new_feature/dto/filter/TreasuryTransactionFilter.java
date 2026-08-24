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
public class TreasuryTransactionFilter {

    private String keyword;

    private Long forecastId;

    private String treasuryProfileCode;

    private Long productTypeId;

    private Long cashFlowTypeId;

    private List<Long> currencyIds;

    private List<Integer> treasuryTypes;

    private List<String> states;

    private Long paymentMethod;

    private Long transactionTypeId;

    private Instant postingDateFrom;

    private Instant postingDateTo;

    private Instant docDateFrom;

    private Instant docDateTo;

    private Instant periodFrom;

    private Instant periodTo;

    private String documentNumber;

    private String description;

    private Long cid;

    private String uid;

    private List<Integer> treasuryTransactionStates;

    public void normalize() {

        if (keyword == null || keyword.trim().isEmpty()) {
            keyword = "#";
        }

        if (treasuryTransactionStates == null || treasuryTransactionStates.isEmpty()) {
            treasuryTransactionStates = List.of(Constants.WORKFLOW_STATUS.draft.v(),
                    Constants.WORKFLOW_STATUS.waiting.v(),
                    Constants.WORKFLOW_STATUS.approved.v(),
                    Constants.WORKFLOW_STATUS.reject.v());

        }
    }
}
