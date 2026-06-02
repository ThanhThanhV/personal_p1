package com.xdp.erp.accounting.share.dto.bank;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class BidvTransactionDTO {

    private String accountNo;
    private String amount;
    private String currency;
    private String transDate;
    private String transTime;
    private String dorc;
    private String seq;
    private String refNo;
    private String remark;

    private String frBankCode;
    private String frAccName;
    private String frAccNo;
    private String frBankName;

    private String toBankCode;
    private String toAccName;
    private String toAccNo;
    private String toBankName;

    private String endBal;
    private String channelRef;
    private String channelID;
    private String businessDate;
    private String va;
    private String transCode;

    private String ext1;
    private String ext2;
    private String ext3;
    private String ext4;
    private String ext5;
}