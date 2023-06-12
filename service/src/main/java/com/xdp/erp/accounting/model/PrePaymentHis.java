package com.xdp.erp.accounting.model;

import com.xdp.erp.md.share.base.XDPBasePersistModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.*;
import java.math.BigDecimal;
import java.util.Date;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "pre_payment_his")
@EqualsAndHashCode(callSuper = false)
public class PrePaymentHis extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private Long prepaymentId;
    @Column
    private Long periodId;
    @Column
    private String sequence;
    @Column
    private BigDecimal allowcationInit;
    @Column
    private BigDecimal allowcationAmt;
    @Column
    private BigDecimal allowcationRemain;
}

