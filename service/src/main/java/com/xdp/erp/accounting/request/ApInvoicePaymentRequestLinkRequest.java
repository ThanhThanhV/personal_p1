package com.xdp.erp.accounting.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Lưu liên kết hoá đơn - đề nghị thanh toán sau khi eoffice tạo đề nghị và trả về id.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApInvoicePaymentRequestLinkRequest {

    // advance_payment.id bên eoffice
    private Long paymentRequestId;
    private String paymentRequestCode;
    // Mặc định PAY_SUPPLIER
    private String paymentRequestType;
    // 1 = phiếu chi, 3 = giấy báo nợ
    private Integer treasuryType;

    private List<Item> items;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Item {
        // ap_trans_details.id (itemId trong invoices-to-pay)
        private Long itemId;
        // Số tiền đề nghị cho hoá đơn (nguyên tệ)
        private BigDecimal amount;
    }
}
