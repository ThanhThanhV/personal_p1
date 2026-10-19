package com.xdp.erp.accounting.share.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class VendorDTO extends XDPBaseDTO {
    private Long id;

    private Long vendorGroupId;

    private String vendorCode;

    private String vendorName;

    private String taxCode;

    private Long termId;

    private String contactName;

    private String contactPhone;

    private String fax;

    private String email;

    private String address1;

    private String address2;

    private Long discountAccount;

    private Long vendorBankAccountId;

    private Long companyCodeId;

    private Long refCustomerId;

    private String uidStaff;

    private BigDecimal totalAmount;

    private String invoiceType;

    private String nameViPri;
    private String nameEnPri;
    private String nameViAlt;
    private String nameEnAlt;
}
