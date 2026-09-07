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
    // Loại dòng tiền
    private Long cashFlowTypeId;
    // so chung tu
    private String documentNumber;
    // Ngày chung tu
    private Instant docDate;
    // Ngày hạch toán
    private Instant postingDate;
    // Mo ta
    private String description;
    // Loại thu/chi   (thu:1/chi:2)
    private Integer treasuryType;
    // loai tien
    private Long currencyId;
    // Phương thức thanh toan
    private Long paymentMethod;
    // Stk chi
    private String paymentAccountNumber;
    // Ten nguoi gui
    private String senderName;
    // Ngan hang chi
    private String paymentBankName;
    // Stk nhan
    private String receiveAccountNumber;
    // Ngan hang nhan
    private String receiveBankName;
    // Ten nguoi nhan
    private String receiverName;

    private Long treasuryProfileId;
    private String referenceNumber;
    private Integer typeCreate;
    private Long referenceTransactionId; // id tham chieu den ap/ar/vay

    private BigDecimal transactionAmount;  // so tien nguyen te

    private Integer transactionStage;

    private Long vendorId;
    private Long customerId;

    private String type;
    private String state;
    private String bill;
    private Integer billType;
    private Integer apDocType;
    private String appRoot;
    private String locale;
    private BigDecimal localAmount; // so tien quy doi
}
