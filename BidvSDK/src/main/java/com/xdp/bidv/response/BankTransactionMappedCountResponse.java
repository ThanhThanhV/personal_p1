package com.xdp.bidv.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Tổng số giao dịch ngân hàng đã / chưa liên kết với treasury_payment.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BankTransactionMappedCountResponse {
    // Tổng số giao dịch đã liên kết (treasuryPaymentId có giá trị)
    private Long totalMapped;
    // Tổng số giao dịch chưa liên kết (treasuryPaymentId = NULL)
    private Long totalUnmapped;
}
