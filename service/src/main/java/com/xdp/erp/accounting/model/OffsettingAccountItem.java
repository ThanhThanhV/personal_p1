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


    // --- Các trường bổ sung cho luồng history ---

    @Column
    private Long fiscalYearId;

    @Column
    private Long periodId;

    @LastModifiedDate
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant postingDate;

    /** 'CUSTOMER' hoặc 'VENDOR', null nếu không phải tài khoản công nợ */
    @Column
    private String partnerType;

    @Column
    private Long partnerId;
}

