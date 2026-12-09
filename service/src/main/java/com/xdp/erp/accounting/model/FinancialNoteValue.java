package com.xdp.erp.accounting.model;

import com.xdp.erp.accounting.share.dto.XDPBasePersistModel;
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
@EqualsAndHashCode(callSuper = false)
@Table(
        name = "financial_note_value",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_financial_note_value",
                        columnNames = {
                                "company_id",
                                "report_code",
                                "fiscal_year_id",
                                "sob_id",
                                "tab_code",
                                "item_key",
                                "column_key"
                        }
                )
        }
)
public class FinancialNoteValue extends XDPBasePersistModel<Long> {

    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    @Column(name = "report_code", nullable = false, length = 50)
    private String reportCode;

    @Column(name = "fiscal_year_id", nullable = false)
    private Long fiscalYearId;

    @Column(name = "sob_id", nullable = false)
    private Long sobId;

    @Column(name = "tab_code", nullable = false, length = 100)
    private String tabCode;

    @Column(name = "item_key", nullable = false, length = 500)
    private String itemKey;

    @Column(name = "column_key", nullable = false, length = 100)
    private String columnKey;

    @Column(name = "numeric_value", precision = 24, scale = 4)
    private BigDecimal numericValue;

    @Column(name = "text_value", columnDefinition = "TEXT")
    private String textValue;
}
