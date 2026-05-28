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
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class TaxReportFormulaLine extends XDPBasePersistModel<Long> {

    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    Long id;

    @Column
    String reportCode;

    @Column
    Long formulaId;

    @Column
    Integer sortOrder;

    /** Phép tính: + hoặc - */
    @Column
    String operation;

    // ── Loại TONG_HOP ──────────────────────────────────────────
    /** Mã chỉ tiêu tham chiếu, VD: 11, 12 */
    @Column
    String refItemCode;

    // ── Loại CHI_TIET ──────────────────────────────────────────
    /** Ký hiệu: SDDK / SDCK / PSNO / PSCO  (có enum FormulaSymbol) */
    @Column
    String formulaSymbol;

    @Column
    String description;

    /** Danh sách mã tài khoản được chọn (nhiều) — lưu dạng PostgreSQL text array */
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(columnDefinition = "text[]")
    List<String> accountCodes;

    /** Mã TK đối ứng — chỉ chọn 1 */
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(columnDefinition = "text[]")
    List<String> offsetAccountCodes;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(columnDefinition = "bigint[]")
    List<Long> transactionTypeIds;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(columnDefinition = "bigint[]")
    List<Long> customerIds;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(columnDefinition = "bigint[]")
    List<Long> vendorIds;

}
