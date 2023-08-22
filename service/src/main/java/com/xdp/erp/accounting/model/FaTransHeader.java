package com.xdp.erp.accounting.model;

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
import java.util.Date;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class FaTransHeader extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private Long periodId;
    @Column
    private Long currencyId;
    @Column
    private BigDecimal exchangeRate;
    @Column
    private Integer transactionStage;
    @Column
    private Long moduleId;
    @Column
    private String description;
    @Column(length = 10)
    private String documentNumber;
    @Column
    private String referenceDocument;
    @Column
    private Integer postingType;
    @Column
    private Long editFromId;
    @Column
    private Date docDate;
    @Column
    private Date postingDate;
    @Column
    private Long sobId;
    @Column
    private Long transactionTypeId;
    @Column
    private Integer funcType;
    @Column
    private Long documentTypeId;
    @Column
    private Long assetId;
    @Column
    private Long salePersonId;
    @Column
    private String approvedBy;
    @Column
    private Date approvedDate;
    @Column
    private Long fiscalYearId;
}


