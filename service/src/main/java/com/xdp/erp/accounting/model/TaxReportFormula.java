package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import com.xdp.lib.annotation.IdSnowflake;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class TaxReportFormula extends XDPBasePersistModel<Long> {

    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;


    @Column
    private String reportCode;

    @Column
    private Long itemId;

    /** BEGINNING_BALANCE / INCURRED_PAYABLE / INCURRED_PAID */
    @Column
    private String columnType;

    /** Chuỗi hiển thị công thức được sinh tự động từ các dòng, VD: [11]+[12] */
    @Column(columnDefinition = "TEXT")
    private String formulaText;
}
