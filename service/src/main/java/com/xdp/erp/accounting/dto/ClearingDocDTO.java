package com.xdp.erp.accounting.dto;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.model.ClearingHeader;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor

public class ClearingDocDTO {
    private Long clearingHeaderId;

    private Long clearingDetailsId;

    private Integer clearingStatus;

    private String documentNumber;

    private Instant postingDate;

    private Integer recordType;

    private Long accountId;

    private String documentNumberHeader;

    private Instant dueDate;

    private Long customerId;

    private Long vendorId;

    private BigDecimal baseAmount;

    private BigDecimal localAmount;

    // Số còn lại sau các lần thanh toán/cấn trừ một phần (giữ dấu của dòng)
    private BigDecimal remainingBaseAmount;

    private BigDecimal remainingLocalAmount;

    private String description;

    private Long exchangeRateId;

    private Long fromCurrencyId;

    private Integer debitStatus;
}
