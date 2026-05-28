package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.XDPBasePersistModel;
import com.xdp.lib.annotation.IdSnowflake;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "offsetting_account_history")
@EqualsAndHashCode(callSuper = false)
public class OffsettingAccountHistory extends XDPBasePersistModel<Long> {

    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private Long accountId;

    @Column
    private Long fiscalYearId;

    @Column
    private Long periodId;

    /**
     * Số dư Đầu Kỳ Nợ
     */
    @Column
    private BigDecimal openingDebitBalance;

    /**
     * Số dư Đầu Kỳ Có
     */
    @Column
    private BigDecimal openingCreditBalance;

    /**
     * Tổng phát sinh Nợ trong kỳ
     */
    @Column
    private BigDecimal periodDebitAmount;

    /**
     * Tổng phát sinh Có trong kỳ
     */
    @Column
    private BigDecimal periodCreditAmount;

    /**
     * Số dư Cuối Kỳ Nợ
     */
    @Column
    private BigDecimal closingDebitBalance;

    /**
     * Số dư Cuối Kỳ Có
     */
    @Column
    private BigDecimal closingCreditBalance;
}
