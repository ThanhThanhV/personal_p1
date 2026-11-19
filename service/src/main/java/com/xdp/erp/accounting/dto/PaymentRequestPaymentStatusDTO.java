package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Trạng thái tạo chứng từ thanh toán của một đề nghị thanh toán (eoffice advance_payment),
 * dùng cho nút "Tạo thanh toán" ở danh sách đề nghị đã phê duyệt.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentRequestPaymentStatusDTO {

    private Long paymentRequestId;
    private String paymentRequestCode;
    // 1 = phiếu chi, 3 = giấy báo nợ
    private Integer treasuryType;
    private Integer invoiceCount;
    // Tổng số tiền đề nghị (nguyên tệ)
    private BigDecimal totalAmount;

    // Đã có chứng từ thanh toán còn hiệu lực (chưa bị xoá / huỷ)
    private Boolean created;
    // Được bấm "Tạo thanh toán" (process-create)
    private Boolean canCreate;
    // Lý do không tạo được (khi canCreate = false và created = false)
    private String reason;

    // Chứng từ AP thanh toán NCC đã tạo; transStage: 1 nháp, 2 chờ duyệt, 3 đã duyệt, 4 từ chối
    private Long apPaymentHeaderId;
    private String apDocumentNumber;
    private Integer apTransStage;

    // Vỏ phiếu chi / giấy báo nợ (treasury_payment); transactionStage cùng ý nghĩa trạng thái
    private Long treasuryPaymentId;
    private String treasuryDocumentNumber;
    private Integer treasuryTransactionStage;
}
