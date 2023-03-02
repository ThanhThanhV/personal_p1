package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import com.xdp.erp.md.share.dto.CarryForwardDTO;
import com.xdp.erp.md.share.dto.CarryForwardItemDTO;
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
public class ResultAccountForwardDTO extends XDPBaseDTO {
    private Long id;

    private Long accountIdSender;

    private Long accountIdReceiver;

    private BigDecimal endBalanceSender;

    private BigDecimal endBalanceReceiver;

    private BigDecimal localAmount;

}

