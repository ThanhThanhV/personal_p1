package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.Date;
import java.util.List;
import java.util.Set;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ApTransHeaderFilterReq extends ApTransHeaderDTO {

    private List<Long> vendorIds;
    private List<Integer> transactionStageIds;
    private Date fromDate;
    private Date toDate;
    private String search;
    private List<Integer> cancelStatuses;

    Set<Long> apTranHeaderIds;

    String exportType; // (pdf || excel)

}
