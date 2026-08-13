package com.xdp.erp.accounting.dto.audit;

import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GlSignFixResultDTO {
    private Long companyId;
    private Instant fromDate;
    private Instant toDate;
    private boolean dryRun;           // true = chỉ xem trước, KHÔNG ghi DB
    private Integer returnedLimit;

    private int candidateCount;       // tổng số dòng GlTransDetails đủ điều kiện fix (lệch dấu thuần túy)
    private int glDetailsUpdated;     // = candidateCount nếu dryRun=false đã chạy xong; 0 nếu dryRun=true
    private int offsettingItemsUpdated; // số dòng offsetting_account_item đã recompute theo

    private List<GlSignFixCandidateDTO> candidates; // đã cắt theo returnedLimit
}
