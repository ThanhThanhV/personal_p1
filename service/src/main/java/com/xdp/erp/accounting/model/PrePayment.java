package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.xdp.lib.annotation.IdSnowflake;

import jakarta.persistence.*;
import org.springframework.data.annotation.LastModifiedDate;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "pre_payment")
@EqualsAndHashCode(callSuper = false)
public class PrePayment extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private String prepaymentCode;
    @Column
    private String prepaymentName;
    @Column
    private Integer prepaymentType;
    @Column
    private Long transactionTypeId;
    @Column
    private Long documentTypeId;
    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant startDate;
    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant endDate;
    @Column
    private Long currencyId;
    @Column(name = "prepayment_sumamt")
    private BigDecimal prepaymentSum;
    @Column
    private String description;
    @Column
    private Integer prepaymentMethod;
    @Column
    private Long prepaymentAcct;
    @Column
    private Long referenceId;
    @Column
    private Integer recordType;
    @Column
    private Long controllingAreaId;
    @Column
    private Long segment1ObjectId;
    @Column
    private Long segment2ObjectId;
    @Column
    private Long segment3ObjectId;
    @Column
    private Long segment4ObjectId;
    @Column
    private Long segment5ObjectId;
    @Column
    private Long segment6ObjectId;
    @Column
    private Long segment7ObjectId;
    @Column
    private Long segment8ObjectId;
    @Column
    private Long segment9ObjectId;
    @Column
    private Long segment10ObjectId;
    @Column
    private Long activityCenterObjectId;
    @Column
    private Long coaId;
    @Column
    private Long sobId;
    @Column
    private Integer allowStatus;
    @Column(name = "num_period")
    private Integer numPeriodAllo;
    @Column
    private Integer actionAllo;
}

