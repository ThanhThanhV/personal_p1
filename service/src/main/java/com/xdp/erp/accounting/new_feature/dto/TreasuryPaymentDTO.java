package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class TreasuryPaymentDTO extends XDPBaseDTO {
    private Long id;
    // Loại sản phẩm tài chính
    private Long productTypeId;
    // so chung tu
    private String documentNumber;
    // Ngày chung tu
    private Instant docDate;
    // Ngày hạch toán
    private Instant postingDate;
    // Kỳ hạch toán
    private Long periodId;
    // khach hang
    private Long customerId;
    // nha cung cap
    private Long vendorId;
    // Mo ta
    private String description;
    // Loại thu/chi   (thu:1/chi:2)
    private Integer treasuryType;
    // loai giao dich
    private Long transactionTypeId;
    // loai tien
    private Long currencyId;
    // Phương thức thanh toan
    private Long paymentMethod;
    // Stk chi
    // Ngan hang chi
    // Stk nhan
    // Ngan hang nhan
    // tong so tien
    private BigDecimal totalAmount;

    private Long fiscalYearId;  // nam tai chinh
    private String exchangeRateType;  // loai ty gia
    private BigDecimal exchangeRate;  // ty gia
    private Long exchangeRateId;

    private Long bankProductTypeId;  //ma loai dau tu tai chinh
    private Long houseBankId;  // ngan hang
    private Long accountBankId;  // tai khoan ngan hang
    private Long treasuryProfileId;
    private String referenceNumber;
    private Integer typeCreate;
    private Long referenceTransactionId; // id tham chieu den ap/ar/vay

    private BigDecimal transactionAmount;  // so tien giao dich

    private Integer transactionStage;
    private Long processInstanceId;
    private String type;
    private String state;
    private String bill;
    private Integer billType;
    private Integer apDocType;
    private String appRoot;
    private String locale;
    private BigDecimal localAmount; // so tien nguyen te
}
