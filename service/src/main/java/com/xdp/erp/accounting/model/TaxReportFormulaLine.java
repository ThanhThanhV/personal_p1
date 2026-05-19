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
import org.hibernate.annotations.Type;

import java.util.List;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class TaxReportFormulaLine extends XDPBasePersistModel<Long> {

    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    @Column
    private String reportCode;

    @Column
    private Long formulaId;

    @Column
    private Integer sortOrder;

    /** Phép tính: + hoặc - */
    @Column
    private String operation;

    // ── Loại TONG_HOP ──────────────────────────────────────────
    /** Mã chỉ tiêu tham chiếu, VD: 11, 12 */
    @Column
    private String refItemCode;

    // ── Loại CHI_TIET ──────────────────────────────────────────
    /** Ký hiệu: SDDK / SDCK / PSNO / PSCO  (có enum FormulaSymbol) */
    @Column
    private String formulaSymbol;

    @Column
    private String description;

    /** Danh sách mã tài khoản được chọn (nhiều) — lưu dạng PostgreSQL text array */
    @Type(ListArrayType.class)
    @Column(columnDefinition = "text[]")
    private List<String> accountCodes;

    /** Mã TK đối ứng — chỉ chọn 1 */
    @Column
    private String offsetAccountCode;

    @Type(ListArrayType.class)
    @Column(columnDefinition = "bigint[]")
    private List<Long> transactionTypeIds;

    @Type(ListArrayType.class)
    @Column(columnDefinition = "bigint[]")
    private List<Long> customerIds;

    @Type(ListArrayType.class)
    @Column(columnDefinition = "bigint[]")
    private List<Long> vendorIds;
}
