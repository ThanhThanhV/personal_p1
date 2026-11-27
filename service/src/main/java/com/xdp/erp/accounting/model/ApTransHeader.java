package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.ApTransHeaderDTO;
import com.xdp.erp.accounting.request.CreateApTransHeaderDTO;

import lombok.*;
import lombok.experimental.SuperBuilder;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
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
public class ApTransHeader extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    private String code;

    @Column(name = "cashflow_type_id")
    private Long cashflowTypeId;

    @Column
    private Integer poType;

    @Column
    private Long vendorId;

    @Column
    private Long vendorPoId;

    @Column
    private Long termId;

    @Column
    private Long transactionTypeId;

    @Column
    private Long documentTypeId;

    @Column
    private Integer apType; // 1: Thanh toán, 2: Giao dịch

    @Column
    private Long exchangeRateId;

    @Column
    private BigDecimal exchangeRate;

    @Column
    private Integer postingType; // 1 - thong thuong | 2 - ghi am | 3 - ghi dao

    @Column
    private Long vatTaxId; // tax.tax_id với tax_type = 1 , 2

    @Column
    private Long citTaxId; // tax.tax_id với tax_type = 3

    @Column
    private String documentNumber;

    @Column
    private String purchaseOrderIds;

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
    private BigDecimal creditAmount;

    @Column
    private BigDecimal debitAmount;

    @Column
    private BigDecimal discountAmount;

    @Column
    private Long moduleId;

    @Column
    private Boolean taxCal;

    @Column
    private Long salePersonId;

    @Column
    private Boolean internalTransaction;

    @Column
    private Long internalUnit;

    @Column
    private Long houseBankId;

    @Column
    private Long accountBank;

    @Column
    private BigDecimal paymentAmount;

    @Column
    private Long paymentMethod;

    @Column
    private Long salePersonIdReceive; // 1 - Tien mat | 2 - Chuyen khoan

    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant baseLineDate;

    @Column
    private String approveBy;

    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant approveDate;

    @Column
    private Long invoiceId;

    @Column
    private Long fromCurrencyId;

    @Column
    private Long fiscalYearId;

    @Column
    private Boolean isClearing;

    @Builder.Default
    @Column
    private Boolean isPaymentBlock = false;

    @Column
    private Long clearingHeaderId;

    @Column
    private Integer apDocType; //ar doc type 1: cong no phai thu, 2: khach hang tra truoc, 3: thu tien khach

    @Column
    private Boolean isOrderCost; // chi phí mua hàng

    @Column
    private String printFormatNumber;

    @Column
    private Long printFormatId;

    @Column
    private Long assetId;

    @Column
    private String processInstanceName; // giải pháp tạm thời

    private String state;
    private String type;
    private String locale;

    private Integer valid;
    private String exchangeRateType;

    // ===== Công nợ theo hoá đơn (quản lý thanh toán ở cấp header) =====
    // Chỉ cập nhật qua HeaderClearingService (tính lại từ dữ liệu dòng), không nhận từ request/DTO.
    // Xem docs/thanh-toan-theo-hoa-don.md.

    /** Tài khoản công nợ (331x) của chứng từ; null nếu không có dòng công nợ hoặc có nhiều tài khoản. */
    @Column(name = "payable_account_id")
    private Long payableAccountId;

    /** Tổng công nợ nguyên tệ (trị tuyệt đối, đã bù trừ dòng âm). */
    @Column(name = "payable_base_amount")
    private BigDecimal payableBaseAmount;

    /** Tổng công nợ quy đổi (trị tuyệt đối, đã bù trừ dòng âm). */
    @Column(name = "payable_local_amount")
    private BigDecimal payableLocalAmount;

    /** Số đã thanh toán / cấn trừ nguyên tệ (chứng từ đã duyệt, không bị huỷ). */
    @Column(name = "cleared_base_amount")
    private BigDecimal clearedBaseAmount;

    /** Số đã thanh toán / cấn trừ quy đổi. */
    @Column(name = "cleared_local_amount")
    private BigDecimal clearedLocalAmount;

    /** 1 mở / 0 đóng (Constants.CONTRA_STATUS_*); null nếu chứng từ không có công nợ mở. */
    @Column(name = "clearing_status")
    private Integer clearingStatus;

    /** 1 mở / 0 khoá - đang có chứng từ nháp/chờ duyệt tham chiếu (Constants.BLOCK_STATUS_*). */
    @Column(name = "block_status")
    private Integer blockStatus;
    public static ApTransHeader of(Long cid, String uid, ApTransHeaderDTO request) {
        return ApTransHeader.builder()
                .cashflowTypeId(request.getCashflowTypeId())
                .assetId(request.getAssetId())
                .poType(request.getPoType())
                .vendorId(request.getVendorId())
                .vendorPoId(request.getVendorPoId())
                .termId(request.getTermId())
                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .apType(request.getApType())
                .exchangeRateId(request.getExchangeRateId())
                .fromCurrencyId(request.getFromCurrencyId())
                .exchangeRate(request.getExchangeRate())
                .postingType(request.getPostingType())
                .vatTaxId(request.getVatTaxId())
                .citTaxId(request.getCitTaxId())
                .documentNumber(request.getDocumentNumber())
                .purchaseOrderIds(request.getPurchaseOrderIds())
                .referenceDocument(request.getReferenceDocument())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .periodId(request.getPeriodId())
                .description(request.getDescription())
                .dueDate(request.getDueDate())
                .sobId(request.getSobId())
                .transStage(request.getTransStage())
                .creditAmount(request.getCreditAmount())
                .debitAmount(request.getDebitAmount())
                .discountAmount(request.getDiscountAmount())
                .moduleId(request.getModuleId())
                .taxCal(request.getTaxCal())
                .salePersonId(request.getSalePersonId())
                .internalTransaction(request.getInternalTransaction())
                .internalUnit(request.getInternalUnit())
                .houseBankId(request.getHouseBankId())
                .paymentAmount(request.getPaymentAmount())
                .paymentMethod(request.getPaymentMethod())
                .salePersonIdReceive(request.getSalePersonIdReceive())
                .baseLineDate(request.getBaseLineDate())
                .approveBy(request.getApproveBy())
                .approveDate(request.getApproveDate())
                .invoiceId(request.getInvoiceId())
                .apDocType(request.getApDocType())
                .isClearing(request.getIsClearing())
                .clearingHeaderId(request.getClearingHeaderId())
                .cancelStatus(request.getCancelStatus())
                .rootDocumentNumber(request.getRootDocumentNumber())
                .accountBank(request.getAccountBank())
                .isPaymentBlock(request.getIsPaymentBlock() != null ? request.getIsPaymentBlock() : false)
                .isOrderCost(request.getIsOrderCost())

                .state(request.getState())
                .type(request.getType())
                .processInstanceName(request.getProcessInstanceName())
                .locale(request.getLocale())
                .valid(request.getValid())
                .exchangeRateType(request.getExchangeRateType())
                .build();
    }

    public static ApTransHeaderDTO toDTO(ApTransHeader request) {
        return ApTransHeaderDTO.builder()
                .id(request.getId())
                .cashflowTypeId(request.getCashflowTypeId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .vendorId(request.getVendorId())
                .assetId(request.getAssetId())
                .poType(request.getPoType())
                .vendorPoId(request.getVendorPoId())
                .termId(request.getTermId())
                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .apType(request.getApType())
                .exchangeRateId(request.getExchangeRateId())
                .exchangeRate(request.getExchangeRate())
                .postingType(request.getPostingType())
                .vatTaxId(request.getVatTaxId())
                .citTaxId(request.getCitTaxId())
                .documentNumber(request.getDocumentNumber())
                .purchaseOrderIds(request.getPurchaseOrderIds())
                .referenceDocument(request.getReferenceDocument())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .periodId(request.getPeriodId())
                .description(request.getDescription())
                .dueDate(request.getDueDate())
                .sobId(request.getSobId())
                .transStage(request.getTransStage())
                .creditAmount(request.getCreditAmount())
                .debitAmount(request.getDebitAmount())
                .discountAmount(request.getDiscountAmount())
                .moduleId(request.getModuleId())
                .taxCal(request.getTaxCal())
                .salePersonId(request.getSalePersonId())
                .internalTransaction(request.getInternalTransaction())
                .internalUnit(request.getInternalUnit())
                .houseBankId(request.getHouseBankId())
                .paymentAmount(request.getPaymentAmount())
                .paymentMethod(request.getPaymentMethod())
                .salePersonIdReceive(request.getSalePersonIdReceive())
                .baseLineDate(request.getBaseLineDate())
                .approveBy(request.getApproveBy())
                .approveDate(request.getApproveDate())
                .invoiceId(request.getInvoiceId())
                .apDocType(request.getApDocType())
                .isClearing(request.getIsClearing())
                .fiscalYearId(request.getFiscalYearId())
                .fromCurrencyId(request.getFromCurrencyId())
                .clearingHeaderId(request.getClearingHeaderId())
                .cancelStatus(request.getCancelStatus())
                .rootDocumentNumber(request.getRootDocumentNumber())
                .accountBank(request.getAccountBank())
                .isPaymentBlock(request.getIsPaymentBlock())
                .version(request.getVersion())
                .isOrderCost(request.getIsOrderCost())
                .printFormatId(request.getPrintFormatId())
                .printFormatNumber(request.getPrintFormatNumber())
                
                .processInstanceName(request.getProcessInstanceName())
                .state(request.getState())
                .type(request.getType())
                .locale(request.getLocale())
                .valid(request.getValid())
                .exchangeRateType(request.getExchangeRateType())
                .build();
    }

    public ApTransHeaderDTO toDTO() {return toDTO(this);}

    public static ApTransHeaderDTO toDTOFromApTransHeader(Long cid, String uid, CreateApTransHeaderDTO request){
        return ApTransHeaderDTO.builder()
                .id(request.getId())
                .cashflowTypeId(request.getCashflowTypeId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())
                .vendorId(request.getVendorId())
                .assetId(request.getAssetId())
                .poType(request.getPoType())
                .vendorPoId(request.getVendorPoId())
                .termId(request.getTermId())
                .transactionTypeId(request.getTransactionTypeId())
                .documentTypeId(request.getDocumentTypeId())
                .apType(request.getApType())
                .exchangeRateId(request.getExchangeRateId())
                .fromCurrencyId(request.getFromCurrencyId())
                .exchangeRate(request.getExchangeRate())
                .postingType(request.getPostingType())
                .vatTaxId(request.getVatTaxId())
                .citTaxId(request.getCitTaxId())
                .documentNumber(request.getDocumentNumber())
                .purchaseOrderIds(request.getPurchaseOrderIds())
                .referenceDocument(request.getReferenceDocument())
                .docDate(request.getDocDate())
                .postingDate(request.getPostingDate())
                .periodId(request.getPeriodId())
                .description(request.getDescription())
                .dueDate(request.getDueDate())
                .sobId(request.getSobId())
                .invoiceFormatId(request.getInvoiceFormatId())
                .transStage(request.getTransStage())
                .creditAmount(request.getCreditAmount())
                .debitAmount(request.getDebitAmount())
                .discountAmount(request.getDiscountAmount())
                .moduleId(request.getModuleId())
                .taxCal(request.getTaxCal())
                .salePersonId(request.getSalePersonId())
                .internalTransaction(request.getInternalTransaction())
                .internalUnit(request.getInternalUnit())
                .houseBankId(request.getHouseBankId())
                .paymentAmount(request.getPaymentAmount())
                .paymentMethod(request.getPaymentMethod())
                .salePersonIdReceive(request.getSalePersonIdReceive())
                .baseLineDate(request.getBaseLineDate())
                .approveBy(request.getApproveBy())
                .approveDate(request.getApproveDate())
                .invoiceId(request.getInvoiceId())
                .apDocType(request.getApDocType())
                .isClearing(request.getIsClearing())
                .clearingHeaderId(request.getClearingHeaderId())
                .cancelStatus(request.getCancelStatus())
                .rootDocumentNumber(request.getRootDocumentNumber())
                .accountBank(request.getAccountBank())
                .isPaymentBlock(request.getIsPaymentBlock())
                .version(request.getVersion())
                .isOrderCost(request.getIsOrderCost())
                .printFormatId(request.getPrintFormatId())
                .printFormatNumber(request.getPrintFormatNumber())
                
                .processInstanceName(request.getProcessInstanceName())
                .state(request.getState())
                .type(request.getType())
                .locale(request.getLocale())
                .valid(request.getValid())
                .exchangeRateType(request.getExchangeRateType())
                .build();
    }
}
