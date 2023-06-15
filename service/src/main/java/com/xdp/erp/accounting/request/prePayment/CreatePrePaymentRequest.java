package com.xdp.erp.accounting.request.prePayment;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreatePrePaymentRequest{
    private String prepaymentCode;
    private String prepaymentName;
    private Integer prepaymentType;
    private Long coaId;
    private Long sobId;
    private Integer prepaymentMethod;
    private Long prepaymentAcct;
    private Date startDate;
    private Date endDate;
    private BigDecimal prepaymentSum = BigDecimal.ZERO;
    private Long exchangeRateId;
    private Integer numPeriods;
    private Integer numDays;
    private List<CreatePrePaymentSettingRequest> settingsRequest;

    private CreatePrePaymentReferenceRequest referenceRequest;
}
