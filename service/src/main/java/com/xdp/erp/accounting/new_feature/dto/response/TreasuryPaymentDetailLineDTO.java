package com.xdp.erp.accounting.new_feature.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TreasuryPaymentDetailLineDTO {
    // Hồ sơ vay/tiền gửi - khoá nhóm, FE dựa vào field này (+ thứ tự trả về) để gom nhóm hiển thị
    private Long treasuryProfileId;
    private String treasuryProfileCode;
    private String treasuryProfileName;

    // Chứng từ TreasuryPayment tương ứng
    private Long treasuryPaymentId;
    private Integer treasuryType;

    // Số chứng từ - rỗng ở 3 dòng tổng hợp (đầu kỳ/phát sinh/cuối kỳ)
    private String documentNumber;
    // Ngày hạch toán - null ở 3 dòng tổng hợp
    private Instant postingDate;
    // Mã đối tượng (đối tượng vay của hồ sơ - xem AccountTreasuryHistoryService#resolvePartner)
    private String objectCode;
    // Tên đối tượng
    private String objectName;
    // Diễn giải - ở dòng chứng từ là diễn giải thật; ở 3 dòng tổng hợp là mã loại dòng, xem
    // ConstantsAccounting.TRANSACTION_PERIOD ("1"/"2"/"3")
    private String description;
    // Tài khoản (TK tiền phát sinh)
    private String accountCode;
    // Tài khoản đối ứng
    private String counterAccountCode;
    // Nợ
    private BigDecimal debitAmount;
    // Có
    private BigDecimal creditAmount;
}
