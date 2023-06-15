package com.xdp.erp.accounting.model;

import com.xdp.erp.md.share.base.XDPBasePersistModel;
import com.xdp.erp.md.share.dto.AccountHistoryDTO;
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
@Table(name = "pre_payment")
@EqualsAndHashCode(callSuper = false)
public class PrePayment extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private String prepaymentCode;
    @Column
    private String prepaymentName;
    @Column
    private Integer prepaymentType;
    @Column
    private Date startDate;
    @Column
    private Date endDate;
    @Column
    private Long exchangeRateId;
    @Column(name = "prepayment_sumamt")
    private BigDecimal prepaymentSum;
    @Column
    private Integer prepaymentMethod;
    @Column
    private Long prepaymentAcct;
    @Column
    private Long coaId;
    @Column
    private Long sobId;
    @Column
    private Integer allowStatus;
    @Column(name = "num_period")
    private Integer numPeriodAllo;
    @Column(name = "num_days")
    private Integer numDayAllo;
}

