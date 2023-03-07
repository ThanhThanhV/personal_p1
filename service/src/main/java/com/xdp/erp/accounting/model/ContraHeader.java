package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.ContraHeaderDTO;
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
public class ContraHeader extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private Date clearingDate;
    @Column
    private BigDecimal payAmountTotal;

    @Column
    private BigDecimal transAmountTotal;

    @Column
    private BigDecimal balanceAmountTotal;




    public static ContraHeader of(Long cid, String uid, ContraHeaderDTO request){
        return ContraHeader.builder()

                .clearingDate(request.getClearingDate())
                .payAmountTotal(request.getPayAmountTotal())
                .transAmountTotal(request.getTransAmountTotal())
                .balanceAmountTotal(request.getBalanceAmountTotal())


                .build();

    }

    public static ContraHeaderDTO toDTO(ContraHeader request){
        return ContraHeaderDTO.builder()

                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .clearingDate(request.getClearingDate())
                .payAmountTotal(request.getPayAmountTotal())
                .transAmountTotal(request.getTransAmountTotal())
                .balanceAmountTotal(request.getBalanceAmountTotal())

                .build();
    }

    public ContraHeaderDTO toDTO(){
        return toDTO(this);
    }

}

