package com.xdp.erp.accounting.model;


import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.dto.AccountForwardRefDTO;
import com.xdp.erp.md.share.dto.AccountRefDTO;
import com.xdp.erp.md.share.dto.CarryForwardDTO;
import com.xdp.erp.md.share.dto.CarryForwardItemDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import jakarta.persistence.Column;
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
public class CarryForwardItem extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id", strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private String year;

    @Column
    private String month;

    @Column
    private Integer accountForwardType;

    @Column
    private String description;

    @Column
    private Long accountIdSender;

    @Column
    private Long accountIdReceiver;

    @Column
    private BigDecimal localAmount;
    @Column
    private Integer sequence;

    @Column
    private Long carryForwardId;




    public static CarryForwardItemDTO toDTO(CarryForwardItem request) {
        return CarryForwardItemDTO.builder()
                .id(request.getId())
                .status(request.getStatus())
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())

                .year(request.getYear())
                .month(request.getMonth())
                .accountForwardType(request.getAccountForwardType())
                .description(request.getDescription())
                .accountIdSender(request.getAccountIdSender())
                .accountIdReceiver(request.getAccountIdReceiver())
                .sequence(request.getSequence())
                .localAmount(request.getLocalAmount())
                .carryForwardId(request.getCarryForwardId())
                .build();
    }
    public static CarryForwardItem of(Long cid, String uid, CarryForwardItemDTO request) {
        return CarryForwardItem.builder()

                .year(request.getYear())
                .month(request.getMonth())
                .accountForwardType(request.getAccountForwardType())
                .description(request.getDescription())
                .accountIdSender(request.getAccountIdSender())
                .accountIdReceiver(request.getAccountIdReceiver())
                .sequence(request.getSequence())
                .localAmount(request.getLocalAmount())
                .carryForwardId(request.getCarryForwardId())

                .build();

    }

    public CarryForwardItemDTO toDTO() {
        return toDTO(this);
    }
}


