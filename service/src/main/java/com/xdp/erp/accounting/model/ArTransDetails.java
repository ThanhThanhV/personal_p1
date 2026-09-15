package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.ArTransDetailsDTO;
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

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ArTransDetails extends XDPBasePersistModel<Long> {

    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private Long arTransHeaderId;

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
    private BigDecimal transferAmount;

    @Column
    private String description;

    @Column
    private Integer clearingStatus;

    @Column
    private Integer blockStatus;

    @Column
    private Long customerId;

    @Column
    private String documentNumberHeader;

    @Column
    private Long referenceItemId;

    @Column
    private Boolean isMoney;

    @Column
    private Boolean isExchangeRateDiff;

    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant dueDate;

    @Column
    private Long vendorId;

    @Column
    private Long taxId;

    @Column
    private Boolean isTax;

    @Column
    private Long deliveryOrderId;

    @Column
    private Long deliveryOrderItemId;

    @Column
    private Integer quantity;

    @Column
    private Integer indexItem;

    @Column
    private String printFormatNumberHeader;

    @Column
    private Long invoiceId;

    public static ArTransDetails of(Long cid, String uid, ArTransDetailsDTO request){
        return ArTransDetails.builder()
                .cashflowTypeId(request.getCashflowTypeId())
                .arTransHeaderId(request.getArTransHeaderId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .localAmount(request.getLocalAmount())
                .baseAmount(request.getBaseAmount())
                .transferAmount(request.getTransferAmount())
                .description(request.getDescription())
                .clearingStatus(request.getClearingStatus())
                .blockStatus(request.getBlockStatus())
                .customerId(request.getCustomerId())
                .documentNumberHeader(request.getDocumentNumberHeader())
                .referenceItemId(request.getReferenceItemId())
                .vendorId(request.getVendorId())
                .taxId(request.getTaxId())
                .isTax(request.getIsTax())
                .deliveryOrderId(request.getDeliveryOrderId())
                .deliveryOrderItemId(request.getDeliveryOrderItemId())
                .quantity(request.getQuantity())
                .dueDate(request.getDueDate())
                .isMoney(request.getIsMoney())
                .isExchangeRateDiff(request.getIsExchangeRateDiff())
                .indexItem(request.getIndexItem())
                .printFormatNumberHeader(request.getPrintFormatNumberHeader())
                .invoiceId(request.getInvoiceId())
                .build();

    }

    public static ArTransDetailsDTO toDTO(ArTransDetails request){

        return ArTransDetailsDTO.builder()
                .id(request.getId())
                .cashflowTypeId(request.getCashflowTypeId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())
                .arTransHeaderId(request.getArTransHeaderId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .localAmount(request.getLocalAmount())
                .baseAmount(request.getBaseAmount())
                .transferAmount(request.getTransferAmount())
                .description(request.getDescription())
                .clearingStatus(request.getClearingStatus())
                .blockStatus(request.getBlockStatus())
                .customerId(request.getCustomerId())
                .documentNumberHeader(request.getDocumentNumberHeader())
                .referenceItemId(request.getReferenceItemId())
                .vendorId(request.getVendorId())
                .taxId(request.getTaxId())
                .isTax(request.getIsTax())
                .deliveryOrderId(request.getDeliveryOrderId())
                .deliveryOrderItemId(request.getDeliveryOrderItemId())
                .quantity(request.getQuantity())
                .dueDate(request.getDueDate())
                .isMoney(request.getIsMoney())
                .isExchangeRateDiff(request.getIsExchangeRateDiff())
                .indexItem(request.getIndexItem())
                .printFormatNumberHeader(request.getPrintFormatNumberHeader())
                .invoiceId(request.getInvoiceId())
                .build();
    }

    public ArTransDetailsDTO toDTO(){
        return toDTO(this);
    }

    public static List<ArTransDetailsDTO> toDTOs(List<ArTransDetails> entities) {
        return entities.stream().map(item -> toDTO(item)).collect(Collectors.toList());
    }

    public static List<ArTransDetailsDTO> toDTOsSyncSCM(List<ArTransDetails> entities) {
        return entities.stream().map(ArTransDetails::toDTOSyncSCM).collect(Collectors.toList());
    }

    public static ArTransDetailsDTO toDTOSyncSCM(ArTransDetails request){

        return ArTransDetailsDTO.builder()
                .cashflowTypeId(request.getCashflowTypeId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .localAmount(requireAmount(request.getLocalAmount()))
                .baseAmount(requireAmount(request.getBaseAmount()))
                .transferAmount(requireAmount(request.getTransferAmount()))
                .description(request.getDescription())
                .referenceItemId(request.getReferenceItemId())
                .isTax(request.getIsTax())

                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .clearingStatus(request.getClearingStatus())
                .blockStatus(request.getBlockStatus())
                .customerId(request.getCustomerId())
                .vendorId(request.getVendorId())
                .taxId(request.getTaxId())
                .deliveryOrderId(request.getDeliveryOrderId())
                .deliveryOrderItemId(request.getDeliveryOrderItemId())
                .quantity(request.getQuantity())
                .dueDate(request.getDueDate())
                .isMoney(request.getIsMoney())
                .isExchangeRateDiff(request.getIsExchangeRateDiff())
                .indexItem(request.getIndexItem())
                .build();
    }

    private static BigDecimal requireAmount(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        return value.abs();
    }

}

