package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.ClearingDetailsDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import java.math.BigDecimal;
import java.util.Date;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ClearingDetails extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    private Long clearingHeaderId;

    private Long accountId;

    private Integer recordType;

    private BigDecimal baseAmount;

    private BigDecimal localAmount;

    private BigDecimal transferAmount;

    private String description;

    private Long referenceItemId;

    private Date dueDate;

    private Integer clearingStatus;

    private String documentNumberHeader;

    private Long customerId;

    private Long vendorId;

    private Long invoiceId;




    public static ClearingDetails of(Long cid, String uid, ClearingDetailsDTO request){
        return ClearingDetails.builder()

                .clearingHeaderId(request.getClearingHeaderId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .clearingStatus(request.getClearingStatus())
                .customerId(request.getCustomerId())
                .vendorId(request.getVendorId())
                .documentNumberHeader(request.getDocumentNumberHeader())
                .baseAmount(request.getBaseAmount())
                .localAmount(request.getLocalAmount())
                .transferAmount(request.getTransferAmount())
                .dueDate(request.getDueDate())
                .description(request.getDescription())
                .invoiceId(request.getInvoiceId())


                .build();

    }

    public static ClearingDetailsDTO toDTO(ClearingDetails request){
        return ClearingDetailsDTO.builder()

                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .ClearingHeaderId(request.getClearingHeaderId())
                .ClearingHeaderId(request.getClearingHeaderId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .baseAmount(request.getBaseAmount())
                .localAmount(request.getLocalAmount())
                .transferAmount(request.getTransferAmount())
                .clearingStatus(request.getClearingStatus())
                .customerId(request.getCustomerId())
                .vendorId(request.getVendorId())
                .documentNumberHeader(request.getDocumentNumberHeader())
                .description(request.getDescription())
                .dueDate(request.getDueDate())
                .referenceItemId(request.getReferenceItemId())
                .invoiceId(request.getInvoiceId())

                .build();
    }

    public ClearingDetailsDTO toDTO(){
        return toDTO(this);
    }

}

