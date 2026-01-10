package com.xdp.erp.accounting.request;

import com.xdp.erp.accounting.dto.ApTransDetailDTO;
import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
import com.xdp.erp.md.share.base.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CreateApTransHeaderDTO extends ApTransHeaderDTO {

    private String invoiceNo;

    private String invoiceSign;

    private String invoiceFormat;

    private String invoiceAdjustmentUrl;

    private Long partnerIssueId;

    private Integer taxCategory;

    private Integer poType;

    private Integer transChangeType;

    private List<ApTransDetailDTO> items;

}
