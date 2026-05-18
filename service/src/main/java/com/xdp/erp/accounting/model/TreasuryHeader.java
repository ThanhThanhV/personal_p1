package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
import com.xdp.erp.accounting.dto.ArTransHeaderDTO;
import com.xdp.erp.accounting.dto.TreasuryHeaderDTO;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import com.xdp.workflow.sdk.model.WorkflowProcess;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.xdp.lib.annotation.IdSnowflake;
import org.springframework.data.annotation.LastModifiedDate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.Instant;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "treasury_header")
@EqualsAndHashCode(callSuper = false)
public class TreasuryHeader extends XDPBasePersistModel<Long> implements WorkflowProcess {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    private Long transactionTypeId;  // loai giao dich
    private String documentNumber;  // so chung tu
    private Long fiscalYearId;  // nam tai chinh
    private Long periodId;  // ky
    private String exchangeRateType;  // loai ty gia
    private BigDecimal exchangeRate;  // ty gia
    private Long exchangeRateId;
    private Long currencyId;  // loai tien
    private Long bankProductTypeId;  //ma loai dau tu tai chinh
    private Long houseBankId;  // ngan hang
    private Long accountBankId;  // tai khoan ngan hang
    private Long customerId;  // khach hang
    private Long vendorId;  // nha cung cap
    private BigDecimal totalAmount;  // tong so tien
    private BigDecimal transactionAmount;  // so tien giao dich
    private String description;  // mo ta
    private Integer transactionStage;
    private Long processInstanceId;
    private String type;
    private String state;
    private String bill;
    private Integer billType;
    private Integer apDocType;
    private String appRoot;
    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant postingDate;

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
                .exchangeRateType(request.getExchangeRateType())
                .exchangeRate(request.getExchangeRate())
                .currencyId(request.getCurrencyId())
                .bankProductTypeId(request.getBankProductTypeId())
                .houseBankId(request.getHouseBankId())
                .accountBankId(request.getAccountBankId())
                .customerId(request.getCustomerId())
                .vendorId(request.getVendorId())
                .totalAmount(request.getTotalAmount())
                .transactionAmount(request.getTransactionAmount())
                .description(request.getDescription())
                .processInstanceId(request.getProcessInstanceId())
                .state(request.getState())
                .type(request.getType())
                .transactionStage(request.getTransactionStage())
                .bill(request.getBill())
                .appRoot(request.getAppRoot())
                .apDocType(request.getApDocType())
                .exchangeRateId(request.getExchangeRateId())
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
                .exchangeRateType(dto.getExchangeRateType())
                .exchangeRate(dto.getExchangeRate())
                .currencyId(dto.getCurrencyId())
                .bankProductTypeId(dto.getBankProductTypeId())
                .houseBankId(dto.getHouseBankId())
                .accountBankId(dto.getAccountBankId())
                .customerId(dto.getCustomerId())
                .vendorId(dto.getVendorId())
                .totalAmount(dto.getTotalAmount())
                .transactionAmount(dto.getTransactionAmount())
                .description(dto.getDescription())
                .state(dto.getState())
                .processInstanceId(dto.getProcessInstanceId())
                .transactionStage(dto.getTransactionStage())
                .bill(dto.getBill())
                .appRoot(dto.getAppRoot())
                .apDocType(dto.getApDocType())
                .exchangeRateId(dto.getExchangeRateId())
                .build();
    }

    public static TreasuryHeaderDTO toDTO (TreasuryHeader entity) {
        return TreasuryHeaderDTO.builder()
                .id(entity.getId())
                .transactionTypeId(entity.getTransactionTypeId())
                .documentNumber(entity.getDocumentNumber())
                .fiscalYearId(entity.getFiscalYearId())
                .periodId(entity.getPeriodId())
                .exchangeRateType(entity.getExchangeRateType())
                .exchangeRate(entity.getExchangeRate())
                .currencyId(entity.getCurrencyId())
                .bankProductTypeId(entity.getBankProductTypeId())
                .houseBankId(entity.getHouseBankId())
                .accountBankId(entity.getAccountBankId())
                .customerId(entity.getCustomerId())
                .vendorId(entity.getVendorId())
                .totalAmount(entity.getTotalAmount())
                .transactionAmount(entity.getTransactionAmount())
                .description(entity.getDescription())
                .processInstanceId(entity.getProcessInstanceId())
                .state(entity.getState())
                .type(entity.getType())
                .bill(entity.getBill())
                .appRoot(entity.getAppRoot())
                .apDocType(entity.getApDocType())
                .exchangeRateId(entity.getExchangeRateId())
                .build();
    }

    public void updateFromDTO (Long cid, String uid, TreasuryHeaderDTO dto) {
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
        this.setBankProductTypeId(dto.getBankProductTypeId());
        this.setHouseBankId(dto.getHouseBankId());
        this.setAccountBankId(dto.getAccountBankId());
        this.setCustomerId(dto.getCustomerId());
        this.setVendorId(dto.getVendorId());
        this.setTotalAmount(dto.getTotalAmount());
        this.setTransactionAmount(dto.getTransactionAmount());
        this.setDescription(dto.getDescription());
        this.setState(dto.getState());
        this.setProcessInstanceId(dto.getProcessInstanceId());
        this.setTransactionStage(dto.getTransactionStage());
        this.setAppRoot(dto.getAppRoot());
        this.setApDocType(dto.getApDocType());
        this.setExchangeRateId(dto.getExchangeRateId());
        this.setBill(dto.getBill());
    }

    public static TreasuryHeaderDTO toTreasuryHeaderDTO(ApTransHeaderDTO request) {
        return TreasuryHeaderDTO.builder()
                .transactionTypeId(request.getTransactionTypeId())
                .documentNumber(request.getDocumentNumber())
                .fiscalYearId(request.getFiscalYearId())
                .periodId(request.getPeriodId())
                .exchangeRateType(request.getExchangeRateType())
                .exchangeRate(request.getExchangeRate())
                .currencyId(request.getFromCurrencyId())
                .processInstanceId(request.getProcessInstanceId())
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

    public static TreasuryHeaderDTO toTreasuryHeaderDTO(ArTransHeaderDTO request) {
        return TreasuryHeaderDTO.builder()
                .transactionTypeId(request.getTransactionTypeId())
                .documentNumber(request.getDocumentNumber())
                .fiscalYearId(request.getFiscalYearId())
                .periodId(request.getPeriodId())
                .exchangeRateType(request.getExchangeRateType())
                .exchangeRate(request.getExchangeRate())
                .currencyId(request.getFromCurrencyId())
                .processInstanceId(request.getProcessInstanceId())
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
