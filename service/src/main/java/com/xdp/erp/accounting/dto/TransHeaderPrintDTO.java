package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.dto.AccountDTO;
import com.xdp.erp.md.share.dto.CompanyCodeDTO;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TransHeaderPrintDTO {

    private Date docDate;
    private String documentNumber;
    private Long printFormatId;
    private String printFormat; // số
    private List<AccountDTO> accountDebit; // nợ
    private List<AccountDTO> accountCredit; // có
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
    private Date postingDate;

    CompanyCodeDTO companyCodeDTO;

}
