package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.ApTransDetailDTO;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.xdp.lib.annotation.IdSnowflake;
import org.springframework.data.annotation.LastModifiedDate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

@Data
@Entity
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ApTransDetails extends XDPBasePersistModel<Long> {

    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private Long assetId;

    @Column
    private Long apTransHeaderId;

    @Column(name = "cashflow_type_id")
    private Long cashflowTypeId;

    @Column
    private Long accountId;

    @Column
    private Integer recordType;

    @Column
    private BigDecimal localAmount;

    @Column
    private BigDecimal baseAmount;

    @Column
    private Long taxId;

    @Column
    private Boolean isTax;

    @Column
    private Long purchaseOrderId;

    @Column
    private Long purchaseOrderItemId;

    @Column
    private Integer quantity;

    @Column
    private BigDecimal transferAmount;

    @Column
    private String description;

    @Column
    private String itemName;

    @Column
    private Integer clearingStatus;

    @Column
    private Integer blockStatus;

    @Column
    private Long vendorId;

    @Column
    private Long referenceItemId;

    @Column
    private Boolean isMoney;

    @Column
    private Boolean isExchangeRateDiff;

    @Column
    private String documentNumberHeader;

    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant dueDate;

    @Column
    private Long customerId;

    @Column
    private Integer indexItem;

    @Column
    private BigDecimal taxAmount;

    @Column
    private String printFormatNumberHeader;

    @Column
    private Long invoiceId;

    @Column
    private String orgCode;

    public static ApTransDetails of(Long cid, String uid, ApTransDetailDTO request) {
        return ApTransDetails.builder()
                .cashflowTypeId(request.getCashflowTypeId())
                .assetId(request.getAssetId())
                .apTransHeaderId(request.getApTransHeaderId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .localAmount(request.getLocalAmount())
                .baseAmount(request.getBaseAmount())
                .transferAmount(request.getTransferAmount())
                .description(request.getDescription())
                .clearingStatus(request.getClearingStatus())
                .blockStatus(request.getBlockStatus())
                .vendorId(request.getVendorId())
                .customerId(request.getCustomerId())
                .documentNumberHeader(request.getDocumentNumberHeader())
                .referenceItemId(request.getReferenceItemId())
                .dueDate(request.getDueDate())
                .isMoney(request.getIsMoney())
                .isExchangeRateDiff(request.getIsExchangeRateDiff())
                .indexItem(request.getIndexItem())
                .taxId(request.getTaxId())
                .isTax(request.getIsTax())
                .purchaseOrderId(request.getPurchaseOrderId())
                .purchaseOrderItemId(request.getPurchaseOrderItemId())
                .quantity(request.getQuantity())
                .taxAmount(request.getTaxAmount())
                .printFormatNumberHeader(request.getPrintFormatNumberHeader())
                .invoiceId(request.getInvoiceId())
                .orgCode(request.getOrgCode())
                .build();

    }

    public static ApTransDetailDTO toDTO(ApTransDetails request) {
        return ApTransDetailDTO.builder()
                .id(request.getId())
                .cashflowTypeId(request.getCashflowTypeId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())
                .assetId(request.getAssetId())
                .apTransHeaderId(request.getApTransHeaderId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .localAmount(request.getLocalAmount())
                .baseAmount(request.getBaseAmount())
                .transferAmount(request.getTransferAmount())
                .description(request.getDescription())
                .clearingStatus(request.getClearingStatus())
                .blockStatus(request.getBlockStatus())
                .vendorId(request.getVendorId())
                .customerId(request.getCustomerId())
                .documentNumberHeader(request.getDocumentNumberHeader())
                .referenceItemId(request.getReferenceItemId())
                .dueDate(request.getDueDate())
                .isMoney(request.getIsMoney())
                .isExchangeRateDiff(request.getIsExchangeRateDiff())
                .indexItem(request.getIndexItem())
                .taxId(request.getTaxId())
                .isTax(request.getIsTax())
                .purchaseOrderId(request.getPurchaseOrderId())
                .purchaseOrderItemId(request.getPurchaseOrderItemId())
                .taxAmount(request.taxAmount)
                .printFormatNumberHeader(request.getPrintFormatNumberHeader())
                .orgCode(request.getOrgCode())
                .build();

    }

    public ApTransDetailDTO toDTO() {
        return toDTO(this);
    }

    public static List<ApTransDetailDTO> toDTOs(List<ApTransDetails> entities) {
        return entities.stream().map(item -> toDTO(item)).collect(Collectors.toList());
    }

    public static List<ApTransDetailDTO> toDTOsSyncSCM(List<ApTransDetails> entities) {
        return entities.stream().map(ApTransDetails::toDTOSyncSCM).collect(Collectors.toList());
    }

    public static ApTransDetailDTO toDTOSyncSCM(ApTransDetails request) {
        return ApTransDetailDTO.builder()
                .cashflowTypeId(request.getCashflowTypeId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())
                .assetId(request.getAssetId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .localAmount(requireAmount(request.getLocalAmount()))
                .baseAmount(requireAmount(request.getBaseAmount()))
                .transferAmount(requireAmount(request.getTransferAmount()))
                .description(request.getDescription())
                .clearingStatus(request.getClearingStatus())
                .blockStatus(request.getBlockStatus())
                .vendorId(request.getVendorId())
                .customerId(request.getCustomerId())
                .documentNumberHeader(request.getDocumentNumberHeader())
                .referenceItemId(request.getReferenceItemId())
                .dueDate(request.getDueDate())
                .isMoney(request.getIsMoney())
                .isExchangeRateDiff(request.getIsExchangeRateDiff())
                .indexItem(request.getIndexItem())
                .taxId(request.getTaxId())
                .isTax(request.getIsTax())
                .purchaseOrderId(request.getPurchaseOrderId())
                .purchaseOrderItemId(request.getPurchaseOrderItemId())
                .taxAmount(request.taxAmount)
                .orgCode(request.getOrgCode())
                .build();
    }

    private static BigDecimal requireAmount(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        return value.abs();
    }

}
