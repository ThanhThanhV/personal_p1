package com.xdp.erp.accounting.new_feature.dto;

import com.xdp.md.sdk.dto.erp.XDPBaseDTO;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class TreasuryHeaderDTO extends XDPBaseDTO {
    private Long id;
    // Loại sản phẩm tài chính
    private Long productTypeId;
    // So ke toan
    @NotNull
    private Long sobId;
    private Integer postingType;
    // Ho so vay
    private Long treasuryProfileId;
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
    // danh sach nha cung cap
    private List<Long> vendorIds;
    // nha cung cap
    private Long vendorId;
    // nha cung cap giai ngan
    private Long disbursementVendorId;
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

    // Loại dòng tiền
    private Long cashflowTypeId;

    private Long fiscalYearId;  // nam tai chinh
    private BigDecimal exchangeRate;  // ty gia
    private Long exchangeRateTypeId;// loai ty gia
    private String exchangeRateType; // Ma loai ti gia

    private Long bankProductTypeId;  //ma loai dau tu tai chinh
    private Long houseBankId;  // ngan hang
    private Long accountBankId;  // tai khoan ngan hang

    private BigDecimal transactionAmount;  // so tien giao dich

    private Integer transactionStage;

    private Integer transDocType; // 1:GD thanh toan, 2: GD giai ngan

    private Long taxId;
    
    private String type;
    private String state;
    private String bill;
    private Integer billType;
    private Integer apDocType;
    private String appRoot;
    private String locale;

    // Hủy chứng từ - xem Constants.CANCEL_STATUS_*, TreasuryHeader#cancelStatus/cancelFromId/rootDocumentNumber.
    // rootDocumentNumber do client truyền vào khi tạo chứng từ hủy (documentNumber của chứng từ gốc);
    // cancelStatus/cancelFromId được service tự set khi tạo (xem TreasuryHeaderService#createHeader).
    private Integer cancelStatus;
    private Long cancelFromId;
    private String rootDocumentNumber;

    // Ncc giai ngan
    private List<TreasuryDetailsDTO> treasuryDetails;

    // Ncc nhan tien
    private List<TreasuryDetailsDTO> treasuryVendorDetails;

    private List<TreasuryTransactionDTO> treasuryTransactionDTOS;

    Map<String, Object> workflowConfig;

    private List<String> fieldErrors;
    private List<String> errorMessage;
    private String no;
}
