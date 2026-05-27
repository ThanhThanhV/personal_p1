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

    // Loại lãi suất
    // FIXED / FLOATING / PENALTY
    @NotNull(message = "Loại lãi suất không được để trống")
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
            inclusive = true,
            message = "Lãi suất không được vượt quá 100"
    )
    @Digits(
            integer = 3,
            fraction = 4,
            message = "Định dạng lãi suất không hợp lệ"
    )
    private BigDecimal interestRate;

    // Phương pháp tính lãi
    // SIMPLE / REDUCING / COMPOUND
    @NotNull(message = "Phương pháp tính lãi không được để trống")
    private Long interestCalculationMethod;

    // Diễn giải
    @Size(
            max = 255,
            message = "Diễn giải không được vượt quá 255 ký tự"
    )
    private String description;

    // ACTIVE / INACTIVE
    private String state;
}
