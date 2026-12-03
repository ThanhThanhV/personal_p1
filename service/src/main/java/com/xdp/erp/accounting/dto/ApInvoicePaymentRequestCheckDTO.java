package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Kết quả kiểm tra trước khi tạo đề nghị thanh toán, để màn hoá đơn cần thanh toán hiện popup xem trước.
 * Các dòng được nhóm theo nhà cung cấp + loại tiền: mỗi nhóm hợp lệ sẽ thành một đề nghị bên eoffice.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApInvoicePaymentRequestCheckDTO {

    /** true khi mọi dòng đều hợp lệ. */
    private boolean valid;
    private int totalCount;
    private int validCount;
    private int invalidCount;
    /** Tổng số tiền đề nghị của các dòng gửi lên. */
    private BigDecimal totalAmount;
    /** Số đề nghị sẽ được tạo (= số nhóm). */
    private int requestCount;

    private List<Group> groups;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Group {
        /** null với nhóm các dòng không xác định được hoá đơn (không tồn tại / bị lặp / thiếu id). */
        private Long vendorId;
        private String vendorCode;
        private String vendorName;
        private Long currencyId;
        /** true khi mọi dòng của nhóm hợp lệ. */
        private boolean valid;
        private int itemCount;
        private BigDecimal amount;
        private List<Line> items;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Line {
        private Long itemId;
        private Long apHeaderId;
        private String documentNumber;
        private String description;
        /** Số tiền đề nghị gửi lên. */
        private BigDecimal amount;
        /** Số còn có thể đề nghị của cả hoá đơn (header) chứa dòng; null nếu chưa xác định. */
        private BigDecimal invoiceAvailableAmount;
        private boolean valid;
        private List<String> errors;
    }
}
