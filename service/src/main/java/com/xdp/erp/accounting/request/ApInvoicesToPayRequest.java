package com.xdp.erp.accounting.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * Bộ lọc màn "Danh sách hoá đơn cần thanh toán". Mọi trường đều không bắt buộc.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApInvoicesToPayRequest {

    // Nhà cung cấp; trống = tất cả
    private List<Long> vendorIds;

    // Tài khoản công nợ; trống = mọi tài khoản công nợ NCC
    private List<Long> accountIds;

    // Loại tiền; trống = tất cả
    private Long currencyId;

    // Ngày chứng từ (hoá đơn)
    private Instant fromDate;
    private Instant toDate;

    // Ngày đến hạn
    private Instant dueFromDate;
    private Instant dueToDate;

    // Tìm theo số chứng từ, số hoá đơn, diễn giải
    private String keyword;

    // UNPAID = chưa thanh toán, PARTIAL = thanh toán một phần; trống = cả hai
    private String paymentStatus;

    // true = hiện cả hoá đơn đã được đề nghị thanh toán đủ số còn phải trả (mặc định ẩn)
    private Boolean includeFullyRequested;
}
