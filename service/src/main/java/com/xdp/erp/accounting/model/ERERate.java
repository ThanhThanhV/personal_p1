package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.oldMd.ERERateDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
@Table(name = "ere_rate")
public class ERERate extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id", strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private Long exchangeRateEvaluateId;

    @Column
    private Long exchangeRateId;

    @Column
    private Long currencyId;

    @Column
    private BigDecimal exchangeRate;

    public static ERERate of(Long cid, String uid, ERERateDTO request) {
        return ERERate.builder()
                .exchangeRateEvaluateId(request.getExchangeRateEvaluateId())
                .build();

    }

    public static ERERateDTO toDTO(ERERate request) {
        return ERERateDTO.builder()
                .createBy(request.getCreateBy())
                .updateBy(request.getUpdateBy())
                .modifiedDate(request.getModifiedDate())
                .createDate(request.getCreateDate())
                .id(request.getId())
                .status(request.getStatus())

                .currencyId(request.getCurrencyId())
                .exchangeRate(request.getExchangeRate())
                .exchangeRateEvaluateId(request.getExchangeRateEvaluateId())
                .build();
    }

    public ERERateDTO toDTO(){
        return toDTO(this);
    }
}

