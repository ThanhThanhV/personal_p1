package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
import com.xdp.erp.accounting.dto.ArTransHeaderDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryHeaderDTO;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "treasury_header")
@EqualsAndHashCode(callSuper = false)
public class TreasuryHeader extends XDPBasePersistModel<Long> {
    @Id
    private Long id;
    // Loại sản phẩm tài chính
    private Long productTypeId;
    // So ke toan
    private Long sobId;
    private Integer postingType;
    // Ma ho so vay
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
    // nha cung cap
    private Long vendorId;
    // danh sach nha cung cap
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(columnDefinition = "bigint[]")
    private List<Long> vendorIds;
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
    // loai ty gia
    private Long exchangeRateTypeId;
    // Ma loai ti gia
    private String exchangeRateType;
    // ty gia
    private BigDecimal exchangeRate;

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

    // Trạng thái hủy chứng từ: NORMAL/OPEN (là chứng từ hủy)/CANCEL (đã bị hủy)/ADJUSTED - xem
    // Constants.CANCEL_STATUS_*. Mirror ApTransHeader/ArTransHeader/GlTransHeader.
    private Integer cancelStatus;
    // Id chứng từ liên kết hủy - nếu chứng từ này là chứng từ hủy thì trỏ tới chứng từ gốc bị hủy, nếu
    // chứng từ này bị hủy thì trỏ tới chứng từ hủy nó (liên kết 2 chiều). Mirror GlTransHeader#cancelFromId.
    private Long cancelFromId;
    // Số chứng từ gốc bị hủy (documentNumber) - dùng để tra ra chứng từ gốc ngay lúc tạo mới chứng từ
    // hủy. Mirror ApTransHeader/ArTransHeader#rootDocumentNumber.
    private String rootDocumentNumber;

    public static TreasuryHeader of (Long cid, String uid, TreasuryHeaderDTO request) {
        return TreasuryHeader.builder()
                .id(request.getId())
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .createDate(Instant.now())
                .modifiedDate(Instant.now())
                .transactionTypeId(request.getTransactionTypeId())
                .documentNumber(request.getDocumentNumber())
                .fiscalYearId(request.getFiscalYearId())
                .periodId(request.getPeriodId())
                .exchangeRate(request.getExchangeRate())
                .exchangeRateTypeId(request.getExchangeRateTypeId())
                .exchangeRateType(request.getExchangeRateType())
                .currencyId(request.getCurrencyId())
                .bankProductTypeId(request.getBankProductTypeId())
                .houseBankId(request.getHouseBankId())
                .accountBankId(request.getAccountBankId())
                .customerId(request.getCustomerId())
                .vendorId(request.getVendorId())
                .vendorIds(request.getVendorIds())
                .disbursementVendorId(request.getDisbursementVendorId())
                .totalAmount(request.getTotalAmount())
                .transactionAmount(request.getTransactionAmount())
                .description(request.getDescription())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .treasuryType(request.getTreasuryType())
                .paymentMethod(request.getPaymentMethod())
                .billType(request.getBillType())
                .transDocType(request.getTransDocType())
                .cashflowTypeId(request.getCashflowTypeId())
                
                .state(request.getState())
                .type(request.getType())
                .transactionStage(request.getTransactionStage())
                .bill(request.getBill())
                .appRoot(request.getAppRoot())
                .apDocType(request.getApDocType())
                .treasuryProfileId(request.getTreasuryProfileId())
                .sobId(request.getSobId())
                .taxId(request.getTaxId())
                .postingType(request.getPostingType())
                .cancelStatus(request.getCancelStatus())
                .cancelFromId(request.getCancelFromId())
                .rootDocumentNumber(request.getRootDocumentNumber())
                .build();
    }

    public static TreasuryHeader updateForm(Long cid, String uid, TreasuryHeaderDTO dto) {
        return TreasuryHeader.builder()
                .updateBy(uid)
                .modifiedDate(Instant.now())
                .status(dto.getStatus())

                .transactionTypeId(dto.getTransactionTypeId())
                .documentNumber(dto.getDocumentNumber())
                .fiscalYearId(dto.getFiscalYearId())
                .periodId(dto.getPeriodId())
                .exchangeRate(dto.getExchangeRate())
                .exchangeRateTypeId(dto.getExchangeRateTypeId())
                .exchangeRateType(dto.getExchangeRateType())
                .currencyId(dto.getCurrencyId())
                .bankProductTypeId(dto.getBankProductTypeId())
                .houseBankId(dto.getHouseBankId())
                .accountBankId(dto.getAccountBankId())
                .customerId(dto.getCustomerId())
                .vendorId(dto.getVendorId())
                .vendorIds(dto.getVendorIds())
                .disbursementVendorId(dto.getDisbursementVendorId())
                .totalAmount(dto.getTotalAmount())
                .transactionAmount(dto.getTransactionAmount())
                .description(dto.getDescription())
                .state(dto.getState())

                .transactionStage(dto.getTransactionStage())
                .bill(dto.getBill())
                .appRoot(dto.getAppRoot())
                .apDocType(dto.getApDocType())
                .treasuryProfileId(dto.getTreasuryProfileId())
                .build();
    }

    public static TreasuryHeaderDTO toDTO(TreasuryHeader entity) {
        if (entity == null) {
            return null;
        }

        return TreasuryHeaderDTO.builder()
                .id(entity.getId())

                // Thông tin chứng từ
                .documentNumber(entity.getDocumentNumber())
                .docDate(entity.getDocDate())
                .postingDate(entity.getPostingDate())
                .fiscalYearId(entity.getFiscalYearId())
                .periodId(entity.getPeriodId())

                // Đối tượng
                .customerId(entity.getCustomerId())
                .vendorId(entity.getVendorId())
                .vendorIds(entity.getVendorIds())
                .disbursementVendorId(entity.getDisbursementVendorId())
                .treasuryProfileId(entity.getTreasuryProfileId())

                // Giao dịch
                .transactionTypeId(entity.getTransactionTypeId())
                .treasuryType(entity.getTreasuryType())
                .transactionStage(entity.getTransactionStage())
                .type(entity.getType())
                .state(entity.getState())

                // Tiền tệ / tỷ giá
                .currencyId(entity.getCurrencyId())
                .exchangeRate(entity.getExchangeRate())
                .exchangeRateTypeId(entity.getExchangeRateTypeId())
                .exchangeRateType(entity.getExchangeRateType())
                //Loai dong tien
                .cashflowTypeId(entity.getCashflowTypeId())

                // Ngân hàng / sản phẩm tài chính
                .productTypeId(entity.getProductTypeId())
                .bankProductTypeId(entity.getBankProductTypeId())
                .houseBankId(entity.getHouseBankId())
                .accountBankId(entity.getAccountBankId())

                // Thanh toán
                .paymentMethod(entity.getPaymentMethod())

                // Số tiền
                .totalAmount(entity.getTotalAmount())
                .transactionAmount(entity.getTransactionAmount())

                // Thông tin khác
                .description(entity.getDescription())
                .sobId(entity.getSobId())
                .bill(entity.getBill())
                .billType(entity.getBillType())
                .apDocType(entity.getApDocType())
                .appRoot(entity.getAppRoot())
                .taxId(entity.getTaxId())
                .postingType(entity.getPostingType())
                .transDocType(entity.getTransDocType())

                // Hủy chứng từ
                .cancelStatus(entity.getCancelStatus())
                .cancelFromId(entity.getCancelFromId())
                .rootDocumentNumber(entity.getRootDocumentNumber())

                .build();
    }

    public void updateFromDTO (Long cid, String uid, TreasuryHeaderDTO dto) {
        this.setUpdateBy(uid);
        this.setModifiedDate(Instant.now());

        this.setTransactionTypeId(dto.getTransactionTypeId());
        this.setDocumentNumber(dto.getDocumentNumber());
        this.setFiscalYearId(dto.getFiscalYearId());
        this.setPeriodId(dto.getPeriodId());
        this.setExchangeRateTypeId(dto.getExchangeRateTypeId());
        this.setExchangeRate(dto.getExchangeRate());
        this.setExchangeRateType(dto.getExchangeRateType());
        this.setCurrencyId(dto.getCurrencyId());
        this.setBankProductTypeId(dto.getBankProductTypeId());
        this.setHouseBankId(dto.getHouseBankId());
        this.setAccountBankId(dto.getAccountBankId());
        this.setCustomerId(dto.getCustomerId());
        this.setVendorId(dto.getVendorId());
        this.setVendorIds(dto.getVendorIds());
        this.setDisbursementVendorId(dto.getDisbursementVendorId());
        this.setTotalAmount(dto.getTotalAmount());
        this.setTransactionAmount(dto.getTransactionAmount());
        this.setDescription(dto.getDescription());
        this.setState(dto.getState());
        this.setTransactionStage(dto.getTransactionStage());
        this.setAppRoot(dto.getAppRoot());
        this.setApDocType(dto.getApDocType());
        this.setBill(dto.getBill());
        this.setTreasuryProfileId(dto.getTreasuryProfileId());
        this.setPostingType(dto.getPostingType());
        this.setCashflowTypeId(dto.getCashflowTypeId());
    }

    public static TreasuryHeaderDTO toTreasuryHeaderDTO(ApTransHeaderDTO request) {
        return TreasuryHeaderDTO.builder()
                .transactionTypeId(request.getTransactionTypeId())
                .documentNumber(request.getDocumentNumber())
                .fiscalYearId(request.getFiscalYearId())
                .periodId(request.getPeriodId())
                .exchangeRate(request.getExchangeRate())
                .exchangeRateType(request.getExchangeRateType())
                .exchangeRateTypeId(request.getExchangeRateId())
                .currencyId(request.getFromCurrencyId())
                
                .state(request.getState())
                .type(request.getType())
                .transactionStage(request.getTransStage())
                .appRoot("AP")
                .apDocType(request.getApDocType())
                .vendorId(request.getVendorId())
                .houseBankId(request.getHouseBankId())
                .postingDate(request.getPostingDate())
                .build();
    }

    public static TreasuryHeaderDTO toTreasuryHeaderDTO(ArTransHeaderDTO request) {
        return TreasuryHeaderDTO.builder()
                .transactionTypeId(request.getTransactionTypeId())
                .documentNumber(request.getDocumentNumber())
                .fiscalYearId(request.getFiscalYearId())
                .periodId(request.getPeriodId())
                .exchangeRate(request.getExchangeRate())
                .exchangeRateTypeId(request.getExchangeRateId())
                .exchangeRateType(request.getExchangeRateType())
                .currencyId(request.getFromCurrencyId())
                
                .state(request.getState())
                .type(request.getType())
                .transactionStage(request.getTransStage())
                .apDocType(request.getArDocType())
                .houseBankId(request.getHouseBankId())
                .customerId(request.getCustomerId())
                .postingDate(request.getPostingDate())
                .appRoot("AR")
                .build();
    }
}
