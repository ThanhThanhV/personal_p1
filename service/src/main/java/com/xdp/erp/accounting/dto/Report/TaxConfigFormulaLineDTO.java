package com.xdp.erp.accounting.dto.Report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TaxConfigFormulaLineDTO {

    private Long id;

    private String operation;

    private Integer sortOrder;

    // ── Loại TONG_HOP ──────────────────────────────────────────
    private String refItemCode;

    // ── Loại CHI_TIET ──────────────────────────────────────────
    private String formulaSymbol;

    private String description;

    /** Danh sách mã tài khoản (chọn nhiều), VD: ["33311", "33312"] */
    private List<String> accountCodes;

    /** Mã TK đối ứng (chọn nhiều), VD: "112" */
    private List<String> offsetAccountCodes;

    private List<Long> transactionTypeIds;

    private List<Long> customerIds;

    private List<Long> vendorIds;
}
