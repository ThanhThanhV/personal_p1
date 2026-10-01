package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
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
public class TreasuryForecastDTO extends XDPBaseDTO {
    private Long id;

    // FK hồ sơ vay
    private Long treasuryProfileId;

    // Ma Ho so vay
    private String treasuryProfileCode;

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

    // Chi tiết các khoảng lãi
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
    private Instant actualPaymentDate;

    // Danh sách chứng từ liên quan
    private String documentNumbers;

    // Trạng thái
    // PENDING / PARTIAL / PAID / OVERDUE / CANCELLED
    private String state;

    // Ghi chú
    private String description;

    // So ngay qua han
    private Long overdueDays;

    // Ma giao dich goc
    private String principalCode;

    // id giao dich goc
    private Long principalId;

    // Trang thai phe duyet goc
    private Integer principalState;

    // Ma giao dich lai
    private String interestCode;

    // id giao dich lai
    private Long interestId;

    // Trang thai phe duyet lai
    private Integer interestState;

    // Co loi khi tao transaction hay khong
    private Boolean errorYn;
    // Trang thai dong bo khi tao transaction hang loat
    private String syncTransactionState;

}
