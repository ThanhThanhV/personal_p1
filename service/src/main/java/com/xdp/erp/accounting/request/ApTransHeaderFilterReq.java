package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.Set;

import static com.xdp.erp.accounting.utils.ExcelCommon.parseLong;
import static com.xdp.erp.accounting.utils.ExcelCommon.parseStringToDate;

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

    Set<Long> apTranHeaderIds;

    String exportType; // (pdf || excel)

}
