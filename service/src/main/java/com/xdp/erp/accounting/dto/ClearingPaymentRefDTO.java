package com.xdp.erp.accounting.dto;

import java.time.Instant;

/**
 * Chứng từ thanh toán / cấn trừ đã đóng 1 dòng công nợ: dòng chi tiết (AR hoặc AP) có
 * referenceItemId = id dòng công nợ, thuộc header đang hoạt động, đã duyệt và không bị hủy -
 * cùng điều kiện ClearingStatusReconcileService dùng để xác định clearingStatus.
 */
public interface ClearingPaymentRefDTO {
    Long getReferenceItemId();

    Instant getDocDate();

    Instant getPostingDate();

    String getDocumentNumber();
}
