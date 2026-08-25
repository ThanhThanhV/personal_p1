package com.xdp.erp.accounting.dto.trialBalance;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Số tiền CÓ DẤU của 1 dòng ApTransDetails, gắn với documentNumber của header (lấy qua JOIN,
 * không dùng field denormalize ApTransDetails.documentNumberHeader vì field đó không đảm bảo luôn
 * được đồng bộ). Dùng để hiển thị đúng dấu (kể cả trường hợp "hạch toán âm") trên báo cáo, thay vì
 * lấy abs() từ OffsettingAccountItem.
 */
@Data
@NoArgsConstructor
public class ApSignedAmountDTO {
    private String documentNumber;
    private Long accountId;
    private Integer recordType;
    private BigDecimal localAmount;

    public ApSignedAmountDTO(String documentNumber, Long accountId, Integer recordType, BigDecimal localAmount) {
        this.documentNumber = documentNumber;
        this.accountId = accountId;
        this.recordType = recordType;
        this.localAmount = localAmount;
    }

    public String key() {
        return documentNumber + "|" + accountId + "|" + recordType;
    }
}
