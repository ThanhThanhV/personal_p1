package com.xdp.erp.accounting.model;

import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.dto.CoElementDetailDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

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
//    @Column
//    private Long segment1ObjectId;
//    @Column
//    private Long segment2ObjectId;
//    @Column
//    private Long segment3ObjectId;
//    @Column
//    private Long segment4ObjectId;
//    @Column
//    private Long segment5ObjectId;
//    @Column
//    private Long segment6ObjectId;
//    @Column
//    private Long segment7ObjectId;
//    @Column
//    private Long segment8ObjectId;
//    @Column
//    private Long segment9ObjectId;
//    @Column
//    private Long segment10ObjectId;
    @Column
    private Long activityCenterObjectId;
    private Long controllingAreaId;
}

