package com.xdp.erp.accounting.new_feature.dto.filter;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.commons.collections.CollectionUtils;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TreasuryProfileFilter {
    // Mã hồ sơ vay/tiền gửi
    private String code;
    // Mã hợp đồng vay/tiền gửi
    private String contractCode;
    // Loại sản phẩm tài chính
    private Long productTypeId;
    // Loại dòng tiền
    private Long cashFlowTypeId;
    // Trạng thái hồ sơ
    private String loanProfileStatus;
    // Loại lãi suất
    private Long interestType;
    // Loại tiền
    private List<Long> currencyIds;
    // Phương thức giải ngân
    private Long disbursementMethod;
    // Ngày giải ngân
    private Instant startDate;
    private Instant endDate;
    //Mô tả
    private String description;

    private Integer status;
    private List<String> states;

    private Long cid;
    private String uid;
    private String search;

    public void normalize() {
        if (CollectionUtils.isEmpty(states)) {
            states = null;
        }

        if (CollectionUtils.isEmpty(currencyIds)) {
            currencyIds = null;
        }
    }

}

