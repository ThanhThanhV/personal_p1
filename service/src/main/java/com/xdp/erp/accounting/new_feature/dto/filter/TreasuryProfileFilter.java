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
    // Ngày giải ngân
    private Instant startDate;
    private Instant endDate;
    //Mô tả
    private String description;
    private Integer status;
    private List<String> states;
    // Doi tuong
    private Long objectId;
    // Thời hạn vay
    private Integer term;
    // Đơn vị thời gian
    private String termUnit;

    private Long cid;
    private String uid;
    private String keyword;

    public void normalize() {

        if (keyword== null || keyword.isEmpty()) {
            keyword = "#";
        }

        if (termUnit != null && termUnit.isEmpty()){
            termUnit = null;
        }
    }

}

