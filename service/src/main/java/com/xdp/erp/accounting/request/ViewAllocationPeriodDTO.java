package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.dto.PrePaymentAlloDTO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ViewAllocationPeriodDTO {
    private Long prePaymentSettingId;
    private Long prePaymentId;
    private String prepaymentCode;
    private String prepaymentName;
    private Integer recordType;
    private Long account;
    private BigDecimal amount;
    private Instant postingDate;
    private PrePaymentAlloDTO prePaymentAllo;
    private int status;
    private boolean isAccountPrepayment;
}
