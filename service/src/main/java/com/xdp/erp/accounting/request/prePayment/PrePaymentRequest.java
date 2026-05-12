package com.xdp.erp.accounting.request.prePayment;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.persistence.Column;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PrePaymentRequest {
    private Long id;
    private String prepaymentCode;
    private String prepaymentName;
    private Integer prepaymentType;
    private Long transactionTypeId;
    private Long documentTypeId;
    private Long coaId;
    private Long sobId;
    private Integer prepaymentMethod;
    private PrepaymentAccountDTO prepaymentObject;
    private Instant startDate;
    private Instant endDate;
    private Long currencyId;
    private Integer numPeriods;
    private Integer numDays;
    private List<PrePaymentSettingRequest> settingsRequest;
    private Integer actionAllo;
    private String description;
    private List<String> fieldErrors;
    private List<String> errorMessage;
    private String no;

}
