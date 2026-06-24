package com.xdp.erp.accounting.dto.pos;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DoHeaderDTO {
    Long id;
    String doCode;
    String doName;
    String billId;
    Long customerId;
    Date deliDate;
    Date deliReqDate;
    Integer doStage;
    Long soType;
    Integer module;
    Integer funcType;
    Long refId;
    Long currencyId;
    Long centerId;
    String description;
    Integer objectType;
    String invoiceSerial;
    String invoiceNo;
    String invoiceFormat;
    Long segmentValueId;
    Date invoiceDate;
    String profitCenterId;
    Long processInstanceId;
    String state;
    List<DoDetailsDTO> details;
    List<DoPaymentDTO> payment;
    String deliPerson;
    BigDecimal totalPrice;
    Boolean isReturn;

    String customerCode;
    String invOrganizationCode;
    String soTypeCode;
    String currencyCode;
    String profitCenterCode;
    String warehouseStatus;
    String invoiceStatus;
    String paymentStatus;
    String bomStatus;

    String warehouseErrors;
    String invoiceErrors;
    String paymentErrors;
    String bomErrors;

    Long companyId;
    String createBy;
    String updateBy;
}
