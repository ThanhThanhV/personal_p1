package com.xdp.erp.accounting.model;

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
@Table(name = "offsetting_account_item")
@EqualsAndHashCode(callSuper = false)
public class OffsettingAccountItem extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private Long offsetHeaderId;
    @Column
    private Long debitAcct;

    @Column
    private Long creditAcct;

    @Column
    private BigDecimal localAmount;

    @Column
    private BigDecimal transactionAmount;

    @Column
    private Integer postingType;

    @Column
    private Long referenceDebitId;

    @Column
    private Long referenceCreditId;
}

