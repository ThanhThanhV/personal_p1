package com.xdp.erp.accounting.dto;

import com.xdp.erp.accounting.model.ArTransDetails;
import com.xdp.erp.md.share.base.XDPBaseDTO;
import com.xdp.erp.md.share.dto.CompanyCodeDTO;
import com.xdp.erp.md.share.dto.CurrencyDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PrintDebitAndCreditDTO extends XDPBaseDTO {

    private Long id;
    //người nộp tiền
    private String payerName;
    private String payerAddress;
    private String description;
    private String printFormatNumber;
    private Date postingDate;
    private Date docDate;
    private Integer exchangeRate;
    private String accountCode;
    private Long bankAccountId;
    private String bankAccount;
    private String bankName;
    private BigDecimal amountOfMoney1;
    private String amountInWords;
    private Long currencyId;
    private Long currencyLocalId;
    Long moduleId;
    CompanyCodeDTO companyCodeDTO;
    CurrencyDTO currencyDTO;
    List<OffsettingAccountItemPrintDTO> offsettingAccountItemPrintDTO;
    List<ArTransDetailsDTO> arTransDetailDTOs;
    List<ApTransDetailDTO> apTransDetailDTOs;

}
