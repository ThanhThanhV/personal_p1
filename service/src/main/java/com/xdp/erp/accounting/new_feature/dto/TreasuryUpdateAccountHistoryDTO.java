package com.xdp.erp.accounting.new_feature.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Dòng phẳng TreasuryHeader x TreasuryDetails (chỉ các dòng TK tiền, đã duyệt), dùng làm nguồn "đúng"
 * để đối chiếu/rebuild {@link com.xdp.erp.accounting.new_feature.model.AccountTreasuryHistory}.
 * Mirror {@code ApUpdateAccountHistoryDTO}/{@code GlUpdateAccountHistoryDTO}.
 */
@Data
@SuperBuilder
@NoArgsConstructor
public class TreasuryUpdateAccountHistoryDTO {

    public TreasuryUpdateAccountHistoryDTO(Long headerId, Long companyId, String createBy, Long treasuryProfileId,
                                            Instant postingDate, Long periodId, Long itemId, Integer recordType,
                                            Long accountId, BigDecimal localAmount) {
        this.headerId = headerId;
        this.companyId = companyId;
        this.createBy = createBy;
        this.treasuryProfileId = treasuryProfileId;
        this.postingDate = postingDate;
        this.periodId = periodId;
        this.itemId = itemId;
        this.recordType = recordType;
        this.accountId = accountId;
        this.localAmount = localAmount;
    }

    private Long headerId;
    private Long companyId;
    private String createBy;
    private Long treasuryProfileId;
    private Instant postingDate;
    private Long periodId;

    private Long itemId;
    private Integer recordType;
    private Long accountId;
    private BigDecimal localAmount;
}
