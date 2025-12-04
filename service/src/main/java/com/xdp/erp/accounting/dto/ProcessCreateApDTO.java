package com.xdp.erp.accounting.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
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
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProcessCreateApDTO extends XDPBaseDTO {
    private String codeType;
    private BigDecimal totalAmount;
    private String currencyCode;
    private String description;
    private String paymentMethod;
    private List<VendorDTO> vendorProcessDTOS;
}
