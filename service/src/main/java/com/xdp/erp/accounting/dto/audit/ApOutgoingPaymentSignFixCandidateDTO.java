package com.xdp.erp.accounting.dto.audit;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Một dòng ApTransDetails của chứng từ thanh toán nhà cung cấp (ApTransHeader.apDocType=3,
 * postingType=1 - hạch toán bình thường) đang SAI DẤU: hoặc là dòng Nợ (recordType=1) đang âm
 * (phải &gt;=0), hoặc là dòng Có (recordType=2) tương ứng trong CÙNG chứng từ đang dương (phải
 * &lt;=0) — hệ quả của việc cả chứng từ bị đảo dấu. Chỉ những chứng từ có ít nhất 1 dòng Nợ sai
 * dấu mới được liệt kê (xem ApTransDetailsRepo#findOutgoingPaymentSignFixCandidates).
 */
@Data
@NoArgsConstructor
public class ApOutgoingPaymentSignFixCandidateDTO {
    private Long apDetailId;
    private Long apTransHeaderId;
    private String documentNumber;
    private Long periodId;
    private Integer transStage;       // 3 = approved -> đã có GL, cần chạy tiếp fix-gl-sign
    private Integer recordType;       // 1 = Nợ (đang âm sai), 2 = Có (đang dương sai)
    private BigDecimal localAmountCurrent;
    private BigDecimal baseAmountCurrent;

    public ApOutgoingPaymentSignFixCandidateDTO(Long apDetailId, Long apTransHeaderId, String documentNumber,
                                                 Long periodId, Integer transStage, Integer recordType,
                                                 BigDecimal localAmountCurrent, BigDecimal baseAmountCurrent) {
        this.apDetailId = apDetailId;
        this.apTransHeaderId = apTransHeaderId;
        this.documentNumber = documentNumber;
        this.periodId = periodId;
        this.transStage = transStage;
        this.recordType = recordType;
        this.localAmountCurrent = localAmountCurrent;
        this.baseAmountCurrent = baseAmountCurrent;
    }

    public BigDecimal getLocalAmountAfterFix() {
        return localAmountCurrent == null ? null : localAmountCurrent.negate();
    }

    public BigDecimal getBaseAmountAfterFix() {
        return baseAmountCurrent == null ? null : baseAmountCurrent.negate();
    }
}
