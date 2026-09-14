package com.xdp.erp.accounting.new_feature.dto.request;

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
public class RebuildAccountTreasuryHistoryRequest {

    /** empty/null = tất cả tài khoản loại tiền (accountType = 4) */
    private List<Long> accountIds;

    /** empty/null = tất cả hồ sơ vay/tiền gửi */
    private List<Long> treasuryProfileIds;

    /** default true khi để trống */
    private Boolean dryRun;
}
