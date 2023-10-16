package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.ArTransHeaderDTO;
import com.xdp.erp.accounting.dto.InvoiceDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.math.BigDecimal;
import java.util.Date;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class Invoice extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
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
    private Long invoicingPartyId;
    @Column
    private Long partnerIssueId;
    @Column
    private Integer taxCategory;
    @Column
    private String type;



    public static Invoice of(Long cid, String uid, InvoiceDTO request){
        return Invoice.builder()

                .transHeaderId(request.getTransHeaderId())
                .invoiceNumber(request.getInvoiceNumber())
                .invoiceSign(request.getInvoiceSign())
                .invoiceFormat(request.getInvoiceFormat())
                .invoicingPartyId(request.getInvoicingPartyId())
                .partnerIssueId(request.getPartnerIssueId())
                .taxCategory(request.getTaxCategory())
                .type(request.getType())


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
                .invoicingPartyId(request.getInvoicingPartyId())
                .partnerIssueId(request.getPartnerIssueId())
                .taxCategory(request.getTaxCategory())
                .type(request.getType())

                .build();
    }

    public InvoiceDTO toDTO(){
        return toDTO(this);
    }

}

