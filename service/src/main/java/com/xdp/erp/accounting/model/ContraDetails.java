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

    private Long contraHeaderId;

    private Long accountId;

    private Integer recordType;

    private BigDecimal baseAmount;

    private BigDecimal localAmount;

    private String description;

    private Long referenceItemId;

    private Integer type;

    private Long objectId;




    public static ContraDetails of(Long cid, String uid, ContraDetailsDTO request){
        return ContraDetails.builder()

                .contraHeaderId(request.getContraHeaderId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .baseAmount(request.getBaseAmount())
                .localAmount(request.getLocalAmount())
                .description(request.getDescription())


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
                .contraHeaderId(request.getContraHeaderId())
                .accountId(request.getAccountId())
                .recordType(request.getRecordType())
                .baseAmount(request.getBaseAmount())
                .localAmount(request.getLocalAmount())
                .description(request.getDescription())
                .referenceItemId(request.getReferenceItemId())
                .type(request.getType())

                .build();
    }

    public ContraDetailsDTO toDTO(){
        return toDTO(this);
    }

}

