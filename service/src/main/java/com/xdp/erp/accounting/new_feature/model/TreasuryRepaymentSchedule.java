package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.lib.annotation.IdSnowflake;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "treasury_repayment_schedule")
@EqualsAndHashCode(callSuper = false)
public class TreasuryRepaymentSchedule extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    // FK hồ sơ vay
    private Long treasuryProfileId;

    // Kỳ thanh toán
    private Integer installmentNo;

    // Ngày bắt đầu kỳ tính lãi
    private Instant periodFrom;

    // Ngày kết thúc kỳ tính lãi
    private Instant periodTo;

    // Ngày hiệu lực
    private Instant effectiveDate;

    // Ngày thanh toán dự kiến
    private Instant paymentDate;

    // Số ngày tính lãi
    private Integer interestDays;

    // Loại lãi suất
    private Long interestType;

    // Phương pháp tính lãi
    private Long interestCalculationMethodId;

    // Lãi suất áp dụng (%/năm)
    private BigDecimal interestRate;

    // Base tính lãi
    // 360 / 365
    private Integer interestBaseDays;

    // Nợ gốc đầu kỳ
    private BigDecimal openingPrincipalBalance;

    // Gốc phải thu kỳ này
    private BigDecimal principalDue;

    // Lãi phải thu kỳ này
    private BigDecimal interestDue;

    // Phí phải thu
    private BigDecimal feeDue;

    // Phạt phải thu
    private BigDecimal penaltyDue;

    // Tổng phải thu
    private BigDecimal totalDue;

    // Đã thu
    private BigDecimal paidAmount;

    // Còn phải thu
    private BigDecimal remainingAmount;

    // Ngày thanh toán thực tế
    private Instant actualPaymentDate;

    // Danh sách chứng từ liên quan
    private String documentNumbers;

    // Trạng thái
    // PENDING / PARTIAL / PAID / OVERDUE / CANCELLED
    private String state;

    // Ghi chú
    private String description;
}
