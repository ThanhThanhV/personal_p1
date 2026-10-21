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

/**
 * Số dư công nợ theo kỳ, tách theo LOẠI TIỀN — dùng cho Sổ chi tiết công nợ phải thu/phải trả theo ngoại tệ.
 * <p>
 * Cùng nguồn dữ liệu với account_vendor_history/account_customer_history (ApTransDetails/ArTransDetails đã duyệt,
 * không hủy) nhưng thêm currencyId và số tiền nguyên tệ (baseAmount). Mọi số tiền lưu CÓ DẤU giống bảng history
 * cũ: Nợ dương, Có âm, endBalance = openBalance + debitAmount + creditAmount.
 * <p>
 * Bảng dẫn xuất — luôn có thể tính lại toàn bộ bằng PartnerCurrencyHistoryService#rebuild.
 */
@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
@Table(
        name = "account_partner_currency_history",
        indexes = {
                @Index(name = "idx_apch_partner_account", columnList = "companyId, partnerType, partnerId, accountId"),
                @Index(name = "idx_apch_period", columnList = "companyId, partnerType, periodId")
        }
)
public class AccountPartnerCurrencyHistory extends XDPBasePersistModel<Long> {

    public static final int PARTNER_TYPE_VENDOR = 1;
    public static final int PARTNER_TYPE_CUSTOMER = 2;

    @Id
    @IdSnowflake
    @GeneratedValue(generator = "id")
    private Long id;

    // 1 = nhà cung cấp (AP), 2 = khách hàng (AR)
    @Column
    private Integer partnerType;

    @Column
    private Long partnerId;

    @Column
    private Long accountId;

    @Column
    private Long periodId;

    @Column
    private Long currencyId;

    // ===== Tiền quy đổi (hạch toán) =====
    @Column
    private BigDecimal openBalance;

    @Column
    private BigDecimal debitAmount;

    @Column
    private BigDecimal creditAmount;

    @Column
    private BigDecimal endBalance;

    // ===== Tiền nguyên tệ =====
    @Column
    private BigDecimal openTransactionBalance;

    @Column
    private BigDecimal transactionDebitAmount;

    @Column
    private BigDecimal transactionCreditAmount;

    @Column
    private BigDecimal endTransactionBalance;
}
