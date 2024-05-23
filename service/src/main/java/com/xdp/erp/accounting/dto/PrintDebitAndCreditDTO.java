package com.xdp.erp.accounting.dto;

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
public class PrintDebitAndCreditDTO extends XDPBaseDTO {
    private Long id;
    //người nộp tiền
    private String payerName;
    private String payerAddress;
    private String description;
    private String printFormatNumber;
    private Date postingDate;
    private String accountCode;
    private Long bankAccountId;
    private String bankName;
    private BigDecimal amountOfMoney1;
    private String amountInWords;
    private Long currencyId;
    private Long currencyLocalId;
    List<OffsettingAccountItemPrintDTO> offsettingAccountItemPrintDTO;

//    @Data
//    @AllArgsConstructor
//    @NoArgsConstructor
//    public class OffsettingAccountItemPrintDTO{
//        private Long id;
//        private Integer postingType;
//        private Long debitAcct;
//        private Long creditAcct;
//        private BigDecimal localAmount;
//        private BigDecimal transactionAmount;
//    }
//    private BigDecimal amountOfMoney17;
//    private BigDecimal amountOfMoney18;
//    private BigDecimal debit;  //ghi nowj
}
