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
public class RebuildOffsettingAccountHistoryRequest {

    /** empty/null = all accounts */
    private List<Long> accountIds;

    /** default true when omitted */
    private Boolean dryRun;
}
