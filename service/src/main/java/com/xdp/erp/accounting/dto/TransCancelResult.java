package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Kết quả huỷ 1 chứng từ AP/AR trong luồng huỷ hàng loạt.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransCancelResult {

    // id chứng từ gốc
    private Long id;

    private boolean success;

    private String documentNumber;

    // chứng từ huỷ (nháp) được tạo ra
    private Long cancelId;

    private String cancelDocumentNumber;

    // mã ValidationCode nếu lỗi do điều kiện huỷ
    private String errorCode;

    private String errorMessage;
}
