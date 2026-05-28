package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.new_feature.dto.TreasuryTransactionDTO;
import com.xdp.lib.annotation.IdSnowflake;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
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
    private Long forecastId;
    // Mã hồ sơ vay
    private String treasuryProfileCode;
    // Diễn giải
    private String description;
    // Mã loại sản phẩm tài chính
    private String productType;
    // Loại tiền
    private Long currencyId;
    // Loại tỷ giá
    private String exchangeRateType;
    // Tỷ giá
    private BigDecimal exchangeRate;
    // Loại thu/chi   (thu:1/chi:2)
    private Integer treasuryType;
    // Tên khách hàng
    private String customer;
    // Tài khoản ngân hàng
    private String bankAccount;
    // Ngân hàng
    private String bank;
    // Ngày bắt đầu kỳ tính lãi
    private Instant periodFrom;
    // Ngày kết thúc kỳ tính lãi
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
    // So chung tu
    private String documentNumber;
    // Loai giao dich
    private Long transactionTypeId;
    // Ngay chứng tu
    private Instant docDate;
    // Ngày hạch toán
    private Instant postingDate;
    // So tien da thanh toan
    private BigDecimal paidAmount;
    // Trạng thai
    private String state;

    public static TreasuryTransaction of(Long cid, String uid, TreasuryTransactionDTO dto) {
        return TreasuryTransaction.builder()
                .id(dto.getId())
                .forecastId(dto.getForecastId())
                .treasuryProfileCode(dto.getTreasuryProfileCode())
                .description(dto.getDescription())
                .productType(dto.getProductType())
                .currencyId(dto.getCurrencyId())
                .exchangeRateType(dto.getExchangeRateType())
                .exchangeRate(dto.getExchangeRate())
                .treasuryType(dto.getTreasuryType())
                .customer(dto.getCustomer())
                .bankAccount(dto.getBankAccount())
                .bank(dto.getBank())
                .periodFrom(dto.getPeriodFrom())
                .periodTo(dto.getPeriodTo())
                .paymentMethod(dto.getPaymentMethod())
                .profileAmount(dto.getProfileAmount())
                .principalDue(dto.getPrincipalDue())
                .interestDue(dto.getInterestDue())
                .totalDue(dto.getTotalDue())
                .feeDue(dto.getFeeDue())
                .documentNumber(dto.getDocumentNumber())
                .transactionTypeId(dto.getTransactionTypeId())
                .docDate(dto.getDocDate())
                .postingDate(dto.getPostingDate())
                .paidAmount(dto.getPaidAmount())
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .build();
    }

    public static TreasuryTransactionDTO toDTO(TreasuryTransaction entity) {
        return TreasuryTransactionDTO.builder()
                .id(entity.getId())
                .forecastId(entity.getForecastId())
                .treasuryProfileCode(entity.getTreasuryProfileCode())
                .description(entity.getDescription())
                .productType(entity.getProductType())
                .currencyId(entity.getCurrencyId())
                .exchangeRateType(entity.getExchangeRateType())
                .exchangeRate(entity.getExchangeRate())
                .treasuryType(entity.getTreasuryType())
                .customer(entity.getCustomer())
                .bankAccount(entity.getBankAccount())
                .bank(entity.getBank())
                .periodFrom(entity.getPeriodFrom())
                .periodTo(entity.getPeriodTo())
                .paymentMethod(entity.getPaymentMethod())
                .profileAmount(entity.getProfileAmount())
                .principalDue(entity.getPrincipalDue())
                .interestDue(entity.getInterestDue())
                .totalDue(entity.getTotalDue())
                .feeDue(entity.getFeeDue())
                .documentNumber(entity.getDocumentNumber())
                .transactionTypeId(entity.getTransactionTypeId())
                .docDate(entity.getDocDate())
                .postingDate(entity.getPostingDate())
                .paidAmount(entity.getPaidAmount())
                .build();
    }

    public static List<TreasuryTransactionDTO> toListDTO(List<TreasuryTransaction> entities) {
        return entities.stream()
                .map(TreasuryTransaction::toDTO)
                .toList();
    }

    public void updateFrom(TreasuryTransactionDTO dto) {
        this.forecastId = dto.getForecastId();
        this.treasuryProfileCode = dto.getTreasuryProfileCode();
        this.description = dto.getDescription();
        this.productType = dto.getProductType();
        this.currencyId = dto.getCurrencyId();
        this.exchangeRateType = dto.getExchangeRateType();
        this.exchangeRate = dto.getExchangeRate();
        this.treasuryType = dto.getTreasuryType();
        this.customer = dto.getCustomer();
        this.bankAccount = dto.getBankAccount();
        this.bank = dto.getBank();
        this.periodFrom = dto.getPeriodFrom();
        this.periodTo = dto.getPeriodTo();
        this.paymentMethod = dto.getPaymentMethod();
        this.profileAmount = dto.getProfileAmount();
        this.principalDue = dto.getPrincipalDue();
        this.interestDue = dto.getInterestDue();
        this.totalDue = dto.getTotalDue();
        this.feeDue = dto.getFeeDue();
        this.documentNumber = dto.getDocumentNumber();
        this.transactionTypeId = dto.getTransactionTypeId();
        this.docDate = dto.getDocDate();
        this.postingDate = dto.getPostingDate();
        this.paidAmount = dto.getPaidAmount();
    }

}
