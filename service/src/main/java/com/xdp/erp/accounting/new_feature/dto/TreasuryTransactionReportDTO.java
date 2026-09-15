package com.xdp.erp.accounting.new_feature.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@NoArgsConstructor
public class TreasuryTransactionReportDTO {
    private Long id;
    // Số chứng từ
    private String documentNumber;
    // Ngày chứng từ
    private Instant docDate;
    // Ngày hạch toán
    private Instant postingDate;

    // Hồ sơ vay/tiền gửi
    private Long treasuryProfileId;
    private String treasuryProfileCode;
    private String treasuryProfileName;

    // Loại vay: PRINCIPAL/INTEREST/FEE/PENALTY/DISBURSEMENT (xem Constants.TREASURY_TRANSACTION_TYPE)
    private String type;
    // Nhãn hiển thị "Gốc"/"Lãi" của type - set ở service, xem TreasuryTransactionService#toLoanTypeLabel
    private String typeLabel;

    // Ngân hàng
    private String bank;
    // Tài khoản ngân hàng
    private String bankAccount;

    // Kỳ thanh toán (yyyyMM) - suy ra từ postingDate, xem TreasuryTransactionService#toPaymentPeriod
    private String paymentPeriod;

    // Tổng tiền thanh toán (Tổng phải thu/trả kỳ này)
    private BigDecimal totalDue;
    // Tổng tiền gốc (Gốc phải thu kỳ này)
    private BigDecimal principalDue;
    // Tổng tiền lãi (Lãi phải thu kỳ này)
    private BigDecimal interestDue;

    // Diễn giải
    private String description;

    // Trạng thái: PENDING/PARTIAL/PAID/OVERDUE/CANCELLED (xem Constants.TREASURY_TRANSACTION_STATE)
    private String state;
    // Nhãn hiển thị Việt hoá của state - set ở service, xem TreasuryTransactionService#toStateLabel
    private String stateLabel;

    public TreasuryTransactionReportDTO(
            Long id, String documentNumber, Instant docDate, Instant postingDate,
            Long treasuryProfileId, String treasuryProfileCode, String treasuryProfileName,
            String type, String bank, String bankAccount,
            BigDecimal totalDue, BigDecimal principalDue, BigDecimal interestDue,
            String description, String state
    ) {
        this.id = id;
        this.documentNumber = documentNumber;
        this.docDate = docDate;
        this.postingDate = postingDate;
        this.treasuryProfileId = treasuryProfileId;
        this.treasuryProfileCode = treasuryProfileCode;
        this.treasuryProfileName = treasuryProfileName;
        this.type = type;
        this.bank = bank;
        this.bankAccount = bankAccount;
        this.totalDue = totalDue;
        this.principalDue = principalDue;
        this.interestDue = interestDue;
        this.description = description;
        this.state = state;
    }
}
