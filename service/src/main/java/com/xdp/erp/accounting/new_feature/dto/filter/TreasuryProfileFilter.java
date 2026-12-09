package com.xdp.erp.accounting.new_feature.dto.filter;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TreasuryProfileFilter {
    // trang thai phe duyet
    private List<Integer> treasuryProfileStates;
    // Ngày giải ngân
    private Instant startDate;
    private Instant endDate;
    // Doi tuong
    private Long objectId;
    // Thời hạn vay
    private Integer term;
    // Đơn vị thời gian
    private String termUnit;

    private Long cid;
    private String uid;
    private String keyword;
    private List<String> profileTypes;
    private List<Long> customerIds;
    private List<Long> vendorIds;

    public void normalize() {

        if (keyword== null || keyword.isEmpty()) {
            keyword = "#";
        }

        if (termUnit != null && termUnit.isEmpty()){
            termUnit = null;
        }

        if(treasuryProfileStates != null && treasuryProfileStates.isEmpty()){
            treasuryProfileStates = null;
        }

        if(profileTypes != null && profileTypes.isEmpty()){
            profileTypes = null;
        }

        if (customerIds != null && customerIds.isEmpty()) {
            customerIds = null;
        }

        if (vendorIds != null && vendorIds.isEmpty()) {
            vendorIds = null;
        }
    }

}

