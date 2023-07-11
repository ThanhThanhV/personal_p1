package com.xdp.erp.accounting.dto.oldMd;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ERERateDTO extends XDPBaseDTO {

    private Long id;

    private Long exRateEvaluateId;

    private Long exchangeRateId;

    private Long fromCurrencyId;

    private BigDecimal exchangeRate;

}

