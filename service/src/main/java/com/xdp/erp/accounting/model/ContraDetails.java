package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.ContraDetailsDTO;
import com.xdp.erp.accounting.dto.ContraHeaderDTO;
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
public class ContraDetails extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private Long contraHeaderId;

    @Column
    private Long apPaymentItemId;

    @Column
    private Long apTransItemId;

    @Column
    private Long arPaymentItemId;

    @Column
    private Long arTransItemId;

    @Column
    private BigDecimal payAmount;

    @Column
    private BigDecimal transAmount;

    @Column
    private BigDecimal balanceAmount;




    public static ContraDetails of(Long cid, String uid, ContraDetailsDTO request){
        return ContraDetails.builder()

                .contraHeaderId(request.getContraHeaderId())
                .apPaymentItemId(request.getApPaymentItemId())
                .apTransItemId(request.getApTransItemId())
                .arPaymentItemId(request.getArPaymentItemId())
                .arTransItemId(request.getArTransItemId())
                .payAmount(request.getPayAmount())
                .transAmount(request.getTransAmount())
                .balanceAmount(request.getBalanceAmount())



                .build();

    }

    public static ContraDetailsDTO toDTO(ContraDetails request){
        return ContraDetailsDTO.builder()

                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .contraHeaderId(request.getContraHeaderId())
                .apPaymentItemId(request.getApPaymentItemId())
                .apTransItemId(request.getApTransItemId())
                .arPaymentItemId(request.getArPaymentItemId())
                .arTransItemId(request.getArTransItemId())
                .payAmount(request.getPayAmount())
                .transAmount(request.getTransAmount())
                .balanceAmount(request.getBalanceAmount())

                .build();
    }

    public ContraDetailsDTO toDTO(){
        return toDTO(this);
    }

}

