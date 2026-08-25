package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.persistence.Column;
import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class PrePaymentDTO {

    private Long id;

    private String prepaymentCode;
    
    private String prepaymentName;
    
    private Integer prepaymentType;
    
    private Instant startDate;
    
    private Instant endDate;
    
    private Long currencyId;

    private BigDecimal prepaymentSum;

    private Integer allowStatus;

    private Integer numPeriodAllo;

    private Integer numDayAllo;

    private BigDecimal allocationPerPeriod;

    private BigDecimal allocationPerDay;

    private BigDecimal allocationAmt;

    private BigDecimal allocationRemain;

    private Instant createDate;

    private Instant modifiedDate;

    private String createBy;

    private String updateBy;

    private Boolean isAllocated;

    private Long coaId;

    private Long sobId;
}
