package com.xdp.erp.accounting.share.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

/**
 * Tham so tim but toan GL cac TK 621/622/627 theo khoang ngay (khong dung periodId - erp-accounting
 * loc theo postingDate trong khoang [fromDate,toDate] - toDate tinh ca bien, la 23:59:59 ngay cuoi ky).
 * Dung boi {@link com.xdp.erp.accounting.share.api.SharedGlCostEntryApi}.
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class GlCostEntrySearchShareDto implements Serializable {
    private Instant fromDate;
    private Instant toDate;
}
