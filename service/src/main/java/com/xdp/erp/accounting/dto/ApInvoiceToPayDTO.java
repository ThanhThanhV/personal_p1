package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Một hoá đơn (dòng công nợ phải trả) còn phải thanh toán. Số tiền là số dương.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApInvoiceToPayDTO {

    public static final String STATUS_UNPAID = "UNPAID";
    public static final String STATUS_PARTIAL = "PARTIAL";

    // Dòng công nợ (ap_trans_details.id) - dùng làm referenceItemId khi tạo chứng từ thanh toán
    private Long itemId;
    private Long apHeaderId;
    private Integer apDocType;
    private String documentNumber;
    private Long invoiceId;
    private String invoiceNumber;
    // Ngày hoá đơn: ngày trên hoá đơn, không có thì lấy ngày chứng từ
    private Instant invoiceDate;
    private Instant docDate;
    private Instant postingDate;
    private Instant dueDate;
    private String description;

    private Long vendorId;
    private Long accountId;
    private String accountCode;
    private String accountName;
    private Long currencyId;
    private Long exchangeRateId;
    private BigDecimal exchangeRate;

    // Nguyên tệ
    private BigDecimal totalAmount;
    private BigDecimal paidAmount;
    private BigDecimal remainingAmount;

    // Quy đổi
    private BigDecimal totalLocalAmount;
    private BigDecimal paidLocalAmount;
    private BigDecimal remainingLocalAmount;

    // UNPAID / PARTIAL
    private String paymentStatus;
    // Đã quá hạn so với hôm nay
    private Boolean overdue;

    // Các đề nghị thanh toán (eoffice) đã gắn với hoá đơn và tổng số tiền đã đề nghị
    private List<PaymentRequestRef> paymentRequests;
    private BigDecimal requestedAmount;
    // Phần đã đề nghị nhưng chưa được thanh toán
    private BigDecimal pendingRequestedAmount;
    // Số còn có thể đề nghị = còn phải thanh toán - đã đề nghị chưa thanh toán (mặc định số tiền đề nghị)
    private BigDecimal availableAmount;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PaymentRequestRef {
        private Long paymentRequestId;
        private String paymentRequestCode;
        private String paymentRequestType;
        private BigDecimal amount;
        private Integer paymentRequestStatus;
    }
}
