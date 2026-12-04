package com.xdp.erp.accounting.new_feature.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class TreasuryPaymentDetailRawDTO {
    private Long treasuryHeaderId;

    // Hồ sơ vay/tiền gửi
    private Long treasuryProfileId;
    private String treasuryProfileCode;
    private String treasuryProfileName;
    // Loại vay/cho vay (đi vay:0 / cho vay:1) - dùng xác định đối tượng vay, xem
    // AccountTreasuryHistoryService#resolvePartner
    private Integer treasuryType;
    private Long borrowerId;
    private Long lenderId;

    // Chứng từ
    private String documentNumber;
    private Instant postingDate;
    private Long periodId;

    // Dòng chi tiết trên TK tiền
    private Long accountId;
    private Integer recordType; // 1: nợ, 2: có
    private BigDecimal localAmount;
    private String description;

    // Thông tin bổ sung phục vụ xác định đối tượng theo phiếu
    private Long contractId;
    private Long headerVendorId;
    private Long disbursementVendorId;
    private Long headerCustomerId;
    private Long detailVendorId;
}
