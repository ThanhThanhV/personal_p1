package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class TreasuryInterestDTO extends XDPBaseDTO {

    private Long id;

    // FK hồ sơ vay
    private Long treasuryProfileId;

    // Ngày hiệu lực
    @NotNull
    private Instant effectiveDate;

    @NotNull
    private Long interestType;
    @NotNull
    private String interestTypeCode;

    // Lãi suất
    @NotNull
    private BigDecimal interestRate;

    private BigDecimal overdueInterestRate;

    // Phương pháp tính lãi
    // SIMPLE / REDUCING / COMPOUND
    @NotNull
    private Long interestCalculationMethod;
    @NotNull
    private String calcMethodCode;


    private String description;

    // ACTIVE / INACTIVE
    @NotNull
    private String state;

    // Lãi suất tham chiếu (benchmark rate như SOFR, policy rate...)
    private BigDecimal referenceRate;

    // Biên độ cộng thêm vào lãi suất tham chiếu (spread/margin)
    private BigDecimal marginRate;

    // Hệ số nhân lãi phạt khi quá hạn
    private BigDecimal overdueMultiplier;

    // Quy ước đếm ngày tính lãi
    // VD: ACTUAL_360, ACTUAL_365, 30_360...
    private String dayCountConvention;

    // Cơ sở tính gốc để áp lãi
    // VD: OUTSTANDING_PRINCIPAL / ORIGINAL_PRINCIPAL...
    private String principalBasis;

    // Tần suất ghép lãi (compound)
    // VD: 1 = yearly, 12 = monthly, 4 = quarterly...
    private Integer compoundFrequency;
}
