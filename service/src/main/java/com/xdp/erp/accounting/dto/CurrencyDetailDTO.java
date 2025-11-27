package com.xdp.erp.accounting.dto;

import com.xdp.fm.sdk.dto.other.UnitDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CurrencyDetailDTO extends UnitDTO {
    private BigDecimal exchangeRate;
}