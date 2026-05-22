package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.dto.LoanItemHeaderDTO;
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
@Table(name = "loan_item_header")
@EqualsAndHashCode(callSuper = false)
public class LoanItemHeader extends XDPBasePersistModel<Long> implements WorkflowProcess {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    // Mã hồ sơ vay/tiền gửi
    private String loanProfileCode;
    // Loại sản phẩm tài chính
    private String productType;
    // Loại giao dịch
    private Long transactionTypeId;
    // Phương thức giải ngân
    private Long paymentMethod;
    // Số chứng từ
    private String documentNumber;
    // Ngày chứng từ
    private Instant docDate;
    // Ngày hạch toán
    private Instant postingDate;
    // kỳ hạch toán
    private Long periodId;
    // Mã đối tượng đi vay
    private String companyCode;
    // Ten tượng đi vay
    private String companyName;
    // Mô tả
    private String description;
    // Loại tiền
    private Long currencyId;
    // Loại tỷ giá
    private String exchangeRateType;
    // Tỷ giá
    private BigDecimal exchangeRate;
    // Tài khoản ngân hàng
    private String lenderBankAccount;
    // Ngân hàng
    private String bank;
    // Tổng số tiền
    private BigDecimal amount;
    // Tham chiếu TODO

    //  LENDING(1L) BORROWING(2L)
    private Long profileType;

    // Trạng thái
    private String state;
    private Long processInstanceId;

    public static LoanItemHeader of(Long cid, String uid, LoanItemHeaderDTO dto) {
        return LoanItemHeader.builder()
                .id(dto.getId())

                // Hồ sơ vay
                .loanProfileCode(dto.getLoanProfileCode())

                // Sản phẩm tài chính
                .productType(dto.getProductType())

                // Giao dịch
                .transactionTypeId(dto.getTransactionTypeId())
                .paymentMethod(dto.getPaymentMethod())

                // Chứng từ
                .documentNumber(dto.getDocumentNumber())
                .docDate(dto.getDocDate())
                .postingDate(dto.getPostingDate())
                .periodId(dto.getPeriodId())

                // Đối tượng
                .companyCode(dto.getCompanyCode())
                .companyName(dto.getCompanyName())

                // Mô tả
                .description(dto.getDescription())

                // Tiền tệ
                .currencyId(dto.getCurrencyId())
                .exchangeRateType(dto.getExchangeRateType())
                .exchangeRate(dto.getExchangeRate())

                // Ngân hàng
                .lenderBankAccount(dto.getLenderBankAccount())
                .bank(dto.getBank())

                // Tổng tiền
                .amount(dto.getAmount())

                // Loại hồ sơ
                .profileType(dto.getProfileType())

                // Trạng thái
                .state(dto.getState())

                // Workflow
                .processInstanceId(dto.getProcessInstanceId())

                // Base
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)

                .build();
    }

    public static LoanItemHeaderDTO toDTO(LoanItemHeader entity) {
        return LoanItemHeaderDTO.builder()
                .id(entity.getId())

                // Hồ sơ vay
                .loanProfileCode(entity.getLoanProfileCode())

                // Sản phẩm tài chính
                .productType(entity.getProductType())

                // Giao dịch
                .transactionTypeId(entity.getTransactionTypeId())
                .paymentMethod(entity.getPaymentMethod())

                // Chứng từ
                .documentNumber(entity.getDocumentNumber())
                .docDate(entity.getDocDate())
                .postingDate(entity.getPostingDate())
                .periodId(entity.getPeriodId())

                // Đối tượng
                .companyCode(entity.getCompanyCode())
                .companyName(entity.getCompanyName())

                // Mô tả
                .description(entity.getDescription())

                // Tiền tệ
                .currencyId(entity.getCurrencyId())
                .exchangeRateType(entity.getExchangeRateType())
                .exchangeRate(entity.getExchangeRate())

                // Ngân hàng
                .lenderBankAccount(entity.getLenderBankAccount())
                .bank(entity.getBank())

                // Tổng tiền
                .amount(entity.getAmount())

                // Loại hồ sơ
                .profileType(entity.getProfileType())

                // Trạng thái
                .state(entity.getState())

                // Workflow
                .processInstanceId(entity.getProcessInstanceId())

                .build();
    }

    public void updateFromDTO(Long cid, String uid, LoanItemHeader dto) {

        // Hồ sơ vay
        this.setLoanProfileCode(dto.getLoanProfileCode());

        // Sản phẩm tài chính
        this.setProductType(dto.getProductType());

        // Giao dịch
        this.setTransactionTypeId(dto.getTransactionTypeId());
        this.setPaymentMethod(dto.getPaymentMethod());

        // Chứng từ
        this.setDocumentNumber(dto.getDocumentNumber());
        this.setDocDate(dto.getDocDate());
        this.setPostingDate(dto.getPostingDate());
        this.setPeriodId(dto.getPeriodId());

        // Đối tượng
        this.setCompanyCode(dto.getCompanyCode());
        this.setCompanyName(dto.getCompanyName());

        // Mô tả
        this.setDescription(dto.getDescription());

        // Tiền tệ
        this.setCurrencyId(dto.getCurrencyId());
        this.setExchangeRateType(dto.getExchangeRateType());
        this.setExchangeRate(dto.getExchangeRate());

        // Ngân hàng
        this.setLenderBankAccount(dto.getLenderBankAccount());
        this.setBank(dto.getBank());

        // Tổng tiền
        this.setAmount(dto.getAmount());

        // Loại hồ sơ
        this.setProfileType(dto.getProfileType());

        // Trạng thái
        this.setState(dto.getState());

        // Workflow
        this.setProcessInstanceId(dto.getProcessInstanceId());

        // Base
        this.setCompanyId(cid);
        this.setUpdateBy(uid);
        this.setModifiedDate(Instant.now());
    }
}
