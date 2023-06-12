package com.xdp.erp.accounting.dto;

import lombok.Builder;
import lombok.Data;

import javax.persistence.Column;
import java.math.BigDecimal;
import java.util.Date;

@Data
@Builder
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

    private BigDecimal allocationInit;

    private BigDecimal allocationPerPeriod;

    private BigDecimal allocationAmt;

    private BigDecimal allocationRemain;

    private Date createdDate;

    private Date modifiedDate;

    private String createBy;

    private String updateBy;

}
