package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class CommodityServiceDTO  {

    private Long id;

    private Long itemId;

    private BigDecimal totalValue;

}

