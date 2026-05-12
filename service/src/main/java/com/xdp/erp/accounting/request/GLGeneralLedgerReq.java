package com.xdp.erp.accounting.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class GLGeneralLedgerReq {

    private Instant fromDate;
    private Instant toDate;
    private Long sobId;
    private Long companyId;
    private Instant reportDate;
    private Long fiscalYearId;
    private Boolean cancelDoc;

    private String exportType; // (pdf || excel)

    private List<Integer> segmentIds;
    private List<Long> segmentValues;

    private String search = "";
    private List<Integer> listValid;
    private List<String> accountCodes;
    private List<String> accountCodeOffsetS;

}
