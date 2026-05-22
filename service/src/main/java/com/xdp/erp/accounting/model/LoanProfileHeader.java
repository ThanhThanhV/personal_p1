package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.dto.LoanProfileHeaderDTO;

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
@Table(name = "loan_profile_header")
@EqualsAndHashCode(callSuper = false)
public class LoanProfileHeader extends XDPBasePersistModel<Long> implements WorkflowProcess {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    // Mã hồ sơ vay/tiền gửi
    private String code;
    // Mã hợp đồng vay/tiền gửi
    private String contractCode;
    // Loại sản phẩm tài chính
    private String productType;
    // Lãi suất
    private BigDecimal interestRate;
    // Giá trị khoản vay
    private BigDecimal amount;
    // Ngày hiệu lực
    private Instant effectiveDate;
    // Thời hạn vay
    private Integer termDays;
    // Phương pháp tính lãi
    private String interestCalculationMethod;
    // Tổng tiền gốc đã trả
    private BigDecimal totalPayable;
    // Dư nợ gốc còn lại
    private BigDecimal remainingPrincipal;

    // ----------------------filter--------------------

    // Loại lãi suất
    private Long interestType;
    // Loại tiền
    private Long currencyId;
    // Phương thức giải ngân
    private Long paymentMethod;
    // Ngày giải ngân
    private Instant disbursementDate;
    //Mô tả
    private String description;

    private Long processInstanceId;
    private String state;

    public static LoanProfileHeader of(Long cid, String uid, LoanProfileHeaderDTO dto) {
        return LoanProfileHeader.builder()
                .id(dto.getId())
                .code(dto.getCode())
                .contractCode(dto.getContractCode())
                .productType(dto.getProductType())
                .interestRate(dto.getInterestRate())
                .amount(dto.getAmount())
                .effectiveDate(dto.getEffectiveDate())
                .termDays(dto.getTermDays())
                .interestCalculationMethod(dto.getInterestCalculationMethod())
                .totalPayable(dto.getTotalPayable())
                .remainingPrincipal(dto.getRemainingPrincipal())
                .interestType(dto.getInterestType())
                .currencyId(dto.getCurrencyId())
                .paymentMethod(dto.getPaymentMethod())
                .disbursementDate(dto.getDisbursementDate())
                .description(dto.getDescription())
                .state(dto.getState())
                .processInstanceId(dto.getProcessInstanceId())
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .build();
    }

    public static LoanProfileHeader updateForm(Long cid, String uid, LoanProfileHeaderDTO dto) {
        return LoanProfileHeader.builder()
                .code(dto.getCode())
                .contractCode(dto.getContractCode())
                .productType(dto.getProductType())
                .interestRate(dto.getInterestRate())
                .amount(dto.getAmount())
                .effectiveDate(dto.getEffectiveDate())
                .termDays(dto.getTermDays())
                .interestCalculationMethod(dto.getInterestCalculationMethod())
                .totalPayable(dto.getTotalPayable())
                .remainingPrincipal(dto.getRemainingPrincipal())
                .interestType(dto.getInterestType())
                .currencyId(dto.getCurrencyId())
                .paymentMethod(dto.getPaymentMethod())
                .disbursementDate(dto.getDisbursementDate())
                .description(dto.getDescription())
                .createBy(uid)
                .updateBy(uid)
                .build();
    }

    public static LoanProfileHeaderDTO toDTO(LoanProfileHeader entity) {
        return LoanProfileHeaderDTO.builder()
                .id(entity.getId())
                .code(entity.getCode())
                .contractCode(entity.getContractCode())
                .productType(entity.getProductType())
                .interestRate(entity.getInterestRate())
                .amount(entity.getAmount())
                .effectiveDate(entity.getEffectiveDate())
                .termDays(entity.getTermDays())
                .interestCalculationMethod(entity.getInterestCalculationMethod())
                .totalPayable(entity.getTotalPayable())
                .remainingPrincipal(entity.getRemainingPrincipal())
                .interestType(entity.getInterestType())
                .currencyId(entity.getCurrencyId())
                .paymentMethod(entity.getPaymentMethod())
                .disbursementDate(entity.getDisbursementDate())
                .description(entity.getDescription())
                .processInstanceId(entity.getProcessInstanceId())
                .state(entity.getState())
                .build();
    }

    public void updateFromDTO(Long cid, String uid, LoanProfileHeaderDTO dto) {
        this.setCode(dto.getCode());
        this.setContractCode(dto.getContractCode());
        this.setProductType(dto.getProductType());
        this.setInterestRate(dto.getInterestRate());
        this.setAmount(dto.getAmount());
        this.setEffectiveDate(dto.getEffectiveDate());
        this.setTermDays(dto.getTermDays());
        this.setInterestCalculationMethod(dto.getInterestCalculationMethod());
        this.setTotalPayable(dto.getTotalPayable());
        this.setRemainingPrincipal(dto.getRemainingPrincipal());
        this.setInterestType(dto.getInterestType());
        this.setCurrencyId(dto.getCurrencyId());
        this.setPaymentMethod(dto.getPaymentMethod());
        this.setDisbursementDate(dto.getDisbursementDate());
        this.setDescription(dto.getDescription());

        this.setCompanyId(cid);
        this.setUpdateBy(uid);
        this.setModifiedDate(Instant.now());
    }
}
