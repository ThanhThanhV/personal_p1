package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.ArTransHeaderDTO;
import com.xdp.erp.accounting.request.CreateArTransHeaderDTO;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;

import com.xdp.erp.accounting.utils.Constants;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.xdp.lib.annotation.IdSnowflake;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import org.springframework.data.annotation.LastModifiedDate;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ArTransHeader extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    @Column(name = "cashflow_type_id")
    private Long cashflowTypeId;
    @Column
    private Long customerId;
    private Long termId;
    private Long transactionTypeId;
    @Column
    private Long documentTypeId;
    @Column
    private Long exchangeRateId;
    @Column
    private BigDecimal exchangeRate;
    @Column
    private Integer postingType;
    @Column
    private String documentNumber;

    @Column
    private String deliveryOrderIds;

    @Column
    private String billId;

    @Column
    private String referenceDocument; 
    @Column
    private Integer cancelStatus;
    @Column
    private String rootDocumentNumber;
    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant docDate;
    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant postingDate;
    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant baseLineDate;
    @Column
    private Long periodId;

    @Column
    private String description;

    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant dueDate;

    @Column
    private Long sobId;

    @Column
    private Integer transStage;

    @Column
    private BigDecimal debitAmount;

    @Column
    private BigDecimal creditAmount;

    @Column
    private Long organizationId;

    @Column
    private Long moduleId;

    @Column
    private Integer taxCal;

    @Column
    private Long salePersonId;

    @Column
    private Integer internalTransaction;

    @Column
    private Long internalUnit;
    @Column
    private String approvedBy;
    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant approvedDate;

    @Column
    private Long taxId;

    @Column
    private Long salePersonIdReceive;
    @Column
    private Long paymentMethod;

    @Column
    private BigDecimal discountAmount;

    @Column
    private BigDecimal paymentAmount;

    @Column
    private Integer arDocType; //ar doc type 1: cong no phai thu, 2: khach hang tra truoc, 3: thu tien khach hang

    @Column
    private Long houseBankId;

    @Column
    private Long accountBank;

    @Column
    private Long fromCurrencyId;

    @Column
    private Long fiscalYearId;

    @Column
    private Boolean isClearing;

    @Column
    private Long clearingHeaderId;

    @Column
    private String printFormatNumber;

    @Column
    private Long printFormatId;



    @Column
    private String processInstanceName; // giải pháp tạm thời

    private String state;
    private String type;
    private String locale;
    private Integer valid;
    private String exchangeRateType;

    // ===== Công nợ theo hoá đơn (quản lý thu tiền ở cấp header) =====
    // Chỉ cập nhật qua HeaderClearingService (tính lại từ dữ liệu dòng), không nhận từ request/DTO.
    // Xem docs/thanh-toan-theo-hoa-don.md.

    /** Tài khoản công nợ (131x) của chứng từ; null nếu không có dòng công nợ hoặc có nhiều tài khoản. */
    @Column(name = "payable_account_id")
    private Long payableAccountId;

    /** Tổng công nợ nguyên tệ (trị tuyệt đối, đã bù trừ dòng âm). */
    @Column(name = "payable_base_amount")
    private BigDecimal payableBaseAmount;

    /** Tổng công nợ quy đổi (trị tuyệt đối, đã bù trừ dòng âm). */
    @Column(name = "payable_local_amount")
    private BigDecimal payableLocalAmount;

    /** Số đã thu / cấn trừ nguyên tệ (chứng từ đã duyệt, không bị huỷ). */
    @Column(name = "cleared_base_amount")
    private BigDecimal clearedBaseAmount;

    /** Số đã thu / cấn trừ quy đổi. */
    @Column(name = "cleared_local_amount")
    private BigDecimal clearedLocalAmount;

    /** 1 mở / 0 đóng (Constants.CONTRA_STATUS_*); null nếu chứng từ không có công nợ mở. */
    @Column(name = "clearing_status")
    private Integer clearingStatus;

    /** 1 mở / 0 khoá - đang có chứng từ nháp/chờ duyệt tham chiếu (Constants.BLOCK_STATUS_*). */
    @Column(name = "block_status")
    private Integer blockStatus;


    public static ArTransHeader of(Long cid, String uid, ArTransHeaderDTO request){
        return ArTransHeader.builder()
                .cashflowTypeId(request.getCashflowTypeId())
                .customerId(request.getCustomerId())
                .termId(request.getTermId())
                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .exchangeRate(request.getExchangeRate())
                .postingType(request.getPostingType())
                .documentNumber(request.getDocumentNumber())
                .deliveryOrderIds(request.getDeliveryOrderIds())
                .referenceDocument(request.getReferenceDocument())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .description(request.getDescription())
                .dueDate(request.getDueDate())
                .baseLineDate(request.getBaseLineDate())
                .sobId(request.getSobId())
                .houseBankId(request.getHouseBankId())
                .transStage(request.getTransStage())
                .debitAmount(request.getDebitAmount())
                .creditAmount(request.getCreditAmount())
                .moduleId(request.getModuleId())
                .taxCal(request.getTaxCal())
                .internalTransaction(request.getInternalTransaction())
                .internalUnit(request.getInternalUnit())
                .approvedBy(request.getApprovedBy())
                .approvedDate(request.getApprovedDate())
                .taxId(request.getTaxId())
                .salePersonIdReceive(request.getSalePersonIdReceive())
                .paymentMethod(request.getPaymentMethod())
                .discountAmount(request.getDiscountAmount())
                .paymentAmount(request.getPaymentAmount())
                .arDocType(request.getArDocType())
                .periodId(request.getPeriodId())
                .isClearing(request.getIsClearing())
                .clearingHeaderId(request.getClearingHeaderId())
                .cancelStatus(request.getCancelStatus() == null ? Constants.CANCEL_STATUS_NORMAL : request.getCancelStatus())
                .rootDocumentNumber(request.getRootDocumentNumber())
                .fiscalYearId(request.getFiscalYearId())
                .fromCurrencyId(request.getFromCurrencyId())
                .printFormatNumber(request.getPrintFormatNumber())
                
                .state(request.getState())
                .type(request.getType())
                .processInstanceName(request.getProcessInstanceName())
                .locale(request.getLocale())
                .valid(request.getValid())
                .exchangeRateType(request.getExchangeRateType())
                .accountBank(request.getAccountBank())
                .build();

    }

    public static ArTransHeaderDTO toDTO(ArTransHeader request){
        return ArTransHeaderDTO.builder()

                .id(request.getId())
                .cashflowTypeId(request.getCashflowTypeId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .customerId(request.getCustomerId())
                .termId(request.getTermId())
                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .exchangeRate(request.getExchangeRate())
                .postingType(request.getPostingType())
                .houseBankId(request.getHouseBankId())
                .documentNumber(request.getDocumentNumber())
                .deliveryOrderIds(request.getDeliveryOrderIds())
                .referenceDocument(request.getReferenceDocument())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .description(request.getDescription())
                .dueDate(request.getDueDate())
                .baseLineDate(request.getBaseLineDate())
                .sobId(request.getSobId())
                .transStage(request.getTransStage())
                .debitAmount(request.getDebitAmount())
                .creditAmount(request.getCreditAmount())
                .organizationId(request.getOrganizationId())
                .moduleId(request.getModuleId())
                .taxCal(request.getTaxCal())
                .salePersonId(request.getSalePersonId())
                .internalTransaction(request.getInternalTransaction())
                .internalUnit(request.getInternalUnit())
                .approvedBy(request.getApprovedBy())
                .approvedDate(request.getApprovedDate())
                .taxId(request.getTaxId())
                .salePersonIdReceive(request.getSalePersonIdReceive())
                .paymentMethod(request.getPaymentMethod())
                .discountAmount(request.getDiscountAmount())
                .paymentAmount(request.getPaymentAmount())
                .arDocType(request.getArDocType())
                .periodId(request.getPeriodId())
                .isClearing(request.getIsClearing())
                .fromCurrencyId(request.getFromCurrencyId())
                .fiscalYearId(request.getFiscalYearId())
                .clearingHeaderId(request.getClearingHeaderId())
                .cancelStatus(request.getCancelStatus())
                .rootDocumentNumber(request.getRootDocumentNumber())
                .version(request.getVersion())
                .printFormatNumber(request.printFormatNumber)
                .printFormatId(request.printFormatId)
                
                .state(request.getState())
                .type(request.getType())
                .processInstanceName(request.getProcessInstanceName())
                .locale(request.getLocale())
                .valid(request.getValid())
                .exchangeRateType(request.getExchangeRateType())
                .accountBank(request.getAccountBank())
                .build();
    }

    public ArTransHeaderDTO toDTO(){
        return toDTO(this);
    }

    public static ArTransHeaderDTO toDTOFromArTransHeader(Long cid, String uid, CreateArTransHeaderDTO request){

        return ArTransHeaderDTO.builder()
                .id(request.getId())
                .cashflowTypeId(request.getCashflowTypeId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())
                .customerId(request.getCustomerId())
                .termId(request.getTermId())
                .houseBankId(request.getHouseBankId())
                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .exchangeRateId(request.getExchangeRateId())
                .invoiceFormatId(request.getInvoiceFormatId())
                .exchangeRate(request.getExchangeRate())
                .postingType(request.getPostingType())
                .documentNumber(request.getDocumentNumber())
                .deliveryOrderIds(request.getDeliveryOrderIds())
                .referenceDocument(request.getReferenceDocument())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .periodId(request.getPeriodId())
                .baseLineDate(request.getBaseLineDate())
                .description(request.getDescription())
                .dueDate(request.getDueDate())
                .sobId(request.getSobId())
                .transStage(request.getTransStage())
                .debitAmount(request.getDebitAmount())
                .creditAmount(request.getCreditAmount())
                .organizationId(request.getOrganizationId())
                .moduleId(request.getModuleId())
                .taxCal(request.getTaxCal())
                .salePersonId(request.getSalePersonId())
                .internalTransaction(request.getInternalTransaction())
                .internalUnit(request.getInternalUnit())
                .approvedBy(request.getApprovedBy())
                .approvedDate(request.getApprovedDate())
                .taxId(request.getTaxId())
                .salePersonIdReceive(request.getSalePersonIdReceive())
                .paymentMethod(request.getPaymentMethod())
                .discountAmount(request.getDiscountAmount())
                .paymentAmount(request.getPaymentAmount())
                .arDocType(request.getArDocType())
                .isClearing(request.getIsClearing())
                .clearingHeaderId(request.getClearingHeaderId())
                .cancelStatus(request.getCancelStatus())
                .rootDocumentNumber(request.getRootDocumentNumber())
                .version(request.getVersion())
                .fromCurrencyId(request.getFromCurrencyId())
                .fiscalYearId(request.getFiscalYearId())

                .printFormatNumber(request.getPrintFormatNumber())
                .printFormatId(request.getPrintFormatId())
                
                .state(request.getState())
                .type(request.getType())
                .processInstanceName(request.getProcessInstanceName())
                .locale(request.getLocale())
                .valid(request.getValid())
                .exchangeRateType(request.getExchangeRateType())
                .accountBank(request.getAccountBank())
                .build();
    }

}

