package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Nhóm hoá đơn cần thanh toán theo nhà cung cấp.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApVendorInvoicesToPayDTO {

    private Long vendorId;
    private String vendorCode;
    private String vendorName;

    // Tổng quy đổi của các hoá đơn trong nhóm (các hoá đơn có thể khác loại tiền)
    private BigDecimal totalLocalAmount;
    private BigDecimal paidLocalAmount;
    private BigDecimal remainingLocalAmount;

    private List<ApInvoiceToPayDTO> invoices;
}
