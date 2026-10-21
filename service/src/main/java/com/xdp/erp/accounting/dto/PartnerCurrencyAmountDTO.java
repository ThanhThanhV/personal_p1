package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Tổng tiền chứng từ AP/AR đã duyệt theo (đối tượng, tài khoản, kỳ, loại tiền, vế Nợ/Có) — nguồn để tính
 * account_partner_currency_history. localAmount/transactionAmount CÓ DẤU (nguyên tệ lấy dấu theo tiền quy đổi).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PartnerCurrencyAmountDTO {

    private Long partnerId;

    private Long accountId;

    private Long periodId;

    private Long currencyId;

    private Integer recordType;

    private BigDecimal localAmount;

    private BigDecimal transactionAmount;
}
