package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import javax.persistence.Column;
import java.math.BigDecimal;
import java.util.Date;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ContraDetailsDTO extends XDPBaseDTO {
    private Long id;

     
    private Long contraHeaderId;

     
    private Long apPaymentItemId;

     
    private Long apTransItemId;

     
    private Long arPaymentItemId;

     
    private Long arTransItemId;

     
    private BigDecimal payAmount;

     
    private BigDecimal transAmount;

     
    private BigDecimal balanceAmount;

}

