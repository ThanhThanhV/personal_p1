package com.xdp.erp.accounting.model;

import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.dto.EREObjectDTO;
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

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class EREObject extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id", strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private Long exRateEvaluateId;

    @Column
    private Long objectId;

    @Column
    private Integer reconAccountType; //1:Tài sản , 2: Tài khoản thông thường, 3: Khách hàng, 4: Nhà cung cấp  //objectType

    public static EREObject of(Long cid, String uid, EREObjectDTO request) {
        return EREObject.builder()
                .objectId(request.getObjectId())
                .reconAccountType(request.getReconAccountType())
                .build();
    }

    public static EREObjectDTO toDTO(EREObject request) {
        return EREObjectDTO.builder()
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())
                .id(request.getId())
                .status(request.getStatus())

                .exRateEvaluateId(request.getExRateEvaluateId())
                .objectId(request.getObjectId())
                .reconAccountType(request.getReconAccountType())
                .build();
    }

    public EREObjectDTO toDTO(){
        return toDTO(this);
    }
}

