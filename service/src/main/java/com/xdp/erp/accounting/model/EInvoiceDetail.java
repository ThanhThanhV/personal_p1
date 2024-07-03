package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.EInvoiceDTO;
import com.xdp.erp.accounting.dto.EInvoiceDetailDTO;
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
import java.util.Date;
import java.util.UUID;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class EInvoiceDetail extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    private Integer itemTypeId;
    private String itemName;
    private String unitName;
    private Double qty;
    private Double price;
    private Double amount;
    private Integer taxRateId;
    private Double taxAmount;
    private Boolean isDiscount;
    private String userDefineDetails;
    private Boolean isIncrease;



    public static EInvoiceDetail of(EInvoiceDetailDTO request){
        return EInvoiceDetail.builder()
                .id(request.getId())
                .itemTypeId(request.getItemTypeId())
                .itemName(request.getItemName())
                .unitName(request.getUnitName())
                .qty(request.getQty())
                .price(request.getPrice())
                .amount(request.getAmount())
                .taxRateId(request.getTaxRateId())
                .taxAmount(request.getTaxAmount())
                .isDiscount(request.getIsDiscount())
                .userDefineDetails(request.getUserDefineDetails())
                .isIncrease(request.getIsIncrease())

                .build();

    }

    public static EInvoiceDTO toDTO(EInvoiceDetail request){
        return EInvoiceDTO.builder()
                .id(request.getId())
                .invoiceTypeId(request.getInvoiceTypeId())
                .invoiceDate(request.getInvoiceDate())
                .buyerName(request.getBuyerName())
                .buyerTaxCode(request.getBuyerTaxCode())
                .buyerUnitName(request.getBuyerUnitName())
                .buyerAddress(request.getBuyerAddress())
                .buyerBankAccount(request.getBuyerBankAccount())
                .payMethodId(request.getPayMethodId())
                .receiveTypeId(request.getReceiveTypeId())
                .receiverEmail(request.getReceiverEmail())
                .receiverMobile(request.getReceiverMobile())
                .receiverAddress(request.getReceiverAddress())
                .receiverName(request.getReceiverName())
                .note(request.getNote())
                .userDefined(request.getUserDefined())
                .billCode(request.getBillCode())
                .currencyId(request.getCurrencyId())
                .exchangeRate(request.getExchangeRate())
                .invoiceGUID(request.getInvoiceGUID())
                .invoiceStatusId(request.getInvoiceStatusId())
                .invoiceForm(request.getInvoiceForm())
                .invoiceSerial(request.getInvoiceSerial())
                .invoiceNo(request.getInvoiceNo())
                .invoiceCode(request.getInvoiceCode())
                .signedDate(request.getSignedDate())
                .typeCreateInvoice(request.getTypeCreateInvoice())
                .originalInvoiceIdentify(request.getOriginalInvoiceIdentify())
                .build();
    }

    public EInvoiceDTO toDTO(){
        return toDTO(this);
    }

}

