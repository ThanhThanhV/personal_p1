package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.ArPaymentDetailsDTO;
import com.xdp.erp.accounting.dto.ArTransDetailsDTO;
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

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ArPaymentDetails extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private Long arPaymentHeaderId;

    @Column
    private Long accountId;
    @Column
    private Integer recordType;

    @Column
    private BigDecimal localAmount;

    @Column
    private BigDecimal baseAmount;
    @Column
    private String description;
    
    public static ArPaymentDetails of(Long cid, String uid, ArPaymentDetailsDTO request){
        return ArPaymentDetails.builder()

                .arPaymentHeaderId(request.getArPaymentHeaderId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .localAmount(request.getLocalAmount())
                .baseAmount(request.getBaseAmount())
                .description(request.getDescription())


                .build();

    }

    public static ArPaymentDetailsDTO toDTO(ArPaymentDetails request){

        return ArPaymentDetailsDTO.builder()
                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())


                .arPaymentHeaderId(request.getArPaymentHeaderId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .localAmount(request.getLocalAmount())
                .baseAmount(request.getBaseAmount())
                .description(request.getDescription())
                .build();
    }

    public ArPaymentDetailsDTO toDTO(){
        return toDTO(this);
    }

}

