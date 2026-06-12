package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class FinancialStatementRowDTO {

    private String itemCode;
    private String itemName;
    private Boolean bold;
    private Boolean italic;
    private Boolean hidden;


    /** Thuyết minh (disclosure note) */
    private String disclosure;

    /** Số cuối năm / Năm nay = giá trị tính từ fromPeriodId đến toPeriodId */
    private BigDecimal currentYearAmount;

    /** Số đầu năm / Năm trước = giá trị tính trên toàn bộ kỳ của năm trước */
    private BigDecimal previousYearAmount;
}
