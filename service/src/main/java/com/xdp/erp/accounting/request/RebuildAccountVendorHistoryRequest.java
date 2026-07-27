package com.xdp.erp.accounting.request;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class RebuildAccountVendorHistoryRequest {

    /** empty/null = all AP recon accounts */
    private List<Long> accountIds;

    /** empty/null = all vendors */
    private List<Long> vendorIds;

    /** default true when omitted */
    private Boolean dryRun;
}
