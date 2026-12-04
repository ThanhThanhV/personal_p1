package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.new_feature.dto.TreasuryProfileDTO;
import com.xdp.lib.annotation.IdSnowflake;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "treasury_profile")
@EqualsAndHashCode(callSuper = false)
public class TreasuryProfile extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    // --------------Thong tin chung------------
    // Mã hồ sơ vay/tiền gửi
    private String code;
    // Tên hồ sơ vay/tiền gửi
    private String name;
    // Loại hồ sơ: LOAN, DEPOSIT, CAPITAL_CONTRIBUTION, CAPITAL_CONTRIBUTION_RECEIVED
    private String profileType;
    // Loại dòng tiền
    private Long cashflowTypeId;
    // Mã hợp đồng vay/tiền gửi
    private String contractCode;
    // id hop dong vay
    private Long contractId;
    // Mã loại sản phẩm tài chính
    private Long productTypeId;
    // Ngày hiệu lực
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant effectiveDate;
    // Phương thức giải ngân
    private Long disbursementMethod;
    // Thời hạn vay
    private Integer term;
    // Đơn vị thời gian
    private String termUnit;
    // Loại tiền
    private Long currencyId;
    // Ngày giải ngân
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant disbursementDate;
    // Loại tỷ giá
    private Long exchangeRateTypeId;
    // Ma loai ti gia
    private String exchangeRateType;

    // Ngày đáo hạn
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant maturityDate;
    // Tỷ giá
    private BigDecimal exchangeRate;
    // Mô tả
    private String description;
    // Giá trị khoản vay
    private BigDecimal amount;

    // So ke toan
    private Long sobId;
    private Integer postingType;

    private Long taxId;

    // Co dung du bao hay khong
    private Boolean useForecast;

    // Loai giao dich
    private Long transactionTypeId;

    // Don vi nhan gop von/ ben gop von
    private Long customerId;
    private Long vendorId;
    // Hình thức đầu tư
    private String investmentType;
    // Tỷ lệ sở hữu cam kết (%)
    private BigDecimal committedOwnershipPercentage;
    // Hạn góp đủ vốn
    private Instant capitalContributionDeadline;

    // config lai suat co anh huong toi ky thanh toan da thanh toan khong
    Boolean allowInterestEffect;

    // --------------Thong tin thanh toan-----------
    // Chu ky tra goc
    private Integer principalRepaymentCycle;
    // Don vi thoi gian tra goc
    private String principalRepaymentUnit;
    // Ngay thanh toan goc dau tien
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant firstPrincipalPaymentDate;
    // Chu ky tra lai
    private Integer interestRepaymentCycle;
    // Don vu thoi gian tra lai
    private String interestRepaymentUnit;
    // Ngay thanh toan lai dau tien
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant firstInterestPaymentDate;
    // Phương thức thanh toán
    private Long paymentMethod;

    // 360/365
    private Integer baseDays;
    // Loại vay/cho vay (di vay:0 / cho vay:1)
    private Integer treasuryType;

    // Trạng thái
    private String state;
    // Workflow
    private String type;
    private String documentNumber;
    // Trang thai phe duyet
    private Integer treasuryProfileState;

    // --------------Thong tin cac ben lien quan-----------
    // Bên cho vay
    private Long lenderId;
    // Tài khoản ngân hàng Bên cho vay
    private String lenderBankAccount;
    // Ngân hàng Bên cho vay
    private String lenderBank;
    // Bên đi vay
    private Long borrowerId;
    // Tài khoản ngân hàng Bên đi vay
    private String borrowerBankAccount;
    // Ngân hàng Bên đi vay
    private String borrowerBank;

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
    // Tổng tiền lãi phạt (bản tệ)
    private BigDecimal totalPenaltyInterestLcy;
    // Tổng tiền lãi phạt (nguyên tệ)
    private BigDecimal totalPenaltyInterestFcy;
    // Tổng tiền lãi phạt đã trả (bản tệ)
    private BigDecimal totalPenaltyInterestPaidLcy;
    // Tổng tiền lãi phạt đã trả (nguyên tệ)
    private BigDecimal totalPenaltyInterestPaidFcy;
    // Tổng tiền phí phát sinh khác (bản tệ)
    private BigDecimal totalFeePaidLcy;
    // Tổng tiền phí phát sinh khác (nguyên tệ)
    private BigDecimal totalFeePaidFcy;

    // Tổng tiền đã giải ngân
    private BigDecimal totalDisbursedAmountLcy;
        private BigDecimal totalDisbursedAmountFcy;
    // Han muc hop dong
    private BigDecimal limitAmount;
    // Han muc kha dung tại thời điểm tạo HSV (Không phai hạn mưc thực tế)
    private BigDecimal balance;

    public static TreasuryProfile of(Long cid, String uid, TreasuryProfileDTO dto) {
        return TreasuryProfile.builder()
                .id(dto.getId())
                .code(dto.getCode())
                .name(dto.getName())
                .profileType(dto.getProfileType())
                .cashflowTypeId(dto.getCashflowTypeId())
                .contractCode(dto.getContractCode())
                .contractId(dto.getContractId())
                .productTypeId(dto.getProductTypeId())
                .effectiveDate(dto.getEffectiveDate())
                .disbursementMethod(dto.getDisbursementMethod())
                .term(dto.getTerm())
                .termUnit(dto.getTermUnit())
                .currencyId(dto.getCurrencyId())
                .disbursementDate(dto.getDisbursementDate())
                .exchangeRate(dto.getExchangeRate())
                .exchangeRateTypeId(dto.getExchangeRateTypeId())
                .exchangeRateType(dto.getExchangeRateType())
                .sobId(dto.getSobId())
                .postingType(dto.getPostingType())
                .taxId(dto.getTaxId())
                .maturityDate(dto.getMaturityDate())
                .description(dto.getDescription())
                .amount(dto.getAmount())

                .principalRepaymentCycle(dto.getPrincipalRepaymentCycle())
                .principalRepaymentUnit(dto.getPrincipalRepaymentUnit())
                .firstPrincipalPaymentDate(dto.getFirstPrincipalPaymentDate())
                .interestRepaymentCycle(dto.getInterestRepaymentCycle())
                .interestRepaymentUnit(dto.getInterestRepaymentUnit())
                .firstInterestPaymentDate(dto.getFirstInterestPaymentDate())
                .paymentMethod(dto.getPaymentMethod())

                .baseDays(dto.getBaseDays())
                .treasuryType(dto.getTreasuryType())
                .transactionTypeId(dto.getTransactionTypeId())

                .state(dto.getState())
                .type(dto.getType())
                .documentNumber(dto.getDocumentNumber())
                .treasuryProfileState(dto.getTreasuryProfileState())

                .lenderId(dto.getLenderId())
                .lenderBankAccount(dto.getLenderBankAccount())
                .lenderBank(dto.getLenderBank())
                .borrowerId(dto.getBorrowerId())
                .borrowerBankAccount(dto.getBorrowerBankAccount())
                .borrowerBank(dto.getBorrowerBank())

                .loanAmountLcy(dto.getAmount().multiply(dto.getExchangeRate()))
                .loanAmountFcy(dto.getAmount())
                .totalPrincipalPaidLcy(BigDecimal.ZERO)
                .totalPrincipalPaidFcy(BigDecimal.ZERO)
                .remainingPrincipalLcy(dto.getAmount().multiply(dto.getExchangeRate()))
                .remainingPrincipalFcy(dto.getAmount())
                .totalInterestLcy(BigDecimal.ZERO)
                .totalInterestFcy(BigDecimal.ZERO)
                .totalInterestPaidLcy(BigDecimal.ZERO)
                .totalInterestPaidFcy(BigDecimal.ZERO)
                .totalPenaltyInterestLcy(BigDecimal.ZERO)
                .totalPenaltyInterestFcy(BigDecimal.ZERO)
                .totalPenaltyInterestPaidLcy(BigDecimal.ZERO)
                .totalPenaltyInterestPaidFcy(BigDecimal.ZERO)
                .totalDisbursedAmountLcy(BigDecimal.ZERO)
                .totalDisbursedAmountFcy(BigDecimal.ZERO)
                .totalFeePaidLcy(BigDecimal.ZERO)
                .totalFeePaidFcy(BigDecimal.ZERO)

                .limitAmount(dto.getLimitAmount())
                .balance(dto.getBalance())
                .useForecast(dto.getUseForecast())
                .allowInterestEffect(dto.getAllowInterestEffect())
                .customerId(dto.getCustomerId())
                .vendorId(dto.getVendorId())
                .investmentType(dto.getInvestmentType())
                .committedOwnershipPercentage(dto.getCommittedOwnershipPercentage())
                .capitalContributionDeadline(dto.getCapitalContributionDeadline())

                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .build();
    }

    public static TreasuryProfile updateForm(Long cid, String uid, TreasuryProfileDTO dto) {
        return TreasuryProfile.builder()
                .code(dto.getCode())
                .name(dto.getName())
                .profileType(dto.getProfileType())
                .cashflowTypeId(dto.getCashflowTypeId())
                .contractCode(dto.getContractCode())
                .productTypeId(dto.getProductTypeId())
                .effectiveDate(dto.getEffectiveDate())
                .disbursementMethod(dto.getDisbursementMethod())
                .term(dto.getTerm())
                .termUnit(dto.getTermUnit())
                .currencyId(dto.getCurrencyId())
                .disbursementDate(dto.getDisbursementDate())
                .exchangeRate(dto.getExchangeRate())
                .exchangeRateTypeId(dto.getExchangeRateTypeId())
                .exchangeRateType(dto.getExchangeRateType())
                .sobId(dto.getSobId())
                .postingType(dto.getPostingType())
                .maturityDate(dto.getMaturityDate())
                .description(dto.getDescription())
                .amount(dto.getAmount())

                .principalRepaymentCycle(dto.getPrincipalRepaymentCycle())
                .principalRepaymentUnit(dto.getPrincipalRepaymentUnit())
                .firstPrincipalPaymentDate(dto.getFirstPrincipalPaymentDate())
                .interestRepaymentCycle(dto.getInterestRepaymentCycle())
                .interestRepaymentUnit(dto.getInterestRepaymentUnit())
                .firstInterestPaymentDate(dto.getFirstInterestPaymentDate())
                .paymentMethod(dto.getPaymentMethod())

                .baseDays(dto.getBaseDays())
                .treasuryType(dto.getTreasuryType())

                .state(dto.getState())
                .type(dto.getType())
                .documentNumber(dto.getDocumentNumber())
                .treasuryProfileState(dto.getTreasuryProfileState())

                .lenderId(dto.getLenderId())
                .lenderBankAccount(dto.getLenderBankAccount())
                .lenderBank(dto.getLenderBank())
                .borrowerId(dto.getBorrowerId())
                .borrowerBankAccount(dto.getBorrowerBankAccount())
                .borrowerBank(dto.getBorrowerBank())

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
                .totalPenaltyInterestLcy(dto.getTotalPenaltyInterestLcy())
                .totalPenaltyInterestFcy(dto.getTotalPenaltyInterestFcy())
                .totalPenaltyInterestPaidLcy(dto.getTotalPenaltyInterestPaidLcy())
                .totalPenaltyInterestPaidFcy(dto.getTotalPenaltyInterestPaidFcy())
                .limitAmount(dto.getLimitAmount())
                .balance(dto.getBalance())
                .contractId(dto.getContractId())
                .useForecast(dto.getUseForecast())

                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .build();
    }

    public static TreasuryProfileDTO toDTO(TreasuryProfile entity) {
        return TreasuryProfileDTO.builder()
                .id(entity.getId())
                .code(entity.getCode())
                .name(entity.getName())
                .profileType(entity.getProfileType())
                .cashflowTypeId(entity.getCashflowTypeId())
                .contractCode(entity.getContractCode())
                .contractId(entity.getContractId())
                .productTypeId(entity.getProductTypeId())
                .effectiveDate(entity.getEffectiveDate())
                .disbursementMethod(entity.getDisbursementMethod())
                .term(entity.getTerm())
                .termUnit(entity.getTermUnit())
                .currencyId(entity.getCurrencyId())
                .disbursementDate(entity.getDisbursementDate())
                .exchangeRate(entity.getExchangeRate())
                .exchangeRateTypeId(entity.getExchangeRateTypeId())
                .exchangeRateType(entity.getExchangeRateType())
                .sobId(entity.getSobId())
                .postingType(entity.getPostingType())
                .maturityDate(entity.getMaturityDate())
                .description(entity.getDescription())
                .amount(entity.getAmount())

                .principalRepaymentCycle(entity.getPrincipalRepaymentCycle())
                .principalRepaymentUnit(entity.getPrincipalRepaymentUnit())
                .firstPrincipalPaymentDate(entity.getFirstPrincipalPaymentDate())
                .interestRepaymentCycle(entity.getInterestRepaymentCycle())
                .interestRepaymentUnit(entity.getInterestRepaymentUnit())
                .firstInterestPaymentDate(entity.getFirstInterestPaymentDate())
                .paymentMethod(entity.getPaymentMethod())

                .baseDays(entity.getBaseDays())
                .treasuryType(entity.getTreasuryType())
                .transactionTypeId(entity.getTransactionTypeId())

                .state(entity.getState())
                .type(entity.getType())
                .documentNumber(entity.getDocumentNumber())
                .treasuryProfileState(entity.getTreasuryProfileState())

                .lenderId(entity.getLenderId())
                .lenderBankAccount(entity.getLenderBankAccount())
                .lenderBank(entity.getLenderBank())
                .borrowerId(entity.getBorrowerId())
                .borrowerBankAccount(entity.getBorrowerBankAccount())
                .borrowerBank(entity.getBorrowerBank())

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
                .totalPenaltyInterestLcy(entity.getTotalPenaltyInterestLcy())
                .totalPenaltyInterestFcy(entity.getTotalPenaltyInterestFcy())
                .totalPenaltyInterestPaidLcy(entity.getTotalPenaltyInterestPaidLcy())
                .totalPenaltyInterestPaidFcy(entity.getTotalPenaltyInterestPaidFcy())
                .totalFeePaidLcy(entity.getTotalFeePaidLcy())
                .totalFeePaidFcy(entity.getTotalFeePaidFcy())

                .totalDisbursedAmountLcy(entity.getTotalDisbursedAmountLcy())
                .totalDisbursedAmountFcy(entity.getTotalDisbursedAmountFcy())

                .limitAmount(entity.getLimitAmount())
                .balance(entity.getBalance())
                .useForecast(entity.getUseForecast())
                .allowInterestEffect(entity.getAllowInterestEffect())
                .customerId(entity.getCustomerId())
                .vendorId(entity.getVendorId())
                .investmentType(entity.getInvestmentType())
                .committedOwnershipPercentage(entity.getCommittedOwnershipPercentage())
                .capitalContributionDeadline(entity.getCapitalContributionDeadline())

                .status(entity.getStatus())
                .createBy(entity.getCreateBy())
                .updateBy(entity.getUpdateBy())
                .createDate(entity.getCreateDate())
                .modifiedDate(entity.getModifiedDate())

                .build();
    }

    public void updateFromDTO(Long cid, String uid, TreasuryProfileDTO dto) {

        this.setName(dto.getName());
        this.setProfileType(dto.getProfileType());
        this.setCashflowTypeId(dto.getCashflowTypeId());
        this.setContractCode(dto.getContractCode());
        this.setContractId(dto.getContractId());
        this.setProductTypeId(dto.getProductTypeId());

        this.setEffectiveDate(dto.getEffectiveDate());
        this.setDisbursementMethod(dto.getDisbursementMethod());

        this.setTerm(dto.getTerm());
        this.setTermUnit(dto.getTermUnit());

        this.setCurrencyId(dto.getCurrencyId());
        this.setDisbursementDate(dto.getDisbursementDate());

        this.setExchangeRate(dto.getExchangeRate());
        this.setExchangeRateTypeId(dto.getExchangeRateTypeId());
        this.setExchangeRateType(dto.getExchangeRateType());
        this.setSobId(dto.getSobId());
        this.setPostingType(dto.getPostingType());
        this.setMaturityDate(dto.getMaturityDate());

        this.setDescription(dto.getDescription());
        this.setAmount(dto.getAmount());

        this.setPrincipalRepaymentCycle(dto.getPrincipalRepaymentCycle());
        this.setPrincipalRepaymentUnit(dto.getPrincipalRepaymentUnit());
        this.setFirstPrincipalPaymentDate(dto.getFirstPrincipalPaymentDate());

        this.setInterestRepaymentCycle(dto.getInterestRepaymentCycle());
        this.setInterestRepaymentUnit(dto.getInterestRepaymentUnit());
        this.setFirstInterestPaymentDate(dto.getFirstInterestPaymentDate());

        this.setPaymentMethod(dto.getPaymentMethod());

        this.setBaseDays(dto.getBaseDays());

        if(this.getUseForecast()){
            this.setTreasuryType(dto.getTreasuryType());
        }

        this.setLenderId(dto.getLenderId());
        this.setLenderBankAccount(dto.getLenderBankAccount());
        this.setLenderBank(dto.getLenderBank());

        this.setBorrowerId(dto.getBorrowerId());
        this.setBorrowerBankAccount(dto.getBorrowerBankAccount());
        this.setBorrowerBank(dto.getBorrowerBank());

        this.setTransactionTypeId(dto.getTransactionTypeId());

        // Calculate loan amount
        BigDecimal amount = Optional.ofNullable(dto.getAmount()).orElse(BigDecimal.ZERO);
        BigDecimal exchangeRate = Optional.ofNullable(dto.getExchangeRate()).orElse(BigDecimal.ONE);
        BigDecimal loanAmountLcy = amount.multiply(exchangeRate);

        this.setLoanAmountLcy(loanAmountLcy);
        this.setLoanAmountFcy(amount);

        // Calculate remaining principal
        BigDecimal totalPrincipalPaidLcy = Optional.ofNullable(this.getTotalPrincipalPaidLcy()).orElse(BigDecimal.ZERO);
        BigDecimal totalPrincipalPaidFcy = Optional.ofNullable(this.getTotalPrincipalPaidFcy()).orElse(BigDecimal.ZERO);

        this.setRemainingPrincipalLcy(loanAmountLcy.subtract(totalPrincipalPaidLcy));
        this.setRemainingPrincipalFcy(amount.subtract(totalPrincipalPaidFcy));

        this.setLimitAmount(dto.getLimitAmount());
        this.setBalance(dto.getBalance());
        this.setUseForecast(dto.getUseForecast());
        this.setAllowInterestEffect(dto.getAllowInterestEffect());
        this.setCustomerId(dto.getCustomerId());
        this.setVendorId(dto.getVendorId());
        this.setInvestmentType(dto.getInvestmentType());
        this.setCommittedOwnershipPercentage(dto.getCommittedOwnershipPercentage());
        this.setCapitalContributionDeadline(dto.getCapitalContributionDeadline());

        this.setUpdateBy(uid);
        this.setModifiedDate(Instant.now());
    }

}
