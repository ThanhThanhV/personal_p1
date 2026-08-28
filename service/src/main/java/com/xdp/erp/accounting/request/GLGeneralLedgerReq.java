package com.xdp.erp.accounting.request;

import com.fasterxml.jackson.annotation.JsonFormat;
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

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ssZ", timezone = "Asia/Ho_Chi_Minh")
    private Instant fromDate;
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ssZ", timezone = "Asia/Ho_Chi_Minh")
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
    private List<Long> customerIds;
    private List<Long> vendorIds;
}
