package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import com.xdp.lib.annotation.IdSnowflake;
import jakarta.persistence.*;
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
@Table(name = "tax_report_item", uniqueConstraints = {
        @UniqueConstraint(
                name = "uk_tax_report_item_company_report_item_tab",
                columnNames = {"company_id", "report_code", "item_code", "tab_code"}
        )
})
public class TaxReportItem extends XDPBasePersistModel<Long> {

    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private String reportCode;
    // Mã chỉ tiêu là số
    @Column
    private String itemCode;

    @Column
    private String itemName;

    /** TONG_HOP / CHI_TIET */
    @Column
    private String itemType;

    @Column
    private Integer sortOrder;

    @Column(name = "is_bold")
    private Boolean bold;

    @Column(name = "is_italic")
    private Boolean italic;

    @Column(name = "is_hidden")
    private Boolean hidden;

    @Column(name = "is_formula_modified")
    private Boolean formulaModified;

    @Column
    private String disclosure;

    @Column
    private String tabCode;

    @Column(name = "content", columnDefinition = "TEXT")
    private String content;
}
