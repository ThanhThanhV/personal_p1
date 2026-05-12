package com.xdp.erp.accounting.request.prePayment;

import com.xdp.erp.accounting.dto.PrePaymentSettingDetailDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PrepaymentDetailDTO {
    private Long id;
    private String prepaymentCode;
    private String prepaymentName;
    private Long documentTypeId;
    private Long transactionTypeId;
    private String description;
    private Integer prepaymentType;
    private Instant startDate;
    private Instant endDate;
    private Long exchangeRateId;
    private Integer prepaymentMethod;
    private PrepaymentAccountDTO prepaymentObject;
    private Long coaId;
    private Long sobId;
    private Integer allowStatus;
    private Integer numPeriodAllo;
    private Integer numDayAllo;
    private List<PrePaymentSettingDetailDTO> settingDTOS;
    private PrePaymentReferenceDTO referenceDTO;
    private boolean isAllocated;
    private Integer actionAllo;
}
