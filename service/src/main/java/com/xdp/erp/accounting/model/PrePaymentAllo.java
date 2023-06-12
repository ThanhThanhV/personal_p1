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
@Table(name = "pre_payment_allo")
@EqualsAndHashCode(callSuper = false)
public class PrePaymentAllo extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private Long prepaymentSettingId;
    @Column
    private Long segment1_object_id;
    @Column
    private Long segment2_object_id;
    @Column
    private Long segment3_object_id;
    @Column
    private Long segment4_object_id;
    @Column
    private Long segment5_object_id;
    @Column
    private Long segment6_object_id;
    @Column
    private Long segment7_object_id;
    @Column
    private Long segment8_object_id;
    @Column
    private Long segment9_object_id;
    @Column
    private Long segment10_object_id;
}

