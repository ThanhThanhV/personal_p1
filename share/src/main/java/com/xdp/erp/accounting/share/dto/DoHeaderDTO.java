package com.xdp.erp.accounting.share.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@EqualsAndHashCode(callSuper = true)
public class DoHeaderDTO extends XDPBaseDTO {
    private Long id;
    private String doCode;
    private String doName;
    private String billId;
    private Long customerId;
    private Instant deliDate;
    private Instant deliReqDate;
    private Integer doStage;
    private Long soType;
    private Integer module;
    private Integer funcType;
    private Long refId;
    private Long currencyId;
    private Long centerId;
    private String description;
    private Integer objectType;
    //    private Long invOrganizationId;
    private String invoiceSerial;
    private String invoiceNo;
    private String invoiceFormat;
    private Long segmentValueId;
    private Instant invoiceDate;
    private String profitCenterId;
    private Long processInstanceId;
    private String state;
    private String deliPerson;
    private BigDecimal totalPrice;
    private Boolean isReturn;

    // integration POS
    private String customerCode;
    private String invOrganizationCode;
    private String soTypeCode;
    private String currencyCode;
    private String profitCenterCode;
    private String integrationStatus; // trạng thái xử lý luồng sản xuất
    private String arStatus; // trạng thái xử lý luồng ar


    private String workOderErrors; // lỗi xử lý của luồng sản xuất
    private String warehouseErrors; // lỗi xử lý của luồng xử lý import/export kho
    private String arErrors; // lỗi xử lý của luồng xử lý ar

}
