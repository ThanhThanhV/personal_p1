package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.new_feature.dto.TreasuryProfileDTO;
import com.xdp.lib.annotation.IdSnowflake;
import com.xdp.workflow.sdk.model.WorkflowProcess;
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

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "treasury_profile")
@EqualsAndHashCode(callSuper = false)
public class TreasuryProfile extends XDPBasePersistModel<Long> implements WorkflowProcess {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    // --------------Thong tin chung------------
    // Mã hồ sơ vay/tiền gửi
    private String code;
    // Tên hồ sơ vay/tiền gửi
    private String name;
    // Mã hợp đồng vay/tiền gửi
    private String contractCode;
    // Mã loại sản phẩm tài chính
    private String productType;
    // Ngày hiệu lực
    private Instant effectiveDate;
    // Ngày giải ngân
    private Instant disbursementDate;
    // Ngày đáo hạn
    private Instant maturityDate;
    // Thời hạn vay
    private Integer term;
    // Đơn vị thời gian
    private String termUnit;
    // 360/365
    private Integer baseDays;
    // Mô tả
    private String description;
    // Phương thức giải ngân
    private Long paymentMethod;
    // Loại tiền
    private Long currencyId;
    // Loại tỷ giá
    private String exchangeRateType;
    // Tỷ giá
    private BigDecimal exchangeRate;
    // Giá trị khoản vay
    private BigDecimal amount;
    // Trạng thái
    private String state;
    // Workflow
    private String type;
    private String documentNumber;
    private Integer treasuryProfileState;
    private Long processInstanceId;

    // --------------Thong tin cac ben lien quan-----------
    // Bên cho vay
    private String lender;
    // Tài khoản ngân hàng Bên cho vay
    private String lenderBankAccount;
    // Ngân hàng Bên cho vay
    private String lenderBank;
    // Bên đi vay
    private String borrower;
    // Tài khoản ngân hàng Bên đi vay
    private String borrowerBankAccount;
    // Ngân hàng Bên đi vay
    private String borrowerBank;

    // --------------Thong tin lai suat-----------
    // Loại lãi suất
    private Long interestType;
    // Lãi suất
    private BigDecimal interestRate;
    // Phương pháp tính lãi
    private String interestCalculationMethod;
    // Ngày tính lãi
    private Instant interestEffectDate;

    // --------------Tong tien-----------
    // Giá trị khoản vay (bản tệ)
    private BigDecimal loanAmountLcy;
    // Giá trị khoản vay (nguyên tệ)
    private BigDecimal loanAmountFcy;
    // Tổng tiền gốc đã trả (bản tệ)
    private BigDecimal totalPrincipalPaidLcy;
    // Tổng tiền gốc đã trả (nguyên tệ)
    private BigDecimal totalPrincipalPaidFcy;
    // Số dư nợ gốc còn lại (bản tệ)
    private BigDecimal remainingPrincipalLcy;
    // Số dư nợ gốc còn lại (nguyên tệ)
    private BigDecimal remainingPrincipalFcy;
    // Tổng tiền lãi (bản tệ)
    private BigDecimal totalInterestLcy;
    // Tổng tiền lãi (nguyên tệ)
    private BigDecimal totalInterestFcy;
    // Tổng tiền lãi đã trả (bản tệ)
    private BigDecimal totalInterestPaidLcy;
    // Tổng tiền lãi đã trả (nguyên tệ)
    private BigDecimal totalInterestPaidFcy;

    public static TreasuryProfile of(Long cid, String uid, TreasuryProfileDTO dto) {
        return TreasuryProfile.builder()
                .id(dto.getId())
                .code(dto.getCode())
                .name(dto.getName())
                .contractCode(dto.getContractCode())
                .productType(dto.getProductType())
                .effectiveDate(dto.getEffectiveDate())
                .disbursementDate(dto.getDisbursementDate())
                .maturityDate(dto.getMaturityDate())
                .term(dto.getTerm())
                .termUnit(dto.getTermUnit())
                .description(dto.getDescription())
                .paymentMethod(dto.getPaymentMethod())
                .currencyId(dto.getCurrencyId())
                .exchangeRateType(dto.getExchangeRateType())
                .exchangeRate(dto.getExchangeRate())
                .amount(dto.getAmount())
                .lender(dto.getLender())
                .lenderBankAccount(dto.getLenderBankAccount())
                .lenderBank(dto.getLenderBank())
                .borrower(dto.getBorrower())
                .borrowerBankAccount(dto.getBorrowerBankAccount())
                .borrowerBank(dto.getBorrowerBank())
                .interestType(dto.getInterestType())
                .interestRate(dto.getInterestRate())
                .interestCalculationMethod(dto.getInterestCalculationMethod())
                .interestEffectDate(dto.getInterestEffectDate())
                .loanAmountLcy(dto.getLoanAmountLcy())
                .loanAmountFcy(dto.getLoanAmountFcy())
                .totalPrincipalPaidLcy(dto.getTotalPrincipalPaidLcy())
                .totalPrincipalPaidFcy(dto.getTotalPrincipalPaidFcy())
                .remainingPrincipalLcy(dto.getRemainingPrincipalLcy())
                .remainingPrincipalFcy(dto.getRemainingPrincipalFcy())
                .totalInterestLcy(dto.getTotalInterestLcy())
                .totalInterestFcy(dto.getTotalInterestFcy())
                .totalInterestPaidLcy(dto.getTotalInterestPaidLcy())
                .totalInterestPaidFcy(dto.getTotalInterestPaidFcy())
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .build();
    }

    public static TreasuryProfile updateForm(Long cid, String uid, TreasuryProfileDTO dto) {
        return TreasuryProfile.builder()
                .code(dto.getCode())
                .name(dto.getName())
                .contractCode(dto.getContractCode())
                .productType(dto.getProductType())
                .effectiveDate(dto.getEffectiveDate())
                .disbursementDate(dto.getDisbursementDate())
                .maturityDate(dto.getMaturityDate())
                .term(dto.getTerm())
                .termUnit(dto.getTermUnit())
                .description(dto.getDescription())
                .paymentMethod(dto.getPaymentMethod())
                .currencyId(dto.getCurrencyId())
                .exchangeRateType(dto.getExchangeRateType())
                .exchangeRate(dto.getExchangeRate())
                .amount(dto.getAmount())
                .lender(dto.getLender())
                .lenderBankAccount(dto.getLenderBankAccount())
                .lenderBank(dto.getLenderBank())
                .borrower(dto.getBorrower())
                .borrowerBankAccount(dto.getBorrowerBankAccount())
                .borrowerBank(dto.getBorrowerBank())
                .interestType(dto.getInterestType())
                .interestRate(dto.getInterestRate())
                .interestCalculationMethod(dto.getInterestCalculationMethod())
                .interestEffectDate(dto.getInterestEffectDate())
                .loanAmountLcy(dto.getLoanAmountLcy())
                .loanAmountFcy(dto.getLoanAmountFcy())
                .totalPrincipalPaidLcy(dto.getTotalPrincipalPaidLcy())
                .totalPrincipalPaidFcy(dto.getTotalPrincipalPaidFcy())
                .remainingPrincipalLcy(dto.getRemainingPrincipalLcy())
                .remainingPrincipalFcy(dto.getRemainingPrincipalFcy())
                .totalInterestLcy(dto.getTotalInterestLcy())
                .totalInterestFcy(dto.getTotalInterestFcy())
                .totalInterestPaidLcy(dto.getTotalInterestPaidLcy())
                .totalInterestPaidFcy(dto.getTotalInterestPaidFcy())
                .createBy(uid)
                .updateBy(uid)
                .build();
    }

    public static TreasuryProfileDTO toDTO(TreasuryProfile entity) {
        return TreasuryProfileDTO.builder()
                .id(entity.getId())
                .code(entity.getCode())
                .name(entity.getName())
                .contractCode(entity.getContractCode())
                .productType(entity.getProductType())
                .effectiveDate(entity.getEffectiveDate())
                .disbursementDate(entity.getDisbursementDate())
                .maturityDate(entity.getMaturityDate())
                .term(entity.getTerm())
                .termUnit(entity.getTermUnit())
                .description(entity.getDescription())
                .paymentMethod(entity.getPaymentMethod())
                .currencyId(entity.getCurrencyId())
                .exchangeRateType(entity.getExchangeRateType())
                .exchangeRate(entity.getExchangeRate())
                .amount(entity.getAmount())
                .lender(entity.getLender())
                .lenderBankAccount(entity.getLenderBankAccount())
                .lenderBank(entity.getLenderBank())
                .borrower(entity.getBorrower())
                .borrowerBankAccount(entity.getBorrowerBankAccount())
                .borrowerBank(entity.getBorrowerBank())
                .interestType(entity.getInterestType())
                .interestRate(entity.getInterestRate())
                .interestCalculationMethod(entity.getInterestCalculationMethod())
                .interestEffectDate(entity.getInterestEffectDate())
                .loanAmountLcy(entity.getLoanAmountLcy())
                .loanAmountFcy(entity.getLoanAmountFcy())
                .totalPrincipalPaidLcy(entity.getTotalPrincipalPaidLcy())
                .totalPrincipalPaidFcy(entity.getTotalPrincipalPaidFcy())
                .remainingPrincipalLcy(entity.getRemainingPrincipalLcy())
                .remainingPrincipalFcy(entity.getRemainingPrincipalFcy())
                .totalInterestLcy(entity.getTotalInterestLcy())
                .totalInterestFcy(entity.getTotalInterestFcy())
                .totalInterestPaidLcy(entity.getTotalInterestPaidLcy())
                .totalInterestPaidFcy(entity.getTotalInterestPaidFcy())
                .build();
    }

    public void updateFromDTO(Long cid, String uid, TreasuryProfileDTO dto) {
        this.setCode(dto.getCode());
        this.setName(dto.getName());
        this.setContractCode(dto.getContractCode());
        this.setProductType(dto.getProductType());
        this.setEffectiveDate(dto.getEffectiveDate());
        this.setDisbursementDate(dto.getDisbursementDate());
        this.setMaturityDate(dto.getMaturityDate());
        this.setTerm(dto.getTerm());
        this.setTermUnit(dto.getTermUnit());
        this.setDescription(dto.getDescription());
        this.setPaymentMethod(dto.getPaymentMethod());
        this.setCurrencyId(dto.getCurrencyId());
        this.setExchangeRateType(dto.getExchangeRateType());
        this.setExchangeRate(dto.getExchangeRate());
        this.setAmount(dto.getAmount());
        this.setLender(dto.getLender());
        this.setLenderBankAccount(dto.getLenderBankAccount());
        this.setLenderBank(dto.getLenderBank());
        this.setBorrower(dto.getBorrower());
        this.setBorrowerBankAccount(dto.getBorrowerBankAccount());
        this.setBorrowerBank(dto.getBorrowerBank());
        this.setInterestType(dto.getInterestType());
        this.setInterestRate(dto.getInterestRate());
        this.setInterestCalculationMethod(dto.getInterestCalculationMethod());
        this.setInterestEffectDate(dto.getInterestEffectDate());
        this.setLoanAmountLcy(dto.getLoanAmountLcy());
        this.setLoanAmountFcy(dto.getLoanAmountFcy());
        this.setTotalPrincipalPaidLcy(dto.getTotalPrincipalPaidLcy());
        this.setTotalPrincipalPaidFcy(dto.getTotalPrincipalPaidFcy());
        this.setRemainingPrincipalLcy(dto.getRemainingPrincipalLcy());
        this.setRemainingPrincipalFcy(dto.getRemainingPrincipalFcy());
        this.setTotalInterestLcy(dto.getTotalInterestLcy());
        this.setTotalInterestFcy(dto.getTotalInterestFcy());
        this.setTotalInterestPaidLcy(dto.getTotalInterestPaidLcy());
        this.setTotalInterestPaidFcy(dto.getTotalInterestPaidFcy());

        this.setCompanyId(cid);
        this.setUpdateBy(uid);
        this.setModifiedDate(Instant.now());
    }

}
