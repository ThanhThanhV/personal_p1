package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import com.xdp.lib.annotation.IdSnowflake;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

/**
 * Liên kết hoá đơn NCC (dòng công nợ phải trả) với đề nghị thanh toán tạo bên eoffice (advance_payment).
 * Một hoá đơn có thể nằm trong nhiều đề nghị (đề nghị từng phần), một đề nghị gồm nhiều hoá đơn.
 */
@Entity
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
@Table(name = "ap_invoice_payment_request", indexes = {
        @Index(name = "idx_ap_inv_pay_req_item", columnList = "company_id, item_id"),
        @Index(name = "idx_ap_inv_pay_req_request", columnList = "company_id, payment_request_id")
})
public class ApInvoicePaymentRequest extends XDPBasePersistModel<Long> {

    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    // Dòng công nợ phải trả (ap_trans_details.id)
    @Column(name = "item_id")
    private Long itemId;

    // Chứng từ hoá đơn (ap_trans_header.id)
    @Column(name = "ap_header_id")
    private Long apHeaderId;

    @Column(name = "vendor_id")
    private Long vendorId;

    @Column(name = "currency_id")
    private Long currencyId;

    // Đề nghị thanh toán bên eoffice (advance_payment.id / code / type)
    @Column(name = "payment_request_id")
    private Long paymentRequestId;

    @Column(name = "payment_request_code", length = 100)
    private String paymentRequestCode;

    @Column(name = "payment_request_type", length = 50)
    private String paymentRequestType;

    // Số tiền đề nghị cho hoá đơn này (nguyên tệ)
    @Column(name = "amount", precision = 30, scale = 6)
    private BigDecimal amount;

    // Số đã thanh toán của hoá đơn tại lúc tạo đề nghị: phần thanh toán phát sinh sau mốc này coi là trả cho đề nghị
    @Column(name = "paid_amount_at_link", precision = 30, scale = 6)
    private BigDecimal paidAmountAtLink;

    // Trạng thái đề nghị bên eoffice (5 mới, 2 chờ duyệt, 1 đã duyệt, 3 từ chối, 4 huỷ) - cập nhật qua Kafka
    @Column(name = "payment_request_status")
    private Integer paymentRequestStatus;

    // Vỏ chứng từ khi tạo thanh toán: 1 = phiếu chi, 3 = giấy báo nợ (treasury_payment.treasuryType)
    @Column(name = "treasury_type")
    private Integer treasuryType;

    // Chứng từ đã tạo từ đề nghị qua process-create (chống tạo trùng)
    @Column(name = "ap_payment_header_id")
    private Long apPaymentHeaderId;

    @Column(name = "treasury_payment_id")
    private Long treasuryPaymentId;
}
