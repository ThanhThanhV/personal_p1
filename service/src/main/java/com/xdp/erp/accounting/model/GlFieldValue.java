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
public class GlFieldValue extends XDPBasePersistModel<Long> {
    @Id
    @GenericGenerator(name = "id",strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    @Column
    private Long glReferenceFieldsId;
    @Column
    private Boolean booleanValue;
    @Column
    private Integer integerValue;
    @Column
    private Long longValue;
    @Column
    private Float floatValue;
    @Column
    private Double doubleValue;
    @Column
    private BigDecimal bigDecimalValue;
    @Column
    private String stringValue;
    @Column
    private Date dateValue;
}


