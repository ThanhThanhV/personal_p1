package com.xdp.erp.accounting.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Hạn mức tín dụng của hợp đồng — contract-service {@code GET /contract/{id}/credit-facility}.
 * Kế toán CHỈ dùng {@link #totalLimit}; số đã giải ngân tự tính trong DB kế toán (ContractCreditGuard)
 * để cùng transaction với lần ghi giải ngân.
 */
@AllArgsConstructor
@NoArgsConstructor
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class EContractCreditFacilityDTO {
    private Long contractId;
    private String contractCode;
    private boolean creditContract;
    private Integer status;
    /** true = hợp đồng Phê duyệt (1) / Hoàn thành ký (9) — contract-service quyết định, kế toán chỉ đọc cờ. */
    private boolean selectableForLoan;
    private Instant effectiveDate;
    private Instant expiryDate;
    /** Tổng hạn mức tín dụng = Σ thành tiền hàng hoá/dịch vụ của hợp đồng. */
    private BigDecimal totalLimit;
}
