package com.xdp.erp.accounting.dto;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import com.xdp.md.sdk.dto.erp.CompanyCodeDTO;
import com.xdp.fm.sdk.dto.other.UnitDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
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
    Instant postingDate;
    Instant docDate;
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
