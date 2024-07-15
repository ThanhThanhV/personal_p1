package com.xdp.erp.accounting.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.Date;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class GLGeneralLedgerReq {

    private Date fromDate;
    private Date toDate;
    private Long sobId;
    private Long companyId;
    private Date reportDate;
    private Long fiscalYearId;
    private Boolean cancelDoc;

    private String exportType; // (pdf || excel)

}
