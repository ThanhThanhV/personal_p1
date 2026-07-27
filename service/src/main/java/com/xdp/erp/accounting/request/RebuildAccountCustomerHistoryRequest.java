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
public class RebuildAccountCustomerHistoryRequest {

    /** empty/null = all AR recon accounts */
    private List<Long> accountIds;

    /** empty/null = all customers */
    private List<Long> customerIds;

    /** default true when omitted */
    private Boolean dryRun;
}
