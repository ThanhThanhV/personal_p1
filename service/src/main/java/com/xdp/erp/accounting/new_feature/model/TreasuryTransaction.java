package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDTO;
import com.xdp.lib.annotation.IdSnowflake;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "treasury_transaction")
@EqualsAndHashCode(callSuper = false)
public class TreasuryTransaction extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    private String code;
    private Long forecastId;
    // So ke toan
    private Long sobId;
    private Integer postingType;
    // Ho so vay
    private Long treasuryProfileId;
    // Ky hach toan
    private Long periodId;
    // Nam tai chinh
    private Long fiscalYearId;
    // Loại dòng tiền
    private Long cashFlowTypeId;
    // Diễn giải
    private String description;
    // Mã loại sản phẩm tài chính
    private Long productTypeId;
    // Loại tiền
    private Long currencyId;
    // loai ty gia
    private String exchangeRateType;
    private Long exchangeRateId;
    private Long exchangeRateTypeId;
    // Tỷ giá
    private BigDecimal exchangeRate;
    // Loại thu/chi   (thu:0/chi:1)
    private Integer treasuryType;
    // Khách hàng
    private Long customerId;
    // Doi tac
    private Long vendorId;
    // Tài khoản ngân hàng
    private String bankAccount;
    // Ngân hàng
    private String bank;
    // Ngày bắt đầu kỳ tính lãi
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant periodFrom;
    // Ngày kết thúc kỳ tính lãi
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant periodTo;
    // Phương thức giải ngân
    private Long paymentMethod;
    // Số tiền quy đổi
    private BigDecimal profileAmount;
    // Gốc phải thu kỳ này
    private BigDecimal principalDue;
    // Lãi phải thu kỳ này
    private BigDecimal interestDue;
    // Tổng phải thu
    private BigDecimal totalDue;
    // Thu phạt
    private BigDecimal feeDue;
    // So ngay qua han
    private Long overdueDays;
    // So chung tu
    private String documentNumber;
    // Loai giao dich
    private Long transactionTypeId;
    // Ngay chứng tu
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant docDate;
    // Ngày hạch toán
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant postingDate;
    // So tien da thanh toan
    private BigDecimal paidAmount;
    // Trạng thai PENDING/PARTIAL/PAID/OVERDUE/CANCELLED
    private String state;
    // Trang thai phe duyet
    private Integer treasuryTransactionState;
    // PRINCIPAL/INTEREST/FEE/PENALTY/DISBURSEMENT
    private String type;
    // Phuc vu phe duyet
    private String rootType;

    private Long taxId;

    private Long treasuryPaymentId;

    // Flag to find period
    private Long refForecastId;

    // Trạng thái hủy chứng từ: NORMAL/OPEN (là chứng từ hủy)/CANCEL (đã bị hủy)/ADJUSTED - xem
    // Constants.CANCEL_STATUS_*. Mirror ApTransHeader/ArTransHeader/GlTransHeader.
    private Integer cancelStatus;
    // Id chứng từ liên kết hủy (2 chiều) - xem TreasuryHeader#cancelFromId.
    private Long cancelFromId;
    // Số chứng từ gốc bị hủy (documentNumber) - xem TreasuryHeader#rootDocumentNumber.
    private String rootDocumentNumber;

    public static TreasuryTransaction of(Long cid, String uid, TreasuryTransactionDTO dto) {
        return TreasuryTransaction.builder()
                .id(dto.getId())
                .forecastId(dto.getForecastId())
                .treasuryProfileId(dto.getTreasuryProfileId())
                .description(dto.getDescription())
                .productTypeId(dto.getProductTypeId())
                .cashFlowTypeId(dto.getCashFlowTypeId())
                .currencyId(dto.getCurrencyId())
                .exchangeRateType(dto.getExchangeRateType())
                .exchangeRate(dto.getExchangeRate())
                .exchangeRateId(dto.getExchangeRateId())
                .exchangeRateTypeId(dto.getExchangeRateTypeId())
                .treasuryType(dto.getTreasuryType())
                .customerId(dto.getCustomerId())
                .vendorId(dto.getVendorId())
                .bankAccount(dto.getBankAccount())
                .bank(dto.getBank())
                .periodFrom(dto.getPeriodFrom())
                .periodTo(dto.getPeriodTo())
                .paymentMethod(dto.getPaymentMethod())
                .profileAmount(dto.getProfileAmount())
                .totalDue(dto.getTotalDue())
                .overdueDays(dto.getOverdueDays())
                .documentNumber(dto.getDocumentNumber())
                .transactionTypeId(dto.getTransactionTypeId())
                .docDate(dto.getDocDate())
                .postingDate(dto.getPostingDate())
                .paidAmount(dto.getPaidAmount())
                .state(dto.getState())
                .type(dto.getType())
                .status(dto.getStatus())
                .treasuryTransactionState(dto.getTreasuryTransactionState())
                .treasuryPaymentId(dto.getTreasuryPaymentId())
                .rootType(dto.getRootType())
                .sobId(dto.getSobId())
                .postingType(dto.getPostingType())
                .periodId(dto.getPeriodId())
                .fiscalYearId(dto.getFiscalYearId())
                .taxId(dto.getTaxId())
                .cancelStatus(dto.getCancelStatus())
                .cancelFromId(dto.getCancelFromId())
                .rootDocumentNumber(dto.getRootDocumentNumber())
                .refForecastId(dto.getRefForecastId())
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .build();
    }

    public static TreasuryTransactionDTO toDTO(TreasuryTransaction entity) {
        return TreasuryTransactionDTO.builder()
                .id(entity.getId())
                .code(entity.getCode())
                .forecastId(entity.getForecastId())
                .treasuryProfileId(entity.getTreasuryProfileId())
                .description(entity.getDescription())
                .productTypeId(entity.getProductTypeId())
                .cashFlowTypeId(entity.getCashFlowTypeId())
                .currencyId(entity.getCurrencyId())
                .exchangeRateType(entity.getExchangeRateType())
                .exchangeRate(entity.getExchangeRate())
                .exchangeRateId(entity.getExchangeRateId())
                .exchangeRateTypeId(entity.getExchangeRateTypeId())
                .treasuryType(entity.getTreasuryType())
                .customerId(entity.getCustomerId())
                .vendorId(entity.getVendorId())
                .bankAccount(entity.getBankAccount())
                .bank(entity.getBank())
                .periodFrom(entity.getPeriodFrom())
                .periodTo(entity.getPeriodTo())
                .paymentMethod(entity.getPaymentMethod())
                .profileAmount(entity.getProfileAmount())
                .totalDue(entity.getTotalDue())
                .documentNumber(entity.getDocumentNumber())
                .transactionTypeId(entity.getTransactionTypeId())
                .docDate(entity.getDocDate())
                .postingDate(entity.getPostingDate())
                .paidAmount(entity.getPaidAmount())
                .overdueDays(entity.getOverdueDays())
                .treasuryPaymentId(entity.getTreasuryPaymentId())
                .state(entity.getState())
                .treasuryTransactionState(entity.getTreasuryTransactionState())
                .type((entity.getType()))
                .rootType(entity.getRootType())
                .sobId(entity.getSobId())
                .postingType(entity.getPostingType())
                .periodId(entity.getPeriodId())
                .fiscalYearId(entity.getFiscalYearId())
                .taxId(entity.getTaxId())
                .cancelStatus(entity.getCancelStatus())
                .cancelFromId(entity.getCancelFromId())
                .rootDocumentNumber(entity.getRootDocumentNumber())
                .refForecastId(entity.getRefForecastId())
                .status(entity.getStatus())
                .createBy(entity.getCreateBy())
                .createDate(entity.getCreateDate())
                .build();
    }

    public static List<TreasuryTransactionDTO> toListDTO(List<TreasuryTransaction> entities) {
        return entities.stream()
                .map(TreasuryTransaction::toDTO)
                .toList();
    }

    public void updateFromDTO(Long cid, String uid, TreasuryTransactionDTO dto) {
        // Create from manual
        if (this.forecastId == null){
            this.treasuryProfileId = dto.getTreasuryProfileId();
            this.periodFrom = dto.getPeriodFrom();
            this.periodTo = dto.getPeriodTo();
            this.profileAmount = dto.getProfileAmount();
            this.productTypeId = dto.getProductTypeId();
            this.cashFlowTypeId = dto.getCashFlowTypeId();
            this.treasuryType = dto.getTreasuryType();
            this.customerId = dto.getCustomerId();
            this.vendorId = dto.getVendorId();
            this.currencyId = dto.getCurrencyId();
            this.refForecastId = dto.getRefForecastId();
        }
        // Create from forecast
        this.documentNumber = dto.getDocumentNumber();
        this.docDate = dto.getDocDate();
        this.postingDate = dto.getPostingDate();
        this.transactionTypeId = dto.getTransactionTypeId();
        this.bankAccount = dto.getBankAccount();
        this.bank = dto.getBank();
        this.paymentMethod = dto.getPaymentMethod();
        this.exchangeRateType = dto.getExchangeRateType();
        this.exchangeRateId = dto.getExchangeRateId();
        this.exchangeRate = dto.getExchangeRate();
        this.exchangeRateTypeId = dto.getExchangeRateTypeId();
        this.description = dto.getDescription();
        this.totalDue = dto.getTotalDue();
        this.sobId = dto.getSobId();
        this.postingType = dto.getPostingType();
        this.periodId = dto.getPeriodId();
        this.fiscalYearId = dto.getFiscalYearId();
        this.taxId = dto.getTaxId();
        this.setUpdateBy(uid);
    }

}
