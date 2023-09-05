package com.xdp.erp.accounting.dto;
import com.xdp.erp.accounting.model.ArTransHeader;
import com.xdp.erp.accounting.model.ClearingHeader;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor

public class ClearingDocDTO {
    private Long clearingHeaderId;

    private Long clearingDetailsId;

    private Integer clearingStatus;

    private String documentNumber;

    private Date postingDate;

    private Integer recordType;

    private Long accountId;

    private String documentNumberHeader;

    private Date dueDate;

    private Long customerId;

    private Long vendorId;

    private BigDecimal baseAmount;

    private BigDecimal localAmount;

    private String description;

    private Long exchangeRateId;

    private Long fromCurrencyId;

    private Integer debitStatus;
}
