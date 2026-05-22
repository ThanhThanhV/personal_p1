package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.erp.accounting.dto.LoanItemDetailsDTO;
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
@Table(name = "loan_item_details")
@EqualsAndHashCode(callSuper = false)
public class LoanItemDetails extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    // Tham chieu thong tin chung header
    private Long loanItemHeaderId;
    // 1.No 2.Co
    private Long entryType;
    // Tài khoản
    private String account;
    // Tên tài khoản
    private String accountName;
    // Thuế VAT
    private String vat;
    // Số tiền (nguyên tệ)
    private BigDecimal amountFcy;
    // Số tiền quy đổi
    private BigDecimal amountLcy;
    //Mô tả
    private String description;


    /*// --------------Thong tin chung------------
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
    //Mô tả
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
    private BigDecimal amount;*/


    public static LoanItemDetails of(Long cid, String uid, LoanItemDetailsDTO dto) {
        return LoanItemDetails.builder()
                .id(dto.getId())
                .loanItemHeaderId(dto.getLoanItemHeaderId())
                .entryType(dto.getEntryType())
                .account(dto.getAccount())
                .accountName(dto.getAccountName())
                .vat(dto.getVat())
                .amountFcy(dto.getAmountFcy())
                .amountLcy(dto.getAmountLcy())
                .description(dto.getDescription())
                .companyId(cid)
                .createBy(uid)
                .updateBy(uid)
                .build();

                /*// --------------Thong tin chung------------
                .loanProfileCode(dto.getLoanProfileCode())
                .productType(dto.getProductType())
                .transactionTypeId(dto.getTransactionTypeId())
                .paymentMethod(dto.getPaymentMethod())

                .documentNumber(dto.getDocumentNumber())
                .docDate(dto.getDocDate())
                .postingDate(dto.getPostingDate())
                .periodId(dto.getPeriodId())

                .companyCode(dto.getCompanyCode())
                .companyName(dto.getCompanyName())



                // --------------Tien te------------
                .currencyId(dto.getCurrencyId())
                .exchangeRateType(dto.getExchangeRateType())
                .exchangeRate(dto.getExchangeRate())

                // --------------Ngan hang------------
                .lenderBankAccount(dto.getLenderBankAccount())
                .bank(dto.getBank())

                // --------------So tien------------
                .amount(dto.getAmount())*/


    }

    public static LoanItemDetailsDTO toDTO(LoanItemDetails entity) {
        return LoanItemDetailsDTO.builder()
                .id(entity.getId())
                .loanItemHeaderId(entity.getLoanItemHeaderId())
                .entryType(entity.getEntryType())
                .account(entity.getAccount())
                .accountName(entity.getAccountName())
                .vat(entity.getVat())
                .amountFcy(entity.getAmountFcy())
                .amountLcy(entity.getAmountLcy())
                .description(entity.getDescription())
                .build();

                /*// --------------Thong tin chung------------
                .loanProfileCode(entity.getLoanProfileCode())
                .productType(entity.getProductType())
                .transactionTypeId(entity.getTransactionTypeId())
                .paymentMethod(entity.getPaymentMethod())

                .documentNumber(entity.getDocumentNumber())
                .docDate(entity.getDocDate())
                .postingDate(entity.getPostingDate())
                .periodId(entity.getPeriodId())

                .companyCode(entity.getCompanyCode())
                .companyName(entity.getCompanyName())

                .description(entity.getDescription())

                // --------------Tien te------------
                .currencyId(entity.getCurrencyId())
                .exchangeRateType(entity.getExchangeRateType())
                .exchangeRate(entity.getExchangeRate())

                // --------------Ngan hang------------
                .lenderBankAccount(entity.getLenderBankAccount())
                .bank(entity.getBank())

                // --------------So tien------------
                .amount(entity.getAmount())*/

    }

    public void updateFromDTO(Long cid, String uid, LoanItemDetails dto) {

        this.setLoanItemHeaderId(dto.getLoanItemHeaderId());
        this.setEntryType(dto.getEntryType());
        this.setAccount(dto.getAccount());
        this.setAccountName(dto.getAccountName());
        this.setVat(dto.getVat());
        this.setAmountFcy(dto.getAmountFcy());
        this.setAmountLcy(dto.getAmountLcy());
        this.setDescription(dto.getDescription());
        this.setCompanyId(cid);
        this.setUpdateBy(uid);
        this.setModifiedDate(Instant.now());

       /* // --------------Thong tin chung------------
        this.setLoanProfileCode(dto.getLoanProfileCode());
        this.setProductType(dto.getProductType());
        this.setTransactionTypeId(dto.getTransactionTypeId());
        this.setPaymentMethod(dto.getPaymentMethod());

        this.setDocumentNumber(dto.getDocumentNumber());
        this.setDocDate(dto.getDocDate());
        this.setPostingDate(dto.getPostingDate());
        this.setPeriodId(dto.getPeriodId());

        this.setCompanyCode(dto.getCompanyCode());
        this.setCompanyName(dto.getCompanyName());



        // --------------Tien te------------
        this.setCurrencyId(dto.getCurrencyId());
        this.setExchangeRateType(dto.getExchangeRateType());
        this.setExchangeRate(dto.getExchangeRate());

        // --------------Ngan hang------------
        this.setLenderBankAccount(dto.getLenderBankAccount());
        this.setBank(dto.getBank());

        // --------------So tien------------
        this.setAmount(dto.getAmount());*/
    }

    public static List<LoanItemDetailsDTO> toDTOList(List<LoanItemDetails> entities) {
        return entities.stream().map(LoanItemDetails::toDTO).toList();
    }

}
