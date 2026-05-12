package com.xdp.erp.accounting.dto;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class TreasuryHeaderDTO extends XDPBaseDTO {
    private Long id;
    private Long transactionTypeId;  // loai giao dich
    private String documentNumber;  // so chung tu
    private Long fiscalYearId;  // nam tai chinh
    private Long periodId;  // ky
    private String exchangeRateType;  // loai ty gia
    private BigDecimal exchangeRate;  // ty gia
    private Long exchangeRateId;
    private Long currencyId;  // loai tien
    private Long bankProductTypeId;  //ma loai dau tu tai chinh
    private Long houseBankId;  // ngan hang
    private Long accountBankId;  // tai khoan ngan hang
    private Long customerId;  // khach hang
    private Long vendorId;  // nha cung cap
    private BigDecimal totalAmount;  // tong so tien
    private BigDecimal transactionAmount;  // so tien giao dich
    private String description;  // mo ta
    private List<TreasuryDetailsDTO> treasuryDetails;  // danh sách chi tiết giao dịch
    private Integer transactionStage;
    private Long processInstanceId;
    private String type;
    private String state;
    private String locale;
    private String bill;
    private Integer billType;
    private Integer apDocType;
    private String appRoot;
    private Instant postingDate;
}
