package com.xdp.erp.accounting.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ReportExportRequest {
    public String reportTitle;
    public String reportUnit;
    public String address;
    public String fromDate;  // "2025-11-01"
    public String toDate;    // "2025-11-30"
    public List<Group> groups;
    public String exportType;
    public java.util.Set<Long> accountIds;
    public java.util.Set<Long> vendorIds;

    public static class Group {
        public String accountCode;
        public String accountName;
        public List<Row> rows;
        public Totals total;
    }

    public static class Row {
        public Integer stt;
        public String vendorCode;
        public String vendorName;

        public BigDecimal openingDebit;
        public BigDecimal openingCredit;

        public BigDecimal periodDebit;
        public BigDecimal periodCredit;

        public BigDecimal endingDebit;
        public BigDecimal endingCredit;
    }

    public static class Totals {
        public BigDecimal openingDebit;
        public BigDecimal openingCredit;
        public BigDecimal periodDebit;
        public BigDecimal periodCredit;
        public BigDecimal endingDebit;
        public BigDecimal endingCredit;
    }
}

