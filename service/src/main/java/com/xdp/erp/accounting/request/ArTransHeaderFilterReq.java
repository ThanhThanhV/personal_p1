package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.dto.ArTransHeaderDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ArTransHeaderFilterReq extends ArTransHeaderDTO {

    private List<Long> customerIds;
    private List<Integer> transactionStageIds;
    private Instant fromDate;
    private Instant toDate;
    private String search;
    private List<Integer> cancelStatuses;
    private BigDecimal fromAmount; // loc theo totalPaymentAmount
    private BigDecimal toAmount;   // loc theo totalPaymentAmount
    private List<Long> transactionTypeIds;
    Set<Long> arTranHeaderIds;
    private List<Long> accountIds;

    String exportType; // (pdf || excel)

}
