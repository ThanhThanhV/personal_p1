package com.xdp.erp.accounting.new_feature.model;

import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
import com.xdp.erp.accounting.dto.ArTransHeaderDTO;
import com.xdp.erp.accounting.new_feature.dto.TreasuryPaymentDTO;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import com.xdp.lib.annotation.IdSnowflake;
import com.xdp.workflow.sdk.model.WorkflowProcess;
import jakarta.persistence.*;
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
@Table(name = "treasury_payment")
@EqualsAndHashCode(callSuper = false)
public class TreasuryPayment extends XDPBasePersistModel<Long> implements WorkflowProcess {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    // Loại sản phẩm tài chính
    private Long productTypeId;
    // so chung tu
    private String documentNumber;
    // Ngày chung tu
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant docDate;
    // Ngày hạch toán
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant postingDate;
    // Kỳ hạch toán
    private Long periodId;
    // khach hang
    private Long customerId;
    // nha cung cap
    private Long vendorId;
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
    private BigDecimal totalAmount; // so tien quy doi
    private BigDecimal localAmount; // so tien nguyen te

    // nam tai chinh
    private Long fiscalYearId;  // nam tai chinh
    // loai ty gia
    private String exchangeRateType;
    // ty gia
    private BigDecimal exchangeRate;
    private Long exchangeRateId;

    //    private Long bankProductTypeId;  //ma loai dau tu tai chinh
    private Long houseBankId;  // ngan hang
    private Long accountBankId;  // tai khoan ngan hang
    private Long treasuryProfileId;
    private String referenceNumber;
    private Integer typeCreate;
    private Long referenceTransactionId; // id tham chieu den ap/ar/vay


    private BigDecimal transactionAmount;  // so tien giao dich

    private Integer transactionStage;
    private Long processInstanceId;
    private String type;
    private String state;

    public static TreasuryPayment of (Long cid, String uid, TreasuryPaymentDTO request) {
        return TreasuryPayment.builder()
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
                .exchangeRateType(request.getExchangeRateType())
                .exchangeRate(request.getExchangeRate())
                .currencyId(request.getCurrencyId())
                .customerId(request.getCustomerId())
                .vendorId(request.getVendorId())
                .totalAmount(request.getTotalAmount())
                .transactionAmount(request.getTransactionAmount())
                .description(request.getDescription())
                .processInstanceId(request.getProcessInstanceId())
                .state(request.getState())
                .type(request.getType())
                .transactionStage(request.getTransactionStage())
                .exchangeRateId(request.getExchangeRateId())
                .localAmount(request.getLocalAmount())
                .houseBankId(request.getHouseBankId())
                .accountBankId(request.getAccountBankId())
                .treasuryProfileId(request.getTreasuryProfileId())
                .referenceNumber(request.getReferenceNumber())
                .productTypeId(request.getProductTypeId())
                .paymentMethod(request.getPaymentMethod())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .exchangeRateType(request.getExchangeRateType())
                .treasuryType(request.getTreasuryType())
                .typeCreate(request.getTypeCreate())
                .referenceTransactionId(request.getReferenceTransactionId())
                .build();
    }

    public static TreasuryPayment updateForm(Long cid, String uid, TreasuryPaymentDTO dto) {
        return TreasuryPayment.builder()
                .updateBy(uid)
                .modifiedDate(Instant.now())
                .status(dto.getStatus())

                .transactionTypeId(dto.getTransactionTypeId())
                .documentNumber(dto.getDocumentNumber())
                .fiscalYearId(dto.getFiscalYearId())
                .periodId(dto.getPeriodId())
                .exchangeRateType(dto.getExchangeRateType())
                .exchangeRate(dto.getExchangeRate())
                .currencyId(dto.getCurrencyId())
                .customerId(dto.getCustomerId())
                .vendorId(dto.getVendorId())
                .totalAmount(dto.getTotalAmount())
                .transactionAmount(dto.getTransactionAmount())
                .description(dto.getDescription())
                .state(dto.getState())
                .processInstanceId(dto.getProcessInstanceId())
                .transactionStage(dto.getTransactionStage())
                .exchangeRateId(dto.getExchangeRateId())
                .localAmount(dto.getLocalAmount())
                .houseBankId(dto.getHouseBankId())
                .accountBankId(dto.getAccountBankId())
                .treasuryProfileId(dto.getTreasuryProfileId())
                .referenceNumber(dto.getReferenceNumber())
                .productTypeId(dto.getProductTypeId())
                .paymentMethod(dto.getPaymentMethod())
                .docDate(dto.getDocDate())
                .postingDate(dto.getPostingDate())
                .exchangeRateType(dto.getExchangeRateType())
                .treasuryType(dto.getTreasuryType())
                .typeCreate(dto.getTypeCreate())
                .referenceTransactionId(dto.getReferenceTransactionId())
                .build();
    }

    public static TreasuryPaymentDTO toDTO (TreasuryPayment entity) {
        return TreasuryPaymentDTO.builder()
                .id(entity.getId())
                .transactionTypeId(entity.getTransactionTypeId())
                .documentNumber(entity.getDocumentNumber())
                .fiscalYearId(entity.getFiscalYearId())
                .periodId(entity.getPeriodId())
                .exchangeRateType(entity.getExchangeRateType())
                .exchangeRate(entity.getExchangeRate())
                .currencyId(entity.getCurrencyId())
                .customerId(entity.getCustomerId())
                .vendorId(entity.getVendorId())
                .totalAmount(entity.getTotalAmount())
                .transactionAmount(entity.getTransactionAmount())
                .description(entity.getDescription())
                .processInstanceId(entity.getProcessInstanceId())
                .state(entity.getState())
                .type(entity.getType())
                .exchangeRateId(entity.getExchangeRateId())
                .localAmount(entity.getLocalAmount())
                .houseBankId(entity.getHouseBankId())
                .accountBankId(entity.getAccountBankId())
                .treasuryProfileId(entity.getTreasuryProfileId())
                .productTypeId(entity.getProductTypeId())
                .paymentMethod(entity.getPaymentMethod())
                .docDate(entity.getDocDate())
                .postingDate(entity.getPostingDate())
                .exchangeRateType(entity.getExchangeRateType())
                .treasuryType(entity.getTreasuryType())
                .typeCreate(entity.getTypeCreate())
                .referenceTransactionId(entity.getReferenceTransactionId())
                .build();
    }

    public void updateFromDTO (Long cid, String uid, TreasuryPaymentDTO dto) {
        this.setUpdateBy(uid);
        this.setModifiedDate(Instant.now());
        this.setStatus(dto.getStatus());

        this.setTransactionTypeId(dto.getTransactionTypeId());
        this.setDocumentNumber(dto.getDocumentNumber());
        this.setFiscalYearId(dto.getFiscalYearId());
        this.setPeriodId(dto.getPeriodId());
        this.setExchangeRateType(dto.getExchangeRateType());
        this.setExchangeRate(dto.getExchangeRate());
        this.setCurrencyId(dto.getCurrencyId());
        this.setCustomerId(dto.getCustomerId());
        this.setVendorId(dto.getVendorId());
        this.setTotalAmount(dto.getTotalAmount());
        this.setTransactionAmount(dto.getTransactionAmount());
        this.setDescription(dto.getDescription());
        this.setState(dto.getState());
        this.setProcessInstanceId(dto.getProcessInstanceId());
        this.setTransactionStage(dto.getTransactionStage());

        this.setExchangeRateId(dto.getExchangeRateId());
        this.setLocalAmount(dto.getLocalAmount());
        this.setHouseBankId(dto.getHouseBankId());
        this.setAccountBankId(dto.getAccountBankId());
        this.setTreasuryProfileId(dto.getTreasuryProfileId());
        this.setReferenceNumber(dto.getReferenceNumber());
        this.setProductTypeId(dto.getProductTypeId());
        this.setPaymentMethod(dto.getPaymentMethod());
        this.setDocDate(dto.getDocDate());
        this.setPostingDate(dto.getPostingDate());
        this.setExchangeRateType(dto.getExchangeRateType());
        this.setTreasuryType(dto.getTreasuryType());
        this.setTypeCreate(dto.getTypeCreate());
        this.setReferenceTransactionId(dto.getReferenceTransactionId());
    }

    public static TreasuryPaymentDTO toTreasuryHeaderDTO(ApTransHeaderDTO request) {
        return TreasuryPaymentDTO.builder()
                .transactionTypeId(request.getTransactionTypeId())
                .documentNumber(request.getDocumentNumber())
                .fiscalYearId(request.getFiscalYearId())
                .periodId(request.getPeriodId())
                .exchangeRateType(request.getExchangeRateType())
                .exchangeRate(request.getExchangeRate())
                .currencyId(request.getFromCurrencyId())
                .state(request.getState())
                .type(request.getType())
                .transactionStage(request.getTransStage())
                .appRoot("AP")
                .apDocType(request.getApDocType())
                .vendorId(request.getVendorId())
                .houseBankId(request.getHouseBankId())
                .postingDate(request.getPostingDate())
                .exchangeRateId(request.getExchangeRateId())
                .build();
    }

    public static TreasuryPaymentDTO toTreasuryHeaderDTO(ArTransHeaderDTO request) {
        return TreasuryPaymentDTO.builder()
                .transactionTypeId(request.getTransactionTypeId())
                .documentNumber(request.getDocumentNumber())
                .fiscalYearId(request.getFiscalYearId())
                .periodId(request.getPeriodId())
                .exchangeRateType(request.getExchangeRateType())
                .exchangeRate(request.getExchangeRate())
                .currencyId(request.getFromCurrencyId())
                .state(request.getState())
                .type(request.getType())
                .transactionStage(request.getTransStage())
                .apDocType(request.getArDocType())
                .houseBankId(request.getHouseBankId())
                .customerId(request.getCustomerId())
                .postingDate(request.getPostingDate())
                .exchangeRateId(request.getExchangeRateId())
                .appRoot("AR")
                .build();
    }
}
