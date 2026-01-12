package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.dto.ArTransHeaderDTO;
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
public class ArTransHeaderFilterReq extends ArTransHeaderDTO {

    private List<Long> customerIds;
    private List<Integer> transactionStageIds;
    private Date fromDate;
    private Date toDate;
    private String search;
    private List<Integer> cancelStatuses;

    Set<Long> arTranHeaderIds;

    String exportType; // (pdf || excel)

}
