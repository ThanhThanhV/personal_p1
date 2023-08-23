package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.dto.oldMd.GlTransDetailsDTO;
import com.xdp.erp.md.share.base.XDPBasePersistModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.math.BigDecimal;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class FaTransDetails extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private Long faTransHeaderId;

    @Column
    private Long accountId;

    @Column
    private Integer recordType;

    @Column
    private BigDecimal transactionAmount;

    @Column
    private BigDecimal localAmount;

    @Column
    private String description;

}

