package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class EContractDTO {

    private Long id;

    private String code;

    private List<CommodityServiceDTO> commodityServices;
}
