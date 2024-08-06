package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import com.xdp.erp.md.share.dto.VendorDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ProcessCreateApDTO extends XDPBaseDTO {
    private String codeType;
    private BigDecimal totalAmount;
    private String currencyCode;
    private String description;
    private Integer paymentMethod;
    private List<VendorDTO> vendorProcessDTOS;
}
