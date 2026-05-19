package com.xdp.erp.accounting.utils;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum FormulaSymbol {
    SDDK("SDDK", "Số dư đầu kỳ"),
    SDCK("SDCK", "Số dư cuối kỳ"),
    PSNO("PSNO", "Phát sinh Nợ"),
    PSCO("PSCO", "Phát sinh Có");
    private final String code;
    private final String description;
}
