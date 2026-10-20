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
    // state phe duyet
    private List<Integer> treasuryTransactionStates;
    // state biz
    private List<String> states;
    // Loai vay
    private List<String> types;
    // Doi tuong
    private Long objectId;
    // Ky thanh toan
    private Instant periodFrom;
    private Instant periodTo;

    private Long cid;
    private String uid;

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

        if(states == null || states.isEmpty()){
            states = List.of(Constants.TREASURY_TRANSACTION_STATE.pending.v(),
                    Constants.TREASURY_TRANSACTION_STATE.paid.v(),
                    Constants.TREASURY_TRANSACTION_STATE.partial.v(),
                    Constants.TREASURY_TRANSACTION_STATE.overdue.v(),
                    Constants.TREASURY_TRANSACTION_STATE.cancelled.v());
        }

        if(types == null || types.isEmpty()) {
            types = List.of(Constants.TREASURY_TRANSACTION_TYPE.principal.v(),
                    Constants.TREASURY_TRANSACTION_TYPE.interest.v(),
                    Constants.TREASURY_TRANSACTION_TYPE.penalty.v(),
                    Constants.TREASURY_TRANSACTION_TYPE.disbursement.v(),
                    Constants.TREASURY_TRANSACTION_TYPE.fee.v());
        }
    }
}
