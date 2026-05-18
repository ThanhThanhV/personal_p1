package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.InvoiceDTO;
import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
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

import java.time.Instant;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class Invoice extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private Long transHeaderId;
    @Column
    private String invoiceNumber;
    @Column
    private String invoiceSign;
    @Column
    private String invoiceFormat;
    @Column
    private Long partnerIssueId;
    @Column
    private Integer taxCategory;
    @Column
    private String type;
    @Column
    private Integer taxType;
    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant postingDate;
    @Column
    private Long srcApp;
    @Column
    private String url;
    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant invoiceDate;
    @Column
    private String invoiceAdjustmentUrl;
//    @Column
//    private String paymentStatus; // UNPAID / PAID
//    @Column
//    private Long paidAmount;
//    @Column
//    private Instant paidDate;
//    @Column
//    private String bankTransId; // trans_id từ BIDV



    public static Invoice of(InvoiceDTO request){
        return Invoice.builder()

                .transHeaderId(request.getTransHeaderId())
                .invoiceNumber(request.getInvoiceNumber())
                .invoiceSign(request.getInvoiceSign())
                .invoiceFormat(request.getInvoiceFormat())
                .partnerIssueId(request.getPartnerIssueId())
                .taxCategory(request.getTaxCategory())
                .type(request.getType())
                .taxType(request.getTaxType())
                .postingDate(request.getPostingDate())
                .srcApp(request.getSrcApp())
                .url(request.getUrl())
                .invoiceDate(request.getInvoiceDate())
                .invoiceAdjustmentUrl(request.getInvoiceAdjustmentUrl())

                .build();

    }

    public static InvoiceDTO toDTO(Invoice request){
        return InvoiceDTO.builder()

                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .transHeaderId(request.getTransHeaderId())
                .invoiceNumber(request.getInvoiceNumber())
                .invoiceSign(request.getInvoiceSign())
                .invoiceFormat(request.getInvoiceFormat())
                .partnerIssueId(request.getPartnerIssueId())
                .taxCategory(request.getTaxCategory())
                .type(request.getType())
                .url(request.getUrl())
                .invoiceDate(request.getInvoiceDate())
                .invoiceAdjustmentUrl(request.getInvoiceAdjustmentUrl())

                .build();
    }

    public InvoiceDTO toDTO(){
        return toDTO(this);
    }

}

