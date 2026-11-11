package com.xdp.erp.accounting.new_feature.service;

/**
 * Liên kết giao dịch ngân hàng với treasury_payment.
 * Cài đặt nằm ở module BidvSDK, vì BidvSDK phụ thuộc service chứ không theo chiều ngược lại.
 */
public interface BankTransactionLinker {

    /**
     * Đánh dấu giao dịch đã liên kết, tham gia transaction của bên gọi.
     * Ném BusinessException nếu giao dịch không tồn tại, sai loại nợ/có hoặc đã được liên kết.
     */
    void link(Long companyId, Long bankTransactionId, Long treasuryPaymentId, Integer treasuryType);

    /**
     * Kiểm tra trước khi liên kết, không thay đổi dữ liệu (dùng cho bước validate import).
     *
     * @return thông báo lỗi, null nếu liên kết được
     */
    String checkLinkable(Long companyId, Long bankTransactionId, Integer treasuryType);

    /**
     * Trả giao dịch về pool khi chứng từ bị xóa.
     */
    void unlink(Long companyId, Long treasuryPaymentId);

    /**
     * @return id giao dịch đã liên kết với chứng từ, null nếu không có
     */
    Long findLinkedTransactionId(Long companyId, Long treasuryPaymentId);
}
