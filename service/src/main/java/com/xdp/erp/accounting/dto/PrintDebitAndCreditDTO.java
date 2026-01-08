package com.xdp.erp.accounting.dto;

import com.xdp.erp.md.share.base.XDPBaseDTO;
import com.xdp.erp.md.share.dto.CompanyCodeDTO;
import com.xdp.fm.sdk.dto.other.UnitDTO;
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

    Long id;
    String payerName; // Nguoi nop tien
    String payerAddress; // Dia chi nguoi nop tien
    String description;
    String printFormatNumber;
    String documentNumber;
    Date postingDate;
    Date docDate;
    Integer exchangeRate;
    Long accountId;
    String accountCode;
    Long bankAccountId;
    Long bankAccount;
    String bankName;
    BigDecimal amountOfMoney1;
    String amountInWords;
    Long currencyId;
    Long currencyLocalId;
    Long moduleId;

    CompanyCodeDTO companyCodeDTO;
    UnitDTO currencyDTO;
    UnitDTO currencyLocalDTO;
    List<OffsettingAccountItemPrintDTO> offsettingAccountItemPrintDTO;
    List<ArTransDetailsDTO> arTransDetailDTOs;
    List<ApTransDetailDTO> apTransDetailDTOs;

}
