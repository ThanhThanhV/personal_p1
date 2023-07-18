package com.xdp.erp.accounting.request.prePayment;

import com.xdp.erp.accounting.dto.PrePaymentSettingDetailDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PrepaymentDetailDTO {
    private Long id;
    private String prepaymentCode;
    private String prepaymentName;
    private Integer prepaymentType;
    private Date startDate;
    private Date endDate;
    private Long exchangeRateId;
    private BigDecimal prepaymentSum;
    private Integer prepaymentMethod;
    private Long prepaymentAcct;
    private Long coaId;
    private Long sobId;
    private Integer allowStatus;
    private Integer numPeriodAllo;
    private Integer numDayAllo;
    private List<PrePaymentSettingDetailDTO> settingDTOS;
    private PrePaymentReferenceDTO referenceDTO;
    private boolean isAllocated;
}
