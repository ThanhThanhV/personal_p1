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
    @NotNull(message = "Ngày hiệu lực không được để trống")
    private Instant effectiveDate;

    private Long interestType;

    // Lãi suất
    @NotNull(message = "Lãi suất không được để trống")
    @DecimalMin(
            value = "0.0",
            inclusive = false,
            message = "Lãi suất phải lớn hơn 0"
    )
    @DecimalMax(
            value = "100.0",
            message = "Lãi suất không được vượt quá 100"
    )
    @Digits(
            integer = 3,
            fraction = 4,
            message = "Định dạng lãi suất không hợp lệ"
    )
    private BigDecimal interestRate;

    @NotNull(message = "Lãi suất không được để trống")
    @DecimalMin(
            value = "0.0",
            inclusive = false,
            message = "Lãi suất phải lớn hơn 0"
    )
    @DecimalMax(
            value = "100.0",
            message = "Lãi suất không được vượt quá 100"
    )
    @Digits(
            integer = 3,
            fraction = 4,
            message = "Định dạng lãi suất không hợp lệ"
    )
    private BigDecimal overdueInterestRate;

    // Phương pháp tính lãi
    // SIMPLE / REDUCING / COMPOUND
    @NotNull(message = "Phương pháp tính lãi không được để trống")
    private Long interestCalculationMethod;

    private String description;

    // ACTIVE / INACTIVE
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
