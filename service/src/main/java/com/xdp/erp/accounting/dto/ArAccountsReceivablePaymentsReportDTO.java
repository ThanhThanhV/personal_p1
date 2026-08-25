package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ArAccountsReceivablePaymentsReportDTO {

    private Instant postingDate;

    private String documentNumber;

    private Instant documentDate;

    private String description;

    private Long offsetAccountId;

    private Instant discountDueDate;

    private BigDecimal baseDebitAmount = BigDecimal.ZERO;

    private BigDecimal baseCreditAmount = BigDecimal.ZERO;

    private Long currencyId;

    private BigDecimal exchangeRate = BigDecimal.ZERO;

    private BigDecimal localDebitAmount = BigDecimal.ZERO;

    // Lưu ý: trên accountsReceivablePaymentsReportVer3, giá trị dương gốc (từ OffsettingAccountItem,
    // abs()) chỉ được dùng nội bộ để tính balance lũy kế; trước khi add vào result, dấu hiển thị của
    // localCreditAmount được lấy NGƯỢC với dấu của localCreditAmountSigned (xem field bên dưới) để FE
    // hiển thị đúng bản chất từng chứng từ thay vì luôn ép về âm. Các report/method khác dùng field
    // này KHÔNG áp dụng logic trên — vẫn luôn dương.
    private BigDecimal localCreditAmount = BigDecimal.ZERO;

    // Số tiền CÓ DẤU thực tế của dòng này (ưu tiên lấy từ ArTransDetails nguồn; nếu bút toán
    // không xuất phát từ AR — GL thuần — thì lấy từ GlTransDetails). Khác với localDebitAmount/
    // localCreditAmount ở trên — 2 field này dành cho hiển thị, phản ánh đúng bản chất (kể cả
    // "hạch toán âm"), độc lập với việc negate() thủ công ở trên. Mirror của
    // ApAccountsPayablePaymentsReportDTO#localDebitAmountSigned/localCreditAmountSigned.
    private BigDecimal localDebitAmountSigned;

    private BigDecimal localCreditAmountSigned;

    private BigDecimal accountDebitBalance = BigDecimal.ZERO;

    private BigDecimal accountCreditBalance = BigDecimal.ZERO;

    private Long accountId;

    private Long customerId;

    private Long objectId;

    private Long transHeaderId;

    private Integer arDocType;

}
