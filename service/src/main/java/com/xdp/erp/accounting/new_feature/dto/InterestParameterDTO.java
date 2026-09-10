package com.xdp.erp.accounting.new_feature.dto;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;


import java.math.BigDecimal;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class InterestParameterDTO {

    // Phương pháp tính lãi
    private String method;

    // Số tiền gốc dùng để tính lãi
    private BigDecimal principal;

    // Lãi suất (% hoặc decimal tùy hệ thống)
    private BigDecimal rate;

    // Số ngày tính lãi
    private long days;

    // Số ngày cơ sở (365, 360, 366...) dùng cho quy ước tính lãi
    private Integer baseDays;

    // ---------------- Future use ----------------

    // Lãi suất tham chiếu (benchmark rate: SOFR, LIBOR, v.v.)
    private BigDecimal referenceRate;

    // Biên độ cộng thêm vào lãi suất tham chiếu (margin/spread)
    private BigDecimal marginRate;

    // Hệ số nhân áp dụng cho lãi quá hạn (penalty multiplier)
    private BigDecimal overdueMultiplier;

    // Quy ước đếm ngày (Actual/360, Actual/365, 30/360, ...)
    private String dayCountConvention;

    // Cách xác định cơ sở gốc để tính lãi (dư nợ, gốc ban đầu, v.v.)
    private String principalBasis;

    // Tần suất ghép lãi (nếu compound interest)
    private Integer compoundFrequency;

    // Lãi chưa trả cho compound
    private BigDecimal unpaidInterest;
}
