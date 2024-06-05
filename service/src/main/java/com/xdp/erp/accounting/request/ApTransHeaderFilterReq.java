package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

import static com.xdp.erp.accounting.utils.ExcelCommon.parseLong;
import static com.xdp.erp.accounting.utils.ExcelCommon.parseStringToDate;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ApTransHeaderFilterReq extends ApTransHeaderDTO {

    private List<Long> vendorIds;
    private List<Integer> transactionStageIds;
    private Date fromDate;
    private Date toDate;
    private String search;
}
