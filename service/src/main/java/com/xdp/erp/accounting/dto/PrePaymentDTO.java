package com.xdp.erp.accounting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.persistence.Column;
import java.math.BigDecimal;
import java.util.Date;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class PrePaymentDTO {

    private Long id;

    private String prepaymentCode;
    
    private String prepaymentName;
    
    private Integer prepaymentType;
    
    private Date startDate;
    
    private Date endDate;
    
    private Long exchangeRateId;

    private BigDecimal prepaymentSum;

    private Integer allowStatus;

    private Integer numPeriodAllo;

    private Integer numDayAllo;

    private BigDecimal allocationPerPeriod;

    private BigDecimal allocationPerDay;

    private BigDecimal allocationAmt;

    private BigDecimal allocationRemain;

    private Date createDate;

    private Date modifiedDate;

    private String createBy;

    private String updateBy;

    private boolean isAllocated;

}
