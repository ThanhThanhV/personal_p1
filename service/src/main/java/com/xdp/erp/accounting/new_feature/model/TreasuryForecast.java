package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.new_feature.dto.TreasuryForecastDTO;
import com.xdp.lib.annotation.IdSnowflake;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "treasury_forecast")
@EqualsAndHashCode(callSuper = false)
public class TreasuryForecast extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    // FK hồ sơ vay
    private Long treasuryProfileId;

    // Kỳ thanh toán
    private Integer installmentNo;

    // Ngày bắt đầu kỳ tính lãi
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant periodFrom;

    // Ngày kết thúc kỳ tính lãi
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant periodTo;

    // Ngày hiệu lực
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant effectiveDate;

    // Ngày thanh toán dự kiến
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant paymentDate;

    // Số ngày tính lãi
    private Integer interestDays;

    // Loại lãi suất
    private Long interestType;

    // Phương pháp tính lãi
    private Long interestCalculationMethodId;

    // Chi tiết các khoảng lãi
    @Column(columnDefinition = "jsonb")
    private String interestCalculationDetail;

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
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant actualPaymentDate;

    // Danh sách chứng từ liên quan
    private String documentNumbers;

    // Trạng thái
    // PENDING / PARTIAL / PAID / OVERDUE / CANCELLED
    private String state;

    // So ngay qua han
    private Long overdueDays;

    // Ghi chú
    private String description;

    private String syncTransactionState;

    public static TreasuryForecastDTO toDTO(TreasuryForecast entity) {

        return TreasuryForecastDTO.builder()
                .id(entity.getId())
                .treasuryProfileId(entity.getTreasuryProfileId())
                .installmentNo(entity.getInstallmentNo())
                .periodFrom(entity.getPeriodFrom())
                .periodTo(entity.getPeriodTo())
                .effectiveDate(entity.getEffectiveDate())
                .paymentDate(entity.getPaymentDate())
                .interestDays(entity.getInterestDays())
                .interestType(entity.getInterestType())
                .interestCalculationMethodId(entity.getInterestCalculationMethodId())
                .interestCalculationDetail(entity.getInterestCalculationDetail())
                .interestBaseDays(entity.getInterestBaseDays())
                .openingPrincipalBalance(entity.getOpeningPrincipalBalance())
                .principalDue(entity.getPrincipalDue())
                .interestDue(entity.getInterestDue())
                .feeDue(entity.getFeeDue())
                .penaltyDue(entity.getPenaltyDue())
                .totalDue(entity.getTotalDue())
                .paidAmount(entity.getPaidAmount())
                .remainingAmount(entity.getRemainingAmount())
                .actualPaymentDate(entity.getActualPaymentDate())
                .documentNumbers(entity.getDocumentNumbers())
                .syncTransactionState(entity.getSyncTransactionState())
                .state(entity.getState())
                .overdueDays(entity.getOverdueDays())
                .description(entity.getDescription())
                .build();
    }

    public static List<TreasuryForecastDTO> toListDTO(List<TreasuryForecast> entities) {
        return entities.stream().map(TreasuryForecast::toDTO).toList();
    }
}
