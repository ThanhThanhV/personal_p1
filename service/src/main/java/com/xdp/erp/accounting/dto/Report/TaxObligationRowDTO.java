package com.xdp.erp.accounting.dto.Report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TaxObligationRowDTO {

    private String itemCode;
    private String itemName;
    private Boolean bold;
    private Boolean italic;
    private Boolean hidden;

    /** Số phải nộp đầu kỳ */
    private BigDecimal beginningPayable;

    /** Số phát sinh trong kỳ — Số phải nộp */
    private BigDecimal incurredPayable;

    /** Số phát sinh trong kỳ — Số đã nộp */
    private BigDecimal incurredPaid;

    /** Lũy kế từ đầu năm — Số phải nộp */
    private BigDecimal ytdPayable;

    /** Lũy kế từ đầu năm — Số đã nộp */
    private BigDecimal ytdPaid;

    /** Số phải nộp cuối kỳ = beginningPayable + incurredPayable - incurredPaid */
    private BigDecimal endingPayable;
}
