package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.Date;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ApTransHeaderFilterReq extends ApTransHeaderDTO {

    private List<Long> vendorIds;
    private List<Integer> transactionStageIds;
    private Date fromDate;
    private Date toDate;
    private String search;

}
