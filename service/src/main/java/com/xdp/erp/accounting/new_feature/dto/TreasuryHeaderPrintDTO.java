package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.md.sdk.dto.erp.CompanyCodeDTO;
import com.xdp.md.sdk.dto.erp.ErpAccountDTO;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TreasuryHeaderPrintDTO {
    private Instant docDate;
    private String documentNumber;
    private Long printFormatId;
    private String printFormat; // số
    private List<ErpAccountDTO> accountDebit; // nợ
    private List<ErpAccountDTO> accountCredit; // có
    private Long vendorId;
    private String vendorName;
    private String address;
    private String description;
    private Long currencyPay;
    private BigDecimal sumPaymentLocal; // quy đổi
    private BigDecimal sumPaymentBase; // nguyên đổi
    private BigDecimal sumReceiptLocal; // nguyên đổi
    private BigDecimal sumReceiptBase; // nguyên đổi
    private BigDecimal exchangeRate;
    private Long currencyId;
    private Instant postingDate;

    CompanyCodeDTO companyCodeDTO;
}
