package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.erp.accounting.new_feature.model.TreasuryProfile;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Hồ sơ vay gắn một hợp đồng — trả cho contract-service (tab "Hợp đồng tín dụng") qua
 * {@code GET /treasury-profile/by-contract/{contractId}}, thay cho việc contract-service đọc chéo schema.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContractLoanProfileDTO {
    private Long id;
    private String code;
    private String name;
    /** Giá trị khoản vay (bản tệ). */
    private BigDecimal loanAmount;
    /** Đã giải ngân thực tế (bản tệ) — cộng dồn khi duyệt phiếu giải ngân. */
    private BigDecimal disbursedAmount;
    private Integer treasuryProfileState;
    private Instant effectiveDate;

    public static ContractLoanProfileDTO of(TreasuryProfile p) {
        return ContractLoanProfileDTO.builder()
                .id(p.getId())
                .code(p.getCode())
                .name(p.getName())
                .loanAmount(p.getLoanAmountLcy())
                .disbursedAmount(p.getTotalDisbursedAmountLcy() == null ? BigDecimal.ZERO : p.getTotalDisbursedAmountLcy())
                .treasuryProfileState(p.getTreasuryProfileState())
                .effectiveDate(p.getEffectiveDate())
                .build();
    }
}
