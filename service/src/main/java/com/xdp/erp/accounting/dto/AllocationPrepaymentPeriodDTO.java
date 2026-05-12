package com.xdp.erp.accounting.dto;

import lombok.Data;

import jakarta.persistence.Column;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
public class AllocationPrepaymentPeriodDTO {
    private Long prePaymentId;

    private String prepaymentCode;

    private String prepaymentName;

    private Integer prepaymentType;

    private Integer prepaymentMethod;

    private Instant startDate;

    private Instant endDate;

    private Long exchangeRateId;

    private BigDecimal prepaymentSum;

    private Integer allowStatus;

    private Integer numPeriodAllo;

    private Long prepaymentAcct;

    private List<PrePaymentSettingDTO> prePaymentSettingDTOList;

    public AllocationPrepaymentPeriodDTO(Long prePaymentId, String prepaymentCode,
                                         String prepaymentName, Integer prepaymentType, Integer prepaymentMethod,
                                         Instant startDate, Instant endDate, Long exchangeRateId, BigDecimal prepaymentSum,
                                         Integer allowStatus, Integer numPeriodAllo, Long prepaymentAcct) {
        this.prePaymentId = prePaymentId;
        this.prepaymentCode = prepaymentCode;
        this.prepaymentName = prepaymentName;
        this.prepaymentType = prepaymentType;
        this.prepaymentMethod = prepaymentMethod;
        this.startDate = startDate;
        this.endDate = endDate;
        this.exchangeRateId = exchangeRateId;
        this.prepaymentSum = prepaymentSum;
        this.allowStatus = allowStatus;
        this.numPeriodAllo = numPeriodAllo;
        this.prepaymentAcct = prepaymentAcct;
    }
}
