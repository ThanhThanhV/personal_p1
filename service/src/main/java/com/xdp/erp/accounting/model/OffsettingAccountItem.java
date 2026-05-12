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
@Table(name = "offsetting_account_item")
@EqualsAndHashCode(callSuper = false)
public class OffsettingAccountItem extends XDPBasePersistModel<Long> {
    @Id
    @IdSnowflake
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

