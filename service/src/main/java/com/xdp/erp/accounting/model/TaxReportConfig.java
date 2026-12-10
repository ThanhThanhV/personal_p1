package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
import com.xdp.lib.annotation.IdSnowflake;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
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
@Table(name = "tax_report_config", uniqueConstraints = {
        @UniqueConstraint(
                name = "uk_tax_report_config_company_report",
                columnNames = {"company_id", "report_code"}
        )
})
public class TaxReportConfig extends XDPBasePersistModel<Long> {

    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    /**
     * Mã báo cáo — FE dùng cái này làm khóa, không dùng id
     */
    @Column(name = "report_code")
    private String reportCode;

    @Column
    private String reportName;

    @Column
    private String reportType;
}
