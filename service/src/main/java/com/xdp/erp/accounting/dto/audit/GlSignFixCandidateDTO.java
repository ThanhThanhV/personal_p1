package com.xdp.erp.accounting.dto.audit;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Một dòng GlTransDetails cần đảo dấu lại cho khớp dòng ApTransDetails/ArTransDetails nguồn
 * (cùng account + recordType, cùng header document_number + period). Chỉ những dòng lệch dấu
 * THUẦN TÚY (abs(gl) = abs(source)) mới nằm trong danh sách này — lệch cả số tiền thì KHÔNG,
 * để tránh script fix đụng vào trường hợp khác chưa rõ nguyên nhân.
 */
@Data
@NoArgsConstructor
public class GlSignFixCandidateDTO {
    private String sourceModule;      // "AP" | "AR"
    private Long sourceDetailId;
    private BigDecimal sourceLocalAmount;

    private Long glTransHeaderId;
    private String documentNumber;
    private Instant postingDate;
    private Long glDetailId;
    private Integer recordType;
    private BigDecimal glLocalAmountCurrent;
    private BigDecimal glTransactionAmountCurrent;

    public GlSignFixCandidateDTO(String sourceModule, Long sourceDetailId, BigDecimal sourceLocalAmount,
                                  Long glTransHeaderId, String documentNumber, Instant postingDate,
                                  Long glDetailId, Integer recordType,
                                  BigDecimal glLocalAmountCurrent, BigDecimal glTransactionAmountCurrent) {
        this.sourceModule = sourceModule;
        this.sourceDetailId = sourceDetailId;
        this.sourceLocalAmount = sourceLocalAmount;
        this.glTransHeaderId = glTransHeaderId;
        this.documentNumber = documentNumber;
        this.postingDate = postingDate;
        this.glDetailId = glDetailId;
        this.recordType = recordType;
        this.glLocalAmountCurrent = glLocalAmountCurrent;
        this.glTransactionAmountCurrent = glTransactionAmountCurrent;
    }

    public BigDecimal getGlLocalAmountAfterFix() {
        return glLocalAmountCurrent == null ? null : glLocalAmountCurrent.negate();
    }

    public BigDecimal getGlTransactionAmountAfterFix() {
        return glTransactionAmountCurrent == null ? null : glTransactionAmountCurrent.negate();
    }
}
