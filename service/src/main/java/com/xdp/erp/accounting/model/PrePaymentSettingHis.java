package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.xdp.lib.annotation.IdSnowflake;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "pre_payment_setting_his")
@EqualsAndHashCode(callSuper = false)
public class PrePaymentSettingHis extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private Long prepaymentHisId;
    @Column
    private Long prepaymentItemId;
    @Column
    private BigDecimal allowcationAmt;
}

