package com.xdp.erp.accounting.request.prePayment;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CreatePrePaymentRequest {
    private String prepaymentCode;
    private String prepaymentName;
    private Integer prepaymentType;
    private Long coaId;
    private Integer prepaymentMethod;
    private Long prepaymentAcct;
    private Date startDate;
    private Date endDate;
    private BigDecimal prepaymentSum;
    private Long exchangeRateId;
    private Integer numPeriods;
    private List<CreatePrePaymentSettingRequest> settingsRequest;

    private CreatePrePaymentReferenceRequest referenceRequest;
}
